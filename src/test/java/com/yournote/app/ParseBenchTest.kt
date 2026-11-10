package com.yournote.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Timing probe for the editor's first-frame work: opening a note parses the
 * whole body into blocks on the UI thread, so a long imported chapter is a
 * good worst case. Prints timings; asserts only a very loose ceiling so it
 * still catches an accidental quadratic regression without being flaky on a
 * slow CI box.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ParseBenchTest {

    @Test
    fun parseLongestChapter() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val raw = app.assets.open("book/08.md").bufferedReader().use { it.readText() }
        println("BENCH chars=${raw.length} lines=${raw.count { it == '\n' }}")

        val m = Class.forName("com.yournote.app.MainActivityKt")
            .getDeclaredMethod("parseBlocks", String::class.java)
        m.isAccessible = true

        val timings = (0 until 3).map { i ->
            val t0 = System.nanoTime()
            m.invoke(null, raw)
            val ms = (System.nanoTime() - t0) / 1_000_000
            println("BENCH run$i ms=$ms")
            ms
        }
        val best = timings.min()
        println("BENCH best=$best ms")
        assert(best < 900) { "first-frame parse of a long chapter took $best ms" }
    }
}
