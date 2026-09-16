// Pages Function: view a stored debug log by name.
// GET /api/logs/<filename>
// Feedback files (old naming: feedback-*) are PRIVATE: they are refused here
// so stale public links stop working. New feedback lives under /api/feedback/
// which requires the admin token.
export async function onRequestGet(context) {
  const name = context.params.name;
  if (name.startsWith("feedback-")) {
    return new Response("not found", { status: 404 });
  }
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
