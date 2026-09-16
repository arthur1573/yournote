// Pages Function: read a user-feedback item by its random id.
// Feedback is PRIVATE: reading requires ?token=<FEEDBACK_ADMIN_TOKEN>,
// the admin token configured on the Pages project (never hard-coded).
//   GET /api/feedback/<id>?token=xxx
export async function onRequestGet(context) {
  const { request, env } = context;
  const adminToken = env.FEEDBACK_ADMIN_TOKEN;
  if (!adminToken) {
    // No token configured -> channel is effectively disabled.
    return new Response("not found", { status: 404 });
  }
  const url = new URL(request.url);
  const token = url.searchParams.get("token");
  if (!token || token !== adminToken) {
    return new Response("forbidden", { status: 403 });
  }
  const id = context.params.id;
  const key = `feedback/${id}`;
  const obj = await env.YOURNOTE_LOGS.get(key);
  if (!obj) return new Response("not found", { status: 404 });
  return new Response(await obj.text(), {
    headers: {
      "Content-Type": "text/plain; charset=utf-8",
      "Cache-Control": "no-store",
      "Access-Control-Allow-Origin": "*",
    },
  });
}
