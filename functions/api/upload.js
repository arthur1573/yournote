// Pages Function: receive the debug log from the app and store it into the
// R2 bucket (yournote-logs). Lives on the same origin as the APK downloads
// (yournote-4v0.pages.dev) so it works in mainland-China networks.
// POST /api/upload   -> stores the log, returns its public URL
export async function onRequestPost(context) {
  const { request, env } = context;
  try {
    const filename =
      request.headers.get("X-Filename") || `log-${Date.now()}.log`;
    const safe = filename.replace(/[^a-zA-Z0-9._-]/g, "_");
    const body = await request.arrayBuffer();
    if (!body || body.byteLength === 0) {
      return new Response("empty body", { status: 400 });
    }
    if (body.byteLength > 5 * 1024 * 1024) {
      return new Response("too large", { status: 413 });
    }
    const key = `logs/${safe}`;
    await env.YOURNOTE_LOGS.put(key, body, {
      httpMetadata: { contentType: "text/plain" },
    });
    const publicUrl = `${new URL(request.url).origin}/api/logs/${safe}`;
    return new Response(publicUrl, {
      status: 200,
      headers: {
        "Access-Control-Allow-Origin": "*",
        "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
        "Access-Control-Allow-Headers": "Content-Type, X-Filename",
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
      "Access-Control-Allow-Headers": "Content-Type, X-Filename",
    },
  });
}
