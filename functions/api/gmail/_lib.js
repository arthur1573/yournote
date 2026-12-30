// Shared helpers for the Gmail read-only relay (pre-seeded refresh token).
//
// This is a single-account relay: a long-lived refresh token is pre-seeded on
// the edge (Pages secret GMAIL_REFRESH_TOKEN, with an R2 fixed-key fallback
// for rotation without redeploy). The app never holds a Google client secret
// or any OAuth credential; it only calls /api/gmail/messages and returns the
// most recent mail as feed entries.

export const GMAIL_SCOPE = "https://www.googleapis.com/auth/gmail.readonly";

const TOKEN_URL = "https://oauth2.googleapis.com/token";
const GLOBAL_REFRESH_KEY = "gmail/global/refresh.json";

export const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Cache-Control": "no-store",
};

/**
 * Read the pre-seeded refresh token. Precedence:
 *   1. env.GMAIL_REFRESH_TOKEN (Pages secret)
 *   2. R2 fixed key gmail/global/refresh.json -> { refresh_token }
 * Returns the refresh token string, or null when neither is configured.
 */
export async function readGlobalRefresh(env) {
  const fromEnv = String(env.GMAIL_REFRESH_TOKEN || "").trim();
  if (fromEnv) return fromEnv;
  try {
    const obj = await env.YOURNOTE_LOGS.get(GLOBAL_REFRESH_KEY);
    if (!obj) return null;
    const data = JSON.parse(await obj.text());
    return typeof data.refresh_token === "string" && data.refresh_token
      ? data.refresh_token
      : null;
  } catch (e) {
    return null;
  }
}

/** Trade a stored refresh token for a fresh access token. Returns null on failure. */
export async function accessTokenFromRefresh(env, refreshToken) {
  const clientId = String(env.GMAIL_CLIENT_ID || "");
  const clientSecret = String(env.GMAIL_CLIENT_SECRET || "");
  if (!clientId || !clientSecret || !refreshToken) return null;
  const body = new URLSearchParams({
    client_id: clientId,
    client_secret: clientSecret,
    refresh_token: refreshToken,
    grant_type: "refresh_token",
  });
  const res = await fetch(TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body,
  });
  if (!res.ok) return null;
  const data = await res.json().catch(() => ({}));
  return typeof data.access_token === "string" ? data.access_token : null;
}

export { TOKEN_URL };
