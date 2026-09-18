// Pages Function: admin-only list of ALL feedback items (public p=0 and
// private p=1). Used by the mail-notifier cron: it lists everything once,
// diffs against a saved timestamp, then reads the new bodies via
// GET /api/feedback/<id>?token=xxx.
// Requires ?token=<FEEDBACK_ADMIN_TOKEN>.
//   GET /api/feedback/all?token=xxx
//     -> JSON array: [{ id, t (epoch ms), v (app version), p (0|1) }, ...]
export async function onRequestGet(context) {
  const { request, env } = context;
  const adminToken = env.FEEDBACK_ADMIN_TOKEN;
  const token = new URL(request.url).searchParams.get("token");
  if (!adminToken || !token || token !== adminToken) {
    return new Response("forbidden", { status: 403 });
  }

  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Cache-Control": "no-store",
  };

  try {
    const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/", limit: 200 });
    const items = [];
    for (const obj of listed.objects) {
      const m = obj.customMetadata || {};
      const id = obj.key.replace(/^feedback\//, "");
      items.push({
        id,
        t: m.t ? Number(m.t) : null,
        v: m.v || null,
        p: m.p || "0",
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
