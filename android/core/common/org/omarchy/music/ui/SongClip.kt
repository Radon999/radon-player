package org.omarchy.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.omarchy.music.ClipRules
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.Track

/** A song clip ([ClipRules]): a short video of a card with the song itself playing, to share anywhere. Here: the song
 *  clip's card (the cover big, the song, a seek bar that fills as it plays), its box (a song's Options › Share a clip
 *  with sound), and what both it and the Lyrics card use to make and send the video. The card comes in every lyrics
 *  card style: Your look, Now playing, the 60 ready-made ones and the ones you make. */
object SongClips {
    /** The card: 1080 × 1920 (a phone's whole screen, as a story is; it was 1080 × 1350), and where its seek bar is on it. */
    const val W = 1080; const val H = 1920
    private const val BAR_X = 110; private const val BAR_Y = 1490; private const val BAR_W = 860; private const val BAR_H = 14

    /** The style in use: the one picked for clips (Settings › Personalization), else the lyrics card's. */
    fun style(): String = Prefs.text(ClipRules.STYLE).takeIf { it == LyricsCards.LOOK || it == LyricsCards.NOW || (it.isNotEmpty() && LyricsCards.of(it) != null) } ?: LyricsCards.picked()
    fun length(): Int = Prefs.num(ClipRules.LENGTH, 15f).toInt().let { if (it in ClipRules.LENGTHS) it else 15 }

    /** A song's file, if you have it as one (yours, or a download). */
    fun fileOf(t: Track): String? = (t.file ?: Music.lib.items[t.id]?.file)?.takeIf { it.isNotEmpty() }

    /** (blocking) Where the clip's sound comes from: the song's file, else its stream (Downloader.clipSource). */
    fun source(t: Track): String = Music.dl.clipSource(t)

    /** A streamed song's cover, fetched for its card (a song with no file has no cover of its own to read). */
    val thumbs = androidx.compose.runtime.mutableStateMapOf<String, ImageBitmap>()
    /** (blocking) Fetches it once. */
    fun fetchThumb(t: Track) {
        if (t.id in thumbs || !t.thumb.startsWith("http")) return
        runCatching { java.net.URL(t.thumb).openConnection().apply { connectTimeout = 8000; readTimeout = 8000 }.getInputStream().use { it.readBytes() } }
            .getOrNull()?.let { decodeImage(it) }?.let { if (thumbs.size >= 4) thumbs.clear(); thumbs[t.id] = it }   // (the last few only: each is a full-size cover)
    }

    private fun art(t: Track): ImageBitmap? = ownArt(t) ?: thumbs[t.id]
    private fun ownArt(t: Track): ImageBitmap? {
        val artPath = Music.lib.items[t.id]?.art?.takeIf { it.isNotEmpty() }
        return artPath?.let { runCatching { decodeImage(java.io.File(it).readBytes()) }.getOrNull() }
            ?: t.file?.let { f -> runCatching { org.omarchy.music.FileTags.cover(Music.ctx, f)?.let { decodeImage(it) } }.getOrNull() }
    }

    private class Ink(val top: Int, val bottom: Int, val title: Int, val soft: Int, val brand: Int, val accent: Color, val fg: Color, val bg: Color,
                      val fx: Set<String>, val stars: Boolean, val round: Boolean,
                      /** the app's own screen background (the look's fade), drawn corner to corner as the screen has it, when the card takes it */
                      val screen: List<Color>? = null,
                      /** Simplistic: the cover blurred behind everything */
                      val simple: Boolean = false,
                      /** the colour of the effects that follow the look; how strong Simplistic's background is (Vibrancy) */
                      val follow: Color = accent, val strong: Float = 0f)

    private fun argb(c: Color, alpha: Int) = Rgb.argb(alpha, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())

