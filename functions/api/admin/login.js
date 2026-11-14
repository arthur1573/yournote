// Pages Function: two-step login for the admin console.
//   POST /api/admin/login  body: { "token": "...", "code": "123456" }
//     -> 200 { ok:true, session, exp, totp }   session = short-lived HMAC token
//     -> 403 { ok:false, reason:"token" | "code" }
//
// Step 1 is FEEDBACK_ADMIN_TOKEN, step 2 is a TOTP from an authenticator app.
// If no TOTP secret has been enrolled yet the server falls back to step 1 only
// and reports totp:false, so the console can prompt you to turn 2FA on.
import {
  readTotpSecret,
  signSession,
  verifyTotp,
} from "../_admin.js";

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
  let body;
  try {
    body = await request.json();
  } catch (e) {
    return json({ ok: false, reason: "json" }, 400);
  }

  const adminToken = env.FEEDBACK_ADMIN_TOKEN;
  const token = String(body.token || "");
  if (!adminToken || token !== adminToken) {
    return json({ ok: false, reason: "token" }, 403);
  }

  const secret = await readTotpSecret(env);
  if (secret) {
    const code = String(body.code || "");
    if (!(await verifyTotp(secret, code))) {
      return json({ ok: false, reason: "code" }, 403);
    }
  }

  const exp = Date.now() + 2 * 60 * 60 * 1000;
  const session = await signSession(env, exp);
  return json({ ok: true, session, exp, totp: Boolean(secret) });
}

export async function onRequestOptions() {
  return new Response(null, { headers: CORS });
}
