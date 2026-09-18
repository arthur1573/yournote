// Pages Function: read a PUBLIC feedback item.
//   GET /api/feedback/public/<uuid>
export async function onRequestGet(context) {
  const { request, env } = context;
  const id = context.params.id;
  const key = `feedback/public/${id}`;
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

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, OPTIONS",
    },
  });
}
