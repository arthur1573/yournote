# yournote · Your Notes

> [中文](README.md) | **English**  
> ![CI status](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)
> ![R2 quota](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fr2-usage.json&style=flat&logo=cloudflare)

A **local-first** Android notes app built with Kotlin, Jetpack Compose and Room. Notes stay on the device by default: no account, no uploaded body, no cloud service. When you need multiple devices, you can optionally sync to your own private GitHub repo with end-to-end encryption; keys never leave the device.

## Download

- Download page: <https://yournote-apk.pages.dev/>
- Pages (fixed link, always points to the latest build): <https://yournote-apk.pages.dev/yournote-latest.apk>
- Cloudflare R2 (backup): <https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>

Signed APK, about 4 MB; sideload to install. Not published to any app store.

## Highlights

- View / edit modes, autosave, full-text search with highlighted matches; rich text (bold, italic, todos, lists), image insertion and voice notes.
- Wiki links, backlinks, `#tag` labels, todo summary, related notes and command palette.
- Export PDF / Markdown / TXT / HTML, passphrase-encrypted backup and restore.
- RSS feeds are deduplicated on import; external notes import chapter by chapter.
- Version history, trash (recoverable for 30 days), optional end-to-end encryption.
- Optional sync to a private GitHub repo; settings follow the account across devices.
- Theme color, dark mode, font size, bilingual UI, home-screen widget, app lock.

## Licence

MIT License, see [LICENSE](LICENSE). Without encryption the body is stored in plain text in the local database; with E2EE enabled, titles, bodies and images are all encrypted and unreadable while locked.

![Star History](https://pub-a307354ef46d491a977537361a335951.r2.dev/star-history.svg)
