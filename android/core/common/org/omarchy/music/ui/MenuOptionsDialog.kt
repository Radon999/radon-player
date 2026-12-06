package org.omarchy.music.ui

import androidx.compose.foundation.clickable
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
    fun set(h: Set<String>) { hidden = h; Prefs.setText(R.PREF, R.write(h)) }
    val close = { ui.menuEdit = false }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Song options menu", style = T.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Ticked: in the menu. Untick the ones you never use. " + R.note(hidden) + ".", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
                R.ALL.forEach { o ->
                    Row(Modifier.fillMaxWidth().clickable { set(R.toggled(hidden, o.id)) }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(o.id !in hidden, { set(R.toggled(hidden, o.id)) }, colors = CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted, checkmarkColor = C.light))
                        Text(o.name, style = T.body.copy(color = if (o.id in hidden) C.muted else C.fg))
                    }
                }
                Text("Some options only show for certain songs (Download for a song you haven't got, Cut/Separate… for a file of yours).", style = T.sub, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(close) { Text("Done", color = C.accent) } },
        dismissButton = { if (hidden.isNotEmpty()) TextButton({ set(emptySet()) }) { Text("Show all", color = C.muted) } })
}
