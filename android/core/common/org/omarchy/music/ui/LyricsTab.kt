package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import org.omarchy.music.Lyrics
import org.omarchy.music.Music
import org.omarchy.music.Track

/** The Lyrics tab: Genius's text, or the lines timed to the music with the one being sung
 *  lit up and kept in view (tap a line to jump there). Follows the desktop while it's the remote. */
@Composable
fun LyricsTab(ui: Ui) {
    val playing = Music.shownTrack()
    var got by remember { mutableStateOf<Lyrics.Got?>(null) }
    // (whose they are: the last song's stay for the moment this one's take to be found, and what is done with them is done to it)
    var whose by remember { mutableStateOf<Track?>(null) }
    val t = if (got != null && playing != null && whose != null && whose?.id != playing.id) whose else playing
    var state by remember { mutableStateOf("") }   // "", "loading", "none", or an error
    var refresh by remember { mutableStateOf(0) }
    // Only Try again looks on the web afresh. Read again after you save an edit (or time them again, or remove them), the
    // lyrics are what's kept: yours, the file's. (Any of those sent this song, and every song after it until the tab was
    // left, to the web: your edit looked lost, and songs with lyrics in their files showed none offline.)
    var fromWeb by remember { mutableStateOf(false) }
    LaunchedEffect(playing?.id, refresh, org.omarchy.music.LyricsAutoSync.oneVersion) {
        val t = playing
        if (t == null) { got = null; return@LaunchedEffect }
        val again = fromWeb
        fromWeb = false
        // (the ones kept on this device are there at once: "Finding the lyrics…" only when it takes a moment, not a flash of it at
        // every skip)
        var done = false
        if (got == null) state = "loading" else launch { delay(250); if (!done) { got = null; state = "loading" } }
        Music.bg({ Lyrics.get(Music.ctx, t, again) }) { g, err ->
            if (Music.shownTrack()?.id != t.id) return@bg
            done = true
            got = g; whose = t
            state = err?.message?.take(140) ?: if (g == null) "none" else ""
        }
    }
    // Search by hand: another artist and title, for songs whose names don't match (found ones are kept, offline too).
    val searched: (Lyrics.Got?) -> Unit = { g -> got = g; whose = t; state = if (g == null) "none" else ""; ui.lyricsSearch = false }
    when {
        t == null -> { Empty("Nothing playing", "The lyrics of the song that's playing show up here."); return }
        state == "loading" -> { Empty("Finding the lyrics…", "${t.title} · ${t.artist}"); return }
        state == "none" -> {
            Column(Modifier.fillMaxWidth()) {
                Empty("No lyrics found", "Genius, Tidal and LRCLIB don't have this song. Search by another artist or title:")
                // (the app can listen to the song and write its words down; the tab reads them again once made)
                Box(Modifier.padding(horizontal = 16.dp)) { LyricsHelp(t, Lyrics.Got(), false, false) }
                Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.Center) {
                    Pill("Lyrics card…", quiet = true) { ui.lyricsCard = t to Lyrics.Got() }
                }
                LyricsSearch(t, searched)
            }
            return
        }
        state.isNotEmpty() || got == null -> {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Empty("Couldn't get the lyrics", state)
                Pill("Try again") { fromWeb = true; refresh++ }
            }
            return
        }
    }
    val g = got!!
    if (g.instrumental && g.plain == null && g.synced == null) { Empty("Instrumental", "No words in this one."); return }
    val lines = remember(g) { Lyrics.parseLrc(g.synced) }
    val synced = lines.isNotEmpty(); val plain = g.plain != null
    // Genius's annotations: the lines they're about can be tapped (the words as written only).
    var notes by remember(g) { mutableStateOf<List<Lyrics.Noted>>(emptyList()) }
    LaunchedEffect(g) { if (plain) Music.bg({ Lyrics.notes(Music.ctx, g) }) { n, _ -> if (n != null && got == g) notes = n } }
    var mode = Music.lyricsMode
    if (mode == "synced" && !synced) mode = "genius"
    if (mode == "genius" && !plain) mode = "synced"
    // Edit: what goes into the song's file, its timed lines when it has them (their times shown, to change too), else
    // its words. Lyrics the app made keep their mark (not shown here) so they're still said to be Radon's.
    var editing by remember(g) { mutableStateOf<String?>(null) }
    val auto = org.omarchy.music.LyricsAutoSync.isAuto(g.synced)
    val heard = org.omarchy.music.LyricsAutoSync.isHeard(g.synced)
    val local = !org.omarchy.music.Remote.active   // the song's file is on this device
    // The Lyrics widget's ✎ (the phone's home screen can't type): straight into Edit
    LaunchedEffect(ui.lyricsEditAsk, g) {
        if (!ui.lyricsEditAsk) return@LaunchedEffect
        ui.lyricsEditAsk = false
        if (local) editing = if (synced) g.synced!!.lines().filterNot { it.trim().startsWith("[re:Radon Player") }.joinToString("\n").trim()
            else g.plain.orEmpty().trim()
    }
    editing?.let { text ->
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text("EDIT THE LYRICS", style = T.section)
            Text((if (synced) "Each line starts with when it's sung ([minutes:seconds]): change the words, or the times. ${TAP.replaceFirstChar { it.uppercase() }} a line to hear the song from there. " else if (text.isNotBlank()) "These words have no times: ${TAP} a line while the song plays to hear about where it's sung (a close guess). " else "") +
                "Saving puts them straight into the song's file" + (if (org.omarchy.music.LyricsScan.pathOf(t) == null) " (this one is streamed: kept in the app)" else "") +
                ".", style = T.sub, modifier = Modifier.padding(vertical = 4.dp))
            LyricsTapSwitch()
            LyricsEditField(text, { editing = it }, Modifier.fillMaxWidth().weight(1f).typing(), { playingSecsOf(t) }) { at -> playFromLine(t, at) }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill("Cancel", quiet = true) { editing = null }
                Pill("Save") {
                    val mark = g.synced?.lines()?.filter { it.trim().startsWith("[re:Radon Player") }.orEmpty()
                    val body = if (synced && Lyrics.parseLrc(text).isNotEmpty()) (mark + text.trim()).joinToString("\n") else text
                    org.omarchy.music.LyricsScan.edit(t, body) { ok -> if (ok) { editing = null; refresh++ } }
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (mode == "synced" && heard) "HEARD BY RADON" else if (mode == "synced" && auto) "TIMED BY RADON"
                else if (mode == "synced") "TIMED · ${(g.synced_from ?: "").uppercase()}" else "LYRICS · ${(g.plain_from ?: "").uppercase()}" +
                if (notes.isNotEmpty()) " · ${notes.size} NOTE${if (notes.size != 1) "S" else ""}: TAP A MARKED LINE" else "",
                style = T.section, maxLines = 1, modifier = Modifier.weight(1f))
            if (local) Pill("Edit", quiet = true) {
                editing = if (synced) g.synced!!.lines().filterNot { it.trim().startsWith("[re:Radon Player") }.joinToString("\n").trim()
                    else g.plain.orEmpty().trim()
            }
            Pill("Card", quiet = true) { ui.lyricsCard = t to g }
            IconButton(Ico.SEARCH, C.muted, 16.dp, 6.dp, desc = "Search the lyrics") { ui.lyricsSearch = !ui.lyricsSearch }
            if (synced && plain) {
                Chip("Genius", mode == "genius") { Music.setLyricsMode("genius") }
                Chip("Synced", mode == "synced") { Music.setLyricsMode("synced") }
            }
        }
        // Words with no times: Sync automatically (looked up once more, else timed by listening), as in the lyrics card
        if (!synced && local) Box(Modifier.padding(horizontal = 12.dp)) { LyricsHelp(t, g, false, false) }
        // Lyrics the app made itself (auto-sync): done again by listening, or taken away
        if (auto && mode == "synced" && local) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (heard) "Written down by listening: Edit to correct them" else "Timed by listening", style = T.sub, modifier = Modifier.weight(1f))
            Pill(if (heard) "Listen again" else "Time again", quiet = true) { org.omarchy.music.LyricsAutoSync.again(t) { refresh++ } }
            Pill(if (heard) "Remove lyrics" else "Remove timing", quiet = true) {
                ui.confirm = (if (heard) "Remove the lyrics Radon heard for “${t.title}”? It has no lyrics again; auto-sync won't listen to it again by itself."
                    else "Remove the timing Radon made for “${t.title}”? Its words stay; auto-sync won't time it again by itself.") to {
                    org.omarchy.music.LyricsAutoSync.remove(t) { refresh++ } }
            }
        }
        if (ui.lyricsSearch) LyricsSearch(t, searched)
        val under = rememberTranslation(if (mode == "synced") lines.map { it.second } else g.plain!!.lines())
        if (mode == "synced") Synced(lines, under = under, follow = t.id == playing?.id) else Plain(g.plain!!, notes, g.url, under)
    }
}

