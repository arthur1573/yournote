// Pages Function: send one message to every install that ever opens the app.
//   POST /api/inbox/broadcast?token=<FEEDBACK_ADMIN_TOKEN>
//   body: { "text": "..." }
//     -> 200 { id }
//   The message lands at inbox/_all/<uuid>.json. /api/inbox merges that prefix
//   into every device's list, so no per-install write is needed — which is the
//   point: devices are never enumerated, the server does not need to know them.
// Admin only: this speaks to the whole user base.
import { requireAdmin } from "../_admin.js";

export async function onRequestPost(context) {
  const { request, env } = context;
  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type",
    "Cache-Control": "no-store",
  };
  if (!(await requireAdmin(request, env))) {
    return new Response("forbidden", { status: 403, headers: cors });
  }

  let body;
  try {
    body = await request.json();
  } catch (e) {
    return new Response("bad json", { status: 400, headers: cors });
  }
  const text = String(body.text || "").trim().slice(0, 4000);
  if (!text) {
    return new Response("missing text", { status: 400, headers: cors });
  }

  const id = crypto.randomUUID();
  const key = `inbox/_all/${id}.json`;
  const payload = JSON.stringify({
    t: Date.now(),
    text,
    from: "dev",
  });
  try {
    await env.YOURNOTE_LOGS.put(key, payload, {
      httpMetadata: { contentType: "application/json; charset=utf-8" },
    });
    return new Response(JSON.stringify({ id }), {
      status: 200,
      headers: { ...cors, "Content-Type": "application/json; charset=utf-8" },
    });
  } catch (e) {
    return new Response("write failed: " + e.message, { status: 500, headers: cors });
  }
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    },
  });
}
