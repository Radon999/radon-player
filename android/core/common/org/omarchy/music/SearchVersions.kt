package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import java.util.concurrent.ConcurrentHashMap

/** A streaming search's look-alikes ([SearchVersionRules]): what the service said of each song it listed (explicit,
 *  quality), and what the search shows on the ones that are left more than once. */
object SearchVersions {
    private val facts = ConcurrentHashMap<String, SearchVersionRules.Fact>()
    private val notes = ConcurrentHashMap<String, String>()

    fun know(id: String, explicit: Boolean?, quality: String?) {
        if (facts.size > 4000) facts.clear()
        facts[id] = SearchVersionRules.Fact(explicit, SearchVersionRules.quality(quality))
    }

    /** A service's songs for a search, the look-alikes that differ in nothing shown once. */
    fun tidy(songs: List<Track>): List<Track> {
        val (kept, said) = SearchVersionRules.tidy(songs, explicit) { facts[it.id] }
        if (notes.size > 4000) notes.clear()
        notes.putAll(said)
        return kept
    }

    /** Explicit or Clean (the button beside the search bar): the version a streaming search shows of a song the service
     *  has in both, and the version every download from Tidal is saved as (the one setting: Prefs.DL_VERSION). */
    var explicit by androidx.compose.runtime.mutableStateOf(Prefs.text(Prefs.DL_VERSION, "explicit") != "clean")
        private set
    fun want(explicit: Boolean) { this.explicit = explicit; Prefs.setText(Prefs.DL_VERSION, if (explicit) "explicit" else "clean") }

    /** What sets this listing apart from the others of the same song ("": nothing to say). */
    fun note(t: Track): String = notes[t.id].orEmpty()
}
