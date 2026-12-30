// Pages Function: relay read-only Gmail inbox access to the app.
//
//   GET /api/gmail/messages
//     -> { articles: [ { title, link, summary, contentHtml } ] }
//
// The Google OAuth trio lives in the owner's private notes repository (Pages
// secrets are only a fallback); the app sends no Google credential. Only the
// most recent N messages are pulled, and only metadata (From / Subject / Date /
// snippet) is returned. Verification codes are detected on the device side by
// the app's own extractor.

import { CORS, readCredentials, accessTokenFromRefresh, requireAdminGithub } from "./_lib.js";

const GMAIL_BASE = "https://gmail.googleapis.com/gmail/v1/users/me";
const MAX_MESSAGES = 20;

/** Minimal RFC 2047 decoder (=?charset?b/q?text?=) for header values. */
function decodeHeader(text) {
  return String(text || "").replace(
    /=\?([^?]+)\?([BbQq])\?([^?]*)\?=/g,
    (_, cs, enc, data) => {
      let bytes;
      try {
        if (enc.toLowerCase() === "b") {
          bytes = Uint8Array.from(atob(data), (c) => c.charCodeAt(0));
        } else {
          const q = data.replace(/_\u00A0?/g, " ");
          bytes = Uint8Array.from(
            q.replace(/=([0-9A-Fa-f]{2})/g, (_, h) =>
              String.fromCharCode(parseInt(h, 16))
            ),
            (c) => c.charCodeAt(0)
          );
        }
        return new TextDecoder(cs.toLowerCase()).decode(bytes);
      } catch (e) {
        return data;
      }
    }
  );
}

function header(headers, name) {
  const target = name.toLowerCase();
  const hit = (headers || []).find((h) => (h.name || "").toLowerCase() === target);
  return decodeHeader(hit ? hit.value : "");
}

/** Display name first, falling back to the bare address. */
function senderOf(from) {
  const m = from.match(/^\s*"?([^"<]+?)"?\s*<([^>]+)>/);
  if (m) return m[1].trim() || m[2].trim();
  return from.trim();
}

export async function onRequestGet(context) {
  const { request, env } = context;

  // Gate behind the admin GitHub login: the relay exposes the owner's recent
  // mail metadata, so an unauthenticated request must get a 403, not a list.
  const gate = await requireAdminGithub(request, env);
  if (!gate.ok) {
    return new Response(JSON.stringify({ articles: [], error: "forbidden" }), {
      status: 403,
      headers: { ...CORS, "Content-Type": "application/json; charset=utf-8" },
    });
  }

  // Credential trio: private notes repository first, Pages secrets as fallback.
  const creds = await readCredentials(env, gate.token, gate.login);
  if (!creds) {
    return new Response(JSON.stringify({ articles: [], error: "not-configured" }), {
      status: 502,
      headers: { ...CORS, "Content-Type": "application/json; charset=utf-8" },
    });
  }

  const access = await accessTokenFromRefresh(creds);
  if (!access) {
    return new Response(JSON.stringify({ articles: [], error: "token-expired" }), {
      status: 502,
      headers: { ...CORS, "Content-Type": "application/json; charset=utf-8" },
    });
  }

  const auth = { Authorization: `Bearer ${access}` };

  try {
    const listRes = await fetch(
      `${GMAIL_BASE}/messages?maxResults=${MAX_MESSAGES}`,
      { headers: auth }
    );
    if (!listRes.ok) throw new Error("list HTTP " + listRes.status);
    const list = await listRes.json().catch(() => ({}));
    const messages = Array.isArray(list.messages) ? list.messages : [];

    const articles = [];
    for (const m of messages) {
      const detailRes = await fetch(
        `${GMAIL_BASE}/messages/${encodeURIComponent(m.id)}?format=metadata&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date`,
        { headers: auth }
      );
      if (!detailRes.ok) continue;
      const detail = await detailRes.json().catch(() => ({}));
      const headers = detail.payload && detail.payload.headers;
      const from = senderOf(header(headers, "From"));
      const subject = header(headers, "Subject").trim();
      const date = header(headers, "Date").trim();
      const snippet = String(detail.snippet || "").replace(/\s+/g, " ").trim();

      const title = subject || from || "(no subject)";
      const summaryLines = [`From: ${from || "(unknown)"}`];
      if (date) summaryLines.push(`Date: ${date}`);
      if (snippet) summaryLines.push("", snippet);

      articles.push({
        title,
        link: String(m.id || ""),
        summary: summaryLines.join("\n"),
        contentHtml: "",
      });
    }

    return new Response(JSON.stringify({ articles }), {
      headers: { ...CORS, "Content-Type": "application/json; charset=utf-8" },
    });
  } catch (e) {
    return new Response(
      JSON.stringify({ articles: [], error: e.message || "relay failed" }),
      { status: 502, headers: { ...CORS, "Content-Type": "application/json; charset=utf-8" } }
    );
  }
}

export async function onRequestOptions() {
  return new Response(null, { headers: CORS });
}
