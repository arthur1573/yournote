package com.yournote.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Welcome note: the README summary. On first launch the app makes sure this
 * note exists; later launches refresh it in place so existing users see the
 * latest description without reinstalling. The former built-in usage-guide
 * note is pruned from upgraded devices.
 */
object SeedNotes {

    private const val PREFS = "yournote_settings"
    private const val KEY_DELETED_SEEDS = "deleted_seed_titles"

    private val README_ZH = """
# yournote · 你的笔记

> **中文** | [English](README_EN.md)  
> ![CI 状态](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

一款**本地优先**的 Android 笔记应用，Kotlin + Jetpack Compose + Room 构建。笔记默认只存在本机：不注册账号、不上传正文、不依赖云端服务。需要多设备时再手动接上自己的 GitHub 私有仓库，可选端到端加密，密钥不离开设备。

## 下载

- 下载页面：<https://yournote-apk.pages.dev/>
- Pages（直链，发版自动指向最新构建）：<https://yournote-apk.pages.dev/yournote-latest.apk>
- Cloudflare R2（备用）：<https://pub-a307354ef46d491a977537361a335951.r2.dev/yournote-latest.apk>


## 主要功能

- 查看 / 编辑双模式、自动保存、全文搜索与高亮跳转；富文本（加粗、斜体、待办、列表）、图片插入与录音笔记。
- 双向链接、反向链接、标签 `#tag`、待办汇总、相关笔记与命令面板。
- 导出 PDF / Markdown / TXT / HTML，口令加密备份与恢复。
- RSS 订阅去重入库，外部笔记按章节导入。
- 版本历史、回收站（30 天可恢复）、可选端到端加密。
- 可选 GitHub 私有仓同步，设置随账号在换机后恢复。
- 主题色、深色模式、字号调节、中英双语、主屏小组件、应用锁。

## 开源

MIT License，见 [LICENSE](LICENSE)。未启用加密时正文在本地数据库为明文存储；启用 E2EE 后标题、正文、图片全部加密，锁屏即不可读。
""".trimIndent()

    private val README_EN = """
# yournote · Your Notes

> [中文](README.md) | **English**  
> ![CI status](https://img.shields.io/endpoint?url=https%3A%2F%2Fpub-a307354ef46d491a977537361a335951.r2.dev%2Fci-status.json&style=flat&logo=github)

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
""".trimIndent()

    /** All built-in seed titles, both languages. */
    fun allSeedTitles(): Set<String> = setOf(
        readmeTitle(zh = true), readmeTitle(zh = false)
    )

    /** True when [title] is one of the built-in seed titles (either language). */
    fun isSeedTitle(title: String?): Boolean {
        if (title.isNullOrBlank()) return false
        return title in allSeedTitles()
    }

    /** Current-language README seed title. */
    fun readmeTitle(zh: Boolean): String =
        if (zh) "📖 关于 yournote" else "📖 About yournote"

    /** Current-language README seed body. */
    fun readmeBody(zh: Boolean): String =
        if (zh) README_ZH else README_EN

    /** The former usage-guide seed titles (both languages), kept to prune
     *  notes already created on devices upgrading from an older build. */
    private fun legacyUsageTitles(): Set<String> =
        setOf("📝 使用方法", "📝 Usage guide")

    /** Remember that the user deleted this seed note so it is not re-seeded. */
    fun markDeleted(context: Context, title: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = (prefs.getStringSet(KEY_DELETED_SEEDS, emptySet()) ?: emptySet()).toMutableSet()
        set.add(title)
        prefs.edit().putStringSet(KEY_DELETED_SEEDS, set).apply()
    }

    /** Clear the deletion mark when the user restores a seed note from the trash. */
    fun markRestored(context: Context, title: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = (prefs.getStringSet(KEY_DELETED_SEEDS, emptySet()) ?: emptySet()).toMutableSet()
        set.remove(title)
        prefs.edit().putStringSet(KEY_DELETED_SEEDS, set).apply()
    }

