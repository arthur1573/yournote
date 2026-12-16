// Pages Function: ruanyifeng blog feed relay.
//
// The blog's atom.xml can be unreachable / DNS-poisoned on the device network,
// so the app cannot fetch it directly. This function runs on the Cloudflare
// edge, pulls the Atom feed, and passes the XML through unchanged. The app's
// existing RSS/Atom parser reads it as a normal multi-entry feed (full posts,
// not a single teaser), so this relay only bridges the network hop.
//
// It is a fixed two-hop relay to one site, not an open proxy.

const FEED_URL = "https://www.ruanyifeng.com/blog/atom.xml";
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
      headers: { "User-Agent": UA, Accept: "application/atom+xml, application/rss+xml, application/xml;q=0.9, */*;q=0.5" },
    });
    if (!res.ok) throw new Error("feed HTTP " + res.status);
    const xml = await res.text();
    const trimmed = xml.trimStart();
    if (!trimmed.startsWith("<?xml") && !trimmed.includes("<feed") && !trimmed.includes("<rss")) {
      throw new Error("upstream did not return a feed");
    }
    return new Response(xml, {
      headers: { ...CORS, "Content-Type": "application/atom+xml; charset=utf-8" },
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
      "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
      "Access-Control-Allow-Headers": "Content-Type",
    },
  });
}
