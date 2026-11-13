// Pages Function: list the stored debug logs.
// GET /api/logs  -> JSON { count, logs: [{ key, size, uploaded }] }
// Keys only — bodies stay behind /api/logs/<name>, so this endpoint adds
// discoverability, not new access. Feedback objects live under feedback/ and
// are deliberately not listed here.
export async function onRequestGet(context) {
  const { env } = context;
  const cors = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Cache-Control": "no-store",
  };
  try {
    const logs = [];
    let cursor;
    // Ten pages of 1000 covers 10k objects; the bucket only ever holds the
    // handful of logs a user chose to upload.
    for (let page = 0; page < 10; page++) {
      const listed = await env.YOURNOTE_LOGS.list({
        prefix: "logs/",
        limit: 1000,
        ...(cursor ? { cursor } : {}),
      });
      for (const obj of listed.objects) {
        logs.push({
          key: obj.key.replace(/^logs\//, ""),
          size: obj.size,
          uploaded: obj.uploaded ? new Date(obj.uploaded).toISOString() : null,
        });
      }
      if (!listed.truncated || !listed.cursor) break;
      cursor = listed.cursor;
    }
    logs.sort((a, b) => (b.uploaded || "").localeCompare(a.uploaded || ""));
    return new Response(JSON.stringify({ count: logs.length, logs }), {
      status: 200,
      headers: { "Content-Type": "application/json; charset=utf-8", ...cors },
    });
  } catch (e) {
    return new Response("list failed: " + e.message, { status: 500, headers: cors });
  }
}

export async function onRequestOptions() {
  return new Response(null, {
    headers: {
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Methods": "GET, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    },
  });
}
