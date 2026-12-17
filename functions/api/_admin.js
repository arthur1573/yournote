// Shared admin helpers: TOTP (RFC 6238) + one-month signed session tokens.
//
// Two factors guard the console page:
//   1. FEEDBACK_ADMIN_TOKEN — the long secret you type once.
//   2. A 6-digit TOTP from an authenticator app, checked server-side.
//
// The TOTP secret lives in R2 (admin/totp.json, private bucket) so it never
// ships in the repo. Automation (.github workflows) may still call the API with
// the bare token; the browser console only ever gets a signed session.

const B32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

function base32Decode(input) {
  const clean = String(input || "")
    .toUpperCase()
    .replace(/[=\s-]/g, "");
  let bits = 0;
  let value = 0;
  const out = [];
  for (const ch of clean) {
    const idx = B32.indexOf(ch);
    if (idx < 0) continue;
    value = (value << 5) | idx;
    bits += 5;
    if (bits >= 8) {
      bits -= 8;
      out.push((value >>> bits) & 0xff);
    }
  }
  return new Uint8Array(out);
}

function hex(bytes) {
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

/** Constant-time-ish compare for equal-length hex strings. */
function sameHex(a, b) {
  const x = String(a || "");
  const y = String(b || "");
  if (x.length !== y.length) return false;
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x.charCodeAt(i) ^ y.charCodeAt(i);
  return diff === 0;
}

async function hmacKey(text, hash) {
  return crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(text),
    { name: "HMAC", hash },
    false,
    ["sign"]
  );
}

/** One TOTP value for a given 30-second counter. */
async function totpAt(secretBase32, counter) {
  // Raw key bytes must go straight into importKey: hmacKey() expects a string
  // and would encode a Uint8Array as "[object Uint8Array]".
  const key = await crypto.subtle.importKey(
    "raw",
    base32Decode(secretBase32),
    { name: "HMAC", hash: "SHA-1" },
    false,
    ["sign"]
  );
  const msg = new ArrayBuffer(8);
  const view = new DataView(msg);
  view.setUint32(0, Math.floor(counter / 0x100000000));
  view.setUint32(4, counter >>> 0);
  const sig = new Uint8Array(await crypto.subtle.sign("HMAC", key, msg));
  const off = sig[sig.length - 1] & 0x0f;
  const value =
    ((sig[off] & 0x7f) << 24) |
    (sig[off + 1] << 16) |
    (sig[off + 2] << 8) |
    sig[off + 3];
  return String(value % 1000000).padStart(6, "0");
}

/** Accept the current window plus one step either side (clock drift). */
export async function verifyTotp(secretBase32, code) {
  const clean = String(code || "").replace(/\D/g, "");
  if (clean.length !== 6) return false;
  const step = 30;
  const now = Math.floor(Date.now() / 1000 / step);
  for (const c of [now - 1, now, now + 1]) {
    if (clean === (await totpAt(secretBase32, c))) return true;
  }
  return false;
}

export function newTotpSecret() {
  const bytes = new Uint8Array(20);
  crypto.getRandomValues(bytes);
  let out = "";
  let bits = 0;
  let value = 0;
  for (const b of bytes) {
    value = (value << 8) | b;
    bits += 8;
    while (bits >= 5) {
      bits -= 5;
      out += B32[(value >>> bits) & 31];
    }
  }
  if (bits > 0) out += B32[(value << (5 - bits)) & 31];
  return out;
}

export function otpauthUri(secret, label) {
  const name = encodeURIComponent(`yournote:${label || "admin"}`);
  return `otpauth://totp/${name}?secret=${secret}&issuer=yournote&period=30&digits=6`;
}

// Sessions are signed with the GitHub OAuth client secret, so the console no
// longer needs FEEDBACK_ADMIN_TOKEN to hand out access. The old token stays as
// a last-resort fallback during migration.
export function sessionKey(env) {
  return String(
    env.ADMIN_SESSION_KEY || env.GITHUB_CLIENT_SECRET || env.FEEDBACK_ADMIN_TOKEN || ""
  );
}

