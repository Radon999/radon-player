package org.omarchy.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.omarchy.music.ClipRules
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.omarchy.music.Lyrics
import org.omarchy.music.Music
import org.omarchy.music.Track

/** A lyrics card, as the desktop draws it: the lines you tick, big, on the cover's colour, with the cover,
 *  title and artist; 1080×1920 (a phone's whole screen), to share or save. */
/** A card in its cover's colours (lyrics cards, picture cards, song clips): the cover's average colour made rich, not
 *  washed out (the top bright enough to be a colour, the bottom deep, for white words to read on), its own bright
 *  colour for an accent, and all three as strong as Personalization › Vibrancy says. No cover: a quiet blue. */
internal class CoverCardColours(val top: Int, val bottom: Int, val accent: androidx.compose.ui.graphics.Color)
internal fun coverCardColours(art: ImageBitmap?): CoverCardColours {
    val hsv = FloatArray(3)
    if (art != null) {
        val (px, _, _) = pixelsOf(art)
        var r = 0L; var g = 0L; var b = 0L
        for (p in px) { r += Rgb.red(p); g += Rgb.green(p); b += Rgb.blue(p) }
        val n = px.size.coerceAtLeast(1)
        Rgb.toHsv(Rgb.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt()), hsv)
    } else { hsv[0] = 240f; hsv[1] = 0.25f }
    fun shade(): androidx.compose.ui.graphics.Color = Vibrancy.of(androidx.compose.ui.graphics.Color(Rgb.fromHsv(hsv)))
    hsv[1] = (hsv[1] * 1.25f).coerceIn(0.35f, 0.8f).let { if (hsv[1] < 0.08f) hsv[1] else it }   // (a grey cover stays grey)
    hsv[2] = 0.58f; val top = shade().toArgb()
    hsv[2] = 0.24f; val bottom = shade().toArgb()
    hsv[1] = (hsv[1] + 0.15f).coerceIn(0.25f, 0.9f); hsv[2] = 0.92f
    return CoverCardColours(top, bottom, shade())
}

/** A card is as wide as a phone's screen in pixels (1080): a look's effects are drawn on it at a phone's density, so its
 *  flowers, snow and lights are the size they are in the app (they were drawn as for a screen 1080 units wide: tiny). */
const val CARD_FX_DENSITY = 2.75f

