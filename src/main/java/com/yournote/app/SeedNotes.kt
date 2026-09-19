package com.yournote.app

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * First-run seed notes: on an empty vault the app inserts two welcome notes —
 * #1 the README summary, #2 a usage guide — so a fresh install immediately has
 * something to read and to try. Content is chosen by the active UI language.
 */
object SeedNotes {

    private val README_ZH = """
yournote · 你的笔记 —— 一款本地优先的 Android 笔记应用（Kotlin + Jetpack Compose + Room 构建）。

数据只保存在设备本地，不依赖任何云端服务；可选端到端加密与端侧大模型。唯一联网能力是手动上传调试日志 / 反馈，以及按需下载本地 AI 模型。

核心功能：
• 创建、编辑、自动保存；全文搜索多匹配高亮
• 富文本：加粗 / 斜体 / 删除线 / 待办 / 列表
• 插入图片（居中、自适应、点击全屏、拍照直插）；录音笔记（m4a）
• 段落缩进：光标所在段落整段向右/向左缩进（Python 式，保留自动换行）
• 反向链接 / 未链接提及 / 相关笔记（Obsidian 式）
• 标签系统 #tag（自动识别、高亮、标签栏筛选）+ 自动标签（端侧 LLM 建议）
• 任务汇总、笔记统计、命令面板 + 全局搜索
• 版本历史：每次离开编辑页自动存档，可查看 / 还原任意版本
• 端到端加密（E2EE）：主密码 + AES-256-GCM，标题/正文/图片加密存储
• 本地 AI：问我的笔记（9 档模型，完全离线）、笔记朗读（TTS）
• 导出 PDF / Markdown / TXT / HTML；加密备份 .yournote
• 分享剪藏（多模式）、快捷记录、主屏小组件、回收站（30 天）
• 中英双语、自定义主题色、深色模式、字号调节

技术栈：Kotlin + Compose (Material 3) · Room (KSP) · llama.cpp（NDK）· minSdk 24 / targetSdk 37

开源：MIT License
""".trimIndent()

    private val README_EN = """
yournote · Your Notes — a local-first Android notes app built with Kotlin + Jetpack Compose + Room.

All data stays on your device; no cloud service is required. Optional end-to-end encryption and on-device LLM. The only network capabilities are manually uploading debug logs / feedback, and downloading local AI models on demand.

Core features:
• Create, edit, auto-save; full-text search with multi-match highlight
• Rich text: bold / italic / strikethrough / to-do / lists
• Insert images (centered, adaptive, full-screen, camera capture); voice notes (m4a)
• Paragraph indent: indent / outdent the whole paragraph (Python-style, auto-wrap preserved)
• Backlinks / unlinked mentions / related notes (Obsidian-style)
• Tags #tag (auto-detect, highlight, tag bar filter) + auto-tagging (on-device LLM)
• Tasks overview, statistics, command palette + global search
• Version history: auto-snapshot on leaving the editor — view / restore any version
• End-to-end encryption (E2EE): master password + AES-256-GCM, titles/content/images encrypted
• Local AI: Ask my notes (9 models, fully offline), read aloud (TTS)
• Export PDF / Markdown / TXT / HTML; encrypted backup .yournote
• Share capture (multi-mode), quick note, home-screen widget, trash (30 days)
• Bilingual UI, custom theme colors, dark mode, font size

Tech stack: Kotlin + Compose (Material 3) · Room (KSP) · llama.cpp (NDK) · minSdk 24 / targetSdk 37

License: MIT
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



    /** Insert the two welcome notes when the vault is empty. Returns true when seeded. */
    suspend fun seedIfEmpty(context: Context): Boolean {
        return withContext(Dispatchers.IO) {
            val dao = AppDatabase.getDatabase(context).noteDao()
            if (dao.countActiveNotes() > 0) return@withContext false
            val zh = resolveStrings(SettingsManager(context).language) === ChineseStrings
            val now = System.currentTimeMillis()
            val base = Note(
                title = "", content = "",
                timestamp = now, createdAt = now, updatedAt = now, pinned = false
            )
            dao.insertNote(
                base.copy(
                    uuid = UUID.randomUUID().toString(),
                    title = E2eeManager.encryptText(readmeTitle(zh)),
                    content = E2eeManager.encryptText(if (zh) README_ZH else README_EN)
                )
            )
            dao.insertNote(
                base.copy(
                    uuid = UUID.randomUUID().toString(),
                    title = E2eeManager.encryptText(usageTitle(zh)),
                    content = E2eeManager.encryptText(if (zh) USAGE_ZH else USAGE_EN)
                )
            )
            true
        }
    }

    /**
     * Keep the seeded notes in sync with the current in-app content: after an
     * app update the README / usage-guide notes are refreshed in place (title
     * and body matched by their current title, E2EE-aware), so existing users
     * see the latest descriptions without reinstalling. If a user renamed or
     * deleted a seed note, it is left alone.
     */
    suspend fun sync(context: Context): Boolean {
        return withContext(Dispatchers.IO) {
            val zh = resolveStrings(SettingsManager(context).language) === ChineseStrings
            val dao = AppDatabase.getDatabase(context).noteDao()
            val notes = dao.getActiveNotesOnce()
            val targets = listOf(
                readmeTitle(zh) to (if (zh) README_ZH else README_EN),
                usageTitle(zh) to (if (zh) USAGE_ZH else USAGE_EN)
            )
            var changed = false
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
                changed = true
            }
            changed
        }
    }

    private fun readmeTitle(zh: Boolean) = if (zh) "📖 关于 yournote" else "📖 About yournote"
    private fun usageTitle(zh: Boolean) = if (zh) "📝 使用方法" else "📝 Usage guide"

}
