// Pages Function: GET /api/admin/oauth/callback
//
// GitHub sends the user back here with ?code & ?state. We verify the one-time
// state against the cookie set by /oauth/start, exchange the code for a user
// token, confirm the account is the owner's, then hand out a permanent signed
// cookie session. No admin password is involved anywhere.
import {
  getCookie,
  sessionCookie,
  signSession,
  PERMANENT_EXP,
  PERMANENT_COOKIE_MAX_AGE,
} from "../../_admin.js";

// Only the GitHub login configured in ADMIN_GITHUB_LOGIN may enter the
// console; if the secret is unset or empty, the console denies every login.
const PAGE = "/ops-9m4k7.html";
const STATE_COOKIE = "yn_state";

function back(origin, code) {
  return new Response(null, {
    status: 302,
    headers: {
      Location: `${origin}${PAGE}?werr=${code}`,
      "Cache-Control": "no-store",
      // One-shot state: clear it whatever the outcome.
      "Set-Cookie": `${STATE_COOKIE}=; Path=/api/admin/oauth; HttpOnly; Secure; SameSite=Lax; Max-Age=0`,
    },
  });
}

async function exchange(env, code, redirectUri) {
  const res = await fetch("https://github.com/login/oauth/access_token", {
    method: "POST",
    headers: { "Content-Type": "application/json", Accept: "application/json" },
    body: JSON.stringify({
      client_id: env.GITHUB_CLIENT_ID,
      client_secret: env.GITHUB_CLIENT_SECRET,
      code,
      redirect_uri: redirectUri,
    }),
  });
  if (!res.ok) return "";
  const data = await res.json().catch(() => ({}));
  return typeof data.access_token === "string" ? data.access_token : "";
}

async function whoami(token) {
  const res = await fetch("https://api.github.com/user", {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: "application/vnd.github+json",
      "User-Agent": "yournote-admin",
    },
  });
  if (!res.ok) return "";
  const data = await res.json().catch(() => ({}));
  return typeof data.login === "string" ? data.login : "";
}

export async function onRequestGet(context) {
  const { request, env } = context;
  const url = new URL(request.url);
  const origin = url.origin;

  if (!env.GITHUB_CLIENT_ID || !env.GITHUB_CLIENT_SECRET) return back(origin, "config");
  if (url.searchParams.get("error")) return back(origin, "denied");

  const code = url.searchParams.get("code") || "";
  const state = url.searchParams.get("state") || "";
  // CSRF: the state must match the httpOnly cookie planted by /oauth/start.
  if (!code || !state || getCookie(request, STATE_COOKIE) !== state) {
    return back(origin, "state");
  }

  const accessToken = await exchange(env, code, `${origin}/api/admin/oauth/callback`);
  if (!accessToken) return back(origin, "exchange");

  const login = await whoami(accessToken);
  const allowed = String(env.ADMIN_GITHUB_LOGIN || "").trim();
  if (!allowed || !login || login.toLowerCase() !== allowed.toLowerCase()) {
    return back(origin, "user");
  }

  const session = await signSession(env, PERMANENT_EXP);
  if (!session) return back(origin, "config");

  return new Response(null, {
    status: 302,
    headers: {
      Location: `${origin}${PAGE}`,
      "Cache-Control": "no-store",
      "Set-Cookie": sessionCookie(session, PERMANENT_COOKIE_MAX_AGE),
    },
  });
}
