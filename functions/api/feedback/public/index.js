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
    // Developer replies live under feedback/reply/<target>; load them once and
    // attach each to its feedback. A missing reply serialises to null.
    const replyList = await env.YOURNOTE_LOGS.list({ prefix: "feedback/reply/", limit: 200 });
    const replies = {};
    for (const obj of replyList.objects) {
      const rid = obj.key.split("/").pop();
      if (!rid) continue;
      try {
        // list() returns metadata only, not a body stream — fetch the object
        // by key before reading text, otherwise the parse falls back to an
        // empty reply and the wall shows a blank author note.
        const body = await env.YOURNOTE_LOGS.get(obj.key);
        if (!body) continue;
        const data = JSON.parse(await body.text());
        replies[rid] = { t: data.t || null, text: data.text || "" };
      } catch (e) {
        replies[rid] = { t: null, text: "" };
      }
    }

    const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/public/", limit: 200 });
    const items = [];
    for (const obj of listed.objects) {
      // feedback/public/<install>/<github>/<uuid>  (GitHub-linked)
      // feedback/public/<install>/<uuid>          (current)
      // feedback/public/<uuid>                    (older)
      const parts = obj.key.split("/");
      const id = parts[parts.length - 1];
      if (!id) continue;
      const reply = replies[id];
      items.push({
        id,
        t: obj.uploaded ? new Date(obj.uploaded).getTime() : null,
        v: null,
        reply: reply ? reply.text : null,
        replyT: reply ? reply.t : null,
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
