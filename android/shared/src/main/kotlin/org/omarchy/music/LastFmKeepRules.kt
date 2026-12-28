package org.omarchy.music

/** (9.1.9, the owner's: "can the app save data from last.fm? That way it's only missing new data and will search again
 *  when internet is available") When what was got from Last.fm before stands in for asking it, and when it's asked again.
 *  Pure. */
object LastFmKeepRules {
    /** How long Last.fm is taken to be out of reach after it couldn't be reached (seconds): then it's asked again. Any
     *  answer in between ends it at once. */
    const val AWAY = 120L

    /** Whether Last.fm is out of reach: it couldn't be reached at [failed], less than [AWAY] ago and with no answer since. */
    fun away(failed: Long, answered: Long, now: Long): Boolean = failed > 0 && failed > answered && now - failed in 0 until AWAY

    /** How long an answer got at [at] is used without asking again (seconds): a month; one with nothing in it, a day (it
     *  may have been a failure taken for an answer, as before 9.1.9). */
    fun fresh(at: Long, now: Long, empty: Boolean): Boolean = at > 0 && now - at < (if (empty) 86_400L else 30 * 86_400L)

    /** The year a kept year's file is of ("me-2024.json"), or null: another account's, or something else's. */
    fun yearOf(file: String, account: String): Int? =
        file.takeIf { it.startsWith("$account-") && it.endsWith(".json") }?.removePrefix("$account-")?.removeSuffix(".json")?.takeIf { it.length == 4 }?.toIntOrNull()
}
