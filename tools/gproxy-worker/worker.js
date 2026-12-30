// gproxy 的 Cloudflare Worker 服务端：WebSocket 进 → HMAC 认证 → TCP 出。
//
// 部署方式见 README。需要的环境变量（Settings → Variables and Secrets）：
//   PASSWORD  必填，与客户端 configs/client.json 的 server.password 一致
//   PATH      可选，WebSocket 路径，默认 /gp
//   SKEW_SEC  可选，握手时间戳容差，默认 300

import { connect } from "cloudflare:sockets";

const textEnc = new TextEncoder();
const textDec = new TextDecoder();

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const wantPath = (env.PATH || "/gp").trim() || "/gp";

    if (url.pathname === "/diag") {
      return new Response(await selfTest(env, request), { headers: { "Content-Type": "text/plain; charset=utf-8" } });
    }
    if (url.pathname !== wantPath) {
      return new Response("not found", { status: 404 });
    }
    if ((request.headers.get("Upgrade") || "").toLowerCase() !== "websocket") {
      return new Response("gproxy ws endpoint\n", {
        status: 426,
        headers: { "Content-Type": "text/plain", Upgrade: "websocket" },
      });
    }

    const pair = new WebSocketPair();
    const clientSide = pair[0];
    const serverSide = pair[1];
    serverSide.accept();

    handleSession(serverSide, env).catch((err) => {
      const msg = String((err && err.message) || err);
      try {
        const data = textEnc.encode(msg);
        const out = new Uint8Array(data.length + 1);
        out[0] = 9;
        out.set(data, 1);
        serverSide.send(out);
      } catch (_) {}
      setTimeout(() => {
        try {
          serverSide.close(1011, msg.slice(0, 110));
        } catch (_) {}
      }, 200);
    });

    return new Response(null, { status: 101, webSocket: clientSide });
  },
};

// Workers 里二进制帧可能以 ArrayBuffer / TypedArray / Blob 形态到达，也可能被当成字符串，
// 这里统一归一成 Uint8Array，避免 new Uint8Array("...") 静默变成空数组。
async function toBytes(data) {
  if (data == null) return new Uint8Array(0);
  if (typeof data === "string") return textEnc.encode(data);
  if (data instanceof ArrayBuffer) return new Uint8Array(data);
  if (ArrayBuffer.isView(data)) return new Uint8Array(data.buffer, data.byteOffset, data.byteLength);
  if (typeof data.arrayBuffer === "function") return new Uint8Array(await data.arrayBuffer());
  return new Uint8Array(0);
}

// 自检：不走 WebSocket，直接回报各环节是否可用（不含任何密钥内容）
async function selfTest(env, request) {
  const out = [];
  const line = (k, v) => out.push(`${k}: ${v}`);
  const password = env.PASSWORD || "";
  const cf = (request && request.cf) || {};
  line("colo", cf.colo || "?");
  line("country", cf.country || "?");
  line("asn", cf.asn == null ? "?" : String(cf.asn));
  line("password_set", password ? `是（长度 ${password.length}）` : "否");
  line("path", env.PATH || "/gp");
  line("skew", env.SKEW_SEC || "300");

  // 1) WebCrypto HMAC 往返
  try {
    const salt = textEnc.encode("0123456789abcdef0123456789abcdef");
    const k1 = await hmacSign(textEnc.encode(password), salt);
    const k2 = await hmacSign(k1, textEnc.encode("meta"));
    line("hmac", `ok（${k2.length} 字节）`);
  } catch (e) {
    line("hmac", "失败: " + (e && e.message));
  }

  // 2) 自己构造握手包解析一遍，验证字节布局与校验逻辑
  try {
    const salt = crypto.getRandomValues(new Uint8Array(32));
    const d = textEnc.encode("example.com");
    const meta = new Uint8Array(2 + 2 + d.length + 2 + 8);
    meta[0] = 1; meta[1] = 1; meta[2] = 3; meta[3] = d.length;
    meta.set(d, 4);
    const po = 4 + d.length;
    meta[po] = 0; meta[po + 1] = 80;
    const ts = Math.floor(Date.now() / 1000);
    let v = ts;
    for (let i = 7; i >= 0; i--) { meta[po + 2 + i] = v % 256; v = Math.floor(v / 256); }
    const key = await hmacSign(textEnc.encode(password), salt);
    const token = await hmacSign(key, meta);
    const pack = new Uint8Array(32 + meta.length + 32);
    pack.set(salt, 0); pack.set(meta, 32); pack.set(token, 32 + meta.length);
    const hs = parseHandshake(pack);
    const ok = hs.host === "example.com" && hs.port === 80 && hs.ts === ts && timingSafeEqual(token, hs.token);
    line("handshake_selftest", ok ? "通过" : `失败（host=${hs.host} port=${hs.port}）`);
  } catch (e) {
    line("handshake_selftest", "失败: " + (e && e.message));
  }

  // 3) fetch 出站是否正常
  try {
    const r = await fetch("https://example.com/");
    line("fetch example.com", "ok: " + r.status);
  } catch (e) {
    line("fetch example.com", "失败: " + (e && e.message));
  }
  try {
    const r = await fetch("https://api.ipify.org");
    line("egress_ip", (await r.text()).trim());
  } catch (e) {
    line("egress_ip", "失败: " + (e && e.message));
  }
  try {
    const r = await fetch("https://cloudflare-dns.com/dns-query?name=github.com&type=A", {
      headers: { accept: "application/dns-json" },
    });
    const j = await r.json();
    line("doh github.com", ((j.Answer || []).map((a) => a.data).join(",")) || "(无)");
  } catch (e) {
    line("doh github.com", "失败: " + (e && e.message));
  }

  // 4) connect() 变体
  try {
    const sock = connect({ hostname: "example.com", port: 80, secureTransport: "off" });
    await sock.opened;
    line("connect+opened", "ok");
    try { sock.close(); } catch (_) {}
  } catch (e) {
    line("connect+opened", "失败: " + (e && e.message));
  }
  try {
    const sock = connect("93.184.216.34:80");
    await sock.opened;
    line("connect(ip literal)", "ok");
    try { sock.close(); } catch (_) {}
  } catch (e) {
    line("connect(ip literal)", "失败: " + (e && e.message));
  }

  return out.join("\n") + "\n";
}

