// Pages Function: receive the debug log or user feedback from the app and
// store it into the R2 bucket (yournote-logs). Lives on the same origin as
// the APK downloads (yournote-4v0.pages.dev) so it works in mainland-China
// networks.
//
//   POST /api/upload  (X-Kind: log, default)
//     -> stores the log, returns its PUBLIC url  /api/logs/<name>
//   POST /api/upload  (X-Kind: feedback)
//     -> stores the feedback under a random id (with customMetadata t/v for
//        the public board), returns its PUBLIC url /api/feedback/<id>
//        Feedback is now PUBLIC: anyone can read it via GET /api/feedback
//        (list) and GET /api/feedback/<id> (item).
export async function onRequestPost(context) {
  const { request, env } = context;
  try {
    const kind = (request.headers.get("X-Kind") || "log").trim().toLowerCase();
    const filename =
      request.headers.get("X-Filename") || `log-${Date.now()}.log`;
    const version = (request.headers.get("X-Version") || "").trim();
    const body = await request.arrayBuffer();
    if (!body || body.byteLength === 0) {
      return new Response("empty body", { status: 400 });
    }
    if (body.byteLength > 5 * 1024 * 1024) {
      return new Response("too large", { status: 413 });
    }

    let key;
    let publicUrl;
    let meta;
    if (kind === "feedback") {
      // Public board: random id, timestamp + app version stored as
      // customMetadata so the list endpoint needs no per-item reads.
      const id = crypto.randomUUID();
      key = `feedback/${id}`;
      publicUrl = `${new URL(request.url).origin}/api/feedback/${id}`;
      meta = { t: String(Date.now()), v: version || "unknown" };
    } else {
      const safe = filename.replace(/[^a-zA-Z0-9._-]/g, "_");
      key = `logs/${safe}`;
      publicUrl = `${new URL(request.url).origin}/api/logs/${safe}`;
    }
    await env.YOURNOTE_LOGS.put(key, body, {
      httpMetadata: { contentType: "text/plain" },
      customMetadata: meta,
    });
    return new Response(publicUrl, {
      status: 200,
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type, X-Filename, X-Kind, X-Version",
      },
    });
  } catch (e) {
    return new Response("upload failed: " + e.message, { status: 500 });
  }
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type, X-Filename, X-Kind, X-Version",
    },
  });
}
