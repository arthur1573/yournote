// Pages Function: enroll a TOTP secret for the admin console.
//   POST /api/admin/enroll   (needs ?token= or a live ?session=)
//     -> 200 { existed:false, secret, uri }   first time: show it once, add to
//                                             your authenticator, then log in
//                                             again with the 6-digit code
//     -> 200 { existed:true }                 already enrolled; never re-reveal
//
// The secret is stored in R2 under admin/totp.json (private bucket), so it is
// not committed to the repo and not visible to anyone browsing the site.
import { TOTP_KEY, newTotpSecret, otpauthUri, readTotpSecret, requireAdmin } from "../_admin.js";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Cache-Control": "no-store",
};

function json(body, status) {
  return new Response(JSON.stringify(body), {
    status: status || 200,
    headers: { ...CORS, "Content-Type": "application/json; charset=utf-8" },
  });
}

export async function onRequestPost(context) {
  const { request, env } = context;
  if (!(await requireAdmin(request, env))) {
    return json({ ok: false, reason: "auth" }, 403);
  }

  const existing = await readTotpSecret(env);
  if (existing) return json({ ok: true, existed: true });

  const secret = newTotpSecret();
  await env.YOURNOTE_LOGS.put(
    TOTP_KEY,
    JSON.stringify({ secret, created: new Date().toISOString() })
  );
  return json({
    ok: true,
    existed: false,
    secret,
    uri: otpauthUri(secret, "admin"),
  });
}

export async function onRequestOptions() {
  return new Response(null, { headers: CORS });
}
