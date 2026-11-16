// github.com OAuth relay: /api/go/<path> -> https://github.com/<path>
//
// Only the two endpoints the device flow uses are reachable, and only over
// POST. The device flow needs no client secret, so nothing here widens the
// credential surface; the browser-facing login page is deliberately not
// proxied, because rewriting it breaks GitHub's CSRF and risk checks.

const UPSTREAM = "https://github.com";
const ALLOWED = new Set(["login/device/code", "login/oauth/access_token"]);

export async function onRequest(context) {
  const { request, params } = context;
  const raw = params.path;
  const parts = (Array.isArray(raw) ? raw : [raw]).filter(Boolean);
  const path = parts.join("/");

  if (request.method !== "POST" || !ALLOWED.has(path)) {
    return new Response("not found", { status: 404 });
  }

  const headers = new Headers();
  const contentType = request.headers.get("content-type");
  if (contentType) headers.set("content-type", contentType);
  headers.set("accept", request.headers.get("accept") || "application/json");
  headers.set("user-agent", "yournote-app");

  let res;
  try {
    res = await fetch(`${UPSTREAM}/${path}`, {
      method: "POST",
      headers,
      body: request.body,
    });
  } catch (e) {
    return new Response(`upstream error: ${e && e.message ? e.message : e}`, {
      status: 502,
    });
  }

  const out = new Headers();
  const rct = res.headers.get("content-type");
  if (rct) out.set("content-type", rct);
  out.set("cache-control", "no-store");
  return new Response(res.body, { status: res.status, headers: out });
}