@Composable
private fun Plain(text: String, notes: List<Lyrics.Noted>, page: String?, under: Map<String, org.omarchy.music.LyricTranslate.Line>? = null) {
    var open by remember(notes) { mutableStateOf<Int?>(null) }
    val noted = remember(text, notes) { Lyrics.placeNotes(text, notes) }
    val marked = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline, background = C.accent.copy(alpha = 0.10f)))
    val styled = remember(text, noted, under) {
        buildAnnotatedString {
            text.lines().forEachIndexed { i, line ->
                if (i > 0) append('\n')
                val k = noted[i]
                if (Regex("\\s*\\[[^]]+]\\s*").matches(line))   // [Verse 1], [Chorus]: Genius's section names
                    withStyle(SpanStyle(color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)) { append(line.uppercase()) }
                else if (k != null && line.isNotBlank()) withLink(LinkAnnotation.Clickable("note$k", marked) { open = k }) { append(line) }
                else append(line)
                under?.get(line.trim())?.let { tr -> translated(tr) }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        SelectionContainer {
            Text(styled, style = T.body.copy(fontSize = 15.sp, lineHeight = 23.sp, color = LOOK_ACCENT),   // in the look's colour
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp))
        }
        open?.let { k -> notes.getOrNull(k)?.let { NoteCard(it, page, Modifier.align(Alignment.BottomCenter)) { open = null } } }
    }
}

