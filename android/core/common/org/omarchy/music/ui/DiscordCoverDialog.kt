package org.omarchy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.omarchy.music.AlbumCoverRules
import org.omarchy.music.DiscordCovers
import org.omarchy.music.DiscordPickRules
import org.omarchy.music.Music
import org.omarchy.music.Pictures
import org.omarchy.music.Track
import org.omarchy.music.splitArtists

/** (9.1.7, the owner's) Options › Wrong Discord cover displayed: the picture Discord shows for this album, put right once
 *  for every song of it: one of the covers found online, or any picture's address (found on Google, say). */
@Composable
fun DiscordCoverDialog(ui: Ui, songs: List<Track>) {
    val t = songs[0]
    val name = t.album.ifBlank { t.title }
    val lead = splitArtists(t.artist).firstOrNull() ?: t.artist
    val close = { ui.discordCoverFor = null }
    val links = LocalUriHandler.current
    var text by remember(songs) { mutableStateOf("") }
    var said by remember(songs) { mutableStateOf("") }
    var busy by remember(songs) { mutableStateOf(false) }
    var found by remember(songs) { mutableStateOf<List<Pictures.Choice>?>(null) }
    var now by remember(songs) { mutableStateOf(DiscordCovers.of(t)) }
    val mine = remember(songs) { DiscordCovers.picked(t) != null }
    LaunchedEffect(songs) { Music.bg({ DiscordCovers.choices(t) }) { c, _ -> found = c ?: emptyList(); now = DiscordCovers.of(t) } }
    val url = DiscordPickRules.address(text)?.takeIf { DiscordPickRules.problem(text).isEmpty() }
    fun use(u: String) {
        busy = true; said = ""
        Music.bg({ DiscordCovers.check(u) }) { why, _ ->
            busy = false
            if (why == "") {
                DiscordCovers.setPicked(songs, u); close()
                Music.toast(if (t.album.isBlank()) "Discord shows that picture for “${t.title}”" else "Discord shows that picture for every song on “${t.album}”")
            } else said = why ?: DiscordPickRules.NO_NET
        }
    }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Discord cover of “$name”", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArtImage(url ?: now, 72.dp)
                    Text(when {
                        url != null -> "The picture at the address below"
                        now == null -> "Discord shows Radon Player's icon: no cover has been found online"
                        mine -> "Discord shows this one now: you chose it"
                        else -> "Discord shows this one now: the app found it"
                    }, style = T.sub, modifier = Modifier.padding(start = 12.dp))
                }
                Text(if (t.album.isBlank()) "What you choose is for this song (it has no album)." else "What you choose is for every song on this album.",
                    style = T.sub, modifier = Modifier.padding(top = 10.dp))
                val f = found
                Text(when { f == null -> "Looking for covers online…"; f.isEmpty() -> "No covers found online."; else -> "FOUND ONLINE: TAP THE RIGHT ONE" },
                    style = T.time, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                if (!f.isNullOrEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in f.take(12)) Column(Modifier.clickable(enabled = !busy) { use(c.url) }) { ArtImage(c.thumb, 84.dp); Text(c.from, style = T.time) }
                }
                Text("OR A PICTURE'S ADDRESS", style = T.time, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                Text((if (onPhone) "Search Google, tap the right picture so it opens large, hold it" else "Search Google, click the right picture so it opens large, right-click it") +
                    " and copy the image's address (not the page's), then paste it here.", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Pill("Search Google Images", quiet = true) { runCatching { links.openUri(DiscordPickRules.search(lead, AlbumCoverRules.parent(t.album).ifEmpty { name })) } }
                }
                Field(text, "https://…") { text = it; said = "" }
                (if (busy) "Checking that the picture opens…" else said.ifEmpty { DiscordPickRules.problem(text) }).takeIf { it.isNotEmpty() }
                    ?.let { Text(it, style = T.sub, modifier = Modifier.padding(top = 6.dp)) }
                Text("Only the address is used: nothing is uploaded.", style = T.sub, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { Row {
            if (mine) TextButton({ DiscordCovers.setPicked(songs, ""); close(); Music.toast("The app finds the cover for “$name” again") }) { Text("Let the app find it", color = C.muted) }
            TextButton({ url?.let { use(it) } }, enabled = url != null && !busy) { Text("Use it", color = if (url != null && !busy) C.accent else C.muted) }
        } },
        dismissButton = { TextButton(close) { Text("Close", color = C.muted) } })
}
