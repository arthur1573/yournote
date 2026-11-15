# yournote · Your Notes

> **中文** | [English](README_EN.md)  
![CI 状态](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

**Download**:
- Windows: [yournote-windows-x64-v62.exe](https://github.com/arthur1573/yournote2/releases/download/desktop-v62/yournote-windows-x64-v62.exe) (48 MB, portable, no install)
- Android: [yournote-0.8.apk](https://github.com/arthur1573/yournote2/releases/download/v0.8/yournote-0.8.apk) (3.2 MB)

A **local-first** Android notes app built with Kotlin + Jetpack Compose + Room.
All data stays on your device; no cloud service is required. Optional
**end-to-end encryption** (master password + AES-256-GCM) and **on-device LLM**
(auto-tagging). Network access happens in exactly three places:
**manually** uploading debug logs / feedback, downloading local AI models on
demand, and the **RSS feeds** you choose to subscribe to.

> **Scope**: this is a personal, offline-first notes tool. The repository and download links exist for the author and a few acquaintances to back up and sideload test builds. It is **not published to the public and not listed on any app store**, so no App filing (备案) has been made in mainland China. If you intend to redistribute or commercialize it, complete the filing and compliance work yourself (privacy policy, SDK inventory, in-country hosting, etc.).

## Features

### Writing & Editing
- Create, edit, and auto-save; full-text search with multi-match highlighting and jump-to-any-match
- Rich text: bold / italic / strikethrough / to-do list / lists
- Insert images (centered, screen-adaptive, tap for full screen, camera capture straight into the note); voice notes (m4a — play/pause preview, delete; app-private storage, no storage permission); recording-to-text is an opt-in switch, off by default
- **Paragraph indent**: indent / outdent the whole paragraph at the caret (Python-style; auto-wrapping preserved, later input keeps the indent)
- Toast feedback on text copy/cut

### Organization & Links (Obsidian-style)
- **Backlinks**: see every note that links to the current one with context snippets — tap to jump
- **Unlinked mentions**: below the backlinks, notes whose titles appear in your text but aren't wrapped in `[[]]` — tap to wire them up
- **Related notes**: ranked by relevance — direct relations first, indirect after, with relation tags
- **Tags `#tag`**: type `#tag` in the body and it is auto-detected and colored; the editor's "Edit tags" dialog adds/removes them by hand, and clearing every tag only works there (reopening a note no longer wipes existing tags); home screen tag bar with note counts — tap to filter (combined with search)
- **Auto-tagging**: the on-device LLM reads the note and suggests tags — apply with one tap
- **Tasks overview**: aggregate every ☐/☑ todo across all notes — open first, done after, tap to jump
- **Statistics**: vault-wide counts — notes, characters, tags, open/done todos, links, images, recordings
- **Command palette + global search + quick switcher**: one input filters commands and notes at once (new / daily note / theme switch / backup-restore, …; the daily-note entry only shows once its switch in Settings is on)
- Pin notes (editor menu)

### Export & Share
- Export a single note to **PDF** (paginated A4)
- Export **Markdown** / **TXT** / **HTML** (rich text → bold/italic/strikethrough tags)
- **Share to yournote**: share text / links / images from other apps straight into a note
- **Read / edit modes**: one slide switch at the top. Both modes draw the **same characters with the same metrics**, so flipping it leaves the text exactly where it was. Each note remembers the mode it was last opened in; bodies over 12,000 characters start in reading mode (picture first, then editing).
- Encrypted backup: export/import `.yournote` files, encrypted with your own password (PBKDF2 + AES-GCM)
- **External import & sync**: import chapters from a source (GitHub repo / bundled offline library); one table-of-contents note becomes the single entry point and each chapter is stored as a hidden note (out of the list and the trash, reachable through `[[links]]`). After the source changes, re-sync from Settings or from the **sync badge** under the TOC title: it is tappable in every state, checks the published manifest immediately (bypassing the six-hour cache throttle), pulls chapters only when something actually changed, and reports back with "already up to date" or "N chapters updated"

### RSS Feeds
- Settings lists every **subscribed feed** (title + URL), each removable on its own; removing a feed keeps the notes it already imported
- Adding a feed **immediately** pulls its latest 10 articles into the notebook — not just a stored URL
- Refresh de-duplicates by **article link**: an article is imported once, so repeated refreshes no longer pile up duplicates; re-adding the same URL reuses the existing subscription
- RSS 2.0 and Atom; follows redirects, handles gzip and encoding fallback; given a web page it discovers the feed link automatically

### Versions & Security
- **Version history**: leaving the editor auto-saves a snapshot whenever the note changed — view and restore any past version
- **End-to-end encryption (E2EE)**: master password + PBKDF2 (120k iterations) derive a key that wraps a random data key; titles, content and images are encrypted field-level with AES-256-GCM. Enabling migrates all existing data; while locked, no process can read plaintext (the home-screen widget shows "Locked"). The key lives in memory only while unlocked — **a forgotten master password means the data cannot be recovered**
- Trash: deleted notes are permanently removed after 30 days; select mode supports batch restore / batch permanent delete

### Local AI (fully offline)
- **Two small models**: Llama 3.2 1B (English all-rounder, ~770 MB) and DeepSeek-R1 1.5B (reasoning, ~1.04 GB); downloaded on demand (HuggingFace direct + hf-mirror fallback), never bundled into the APK
- **Read aloud**: the editor menu reads the whole note with the system TTS (offline)

### UI & Widgets
- Home-screen widget: recent notes right on the home screen; rows and font size adapt to the widget size
- Custom theme colors (green/blue/purple/orange/red/cyan/pink/indigo), dark mode, font size adjustment
- Bilingual UI (Chinese/English), follows the system by default; UI text never mixes languages (Chinese UI is all-Chinese, English UI is all-English)

### Desktop (Windows / Linux / macOS)
- Same Markdown notes experience, built with PySide6 + SQLite; does not share the database with the Android app
- Live preview + two-way scroll sync, collapsible outline panel on the right, multi-select tag chips filter (AND)
- Markdown syntax highlighting (keywords/strings/numbers/comments in code blocks), export HTML with embedded CSS
- Note version history (Ctrl+H), `[[wiki]]` autocompletion, backlinks panel
- Command palette (Ctrl+K), focus mode (Ctrl+J), line numbers, status bar word count + reading time estimate
- Shortcuts: Ctrl+B/I/` bold/italic/inline-code, Ctrl+Shift+D insert timestamp, Ctrl+Shift+F trim trailing whitespace, Ctrl+Shift+L delete current line, Ctrl+U / Ctrl+Shift+U lowercase/uppercase selection
- Context menu: Wrap as quote (`> text`), Search web for selection, Copy created/modified/word count, Sort by updated
- Keeps the last 10 automatic backups, portable mode, layout persistence, restores the last open note on launch

### Debug & Feedback (in Settings)
- **Debug log**: on by default — records taps, keyboard, focus, caret and crashes; save locally or upload, then a **public link** stays visible forever (survives restarts); file names embed the version; uncaught crashes are written to `crash-*.log`
- **Feedback**: write ratings / ideas / bugs and upload in one tap; the link stays visible for forwarding to the developer

## Screenshots

<img src="docs/screenshots/home.png" width="280" alt="Home screen" />

Home screen: empty state shown when there are no notes (centered).

## Tech Stack

- Kotlin + Jetpack Compose (Material 3)
- Room (KSP) local database · Navigation Compose · Coroutines
- C/C++ native library llama.cpp (NDK build, on-device LLM inference)
- Android TextToSpeech (offline read-aloud)
- minSdk 24 / targetSdk 37

## What's new in 0.8

- **Daily note and voice-to-text are switches now, both off by default**: the two rows in Settings are the switches themselves instead of links to somewhere else. With the daily-note switch off, its command disappears from the palette as well; with voice-to-text off, a recording is saved as audio only — no recogniser is created and no speech service is queried, so a recording costs less work.
- **"Ask my notes" entry removed**: it is an on-device-model feature and no longer takes a row in the tools section.

- **Mode switches no longer move the text**: third pass at this request. The first two aligned type sizes, line heights, row padding and to-do height, but the reading view still *rewrote the text itself* — markdown prefixes (`# `, `- `, `> `) were deleted instead of being tinted transparent as the editor does, TOC titles were shortened to bare names, and a divider was drawn where the editor shows a literal `---`. Each of those changed the **total height**, the difference peaks at the bottom of a long note, and the switch looked like a jump. The reading view now keeps the editor's characters and metrics character for character. Two edge cases came with it: the anchor was lost at the bottom of a note (every laid-out block starts above the viewport top), and a switch made while a fling was still running discarded the whole correction.
- **Per-note mode memory**: every note remembers whether it was last read or edited; bodies over 12,000 characters open in reading mode first.
- **Faster open**: an opening breadcrumb (`open … firstFrameMs=`) plus a 90 ms page transition.
- **Tappable sync badge**: the badge under the TOC title used to respond only when an update was already known. It now responds in every state, checks for updates on tap, and reports the result.
- **A 3.2 MB APK**: the 34-chapter library ships inside; on-device models still do not. The release build is down from 14.8 MB.
- **RSS done properly**: (1) Settings finally shows the subscribed feeds, each deletable; (2) adding a feed imports its latest 10 articles right away instead of storing a URL and nothing else; (3) refresh de-duplicates by article link through a new `feed_items` ledger (unique index on `(feedId, itemKey)`), so the same article is imported once and repeated refreshes add nothing. Database bumped to v19 with an explicit migration, so existing notes stay intact.
- **Import rework**: the bundled library now holds only the "cost-effective life guide" (full, 34 chapters); the awesome list and this repository's README — half-finished sources — are gone. Imports run on tap with per-chapter progress reporting, deleting an import no longer wedges the import button, and the source list plus last-sync time refresh live.
- **Performance**: note decryption moved off the main thread and is memoised by (id, updatedAt), so only notes that actually changed are decrypted again; cold start decrypts in parallel across cores. Scrolling and search stay smooth on large notebooks.
- **Editing**: `[[links]]` now open on release only, when the finger has not moved past touch slop — paging down a long note no longer jumps away, and tapping a link no longer stalls.

## Known-Issue Notes

The full investigation and final fix for "invisible caret after the keyboard pops up (iQOO Z9 / Android 15)" — precise caret-line scrolling — was documented in Issue #2 of the previous repository (issues were not migrated).

## Building

Requirements: **JDK 21+** (JDK 11/17 fails to build), Android SDK (compileSdk 37).

Toolchain: Gradle 9.7.1 (via wrapper) · AGP 9.4.0 · Kotlin 2.4.20 · Compose BOM 2026.08.

```bash
./gradlew assembleDebug
```

Signed release builds are produced automatically by GitHub Actions. The CI uses a Docker build image (ghcr.io/arthur1573/yournote2/build-env) and the pipeline is: build → upload GitHub Release → deploy Cloudflare Pages → update README links → upload Cloudflare R2 backup → update the CI health switch (`ci-status.json`, on on success / off on failure, shown live by the badge at the top of this README).

**Unified signing**: the release keystore lives in GitHub Secrets (`ANDROID_KEYSTORE_*`); CI and local builds share the same signature. To build locally with the same signature, just place a copy of `yournote-release.keystore` + `keystore.properties` in the project root — APKs built on any machine can then be installed over the official release.

## Download

**Stable links (never expire)**: fixed file names, auto-updated to the newest build on every release:

- Pages (direct, usually fast in China): <https://yournote-4v0.pages.dev/yournote-latest.apk>
- Cloudflare R2 (backup): <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>

**Dynamic entry**: every visit redirects to a fresh URL with a random parameter, so browsers never serve a cached copy:

- Pages (CDN-accelerated, usually faster in China): <https://yournote-4v0.pages.dev/api/dl>
- R2 (object storage, direct read): <https://yournote-4v0.pages.dev/api/dl-r2>

**Version-named links** (auto-updated on every release):

- Pages hash-named: <https://yournote-4v0.pages.dev/yournote-0.8-6b6f969.apk>
- Pages fixed-name: <https://yournote-4v0.pages.dev/yournote-0.8.apk>
- Cloudflare R2: <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.8.apk>
- [GitHub Releases](https://github.com/arthur1573/yournote2/releases) (private repo; direct links require signing in to GitHub)

> **Mirror status**: Pages / R2 now serve 0.8 (CI green end to end across all 16 steps; signed APK 3,230,632 B; the versionCode tracks the commit count, so check the package in Releases). Every link above resolves to the same build.

> Tip: check the file size after downloading — the complete APK is about 3.2 MB (release build). Local AI models are **not bundled** in the APK; they are downloaded on demand the first time you use auto-tagging (the 0.3B tier is about 346 MB; larger tiers 0.4–3 GB, selectable). If the size differs, the download was interrupted; delete and download again.

## License

MIT License, see [LICENSE](LICENSE).

> Note: backup encryption and E2EE derive keys from the user's password; the code contains no hardcoded keys. Without E2EE, note bodies are stored in plaintext in the local database (a local-first design that stops casual access, not a determined attacker). **With E2EE enabled, titles, content and images are fully encrypted at rest** and unreadable while locked — you can enable or disable it anytime in Settings.
