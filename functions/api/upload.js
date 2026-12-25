// Pages Function: receive the debug log or user feedback from the app and
// store it into the R2 bucket (yournote-logs). Lives on the main project
// origin so it works in mainland-China networks.
//
//   POST /api/upload  (X-Kind: log, default)
//     -> stores the log, returns its PUBLIC url  /api/logs/<name>
//   POST /api/upload  (X-Kind: feedback)
//     -> stores the feedback under a random id (with customMetadata t/v/p for
//        the public board), returns its PUBLIC url /api/feedback/<id>
//        Feedback is PUBLIC by default: anyone can read it via GET /api/feedback
//        (list) and GET /api/feedback/<id> (item).
//        When the app sends X-Public: false, the item is stored as PRIVATE
//        (p=1): it never appears in the board list and reading it requires
//        ?token=FEEDBACK_ADMIN_TOKEN.
// Auto-uploaded debug logs are committed straight to the private notes mirror
// by the app; this endpoint only receives manual logs and feedback.

export async function onRequestPost(context) {
  const { request, env } = context;
  try {
    const kind = (request.headers.get("X-Kind") || "log").trim().toLowerCase();
    const filename =
      request.headers.get("X-Filename") || `log-${Date.now()}.log`;
    const version = (request.headers.get("X-Version") || "").trim();
    const isPublic = (request.headers.get("X-Public") || "true").trim().toLowerCase() !== "false";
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
      // NOTE: R2 customMetadata is NOT reliably persisted by the current
      // Pages Functions runtime, so privacy level lives in the key path:
      //   feedback/public/<uuid>  (public board, readable by anyone)
      //   feedback/private/<uuid> (admin token required to read)
      // Timestamps come from the object's upload time (obj.uploaded).
      const id = crypto.randomUUID();
      const vis = isPublic ? "public" : "private";
      // A random per-install id, sent by the app as X-Install. It carries no
      // hardware or account information -- it only lets the inbox route a
      // developer reply back to the device that filed the feedback. Older
      // clients send nothing and land under "anon".
      const install = (request.headers.get("X-Install") || "")
        .trim()
        .replace(/[^a-zA-Z0-9_-]/g, "")
        .slice(0, 40) || "anon";
      // Optional GitHub login the user linked from the feedback dialog.
      // installId changes on reinstall, so this is the only durable way to
      // tell that two reports came from the same person.
      const github = (request.headers.get("X-Github") || "")
        .trim()
        .replace(/[^a-zA-Z0-9_-]/g, "")
        .slice(0, 39);
      key = github
        ? `feedback/${vis}/${install}/${github}/${id}`
        : `feedback/${vis}/${install}/${id}`;
      publicUrl = `${new URL(request.url).origin}/api/feedback/${vis}/${id}`;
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
        "Access-Control-Allow-Headers": "Content-Type, X-Filename, X-Kind, X-Version, X-Public, X-Install, X-Github",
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
      "Access-Control-Allow-Headers": "Content-Type, X-Filename, X-Kind, X-Version, X-Public, X-Install",
    },
  });
}
