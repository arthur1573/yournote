// Pages Function: view a stored debug log by name.
// GET /api/logs/<filename>
export async function onRequestGet(context) {
  const name = context.params.name;
  const key = `logs/${name}`;
  const obj = await context.env.YOURNOTE_LOGS.get(key);
  if (!obj) return new Response("not found", { status: 404 });
  return new Response(await obj.text(), {
    headers: {
      "Content-Type": "text/plain; charset=utf-8",
      "Cache-Control": "no-store",
      "Access-Control-Allow-Origin": "*",
    },
  });
}
