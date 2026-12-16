// Pages Function: wyl column relay.
//
// bohaishibei.com can be unreachable / DNS-poisoned on the device network, so
// the app cannot fetch it directly. This function runs on the Cloudflare edge,
// pulls the 微语录 tag list, takes the newest post, strips images and the
// boilerplate line, and returns a plain JSON the app already knows how to import:
//   GET /api/wyl -> { title, url, body }
//
// It is a fixed two-hop relay to one site, not an open proxy.

const LIST_URL = "https://www.bohaishibei.com/post/tag/%e5%be%ae%e8%af%ad%e5%bd%95/";
const UA =
  "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
  "Chrome/124.0 Mobile Safari/537.36 yournote/1.0";

const ENTITIES = {
  nbsp: " ", amp: "&", lt: "<", gt: ">", quot: '"', apos: "'",
  mdash: "—", ndash: "–", hellip: "…", middot: "·", ldquo: "“",
  rdquo: "”", lsquo: "‘", rsquo: "’", times: "×", divide: "÷",
  copy: "©", reg: "®", trade: "™", deg: "°", plusmn: "±", laquo: "«",
  raquo: "»", bull: "•", dagger: "†", sect: "§", para: "¶", euro: "€",
  pound: "£", yen: "¥", cent: "¢", ensp: " ", emsp: " ", thinsp: " ",
  zwnj: "", zwj: "", shy: "",
};

function decodeEntities(text) {
  if (!text.includes("&")) return text;
  return text.replace(/&(#x?[0-9a-f]+|[a-zA-Z]+);/g, (_, ref) => {
    if (ref[0] === "#") {
      const code = ref[1] === "x" || ref[1] === "X"
        ? parseInt(ref.slice(2), 16)
        : parseInt(ref.slice(1), 10);
      return Number.isFinite(code) ? String.fromCodePoint(code) : _;
    }
    return ENTITIES[ref.toLowerCase()] || _;
  });
}

function parseArticle(html) {
  const h1 = (html.match(/<h1[^>]*>([\s\S]*?)<\/h1>/i)?.[1] || "").trim();
  const title = h1 ||
    (html.match(/<title[^>]*>([\s\S]*?)<\/title>/i)?.[1] || "")
      .replace(/\s*[–-]\s*[^–-]*$/, "")
      .trim();
  const block =
    html.match(/entry-content">([\s\S]*?)<\/div>\s*<div class="entry-bottom/)?.[1] || "";
  const paras = [];
  const pRe = /<p[^>]*>([\s\S]*?)<\/p>/g;
  let m;
  while ((m = pRe.exec(block))) {
    const p = m[1];
    if (/<img/i.test(p)) continue;
    let t = decodeEntities(
      p.replace(/<br\s*\/?>/gi, " ").replace(/<[^>]+>/g, "")
    ).replace(/ /g, " ").trim();
    if (!t) continue;
    if (t.startsWith("（所有图片均来自网络）")) continue;
    paras.push(t);
  }
  return { title, body: paras.join("\n\n") };
}

export async function onRequestGet(context) {
  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Cache-Control": "no-store",
  };
  try {
    const listRes = await fetch(LIST_URL, { headers: { "User-Agent": UA } });
    if (!listRes.ok) throw new Error("list HTTP " + listRes.status);
    const listHtml = await listRes.text();
    const link = listHtml.match(/href="https:\/\/www\.bohaishibei\.com\/post\/(\d+)\/"/);
    if (!link) throw new Error("article not found");
    const articleUrl = new URL("/post/" + link[1] + "/", LIST_URL).toString();

    const artRes = await fetch(articleUrl, { headers: { "User-Agent": UA } });
    if (!artRes.ok) throw new Error("article HTTP " + artRes.status);
    const html = await artRes.text();
    const { title, body } = parseArticle(html);
    if (!body) throw new Error("empty body");

    return new Response(
      JSON.stringify({ title: title || "wyl", url: articleUrl, body }),
      { headers: { ...cors, "Content-Type": "application/json; charset=utf-8" } }
    );
  } catch (e) {
    return new Response(JSON.stringify({ error: e.message || "relay failed" }), {
      status: 502,
      headers: cors,
    });
  }
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    },
  });
}
