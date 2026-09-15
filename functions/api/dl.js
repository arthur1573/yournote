// Dynamic download entry: every request 302-redirects to the newest
// yournote-*.apk found in the R2 APK bucket, with a fresh timestamp query so
// the final URL differs on each visit. Combined with Cache-Control: no-store
// on this redirect, browsers can never serve a cached copy of an older APK —
// the user can bookmark one link and always get the latest, complete build.
export async function onRequest(context) {
  const base = new URL(context.request.url);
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
  const target = `${base.origin}/${name}?v=${Date.now()}`;
  return new Response(null, {
    status: 302,
    headers: {
      Location: target,
      "Cache-Control": "no-store, no-cache, must-revalidate",
    },
  });
}
