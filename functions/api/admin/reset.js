// Pages Function: escape hatch — forget the enrolled TOTP secret.
//   POST /api/admin/reset   body: { "confirm": "RESET-2FA" }
//     -> 200 { ok:true, removed:true }
//
// Needs the admin token or a live session plus the literal confirm string, so an
// accidental click cannot wipe your second factor. Use it when you changed
// phones and no longer have the authenticator entry.
import { TOTP_KEY, requireAdmin } from "../_admin.js";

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
  let body = {};
  try {
    body = await request.json();
  } catch (e) {
    body = {};
  }
  if (String(body.confirm || "").trim().toUpperCase() !== "RESET-2FA") {
    return json({ ok: false, reason: "confirm" }, 400);
  }
  await env.YOURNOTE_LOGS.delete(TOTP_KEY);
  return json({ ok: true, removed: true });
}

export async function onRequestOptions() {
  return new Response(null, { headers: CORS });
}
