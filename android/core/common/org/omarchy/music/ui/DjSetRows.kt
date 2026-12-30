package org.omarchy.music.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.omarchy.music.DjDirector
import org.omarchy.music.DjHistory
import org.omarchy.music.DjSetRules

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
internal fun djSetsHere(): Boolean = DjDirector.dj.on && !org.omarchy.music.Remote.active && org.omarchy.music.Music.queue.any { it.dj > 0 }

/** How many lines [djSetRows] puts in the list. */
internal fun djSetLines(played: Int, ahead: DjSetRules.Ahead): Int = 2 + (if (DjHistory.shown) played else 0) +
    (if (DjHistory.comingShown) ahead.size + 1 + (if (DjHistory.switchShown) 1 else 0) else 0)

internal fun LazyListScope.djSetRows(played: List<DjSetRules.Played>, ahead: DjSetRules.Ahead, text: Color, soft: Color, head: DjHead) {
    val open = DjHistory.shown; val coming = DjHistory.comingShown; val switch = DjHistory.switchShown
    item("djhist") {
        head("DJ History · ${played.size}  " + if (open) "▾" else "▸", when {
            open && played.isEmpty() -> "No set has played before this one yet"
            open -> "The last one first. ${TAP.cap()} again to hide them"
            else -> "${TAP.cap()} to see the sets the DJ has played, and what it said"
        }) { DjHistory.shown = !open }
    }
    if (open) items(played.size, key = { "djh$it" }) { i ->
        val s = played[i]
        SetRow(DjSetRules.title(s.name, s.detail), listOf(s.line, s.fact).filter { it.isNotEmpty() }.joinToString(" "), playedWhen(s.at), text, soft)
    }
    item("djnext") {
        head("DJ Coming Up · ${ahead.size}  " + if (coming) "▾" else "▸", when {
            coming && ahead.size == 0 -> if (ahead.picking) "The DJ is picking its next sets" else "No set is picked yet"
            coming -> "In the order they should play" + if (ahead.picking) ". Another is being picked" else ""
            else -> "${TAP.cap()} to see the DJ's next sets"
        }) { DjHistory.comingShown = !coming }
    }
    if (!coming) return
    items(ahead.size, key = { "djn$it" }) { i ->
        val s = ahead.queued.getOrNull(i) ?: ahead.ready[i - ahead.queued.size]
        SetRow("${i + 1}.  " + DjSetRules.title(s.name, s.detail), DjSetRules.count(s.songs) + if (i < ahead.queued.size) ", in the queue" else ", picked and waiting", "", text, soft)
    }
    item("djswitch") {
        Column(Modifier.padding(start = 14.dp)) {
            head("Switch it up  " + if (switch) "▾" else "▸", if (switch) "What plays if you switch now" else "${TAP.cap()} to see what it would play") { DjHistory.switchShown = !switch }
        }
    }
    if (switch) item("djswitchto") {
        Column(Modifier.padding(start = 14.dp)) {
            val s = ahead.switch
            if (s == null) SetRow("Not picked yet", "Switch it up would pick a set when you tap it", "", text, soft)
            else SetRow(DjSetRules.title(s.name, s.detail), DjSetRules.count(s.songs), "", text, soft)
        }
    }
}

@Composable
private fun SetRow(title: String, line: String, end: String, text: Color, soft: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = T.title.copy(shadow = npLift, color = text, fontSize = 14.sp, fontWeight = FontWeight.Medium))
            if (line.isNotEmpty()) Text(line, style = T.sub.copy(shadow = npLift, color = soft))
        }
        if (end.isNotEmpty()) Text(end, style = T.time.copy(shadow = npLift, color = soft, fontSize = 11.sp), maxLines = 1, modifier = Modifier.padding(top = 2.dp, end = 6.dp))
    }
}
