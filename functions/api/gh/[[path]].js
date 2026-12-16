// GitHub API relay: /api/gh/<path> -> https://api.github.com/<path>
//
// Exists because api.github.com is unreachable from many mainland networks
// while the relay Pages domain is reachable. It is a fixed relay, not an open
// proxy: the upstream host is hard-coded and every request must carry an
// Authorization header, so it cannot be borrowed to reach another host or to
// hammer GitHub anonymously.
//
// Tokens travel over TLS to Cloudflare before reaching GitHub, which is why
// the app keeps this switch off by default.

const UPSTREAM = "https://api.github.com";

// Headers GitHub actually reads, and the ones the client needs back. Everything
// else (host, proxy-*, cookies) is dropped rather than relayed blindly.
const FORWARD = [
  "authorization",
  "accept",
  "content-type",
  "if-none-match",
  "if-modified-since",
];
const RETURN = [
  "content-type",
  "link",
  "etag",
  "last-modified",
  "x-ratelimit-limit",
  "x-ratelimit-remaining",
  "x-ratelimit-reset",
  "x-ratelimit-used",
  "x-ratelimit-resource",
  "x-oauth-scopes",
  "x-accepted-oauth-scopes",
];

export async function onRequest(context) {
  const { request, params } = context;
  const url = new URL(request.url);
  const raw = params.path;
  const parts = (Array.isArray(raw) ? raw : [raw]).filter(Boolean);
  if (parts.length === 0) {
    return new Response("bad path", { status: 400 });
  }

  if (!request.headers.get("authorization")) {
    return new Response("missing authorization", { status: 401 });
  }

  const headers = new Headers();
  for (const name of FORWARD) {
    const value = request.headers.get(name);
    if (value) headers.set(name, value);
  }
  headers.set("user-agent", "yournote-app");

  const noBody = request.method === "GET" || request.method === "HEAD";
  let res;
  try {
    res = await fetch(`${UPSTREAM}/${parts.join("/")}${url.search}`, {
      method: request.method,
      headers,
      body: noBody ? undefined : request.body,
      redirect: "follow",
    });
  } catch (e) {
    return new Response(`upstream error: ${e && e.message ? e.message : e}`, {
      status: 502,
    });
  }

  const out = new Headers();
  for (const name of RETURN) {
    const value = res.headers.get(name);
    if (value) out.set(name, value);
  }
  out.set("cache-control", "no-store");
  return new Response(res.body, { status: res.status, headers: out });
}
