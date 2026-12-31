package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.DjDirector
import org.omarchy.music.DjHistory
import org.omarchy.music.DjSetRules
import org.omarchy.music.Music
import org.omarchy.music.Remote
import org.omarchy.music.Track

// (9.2.5, the owner's) DJ History and DJ Coming Up, under Queue History, only while the DJ's queue is the one that's on: Now
// playing's queue, and the PC's queue widget (which has its own, smaller headings).

/** A heading that opens and closes what's under it: its title, its second line, and the tap. */
internal typealias DjHead = @Composable (String, String, () -> Unit) -> Unit

/** The sets played before the one that's on (its line is in the queue already), the last one first. */
internal fun djSetsPlayed(): List<DjSetRules.Played> {
    val all = DjHistory.all; val dj = DjDirector.dj
    val on = dj.sets[dj.shown]
    return (if (dj.on && on != null && all.lastOrNull()?.let { it.n.toString() == dj.shown && it.line == on.line } == true) all.dropLast(1) else all).asReversed()
}

/** Whether the queue that's on is the DJ's (a song you added can be the one playing in it). */
internal fun djSetsHere(): Boolean = DjDirector.dj.on && !Remote.active && Music.queue.any { it.dj > 0 }

/** A song of an opened set: with its cover, a little further in; tapped, it plays. */
internal typealias DjSong = @Composable (Track, tap: () -> Unit) -> Unit

private fun DjSetRules.Ahead.all() = queued + ready

/** How many lines [djSetRows] puts in the list. */
internal fun djSetLines(played: List<DjSetRules.Played>, ahead: DjSetRules.Ahead): Int = 2 +
    (if (DjHistory.shown) played.sumOf { 1 + if (it.key in DjHistory.open) maxOf(1, it.songs.size) else 0 } else 0) +
    (if (DjHistory.comingShown) ahead.all().sumOf { 1 + if (it.key in DjHistory.open) 1 + it.list.size else 0 } else 0)

internal fun LazyListScope.djSetRows(played: List<DjSetRules.Played>, ahead: DjSetRules.Ahead, text: Color, soft: Color, song: DjSong, head: DjHead) {
    val open = DjHistory.shown; val coming = DjHistory.comingShown
    item("djhist") {
        head("DJ History · ${played.size}  " + if (open) "▾" else "▸", when {
            open && played.isEmpty() -> "No set has played before this one yet"
            open -> "The last one first. ${TAP.cap()} a set to see its songs"
            else -> "${TAP.cap()} to see the sets the DJ has played, and what it said"
        }) { DjHistory.shown = !open }
    }
    if (open) played.forEachIndexed { i, s ->
        val on = s.key in DjHistory.open
        item("djh$i") { SetRow(DjSetRules.title(s.name, s.detail), on, listOf(s.line, s.fact).filter { it.isNotEmpty() }.joinToString(" "), playedWhen(s.at), text, soft) { DjHistory.flip(s.key) } }
        if (on && s.songs.isEmpty()) item("djh$i-none") {
            Text("Its songs weren't kept: it played before version 9.2.6", style = T.sub.copy(shadow = npLift, color = soft), modifier = Modifier.padding(start = 14.dp, bottom = 8.dp)) }
        if (on) items(s.songs.size, key = { "djh$i-$it" }) { k -> song(s.songs[k]) { DjHistory.play(s.songs[k]) } }
    }
    item("djnext") {
        head("DJ Coming Up · ${ahead.size}  " + if (coming) "▾" else "▸", when {
            coming && ahead.size == 0 -> if (ahead.picking) "The DJ is picking its next sets" else "No set is picked yet"
            coming -> "In the order they should play. ${TAP.cap()} a set to see its songs" + if (ahead.picking) ". Another is being picked" else ""
            else -> "${TAP.cap()} to see the DJ's next sets"
        }) { DjHistory.comingShown = !coming }
    }
    if (!coming) return
    ahead.all().forEachIndexed { i, s ->
        val on = s.key in DjHistory.open
        item("djn$i") { SetRow("${i + 1}.  " + DjSetRules.title(s.name, s.detail), on, ahead.note(i), "", text, soft) { DjHistory.flip(s.key) } }
        if (on) item("djn$i-skip") { SkipToSet(text) { DjHistory.flip(s.key); DjDirector.djSkipTo(s) } }
        // (9.2.7, the owner's) a song of a set to come, tapped: the set goes on from it
        if (on) items(s.list.size, key = { "djn$i-$it" }) { k -> song(s.list[k]) { DjHistory.flip(s.key); DjDirector.djSkipTo(s, s.list[k]) } }
    }
}

/** (9.2.7, the owner's) At the top of an opened set to come: the DJ goes on to it now. */
@Composable
private fun SkipToSet(text: Color, tap: () -> Unit) {
    Row(Modifier.padding(start = 14.dp, top = 2.dp, bottom = 6.dp).clip(R.small).background(text.copy(alpha = 0.14f)).clickable(onClick = tap)
        .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Ico.SKIP, text, 16.dp)
        Text("Skip to this set", style = T.body.copy(shadow = npLift, color = text, fontWeight = FontWeight.Medium), modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun SetRow(title: String, open: Boolean, line: String, end: String, text: Color, soft: Color, tap: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(R.card).clickable(onClick = tap).padding(vertical = 6.dp)) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title + if (open) "  ▾" else "  ▸", style = T.title.copy(shadow = npLift, color = text, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            if (line.isNotEmpty()) Text(line, style = T.sub.copy(shadow = npLift, color = soft))
        }
        if (end.isNotEmpty()) Text(end, style = T.time.copy(shadow = npLift, color = soft, fontSize = 11.sp), maxLines = 1, modifier = Modifier.padding(top = 2.dp, end = 6.dp))
    }
}
