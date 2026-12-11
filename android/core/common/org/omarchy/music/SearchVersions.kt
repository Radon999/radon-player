package org.omarchy.music

/** A streaming search's look-alikes ([SearchVersionRules]): what the service said of each song it listed (explicit,
 *  quality), and what the search shows on the ones that are left more than once. */
object SearchVersions {
    private val facts = java.util.concurrent.ConcurrentHashMap<String, SearchVersionRules.Fact>()
    private val notes = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun know(id: String, explicit: Boolean?, quality: String?) {
        if (facts.size > 4000) facts.clear()
        facts[id] = SearchVersionRules.Fact(explicit, SearchVersionRules.quality(quality))
    }

    /** A service's songs for a search, the look-alikes that differ in nothing shown once. */
    fun tidy(songs: List<Track>): List<Track> {
        val (kept, said) = SearchVersionRules.tidy(songs) { facts[it.id] }
        if (notes.size > 4000) notes.clear()
        notes.putAll(said)
        return kept
    }

    /** What sets this listing apart from the others of the same song ("": nothing to say). */
    fun note(t: Track): String = notes[t.id].orEmpty()
}
