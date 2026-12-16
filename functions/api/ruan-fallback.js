// Pages Function: ruanyifeng blog feedburner mirror relay (fallback source).
//
// feedburner.com is unreachable / DNS-poisoned on the device network, so this
// mirror is pulled on the Cloudflare edge and the RSS/Atom XML is passed
// through unchanged. The app's existing RSS/Atom parser reads it as a normal
// multi-entry feed. It is a fixed two-hop relay to one source, not an open proxy.

const FEED_URL = "http://feeds.feedburner.com/ruanyifeng";
const UA =
  "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) " +
  "Chrome/124.0 Mobile Safari/537.36 yournote/1.0";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Cache-Control": "no-store",
};

export async function onRequestGet(context) {
  try {
    const res = await fetch(FEED_URL, {
      headers: { "User-Agent": UA, Accept: "application/rss+xml, application/atom+xml, application/xml;q=0.9, */*;q=0.5" },
    });
    if (!res.ok) throw new Error("feed HTTP " + res.status);
    const xml = await res.text();
    const trimmed = xml.trimStart();
    if (!trimmed.startsWith("<?xml") && !trimmed.includes("<feed") && !trimmed.includes("<rss")) {
      throw new Error("upstream did not return a feed");
    }
    return new Response(xml, {
      headers: { ...CORS, "Content-Type": "application/rss+xml; charset=utf-8" },
    });
  } catch (e) {
    return new Response(
      JSON.stringify({ error: e.message || "relay failed" }),
      { status: 502, headers: { ...CORS, "Content-Type": "application/json; charset=utf-8" } }
    );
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
