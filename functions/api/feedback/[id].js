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
  // Current layout puts the per-install id in the path
  // (feedback/<vis>/<install>/<uuid>), so the id alone no longer addresses the
  // object. Listing the prefix is cheap here -- feedback volume is tens of
  // objects, not thousands.
  let key = obj ? obj.key : "";
  if (!obj) {
    const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/", limit: 200 });
    const found = (listed.objects || []).find((o) => o.key.endsWith("/" + id));
    if (found) {
      key = found.key;
      obj = await env.YOURNOTE_LOGS.get(key);
    }
  }
  if (!obj) return new Response("not found", { status: 404 });

  const m = obj.customMetadata || {};
  const isPrivate =
    m.p === "1" ||
    String(key || obj.key || "").startsWith("feedback/private/") ||
    (String(key || obj.key || "").split("/")[1] === "private");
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
