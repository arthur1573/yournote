package com.yournote.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Global tap recorder for debug mode.
 *
 * Taps are observed on the [PointerEventPass.Initial] pass and never consumed,
 * so children (buttons, list rows, text fields) behave exactly as before and
 * scrolling/dragging still works. A gesture counts as a tap only when it
 * stays inside a small slop and ends quickly; drags and scrolls are ignored.
 *
 * Privacy: only the page route, the tap position, the window size and the
 * gesture duration land in the log. Nothing is read from the composable
 * tree — no note titles, no note bodies, no search terms, no pasted text.
 */
fun Modifier.debugTapLog(
    enabled: Boolean,
    route: () -> String
): Modifier = composed {
    if (!enabled) return@composed this
    val currentRoute by rememberUpdatedState(route)
    pointerInput(Unit) {
        val slop = 14.dp.toPx()
        val maxTapMs = 600L
        val scope = this
        val density = this.density

        var pointerDown = false
        var downAt = 0L
        var downPos = Offset.Zero
        var maxMove = 0f

        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                // Multi-touch (pinch, two-finger scroll) is not a UI tap.
                if (event.changes.size > 1) {
                    pointerDown = false
                    continue
                }
                if (change.pressed && !pointerDown) {
                    pointerDown = true
                    downAt = change.uptimeMillis
                    downPos = change.position
                    maxMove = 0f
                } else if (change.pressed && pointerDown) {
                    val moved = (change.position - downPos).getDistance()
                    if (moved > maxMove) maxMove = moved
                } else if (!change.pressed && pointerDown) {
                    pointerDown = false
                    val duration = change.uptimeMillis - downAt
                    if (duration in 0..maxTapMs && maxMove <= slop) {
                        val xDp = with(density) { downPos.x.toDp() }.value.toInt()
                        val yDp = with(density) { downPos.y.toDp() }.value.toInt()
                        // Re-read the size at tap time: rotation, keyboard and
                        // split-screen all resize this node mid-session.
                        val wDp = with(density) { scope.size.width.toDp() }.value.toInt()
                        val hDp = with(density) { scope.size.height.toDp() }.value.toInt()
                        val movedDp = with(density) { maxMove.toDp() }.value.toInt()
                        DebugLog.tap(
                            route = currentRoute(),
                            xDp = xDp,
                            yDp = yDp,
                            widthDp = wDp,
                            heightDp = hDp,
                            durationMs = duration,
                            moveDp = movedDp
                        )
                    }
                }
            }
        }
    }
}
