// Pages Function: admin-only list of ALL feedback items (public + private).
// Privacy level comes from the key path (feedback/public|private/<uuid>);
// timestamps come from the object upload time (obj.uploaded).
// Requires ?token=<FEEDBACK_ADMIN_TOKEN>.
//   GET /api/feedback/all?token=xxx
//     -> JSON array: [{ id, t (epoch ms), v, p (0|1) }, ...]  newest first
import { requireAdmin } from "../_admin.js";

export async function onRequestGet(context) {
  const { request, env } = context;
  // Accepts ?adminraw token (automation) or ?session= (browser console).
  if (!(await requireAdmin(request, env))) {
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
      // feedback/public|private/<install>/<github>/<uuid>  (GitHub-linked)
      // feedback/public|private/<install>/<uuid>            (current)
      // feedback/public|private/<uuid>                      (older)
      // feedback/<uuid>                                     (legacy)
      const parts = obj.key.split("/");
      let vis = "public";
      let install = "anon";
      let github = null;
      let id = "";
      if (parts.length >= 5) {
        vis = parts[1];
        install = parts[2];
        github = parts[3];
        id = parts[4];
      } else if (parts.length === 4) {
        vis = parts[1];
        install = parts[2];
        id = parts[3];
      } else if (parts.length === 3) {
        vis = parts[1];
        id = parts[2];
      } else {
        id = parts[1];
      }
      items.push({
        id,
        t: obj.uploaded ? new Date(obj.uploaded).getTime() : null,
        v: null, // version was previously stored in customMetadata (unreliable); keep null
        p: vis === "private" ? "1" : "0",
        // Per-install id: two feedbacks from the same device share this value,
        // which is how a repeat report is recognised. "anon" = older clients.
        i: install,
        // GitHub login when the user opted in. Survives reinstalls, unlike i.
        g: github,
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
