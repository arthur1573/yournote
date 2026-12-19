// Pages Function: developer (admin) reply to a feedback item on the public board.
//
//   POST /api/feedback/reply   (X-Admin-Token: <FEEDBACK_ADMIN_TOKEN> or ?session=)
//   body: { "target": "<feedback uuid>", "text": "..." }
//     -> 200 { id: "<target>" }
//
// A reply is a single per-feedback note: a new reply overwrites the previous
// one. An empty text clears the reply. Replies live under `feedback/reply/`,
// separate from `feedback/public|private/`, so they never show up as feedback.
// Admin only: this is the developer speaking, so it needs the admin token/session.
import { requireAdmin } from "../_admin.js";

export async function onRequestPost(context) {
  const { request, env } = context;
  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, X-Admin-Token",
    "Cache-Control": "no-store",
  };
  if (!(await requireAdmin(request, env))) {
    return new Response("forbidden", { status: 403, headers: cors });
  }

  let body;
  try {
    body = await request.json();
  } catch (e) {
    return new Response("bad json", { status: 400, headers: cors });
  }

  const target = String(body.target || "")
    .trim()
    .replace(/[^a-zA-Z0-9_-]/g, "")
    .slice(0, 80);
  const text = String(body.text || "").trim().slice(0, 4000);
  if (!target) {
    return new Response("missing target", { status: 400, headers: cors });
  }

  // The target must be an existing feedback item; otherwise we would mint a
  // reply key for a non-existent id.
  const listed = await env.YOURNOTE_LOGS.list({ prefix: "feedback/", limit: 200 });
  const exists = (listed.objects || []).some(
    (o) => o.key === `feedback/${target}` || o.key.endsWith("/" + target)
  );
  if (!exists) {
    return new Response("target not found", { status: 404, headers: cors });
  }

  const key = `feedback/reply/${target}`;
  try {
    if (!text) {
      await env.YOURNOTE_LOGS.delete(key);
    } else {
      const payload = JSON.stringify({ t: Date.now(), text });
      await env.YOURNOTE_LOGS.put(key, payload, {
        httpMetadata: { contentType: "application/json; charset=utf-8" },
      });
    }
    return new Response(JSON.stringify({ id: target }), {
      status: 200,
      headers: { ...cors, "Content-Type": "application/json; charset=utf-8" },
    });
  } catch (e) {
    return new Response("write failed: " + e.message, { status: 500, headers: cors });
  }
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, X-Admin-Token",
    },
  });
}
