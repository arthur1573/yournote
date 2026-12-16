// Pages Function: GET /api/admin/oauth/start
//
// Kicks off the GitHub OAuth dance. The console page just links here, so no
// client id has to be baked into the HTML.
//
// Required env (Cloudflare Pages -> Settings -> Variables and Secrets):
//   GITHUB_CLIENT_ID       plain text
//   GITHUB_CLIENT_SECRET   secret
//   ADMIN_GITHUB_LOGIN     optional, defaults to arthur1573 (single allowed login)
const PAGE = "/ops-9m4k7.html";
const STATE_COOKIE = "yn_state";

function randomState() {
  const bytes = new Uint8Array(16);
  crypto.getRandomValues(bytes);
  return Array.from(bytes)
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export async function onRequestGet(context) {
  const { request, env } = context;
  const origin = new URL(request.url).origin;

  if (!env.GITHUB_CLIENT_ID || !env.GITHUB_CLIENT_SECRET) {
    return Response.redirect(`${origin}${PAGE}?werr=config`, 302);
  }

  const state = randomState();
  const redirectUri = `${origin}/api/admin/oauth/callback`;
  const authorize =
    "https://github.com/login/oauth/authorize" +
    `?client_id=${encodeURIComponent(env.GITHUB_CLIENT_ID)}` +
    `&redirect_uri=${encodeURIComponent(redirectUri)}` +
    "&scope=read:user" +
    "&allow_signup=false" +
    `&state=${state}`;

  return new Response(null, {
    status: 302,
    headers: {
      Location: authorize,
      "Cache-Control": "no-store",
      // Scoped to the OAuth paths so the state never rides along on other calls.
      "Set-Cookie": `${STATE_COOKIE}=${state}; Path=/api/admin/oauth; HttpOnly; Secure; SameSite=Lax; Max-Age=600`,
    },
  });
}
