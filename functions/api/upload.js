// Pages Function: receive the debug log or user feedback from the app and
// store it into the R2 bucket (yournote-logs). Lives on the same origin as
// the APK downloads (yournote-4v0.pages.dev) so it works in mainland-China
// networks.
//
//   POST /api/upload  (X-Kind: log, default)
//     -> stores the log, returns its PUBLIC url  /api/logs/<name>
//   POST /api/upload  (X-Kind: feedback)
//     -> stores the feedback under a random id, returns its PRIVATE url
//        /api/feedback/<id>  (requires ?token=FEEDBACK_ADMIN_TOKEN to read)
export async function onRequestPost(context) {
  const { request, env } = context;
  try {
    const kind = (request.headers.get("X-Kind") || "log").trim().toLowerCase();
    const filename =
      request.headers.get("X-Filename") || `log-${Date.now()}.log`;
    const body = await request.arrayBuffer();
    if (!body || body.byteLength === 0) {
      return new Response("empty body", { status: 400 });
    }
    if (body.byteLength > 5 * 1024 * 1024) {
      return new Response("too large", { status: 413 });
    }

    let key;
    let publicUrl;
    if (kind === "feedback") {
      // Private channel: random id, no timestamp/version in the name so it
      // cannot be guessed; readable only with the admin token.
      const id = crypto.randomUUID();
      key = `feedback/${id}`;
      publicUrl = `${new URL(request.url).origin}/api/feedback/${id}`;
    } else {
      const safe = filename.replace(/[^a-zA-Z0-9._-]/g, "_");
      key = `logs/${safe}`;
      publicUrl = `${new URL(request.url).origin}/api/logs/${safe}`;
    }
    await env.YOURNOTE_LOGS.put(key, body, {
      httpMetadata: { contentType: "text/plain" },
    });
    return new Response(publicUrl, {
      status: 200,
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type, X-Filename, X-Kind",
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
      "Access-Control-Allow-Headers": "Content-Type, X-Filename, X-Kind",
    },
  });
}
