package com.yournote.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Lightweight knowledge-graph view (Obsidian Graph View, local-first).
 *
 * - Nodes = active notes; edges = `[[title]]` links inside notes.
 * - Nodes are laid out on a circle (deterministic by note id) — enough for a
 *   personal vault of dozens of notes; no heavy force-simulation.
 * - Tap a node to open that note.
 */
@Composable
fun GraphView(
    notes: List<Note>,
    accent: Color,
    onNodeTap: (Int) -> Unit
) {
    if (notes.isEmpty()) return

    // Build edge list: note A -> note B when A's content links to B's title.
    val titleToId = remember(notes) {
        notes.associateBy { decodeTitle(it.title) }
    }
    data class Edge(val from: Int, val to: Int)
    val edges = remember(notes) {
        val out = mutableListOf<Edge>()
        for (n in notes) {
            val body = runCatching { E2eeManager.decryptText(n.content) }.getOrDefault("")
            for (m in "\\[\\[([^\\]]+)\\]\\]".toRegex().findAll(body)) {
                val target = titleToId[decodeTitle(m.groupValues[1].trim())]
                if (target != null && target.id != n.id) out.add(Edge(n.id, target.id))
            }
        }
        out
    }

    // Deterministic ring layout: angle by note id hash, so the graph is stable.
    val radiusPx = with(LocalDensity.current) { 150.dp.toPx() }
    val nodeR = with(LocalDensity.current) { 14.dp.toPx() }
    val positions = remember(notes) {
        val n = notes.size
        notes.map { note ->
            val angle = (note.id * 2.0 * Math.PI / n)
            note.id to Offset(
                x = radiusPx * cos(angle).toFloat(),
                y = radiusPx * sin(angle).toFloat()
            )
        }.toMap()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(notes) {
                    detectTapGestures { tap ->
                        // Which node did the user tap?
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        var best: Int? = null
                        var bestDist = Float.MAX_VALUE
                        for ((id, p) in positions) {
                            val dx = tap.x - (cx + p.x)
                            val dy = tap.y - (cy + p.y)
                            val d = dx * dx + dy * dy
                            if (d < (nodeR * 2.2f) * (nodeR * 2.2f) && d < bestDist) {
                                bestDist = d
                                best = id
                            }
                        }
                        best?.let(onNodeTap)
                    }
                }
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            // Edges
            for (e in edges) {
                val a = positions[e.from] ?: continue
                val b = positions[e.to] ?: continue
                drawLine(
                    color = accent.copy(alpha = 0.35f),
                    start = Offset(cx + a.x, cy + a.y),
                    end = Offset(cx + b.x, cy + b.y),
                    strokeWidth = 2f
                )
            }
            // Nodes
            for ((id, p) in positions) {
                drawCircle(
                    color = accent,
                    radius = nodeR,
                    center = Offset(cx + p.x, cy + p.y)
                )
            }
        }
    }
}

/** E2EE titles are encrypted; when E2EE is off they are plain. A best-effort key
 * for matching `[[X]]` links to notes. */
private fun decodeTitle(raw: String): String {
    return runCatching { E2eeManager.decryptText(raw) }.getOrDefault(raw).trim()
        .lowercase().replace(Regex("\\s+"), " ")
}
