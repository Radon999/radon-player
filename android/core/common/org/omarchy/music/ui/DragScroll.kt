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
internal fun dragHandle(key: Any?, start: () -> Unit, add: (Float) -> Unit, end: () -> Unit, cancel: () -> Unit = end): Modifier {
    val ds = LocalDragScroll.current
    val pinner = LocalPinnableContainer.current
    val startNow by rememberUpdatedState(start); val addNow by rememberUpdatedState(add)
    val endNow by rememberUpdatedState(end); val cancelNow by rememberUpdatedState(cancel)
    val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val held = remember { arrayOfNulls<PinnableContainer.PinnedHandle>(1) }
    val mine = remember { booleanArrayOf(false) }
    fun stop() {
        held[0]?.release(); held[0] = null
        if (mine[0]) { mine[0] = false; ds?.dragging = false; ds?.scrolled = null }
    }
    DisposableEffect(ds) { onDispose { stop() } }
    return Modifier.onGloballyPositioned { at[0] = it }.pointerInput(key, ds) {
        fun y(local: androidx.compose.ui.geometry.Offset) = at[0]?.takeIf { it.isAttached }?.localToWindow(local)?.y
        detectVerticalDragGestures(
            onDragStart = { o ->
                held[0] = runCatching { pinner?.pin() }.getOrNull()
                if (ds != null) { mine[0] = true; ds.scrolled = { moved -> addNow(moved) }; y(o)?.let { ds.pointerY = it }; ds.dragging = true }
                startNow()
            },
            onDragEnd = { stop(); endNow() },
            onDragCancel = { stop(); cancelNow() }) { ch, d ->
            ch.consume()
            if (ds != null) y(ch.position)?.let { ds.pointerY = it }
            addNow(d)
        }
    }
}
