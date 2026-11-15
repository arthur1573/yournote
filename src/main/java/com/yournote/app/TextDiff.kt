package com.yournote.app

/**
 * Line-level diff used by the version-history "what changed" view.
 *
 * Plain LCS over lines — a note is small (a few hundred lines), so the
 * quadratic table is fine and no dependency is needed. Very long texts
 * degrade to "everything replaced" rather than allocating a huge table.
 */
object TextDiff {

    enum class Kind { SAME, ADDED, REMOVED }

    data class Line(val text: String, val kind: Kind)

    /** Above this the DP table gets too large (~1200² ints ≈ 5.7 MB). */
    private const val MAX_LINES = 1200

    fun diff(old: String, new: String): List<Line> {
        val a = old.split('\n')
        val b = new.split('\n')
        if (a.size > MAX_LINES || b.size > MAX_LINES) {
            return a.map { Line(it, Kind.REMOVED) } + b.map { Line(it, Kind.ADDED) }
        }
        val n = a.size
        val m = b.size
        // dp[i][j] = length of the LCS of a[i until end] and b[j until end].
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            val row = dp[i]
            val next = dp[i + 1]
            for (j in m - 1 downTo 0) {
                row[j] = if (a[i] == b[j]) next[j + 1] + 1 else maxOf(next[j], row[j + 1])
            }
        }
        val out = ArrayList<Line>(n + m)
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    out.add(Line(a[i], Kind.SAME))
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(Line(a[i], Kind.REMOVED))
                    i++
                }
                else -> {
                    out.add(Line(b[j], Kind.ADDED))
                    j++
                }
            }
        }
        while (i < n) {
            out.add(Line(a[i], Kind.REMOVED))
            i++
        }
        while (j < m) {
            out.add(Line(b[j], Kind.ADDED))
            j++
        }
        return out
    }

    /** (added, removed) line counts, for a one-line "N+ M−" summary. */
    fun count(lines: List<Line>): Pair<Int, Int> {
        var added = 0
        var removed = 0
        for (line in lines) when (line.kind) {
            Kind.ADDED -> added++
            Kind.REMOVED -> removed++
            else -> Unit
        }
        return added to removed
    }

    /** True when the two texts differ only in ways the user would not see. */
    fun isIdentical(old: String, new: String): Boolean =
        old.replace("\r\n", "\n").trimEnd() == new.replace("\r\n", "\n").trimEnd()
}
