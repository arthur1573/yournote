// Dynamic download entry: every request 302-redirects to the APK with a fresh
// random query parameter, so the final URL differs on each visit. Combined with
// Cache-Control: no-store on this redirect, browsers can never serve a cached
// copy of an older APK — the user can bookmark one link and always get the
// latest, complete build.
export function onRequest(context) {
  const base = new URL(context.request.url);
  // Fixed-name file keeps every redirect pointing at the same current APK.
  const target = `${base.origin}/yournote-0.4.apk?v=${Date.now()}`;
  return new Response(null, {
    status: 302,
    headers: {
      Location: target,
      "Cache-Control": "no-store, no-cache, must-revalidate",
    },
  });
}
