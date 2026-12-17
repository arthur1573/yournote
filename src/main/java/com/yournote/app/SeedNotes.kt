package com.yournote.app

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Welcome notes: the README summary and a usage guide. On first launch the app
 * makes sure these two notes exist; later launches refresh them in place so
 * existing users see the latest descriptions without reinstalling.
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

    private val USAGE_ZH = """
快速上手：
• 新建笔记：主界面右下角 +（或命令面板 → 新建）
• 搜索：主界面顶部搜索框，全文多匹配高亮，点击可跳转
• 待办：编辑栏 ☑ 按钮插入，点击复选框直接勾选/取消
• 双链：输入 [[ 选择目标笔记；反向链接 / 未链接提及在编辑菜单
• 标签：正文写 #标签 自动识别，主界面标签栏点击筛选
• 录音：编辑栏麦克风；图片：编辑栏相册 / 相机（拍照直插）
• 缩进：编辑栏 ← → 图标整段缩进（Python 式，换行自动接续）
• 置顶：编辑菜单 → 置顶笔记
• 版本历史：编辑菜单 → 版本历史，可查看 / 还原任意版本
• 导出：编辑菜单 → 另存为 PDF / 导出 Markdown / TXT / HTML
• 朗读：编辑菜单 → 朗读全文（离线 TTS）
• 问我的笔记：主界面菜单 → 端侧 LLM 离线问答（首次使用按需下载模型，可选 9 档大小）
• 自动标签：编辑菜单 → 自动标签（端侧 LLM 建议，一键应用）
• 快捷记录：设置 → 快捷记录，开启后通知栏直接记一条
• 分享剪藏：其他 App 分享文本 → 新建 / 追加到今日笔记 / 存为书签
• 主屏小组件：长按桌面添加，随尺寸自适应显示 1–N 条笔记
• 加密：设置 → 笔记加密（E2EE），启用后全量加密，锁屏即不可读
• 备份：设置 → 加密备份，导出 / 导入 .yournote 文件
• 反馈：设置 → 反馈——提交的报告仅开发者可见

更多：详细功能说明见第一条笔记（README）。
""".trimIndent()

    private val USAGE_EN = """
Getting started:
• New note: + on the home screen (or command palette → New)
• Search: the search bar on top — full-text, multi-match highlight, tap to jump
• To-dos: ☑ button in the editor bar; tap the checkbox to check / uncheck
• Links: type [[ to pick a target note; backlinks / unlinked mentions live in the editor menu
• Tags: type #tag in the body — auto-detected; tap a tag in the home tag bar to filter
• Voice: mic in the editor bar; images: gallery / camera (straight into the note)
• Indent: ← → icons in the editor bar indent the whole paragraph (Python-style, wrapping follows)
• Pin: editor menu → Pin note
• Version history: editor menu → view / restore any past version
• Export: editor menu → Save as PDF / Markdown / TXT / HTML
• Read aloud: editor menu → reads the whole note (offline TTS)
• Ask my notes: home menu → on-device LLM Q&A, fully offline (model downloaded on first use; 9 sizes)
• Auto-tagging: editor menu → suggest tags with the on-device LLM
• Quick note: Settings → Quick note; a notification lets you jot from anywhere
• Share capture: share text from other apps → New note / Append to today's note / Save as bookmark
• Home widget: long-press the desktop to add; shows 1–N notes depending on size
• Encryption: Settings → Encrypt notes (E2EE) — full migration, unreadable while locked
• Backup: Settings → Encrypted backup, export / import .yournote files
• Feedback: Settings → Feedback — submitted reports are visible only to the developer

More details: see the first note (README).
""".trimIndent()

    /** All built-in seed titles, both languages. */
    fun allSeedTitles(): Set<String> = setOf(
        readmeTitle(zh = true), readmeTitle(zh = false),
        usageTitle(zh = true), usageTitle(zh = false)
    )

    /** True when [title] is one of the built-in seed titles (either language). */
    fun isSeedTitle(title: String?): Boolean {
        if (title.isNullOrBlank()) return false
        return title in allSeedTitles()
    }

    /** Current-language seed titles: README title and usage-guide title. */
    fun seedTitles(zh: Boolean): Pair<String, String> =
        readmeTitle(zh) to usageTitle(zh)

    /** Current-language seed bodies: README body and usage-guide body. */
    fun seedBodies(zh: Boolean): Pair<String, String> =
        (if (zh) README_ZH else README_EN) to (if (zh) USAGE_ZH else USAGE_EN)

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
     * Make sure the two welcome notes exist. This matches by decrypted title
     * instead of counting the vault: the built-in guide import also writes a
     * visible note on first launch, and an empty-vault-only check let it
     * suppress the README / usage seeds on a fresh install. Notes the user
     * deleted are left alone.
     */
    suspend fun ensureSeeded(context: Context) {
        withContext(Dispatchers.IO) {
            val dao = AppDatabase.getDatabase(context).noteDao()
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
            val targets = listOf(
                readmeTitle(zh) to (if (zh) README_ZH else README_EN),
                usageTitle(zh) to (if (zh) USAGE_ZH else USAGE_EN)
            )
            for ((title, body) in targets) {
                if (title in existing) continue
                if (title in deleted) continue
                dao.insertNote(
                    base.copy(
                        uuid = UUID.randomUUID().toString(),
                        title = E2eeManager.encryptText(title),
                        content = E2eeManager.encryptText(body)
                    )
                )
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
            val targets = listOf(
                readmeTitle(zh) to (if (zh) README_ZH else README_EN),
                usageTitle(zh) to (if (zh) USAGE_ZH else USAGE_EN)
            )
            refreshTargets(dao, notes, targets)
        }
    }

    /**
     * Refresh only the usage-guide seed from the bundled static text. The
     * README note itself is refreshed from the remote repo in ImportSources;
     * this keeps the offline guide aligned after an app update.
     */
    suspend fun refreshUsageInPlace(context: Context): Int {
        return withContext(Dispatchers.IO) {
            val zh = resolveStrings(SettingsManager(context).language) === ChineseStrings
            val dao = AppDatabase.getDatabase(context).noteDao()
            val notes = dao.getActiveNotesOnce()
            val targets = listOf(usageTitle(zh) to (if (zh) USAGE_ZH else USAGE_EN))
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
     * Backfill the import record for the README / usage guide so these seed
     * notes show up as a managed import on already-installed devices (delete
     * and sync from the import screen, like the life guide). Does nothing
     * when either seed note is missing or a record already exists.
     */
    suspend fun ensureImportedRecord(context: Context) {
        withContext(Dispatchers.IO) {
            val dao = AppDatabase.getDatabase(context).noteDao()
            val zh = resolveStrings(SettingsManager(context).language) === ChineseStrings
            val (readme, usage) = seedTitles(zh)
            val existing = dao.getActiveNotesOnce()
                .map { E2eeManager.decryptText(it.title) }.toSet()
            if (readme !in existing || usage !in existing) return@withContext
            if (ImportSources.getImportRecords(context)
                    .any { it.sourceId == ImportSources.APP_README_ID }
            ) return@withContext
            val now = System.currentTimeMillis()
            ImportSources.recordImport(
                context, ImportSources.APP_README_ID, readme, readme,
                listOf(readme, usage)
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

    private fun readmeTitle(zh: Boolean) = if (zh) "📖 关于 yournote" else "📖 About yournote"
    private fun usageTitle(zh: Boolean) = if (zh) "📝 使用方法" else "📝 Usage guide"

}
