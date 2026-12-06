package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.MenuOptionsRules
import org.omarchy.music.Prefs

/** Song options menu (Settings › Personalization, and the menu's own foot): every option that can be left out of the
 *  menu, ticked while it is in it ([MenuOptionsRules]). Saved as it is ticked. */
@Composable
internal fun MenuOptionsDialog(ui: Ui) {
    val R = MenuOptionsRules
    var hidden by remember { mutableStateOf(R.parse(Prefs.text(R.PREF))) }
    var order by remember { mutableStateOf(R.order(Prefs.text(R.ORDER))) }
    fun set(h: Set<String>) { hidden = h; Prefs.setText(R.PREF, R.write(h)) }
    fun move(id: String, by: Int) { order = R.moved(order, id, by); Prefs.setText(R.ORDER, R.writeOrder(order)) }
    fun drag(id: String, steps: Int) { order = R.dragged(order, id, steps); Prefs.setText(R.ORDER, R.writeOrder(order)) }
    val rowH = 48.dp
    val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { rowH.toPx() }
    val own = hidden.isNotEmpty() || order != R.ALL.map { it.id }
    val close = { ui.menuEdit = false }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Song options menu", style = T.title) },
        text = {
            val scroll = rememberScrollState()
            val ds = rememberDragScroll(scroll)
            androidx.compose.runtime.CompositionLocalProvider(LocalDragScroll provides ds) {
            Column(Modifier.dragScrollArea(ds).verticalScroll(scroll)) {
                Text("Ticked: in the menu. Untick the ones you never use. Drag the ≡ of one up or down the menu, or tap ▲ ▼ to move it a place. " + R.note(hidden, order) + ".", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
                order.forEachIndexed { i, id -> androidx.compose.runtime.key(id) {
                    val o = R.byId(id) ?: R.ALL[0]
                    var dy by remember(id) { androidx.compose.runtime.mutableFloatStateOf(0f) }
                    Row(Modifier.fillMaxWidth().height(rowH).zIndex(if (dy != 0f) 1f else 0f).graphicsLayer(translationY = dy + dragSlide("options", i))
                        .background(if (dy != 0f) C.fg.copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(id !in hidden, { set(R.toggled(hidden, id)) }, colors = CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted, checkmarkColor = C.light))
                        Text(o.name, style = T.body.copy(color = if (id in hidden) C.muted else C.fg), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).clickable { set(R.toggled(hidden, id)) })
                        IconButton(Ico.UP, if (i > 0) C.accent else C.muted.copy(alpha = 0.3f), 18.dp, 6.dp, desc = "Move ${o.name} up") { move(id, -1) }
                        IconButton(Ico.DOWN, if (i < order.size - 1) C.accent else C.muted.copy(alpha = 0.3f), 18.dp, 6.dp, desc = "Move ${o.name} down") { move(id, 1) }
                        // ≡: dragged up or down, the row follows the finger and lands that many places away
                        Box(Modifier.size(40.dp).then(dragHandle(id, start = { dy = 0f }, add = { dy += it },
                            end = { val steps = Math.round(dy / rowPx); dy = 0f; if (steps != 0) drag(id, steps) }, cancel = { dy = 0f }, group = "options", index = i, rowPx = rowPx)),
                            contentAlignment = Alignment.Center) { Icon(Ico.GRIP, C.muted, 20.dp) }
                    }
                } }
                Text("Play, Select… and the options of the place you are in keep their own places in the menu.", style = T.sub, modifier = Modifier.padding(top = 6.dp))
                Text("Some options only show for certain songs (Download for a song you haven't got, Cut/Separate… for a file of yours).", style = T.sub, modifier = Modifier.padding(top = 6.dp))
            }
            }
        },
        confirmButton = { TextButton(close) { Text("Done", color = C.accent) } },
        dismissButton = { if (own) TextButton({ set(emptySet()); order = R.ALL.map { it.id }; Prefs.setText(R.ORDER, "") }) { Text("Reset", color = C.muted) } })
}
