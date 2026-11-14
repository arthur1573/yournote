// Pages Function: the in-app inbox ("站内信").
//
// Developer replies to user feedback are written by /api/inbox/reply into
// inbox/<install>/<uuid>.json, and the app pulls them back by its own random
// install id:
//   GET /api/inbox?install=<installId>
//     -> { count, items:[{ id, t, text, feedbackId, from }] }  newest first
//
// No admin token here on purpose: the install id is a random UUID generated on
// the device and never printed in the app UI, so it behaves like an unguessable
// private link. Reading one device's messages requires already knowing that id.
export async function onRequestGet(context) {
  const { request, env } = context;
  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Cache-Control": "no-store",
  };
  const install = (new URL(request.url).searchParams.get("install") || "")
    .trim()
    .replace(/[^a-zA-Z0-9_-]/g, "")
    .slice(0, 40);
  if (!install) {
    return new Response("missing install", { status: 400, headers: cors });
  }
  try {
    const listed = await env.YOURNOTE_LOGS.list({ prefix: `inbox/${install}/`, limit: 100 });
    const items = [];
    for (const o of listed.objects || []) {
      if (!o.key.endsWith(".json")) continue;
      const obj = await env.YOURNOTE_LOGS.get(o.key);
      if (!obj) continue;
      try {
        const j = JSON.parse(await obj.text());
        items.push({
          id: (o.key.split("/").pop() || "").replace(/\.json$/, ""),
          t: typeof j.t === "number" ? j.t : o.uploaded ? new Date(o.uploaded).getTime() : null,
          text: typeof j.text === "string" ? j.text : "",
          feedbackId: typeof j.feedbackId === "string" ? j.feedbackId : "",
          from: typeof j.from === "string" ? j.from : "dev",
        });
      } catch (e) {
        // A half-written object should never break the whole inbox.
      }
    }
    // Broadcast: one object under inbox/_all/ reaches every install, including
    // devices this server has never heard from. Merged in at read time so no
    // fan-out write per device is needed.
    try {
      const broad = await env.YOURNOTE_LOGS.list({ prefix: "inbox/_all/", limit: 50 });
      for (const o of broad.objects || []) {
        if (!o.key.endsWith(".json")) continue;
        const obj = await env.YOURNOTE_LOGS.get(o.key);
        if (!obj) continue;
        try {
          const j = JSON.parse(await obj.text());
          items.push({
            id: (o.key.split("/").pop() || "").replace(/\.json$/, ""),
            t: typeof j.t === "number" ? j.t : null,
            text: typeof j.text === "string" ? j.text : "",
            feedbackId: "",
            from: typeof j.from === "string" ? j.from : "dev",
            broadcast: true,
          });
        } catch (e) {
          // Same rule as per-install messages: one bad object is skipped.
        }
      }
    } catch (e) {
      // A broadcast read failure must not hide the device's own messages.
    }
    items.sort((a, b) => (b.t || 0) - (a.t || 0));
    return new Response(JSON.stringify({ count: items.length, items }), {
      headers: { ...cors, "Content-Type": "application/json; charset=utf-8" },
    });
  } catch (e) {
    return new Response(JSON.stringify({ count: 0, items: [], error: e.message }), {
      headers: { ...cors, "Content-Type": "application/json; charset=utf-8" },
    });
  }
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    },
  });
}
