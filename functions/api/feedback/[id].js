// Pages Function: read a user-feedback item by its random id.
// Feedback is PUBLIC — the board at /api/feedback lists ids and this
// endpoint serves the plain-text body without any token.
//   GET /api/feedback/<id>
export async function onRequestGet(context) {
  const { env } = context;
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

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, OPTIONS",
    },
  });
}