fun lyricsCard(lines: List<String>, t: Track, asked: MyCard? = LyricsCards.of(LyricsCards.picked()),
               nowPlaying: Boolean = LyricsCards.picked() == LyricsCards.NOW, layer: CardLayer? = null,
               under: List<String?>? = null,
               /** the bottom visualizer on it ([CardVis]) */
               visualizer: Boolean = false): ImageBitmap {
    val w = 1080; val h = 1920; val pad = 96f   // a phone's whole screen (9:16), as a story is: it was 1080×1350, shown with black bars above and below
    val pt = Painter(w, h)
    val artPath = Music.lib.items[t.id]?.art?.takeIf { it.isNotEmpty() }
    val art = artPath?.let { runCatching { decodeImage(java.io.File(it).readBytes()) }.getOrNull() }
        ?: t.file?.let { f -> runCatching { org.omarchy.music.FileTags.cover(Music.ctx, f)?.let { decodeImage(it) } }.getOrNull() }   // your own file's cover
    val vis = if (visualizer) CardVis.of(t, art, asked, nowPlaying) else null
    layer?.vis = vis
    val style = LyricsCards.drawn(asked, nowPlaying)
    if (style != null) return styledCard(pt, w, h, pad, lines, t, art, style, layer, under, LyricsCards.asSimpleLook(asked, nowPlaying), vis)
    // The cover's colours: its average colour, rich and deep enough for white words to read on
    val cover = coverCardColours(art)
    val coverTop = cover.top; val coverBottom = cover.bottom
    // The look in use on this device: its background (and fade), its text, accent and muted colours. The Now playing
    // look takes the cover's colours, as it does on every screen.
    // The Now playing style: the card in the cover's colours, as with the Now playing look, whatever the look in use
    val coverLook = Music.look == Looks.NOW_PLAYING || nowPlaying
    // The cover's own bright colour (as the Now playing look makes its accent) when the look in use isn't the Now playing one
    val coverAccent = if (Music.look == Looks.NOW_PLAYING) LOOK_ACCENT else cover.accent
    // The Now playing look's Lyrics screen is in the cover's colours, its words white: the card is too
    val plain = false
    val grad = C.gradient
    val top = if (plain) Rgb.rgb(0, 0, 0) else if (coverLook) coverTop else (grad?.firstOrNull() ?: C.bg).toArgb()
    val bottom = if (plain) Rgb.rgb(0, 0, 0) else if (coverLook) coverBottom else (grad?.lastOrNull() ?: C.bg).toArgb()
    // With the Now playing look on, the app's screen is already in the cover's colours (its scene's backdrop): the card
    // takes that very background, corner to corner as the screen has it, so it is as vivid as what you see in the app.
    val screen = grad?.takeIf { it.size > 1 && (Music.look == Looks.NOW_PLAYING || !coverLook) }
    if (layer?.front != true) {
        if (screen != null) pt.draw { drawRect(C.bg); drawRect(androidx.compose.ui.graphics.Brush.linearGradient(screen)) }
        else pt.gradient(0f, 0f, w.toFloat(), h.toFloat(), top, bottom)
    }
    // The look's stars and effects on the card too, as they are on the screen (standing still), the Now playing look's
    // as well (the ones picked in Personalization, in the cover's colours)
    run {
        val seeds = java.util.Random(11).let { r -> List(200) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
        val acc = if (coverLook) coverAccent else C.accent; val fg = C.fg; val bgc = C.bg
        val follow = if (nowPlaying && Music.look != Looks.NOW_PLAYING) acc else LyricsCards.lookColour(t, art)
        val fx = LookFx.keys(C.fx); val tints = LookFx.tints(C.fx, follow)
        layer?.set(C.fx, acc, fg, bgc, follow)
        if (layer?.front != true) pt.drawAt(CARD_FX_DENSITY) {
            if (C.stars) for (i in 0 until 70) { val p = seeds[i]
                drawCircle(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f + p[3] * 0.5f), (1f + p[2] * 2.2f) * 1.6f, androidx.compose.ui.geometry.Offset(p[0] * size.width, p[1] * size.height)) }
            if (layer == null) for (k in LookFx.ORDER.filter { it in fx }) drawFx(k, 3f, seeds, acc, fg, bgc, tints[k], fx)
        }
    }
    if (layer?.front == false) return pt.img
    // As the Lyrics screen looks: the words on a rounded card in the look's colours (over its background, stars and
    // effects), a small LYRICS heading at the card's top, and the song above it.
    val cardTop = pad + 132f + 56f; val cardBottom = h - 130f
    val cardLeft = 48f; val cardRight = w - 48f
    val panel = when {
        plain -> androidx.compose.ui.graphics.Color.White.copy(alpha = 0.07f)
        coverLook -> androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f)
        C.isLight -> C.light.copy(alpha = 0.94f)
        else -> C.light.copy(alpha = 0.6f)
    }
    if (layer?.words != true) pt.draw { drawRoundRect(panel, androidx.compose.ui.geometry.Offset(cardLeft, cardTop),
        androidx.compose.ui.geometry.Size(cardRight - cardLeft, cardBottom - cardTop), androidx.compose.ui.geometry.CornerRadius(44f)) }
    if (layer?.words == false) return pt.img
    fun ink(c: androidx.compose.ui.graphics.Color, alpha: Int) = Rgb.argb(alpha, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
    var left = pad
    if (art != null) {
        pt.picture(art, pad, pad, 132f, 14f)
        left = pad + 132f + 32f
    }
    fun white(alpha: Int) = Rgb.argb(alpha, 255, 255, 255)
    val words = if (plain) ink(coverAccent, 255) else if (coverLook) white(255) else ink(C.fg, 255)        // the lyrics: the look's text colour
    val titleInk = if (plain) ink(coverAccent, 255) else if (coverLook) white(255) else ink(C.accent, 255) // the song's name: its accent
    val soft = if (coverLook) white(190) else ink(C.muted, 230)
    val th = pt.block(t.title, 44f, true, titleInk, left, pad + 18f, w - left - pad, maxLines = 4)
    pt.block(cardArtist(t), 36f, false, soft, left, pad + 26f + th, w - left - pad, maxLines = 4)
    pt.text("L Y R I C S", 26f, true, soft, cardLeft + 48f, cardTop + 40f, cardRight - cardLeft - 96f)
    val body = lines.joinToString("\n")
    val inner = cardRight - cardLeft - 96f
    var size = (if (body.length < 120) 64f else if (body.length < 220) 56f else if (body.length < 380) 46f else if (body.length < 520) 40f else 34f).let { if (lines.size > 18) minOf(it, 32f) else if (lines.size > 12) minOf(it, 40f) else if (lines.size > 9) minOf(it, 48f) else it }
    val room = cardBottom - (cardTop + 110f) - 40f
    // As many lines as you tick (6.2.2; it was 25): the type goes on getting smaller, and the room between lines with it,
    // until they all fit
    if (under != null && under.any { it != null }) cardWords(pt, lines, under, size, false, words, soft, cardLeft + 48f, cardTop + 110f, inner, room) { a, b -> beforeWords(pt, vis, layer, a, b) }
    else {
    while (size > 6f && pt.blockHeight(body, size, false, inner, spacing = cardGap(size)) > room) size -= if (size > 20f) 2f else 1f
    val bh = pt.blockHeight(body, size, false, inner, spacing = cardGap(size))
    val y = cardTop + 110f + maxOf(0f, (room - bh) / 2f)
    beforeWords(pt, vis, layer, y, y + bh)
    pt.block(body, size, false, words, cardLeft + 48f, y, inner, spacing = cardGap(size))
    }
    // Under the website: the scene or preset this look is (the app's own look is what this card shows)
    val brandInk = if (plain) ink(coverAccent, 200) else if (coverLook) white(140) else ink(C.accent, 200)
    val made = MyPresets.shareLabel()
    pt.text(org.omarchy.music.ShareLink.BRAND, 30f, true, brandInk, pad, h - (if (made != null) 88f else 72f), w - 2 * pad)
    if (made != null) pt.text(made, 24f, false, brandInk, pad, h - 48f, w - 2 * pad)
    return pt.img
}

