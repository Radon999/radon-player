package org.omarchy.music.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.MostPlayed
import org.omarchy.music.Music
import org.omarchy.music.PlayEditRules
import org.omarchy.music.PlaysApart
import org.omarchy.music.Prefs
import org.omarchy.music.Track

/** Edit plays… (one song's options): the song's play count put right by hand ([PlayEditRules]), with what it is for
 *  and a word about keeping the statistics true said first. */
@Composable
internal fun PlayEditDialog(ui: Ui, t: Track) {
    val R = PlayEditRules
    val close = { ui.playsFor = null }
    val shown = remember(t.id) { runCatching { Music.playCounts()[PlaysApart.playKey(t)] ?: 0 }.getOrDefault(0) }
    val delta = remember(t.id) { R.deltaOf(R.parse(Prefs.text(R.PREF)), t.artist, t.title, t.album) }
    var text by remember(t.id) { mutableStateOf(shown.toString()) }
    val want = R.typed(text)
    val ok = want != null && want != shown
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Edit plays: “${t.title}”", style = T.title, maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(R.NOTE, style = T.sub)
                Text(R.HONEST, style = T.sub.copy(color = C.fg), modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
                Field(text, "How many times you have played it") { v -> text = v.filter { it.isDigit() || it == ',' }.take(9) }
                Text(R.summary(shown, want, delta), style = T.sub.copy(color = if (ok) C.accent else C.muted), modifier = Modifier.padding(top = 4.dp))
                Text("Counts for all time (Most played, sorting by plays, the song's play count), not for one month or year: plays added by hand " +
                    "have no dates. Last.fm itself isn't changed.", style = T.sub, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton({
                if (want != null && ok) {
                    Prefs.setText(R.PREF, R.write(R.set(R.parse(Prefs.text(R.PREF)), t.artist, t.title, t.album, shown, want)))
                    MostPlayed.edited(t.id, want - shown); Music.savedVersion++
                    Music.toast(R.doneText(t.title, want)); close()
                }
            }, enabled = ok) { Text("Save", color = if (ok) C.accent else C.muted) }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}
