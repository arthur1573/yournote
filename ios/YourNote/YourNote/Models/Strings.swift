import Foundation

/// Localized strings (Chinese / English), picked by the device language,
/// same behavior as the Android build.
enum Strings {
    static var s: L = Locale.current.language.languageCode?.identifier == "zh" ? zh : en

    struct L {
        let appName: String
        let searchPlaceholder: String
        let newNote: String
        let noNotesTitle: String
        let noNotesHint: String
        let settings: String
        let trash: String
        let titlePlaceholder: String
        let contentPlaceholder: String
        let preview: String
        let edit: String
        let exportMarkdown: String
        let insertImage: String
        let backlinkNotFound: String
        let moveToTrash: String
        let delete: String
        let cancel: String
        let restore: String
        let emptyTrash: String
        let backup: String
        let restoreBackup: String
        let backupExported: String
        let backupImported: String
        let backupFailed: String
        let language: String
        let darkMode: String
        let fontSize: String
        let debugMode: String
        let logSavedTo: String
        let pinned: String
        let unpin: String
        let autoSaved: String
        let done: String
        let indent: String
        let indentDecrease: String
        let indentNoTarget: String
    }

    static let zh = L(
        appName: "yournote",
        searchPlaceholder: "搜索笔记…",
        newNote: "新建笔记",
        noNotesTitle: "还没有笔记",
        noNotesHint: "点击右下角 + 新建笔记",
        settings: "设置",
        trash: "回收站",
        titlePlaceholder: "标题",
        contentPlaceholder: "开始输入…",
        preview: "预览",
        edit: "编辑",
        exportMarkdown: "导出为 Markdown",
        insertImage: "插入图片",
        backlinkNotFound: "未找到笔记：",
        moveToTrash: "移到回收站",
        delete: "删除",
        cancel: "取消",
        restore: "恢复",
        emptyTrash: "清空回收站",
        backup: "备份笔记",
        restoreBackup: "恢复笔记",
        backupExported: "备份已导出",
        backupImported: "备份已恢复",
        backupFailed: "操作失败",
        language: "语言",
        darkMode: "深色模式",
        fontSize: "字号",
        debugMode: "调试模式",
        logSavedTo: "日志保存在",
        pinned: "置顶",
        unpin: "取消置顶",
        autoSaved: "已自动保存",
        done: "完成",
        indent: "向右缩进",
        indentDecrease: "向左缩进",
        indentNoTarget: "请把光标放在要缩进的段落里"
    )

    static let en = L(
        appName: "yournote",
        searchPlaceholder: "Search notes…",
        newNote: "New Note",
        noNotesTitle: "No notes yet",
        noNotesHint: "Tap + to create one",
        settings: "Settings",
        trash: "Trash",
        titlePlaceholder: "Title",
        contentPlaceholder: "Start typing…",
        preview: "Preview",
        edit: "Edit",
        exportMarkdown: "Export as Markdown",
        insertImage: "Insert Image",
        backlinkNotFound: "Note not found: ",
        moveToTrash: "Move to Trash",
        delete: "Delete",
        cancel: "Cancel",
        restore: "Restore",
        emptyTrash: "Empty Trash",
        backup: "Backup Notes",
        restoreBackup: "Restore Notes",
        backupExported: "Backup exported",
        backupImported: "Backup restored",
        backupFailed: "Operation failed",
        language: "Language",
        darkMode: "Dark Mode",
        fontSize: "Font Size",
        debugMode: "Debug Mode",
        logSavedTo: "Logs saved to",
        pinned: "Pin",
        unpin: "Unpin",
        autoSaved: "Auto-saved",
        done: "Done",
        indent: "Indent",
        indentDecrease: "Outdent",
        indentNoTarget: "Place the cursor in the paragraph to indent"
    )
}