    /** The card's colours: a lyrics card style's, or the look's (the cover's own with the Now playing look or style). */
    private fun ink(styleKey: String, art: ImageBitmap?, t: Track): Ink {
        LyricsCards.drawn(LyricsCards.of(styleKey), styleKey == LyricsCards.NOW)?.let { c ->
            fun col(v: Long) = Color(0xFF000000L or (v and 0xFFFFFF))
            val own = LyricsCards.asSimpleLook(LyricsCards.of(styleKey), styleKey == LyricsCards.NOW)
            return Ink(argb(col(c.top), 255), argb(col(c.bottom), 255), argb(col(c.title), 255), argb(col(c.soft), 255), argb(col(c.brand), 200),
                LyricsCards.fxAccent(own, col(c.title), t, art), col(c.words), col(c.top), c.fx, c.stars, c.roundCover, simple = c.key == LyricsCards.SIMPLE || LyricsCards.simplePreset(c),
                follow = LyricsCards.followColour(c, own, col(c.title), t, art), strong = if (own) Vibrancy.amount else 0f)
        }
        if (Music.look == Looks.NOW_PLAYING || styleKey == LyricsCards.NOW) {
            // (the lyrics card's own colours, and with the Now playing look on, the screen's very background: as vivid as the app)
            val c = coverCardColours(art); val top = c.top; val bottom = c.bottom; val accent = c.accent
            return Ink(top, bottom, Rgb.argb(255, 255, 255, 255), Rgb.argb(190, 255, 255, 255), Rgb.argb(140, 255, 255, 255), accent, Color.White,
                Color(bottom), C.fx, C.stars, false, C.gradient?.takeIf { it.size > 1 && Music.look == Looks.NOW_PLAYING },
                follow = if (Music.look == Looks.NOW_PLAYING) LyricsCards.lookColour(t, art) else accent)
        }
        val grad = C.gradient
        return Ink((grad?.firstOrNull() ?: C.bg).toArgb(), (grad?.lastOrNull() ?: C.bg).toArgb(), argb(C.accent, 255), argb(C.muted, 230), argb(C.accent, 200),
            C.accent, C.fg, C.bg, C.fx, C.stars, false, grad?.takeIf { it.size > 1 })
    }

