// Pages Function: read a PRIVATE feedback item (requires admin token).
//   GET /api/feedback/private/<uuid>?token=xxx
export async function onRequestGet(context) {
  const { request, env } = context;
  const id = context.params.id;
  const key = `feedback/private/${id}`;
  const obj = await env.YOURNOTE_LOGS.get(key);
  if (!obj) return new Response("not found", { status: 404 });
  const adminToken = env.FEEDBACK_ADMIN_TOKEN;
  const token = new URL(request.url).searchParams.get("token");
  if (!adminToken || !token || token !== adminToken) {
    return new Response("forbidden", { status: 403 });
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
