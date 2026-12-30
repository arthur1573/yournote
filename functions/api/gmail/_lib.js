// Shared helpers for the Gmail read-only relay (pre-seeded refresh token).
//
// This is a single-account relay. The Google client id/secret and refresh token
// are primarily stored in the owner's private notes repository
// (`<login>/yournote-notes`, `secrets/gmail.json`), read on demand with the
// session GitHub token the device already sends. Pages secrets (`GMAIL_CLIENT_*`,
// `GMAIL_REFRESH_TOKEN`) remain only as a migration-period fallback. The app
// never holds a Google client secret or any OAuth credential.

export const GMAIL_SCOPE = "https://www.googleapis.com/auth/gmail.readonly";

const TOKEN_URL = "https://oauth2.googleapis.com/token";
const GITHUB_API = "https://api.github.com";

// Private notes repository + in-repo credential file holding the Google OAuth
// trio. Same repo the note sync mirrors into, so the credential rides the same
// private, user-controlled store as the notes themselves.
const NOTES_REPO = "yournote-notes";
const CREDS_PATH = "secrets/gmail.json";

export const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Cache-Control": "no-store",
};

/**
 * Google OAuth credential trio.
 * @typedef {Object} Creds
 * @property {string} clientId
 * @property {string} clientSecret
 * @property {string} refreshToken
 */

/** The GitHub session token carried by the request (Bearer / ?token= / header). */
function presentedToken(request) {
  const url = new URL(request.url);
  let token = (request.headers.get("Authorization") || "").replace(/^Bearer\s+/i, "");
  if (!token) token = url.searchParams.get("token") || request.headers.get("X-Admin-Token") || "";
  return String(token || "").trim();
}

async function githubLogin(token) {
  const res = await fetch(`${GITHUB_API}/user`, {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: "application/vnd.github+json",
      "User-Agent": "yournote-gmail",
    },
  });
  if (!res.ok) return "";
  const data = await res.json().catch(() => ({}));
  return typeof data.login === "string" ? data.login : "";
}

/**
 * Read the OAuth trio from the private notes repository via Contents API.
 * Returns null when the token/login are missing, the file is absent/unreadable,
 * or any of the three fields is empty.
 * @returns {Promise<Creds|null>}
 */
async function readRepoCredentials(token, login) {
  if (!token || !login) return null;
  const url = `${GITHUB_API}/repos/${encodeURIComponent(login)}/${NOTES_REPO}/contents/${CREDS_PATH}`;
  const res = await fetch(url, {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: "application/vnd.github+json",
      "User-Agent": "yournote-gmail",
    },
  });
  if (!res.ok) return null;
  const data = await res.json().catch(() => ({}));
  const raw = String(data.content || "").replace(/\n/g, "");
  if (!raw) return null;
  let parsed;
  try {
    parsed = JSON.parse(atob(raw));
  } catch (e) {
    return null;
  }
  const clientId = String(parsed.client_id || "").trim();
  const clientSecret = String(parsed.client_secret || "").trim();
  const refreshToken = String(parsed.refresh_token || "").trim();
  if (!clientId || !clientSecret || !refreshToken) return null;
  return { clientId, clientSecret, refreshToken };
}

/** Migration-period fallback: the trio staged as Pages secrets. */
function envCredentials(env) {
  const clientId = String(env.GMAIL_CLIENT_ID || "").trim();
  const clientSecret = String(env.GMAIL_CLIENT_SECRET || "").trim();
  const refreshToken = String(env.GMAIL_REFRESH_TOKEN || "").trim();
  if (!clientId || !clientSecret || !refreshToken) return null;
  return { clientId, clientSecret, refreshToken };
}

/**
 * Read the OAuth trio: private notes repository first, Pages secrets as fallback.
 * @returns {Promise<Creds|null>}
 */
export async function readCredentials(env, token, login) {
  return (await readRepoCredentials(token, login)) || envCredentials(env);
}

/** Trade a stored refresh token for a fresh access token. Returns null on failure. */
export async function accessTokenFromRefresh(creds) {
  if (!creds || !creds.clientId || !creds.clientSecret || !creds.refreshToken) return null;
  const body = new URLSearchParams({
    client_id: creds.clientId,
    client_secret: creds.clientSecret,
    refresh_token: creds.refreshToken,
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

// ── Admin gate ─────────────────────────────────────────────────
// The relay exposes the owner's recent mail metadata, so the endpoint itself
// must not be public. Only a GitHub token belonging to the configured admin
// login (env.ADMIN_GITHUB_LOGIN) is accepted; the device passes its existing
// note-sync session token, no new secret is shipped. The matched token/login
// are returned so the same session can read the private repository credential
// file.

/**
 * Gate result. `ok` is true only for the configured admin login; `token` and
 * `login` are populated on success so the caller can reuse the session.
 * @typedef {Object} GateResult
 * @property {boolean} ok
 * @property {string} token
 * @property {string} login
 */

/**
 * Fails closed: unset config, missing token, and a mismatched or unverifiable
 * login all return `{ ok: false }`.
 * @returns {Promise<GateResult>}
 */
export async function requireAdminGithub(request, env) {
  const allowed = String(env.ADMIN_GITHUB_LOGIN || "").trim();
  const token = presentedToken(request);
  if (!allowed || !token) return { ok: false, token: "", login: "" };
  const login = await githubLogin(token);
  if (!login || login.toLowerCase() !== allowed.toLowerCase()) {
    return { ok: false, token, login: "" };
  }
  return { ok: true, token, login };
}

export { TOKEN_URL };