    /** The song clip's card and its seek bar. fill: how much of the bar is drawn filled, 0 to 1 (0 for the video, which
     *  fills it itself as it plays; some for the picture you see while choosing). */
    fun card(t: Track, styleKey: String, startSecs: Double, endSecs: Double, fill: Float, layer: CardLayer? = null): Pair<ImageBitmap, ClipRules.Bar> {
        val pt = Painter(W, H)
        val art = art(t)
        val k = ink(styleKey, art, t)
        if (layer?.front != true) {
            if (k.simple) pt.simplisticBack(art, k.strong)
            else if (k.screen != null) pt.draw { drawRect(C.bg); drawRect(androidx.compose.ui.graphics.Brush.linearGradient(k.screen)) }
            else pt.gradient(0f, 0f, W.toFloat(), H.toFloat(), k.top, k.bottom)
        }
        val seeds = java.util.Random(11).let { r -> List(200) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
        val fx = LookFx.keys(k.fx); val tints = LookFx.tints(k.fx, k.follow)
        layer?.set(k.fx, k.accent, k.fg, k.bg, k.follow)
        val bar = ClipRules.Bar(BAR_X, BAR_Y, BAR_W, BAR_H, k.accent.toArgb() and 0xFFFFFF)
        if (layer?.front != true) pt.drawAt(CARD_FX_DENSITY) {
            if (k.stars) for (i in 0 until 70) { val p = seeds[i]
                drawCircle(k.fg.copy(alpha = 0.25f + p[3] * 0.5f), (1f + p[2] * 2.2f), Offset(p[0] * size.width, p[1] * size.height)) }
            if (layer == null) for (key in LookFx.ORDER.filter { it in fx }) drawFx(key, 3f, seeds, k.accent, k.fg, k.bg, tints[key], fx)
        }
        if (layer?.front == false) return pt.img to bar
        val side = 860f; val left = (W - side) / 2
        pt.picture(art, left, 290f, side, if (k.round) side / 2 else 30f, empty = argb(k.fg, 40))
        val th = pt.block(t.title, 54f, true, k.title, 110f, 1216f, 860f, maxLines = 2)
        pt.block(cardArtist(t), 38f, false, k.soft, 110f, 1226f + th, 860f, maxLines = 1)
        pt.draw {
            drawRect(k.fg.copy(alpha = 0.22f), Offset(BAR_X.toFloat(), BAR_Y.toFloat()), Size(BAR_W.toFloat(), BAR_H.toFloat()))
            if (fill > 0f) drawRect(k.accent, Offset(BAR_X.toFloat(), BAR_Y.toFloat()), Size(BAR_W * fill.coerceIn(0f, 1f), BAR_H.toFloat()))
        }
        pt.text(ClipRules.clock(startSecs), 30f, false, k.soft, BAR_X.toFloat(), BAR_Y + 62f, 400f)
        pt.text(ClipRules.clock(endSecs), 30f, false, k.soft, BAR_X + BAR_W - 400f, BAR_Y + 62f, 400f, right = true)
        // Under the website: the scene or preset this look is, when the card shows the app's own look (not a card style's)
        val made = LyricsCards.drawn(LyricsCards.of(styleKey), styleKey == LyricsCards.NOW)?.let { LyricsCards.shareLabel(it, LyricsCards.asSimpleLook(LyricsCards.of(styleKey), styleKey == LyricsCards.NOW)) } ?: MyPresets.shareLabel().takeIf { LyricsCards.drawn(LyricsCards.of(styleKey), styleKey == LyricsCards.NOW) == null }   // (8.3.1: a style from the menu says what it is too)
        pt.text(org.omarchy.music.ShareLink.BRAND, 30f, true, k.brand, 96f, H - (if (made != null) 78f else 60f), W - 192f)
        if (made != null) pt.text(made, 24f, false, k.brand, 96f, H - 40f, W - 192f)
        return pt.img to bar
    }
}

/** A card's line under the song's name: the artist and, with Plays on cards on (Settings › Personalization), how often
 *  you have played the song ("Saint Motel · 132 plays"): on lyrics cards, picture cards and song clips. */
internal fun cardArtist(t: Track): String {
    if (!Prefs.on(ClipRules.CARD_PLAYS, true)) return t.artist
    val now = System.currentTimeMillis()
    val counts = cardPlays?.takeIf { now - cardPlaysAt < 5_000 } ?: runCatching { Music.playCounts() }.getOrDefault(emptyMap()).also { cardPlays = it; cardPlaysAt = now }
    val said = org.omarchy.music.RepeatLoopRules.plays(counts[org.omarchy.music.PlaysApart.playKey(t)] ?: t.plays)
    return if (said.isEmpty()) t.artist else t.artist + "  ·  " + said
}
@Volatile private var cardPlays: Map<Pair<String, String>, Int>? = null
@Volatile private var cardPlaysAt = 0L

/** Makes a clip away from the screen, then hands it on (to save, to share); says why if it couldn't be made.
 *  The clip made is kept while its box is open: asked again for the same clip (the same [key]: the card, where it starts
 *  and ends), the one already made is handed on at once, so it can go to Instagram, then Facebook, then be saved without
 *  being made each time. Changing anything makes a new one; leaving the box throws the kept one away (a saved copy stays). */
@Composable
internal fun rememberClipMaker(): Pair<Boolean, (Any, ImageBitmap, ClipRules.Bar?, (String) -> ClipFrames?, () -> String, Double, Double, String, (java.io.File) -> Unit) -> Unit> {
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val kept = remember { arrayOfNulls<Any>(2) }   // the key of the clip that was made, and its file
    // (8.4.40: not while a save goes on in the background: it may be writing the same file)
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (ClipSaves.running == 0) (kept[1] as? java.io.File)?.let { f -> runCatching { f.delete() } }; kept[0] = null; kept[1] = null } }
    return busy to { key, card, bar, moving, file, start, end, name, then ->
        val have = (kept[1] as? java.io.File)?.takeIf { kept[0] == key && it.isFile && it.length() > 0 } ?: ClipSaves.ready(key)
        val saving = if (have == null) ClipSaves.pending(key) else null
        if (have != null) then(have)
        // (8.4.43) being made by Save now: that one, when it's done (not made a second time)
        else if (saving != null && !busy) {
            busy = true
            Music.toast("Finishing the clip you're saving, then it's shared")
            scope.launch {
                val f = saving.await()
                busy = false
                if (f != null && f.isFile) then(f) else Music.toast("Couldn't make the clip")
            }
        }
        else if (!busy) {
            busy = true
            scope.launch {
                // file: the song's file or, for a streamed song, its stream's address, looked up here (away from the screen)
                val made = ClipSaves.lock.withLock { withContext(Dispatchers.IO) { runCatching {
                    val src = file()
                    // The card's effects moving, as they do in the app (5.3.20); if that can't be made here, the card standing still, as before
                    val frames = runCatching { moving(src) }.getOrNull()
                    if (frames == null) makeClip(card, bar, src, start, end - start, name)
                    else runCatching { makeClip(card, bar, src, start, end - start, name, frames) }.getOrElse { e ->
                        runCatching { org.omarchy.music.Crashes.note("A clip's moving effects couldn't be made (the card stands still in it): " + (e.message ?: e.javaClass.simpleName)) }
                        makeClip(card, bar, src, start, end - start, name)
                    }
                } } }
                busy = false
                made.onSuccess { kept[0] = key; kept[1] = it; ClipSaves.made(key, it) }
                made.onSuccess(then).onFailure { Music.toast("Couldn't make the clip: " + (it.message ?: "something went wrong")) }
            }
        }
    }
}