async function handleSession(ws, env) {
  const password = env.PASSWORD || "";
  if (!password) throw new Error("未设置 PASSWORD");
  const skew = Number(env.SKEW_SEC || 300);

  // 第一帧就是完整握手包
  const first = await readFirstMessage(ws, 10000);
  const raw = await toBytes(first);
  if (raw.length === 0) throw new Error(`第一帧为空（类型 ${Object.prototype.toString.call(first)}）`);
  if (raw.length < 77) throw new Error(`握手包太短：收到 ${raw.length} 字节（类型 ${Object.prototype.toString.call(first)}）`);

  const hs = parseHandshake(raw);

  if (Math.abs(Date.now() / 1000 - hs.ts) > skew) throw new Error("时间戳超窗口");

  const key = await hmacSign(textEnc.encode(password), hs.salt);
  const want = await hmacSign(key, hs.meta);
  if (!timingSafeEqual(want, hs.token)) {
    try {
      ws.send(new Uint8Array([1])); // 认证失败
    } catch (_) {}
    throw new Error("认证失败");
  }

  const socket = connect({ hostname: hs.host, port: hs.port });
  const writer = socket.writable.getWriter();

  try {
    ws.send(new Uint8Array([0])); // 成功
  } catch (e) {
    try {
      writer.close();
    } catch (_) {}
    throw e;
  }

  // WebSocket → TCP，串行化写入避免乱序
  let chain = Promise.resolve();
  ws.addEventListener("message", async (e) => {
    const data = await toBytes(e.data);
    chain = chain.then(() => writer.write(data)).catch(() => {});
  });
  ws.addEventListener("close", () => {
    chain.then(() => writer.close()).catch(() => {});
    try {
      socket.close();
    } catch (_) {}
  });

  // TCP → WebSocket
  try {
    const reader = socket.readable.getReader();
    for (;;) {
      const { value, done } = await reader.read();
      if (done) break;
      if (value && value.byteLength) ws.send(value);
    }
  } catch (_) {
  } finally {
    try {
      ws.close(1000, "eof");
    } catch (_) {}
  }
}

function readFirstMessage(ws, timeoutMs) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      cleanup();
      reject(new Error("握手超时"));
    }, timeoutMs);

    function onMessage(e) {
      cleanup();
      resolve(e.data);
    }
    function onClose() {
      cleanup();
      reject(new Error("连接在握手前关闭"));
    }
    function cleanup() {
      clearTimeout(timer);
      ws.removeEventListener("message", onMessage);
      ws.removeEventListener("close", onClose);
    }

    ws.addEventListener("message", onMessage);
    ws.addEventListener("close", onClose);
  });
}

// 与 Go 侧完全一致：salt(32) | version(1) cmd(1) addr ts(8) | token(32)
function parseHandshake(buf) {
  let o = 0;
  if (buf.length < 32 + 2 + 1 + 2 + 8 + 32) throw new Error("握手包太短");

  const salt = buf.slice(0, 32);
  o = 32;

  const version = buf[o];
  const cmd = buf[o + 1];
  o += 2;
  if (version !== 1) throw new Error("协议版本不支持: " + version);
  if (cmd !== 1) throw new Error("指令不支持: " + cmd);

  const atype = buf[o++];
  let host;
  if (atype === 1) {
    host = `${buf[o]}.${buf[o + 1]}.${buf[o + 2]}.${buf[o + 3]}`;
    o += 4;
  } else if (atype === 3) {
    const len = buf[o++];
    if (len === 0) throw new Error("空域名");
    host = textDec.decode(buf.slice(o, o + len));
    o += len;
  } else if (atype === 4) {
    const parts = [];
    for (let i = 0; i < 8; i++) {
      parts.push(((buf[o + i * 2] << 8) | buf[o + i * 2 + 1]).toString(16));
    }
    host = parts.join(":");
    o += 16;
  } else {
    throw new Error("地址类型不支持: " + atype);
  }

  const port = (buf[o] << 8) | buf[o + 1];
  o += 2;

  let ts = 0;
  for (let i = 0; i < 8; i++) ts = ts * 256 + buf[o + i];
  o += 8;

  const metaEnd = o;
  const token = buf.slice(o, o + 32);
  o += 32;

  return {
    salt,
    host,
    port,
    ts,
    token,
    meta: buf.slice(32, metaEnd),
  };
}

async function hmacSign(keyBytes, msg) {
  const key = await crypto.subtle.importKey(
    "raw",
    keyBytes,
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  return new Uint8Array(await crypto.subtle.sign("HMAC", key, msg));
}

function timingSafeEqual(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a[i] ^ b[i];
  return diff === 0;
}