/** A card in one of the lyrics card styles (a ready-made one or yours): laid out as the look's card is. */
private fun styledCard(pt: Painter, w: Int, h: Int, pad: Float, lines: List<String>, t: Track, art: ImageBitmap?, c: MyCard, layer: CardLayer? = null,
                       under: List<String?>? = null, simpleLook: Boolean = false, vis: CardVis? = null): ImageBitmap {
    fun col(v: Long) = androidx.compose.ui.graphics.Color(v)
    fun ink(v: Long, alpha: Int) = Rgb.argb(alpha, ((v shr 16) and 0xFF).toInt(), ((v shr 8) and 0xFF).toInt(), (v and 0xFF).toInt())
    val simple = c.key == LyricsCards.SIMPLE || LyricsCards.simplePreset(c)
    if (layer?.front != true) { if (simple) pt.simplisticBack(art, if (simpleLook) Vibrancy.amount else 0f) else pt.gradient(0f, 0f, w.toFloat(), h.toFloat(), ink(c.top, 255), ink(c.bottom, 255)) }
    val seeds = java.util.Random(11).let { r -> List(200) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    val follow = LyricsCards.followColour(c, simpleLook, col(c.title), t, art); val fxAcc = LyricsCards.fxAccent(simpleLook, col(c.title), t, art)
    val fx = LookFx.keys(c.fx); val tints = LookFx.tints(c.fx, follow)
    layer?.set(c.fx, fxAcc, col(c.words), col(c.top), follow)
    if (layer?.front != true) pt.drawAt(CARD_FX_DENSITY) {
        if (c.stars) for (i in 0 until 70) { val p = seeds[i]
            drawCircle(col(c.words).copy(alpha = 0.25f + p[3] * 0.5f), (1f + p[2] * 2.2f), androidx.compose.ui.geometry.Offset(p[0] * size.width, p[1] * size.height)) }
        if (layer == null) for (k in LookFx.ORDER.filter { it in fx }) drawFx(k, 3f, seeds, fxAcc, col(c.words), col(c.top), tints[k], fx)
    }
    if (layer?.front == false) return pt.img
    val cardTop = pad + 132f + 56f; val cardBottom = h - 130f
    val cardLeft = 48f; val cardRight = w - 48f
    if (layer?.words == true) Unit   // (drawn already, under the visualizer)
    else if (simple) pt.frosted(cardLeft, cardTop, cardRight - cardLeft, cardBottom - cardTop, c.corners)
    else if (c.panelAlpha > 0.01f) pt.draw { drawRoundRect(col(c.panel).copy(alpha = c.panelAlpha.coerceIn(0f, 1f)), androidx.compose.ui.geometry.Offset(cardLeft, cardTop),
        androidx.compose.ui.geometry.Size(cardRight - cardLeft, cardBottom - cardTop), androidx.compose.ui.geometry.CornerRadius(c.corners.coerceIn(0f, 120f))) }
    if (layer?.words == false) return pt.img
    var left = pad
    if (art != null) {
        pt.picture(art, pad, pad, 132f, if (c.roundCover) 66f else 14f)
        left = pad + 132f + 32f
    }
    val th = pt.block(t.title, 44f, true, ink(c.title, 255), left, pad + 18f, w - left - pad, maxLines = 4)
    pt.block(cardArtist(t), 36f, false, ink(c.soft, 255), left, pad + 26f + th, w - left - pad, maxLines = 4)
    pt.text("L Y R I C S", 26f, true, ink(c.soft, 230), cardLeft + 48f, cardTop + (if (simple) 62f else 40f), cardRight - cardLeft - 96f)
    val body = lines.joinToString("\n")
    val inner = cardRight - cardLeft - 96f
    val base = (if (body.length < 120) 64f else if (body.length < 220) 56f else if (body.length < 380) 46f else if (body.length < 520) 40f else 34f).let { if (lines.size > 18) minOf(it, 32f) else if (lines.size > 12) minOf(it, 40f) else if (lines.size > 9) minOf(it, 48f) else it }
    val room = cardBottom - (cardTop + 110f) - 40f
    // Bigger type only as far as the words still fit on the card
    var size = base * c.textScale.coerceIn(0.7f, 1.4f)
    // As many lines as you tick (6.2.2; it was 25): the type goes on getting smaller, and the room between lines with it,
    // until they all fit
    if (under != null && under.any { it != null }) cardWords(pt, lines, under, size, c.heavy, ink(c.words, 255), ink(c.soft, 255), cardLeft + 48f, cardTop + 110f, inner, room) { a, b -> beforeWords(pt, vis, layer, a, b) }
    else {
    while (size > 6f && pt.blockHeight(body, size, c.heavy, inner, spacing = cardGap(size)) > room) size -= if (size > 20f) 2f else 1f
    val bh = pt.blockHeight(body, size, c.heavy, inner, spacing = cardGap(size))
    val y = cardTop + 110f + maxOf(0f, (room - bh) / 2f)
    beforeWords(pt, vis, layer, y, y + bh)
    pt.block(body, size, c.heavy, ink(c.words, 255), cardLeft + 48f, y, inner, spacing = cardGap(size))
    }
    // (8.3.1) under the website, as the look's card has it: the preset, scene or card style this one is
    val made = LyricsCards.shareLabel(c, simpleLook)
    pt.text(org.omarchy.music.ShareLink.BRAND, 30f, true, ink(c.brand, 200), pad, h - (if (made != null) 88f else 72f), w - 2 * pad)
    if (made != null) pt.text(made, 24f, false, ink(c.brand, 200), pad, h - 48f, w - 2 * pad)
    return pt.img
}

/** In the lyrics card and the Lyrics tab, for a song with no lyrics or with words that aren't timed: Scan for lyrics (the sites asked once
 *  more), then, only when they have none, Listen for the lyrics (the app hears the song and writes its words down), and
 *  Sync automatically (the words it has timed by listening), as the Lyrics scanner does for every
 *  song. The card opens again with what was made. */
@Composable
fun LyricsHelp(t: Track, got: Lyrics.Got, isTimed: Boolean, looking: Boolean, onNo: (() -> Unit)? = null, onMade: (Lyrics.Got) -> Unit = {}) {
    val AS = org.omarchy.music.LyricsAutoSync
    val hasWords = got.plain != null || got.synced != null
    if (hasWords && (isTimed || looking)) return
    val hasFile = remember(t.id) { org.omarchy.music.LyricsScan.pathOf(t) != null }
    var finding by remember(t.id) { mutableStateOf(false) }
    var notFound by remember(t.id) { mutableStateOf(false) }
    var said by remember(t.id) { mutableStateOf("") }
    val working = AS.oneSong == t.id
    // What the song has now, read again, and the card opened on it
    fun reload() = Music.bg({ org.omarchy.music.LyricsScan.here(t) ?: Lyrics.get(Music.ctx, t) }) { g, _ ->
        if (g != null && (g.plain != null || g.synced != null)) onMade(g)
    }
    fun listen(job: String) { said = ""; AS.one(t, job, got.takeIf { hasWords }) { ok, why -> if (ok) reload() else said = "Couldn't: $why" } }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        when {
            working -> Text(AS.doing.ifEmpty { "Working…" }, style = T.sub.copy(color = C.accent))
            finding -> Text("Looking online for this song's lyrics…", style = T.sub.copy(color = C.accent))
            !hasWords && notFound -> {
                // Listening is the last resort: offered only once the search has found nothing (it can mishear words)
                Text("No lyrics found online for this song. " + (if (hasFile) "As a last resort the app can listen to it and write down the words it hears (English; it can get some wrong, and you can correct them in Edit after). Listen to it?"
                    else "It is streamed, so there is no file for the app to listen to."), style = T.sub)
                if (hasFile) Row { TextButton({ listen(AS.WORDS) }) { Text("Listen for the lyrics", color = C.accent) }
                    if (onNo != null) TextButton(onNo) { Text("No", color = C.muted) } }
            }
            !hasWords -> {
                Text("This song has no lyrics yet.", style = T.sub)
                Row {
                    TextButton({ finding = true; org.omarchy.music.LyricsScan.searchAgain(t) { ok -> finding = false; if (ok) { AS.oneVersion++; reload() } else notFound = true } }) { Text("Scan for lyrics", color = C.accent) }
                }
            }
            else -> {
                Text("These lyrics aren't timed to the song" + (if (hasFile) "." else ", and it is streamed: there is no file for the app to listen to."), style = T.sub)
                if (hasFile) TextButton({ listen(AS.TIMING) }) { Text("Sync automatically", color = C.accent) }
            }
        }
        if (said.isNotEmpty() && !working) Text(said, style = T.sub.copy(color = C.red))
        if (!AS.modelReady && hasFile && !working && (hasWords || notFound)) Text("Listening fetches its model the first time (${org.omarchy.music.LyricHearing.SIZE}).", style = T.sub.copy(color = C.muted))
    }
}