/** A song's Options › Share a clip with sound: the card, where the clip starts and ends, its style, and Save or Share. */
@Composable
fun SongClipDialog(ui: Ui, t: Track) {
    val file = remember(t.id) { SongClips.fileOf(t) }
    val playingIt = Music.current()?.id == t.id
    val song = if (t.duration > 0) t.duration else if (playingIt) Music.duration else 0.0
    var range by remember(t.id) {
        val from = if (playingIt) Music.position else 0.0
        mutableStateOf(ClipRules.bounds(from, from + SongClips.length(), song))
    }
    val (start, end) = range
    var styleKey by remember { mutableStateOf(SongClips.style()) }
    val mine = LyricsCards.mine()
    // A streamed song: its cover is fetched for the card
    androidx.compose.runtime.LaunchedEffect(t.id) { if (file == null) withContext(Dispatchers.IO) { SongClips.fetchThumb(t) } }
    val thumb = SongClips.thumbs[t.id]
    val shown = remember(t.id, start.toInt(), end.toInt(), Music.look, C.bg, C.fg, C.accent, styleKey, mine, thumb) { SongClips.card(t, styleKey, start, end, 0.4f).first }
    val (busy, make) = rememberClipMaker()
    val name = ClipRules.fileName(t.title)
    var moving by remember { mutableStateOf(org.omarchy.music.Prefs.on(ClipRules.CARD_MOVING, true)) }
    fun go(then: (java.io.File) -> Unit) {
        val (base, bar) = SongClips.card(t, styleKey, start, end, 0f)
        make(listOf(t.id, styleKey, start, end, mine, thumb != null, moving), base, bar,
            { if (moving) movingCard(bar, end - start) { l -> SongClips.card(t, styleKey, start, end, 0f, l).first } else null }, { SongClips.source(t) }, start, end, name, then)
    }
    val sliders = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f))
    val top = if (song > 0) song.toFloat() else 600f
    AlertDialog(onDismissRequest = { if (!busy) ui.songClip = null }, containerColor = C.light,
        title = { Text("Clip with sound", style = T.head) },
        text = {
            Column {
                // (a still picture, Moving effects ticked or not: the card moving here made the box slow)
                Image(shown, "The clip's card", Modifier.size(146.dp, 260.dp).align(Alignment.CenterHorizontally))
                run {
                    if (file == null) Text("This song plays as a stream: its sound is taken from the stream when you save or share, so that needs the internet and takes a little longer",
                        style = T.sub.copy(color = C.accent), modifier = Modifier.padding(top = 6.dp))
                    Text("A video of this card with the song playing, its bar filling as it goes. ${ClipRules.clock(start)} to ${ClipRules.clock(end)}: " +
                        "${ClipRules.clock(end - start)} long (as long as you like, the whole song even; a long one takes longer to make)", style = T.sub, modifier = Modifier.padding(vertical = 6.dp))
                    MovingEffectsBox(moving) { moving = it; org.omarchy.music.Prefs.set(ClipRules.CARD_MOVING, it) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Starts", style = T.body, modifier = Modifier.width(56.dp))
                        Slider(start.toFloat(), { v -> range = ClipRules.bounds(v.toDouble(), v + (end - start), song) }, valueRange = 0f..top,
                            modifier = Modifier.weight(1f), colors = sliders)
                        TimeTap(ClipRules.clock(start), start, song, "Starts at", T.time, Modifier.width(44.dp).padding(start = 6.dp)) { v -> range = ClipRules.bounds(v, v + (end - start), song) }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ends", style = T.body, modifier = Modifier.width(56.dp))
                        Slider(end.toFloat(), { v -> range = ClipRules.bounds(start, v.toDouble(), song) }, valueRange = 0f..top,
                            modifier = Modifier.weight(1f), colors = sliders)
                        TimeTap(ClipRules.clock(end), end, song, "Ends at", T.time, Modifier.width(44.dp).padding(start = 6.dp)) { v -> range = ClipRules.bounds(start, v, song) }
                    }
                    Row {
                        if (playingIt) TextButton({ val at = Music.position; range = ClipRules.bounds(at, at + (end - start), song); if (Music.paused) Music.togglePause() }) { Text("Start where it's playing", color = C.accent) }
                        if (playingIt) TextButton({ Music.seek(start); if (Music.paused) Music.togglePause() }) { Text("Hear it from there", color = C.accent) }
                    }
                    if (busy) Text("Making the clip… a few seconds", style = T.sub.copy(color = C.accent))
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                    Text("Style", style = T.sub, modifier = Modifier.padding(end = 8.dp))
                    ChoicePill(Favs.sorted(Favs.CARDS, LyricsCards.menu()), styleKey, group = { MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, describe = { LyricsCards.describe(it) },
                        preview = { k -> LaterPicture("clip|$k|${t.id}|$start|$end|${Music.look}|${LyricsCards.of(k).hashCode()}", Modifier.size(102.dp, 181.dp)) { SongClips.card(t, k, start, end, 0.4f).first } },
                        kind = Favs.CARDS, menu = { k, l -> Favs.menu(Favs.CARDS, k, l) }) { styleKey = it; Prefs.setText(ClipRules.STYLE, it) }
                }
                if (!busy) {
                    if (onPhone) Row {
                        TextButton({ go { f -> if (!shareClip(f, name, "com.instagram.android")) Music.toast("Instagram isn't on this $DEVICE") } }) { Text("Instagram", color = C.accent) }
                        TextButton({ go { f -> if (!shareClip(f, name, "com.facebook.katana")) Music.toast("Facebook isn't on this $DEVICE") } }) { Text("Facebook", color = C.accent) }
                    }
                    Row {
                        // (8.4.40, the owner's) saved in the background: the box (and the app) can be closed meanwhile
                        TextButton({ val (base, bar) = SongClips.card(t, styleKey, start, end, 0f); val mv = moving
                            ClipSaves.save("${t.title} clip", listOf(t.id, styleKey, start, end, mine, thumb != null, mv), base, bar, { if (mv) movingCard(bar, end - start) { l -> SongClips.card(t, styleKey, start, end, 0f, l).first } else null },
                                { SongClips.source(t) }, start, end, name) }) { Text("Save", color = C.muted) }
                        TextButton({ go { f -> if (!shareClip(f, name, null)) Music.toast("Couldn't share it") } }) { Text(if (onPhone) "Messages & more…" else SHARE_PICTURE, color = C.accent) }
                    }
                }
            }
        },
        dismissButton = { TextButton({ if (!busy) ui.songClip = null }) { Text("Close", color = C.muted) } })
}