/** One of Genius's annotations, over the bottom of the lyrics: the best of the line's notes. */
@Composable
private fun NoteCard(n: Lyrics.Noted, page: String?, modifier: Modifier, close: () -> Unit) {
    val uri = LocalUriHandler.current
    val best = n.notes.maxWith(compareBy<Lyrics.Note>({ it.verified }, { it.state == "accepted" }, { it.votes }))
    val shape = RoundedCornerShape(6.dp)
    Column(modifier.padding(10.dp).fillMaxWidth().heightIn(max = 340.dp).background(C.light, shape)
        .border(1.dp, C.accent.copy(alpha = 0.45f), shape).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text(n.fragment.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" / "),
                style = T.body.copy(color = C.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp), maxLines = 2,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("✕", style = T.title, modifier = Modifier.clickable(onClick = close).padding(start = 10.dp, end = 2.dp))
        }
        Text(best.text, style = T.body, modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val about = listOf(if (best.votes != 0) "%+,d votes".format(best.votes) else "",
                if (best.verified) "verified by the artist" else if (best.state == "accepted") "" else "not reviewed yet",
                if (n.notes.size > 1) "${n.notes.size - 1} more on Genius" else "").filter { it.isNotEmpty() }.joinToString(" · ")
            Text(about, style = T.sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text("On Genius", style = T.sub.copy(color = C.accent),
                modifier = Modifier.clickable { runCatching { uri.openUri(n.url.ifEmpty { page ?: "https://genius.com/" }) } }.padding(start = 10.dp))
        }
    }
}

/** The timed lines, the one being sung lit up and kept in view. ink and size: the PC's Lyrics widget draws them white
 *  and smaller on the cover's colour. */
@Composable
internal fun Synced(lines: List<Pair<Double, String>>, ink: androidx.compose.ui.graphics.Color = LOOK_ACCENT,
                    size: androidx.compose.ui.unit.TextUnit = 19.sp, follow: Boolean = true,
                    under: Map<String, org.omarchy.music.LyricTranslate.Line>? = null,
                    tap: (Double) -> Unit = { Music.seek(it) }) {
    var pos by remember { mutableDoubleStateOf(Music.livePosition()) }
    LaunchedEffect(Unit) {
        while (true) {
            org.omarchy.music.AppVisible.awaitShown()   // off the screen nothing shows it: caught up the moment it's back
            pos = Music.livePosition()
            // Playing: about 8 times a second, as the lines go by. Paused, it only moves when it's moved (a tap on a line,
            // the seek bar): looked at then, and once a second in case it was moved some other way.
            val moving = if (org.omarchy.music.Remote.active) !org.omarchy.music.Remote.status.paused else !Music.paused
            if (moving) delay(120)
            else kotlinx.coroutines.withTimeoutOrNull(1000) {
                androidx.compose.runtime.snapshotFlow { Triple(Music.position, Music.paused, org.omarchy.music.Remote.status) }.drop(1).first()
            }
        }
    }
    val times = remember(lines) { lines.map { it.first } }
    // The line being sung: a quarter second early, as you read ahead.
    // (follow off: another song is playing, so nothing is lit)
    // (only another line redraws them: they were all made again eight times a second)
    val cur by remember(times, follow) { androidx.compose.runtime.derivedStateOf { if (follow) times.indexOfLast { it <= pos + 0.25 } else -1 } }
    val list = rememberLazyListState()
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var touched by remember { mutableLongStateOf(0L) }
    LaunchedEffect(dragged) { if (dragged) touched = System.currentTimeMillis() }
    LaunchedEffect(cur) {
        if (cur < 0 || System.currentTimeMillis() - touched < 4000) return@LaunchedEffect   // you're reading ahead: leave it
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == cur }
        if (item != null) {
            val centre = (info.viewportEndOffset - info.viewportStartOffset) / 3
            list.animateScrollBy((item.offset - centre).toFloat())
        } else list.scrollToItem(maxOf(0, cur - 3))
    }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        items(lines.size) { i ->
            val (at, words) = lines[i]
            val col = when { i == cur -> ink; i < cur -> ink.copy(alpha = 0.4f); else -> ink.copy(alpha = 0.62f) }
            val tr = under?.get(words.trim())
            Column(Modifier.fillMaxWidth().clickable { tap(at) }.padding(vertical = 7.dp)) {
                Text(words.ifEmpty { "♪" },
                    style = T.body.copy(fontSize = size, lineHeight = size * (26f / 19f), fontWeight = if (i == cur) FontWeight.ExtraBold else FontWeight.Bold,
                        // all in the look's colour: the line being sung full and glowing in a neon look, the rest fainter
                        color = col, shadow = if (i == cur) C.shadow else null))
                // In another language: how it sounds, then its English, smaller, under the line (sung with it)
                tr?.sound?.let { Text(it, style = T.body.copy(fontSize = size * 0.62f, lineHeight = size * 0.85f, color = col.copy(alpha = col.alpha * 0.8f))) }
                tr?.english?.let { Text(it, style = T.body.copy(fontSize = size * 0.74f, lineHeight = size, fontStyle = FontStyle.Italic,
                    fontWeight = if (i == cur) FontWeight.Bold else FontWeight.Medium, color = col.copy(alpha = col.alpha * 0.9f))) }
            }
        }
    }
}


