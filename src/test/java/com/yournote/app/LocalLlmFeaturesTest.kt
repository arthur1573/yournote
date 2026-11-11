package com.yournote.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile

/**
 * Feature-level checks for the on-device model surface: the five user-facing
 * actions (title, tags, summary, action items, ask-my-notes), their prompt
 * shaping, their output parsing, and the model-file gate that decides whether
 * those actions are offered at all.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class LocalLlmFeaturesTest {

    // ---------- 1. auto title ----------

    @Test
    fun `title strips quotes brackets and takes one line`() {
        assertEquals("周末复盘", LocalLlm.parseSuggestedTitle("《周末复盘》\n第二行不要"))
        assertEquals("周末复盘", LocalLlm.parseSuggestedTitle("“周末复盘”。"))
    }

    @Test
    fun `title is capped and blank output yields null`() {
        // 60 distinct characters (not a repeated phrase, so no echo collapsing)
        val sixty = (0x4e00..0x4e3b).map { it.toChar() }.joinToString("")
        assertEquals(30, LocalLlm.parseSuggestedTitle(sixty)!!.length)
        assertNull(LocalLlm.parseSuggestedTitle("   \n  "))
        assertNull(LocalLlm.parseSuggestedTitle(null))
    }

    // ---------- 2. auto tags ----------

    @Test
    fun `tags split on chinese and ascii separators`() {
        assertEquals(
            listOf("读书", "效率", "复盘"),
            LocalLlm.parseSuggestedTags("读书、效率, 复盘")
        )
    }

    @Test
    fun `tags drop hash bullets duplicates and unusable words`() {
        val parsed = LocalLlm.parseSuggestedTags("#读书 -效率 *读书 ·复盘 workflow 这是一个特别特别特别长的标签")
        assertEquals(listOf("读书", "效率", "复盘"), parsed)
        assertFalse(parsed.any { it.contains("workflow") })
    }

    @Test
    fun `at most five tags are kept`() {
        val raw = (1..8).joinToString("、") { "标${'签'}$it" }
        assertTrue(LocalLlm.parseSuggestedTags(raw).size <= 5)
    }

    @Test
    fun `real model output with bullet tags is cleaned`() {
        // Actual Llama-3.2-1B output on a Chinese note.
        assertEquals(
            listOf("转写", "转换", "血糖", "血糖试纸"),
            LocalLlm.parseSuggestedTags("• 转写\n• 转换\n• 血糖\n• 血糖试纸")
        )
    }

    @Test
    fun `real model title echo is collapsed`() {
        // Actual output: the opening line was repeated verbatim.
        assertEquals("周末复盘", LocalLlm.parseSuggestedTitle("周末复盘周末复盘"))
        assertEquals("周报", LocalLlm.parseSuggestedTitle("周报周报周报"))
        assertEquals("季度复盘", LocalLlm.parseSuggestedTitle("季度复盘"))
    }

    // ---------- 3. action items ----------

    @Test
    fun `action items keep bullets stripped and drop the none placeholder`() {
        assertEquals(
            listOf("买牛奶", "写周报"),
            LocalLlm.parseActionItems("- 买牛奶\n- 写周报")
        )
        assertTrue(LocalLlm.parseActionItems("- （无）").isEmpty())
        assertTrue(LocalLlm.parseActionItems("（无）").isEmpty())
    }

    @Test
    fun `real model output numbering is stripped from todos`() {
        // Actual Llama-3.2-1B output: "- 1. …" double prefixes.
        val raw = "- 1. 通过周末复盘完成录音转写功能并优化导出失败率。\n- 2. 下周一先补上转写失败的样本。"
        assertEquals(
            listOf("通过周末复盘完成录音转写功能并优化导出失败率。", "下周一先补上转写失败的样本。"),
            LocalLlm.parseActionItems(raw)
        )
    }

    @Test
    fun `action items prompt asks for one bullet per line`() {
        val p = LocalLlm.buildActionItemsPrompt("周五交报告，顺便买牛奶")
        assertTrue(p.contains("以“- ”开头"))
        assertTrue(p.contains("周五交报告"))
        assertTrue(p.endsWith("行动项："))
        assertTrue(LocalLlm.buildActionItemsPrompt("  ").isEmpty())
    }

    // ---------- 4. ask my notes (RAG) ----------

    @Test
    fun `rag prompt embeds retrieved notes and the question`() {
        val notes = mapOf(
            1 to Note(id = 1, title = "旅行清单", content = "护照\n充电器\n转换插头"),
            2 to Note(id = 2, title = "报销", content = "发票拍照上传")
        )
        val hits = listOf(
            LocalAnswerEngine.Hit(1, "旅行清单", "护照", 80),
            LocalAnswerEngine.Hit(2, "报销", "发票", 40)
        )
        val prompt = LocalLlm.buildRagPrompt("出国要带什么", hits, notes)
        assertTrue(prompt.contains("【旅行清单】"))
        assertTrue(prompt.contains("转换插头"))
        assertTrue(prompt.contains("出国要带什么"))
        assertTrue(prompt.contains("[创建笔记:标题]"))
    }

    @Test
    fun `rag prompt without hits falls back to the bare question`() {
        assertEquals("今天吃什么", LocalLlm.buildRagPrompt("今天吃什么", emptyList(), emptyMap()))
    }

    @Test
    fun `rag prompt caps hits at six and each body at 600 chars`() {
        val notes = (1..8).associateWith { id ->
            Note(id = id, title = "N$id", content = "字".repeat(1000))
        }
        val hits = (1..8).map { LocalAnswerEngine.Hit(it, "N$it", "", 10) }
        val prompt = LocalLlm.buildRagPrompt("q", hits, notes)
        assertTrue(prompt.contains("【N6】"))
        assertFalse(prompt.contains("【N7】"))
        // 8 notes × 600 would be 4800; capped context must stay far below that
        assertTrue(prompt.length < 4200)
    }

    // ---------- 5. model file gate ----------

    private fun fakeModel(approxBytes: Long) =
        LocalLlm.ModelDef("test", "Test", "", "test.gguf", approxBytes, 0, "https://example.com/x")

    private fun tempFile(bytes: Int, magic: String = "GGUF"): File {
        val f = File.createTempFile("model", ".gguf")
        f.deleteOnExit()
        RandomAccessFile(f, "rw").use { raf ->
            raf.write(magic.toByteArray(Charsets.US_ASCII))
            raf.setLength(bytes.toLong())
        }
        return f
    }

    @Test
    fun `a gguf of the expected size validates`() {
        val f = tempFile(10_000_000)
        assertTrue(LocalLlm.validateModel(f, fakeModel(10_000_000)))
    }

    @Test
    fun `truncated or non gguf files are rejected`() {
        val truncated = tempFile(10_000_000)
        assertFalse(LocalLlm.validateModel(truncated, fakeModel(20_000_000)))
        val html = tempFile(10_000_000, "<ht")
        assertFalse(LocalLlm.validateModel(html, fakeModel(10_000_000)))
        assertFalse(LocalLlm.validateModel(File("/tmp/does-not-exist.gguf"), fakeModel(10_000_000)))
    }

    @Test
    fun `no downloaded model hides the model powered actions`() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val def = LocalLlm.CATALOG.first()
        val f = LocalLlm.localFile(ctx, def)
        f.parentFile?.mkdirs()
        runCatching { f.delete() }
        runCatching { File(f.path + ".done").delete() }
        assertTrue(LocalLlm.downloaded(ctx).isEmpty())
        assertFalse(LocalLlm.downloaded(ctx).any { it.id == def.id })
    }
}
