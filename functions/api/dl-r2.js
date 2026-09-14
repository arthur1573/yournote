// Dynamic R2 download entry: mirrors /api/dl but redirects to the R2 object
// with a fresh random query parameter each visit. R2 itself does not cache, but
// the changing URL also defeats any browser-side heuristic caching of the
// fixed-name object.
export function onRequest(context) {
  const target = `https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.4.apk?v=${Date.now()}`;
  return new Response(null, {
    status: 302,
    headers: {
      Location: target,
      "Cache-Control": "no-store, no-cache, must-revalidate",
    },
  });
}