/** The bottom visualizer, over the panel and under the words, whose place is told: on a still card drawn here; for a video
 *  the place is noted, and it is drawn at each picture ([movingCard]). */
private fun beforeWords(pt: Painter, vis: CardVis?, layer: CardLayer?, top: Float, bottom: Float) {
    if (layer != null) { layer.wordsTop = top; layer.wordsBottom = bottom }
    else if (vis != null) { val s = CardVis.still(); pt.drawAt(CARD_FX_DENSITY) { vis.draw(this, s, top, bottom) } }
}

/** The room between a card's lines: 14 at normal sizes, less once the type is small (many lines). */
private fun cardGap(size: Float) = if (size >= 20f) 14f else 14f * size / 20f

/** (8.4.52, the owner's) The ticked lines with each one's English under it, smaller, slanted and softer: each line of the
 *  song stays one line of its own, its English right below it. Smaller type until they all fit, centred in the room. */
private fun cardWords(pt: Painter, lines: List<String>, under: List<String?>, start: Float, heavy: Boolean, ink: Int, soft: Int,
                      x: Float, top: Float, inner: Float, room: Float, before: (Float, Float) -> Unit) {
    fun small(size: Float) = size * 0.62f
    fun height(size: Float): Float = lines.indices.sumOf { i ->
        val gap = if (i < lines.lastIndex) cardGap(size) * 1.6f else 0f
        val en = under.getOrNull(i)?.let { pt.blockHeight(it, small(size), false, inner, italic = true) + size * 0.12f } ?: 0f
        (pt.blockHeight(lines[i], size, heavy, inner) + en + gap).toDouble() }.toFloat()
    var size = start * 0.9f
    while (size > 6f && height(size) > room) size -= if (size > 20f) 2f else 1f
    var y = top + maxOf(0f, (room - height(size)) / 2f)
    before(y, y + height(size))
    lines.forEachIndexed { i, l ->
        y += pt.block(l, size, heavy, ink, x, y, inner)
        under.getOrNull(i)?.let { y += size * 0.12f; y += pt.block(it, small(size), false, soft, x, y, inner, italic = true) }
        y += cardGap(size) * 1.6f
    }
}