/** A card drawn in two layers for a clip whose effects move: what is behind the effects (front false: the background and
 *  its stars) and what is over them (front true: the cover, the words, their panel, on nothing). The card's own drawing
 *  fills in which effects go between and in which colours. */
class CardLayer(val front: Boolean,
                /** with a visualizer between them, what is over the effects comes in two: the words' panel (false), then the rest (true); null: both at once */
                val words: Boolean? = null) {
    /** the card's bottom visualizer, and where its words are (filled in by the card's drawing) */
    var vis: CardVis? = null; var wordsTop = 0f; var wordsBottom = 0f
    var fx: Set<String> = emptySet(); var accent: Color = Color.White; var fg: Color = Color.White; var bg: Color = Color.Black; var follow: Color = Color.White
    /** follow: the colour of the effects that follow the look. */
    fun set(fx: Set<String>, accent: Color, fg: Color, bg: Color, follow: Color = accent) { this.fx = fx; this.accent = accent; this.fg = fg; this.bg = bg; this.follow = follow }
}

/** The tick box of a card's or a clip's box: its effects moving in the video (it takes longer to make), or standing still. */
@Composable
fun MovingEffectsBox(on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Checkbox(on, set, colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.darker, uncheckedColor = C.muted))
        Text("Moving effects: the card's effects move in the video as they do in the app (snow falls, petals drift). " +
            "It takes longer to make, the longer the clip the longer. The card shown here stays a picture; the saved video moves. Off: the card stands still", style = T.sub, modifier = Modifier.weight(1f))
    }
}

