package org.omarchy.music.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.omarchy.music.Music
import org.omarchy.music.SORT_NAMES
import org.omarchy.music.SortData
import org.omarchy.music.sortNeedsPlays

// The Sort menu every tab has: a chip naming the sort, which opens the list of the sorts that tab has.

/** tab's sort now (kept per tab), from options, default if none was picked. */
fun sortNow(tab: String, options: List<String>, default: String = options.first()) = Music.sortOf(tab, default, options)

/** "Sort: Recently added ▾": a tap lists the tab's sorts; the one picked is kept for the tab.
 *  names: other words for some of them (the "Default" of a list, say "Your order"). */
@Composable
fun SortMenu(tab: String, options: List<String>, default: String = options.first(), names: Map<String, String> = emptyMap()) {
    var open by remember { mutableStateOf(false) }
    val now = sortNow(tab, options, default)
    fun name(k: String) = names[k] ?: SORT_NAMES[k] ?: k
    Box {
        Chip("Sort: ${name(now)} ▾", false) { open = true }
        DropdownMenu(open, { open = false }, containerColor = C.light) {
            options.forEach { k ->
                DropdownMenuItem({ Text((if (k == now) "✓  " else "     ") + name(k), style = T.body) }, { open = false; Music.setSort(tab, k) })
            }
        }
    }
}

/** Show: all songs, or only one kind (favorites or not, on this device or streamed, played or never), beside Sort on every list of songs. What's picked is kept for
 *  each list (tab) while the app is open, and starts at All songs: a list never opens with songs missing. */
object FavShown {
    private val modes = androidx.compose.runtime.mutableStateMapOf<String, String>()
    fun of(tab: String): String = modes[tab] ?: org.omarchy.music.FavShownRules.ALL
    fun set(tab: String, mode: String) { if (mode == org.omarchy.music.FavShownRules.ALL) modes.remove(tab) else modes[tab] = mode }
    /** A favorite of yours: starred (a SoundCloud song: liked there, as its star does). */
    fun starred(t: org.omarchy.music.Track): Boolean =
        if (t.source == org.omarchy.music.SoundCloud.KEY) t.id in Music.liked else Music.favorites.has(t)
    /** list as tab shows it now (the very list while it shows all songs). */
    fun only(tab: String, list: List<org.omarchy.music.Track>): List<org.omarchy.music.Track> {
        val m = of(tab)
        if (m == org.omarchy.music.FavShownRules.ALL) return list
        Music.musicVersion; Music.savedVersion   // a star given or taken, a song downloaded: looked at again
        org.omarchy.music.LyricsScan.version; org.omarchy.music.FlacDepths.version
        val now = System.currentTimeMillis() / 1000.0
        return org.omarchy.music.FavShownRules.only(list, m) { f, t -> runCatching { fact(f, t, now) }.getOrDefault(false) }
    }

    /** Whether a fact (see FavShownRules) is true of a song: of your own copy of it, where you have one. */
    private fun fact(fact: String, t: org.omarchy.music.Track, now: Double): Boolean {
        if (fact == "fav") return starred(t)
        if (fact == "played") return ShownPlays.of(t) > 0 || t.plays > 0
        val own = Music.localOf(t)
        return when (fact) {
            "here" -> onThisDevice(own)
            // (what the lyrics scanner and the Lyrics tab have found and kept: in the file, or in the app)
            "lyrics" -> org.omarchy.music.LyricsScan.stateOf(own) in setOf(org.omarchy.music.LyricsScan.FILE, org.omarchy.music.LyricsScan.APP)
            // (by the format its row shows: FLAC, WAV, AIFF, ALAC)
            "lossless" -> ((Music.lib.items[own.id]?.let { formatBadge(it.format, it.quality) } ?: org.omarchy.music.FlacDepths.badge(own.file)) ?: "")
                .substringBefore(' ').lowercase() in setOf("flac", "wav", "aiff", "aif", "alac")
            "mood" -> org.omarchy.music.Moods.of(own) != null
            "recent" -> org.omarchy.music.FavShownRules.recent(maxOf(own.added, t.added), now)
            else -> true
        }
    }
}

/** list as tab shows it (see [FavShown]), worked out again only when the list, the pick or your favorites change. */
@Composable
fun favShown(tab: String, list: List<org.omarchy.music.Track>): List<org.omarchy.music.Track> {
    val m = FavShown.of(tab)
    if (m == org.omarchy.music.FavShownRules.ALL) return list
    return remember(list, m, Music.musicVersion, Music.savedVersion, ShownPlays.stamp, org.omarchy.music.LyricsScan.version, org.omarchy.music.Moods.version) { FavShown.only(tab, list) }
}

/** "Show: All ▾" beside Sort: a tap asks which to show, all songs, favorites only or non-favorites only. Lit while
 *  the list is narrowed. */
@Composable
fun FavMenu(tab: String) {
    var open by remember { mutableStateOf(false) }
    val now = FavShown.of(tab)
    val F = org.omarchy.music.FavShownRules
    Box {
        Chip(F.chip(now), now != F.ALL) { open = true }
        DropdownMenu(open, { open = false }, containerColor = C.light) {
            F.MODES.forEach { k ->
                DropdownMenuItem({ Text((if (k == now) "✓  " else "     ") + F.name(k), style = T.body) }, { open = false; FavShown.set(tab, k) })
            }
        }
    }
}

/** A small star: the song is a favorite of yours. On every row, tile and queue line a song has. */
@Composable
fun FavStar(t: org.omarchy.music.Track, size: androidx.compose.ui.unit.Dp, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
            color: androidx.compose.ui.graphics.Color = C.accent) {
    Music.musicVersion
    if (FavShown.starred(t)) Icon(Ico.STAR, color, size, modifier)
}

/** items sorted by work, given what the sort needs; sorts by your plays are worked out away from the screen
 *  (the list stays as it was until they're ready). */
@Composable
fun <T> rememberSorted(items: List<T>, sort: String, work: (SortData) -> List<T>): List<T> {
    if (!sortNeedsPlays(sort)) return remember(items, sort) { runCatching { work(SortData.NONE) }.getOrDefault(items) }
    val out by produceState(items, items, sort) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { work(Music.sortData(sort)) }.getOrDefault(items)
        }
    }
    return out
}