/** 8.3: the Style menu's choices, "Your look" saying what the look is right now (the scene on, else the preset in use). */
@Composable
private fun cardStyles(): List<Pair<String, String>> {
    if (Simplistic.on) return LyricsCards.menu().map { if (it.first == LyricsCards.LOOK) it.first to org.omarchy.music.CardFavRules.lookLabel("Simplistic mode") else it }
    val scene = CoverScene.now?.takeIf { Music.look == Looks.NOW_PLAYING }?.name
    val name = scene ?: remember(Music.look, C.bg, C.accent) { runCatching { if (CoverScene.on() || CoverScene.glassOn()) null else MyPresets.onCard()?.name }.getOrNull() }
    return LyricsCards.menu().map { if (it.first == LyricsCards.LOOK) it.first to org.omarchy.music.CardFavRules.lookLabel(name) else it }
}

/** 8.3: the song a lyrics card is being made of ([org.omarchy.music.CardHoldRules]): the player pauses it before its end. */
object CardHold {
    var forId: String? = null
    var armed = true
    var held by mutableStateOf(false)
}

/** The lyrics card's own English-under-each-line tickbox (on at first). */
internal const val CARD_ENGLISH = "card_english"

/** Lyrics card…: tick as many lines as you like, see the card, then share or save it. */
@Composable
fun LyricsCardDialog(ui: Ui, t: Track, got: Lyrics.Got) {
    androidx.compose.runtime.DisposableEffect(t.id) {
        CardHold.forId = t.id; CardHold.armed = true; CardHold.held = false
        onDispose { CardHold.forId = null; CardHold.held = false }
    }
    // With the song's sound: the card as a short video with the song playing, from the first line ticked to where the
    // last one stops (ClipRules). It needs the song's timed lyrics (to know when each line is sung) and its file.
    var soundOn by remember { mutableStateOf(org.omarchy.music.Prefs.on(ClipRules.CARD_SOUND)) }
    // Moving effects: only a video can move, so ticking it ticks the sound too (a card without the sound is a picture)
    var movingOn by remember { mutableStateOf(org.omarchy.music.Prefs.on(ClipRules.CARD_MOVING, true)) }
    // The bottom visualizer on the card (30 Dec 2026, the owner's)
    var visOn by remember { mutableStateOf(org.omarchy.music.Prefs.on(ClipRules.CARD_VIS)) }
    // Made for Facebook (9.2.2): whatever is saved or shared from here; its own button always does it, and Instagram's never
    // (the owner's: "on Instagram and other platforms, it looks really smooth… I would like to have the 60 FPS version for the platforms that do work with it")
    var forShare by remember { mutableStateOf(org.omarchy.music.Prefs.on(ClipRules.CARD_SHARED)) }
    // The timed lyrics: the ones that came with the lyrics shown, else looked up when the sound is ticked (a song whose
    // words are in its file is shown those, with no times)
    var found by remember(got) { mutableStateOf<String?>(null) }
    var looking by remember(got) { mutableStateOf(false) }
    LaunchedEffect(got, soundOn) {
        if (soundOn && got.synced == null && found == null) {
            looking = true
            found = withContext(Dispatchers.IO) { runCatching { Lyrics.timed(Music.ctx, t) }.getOrNull() }
            looking = false
        }
    }
    val timed = remember(got, found) { Lyrics.parseLrc(got.synced ?: found) }
    val timedPlaces = remember(timed) { timed.indices.filter { timed[it].second.isNotBlank() } }   // the lines with words, by their place among the timed ones
    val file = remember(t.id) { SongClips.fileOf(t) }
    val sound = soundOn                       // any song: with timed lyrics the sound follows the lines ticked, without them you set it
    val timedOn = sound && timedPlaces.isNotEmpty()
    val words = remember(got, timedOn, timed) {
        if (timedOn) timedPlaces.map { timed[it].second } else
        (got.plain ?: timed.joinToString("\n") { it.second })
            .lines().filter { it.isNotBlank() && !(it.startsWith("[") && it.endsWith("]")) }
    }
    // The lines ticked, by their place in the song: a line sung more than once (a chorus) is ticked on its own each time
    // One line a tap (LineRangeRules), and Select all between for a run (the second line ticked used to take every line
    // between by itself)
    var ticks by remember(got, timedOn, timed) { mutableStateOf(org.omarchy.music.LineRangeRules.State()) }
    val picked = ticks.picked
    // Where the sound starts and ends: by the lines ticked when the lyrics are timed, else (or once you move a slider) as you set it
    val playingIt = Music.current()?.id == t.id
    val song = if (t.duration > 0) t.duration else if (playingIt) Music.duration else 0.0
    var manual by remember(got, timedOn) { mutableStateOf<Pair<Double, Double>?>(null) }
    val byHand = remember(t.id) { val from = if (playingIt) Music.position else 0.0; ClipRules.bounds(from, from + SongClips.length(), song, ClipRules.MAX_LYRICS) }
    val byLines = if (timedOn) ClipRules.fromLyrics(timed.map { it.first }, picked.ifEmpty { listOf(0) }.filter { it in timedPlaces.indices }.map { timedPlaces[it] }, song) else null
    val range = manual ?: byLines ?: byHand
    val (busy, make) = rememberClipMaker()
    val clipName = org.omarchy.music.ClipRules.fileName(t.title + " lyrics")
    val lines = picked.map { words[it] }.ifEmpty { words.take(1) }
    // (8.4.52, the owner's) English under each line on the card: a tickbox of the card's own, whatever Settings ›
    // Lyrics › Translate other languages is set to. Shown only for a song in another language.
    var englishOn by remember { mutableStateOf(org.omarchy.music.Prefs.on(CARD_ENGLISH, true)) }
    val tr = rememberTranslation(words, on = true)
    val hasEnglish = tr != null && words.any { w -> tr[w]?.english != null }
    val under = if (englishOn && hasEnglish) lines.map { tr!![it]?.english } else null
    // The card's style: Your look, a ready-made one or yours (the last one picked stays)
    var styleKey by remember { mutableStateOf(LyricsCards.picked()) }
    val mine = LyricsCards.mine()
    val bmp = remember(lines.toList(), t.id, LyricsCards.lookStamp(), C.bg, C.fg, C.accent, styleKey, mine, under, if (visOn) CardVis.stamp() else "") { lyricsCard(lines.toList(), t, LyricsCards.of(styleKey), styleKey == LyricsCards.NOW, under = under, visualizer = visOn) }
    val visHere = remember(visOn, styleKey, t.id, CardVis.stamp(), mine) { !visOn || CardVis.has(t, LyricsCards.of(styleKey), styleKey == LyricsCards.NOW) }
    val box = CheckboxDefaults.colors(checkedColor = C.accent, checkmarkColor = C.darker, uncheckedColor = C.muted)
    AlertDialog(onDismissRequest = { ui.lyricsCard = null }, containerColor = C.light,
        title = { Text("Lyrics card", style = T.head) },
        text = {
            // The whole box scrolls, so the lines keep their full height under the card and the sliders on a small screen
            Column(Modifier.verticalScroll(rememberScrollState())) {
                // (a still picture, Moving effects ticked or not: the card moving here made the box slow)
                Image(bmp, "The card", Modifier.size((260f * bmp.width / bmp.height).dp, 260.dp).align(Alignment.CenterHorizontally))
                // (8.3) paused before the song ended, so the next one does not change the card: said, with a way on
                if (CardHold.held) Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(org.omarchy.music.CardHoldRules.NOTE, style = T.sub, color = C.accent, modifier = Modifier.weight(1f))
                    TextButton({ CardHold.held = false; if (Music.paused) Music.togglePause() }) { Text("Play on", color = C.accent) }
                }
                // The lines first, right under the card: four or five of them show as the box opens (they were under the
                // sound's switches and sliders, where one line showed and the rest took a scroll down and back to reach)
                LyricsHelp(t, got, timed.isNotEmpty(), looking, onNo = { ui.lyricsCard = null }) { g -> if (ui.lyricsCard?.first?.id == t.id) ui.lyricsCard = t to g }
                if (words.isNotEmpty()) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tick the lines for the card, one at a time (as many as you like: the more lines, the smaller the words)", style = T.sub, modifier = Modifier.weight(1f).padding(vertical = 6.dp))
                    // With a gap between the first and the last line ticked: one tap ticks the whole run (a verse)
                    val gap = org.omarchy.music.LineRangeRules.between(ticks)
                    if (gap > 0) TextButton({ ticks = org.omarchy.music.LineRangeRules.fill(ticks, Int.MAX_VALUE) }) { Text("Select all between", color = C.accent) }
                    if (picked.isNotEmpty()) TextButton({ ticks = org.omarchy.music.LineRangeRules.State() }) { Text("Clear", color = C.muted) }
                }
                LazyColumn(Modifier.heightIn(max = 232.dp)) {
                    items(words.size) { i ->
                        val wd = words[i]
                        val on = i in picked
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                Checkbox(on, { ticks = org.omarchy.music.LineRangeRules.tap(ticks, i, Int.MAX_VALUE) }, colors = box)
                            }
                            Text(wd, style = T.body)
                        }
                    }
                }
                // (8.2) the card's own options, set apart from the lines: a rule, a heading and a box of their own, so they
                // are not taken for two more lines of the song
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp).height(1.dp).background(C.line))
                Text("OPTIONS FOR THE CARD (NOT LYRICS)", style = T.sub.copy(color = C.accent, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                    modifier = Modifier.padding(bottom = 4.dp))
                androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .background(C.fg.copy(alpha = 0.06f)).padding(vertical = 2.dp)) {
                if (hasEnglish) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(englishOn, { englishOn = it; org.omarchy.music.Prefs.set(CARD_ENGLISH, it) }, colors = box)
                    Text("English under each line (smaller)", style = T.sub.copy(color = C.muted))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(sound, { soundOn = it; org.omarchy.music.Prefs.set(ClipRules.CARD_SOUND, it) }, colors = box)
                    Text(when {
                        busy -> if (range.second - range.first > 90) "Making the clip… a long one takes a minute or so" else "Making the clip… a few seconds"
                        !sound -> "With the song's sound (a short video)"
                        looking -> "With the song's sound: looking for this song's timed lyrics…"
                        timedOn && manual == null -> "With the song's sound: from the first line ticked to where the last one stops. Move a slider to set it yourself"
                        timedOn -> "With the song's sound: as you set it below"
                        else -> "With the song's sound: nobody has this song's lyrics timed, so set where the sound starts and ends below" } +
                        (if (sound && file == null && !busy) " (taken from the stream: it needs the internet)" else ""),
                        style = T.sub.copy(color = if (busy || looking) C.accent else C.muted))
                }
                MovingEffectsBox(sound && movingOn) {
                    movingOn = it; org.omarchy.music.Prefs.set(ClipRules.CARD_MOVING, it)
                    if (it && !soundOn) { soundOn = true; org.omarchy.music.Prefs.set(ClipRules.CARD_SOUND, true) }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(visOn, { visOn = it; org.omarchy.music.Prefs.set(ClipRules.CARD_VIS, it) }, colors = box)
                    Text(if (!visHere) "The bottom visualizer: this style has none along the bottom, so the card has none. Now playing's Dual, or another style, gives it one"
                        else "The bottom visualizer, as Now playing (or the preset or scene picked as the style) has it: see-through where it is behind the lyrics. With the song's sound and Moving effects it moves to the song",
                        style = T.sub.copy(color = if (visHere) C.muted else C.accent), modifier = Modifier.weight(1f))
                }
                if (visOn && visHere && sound && movingOn) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(forShare, { forShare = it; org.omarchy.music.Prefs.set(ClipRules.CARD_SHARED, it) }, colors = box)
                    Text("Made for Facebook: it shows fewer pictures a second than this video has, which makes the bars choppy there. Tick this for a video with as many as it shows, blended so the bars still flow. Leave it off for everywhere else" +
                        (if (onPhone) ". The Facebook button always makes it so, and Instagram's never does: tick it for a video you save and post on Facebook yourself" else ". Tick it when you save one to post there"), style = T.sub.copy(color = C.muted), modifier = Modifier.weight(1f))
                }
                }
                if (sound) {
                    val sliders = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.15f))
                    val top = if (song > 0) song.toFloat() else 600f
                    val (start, end) = range
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Starts", style = T.sub, modifier = Modifier.width(48.dp))
                        Slider(start.toFloat(), { v -> manual = ClipRules.bounds(v.toDouble(), v + (end - start), song, ClipRules.MAX_LYRICS) }, valueRange = 0f..top,
                            modifier = Modifier.weight(1f), colors = sliders)
                        TimeTap(ClipRules.clock(start), start, song, "Starts at", T.sub, Modifier.width(40.dp).padding(start = 6.dp)) { v -> manual = ClipRules.bounds(v, v + (end - start), song, ClipRules.MAX_LYRICS) }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ends", style = T.sub, modifier = Modifier.width(48.dp))
                        Slider(end.toFloat(), { v -> manual = ClipRules.bounds(start, v.toDouble(), song, ClipRules.MAX_LYRICS) }, valueRange = 0f..top,
                            modifier = Modifier.weight(1f), colors = sliders)
                        TimeTap(ClipRules.clock(end), end, song, "Ends at", T.sub, Modifier.width(40.dp).padding(start = 6.dp)) { v -> manual = ClipRules.bounds(start, v, song, ClipRules.MAX_LYRICS) }
                    }
                    Row {
                        if (playingIt) TextButton({ val at = Music.position; manual = ClipRules.bounds(at, at + (end - start), song, ClipRules.MAX_LYRICS); if (Music.paused) Music.togglePause() }) { Text("Start where it's playing", color = C.accent) }
                        if (playingIt) TextButton({ Music.seek(start); if (Music.paused) Music.togglePause() }) { Text("Hear it", color = C.accent) }
                        if (timedOn && manual != null) TextButton({ manual = null }) { Text("Back to the lines", color = C.accent) }
                    }
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                // Style: hold one or tap its ⋯ (right-click on the PC) to favourite it; yours can be edited or deleted too
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                    Text("Style", style = T.sub, modifier = Modifier.padding(end = 8.dp))
                    ChoicePill(Favs.sorted(Favs.CARDS, cardStyles()), styleKey, group = { MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, describe = { LyricsCards.describe(it) },
                        // (8.2.1: made off the screen's thread; made on it, each style the pointer came to held the menu for a moment)
                        preview = { k -> val st = LyricsCards.of(k); val three = lines.toList().take(3)
                            LaterPicture("card|$k|${t.id}|${three.hashCode()}|${LyricsCards.lookStamp()}|${st.hashCode()}|${if (visOn) CardVis.stamp() else ""}", Modifier.size(102.dp, 181.dp)) { lyricsCard(three, t, st, k == LyricsCards.NOW, visualizer = visOn) } },
                        kind = Favs.CARDS, menu = { k, l -> Favs.menu(Favs.CARDS, k, l) }) {
                        styleKey = it; LyricsCards.pick(it)
                    }
                }
                // With the song's sound: the card made a video first (the lines ticked say where it starts and ends)
                // (8.3) the one made is kept by what you chose (lines, style, start and end), not by the picture, which is drawn
                // again whenever the app's colours move: Save then Share (or the other way) made the clip twice
                // (made for them or not: another video, so another key. One without the visualizer is the same either way)
                val clip: (Boolean, (java.io.File) -> Unit) -> Unit = { them, then -> val sh = them && visOn && movingOn; make(listOf(lines.toList(), t.id, styleKey, movingOn, range.first, range.second, under, visOn, sh), bmp, null, { src -> if (movingOn) movingCard(null, range.second - range.first, { fps -> clipLevels(src, range.first, range.second - range.first, fps) }, sh) { l -> lyricsCard(lines.toList(), t, LyricsCards.of(styleKey), styleKey == LyricsCards.NOW, l, under, visOn) } else null }, { SongClips.source(t) }, range.first, range.second, clipName, then) }
                if (onPhone) Row {
                    TextButton({ if (sound) clip(false) { f -> if (!shareClip(f, clipName, "com.instagram.android")) Music.toast("Instagram isn't on this $DEVICE") }
                        else if (!sharePicture(bmp, "${t.title} lyrics", "com.instagram.android")) Music.toast("Instagram isn't on this $DEVICE") }, enabled = !busy) {
                        Text("Instagram", color = C.accent) }
                    TextButton({ if (sound) clip(true) { f -> if (!shareClip(f, clipName, "com.facebook.katana")) Music.toast("Facebook isn't on this $DEVICE") }
                        else if (!sharePicture(bmp, "${t.title} lyrics", "com.facebook.katana")) Music.toast("Facebook isn't on this $DEVICE") }, enabled = !busy) {
                        Text("Facebook", color = C.accent) }
                }
                Row {
                    // (8.4.40, the owner's) with sound: saved in the background, so the box (and the app) can be closed meanwhile
                    TextButton({ if (sound) { val ls = lines.toList(); val sk = styleKey; val mv = movingOn; val (a, b) = range; val en = under; val vz = visOn; val sh = forShare && vz && mv
                            ClipSaves.save("${t.title} lyrics card", listOf(ls, t.id, sk, mv, a, b, en, vz, sh), bmp, null, { src -> if (mv) movingCard(null, b - a, { fps -> clipLevels(src, a, b - a, fps) }, sh) { l -> lyricsCard(ls, t, LyricsCards.of(sk), sk == LyricsCards.NOW, l, en, vz) } else null },
                                { SongClips.source(t) }, a, b, clipName) }
                        else Music.toast(if (savePicture(bmp, "${t.title} lyrics")) savedPictureNote() else "Couldn't save it") }, enabled = !busy) {
                        Text("Save", color = C.muted) }
                    TextButton({ if (sound) clip(forShare) { f -> if (!shareClip(f, clipName, null)) Music.toast("Couldn't share it") }
                        else { sharePicture(bmp, "${t.title} lyrics", null) } }, enabled = !busy) { Text(if (onPhone) "Messages & more…" else SHARE_PICTURE, color = C.accent) }
                }
            }
        },
        dismissButton = { TextButton({ ui.lyricsCard = null }) { Text("Close", color = C.muted) } })
}

