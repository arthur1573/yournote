// Dynamic R2 download entry: mirrors /api/dl but redirects to the R2 public
// object URL with a fresh timestamp query each visit. R2 itself does not
// cache, but the changing URL also defeats any browser-side heuristic caching
// of the fixed-name object.
export async function onRequest(context) {
  const R2_PUBLIC_BASE = "https://pub-a307354ef46d491a977537361a335951.r2.dev";
  let name = "yournote-0.4.apk"; // fallback if the bucket is unreachable
  try {
    const list = await context.env.YOURNOTE_APK.list({ prefix: "yournote-" });
    const apks = (list.objects || [])
      .filter((o) => o.key.endsWith(".apk") && !o.key.includes("latest"))
      .sort((a, b) => (b.uploaded || 0) - (a.uploaded || 0));
    if (apks.length > 0) name = apks[0].key;
  } catch (e) {
    // fall through to the fallback name
  }
  const target = `${R2_PUBLIC_BASE}/${name}?v=${Date.now()}`;
  return new Response(null, {
    status: 302,
    headers: {
      Location: target,
      "Cache-Control": "no-store, no-cache, must-revalidate",
    },
  });
}