export async function signSession(env, expMs) {
  const secret = sessionKey(env);
  // An empty key would make every signature forgeable, so refuse to sign at
  // all rather than emit a session nobody can trust.
  if (secret.length < 16) return "";
  const key = await hmacKey(secret, "SHA-256");
  const msg = `yn-admin:${expMs}`;
  const sig = new Uint8Array(
    await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(msg))
  );
  return `${expMs}.${hex(sig)}`;
}

export const SESSION_COOKIE = "yn_admin";

// Session lifetime: one month. The signed token carries an absolute expiry
// (expMs = epoch millis); when it passes the console must log in again.
// Revocation still works instantly by rotating ADMIN_SESSION_KEY (or
// GITHUB_CLIENT_SECRET / FEEDBACK_ADMIN_TOKEN used as the session key).
export const SESSION_TTL_MS = 30 * 24 * 60 * 60 * 1000;
// Browser cookie lifetime for the session (same 30 days, in seconds).
export const SESSION_COOKIE_MAX_AGE = 30 * 24 * 60 * 60;

// Deprecated: kept exported only so older imports do not break. The old
// permanent sentinel (expMs === 0) is no longer accepted by validSession.
export const PERMANENT_EXP = 0;
export const PERMANENT_COOKIE_MAX_AGE = SESSION_COOKIE_MAX_AGE;

export function getCookie(request, name) {
  const raw = request.headers.get("Cookie") || "";
  for (const part of raw.split(";")) {
    const eq = part.indexOf("=");
    if (eq < 0) continue;
    if (part.slice(0, eq).trim() === name) {
      return decodeURIComponent(part.slice(eq + 1).trim());
    }
  }
  return "";
}

export function sessionCookie(value, maxAgeSec) {
  const bits = [
    `${SESSION_COOKIE}=${encodeURIComponent(value)}`,
    "Path=/",
    "HttpOnly",
    "Secure",
    "SameSite=Lax",
  ];
  if (maxAgeSec != null) bits.push(`Max-Age=${maxAgeSec}`);
  return bits.join("; ");
}

export async function validSession(env, value) {
  const raw = String(value || "");
  const dot = raw.indexOf(".");
  if (dot <= 0) return false;
  const exp = Number(raw.slice(0, dot));
  if (!Number.isFinite(exp)) return false;
  // The old permanent sentinel (0) is retired: expired or legacy permanent
  // sessions both fall through to a fresh login.
  if (exp === 0 || exp < Date.now()) return false;
  const expected = await signSession(env, exp);
  if (!expected) return false;
  return sameHex(raw, expected);
}

/**
 * Mint a signed session that expires one month from now.
 * Returns `{ session, exp }`; `exp` is the epoch-millis deadline the token
 * was signed against.
 */
export async function issueSession(env) {
  const exp = Date.now() + SESSION_TTL_MS;
  const session = await signSession(env, exp);
  return { session, exp };
}

/**
 * True when the request carries a live session (browser cookie or explicit
 * ?session=), the raw admin token (automation), or a configured automation
 * token. Callers only need a yes/no.
 */
export async function requireAdmin(request, env) {
  const url = new URL(request.url);
  const cookie = getCookie(request, SESSION_COOKIE);
  if (cookie && (await validSession(env, cookie))) return true;
  const session = url.searchParams.get("session");
  if (session && (await validSession(env, session))) return true;
  const token =
    url.searchParams.get("token") || request.headers.get("X-Admin-Token");
  const accepted = [env.FEEDBACK_ADMIN_TOKEN, env.AUTOMATION_TOKEN].filter(Boolean);
  return Boolean(token && accepted.some((t) => t === token));
}

export const TOTP_KEY = "admin/totp.json";

export async function readTotpSecret(env) {
  try {
    const obj = await env.YOURNOTE_LOGS.get(TOTP_KEY);
    if (!obj) return null;
    const data = JSON.parse(await obj.text());
    return typeof data.secret === "string" && data.secret.length >= 16
      ? data.secret
      : null;
  } catch (e) {
    return null;
  }
}
