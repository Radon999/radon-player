package org.omarchy.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.omarchy.music.SavedShareRules

/** One saved card or clip: its file's name, where it is (the phone: its place in the Gallery; the PC: its path),
 *  whether it is a video, and when it was saved. */
class SavedShare(val name: String, val ref: String, val video: Boolean, val at: Long)

/** Utilities › Lyrics, Cards, and Clips: what the tab shows now. */
internal object SavedShares {
    var view by mutableStateOf("all")
    /** null: not looked yet */
    var all by mutableStateOf<List<SavedShare>?>(null)
    var open by mutableStateOf<SavedShare?>(null)
    var columns by mutableStateOf(3)
    /** counted up to look again (Refresh, and each time the tab opens) */
    var asked by mutableStateOf(0)

    private val small = object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > 60
    }
    fun kept(s: SavedShare): ImageBitmap? = synchronized(small) { small[s.ref + s.at] }
    fun keep(s: SavedShare, b: ImageBitmap) = synchronized(small) { small[s.ref + s.at] = b }
}

/** Utilities › Lyrics, Cards, and Clips: every lyrics card, song card, collage, Wrapped picture and clip you saved
 *  (Save, in each of them), newest first. Tap one to see it bigger and share it again, or open it. Nothing here is
 *  taken out of the folder by the app: they are your files. */
fun androidx.compose.foundation.lazy.LazyListScope.savedSharesView(ui: Ui) {
    val S = SavedShares
    val all = S.all
    val shown = all?.filter { SavedShareRules.shows(S.view, it.name, it.video) }
    item {
        val density = LocalDensity.current.density
        LaunchedEffect(S.asked) { S.all = withContext(Dispatchers.IO) { runCatching { savedShares() }.getOrDefault(emptyList()) } }
        Column(Modifier.fillMaxWidth().onSizeChanged { S.columns = SavedShareRules.columns(it.width / density) }.padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text("Every lyrics card, song card, collage and clip you saved with Save, newest first. Tap one to see it and share it again. " +
                "They are kept in $SAVED_PLACE, so they are yours to keep, copy or delete there.", style = T.sub)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SavedShareRules.VIEWS.forEach { (k, name) -> Chip(name, S.view == k) { S.view = k } }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill("Refresh", quiet = true) { S.asked++ }
            }
        }
    }
    if (shown == null) { item { Empty("Looking for your saved cards and clips…", "") }; return }
    if (shown.isEmpty()) {
        item { Empty(SavedShareRules.none(S.view), "Make a lyrics card, a song card or a clip (a song's options, or the Lyrics tab) and pick Save: it shows up here.") }
        return
    }
    item { Section(SavedShareRules.heading(S.view, shown.size)) }
    val n = S.columns
    val fit = shown.filter { fits(ui, SavedShareRules.title(it.name)) }
    if (fit.isEmpty()) noneFound(ui)
    fit.chunked(n).forEach { row ->
        item(key = "saved-" + row.first().ref + row.first().at) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { s -> Box(Modifier.weight(1f)) { SavedTile(s) } }
                repeat(n - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** A saved card or clip's small picture, loaded once and kept. */
@Composable
private fun savedPicture(s: SavedShare, px: Int, keep: Boolean): ImageBitmap? {
    val bmp by produceState(if (keep) SavedShares.kept(s) else null, s.ref, s.at, px) {
        if (value == null) value = withContext(Dispatchers.IO) { runCatching { savedSharePicture(s, px) }.getOrNull() }?.also { if (keep) SavedShares.keep(s, it) }
    }
    return bmp
}

@Composable
private fun SavedTile(s: SavedShare) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { SavedShares.open = s }) {
        Box(Modifier.fillMaxWidth().aspectRatio(9f / 16f).clip(RoundedCornerShape(10.dp)).background(C.light)
            .border(1.dp, C.line, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            val bmp = savedPicture(s, 480, keep = true)
            if (bmp != null) Image(bmp, s.name, Modifier.fillMaxWidth().aspectRatio(9f / 16f), contentScale = ContentScale.Crop)
            if (s.video) Text("▶", color = Color.White, style = T.title,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 5.dp))
        }
        Text(SavedShareRules.title(s.name), style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 2.dp))
    }
}

/** The one tapped: bigger, with Share (the PC: Copy), Open, and on the PC Show in folder. */
@Composable
internal fun SavedShareDialog() {
    val s = SavedShares.open ?: return
    val close = { SavedShares.open = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(SavedShareRules.title(s.name), style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(380.dp).aspectRatio(9f / 16f).clip(RoundedCornerShape(12.dp)).background(C.darker), contentAlignment = Alignment.Center) {
                    val bmp = savedPicture(s, 1100, keep = false) ?: SavedShares.kept(s)
                    if (bmp != null) Image(bmp, s.name, Modifier.height(380.dp).aspectRatio(9f / 16f), contentScale = ContentScale.Fit)
                    if (s.video) Text("▶", color = Color.White, style = T.title,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)).clickable { openSaved(s) }.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                Text(when (SavedShareRules.kind(s.name, s.video)) { "clip" -> "Clip"; "lyrics" -> "Lyrics card"; else -> "Card" } +
                    (if (s.video) " · Open plays it" else ""), style = T.sub, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (SAVED_SHOW_IN_FOLDER) TextButton({ showSaved(s) }) { Text("Show in folder", color = C.muted) }
                TextButton({ if (!openSaved(s)) org.omarchy.music.Music.toast("Couldn't open it") }) { Text("Open", color = C.muted) }
                TextButton({ if (!shareSaved(s)) org.omarchy.music.Music.toast("Couldn't share it") }) { Text(SHARE_PICTURE, color = C.accent) }
            }
        },
        dismissButton = { TextButton(close) { Text("Close", color = C.muted) } })
}
