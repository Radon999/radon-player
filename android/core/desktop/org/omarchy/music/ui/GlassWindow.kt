package org.omarchy.music.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import java.awt.Window
import org.omarchy.music.SimplisticRules
import org.omarchy.music.logWarn

/** (9.1) The PC's main window while Simplistic mode or the Simple look is on and the window is see-through (Windows and macOS): a window the
 *  desktop shows through can't have the system's own title bar, so the app draws one: drag it to move the window, twice
 *  clicked (or its square) it fills the screen, and the edges size it as ever. On Linux see-through windows were never
 *  shown on some desktops (see [DesktopWidgets]), so there the window stays as it was, the blurred cover behind it all. */
object GlassWindow {
    val possible = System.getProperty("os.name").lowercase().let { "win" in it || "mac" in it }
    val on: Boolean get() = possible && Simplistic.shown && Simplistic.seeThrough

    /** Where the window was before it filled the screen (null: it doesn't). */
    private var before by mutableStateOf<java.awt.Rectangle?>(null)
    val full: Boolean get() = before != null
    fun fill(w: Window) {
        val b = before
        if (b != null) { before = null; w.bounds = b; return }
        before = w.bounds
        // (not the taskbar: an undecorated window told to be maximized covers it)
        val g = w.graphicsConfiguration ?: return
        val s = g.bounds; val i = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(g)
        w.setBounds(s.x + i.left, s.y + i.top, s.width - i.left - i.right, s.height - i.top - i.bottom)
    }
    /** The system's own title bar is back: a window that filled the screen is maximized the usual way. */
    fun leave(state: WindowState) { if (before != null) { before = null; state.placement = WindowPlacement.Maximized } }

    /** Windows: a click on its taskbar button minimizes it, as any window (without a title bar it isn't told it can). */
    fun taskbar(w: Window) {
        if (!System.getProperty("os.name").lowercase().contains("win")) return
        runCatching {
            val u = com.sun.jna.platform.win32.User32.INSTANCE
            val hwnd = com.sun.jna.platform.win32.WinDef.HWND(com.sun.jna.Native.getWindowPointer(w) ?: return)
            val gwl = com.sun.jna.platform.win32.WinUser.GWL_STYLE
            u.SetWindowLong(hwnd, gwl, u.GetWindowLong(hwnd, gwl) or 0x00020000 /* WS_MINIMIZEBOX */ or 0x00080000 /* WS_SYSMENU */)
        }.onFailure { logWarn("the see-through window's taskbar button", it) }
    }
}

private val BAR = 34.dp

@Composable
fun FrameWindowScope.GlassFrame(state: WindowState, close: () -> Unit, content: @Composable () -> Unit) {
    LaunchedEffect(Unit) {
        GlassWindow.taskbar(window)
        if (state.placement == WindowPlacement.Maximized) { state.placement = WindowPlacement.Floating; kotlinx.coroutines.delay(150); if (!GlassWindow.full) GlassWindow.fill(window) }
    }
    val full = GlassWindow.full
    val shape = RoundedCornerShape(if (full) 0.dp else 12.dp)
    val barPx = with(LocalDensity.current) { BAR.toPx() }
    CompositionLocalProvider(LocalSolid provides SimplisticRules.solid(Simplistic.seeAmount)) {
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().clip(shape)) {
            val below = (constraints.maxHeight - barPx).coerceAtLeast(0f)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().height(BAR)) {
                    // (the background's top, as if the bar and the app under it were one)
                    CompositionLocalProvider(LocalGlassBelow provides below) { SimplisticBackdrop() }
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        val name: @Composable () -> Unit = {
                            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                                var last = 0L
                                awaitPointerEventScope { while (true) {
                                    val e = awaitPointerEvent(PointerEventPass.Initial)
                                    if (e.type == PointerEventType.Press) { val now = System.currentTimeMillis()
                                        if (now - last < 400) { last = 0; GlassWindow.fill(window) } else last = now }
                                } }
                            }, contentAlignment = Alignment.CenterStart) {
                                Text("Radon Player", style = T.sub.copy(color = C.fg.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                                    modifier = Modifier.padding(start = 14.dp))
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight()) { if (full) name() else WindowDraggableArea(Modifier.fillMaxSize()) { name() } }
                        BarButton("min") { state.isMinimized = true }
                        BarButton(if (full) "back" else "max") { GlassWindow.fill(window) }
                        BarButton("close") { close() }
                    }
                }
                Box(Modifier.fillMaxWidth().weight(1f)) { CompositionLocalProvider(LocalGlassTop provides barPx) { content() } }
            }
            if (!full) Box(Modifier.fillMaxSize().border(1.dp, Color.White.copy(alpha = 0.16f), shape))
        }
    }
}

/** The title bar's buttons, drawn as Windows draws them. */
@Composable
private fun BarButton(what: String, onClick: () -> Unit) {
    Box(Modifier.width(44.dp).fillMaxHeight().clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        val col = C.fg.copy(alpha = 0.85f)
        androidx.compose.foundation.Canvas(Modifier.size(10.dp)) {
            val w = size.width; val s = 1.1f * density
            when (what) {
                "min" -> drawLine(col, Offset(0f, w / 2), Offset(w, w / 2), s)
                "max" -> drawRect(col, Offset.Zero, Size(w, w), style = Stroke(s))
                "back" -> { drawRect(col, Offset(0f, w * 0.22f), Size(w * 0.78f, w * 0.78f), style = Stroke(s))
                    drawLine(col, Offset(w * 0.22f, 0f), Offset(w, 0f), s); drawLine(col, Offset(w, 0f), Offset(w, w * 0.78f), s) }
                else -> { drawLine(col, Offset.Zero, Offset(w, w), s); drawLine(col, Offset(w, 0f), Offset(0f, w), s) }
            }
        }
    }
}
