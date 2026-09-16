package com.yournote.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Built-in template seed data and placeholder resolution.
 *  Templates live in the Room `templates` table; built-ins are seeded on
 *  first launch (isSystem=true, editable but not deletable). */
object NoteTemplates {

    fun builtin(): List<TemplateEntity> = listOf(
        TemplateEntity(name = "空白笔记", content = "", isSystem = true, sortOrder = 0),
        TemplateEntity(
            name = "会议纪要",
            content = "日期：{{date}}　时间：{{time}}\n\n" +
                "## 参会人\n- \n\n" +
                "## 议程\n- \n\n" +
                "## 讨论要点\n- \n\n" +
                "## 行动项\n- [ ] \n- [ ] \n- [ ] ",
            isSystem = true,
            sortOrder = 1
        ),
        TemplateEntity(
            name = "待办清单",
            content = "- [ ] 任务 1\n- [ ] 任务 2\n- [ ] 任务 3\n- [ ] ",
            isSystem = true,
            sortOrder = 2
        ),
        TemplateEntity(
            name = "读书笔记",
            content = "书名：\n\n" +
                "## 核心观点\n- \n\n" +
                "## 摘录\n> \n\n" +
                "## 感想\n- ",
            isSystem = true,
            sortOrder = 3
        ),
        TemplateEntity(
            name = "日记",
            content = "# {{date}}\n天气：\n心情：\n\n" +
                "## 今日要事\n- \n\n" +
                "## 记录\n- ",
            isSystem = true,
            sortOrder = 4
        )
    )

    /** Replaces {{date}} / {{time}} / {{datetime}} placeholders. */
    fun resolve(content: String): String {
        val now = Date()
        return content
            .replace("{{date}}", SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(now))
            .replace("{{time}}", SimpleDateFormat("HH:mm", Locale.getDefault()).format(now))
            .replace("{{datetime}}", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(now))
    }
}
