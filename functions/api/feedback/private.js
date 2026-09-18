// Pages Function: admin-only list of PRIVATE feedback items.
// Privacy level lives in the key path (feedback/private/<uuid>).
// Requires ?token=<FEEDBACK_ADMIN_TOKEN>.
//   GET /api/feedback/private?token=xxx
//     -> JSON array: [{ id, t (epoch ms), v }, ...]  newest first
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
    const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/private/", limit: 200 });
    const items = [];
    for (const obj of listed.objects) {
      const id = obj.key.replace(/^feedback\/private\//, "");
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
