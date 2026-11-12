package com.yournote.app

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Chapters no longer ship inside the APK, so tests cannot import them from the
 * old asset book directory any more. This fixture points the real guide source
 * at the markdown kept in `content/book` through file:// URLs, so the import
 * and sync code paths still run end to end (parse, hash, write) with no network.
 */
object BookFixture {

    fun source(context: Context): ImportSources.Source {
        val base = ImportSources.load(context).first { it.id == "guide-full" }
        val text = context.assets.open("guide_full.json").bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        val chapters = root.getJSONArray("chapters")
        val dir = File("content/book")
        for (i in 0 until chapters.length()) {
            val c = chapters.getJSONObject(i)
            val num = c.getString("num")
            val file = File(dir, "$num.md")
            c.put("url", "file://" + file.absolutePath)
        }
        val tmp = File.createTempFile("yournote-chapters", ".json")
        tmp.deleteOnExit()
        tmp.writeText(root.toString())
        return base.copy(chapters = "file://" + tmp.absolutePath)
    }
}