/** A song as a picture card (its Options › Share as a picture card): the song's cover, name and artist on a card in any
 *  lyrics card style, with a line of your own on it if you like, to save or share as a picture. No link is made. */
@Composable
fun SongCardDialog(ui: Ui, t: Track) {
    var line by remember(t.id) { mutableStateOf("") }
    var styleKey by remember { mutableStateOf(LyricsCards.picked()) }
    val mine = LyricsCards.mine()
    val lines = listOf(line.trim().ifEmpty { "Listening to" })
    val bmp = remember(lines, t.id, LyricsCards.lookStamp(), C.bg, C.fg, C.accent, styleKey, mine) { lyricsCard(lines, t, LyricsCards.of(styleKey), styleKey == LyricsCards.NOW) }
    AlertDialog(onDismissRequest = { ui.songCard = null }, containerColor = C.light,
        title = { Text("Picture card", style = T.head) },
        text = {
            Column {
                Image(bmp, "The card", Modifier.size((260f * bmp.width / bmp.height).dp, 260.dp).align(Alignment.CenterHorizontally))
                // (8.3) paused before the song ended, so the next one does not change the card: said, with a way on
                if (CardHold.held) Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(org.omarchy.music.CardHoldRules.NOTE, style = T.sub, color = C.accent, modifier = Modifier.weight(1f))
                    TextButton({ CardHold.held = false; if (Music.paused) Music.togglePause() }) { Text("Play on", color = C.accent) }
                }
                Text("A line of your own on it (leave it empty for “Listening to”):", style = T.sub, modifier = Modifier.padding(vertical = 6.dp))
                Field(line, "Listening to") { line = it.take(80) }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                    Text("Style", style = T.sub, modifier = Modifier.padding(end = 8.dp))
                    ChoicePill(Favs.sorted(Favs.CARDS, cardStyles()), styleKey, group = { MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, describe = { LyricsCards.describe(it) },
                        preview = { k -> val st = LyricsCards.of(k)
                            LaterPicture("card|$k|${t.id}|${lines.hashCode()}|${LyricsCards.lookStamp()}|${st.hashCode()}", Modifier.size(102.dp, 181.dp)) { lyricsCard(lines, t, st, k == LyricsCards.NOW) } },
                        kind = Favs.CARDS, menu = { k, l -> Favs.menu(Favs.CARDS, k, l) }) { styleKey = it; LyricsCards.pick(it) }
                }
                Row {
                    TextButton({ Music.toast(if (savePicture(bmp, "${t.title} card")) savedPictureNote() else "Couldn't save it") }) { Text("Save", color = C.muted) }
                    TextButton({ sharePicture(bmp, "${t.title} card", null) }) { Text(if (onPhone) "Share…" else SHARE_PICTURE, color = C.accent) }
                }
            }
        },
        dismissButton = { TextButton({ ui.songCard = null }) { Text("Close", color = C.muted) } })
}
