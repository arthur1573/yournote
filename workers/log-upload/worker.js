// Log upload proxy: receives the debug log file from the YourNote app and
// stores it into the Cloudflare R2 bucket. The app never holds R2 credentials;
// it only talks to this public Worker endpoint.
//
// Routes:
//   POST /upload            store a log, returns its public URL
//   GET  /logs/<filename>   fetch a stored log (for the user to view)
export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, {
        headers: {
          "Access-Control-Allow-Origin": "*",
          "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
          "Access-Control-Allow-Headers": "Content-Type, X-Filename",
        },
      });
    }

    // View a stored log.
    if (request.method === "GET" && url.pathname.startsWith("/logs/")) {
      const key = url.pathname.slice("/logs/".length);
      const obj = await env.YOURNOTE_LOGS.get(key);
      if (!obj) return new Response("not found", { status: 404 });
      const text = await obj.text();
      return new Response(text, {
        headers: {
          "Content-Type": "text/plain; charset=utf-8",
          "Access-Control-Allow-Origin": "*",
          "Cache-Control": "no-store",
        },
      });
    }

    // Store a log.
    if (request.method === "POST" && url.pathname === "/upload") {
      try {
        const filename =
          request.headers.get("X-Filename") || `log-${Date.now()}.log`;
        const safe = filename.replace(/[^a-zA-Z0-9._-]/g, "_");
        const body = await request.arrayBuffer();
        if (body.byteLength === 0) {
          return new Response("empty body", { status: 400 });
        }
        if (body.byteLength > 5 * 1024 * 1024) {
          return new Response("too large", { status: 413 });
        }
        const key = `logs/${safe}`;
        await env.YOURNOTE_LOGS.put(key, body, {
          httpMetadata: { contentType: "text/plain" },
        });
        const publicUrl = `${url.origin}/logs/${safe}`;
        return new Response(publicUrl, {
          status: 200,
          headers: { "Access-Control-Allow-Origin": "*" },
        });
      } catch (e) {
        return new Response("upload failed: " + e.message, { status: 500 });
      }
    }

    return new Response("not found", { status: 404 });
  },
};
