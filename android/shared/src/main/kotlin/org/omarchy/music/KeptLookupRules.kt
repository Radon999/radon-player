package org.omarchy.music

/** (8.4.57, the owner's: "keep those for a few days") What the DJ looks up to make its sets (the songs like a song, an
 *  artist's top songs) is kept for [DAYS] days: the same question isn't asked of the services again for every set, nor
 *  for the spare sets that are never played. Pure. */
object KeptLookupRules {
    const val DAYS = 3
    /** How many answers are kept at most (the oldest go first). */
    const val MOST = 400

    /** Whether an answer got at [at] (seconds) is still good at [now]. */
    fun fresh(at: Long, now: Long): Boolean = at > 0 && now >= at && now - at < DAYS * 86_400L

    /** Which keys stay, of (key, when got): the fresh ones, the newest [MOST] of them. */
    fun keep(all: List<Pair<String, Long>>, now: Long): Set<String> =
        all.filter { fresh(it.second, now) }.sortedByDescending { it.second }.take(MOST).mapTo(HashSet()) { it.first }
}
