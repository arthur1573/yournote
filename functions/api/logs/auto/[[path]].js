// Pages Function: read a private auto-uploaded debug log.
//
//   GET /api/logs/auto/<install>/<github-or-anon>/<file>
//
// Access is restricted to:
//   - the app admin (admin token / signed session, same as /api/feedback);
//   - the uploader themselves: the request must carry the same per-install id
//     (X-Install header, or ?install=), which is random per install and holds
//     no hardware or account information.
//
// Anything else gets 403. The public manual-upload logs still live under
// /api/logs/<file> and are served by logs/[name].js.
import { requireAdmin } from "../../_admin.js";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Cache-Control": "no-store",
};

export async function onRequestGet(context) {
  const { request, env } = context;
  const parts = (context.params.path || []).filter(Boolean);
  // Expect: <install>/<github-or-anon>/<file>
  if (parts.length < 3) {
    return new Response("not found", { status: 404, headers: CORS });
  }
  const [install, github, ...fileRest] = parts;
  const file = fileRest.join("/");
  const key = `logs/auto/${install}/${github}/${file}`;

  const obj = await env.YOURNOTE_LOGS.get(key);
  if (!obj) return new Response("not found", { status: 404, headers: CORS });

  // Admin always passes; the uploader passes only when the install id matches.
  const admin = await requireAdmin(request, env);
  const presentedInstall =
    request.headers.get("X-Install") ||
    new URL(request.url).searchParams.get("install") ||
    "";
  const sameDevice = presentedInstall.trim() === install;
  if (!admin && !sameDevice) {
    return new Response("forbidden", { status: 403, headers: CORS });
  }

  return new Response(await obj.text(), {
    headers: {
      "Content-Type": "text/plain; charset=utf-8",
      ...CORS,
    },
  });
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, OPTIONS",
    },
  });
}
