// Pages Function: read a user-feedback item by its random id.
// Keys live at feedback/public/<id>, feedback/private/<id>, or (older items)
// feedback/<id>, so probe all three -- otherwise a private item is
// unreachable even with the admin token.
//   GET /api/feedback/<id>              (public items)
//   GET /api/feedback/<id>?token=xxx    (also unlocks private items)
export async function onRequestGet(context) {
  const { request, env } = context;
  const id = context.params.id;

  let obj = await env.YOURNOTE_LOGS.get(`feedback/${id}`);
  if (!obj) obj = await env.YOURNOTE_LOGS.get(`feedback/public/${id}`);
  if (!obj) obj = await env.YOURNOTE_LOGS.get(`feedback/private/${id}`);
  if (!obj) return new Response("not found", { status: 404 });

  const m = obj.customMetadata || {};
  const isPrivate =
    m.p === "1" || String(obj.key || "").startsWith("feedback/private/");
  if (isPrivate) {
    const adminToken = env.FEEDBACK_ADMIN_TOKEN;
    const token = new URL(request.url).searchParams.get("token");
    if (!adminToken || !token || token !== adminToken) {
      return new Response("forbidden", { status: 403 });
    }
  }
  return new Response(await obj.text(), {
    headers: {
      "Content-Type": "text/plain; charset=utf-8",
      "Cache-Control": "no-store",
      "Access-Control-Allow-Origin": "*",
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
