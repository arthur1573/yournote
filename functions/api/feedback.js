// Pages Function: public feedback board — list all user-submitted feedback,
// newest first. Anyone can call this; no token required.
//
//   GET /api/feedback?limit=100
//     -> JSON array: [{ id, t (epoch ms), v (app version) }, ...]
//        (bodies are fetched per item via GET /api/feedback/<id>)
export async function onRequestGet(context) {
  const { request, env } = context;
  const url = new URL(request.url);
  const limitRaw = parseInt(url.searchParams.get("limit") || "100", 10);
  const limit = Math.min(Math.max(limitRaw || 100, 1), 200);

  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Cache-Control": "no-store",
  };

  try {
    const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/", limit });
    const items = [];
    for (const obj of listed.objects) {
      const m = obj.customMetadata || {};
      // Private items (p=1) never appear on the public board.
      if (m.p === "1") continue;
      const id = obj.key.replace(/^feedback\//, "");
      items.push({
        id,
        t: m.t ? Number(m.t) : null,
        v: m.v || null,
      });
    }
    // Newest first; items without a timestamp go last.
    items.sort((a, b) => {
      if (a.t === null && b.t === null) return 0;
      if (a.t === null) return 1;
      if (b.t === null) return -1;
      return b.t - a.t;
    });
    return new Response(JSON.stringify(items), {
      headers: { ...cors, "Content-Type": "application/json; charset=utf-8" },
    });
  } catch (e) {
    return new Response(JSON.stringify({ error: e.message }), {
      status: 500,
      headers: { ...cors, "Content-Type": "application/json; charset=utf-8" },
    });
  }
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, OPTIONS",
    },
  });
}
