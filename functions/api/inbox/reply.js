// Pages Function: send a reply into a user's in-app inbox.
//   POST /api/inbox/reply?token=<FEEDBACK_ADMIN_TOKEN>
//   body: { "install": "<installId>", "feedbackId": "<uuid>", "text": "..." }
//     -> 200 { id, install }
//   The reply lands at inbox/<install>/<uuid>.json, which the app pulls with
//   GET /api/inbox?install=<installId>.
// Admin only: writing here is the developer speaking, so it needs the token.
export async function onRequestPost(context) {
  const { request, env } = context;
  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type",
    "Cache-Control": "no-store",
  };
  const adminToken = env.FEEDBACK_ADMIN_TOKEN;
  const token = new URL(request.url).searchParams.get("token");
  if (!adminToken || !token || token !== adminToken) {
    return new Response("forbidden", { status: 403, headers: cors });
  }

  let body;
  try {
    body = await request.json();
  } catch (e) {
    return new Response("bad json", { status: 400, headers: cors });
  }
  const install = String(body.install || "")
    .trim()
    .replace(/[^a-zA-Z0-9_-]/g, "")
    .slice(0, 40);
  const feedbackId = String(body.feedbackId || "").trim().slice(0, 80);
  const text = String(body.text || "").trim().slice(0, 4000);
  if (!install || !text) {
    return new Response("missing install or text", { status: 400, headers: cors });
  }

  const id = crypto.randomUUID();
  const key = `inbox/${install}/${id}.json`;
  const payload = JSON.stringify({
    t: Date.now(),
    text,
    feedbackId,
    from: "dev",
  });
  try {
    await env.YOURNOTE_LOGS.put(key, payload, {
      httpMetadata: { contentType: "application/json; charset=utf-8" },
    });
    return new Response(JSON.stringify({ id, install }), {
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