/** The lyrics' search box: artist and title, as you'd write them. */
@Composable
private fun LyricsSearch(t: org.omarchy.music.Track, found: (Lyrics.Got?) -> Unit) {
    var artist by remember(t.id) { mutableStateOf(t.artist.split(",")[0].trim()) }
    var title by remember(t.id) { mutableStateOf(t.title) }
    var busy by remember(t.id) { mutableStateOf(false) }
    val go = {
        busy = true
        Music.bg({ Lyrics.search(Music.ctx, t, artist, title) }) { g, _ ->
            busy = false
            if (g == null) Music.toast("No lyrics for “$title” by $artist") else Music.toast("Found: kept for offline")
            found(g)
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        listOf("Artist" to artist, "Title" to title).forEachIndexed { i, (hint, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(R.pill).background(if (C.glass) C.field else C.bg), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (i == 0) Ico.PERSON else Ico.NOTE, C.muted, 16.dp, Modifier.padding(start = 12.dp))
                Box(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp)) {
                    if (v.isEmpty()) androidx.compose.material3.Text(hint, style = T.body.copy(color = C.muted))
                    androidx.compose.foundation.text.BasicTextField(v, { if (i == 0) artist = it else title = it }, singleLine = true,
                        textStyle = T.body, cursorBrush = androidx.compose.ui.graphics.SolidColor(C.accent),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { go() }), modifier = Modifier.fillMaxWidth().typing())
                }
                MicButton { said -> if (i == 0) artist = said else title = said }
            }
        }
        Box(Modifier.align(Alignment.End).padding(top = 4.dp)) { Pill(if (busy) "Searching…" else "Search lyrics") { if (!busy) go() } }
    }
}

/** English under lyrics in another language (Settings › Lyrics › Translate other languages): the translations of
 *  [lines] by line, fetched once (LyricTranslate), or null (English already, switched off, or not reached). */
@Composable
internal fun rememberTranslation(lines: List<String>, on: Boolean = Music.lyricsTranslate): Map<String, org.omarchy.music.LyricTranslate.Line>? {
    var tr by remember(lines) { mutableStateOf<Map<String, org.omarchy.music.LyricTranslate.Line>?>(null) }
    LaunchedEffect(lines, on) {
        if (on && lines.isNotEmpty() && org.omarchy.music.LyricTranslateRules.needs(lines))
            Music.bg({ org.omarchy.music.LyricTranslate.get(lines) }) { m, _ -> if (m != null) tr = m }
    }
    return if (on) tr else null
}

/** A line's translation in words-only lyrics: on new lines under it, smaller and slanted. */
private fun androidx.compose.ui.text.AnnotatedString.Builder.translated(tr: org.omarchy.music.LyricTranslate.Line) {
    tr.sound?.let { append('\n'); withStyle(SpanStyle(fontSize = 11.sp, color = C.muted)) { append(it) } }
    tr.english?.let { append('\n'); withStyle(SpanStyle(fontSize = 13.sp, fontStyle = FontStyle.Italic, color = C.muted)) { append(it) } }
}
