package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.time.Instant
import java.util.Date
import org.omarchy.music.DjHistory
import org.omarchy.music.Music
import org.omarchy.music.QueueHistory
import org.omarchy.music.QueueHistoryRules
import org.omarchy.music.Track

// (9.2.4) Queue History in Now playing's queue: the button above Your queues, and the songs already played above the ones to
// come, so the queue scrolls up as well as down. The PC's queue widget shows the same (DesktopWidgets).

/** "3:42 PM" for today's, with the day before it for an earlier one. */
internal fun playedWhen(at: Long, now: Long = System.currentTimeMillis()): String {
    val zone = java.time.ZoneId.systemDefault()
    val t = Instant.ofEpochSecond(at).atZone(zone); val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val clock = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(at * 1000))
    return when (val days = java.time.temporal.ChronoUnit.DAYS.between(t.toLocalDate(), today)) {
        0L -> clock
        1L -> "Yesterday $clock"
        in 2..6 -> t.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()) + " " + clock
        else -> if (days < 0) clock else DateFormat.getDateInstance(DateFormat.SHORT).format(Date(at * 1000)) + " " + clock
    }
}

/** What the button's second line says. */
internal fun queueHistorySub(n: Int, open: Boolean): String = when {
    open && n == 0 -> "Nothing has played before this song in this queue yet"
    open -> "$TAP_CAP again to hide the songs already played"
    else -> "$TAP_CAP to see the songs already played in this queue"
}
private val TAP_CAP get() = TAP.cap()

/** The button, above Your queues. */
internal fun LazyListScope.queueHistoryButton(n: Int) {
    val open = QueueHistory.shown
    item("hist") { QHead("Queue History · $n  " + if (open) "▾" else "▸", queueHistorySub(n, open), null, onTitle = { QueueHistory.shown = !open }) {} }
}

/** The songs that have played, the oldest first, then the one that's on. */
internal fun LazyListScope.queueHistoryRows(list: List<QueueHistoryRules.Played>, playing: Track?, ui: Ui) {
    if (!QueueHistory.shown) return
    if (list.isNotEmpty()) item("histhead") { QHead("Already played", "The oldest first. $TAP_CAP one to go back to it: the queue goes on from there", null) {} }
    itemsIndexed(list, key = { i, p -> "h$i-${p.at}-${p.track.id}" }) { _, p -> PlayedSong(p, ui) }
    if (playing != null) item("histnow") {
        QHead("Playing now", listOf(playing.title, playing.artist).filter { it.isNotEmpty() }.joinToString(" · "), "Hide history") { QueueHistory.shown = false }
    }
}

/** How many lines [queueHistoryRows] puts in the list: with the ones above it, where "Playing now" is. */
internal fun queueHistoryLines(n: Int, playing: Boolean): Int = (if (n > 0) n + 1 else 0) + if (playing) 1 else 0

/** Opened: the list goes to the song that's on, with the last songs played just above it (scrolling up goes further
 *  back). Hidden again: to the top. nowAt: "Playing now"'s place in the list. */
@Composable
internal fun QueueHistoryScroll(list: LazyListState, nowAt: Int) {
    val open = QueueHistory.shown
    val was = remember { booleanArrayOf(open) }
    LaunchedEffect(open) {
        if (was[0] == open) return@LaunchedEffect
        was[0] = open
        if (open) list.scrollToItem(nowAt.coerceAtLeast(0), -(list.layoutInfo.viewportSize.height * 6 / 10)) else list.scrollToItem(0)
    }
}

/** A song that played, with when: tapped, the queue goes back to it; held (a right-click), its options. */
@Composable
private fun PlayedSong(p: QueueHistoryRules.Played, ui: Ui) = OldSong(p.track, playedWhen(p.at), ui) { QueueHistory.goBack(p) }

/** (9.2.6) A song of one of the DJ's sets, opened in DJ History or DJ Coming Up: a little further in; tapped, it plays. */
@Composable
internal fun DjSetSong(t: Track, ui: Ui) = OldSong(t, "", ui, Modifier.padding(start = 14.dp)) { DjHistory.play(t) }

@Composable
private fun OldSong(t: Track, end: String, ui: Ui, modifier: Modifier = Modifier, tap: () -> Unit) {
    val place = RowPlace(listOf(t), 0)
    val checked = ui.selecting && ui.picked(t, place)
    Row(modifier.fillMaxWidth().height(60.dp).clip(R.card).background(if (checked) npWhite.copy(alpha = 0.14f) else Color.Transparent)
        .pressable(onClick = { if (ui.selecting) ui.toggle(t, place) else tap() }, onLongClick = { ui.songMenu(t, place) }),
        verticalAlignment = Alignment.CenterVertically) {
        ArtImage(remember(t.id, Music.musicVersion) { artModel(t) }, 46.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(t.title, style = T.title.copy(shadow = npLift, color = npWhite.copy(alpha = 0.86f), fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.artist, style = T.sub.copy(shadow = npLift, color = npSoft), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (end.isNotEmpty()) Text(end, style = T.time.copy(shadow = npLift, color = npSoft, fontSize = 11.sp), maxLines = 1, modifier = Modifier.padding(end = 6.dp))
    }
}
