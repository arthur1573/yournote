package com.yournote.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalNoteActionsTest {

    @Test
    fun `parseSearch extracts chinese keyword`() {
        assertEquals("小狗", LocalNoteActions.parseSearch("好的，我先查一下。[搜索:小狗]\n然后回答你。"))
    }

    @Test
    fun `parseSearch extracts english keyword case-insensitive`() {
        assertEquals("meeting notes", LocalNoteActions.parseSearch("[Search: meeting notes]"))
    }

    @Test
    fun `parseSearch returns null when absent`() {
        assertNull(LocalNoteActions.parseSearch("直接回答，不需要搜索。"))
    }

    @Test
    fun `stripActions removes search blocks but keeps prose`() {
        val out = LocalNoteActions.stripActions("先搜索[搜索:小狗]，然后回答：小狗很可爱。")
        assertEquals("先搜索，然后回答：小狗很可爱。", out)
    }

    @Test
    fun `stripActions removes full create-note block`() {
        val answer = "我来创建。[创建笔记:关于小狗]\n小狗的介绍：小狗是人类的朋友。[笔记结束]\n完成。"
        val out = LocalNoteActions.stripActions(answer)
        assertEquals("我来创建。完成。", out.replace(Regex("\\s+"), ""))
    }

    @Test
    fun `buildSearchContext lists hits or reports none`() {
        val notesById = mapOf(
            1 to Note(id = 1, title = "小狗", content = "小狗很忠诚。"),
        )
        val hits = listOf(LocalAnswerEngine.Hit(1, "小狗", "小狗很忠诚。", 90))
        val ctx = LocalNoteActions.buildSearchContext("小狗", hits, notesById)
        assertEquals("根据“小狗”搜索到以下笔记：\n【小狗】\n小狗很忠诚。\n", ctx)

        val none = LocalNoteActions.buildSearchContext("不存在", emptyList(), emptyMap())
        assertEquals("没有找到与“不存在”相关的笔记。", none)
    }
}
