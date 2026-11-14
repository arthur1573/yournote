// Pages Function: GET /api/admin/oauth/logout
// Clears the session cookie and sends the browser back to the console.
import { SESSION_COOKIE } from "../../_admin.js";

const PAGE = "/ops-9m4k7.html";

export async function onRequestGet(context) {
  const origin = new URL(context.request.url).origin;
  return new Response(null, {
    status: 302,
    headers: {
      Location: `${origin}${PAGE}`,
      "Cache-Control": "no-store",
      "Set-Cookie": `${SESSION_COOKIE}=; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age=0`,
    },
  });
}
