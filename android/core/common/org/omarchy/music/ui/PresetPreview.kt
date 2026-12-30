package org.omarchy.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music

/** What a Personalization preset looks like, in live screens to swipe through ([PreviewPager]): Now playing (its look, effects and
 *  visualizer, both of Dual's), My music and Albums in its look, theme and layout, three slides of Wrapped in its
 *  Wrapped style, and its lyrics card. On the PC (where the
 *  picture sits beside the menu, out of the pointer's way) it turns to the next one by itself. */
@Composable
fun PresetPreview(key: String) {
    val p = MyPresets.of(key) ?: return
    val pw = 240.dp; val ph = 300.dp
    // ("Look's own effects": that look's, not the ones on now when it is the look in use)
    val fx = remember(p.key, p.fx, p.own, p.look) { if (p.own) Looks.colors(p.look).let { l -> l.fx + (if (l.stars) setOf("stars") else emptySet()) } else p.fx.split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet() }
    val lay = remember(p.layout) { UiLayouts.all().firstOrNull { it.key == p.layout } ?: UiLayouts.BUILT_IN.first() }
    val wrap = p.wrapped.ifEmpty { Music.wrappedStyle }
    // Every screen the preset changes, live: Now playing with its visualizers moving, the lists in its look, theme and
    // layout with its effects behind them, three slides of Wrapped in its style, and its lyrics card
    PreviewPager(key, listOf("Now playing", "My music", "Albums", "Wrapped", "Top artist", "Your year", "Lyrics card"), pw, ph) { i ->
        when (i) {
            0 -> LookPreview(p.look, wide = false, fx = fx, visStyle = p.npVis.ifEmpty { Vis.nowStyle() },
                bottom = if (p.dual) p.npBottom.takeIf { it.isNotEmpty() } else null,
                visColor = p.visColor.ifEmpty { Vis.color() }, pw = pw, ph = ph, layout = lay)
            1 -> MusicPagePreview(p.look, p.theme, lay, fx, pw, ph)
            2 -> MusicPagePreview(p.look, p.theme, lay, fx, pw, ph, albums = true)
            3 -> WrapPresetSlide(wrap, p.look, Modifier.size(pw, ph), fx)
            4 -> WrapPresetSlide2(wrap, p.look, Modifier.size(pw, ph), artist = true, fx = fx)
            5 -> WrapPresetSlide2(wrap, p.look, Modifier.size(pw, ph), artist = false, fx = fx)
            // (Your look on its card is this preset's look, not the one the app is in now)
            else -> PresetCard(p.card.ifEmpty { LyricsCards.picked() }.let { k -> if (k == LyricsCards.LOOK && MyPresets.current()?.key != p.key &&
                LyricsCards.of(LyricsCards.FROM_PRESET + p.key) != null) LyricsCards.FROM_PRESET + p.key else k })
        }
    }
}

/** A preset's lyrics card, with sample words (and the playing song's name and cover, when one plays). */
@Composable
internal fun PresetCard(card: String) {
    val song = Music.current() ?: org.omarchy.music.Track("sample", title = "Song title", artist = "Artist")
    val style = LyricsCards.of(card)
    LaterPicture("preset-card|$card|${song.id}|${Music.look}|${style.hashCode()}|${Music.coverRgb}|${CoverColour.rgb}|${Vibrancy.amount}|${C.fx}|${CardVis.stamp()}", Modifier.size(169.dp, 300.dp).clip(RoundedCornerShape(12.dp)), "Lyrics card") {
        lyricsCard(listOf("Your words go here", "on the card you share", "in this preset's style"), song, style, card == LyricsCards.NOW) }
}


// ---- (8.2.1) a card's picture in a menu, made off the screen's own thread ----
// A card is painted whole (1080×1920, its cover read from the file, its effects drawn): done while the menu was being
// drawn, every card the pointer came to held the screen for a moment (the stutter in the lyrics card's Style menu).
private val laterPictures = object : LinkedHashMap<String, androidx.compose.ui.graphics.ImageBitmap>(8, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, androidx.compose.ui.graphics.ImageBitmap>?) = size > 4 }
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val onePainter = kotlinx.coroutines.Dispatchers.Default.limitedParallelism(1)

/** A picture that takes a moment to make: its place is kept (the last few made are kept ready), and it appears when
 *  it is done. id: everything it is made from (another id: another picture). */
@Composable
internal fun LaterPicture(id: String, modifier: Modifier, desc: String? = null, make: () -> androidx.compose.ui.graphics.ImageBitmap) {
    val shown = androidx.compose.runtime.produceState(synchronized(laterPictures) { laterPictures[id] }, id) {
        val had = synchronized(laterPictures) { laterPictures[id] }
        value = had ?: kotlinx.coroutines.withContext(onePainter) { runCatching { make() }.getOrNull() }
            ?.also { synchronized(laterPictures) { laterPictures[id] = it } }
    }
    val b = shown.value
    if (b != null) Image(b, desc, modifier) else androidx.compose.foundation.layout.Box(modifier)
}
