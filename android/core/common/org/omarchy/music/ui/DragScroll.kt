package org.omarchy.music.ui

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import org.omarchy.music.DragScrollRules

/** A list that scrolls by itself while one of its rows is dragged near its top or its foot ([DragScrollRules]):
 *  everywhere a row is dragged by its ≡ (the queue, Rearrange, the Song options menu's list). The list has
 *  [dragScrollArea] and gives this to its rows ([LocalDragScroll]); a row's ≡ is a [dragHandle]. */
internal class DragScroll(val state: ScrollableState) {
    var top = 0f; var bottom = 0f                       // the list's edges in the window
    var dragging by mutableStateOf(false)
    @Volatile var pointerY = 0f                         // where the finger is, in the window
    @Volatile var scrolled: ((Float) -> Unit)? = null   // the list moved this far under the row being dragged
    // The row being dragged, for the others to slide out of its way: which list of rows (a list can hold two), where it
    // was, how many places it has gone, and how tall a row is
    var group by mutableStateOf<Any?>(null)
    var from by mutableStateOf(-1)
    var steps by mutableStateOf(0)
    var rowPx by mutableStateOf(0f)
    @Volatile var dy = 0f
    // The dragged row put back under the finger, each frame: a lazy list parks a row that has left the screen just
    // outside it, not where it belongs in the list, so what the list scrolled no longer says where the row is drawn
    // (5.3.16: dragged far, the row was drawn far off the list, over the seek bar, and couldn't be seen)
    var shift by mutableStateOf(0f)
    @Volatile var settle: (() -> Unit)? = null
}

/** How far this row is slid aside by the one being dragged past it ([DragScrollRules.slide]): eased while the drag
 *  goes on, and back at once when it ends (the rows are in their new order then). 0 for the dragged row itself. */
@Composable
internal fun dragSlide(group: Any?, index: Int): Float {
    val ds = LocalDragScroll.current ?: return 0f
    val on = ds.dragging && ds.group == group
    if (on && index == ds.from) return ds.shift   // the dragged row itself: held under the finger
    val to = if (on) DragScrollRules.slide(index, ds.from, ds.steps, ds.rowPx) else 0f
    val at by androidx.compose.animation.core.animateFloatAsState(to, if (on) androidx.compose.animation.core.tween(140) else androidx.compose.animation.core.snap())
    return at
}

internal val LocalDragScroll = compositionLocalOf<DragScroll?> { null }

@Composable
internal fun rememberDragScroll(state: ScrollableState): DragScroll {
    val ds = remember(state) { DragScroll(state) }
    val d = LocalDensity.current
    val edge = with(d) { 72.dp.toPx() }
    val fast = with(d) { 16.dp.toPx() }   // a frame, at full speed
    LaunchedEffect(ds) {
        snapshotFlow { ds.dragging }.collectLatest { on ->
            if (on) while (true) {
                withFrameNanos { }
                val v = DragScrollRules.speed(ds.pointerY, ds.top, ds.bottom, edge) * fast
                if (v != 0f) { val moved = runCatching { ds.state.scrollBy(v) }.getOrDefault(0f); if (moved != 0f) ds.scrolled?.invoke(moved) }
                ds.settle?.invoke()
            }
        }
    }
    return ds
}

/** The list itself: where its edges are. */
internal fun Modifier.dragScrollArea(ds: DragScroll): Modifier = onGloballyPositioned { val b = it.boundsInWindow(); ds.top = b.top; ds.bottom = b.bottom }

/** A row's ≡: dragged up or down. add: the row is this much further (the finger moved, or the list scrolled under
 *  it); end: let go; cancel: the drag was broken off. The row stays drawn while it is dragged, however far the list
 *  scrolls (a lazy list would otherwise drop a row that left the screen, and the drag with it). */
@Composable
internal fun dragHandle(key: Any?, start: () -> Unit, add: (Float) -> Unit, end: () -> Unit, cancel: () -> Unit = end,
                        group: Any? = null, index: Int = -1, rowPx: Float = 0f): Modifier {
    val indexNow by rememberUpdatedState(index); val rowNow by rememberUpdatedState(rowPx); val groupNow by rememberUpdatedState(group)
    val ds = LocalDragScroll.current
    val pinner = LocalPinnableContainer.current
    val startNow by rememberUpdatedState(start); val addNow by rememberUpdatedState(add)
    val endNow by rememberUpdatedState(end); val cancelNow by rememberUpdatedState(cancel)
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val held = remember { arrayOfNulls<PinnableContainer.PinnedHandle>(1) }
    val mine = remember { booleanArrayOf(false) }
    val lastY = remember { floatArrayOf(Float.NaN) }   // where the finger last was, kept inside the list
    val grab = remember { floatArrayOf(0f) }           // where on the ≡ the finger took hold
    val half = with(LocalDensity.current) { 22.dp.toPx() }
    fun inList(y: Float): Float = if (ds == null) y else DragScrollRules.kept(y, ds.top, ds.bottom, maxOf(half, ds.rowPx / 2f))
    fun stop() {
        held[0]?.release(); held[0] = null; lastY[0] = Float.NaN
        if (mine[0]) { mine[0] = false; ds?.dragging = false; ds?.scrolled = null; ds?.settle = null; ds?.shift = 0f; ds?.from = -1; ds?.steps = 0; ds?.dy = 0f }
    }
    DisposableEffect(ds) { onDispose { stop() } }
    return Modifier.onGloballyPositioned { at[0] = it }.pointerInput(key, ds) {
        fun y(local: androidx.compose.ui.geometry.Offset) = at[0]?.takeIf { it.isAttached }?.localToWindow(local)?.y
        detectVerticalDragGestures(
            onDragStart = { o ->
                held[0] = runCatching { pinner?.pin() }.getOrNull()
                if (ds != null) {
                    mine[0] = true
                    fun went(by: Float) { ds.dy += by; DragScrollRules.steps(ds.dy, ds.rowPx).let { if (it != ds.steps) ds.steps = it } }
                    ds.dy = 0f; ds.steps = 0; ds.group = groupNow; ds.from = indexNow; ds.rowPx = rowNow
                    ds.scrolled = { moved -> went(moved); addNow(moved) }
                    y(o)?.let { ds.pointerY = it; lastY[0] = inList(it) }
                    grab[0] = o.y; ds.shift = 0f
                    ds.settle = {
                        val top = y(androidx.compose.ui.geometry.Offset.Zero)   // where the ≡ is drawn now
                        if (top != null && !lastY[0].isNaN()) (lastY[0] - grab[0] - top).let { off -> if (kotlin.math.abs(off) > 0.5f) ds.shift += off }
                    }
                    ds.dragging = true
                }
                startNow()
            },
            onDragEnd = { stop(); endNow() },
            onDragCancel = { stop(); cancelNow() }) { ch, d ->
            ch.consume()
            // The row goes where the finger goes, but never out of the list: a finger flung past the list's top or foot
            // (the list scrolls then) carried the row off the screen with it, and it couldn't be seen until it was dropped
            var by = d
            if (ds != null) {
                val now = y(ch.position)
                if (now != null) { ds.pointerY = now; val kept = inList(now); if (!lastY[0].isNaN()) by = kept - lastY[0]; lastY[0] = kept }
                ds.dy += by; DragScrollRules.steps(ds.dy, ds.rowPx).let { if (it != ds.steps) ds.steps = it }
            }
            if (by != 0f) addNow(by)
        }
    }
}
