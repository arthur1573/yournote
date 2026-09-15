# yournote · Your Notes

A local-first Android notes app built with Kotlin + Jetpack Compose + Room.
All note data stays on your device; no cloud service is required (the only
network capability is **manually** uploading debug logs for troubleshooting).

## Features

- Create, edit, and auto-save notes
- Full-text search with multi-match highlighting (light/dark green pairs) and jump-to-any-match
- Insert images into note body (centered, screen-adaptive, tap for full screen); keyboard closes and the caret is not stolen after insert
- Editor bottom toolbar: bold / italic / strikethrough / to-do / list
- **Paragraph indent**: rendering preserves auto-wrapping, and wrapped lines follow the paragraph indent
- Export a single note to PDF
- **Export to Markdown**: one tap in the editor menu exports a `.md` file
- **Backlinks**: write `[[note name]]` in the body to get a tappable link that jumps to the matching note
- Pin notes (editor menu)
- **Share to yournote**: share text / links / images from other apps straight into a note
- Trash: deleted notes are permanently removed after 30 days
- Custom theme colors (green/blue/purple/orange/red/cyan/pink/indigo), dark mode, font size adjustment
- Bilingual UI (Chinese/English), follows the system by default; UI text never mixes languages (Chinese UI is all-Chinese, English UI is all-English)
- Encrypted backup: export/import `.yournote` backup files, encrypted with your own password (PBKDF2 + AES-GCM)
- Toast feedback on text copy/cut ("Copied" / "Cut")
- **Debug log** (in Settings):
  - Debug mode is on by default; records taps, keyboard, focus, and caret events
  - Log files are saved to the phone's Downloads folder (MediaStore, no permission needed on Android 10+; Android 9 and below requests storage permission on first save, manageable in system settings)
  - "Save log locally" and "Upload log to server" are two separate actions
  - After a successful upload, a **tappable, copyable download link** is shown so you can forward it to others
  - Uncaught crashes are written to `crash-*.log`; upload failures and crash info also go into the log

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

Requirements: JDK 17+, Android SDK (compileSdk 37).

```bash
./gradlew assembleDebug
```

Signed release builds are produced automatically by GitHub Actions. The CI uses a Docker build image (ghcr.io/arthur1573/yournote/build-env) and the pipeline is: build → upload GitHub Release → deploy Cloudflare Pages → update README links → upload Cloudflare R2 backup.

## Download

**Dynamic entry (recommended)**: every visit redirects to a fresh download URL with a random parameter, so browsers never serve a cached copy:

- Pages (CDN-accelerated, usually faster in China): <https://yournote-4v0.pages.dev/api/dl>
- R2 (object storage, direct read): <https://yournote-4v0.pages.dev/api/dl-r2>

**Fixed links** (auto-updated to the latest build on every release):

- Pages hash-named (filename contains the build hash, auto-updated): <https://yournote-4v0.pages.dev/yournote-0.5-3d2704c.apk>
- Pages fixed-name: <https://yournote-4v0.pages.dev/yournote-0.5.apk>
- Cloudflare R2: <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-0.5.apk>
- [GitHub Releases](https://github.com/arthur1573/yournote/releases) (private repo; direct links require signing in to GitHub)

> Tip: check the file size after downloading — the complete APK is about 9.0 MB (9,030,559 bytes). If the size differs, the download was interrupted; delete and download again.

## License

MIT License, see [LICENSE](LICENSE).

> Note: backup encryption derives keys from the user's password; the code contains no hardcoded keys. Note bodies are stored in plaintext in the local database (a local-first design that stops casual access, not a determined attacker).
