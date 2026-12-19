// Pages Function: read a PUBLIC feedback item.
// Current layout puts the per-install id (and optional GitHub login) in the
// path: feedback/public/<install>/<id>, or feedback/public/<install>/<github>/<id>.
// The id alone does not address the object, so after a direct get misses,
// list the public prefix and match the last path segment.
//   GET /api/feedback/public/<uuid>
export async function onRequestGet(context) {
  const { env } = context;
  const id = context.params.id;
  let obj = await env.YOURNOTE_LOGS.get(`feedback/public/${id}`);
  if (!obj) {
    const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/public/", limit: 200 });
    const found = (listed.objects || []).find((o) => o.key.endsWith("/" + id));
    if (found) obj = await env.YOURNOTE_LOGS.get(found.key);
  }
  if (!obj) return new Response("not found", { status: 404 });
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