    /**
     * Make sure the README welcome note exists. This matches by decrypted title
     * instead of counting the vault: the built-in guide import also writes a
     * visible note on first launch, and an empty-vault-only check let it
     * suppress the README seed on a fresh install. Notes the user deleted are
     * left alone. Legacy usage-guide notes are pruned first.
     */
    suspend fun ensureSeeded(context: Context) {
        withContext(Dispatchers.IO) {
            val dao = AppDatabase.getDatabase(context).noteDao()
            pruneLegacyUsage(context, dao)
            val zh = resolveStrings(SettingsManager(context).language) === ChineseStrings
            val existing = dao.getActiveNotesOnce()
                .map { E2eeManager.decryptText(it.title) }.toSet()
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val deleted = prefs.getStringSet(KEY_DELETED_SEEDS, emptySet()) ?: emptySet()

            val now = System.currentTimeMillis()
            val base = Note(
                title = "", content = "",
                timestamp = now, createdAt = now, updatedAt = now, pinned = false
            )
            val targets = listOf(readmeTitle(zh) to (if (zh) README_ZH else README_EN))
            for ((title, body) in targets) {
                if (title in existing) continue
                if (title in deleted) continue
                dao.insertNote(
                    base.copy(
                        uuid = StableIds.uuid("yn:readme:" + if (zh) "zh" else "en"),
                        title = E2eeManager.encryptText(title),
                        content = E2eeManager.encryptText(body)
                    )
                )
            }
        }
    }

    /**
     * Soft-delete the legacy usage-guide notes on devices upgrading from an
     * older build. They are no longer seeded; existing copies are moved to the
     * trash and marked deleted so nothing re-creates them.
     */
    private suspend fun pruneLegacyUsage(context: Context, dao: NoteDao) {
        val now = System.currentTimeMillis()
        dao.getActiveNotesWithHiddenOnce().forEach { note ->
            val title = runCatching { E2eeManager.decryptText(note.title) }.getOrNull()
            if (title != null && title in legacyUsageTitles()) {
                dao.softDeleteNote(note.id, now)
                markDeleted(context, title)
            }
        }
    }

    /**
     * Refresh the seeded notes in place after an app update (title and body
     * matched by current title, E2EE-aware). If a user renamed or deleted a
     * seed note, it is left alone. Returns how many notes were updated.
     */
    suspend fun refreshInPlace(context: Context): Int {
        return withContext(Dispatchers.IO) {
            val zh = resolveStrings(SettingsManager(context).language) === ChineseStrings
            val dao = AppDatabase.getDatabase(context).noteDao()
            val notes = dao.getActiveNotesOnce()
            val targets = listOf(readmeTitle(zh) to (if (zh) README_ZH else README_EN))
            refreshTargets(dao, notes, targets)
        }
    }

    private suspend fun refreshTargets(
        dao: NoteDao,
        notes: List<Note>,
        targets: List<Pair<String, String>>
    ): Int {
        var changed = 0
        for ((expectedTitle, expectedBody) in targets) {
            val note = notes.firstOrNull {
                E2eeManager.decryptText(it.title) == expectedTitle
            } ?: continue
            val currentBody = E2eeManager.decryptText(note.content)
            if (currentBody == expectedBody) continue
            dao.updateNote(
                note.copy(
                    content = E2eeManager.encryptText(expectedBody),
                    updatedAt = System.currentTimeMillis()
                )
            )
            changed++
        }
        return changed
    }

    /** Compatibility wrapper kept for the launch-time refresh call. */
    suspend fun sync(context: Context): Boolean = refreshInPlace(context) > 0

    /**
     * Backfill the import record for the README seed note so it shows up as a
     * managed import on already-installed devices (delete and sync from the
     * import screen, like the life guide). Does nothing when the README note
     * is missing or a record already exists.
     */
    suspend fun ensureImportedRecord(context: Context) {
        withContext(Dispatchers.IO) {
            val dao = AppDatabase.getDatabase(context).noteDao()
            val zh = resolveStrings(SettingsManager(context).language) === ChineseStrings
            val readme = readmeTitle(zh)
            val existing = dao.getActiveNotesOnce()
                .map { E2eeManager.decryptText(it.title) }.toSet()
            if (readme !in existing) return@withContext
            if (ImportSources.getImportRecords(context)
                    .any { it.sourceId == ImportSources.APP_README_ID }
            ) return@withContext
            val now = System.currentTimeMillis()
            ImportSources.recordImport(
                context, ImportSources.APP_README_ID, readme, readme,
                listOf(readme)
            )
            ImportSources.writeSyncMeta(
                context,
                ImportSources.SyncMeta(
                    sourceId = ImportSources.APP_README_ID,
                    lastCheckAt = now, lastSyncAt = now,
                    state = ImportSources.STATE_UP_TO_DATE
                )
            )
        }
    }

}
