# yournote · Your Notes

> [中文](README.md) | **English**  
![CI status](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

**Download**:
- Windows: [yournote-windows-x64-v62.exe](https://github.com/arthur1573/yournote2/releases/download/desktop-v62/yournote-windows-x64-v62.exe) (portable, double-click to run)
- Android: [yournote-0.8.apk](https://github.com/arthur1573/yournote2/releases/download/v0.8/yournote-0.8.apk) (~4 MB)

A **local-first** Android note app built with Kotlin, Jetpack Compose and Room. Notes live on the device by default: no account, no uploading of note text, no cloud dependency. When you want more than one device, connect your own private GitHub repository — with optional end-to-end encryption whose key never leaves the phone.

> **Scope**: a personal offline note tool. The repository and download links exist for the author and a few friends to back up and sideload; it is **not published publicly and is not listed on any app store**. Because it is not offered as a public service, no app filing (备案) has been made; if you distribute or commercialise it, handle filing and compliance yourself.

---

## Features

### Writing and editing
- **View / edit modes**: one slider at the top. Both modes share the same characters and the same layout metrics, so the page does not shift when you switch; each note remembers the mode it was last used in, and bodies over 12k characters open in view mode first.
- Create, edit, auto-save; full-text search with two-colour multi-match highlighting and jump-to-match.
- Rich text: bold / italic / strikethrough / checklists / lists.
- Insert images (centred, auto-fit, tap for full screen, camera capture); audio notes (m4a, play/preview/delete, stored in app-private storage).
- **Paragraph indent**: shift the cursor's paragraph right/left (Python style, wrapping preserved).
- Copy / cut confirmation toast.
- **Pull to sync on the home screen**: pull the list down to run a sync; the result reports "synced N notes, M new" without opening Settings.

### Organising and linking (Obsidian style)
- **Backlinks**: which notes reference this one, with context, tap to jump.
- **Unlinked mentions**: notes that mention the title but are not linked yet, one tap to link.
- **Related notes**: directly and indirectly related notes ranked by relevance, each with a relation label.
- **Tags `#tag`**: typing `#tag` highlights it; the "edit tags" dialog adds or removes them; the tag bar on the home screen lists tags by note count and filters on tap (combinable with search).
- **Auto-tagging**: the on-device small model reads the body and suggests tags.
- **Task roll-up**: every ☐ / ☑ across the library, unfinished first, tap to jump.
- **Statistics**: notes, words, tags, tasks, wiki links, images, audio.
- **Command palette + global search + quick switch**: one field filters both commands and notes.
- **Tools live in Settings**: tasks, the command palette and statistics open over the Settings page instead of bouncing back to the note list. Their commands (new note, daily note, trash, theme/colour, backup, restore) still work; only "template" and "open search" return to the editor or list. The note-graph feature has been removed.
- Pin notes (editor menu).
- **Long-press multi-select on the home screen**: long-press any note to enter selection mode, then tap to add or remove; a bar shows "selected N · select all · delete N · cancel", and a confirmed delete moves them to the trash (recoverable for 30 days). Works while searching too.

### Export and share
- Save a single note as **PDF** (A4 pagination).
- Export **Markdown** / **TXT** / **HTML** (rich text converted to bold/italic/strikethrough tags).
- **Share clip**: share text, links or images from other apps straight into yournote.
- Encrypted backup: export / import a `.yournote` file protected by a passphrase (PBKDF2 + AES-GCM).

### Import and subscriptions
- **External import**: pull chapters from an import source (GitHub repository or the bundled offline library) and get one table-of-contents note as the single entry; chapters are stored as hidden notes (out of the list and out of the trash, reachable through `[[links]]`). The bundled "How to Live Better" library has 34 chapters, with Chinese and English editions chosen by interface language; the English edition can also be imported from `eternity4719/HowToLiveBetter`.
- When the source changes: sync from Settings, or tap the **sync badge** under the contents title (it skips the 6-hour cache throttle), which only downloads chapters that actually changed and reports "already up to date" or "N chapters updated".
- **RSS**: Settings lists the feeds you added (title + URL), each removable without deleting imported notes; adding a feed immediately imports its latest 10 items; refresh de-duplicates by article link, so the same article is imported once; RSS 2.0 / Atom, redirects, gzip and encoding fallbacks are handled, and a page URL is scanned for a feed link.

### History, security and sync
- **Version history**: a version is stored whenever you leave an editor with unsaved changes; browse and restore any of them.
- **End-to-end encryption (E2EE)**: passphrase + PBKDF2 (120k iterations) derives the key; titles, bodies and images are encrypted field by field with AES-256-GCM. Enabling it migrates everything, and after locking no process can read plaintext. The key only lives in memory while unlocked — **a lost passphrase cannot be recovered**.
- Trash: deleted notes are purged after 30 days; batch restore / batch permanent delete.
- **GitHub note sync** (Settings → note sync):
  - Device-flow login with `repo` scope; on success the private repository `yournote-notes` is created in your account and the first full upload runs.
  - **One note, one file**: `notes/<title>-<uuid8>.md`, with YAML front matter for uuid, title, timestamps, pinned, hidden, tags, indent, deletedAt and reminder data, and the body as plain Markdown — readable, searchable and diffable in the repository. Hidden notes are written; soft-deleted notes are removed from the remote.
  - Each sync is one commit: pull first, merge by `uuid` with the newer `updatedAt` winning, then commit the result, so repository history doubles as a version log. Only blobs whose content changed are uploaded.
  - **Speed**: branch / head / tree metadata is cached for 60 seconds per sync session (8 repository calls become 1), and fetches run 8-way in parallel.
  - Content is plaintext (the private repository is yours, but GitHub can see it); with E2EE enabled you must unlock before syncing.
  - Failures are explicit: `401` means the login expired, `403` means permissions or rate limiting.
  - **Two separate sign-in methods**: "Option 1 · Sign in through GitHub" uses the device flow; "Option 2 · Personal access token" accepts a classic PAT (`repo` scope, expiration `No expiration`, so the token does not expire on its own). Each has its own block, the account row states whether the current sign-in is "GitHub authorization" or "Personal token", and the token block stays available while signed in so a revoked credential can be replaced.
  - **Token creation help in the app**: four steps, a tappable/copyable creation link and an "open token page" button, plus a note for when github.com is slow (copy the link into a browser that reaches it, or turn on the GitHub relay first).
  - **Raw failure text**: refresh, repo creation and push failures write GitHub's response body verbatim into the debug log (`[auth]` / `[sync]`), so a `401` is never just one vague line; after a token sign-in the stored value is read back and logged as `reread=`.
  - **One source of truth for the login**: sign-in, refresh and sign-out all update a single shared state, so a pasted token updates every screen immediately instead of leaving the one captured when Settings first opened.
  - **Cloud badges**: remote-only notes read "not downloaded", unsynced local notes read "not synced", both as icon-plus-text pills; matching uses the uuid8 in the file name, so an edited (or truncated) title no longer looks unsynced.
- **Settings follow the account**: after signing in, settings are saved to `settings/<login>.json` in `yournote-notes`, and signing in on another phone restores them (only keys actually present in the file are applied). **Signed out, defaults are used and never rewritten**; tokens never enter the snapshot.
- **GitHub relay switch**: when github.com is unreachable, every GitHub request (including the two OAuth endpoints) goes through Cloudflare Pages functions (`/api/gh`, `/api/go`). Off by default; when on, the token is forwarded through Cloudflare.

### Updates and in-app messages
- **Auto-update switch** (on by default): a silent check runs at most once every 24 hours on cold start, a newer versionCode is downloaded in the background, and you are asked to install when it finishes; a version can be skipped. Turning it off stops automatic checks, while the manual "check for updates" in Settings still works.
- **In-app messages**: a separate page under Settings (no popups, full history). It force-refreshes on open, polls every 60 seconds while visible, and checks every 6 hours in the background, notifying only when there is something new. Release notes and update prompts are delivered here.

### Interface
- Home-screen widget showing recent notes, adapting rows and type size to the widget size.
- Theme colour (green/blue/purple/orange/red/cyan/pink/indigo), dark mode, font size, sort order (created / updated).
- Chinese and English, following the system by default; no mixed-language UI.
- **Editor menu switches**: save as PDF, note history, related notes, outline, edit tags, read aloud, backlinks, command palette, export Markdown/TXT/HTML — nine independent switches, **all off by default**, so the note menu stays short until you need an entry.
- App lock (fingerprint / face), quick-note notification, daily note, voice transcription (off by default).

### Desktop (Windows / Linux / macOS)
- The same Markdown notes with PySide6 + SQLite, a separate database from Android.
- Live preview with two-way scroll sync, outline panel, tag chips filtering.
- Markdown syntax highlighting; HTML export with embedded CSS.
- Version history (Ctrl+H), `[[wiki]]` completion, backlinks panel.
- Command palette (Ctrl+K), focus mode (Ctrl+J), line numbers, word count + reading time.
- Shortcuts: Ctrl+B/I/` bold, italic, inline code; Ctrl+Shift+D timestamp; Ctrl+Shift+F trim trailing spaces; Ctrl+Shift+L delete line; Ctrl+U / Ctrl+Shift+U case conversion.
- Context menu: wrap as quote, search the web for a selection, copy created/modified/word count, sort by updated.
- Ten rotating auto-backups, portable mode, layout persistence, reopen the last note on start.

### Debugging and feedback (Settings)
- **Debug log**: on by default, records taps, key events, focus, cursor moves and crashes; can be stored locally or uploaded, producing a permanent public link; file names carry the version; uncaught crashes are written to `crash-*.log`.
- **Feedback**: write a review, suggestion or bug, upload in one tap, the link stays visible so you can forward it.
- **About**: version information and the author's address, `dev@yournote.local`.

---

## Screenshot

<img src="docs/screenshots/home.png" width="280" alt="Home screen" />

Home screen with the empty-state hint (centred) before any note exists.

## Stack

- Kotlin + Jetpack Compose (Material 3)
- Room (KSP) · Navigation Compose · Coroutines
- llama.cpp compiled through the NDK for on-device small-model inference
- Android TextToSpeech for offline reading
- minSdk 24 / targetSdk 37
- Cloudflare Pages + Functions for APK delivery, the GitHub relay and in-app message broadcast

## Recent releases (v990–v1007)

- **Sign-in methods split**: browser sign-in and personal token are separate blocks, the account row shows which one is in use, and the token block carries four creation steps, a copyable link and an "open token page" button.
- **Real failure reasons**: credential refresh, repo creation and push failures now record GitHub's response body, and every `refreshSession` failure branch emits an `[auth]` line.
- **One login state**: an observable session flow drives both Settings and the list, so "sync works but still says signed out" can no longer happen.
- **Badges**: "not downloaded" / "not synced" became icon-plus-text pills, and matching uses the uuid8 in the file name.
- **Tools moved into Settings**: tasks, command palette and statistics open in place; the **note graph was removed entirely** (entry, dialog and `GraphView.kt`).
- **Release notes match the APK**: the broadcast version now comes from the `versionCode` in `cf-deploy/version.json` written by that build, not from a later commit count.
- **"What gets sent" opens instantly**: the SQLite count and package queries moved off the UI thread.

## Release notes for 0.8

- **Long-press multi-select and batch delete on the home screen**: long-press enters selection mode, a bar offers select-all, delete and cancel, selected rows get a tint and a check mark, and deleting goes through the trash like a single delete. Selection also works on search results.
- **Settings follow the account**: saved to `settings/<login>.json` after sign-in and restored on another phone; signed out, defaults stay untouched and are never overwritten by a snapshot.
- **One note, one file**: each note is a `.md` file under `notes/` (front matter + body), so the repository can be read and diffed directly; hidden notes are included, soft-deleted notes are removed remotely.
- **Faster sync**: branch / head / tree metadata cached for 60 seconds per session (8 calls become 1) and 8-way parallel fetching; the success message now reads "synced N notes, M new".
- **Auto-update switch**: new switch in Settings, on by default; turning it off stops cold-start checks while the manual check still works.
- **Sync moved to the home screen**: pull the list down to sync.
- **In-app messages refresh themselves**: dedicated page, force refresh on open, 60-second polling while visible, 6-hour background checks with notifications, full history, no popups.
- **Daily note and voice transcription are switches** (off by default): with daily note off its command disappears from the palette; with transcription off recordings are only stored, without wiring up a recogniser.
- **Nine editor tools behind switches**: PDF, history, related, outline, tags, read aloud, backlinks, command palette, export — all off by default.
- **No layout shift when switching modes**: view mode now matches the editor character by character and metric by metric, so long notes no longer jump at the bottom.
- **Faster opening**: timing marks on the open path, and the note screen transition is down to 90 ms.
- **Performance**: list decryption moved to a background thread with plaintext cached by (id, updatedAt), and cold start decrypts in parallel across CPU cores.
- **RSS completed**: a feed list with per-feed deletion, immediate import of the latest 10 items, and de-duplication by article link (`feed_items` unique index).

## Troubleshooting record

The keyboard covering the caret on an iQOO Z9 / Android 15, with the full investigation and the final fix (precise scrolling to the caret line), is recorded in issue #2 of the old repository (the issue did not move with the code).

## Build

Requirements: **JDK 21+** (11/17 fail) and Android SDK with compileSdk 37.

Toolchain: Gradle 9.7.1 (wrapper) · AGP 9.4.0 · Kotlin 2.4.20 · Compose BOM 2026.08.

```bash
./gradlew assembleDebug
```

Signed releases are built by GitHub Actions: build → upload a GitHub Release → deploy Cloudflare Pages → update download links in the README → upload a Cloudflare R2 backup → update the CI health switch (`ci-status.json`, on when the pipeline succeeds, off when it fails; the badge above reflects it).

`versionCode` no longer counts commits: it lives in `version.txt` at the repo root, Gradle reads it at build time, and CI bumps the file by one and commits it (`[skip ci]`) after a successful deploy — so the number stays contiguous instead of being inflated by `docs:` / `ci:` commits. `versionName` is still the branch name (currently `0.8`). The release note and `version.json` both read the same file, so the announcement always matches the APK.

**Unified signing**: the release key lives in GitHub Secrets (`ANDROID_KEYSTORE_*`) and is shared with local builds. Drop `yournote-release.keystore` plus `keystore.properties` in the project root and any machine produces packages that install over each other.

## Download

**Stable links** (fixed file names that always point at the latest build):

- Pages (direct in mainland China): <https://yournote-4v0.pages.dev/yournote-latest.apk>
- Cloudflare R2 (fallback): <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>

**Dynamic entry points** (each request redirects to a fresh address so browsers never reuse a cached APK):

- Pages: <https://yournote-4v0.pages.dev/api/dl>
- R2: <https://yournote-4v0.pages.dev/api/dl-r2>

**Versioned links**:

- Pages, hashed name: <https://yournote-4v0.pages.dev/yournote-0.8-cc46785.apk>
- Pages, fixed name: <https://yournote-4v0.pages.dev/yournote-0.8.apk>
- Cloudflare R2: <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.8.apk>
- [GitHub Releases](https://github.com/arthur1573/yournote2/releases) (private repository, direct links need a GitHub login)

> Check the file size after downloading: the release APK is about 4 MB. The on-device model is **not bundled**; it is downloaded on first use of auto-tagging. A very different size means the download was cut short — delete it and fetch it again.

## Licence

MIT, see [LICENSE](LICENSE).

> Backup encryption and E2EE both derive keys from a user passphrase; no hard-coded keys exist in the code. Without E2EE the body is stored as plaintext in the local database (local-first by design); **with E2EE enabled, titles, bodies and images are all encrypted at rest**, unreadable while locked, and can be switched on or off in Settings at any time.
