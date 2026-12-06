package org.omarchy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.omarchy.music.CutRules
import org.omarchy.music.TimeTypedRules

/** The time beside a Starts or Ends slider, which can be tapped to type the time instead of dragging to it
 *  ([TimeTypedRules]): underlined, so it shows it can be. shown: the time as the screen writes it; secs: what it is;
 *  longest: the song's length (0: not known); what: "Starts", "The first song ends at"…; set: the time typed. */
@Composable
internal fun TimeTap(shown: String, secs: Double, longest: Double, what: String, style: TextStyle, modifier: Modifier = Modifier,
                     enabled: Boolean = true, set: (Double) -> Unit) {
    var typing by remember { mutableStateOf<String?>(null) }
    Text(shown, style = style.copy(color = if (enabled) C.accent else style.color, textDecoration = if (enabled) TextDecoration.Underline else null),
        maxLines = 1, softWrap = false, modifier = modifier.clickable(enabled = enabled) { typing = CutRules.clock(secs) })
    val text = typing ?: return
    val ok = TimeTypedRules.ok(text, longest)
    val done = { TimeTypedRules.parse(text)?.takeIf { ok }?.let { set(it); typing = null }; Unit }
    AlertDialog(onDismissRequest = { typing = null }, containerColor = C.light,
        title = { Text(what, style = T.title) },
        text = {
            Column {
                Field(text, TimeTypedRules.HINT) { v -> typing = v.filter { it.isDigit() || it == ':' || it == '.' || it == ',' }.take(12) }
                Text(TimeTypedRules.says(text, longest), style = T.sub.copy(color = if (ok) C.accent else C.muted), modifier = Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = { TextButton(done, enabled = ok) { Text("Set", color = if (ok) C.accent else C.muted) } },
        dismissButton = { TextButton({ typing = null }) { Text("Cancel", color = C.muted) } })
}
