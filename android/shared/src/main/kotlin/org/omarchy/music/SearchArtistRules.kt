package org.omarchy.music

/** (9.0.1, the owner's: a search showed Cal Scruby three times) A service can have one artist under several profiles: the
 *  same name twice, or a misspelling with a letter doubled ("Cal Scruby", "Cal Scrubby"). In a search each artist is
 *  listed once: the first of them, which is the service's best match. Pure. */
object SearchArtistRules {
    /** What two profiles of one artist share: the name without case, marks or spaces, and (for a name long enough that
     *  it can't be another artist's: "Ana" and "Anna" are two people) a letter written twice taken as once. */
    fun key(name: String): String {
        val n = norm(name).filter { !it.isWhitespace() }
        if (n.length < 8) return n
        val out = StringBuilder()
        for (c in n) if (out.isEmpty() || out.last() != c) out.append(c)
        return out.toString()
    }
    /** The artists found, each once, in the order they came. */
    fun <T> once(found: List<T>, name: (T) -> String): List<T> {
        val seen = HashSet<String>()
        return found.filter { seen.add(key(name(it)).ifEmpty { name(it) }) }
    }
}
