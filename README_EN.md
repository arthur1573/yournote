# yournote · Your Notes

![CI 状态](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

A local-first Android notes app built with Kotlin + Jetpack Compose + Room.
All note data stays on your device; no cloud service is required (the only
network capability is **manually** uploading debug logs for troubleshooting).

## Features

- Create, edit, and auto-save notes
- Full-text search with multi-match highlighting (light/dark green pairs) and jump-to-any-match
- Insert images into note body (centered, screen-adaptive, tap for full screen); keyboard closes and the caret is not stolen after insert
- **Camera capture**: the camera button opens the system camera; the photo lands in the note immediately (FileProvider-based, no storage permission)
- Editor bottom toolbar: bold / italic / strikethrough / to-do / list
- **Interactive to-do list**: tap the checkbox to check/uncheck (checked lines get a strikethrough); state persists with the note
- **Voice notes**: record m4a right from the editor bar — play/pause preview, delete; recordings live in app-private storage (no storage permission needed)
- **Backlinks** (Obsidian-style): the editor menu shows every note that links to the current one with context snippets — tap to jump
- **Related notes** (Obsidian graph, simplified): the editor menu ranks related notes by relevance — direct relations (links / backlinks / mentions) first, indirect (shared links / shared mentions) after, with relation tags, tap to jump
- **Tasks overview** (Evernote-style): the home menu aggregates every ☐/☑ todo across all notes — open first, done after, tap to jump to its note
- **Command palette + global search + quick switcher** (Obsidian-style): open from either home or editor menu — one input filters commands and notes at once. Type a keyword for global search (title + content), type a command name to run it (new / daily note / theme switch / backup-restore), or leave it empty for common commands and recent notes
- **Trash batch actions**: select mode (long-press a card) with select-all, batch restore and batch permanent delete; single restore/delete and 30-day auto purge kept
- **Export TXT / HTML**: besides Markdown, the editor menu can export plain-text TXT and self-contained HTML (rich text → bold/italic/strikethrough tags)
- **Statistics**: the home menu shows vault-wide stats — note count, characters, tags, open/done todos, links, images, recordings
- **Unlinked mentions** (Obsidian-style knowledge graph): below the backlinks, the sheet lists notes whose titles appear in your text but aren't yet wrapped in `[[]]` — tap to wire them up
- **Tags `#tag`**: type `#tag` in the body and it is auto-detected and colored; the home screen shows a scrollable tag bar with note counts — tap a tag to filter (combined with search)
- **Paragraph indent**: rendering preserves auto-wrapping, and wrapped lines follow the paragraph indent
- Export a single note to PDF
- **Export to Markdown**: one tap in the editor menu exports a `.md` file
- Pin notes (editor menu)
- **Share to yournote**: share text / links / images from other apps straight into a note
- **Home-screen widget**: recent notes plus a one-tap new-note shortcut right on the home screen
- Trash: deleted notes are permanently removed after 30 days
- Custom theme colors (green/blue/purple/orange/red/cyan/pink/indigo), dark mode, font size adjustment
- Bilingual UI (Chinese/English), follows the system by default; UI text never mixes languages (Chinese UI is all-Chinese, English UI is all-English)
- Encrypted backup: export/import `.yournote` backup files, encrypted with your own password (PBKDF2 + AES-GCM)
- Toast feedback on text copy/cut ("Copied" / "Cut")
- **Debug log** (in Settings):
  - Debug mode is on by default; records taps, keyboard, focus, and caret events
  - Log files are saved to the phone's Downloads folder (MediaStore, no permission needed on Android 10+; Android 9 and below requests storage permission on first save, manageable in system settings)
  - "Save log locally" and "Upload log to server" are two separate actions
  - After an upload, a **public link** is shown and stays visible in Settings forever (survives restarts); tap to copy or open. File names embed the version (e.g. `yournote-0.5-debug-…`)
  - Uncaught crashes are written to `crash-*.log`; upload failures and crash info also go into the log
- **Feedback** (in Settings): write ratings / ideas / bugs and upload them to Cloudflare R2 in one tap; the upload link also stays visible in Settings for forwarding to the developer

## Screenshots

<img src="docs/screenshots/home.png" width="280" alt="Home screen" />

Home screen: empty state shown when there are no notes (centered).

## Tech Stack

- Kotlin + Jetpack Compose (Material 3)
- Room (KSP) local database
- Navigation Compose
- Coroutines
- minSdk 24 / targetSdk 37

## Known-Issue Notes

The full investigation and final fix for "invisible caret after the keyboard pops up (iQOO Z9 / Android 15)" — precise caret-line scrolling — is documented in [Issue #2](https://github.com/arthur1573/yournote/issues/2).

## Building

Requirements: **JDK 21+** (JDK 11/17 fails to build), Android SDK (compileSdk 37).

Toolchain: Gradle 9.7.1 (via wrapper) · AGP 9.4.0 · Kotlin 2.4.20 · Compose BOM 2026.08.

```bash
./gradlew assembleDebug
```

Signed release builds are produced automatically by GitHub Actions. The CI uses a Docker build image (ghcr.io/arthur1573/yournote/build-env) and the pipeline is: build → upload GitHub Release → deploy Cloudflare Pages → update README links → upload Cloudflare R2 backup.

**Unified signing**: the release keystore lives in GitHub Secrets (`ANDROID_KEYSTORE_*`); CI and local builds share the same signature. To build locally with the same signature, just place a copy of `yournote-release.keystore` + `keystore.properties` in the project root — APKs built on any machine can then be installed over the official release.

## Download

**Stable links (never expire)**: fixed file names, auto-updated to the newest build on every release:

- Pages (direct, usually fast in China): <https://yournote-4v0.pages.dev/yournote-latest.apk>
- Cloudflare R2 (backup): <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>

**Dynamic entry**: every visit redirects to a fresh URL with a random parameter, so browsers never serve a cached copy:

- Pages (CDN-accelerated, usually faster in China): <https://yournote-4v0.pages.dev/api/dl>
- R2 (object storage, direct read): <https://yournote-4v0.pages.dev/api/dl-r2>

**Version-named links** (auto-updated on every release):

- Pages hash-named: <https://yournote-4v0.pages.dev/yournote-0.5-6d95a66.apk>
- Pages fixed-name: <https://yournote-4v0.pages.dev/yournote-0.5.apk>
- Cloudflare R2: <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.5.apk>
- [GitHub Releases](https://github.com/arthur1573/yournote/releases) (private repo; direct links require signing in to GitHub)

> Tip: check the file size after downloading — the complete APK is about 1.8 MB (1,849,023 bytes). If the size differs, the download was interrupted; delete and download again.

## License

MIT License, see [LICENSE](LICENSE).

> Note: backup encryption derives keys from the user's password; the code contains no hardcoded keys. Note bodies are stored in plaintext in the local database (a local-first design that stops casual access, not a determined attacker).
