// Pages Function: ruanyifeng.com Atom feed relay.
//
// The blog sits behind Cloudflare, which challenges plain app clients (mobile
// networks and the app's HttpURLConnection UA) and answers 403. This edge
// function re-fetches the feed from the Cloudflare data center and returns the
// original Atom XML verbatim, so the app's standard Atom parser is unchanged.
//
// It is a fixed relay to one hard-coded feed, not an open proxy.

const FEED_URL = "https://www.ruanyifeng.com/blog/atom.xml";

const UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
  "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Cache-Control": "no-store",
};

export async function onRequestGet() {
  try {
    const res = await fetch(FEED_URL, {
      headers: {
        "User-Agent": UA,
        "Accept": "application/rss+xml, application/atom+xml, application/xml, text/xml, */*",
        "Accept-Language": "zh-CN,zh;q=0.9",
        "Referer": "https://www.ruanyifeng.com/blog/",
      },
      redirect: "follow",
    });
    if (!res.ok) throw new Error("upstream HTTP " + res.status);

    const text = await res.text();
    if (!text.includes("<feed") && !text.includes("<rss")) {
      throw new Error("upstream returned a challenge page");
    }
    return new Response(text, {
      headers: { ...CORS, "Content-Type": "application/atom+xml; charset=utf-8" },
    });
  } catch (e) {
    return new Response(
      JSON.stringify({ error: e && e.message ? e.message : "relay failed" }),
      { status: 502, headers: CORS }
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
