// Pages Function: list the stored debug logs (keys only, never bodies).
//
//   GET /api/logs?token=<admin token>        -> { count, logs: [...] }
//   GET /api/logs  + header X-Admin-Token    -> same
//
// The token is the Pages secret LOGS_ADMIN_TOKEN when one is configured, else
// the FEEDBACK_ADMIN_TOKEN the feedback admin endpoint already uses. With
// neither configured the endpoint fails closed (403) rather than listing to the
// world — an unset secret must never mean "public".
//
// Only keys/sizes/timestamps are returned; bodies stay behind /api/logs/<name>.
// Feedback objects live under feedback/ and are deliberately not listed here.

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "X-Admin-Token",
  "Cache-Control": "no-store",
};

function configuredToken(env) {
  return env.LOGS_ADMIN_TOKEN || env.FEEDBACK_ADMIN_TOKEN || "";
}

function presentedToken(request) {
  const url = new URL(request.url);
  const fromQuery = url.searchParams.get("token") || "";
  const fromHeader = request.headers.get("X-Admin-Token") || "";
  return fromQuery || fromHeader;
}

// Byte-wise compare so a wrong guess cannot be narrowed by response timing.
function tokensMatch(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  if (a.length === 0 || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function deny(reason) {
  return new Response(reason, { status: 403, headers: CORS });
}

export async function onRequestGet(context) {
  const { request, env } = context;
  const expected = configuredToken(env);
  if (!expected) return deny("forbidden: no admin token configured");
  if (!tokensMatch(presentedToken(request), expected)) return deny("forbidden");

  try {
    const logs = [];
    let cursor;
    // Ten pages of 1000 covers 10k objects; the bucket only ever holds the
    // handful of logs a user chose to upload.
    for (let page = 0; page < 10; page++) {
      const listed = await env.YOURNOTE_LOGS.list({
        prefix: "logs/",
        limit: 1000,
        ...(cursor ? { cursor } : {}),
      });
      for (const obj of listed.objects) {
        logs.push({
          key: obj.key.replace(/^logs\//, ""),
          size: obj.size,
          uploaded: obj.uploaded ? new Date(obj.uploaded).toISOString() : null,
        });
      }
      if (!listed.truncated || !listed.cursor) break;
      cursor = listed.cursor;
    }
    logs.sort((a, b) => (b.uploaded || "").localeCompare(a.uploaded || ""));
    return new Response(JSON.stringify({ count: logs.length, logs }), {
      status: 200,
      headers: { "Content-Type": "application/json; charset=utf-8", ...CORS },
    });
  } catch (e) {
    return new Response("list failed: " + e.message, { status: 500, headers: CORS });
  }
}

export async function onRequestOptions() {
  return new Response(null, { headers: CORS });
}
