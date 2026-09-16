// Pages Function: read a user-feedback item by its random id.
// PUBLIC items (the default) are served to anyone — the board at
// /api/feedback lists ids and this endpoint serves the plain-text body.
// PRIVATE items (submitted with X-Public: false) require
// ?token=<FEEDBACK_ADMIN_TOKEN>.
//   GET /api/feedback/<id>
//   GET /api/feedback/<id>?token=xxx   (private items)
export async function onRequestGet(context) {
  const { request, env } = context;
  const id = context.params.id;
  const key = `feedback/${id}`;
  const obj = await env.YOURNOTE_LOGS.get(key);
  if (!obj) return new Response("not found", { status: 404 });
  const m = obj.customMetadata || {};
  if (m.p === "1") {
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
