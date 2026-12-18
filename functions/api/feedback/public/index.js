// Pages Function: PUBLIC list of feedback items anyone can read.
// Only objects under `feedback/public/` are listed; the private channel is
// excluded entirely. The per-install id and linked GitHub login live in the
// key path and are deliberately NOT returned here — this board exposes no
// identity marker, only the feedback text and its upload time.
//
//   GET /api/feedback/public
//     -> JSON array: [{ id, t (epoch ms), v }, ...]  newest first
export async function onRequestGet(context) {
  const { env } = context;

  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Cache-Control": "no-store",
  };

  try {
    const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/public/", limit: 200 });
    const items = [];
    for (const obj of listed.objects) {
      // feedback/public/<install>/<github>/<uuid>  (GitHub-linked)
      // feedback/public/<install>/<uuid>          (current)
      // feedback/public/<uuid>                    (older)
      const parts = obj.key.split("/");
      const id = parts[parts.length - 1];
      if (!id) continue;
      items.push({
        id,
        t: obj.uploaded ? new Date(obj.uploaded).getTime() : null,
        v: null,
      });
    }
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