/** A clip's pictures, one after another: [frame] draws the picture at a place (0, 1, 2…) and hands back the same
 *  bitmap each time (w × h, the video's size), drawn anew. */
class ClipFrames(val w: Int, val h: Int, val fps: Int, val bits: Int = ClipRules.bits(fps, false), val frame: (Int) -> ImageBitmap)

/** The pictures of a clip whose card's effects move as they do in the app (snow falling, rain, lights drifting): the
 *  card's background, its effects at each moment, then the rest of the card over them, and the seek bar filled to where
 *  the clip is. null when there is nothing to move (no effect that moves on this card): then the card stands still.
 *  However long the clip is (a whole song): each picture is drawn as it is asked for, none are kept. draw: the card, a layer at a time. */
fun movingCard(bar: ClipRules.Bar?, secs: Double,
               /** what the song sounds like at each picture (so many a second), for the card's visualizer; asked only when it has one */
               heard: (Int) -> List<FloatArray>? = { null },
               /** made for Facebook ([ClipRules.SHARED_FPS]): only one with the visualizer differs */
               shared: Boolean = false, draw: (CardLayer) -> ImageBitmap): ClipFrames? {
    val back = CardLayer(false); val bg = draw(back)
    val vis = back.vis
    if (vis == null && !LookFx.moves(back.fx)) return null
    val panel = if (vis != null) draw(CardLayer(true, words = false)) else null
    val front = CardLayer(true, words = if (vis != null) true else null); val fg = draw(front)
    val fps = ClipRules.movingFps(vis != null)
    val state = if (vis != null) CardVis.moving(runCatching { heard(fps) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { if (shared) org.omarchy.music.Spectrum.spread(it) else it }, fps) else null
    val w = ClipRules.WIDTH; val h = ClipRules.height(bg.width, bg.height)
    val out = ImageBitmap(w, h, androidx.compose.ui.graphics.ImageBitmapConfig.Argb8888)
    val canvas = androidx.compose.ui.graphics.Canvas(out)
    val scope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
    val seeds = java.util.Random(11).let { r -> List(200) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    val on = LookFx.keys(back.fx); val keys = LookFx.ORDER.filter { it in on }; val tints = LookFx.tints(back.fx, back.follow)
    val accentBar = bar?.let { Color(0xFF000000L or (it.rgb.toLong() and 0xFFFFFF)) }
    val s = w.toFloat() / bg.width
    val size = Size(bg.width.toFloat(), bg.height.toFloat())
    val density = androidx.compose.ui.unit.Density(CARD_FX_DENSITY); val ltr = androidx.compose.ui.unit.LayoutDirection.Ltr
    // What stands still in the clip, brought down to the video's size once (it was done anew for every picture, which was
    // most of the time a clip took): the card's background, its words' panel (on the background itself when no effect
    // moves between the two) and the rest.
    fun still(on: Color?, vararg layers: ImageBitmap): ImageBitmap = ImageBitmap(w, h, androidx.compose.ui.graphics.ImageBitmapConfig.Argb8888).also { b ->
        val c = androidx.compose.ui.graphics.Canvas(b); c.scale(s, s)
        androidx.compose.ui.graphics.drawscope.CanvasDrawScope().draw(density, ltr, c, size) { on?.let { drawRect(it) }; for (l in layers) drawImage(l) }
    }
    val under = if (keys.isEmpty() && panel != null) still(back.bg, bg, panel) else still(back.bg, bg)
    val between = if (keys.isEmpty() || panel == null) null else still(null, panel)
    val over = still(null, fg)
    val plain = androidx.compose.ui.graphics.Paint()
    fun scaled(part: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) { canvas.save(); canvas.scale(s, s); scope.draw(density, ltr, canvas, size, part); canvas.restore() }
    fun paint(i: Int): ImageBitmap {
        // (3 seconds in, where the still card's effects stand: the clip starts as the card you saw)
        val t = 3f + i.toFloat() / fps
        scaled { drawRect(back.bg) }   // (the picture before is under this one: nothing of it may show through)
        canvas.drawImage(under, Offset.Zero, plain)
        if (keys.isNotEmpty()) scaled { for (k in keys) drawFx(k, t, seeds, back.accent, back.fg, back.bg, tints[k], on) }
        if (between != null) canvas.drawImage(between, Offset.Zero, plain)
        if (vis != null && state != null) scaled { vis.draw(this, state(i), front.wordsTop, front.wordsBottom) }
        canvas.drawImage(over, Offset.Zero, plain)
        if (bar != null && accentBar != null) scaled { drawRect(accentBar, Offset(bar.x.toFloat(), bar.y.toFloat()),
            Size(ClipRules.filled((i + 1).toDouble() / fps, secs, bar.w).toFloat(), bar.h.toFloat())) }
        return out
    }
    if (vis == null || !shared) return ClipFrames(w, h, fps) { paint(it) }
    val mix = ImageBitmap(w, h, androidx.compose.ui.graphics.ImageBitmapConfig.Argb8888); val onto = androidx.compose.ui.graphics.Canvas(mix)
    val half = androidx.compose.ui.graphics.Paint().apply { alpha = 0.5f }
    return ClipFrames(w, h, ClipRules.SHARED_FPS, ClipRules.bits(ClipRules.SHARED_FPS, true)) { i ->
        onto.drawImage(paint(2 * i), Offset.Zero, plain); onto.drawImage(paint(2 * i + 1), Offset.Zero, half)
        mix }
}
