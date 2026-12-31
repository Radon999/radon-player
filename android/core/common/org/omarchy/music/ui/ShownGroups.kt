package org.omarchy.music.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.ArtistSongs
import org.omarchy.music.EditedSongs
import org.omarchy.music.FavShownRules
import org.omarchy.music.FlacDepths
import org.omarchy.music.LyricsScan
import org.omarchy.music.MoodExamples
import org.omarchy.music.Moods
import org.omarchy.music.Music
import org.omarchy.music.SongYears
import org.omarchy.music.Track
import org.omarchy.music.norm

/** (9.0.5, the owner's: "add the show drop down to every area where it could be applicable") Show on the lists that aren't
 *  songs: artists, albums, EPs, singles, soundtracks, genres, folders, moods and playlists, by the songs each holds; and on
 *  the long lists of songs in Statistics. Looking through every song of yours takes a moment, so it's done away from the
 *  screen and kept until the list, the pick or your music changes. (Main thread.) */
object ShownGroups {
    private class Made(val items: List<*>, val mode: String, val stamp: List<Any?>, val out: List<*>)
    private val made = LinkedHashMap<String, Made>()
    private val busy = HashMap<String, Made>()
    private var version by mutableStateOf(0)
    private const val KEEP = 30

    private fun same(a: List<*>, b: List<*>) = a === b || a.size == b.size && a.indices.all { a[it] === b[it] || a[it] == b[it] }

    // What the facts are worked out from: any of it changed, the list is looked through again
    private fun stamp(): List<Any?> = listOf(Music.musicVersion, Music.savedVersion, Music.artistPicks, ShownPlays.stamp, FavShown.stamp,
        LyricsScan.version, FlacDepths.version, SongYears.version, EditedSongs.version,
        Moods.version, MoodExamples.version)

    /** Whether tab's list is being looked through for what Show was just set to (it shows nothing till then). */
    fun looking(key: String): Boolean { version; return busy[key]?.let { it.mode != made[key]?.mode } ?: false }

    @Suppress("UNCHECKED_CAST")
    private fun <T> kept(tab: String, key: String, items: List<T>, keep: (String) -> (T) -> Boolean): List<T> {
        val mode = FavShown.of(tab)
        if (mode == FavShownRules.ALL) { busy.remove(key); made.remove(key); return items }
        if (items.isEmpty()) return items
        version
        val stamp = stamp()
        val had = made[key]
        if (had != null && had.mode == mode && had.stamp == stamp && same(had.items, items)) return had.out as List<T>
        val now = busy[key]
        if (now == null || now.mode != mode || now.stamp != stamp || !same(now.items, items)) {
            val job = Made(items, mode, stamp, emptyList<T>())
            busy[key] = job
            Music.bg({ val k = keep(mode); items.filter { runCatching { k(it) }.getOrDefault(false) } }) { out, _ ->
                if (busy[key] !== job) return@bg   // another pick, or the list changed, since
                busy.remove(key); made.remove(key)
                made[key] = Made(items, mode, stamp, out ?: emptyList<T>())
                while (made.size > KEEP) made.remove(made.keys.first())
                version++
            }
        }
        return if (had?.mode == mode) had.out as List<T> else emptyList()   // (the same pick, over a list that changed: the last answer meanwhile)
    }

    /** The groups of items that tab's Show leaves, in their order. songs: the songs each holds (made once, away from the
     *  screen); name: an artist's name (Several artists goes by it too); key: which list it is, when a tab has more than one. */
    fun <T> of(tab: String, items: List<T>, key: String = tab, name: (T) -> String = { "" }, songs: (String) -> (T) -> List<Track>): List<T> =
        kept(tab, key, items) { mode ->
            val fact = FavShown.facts(); val its = songs(mode);
            { g -> FavShownRules.group(mode, name(g), its(g), { it.artist }, fact) }
        }

    /** The artists of items that tab's Show leaves. */
    fun <T> artists(tab: String, items: List<T>, name: (T) -> String): List<T> = of(tab, items, name = name) { mode ->
        // (Several artists: the songs whose tags can be put right, yours; everything else counts the ones you stream too)
        val by = ArtistSongs.byArtist(streams = mode != FavShownRules.SEVERAL);
        { a -> by[norm(name(a))].orEmpty() }
    }

    /** The songs of a long list that tab's Show leaves. */
    fun songs(tab: String, items: List<Track>): List<Track> = kept(tab, tab, items) { mode ->
        val fact = FavShown.facts();
        { t -> FavShownRules.fits(mode, t, fact) }
    }
}

/** Under a list's buttons while Show narrows it: which ones it leaves, that it's still looking, or that none is left. */
fun LazyListScope.shownNote(tab: String, noun: String, shown: List<*>, key: String = tab) {
    val m = FavShown.of(tab)
    if (m == FavShownRules.ALL) return
    when {
        shown.isNotEmpty() -> item(key = "shown-note-$key") { Text(FavShownRules.says(m, noun), style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) }
        ShownGroups.looking(key) -> item(key = "shown-look-$key") { Section("LOOKING THROUGH YOUR SONGS…") }
        else -> item(key = "shown-none-$key") { Empty("None of these $noun", "Show is set to “${FavShownRules.name(m)}”. Tap Show and pick All to see every one again.") }
    }
}
