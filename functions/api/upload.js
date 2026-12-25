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
// Per-install rollback for private auto-uploaded logs: keep the newest
// MAX_KEEP and drop anything older than MAX_AGE. Runs on each upload because
// this Pages project has no scheduled Worker.
const AUTO_LOGS_MAX_KEEP = 10;
const AUTO_LOGS_MAX_AGE_MS = 30 * 24 * 60 * 60 * 1000;

async function pruneAutoLogs(env, install) {
  try {
    const prefix = `logs/auto/${install}/`;
    const listed = await env.YOURNOTE_LOGS.list({ prefix, limit: 1000 });
    const objects = listed.objects || [];
    const now = Date.now();
    const sorted = objects
      .map((o) => ({ key: o.key, uploaded: o.uploaded ? Date.parse(o.uploaded) : 0 }))
      .sort((a, b) => b.uploaded - a.uploaded);
    const doomed = sorted
      .map((o, i) => ({ ...o, rank: i }))
      .filter((o) => o.rank >= AUTO_LOGS_MAX_KEEP || (o.uploaded && now - o.uploaded > AUTO_LOGS_MAX_AGE_MS))
      .map((o) => o.key);
    for (const key of doomed) {
      await env.YOURNOTE_LOGS.delete(key);
    }
  } catch (e) {
    // Pruning must never break the upload: leave the stale objects for the
    // next run rather than failing the request.
  }
}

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
    } else if (kind === "log-auto") {
      // Private auto-uploaded debug log. The path itself carries the per-install
      // id so the matching reader can check "same device" without a session:
      //   logs/auto/<install>/<github-or-anon>/<file>
      // Only the uploader (same install id) and the admin can read it; see
      // api/logs/auto/[[path]].js.
      const install = (request.headers.get("X-Install") || "")
        .trim()
        .replace(/[^a-zA-Z0-9_-]/g, "")
        .slice(0, 40) || "anon";
      const github = (request.headers.get("X-Github") || "")
        .trim()
        .replace(/[^a-zA-Z0-9_-]/g, "")
        .slice(0, 39) || "anon";
      const stamp = new Date()
        .toISOString()
        .replace(/[-:T]/g, "")
        .slice(0, 14);
      const file = `yournote-auto-${stamp}-${crypto.randomUUID().slice(0, 8)}.log`;
      key = `logs/auto/${install}/${github}/${file}`;
      // The link carries the install id as a query param so the uploader can
      // open it in a browser without sending the X-Install header; the random
      // per-install id and the random file suffix make the link unguessable.
      publicUrl = `${new URL(request.url).origin}/api/logs/auto/${install}/${github}/${file}?install=${install}`;
      await env.YOURNOTE_LOGS.put(key, body, {
        httpMetadata: { contentType: "text/plain" },
      });
      // Roll the per-install history: keep the newest N and drop anything
      // older than the retention window. There is no scheduled Worker in this
      // Pages project, so pruning rides on each upload.
      await pruneAutoLogs(env, install);
      return new Response(publicUrl, {
        status: 200,
        headers: {
          "Access-Control-Allow-Origin": "*",
          "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
          "Access-Control-Allow-Headers": "Content-Type, X-Filename, X-Kind, X-Version, X-Public, X-Install, X-Github",
        },
      });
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
