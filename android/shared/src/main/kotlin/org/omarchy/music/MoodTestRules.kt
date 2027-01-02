package org.omarchy.music

/** (9.2.14, the owner's) The latest test of the mood scan, every mood by itself, for everyone to see in the ⓘ of How the
 *  moods get better: the app's own code on songs whose moods were set by hand, each judged by a copy of the scan that
 *  wasn't told its answer. After the next test, [LATEST] is its numbers, each before being what the scan in the app then
 *  scored on the same songs (docs/rebuild/MOOD_EXAMPLES.md, "Built: the new scan" and "The plan once every song has an example"). */
object MoodTestRules {
    /** One mood's score, 0 to 100: songs it missed and songs it wrongly added both bring it down (F). */
    data class Row(val mood: String, val before: Int, val now: Int)

    /** exact: songs with every one of their moods right. asked: all ten once the least sure third was set right by hand. */
    data class Test(val day: String, val songs: Int, val rows: List<Row>, val all: Row, val exact: Row, val asked: Int) {
        /** The best first (the same score: by name). */
        val best get() = rows.sortedWith(compareByDescending<Row> { it.now }.thenBy { it.mood })
    }

    val LATEST = Test("30 December 2026", 1194, listOf(
        Row("Happy", 71, 79), Row("Bittersweet", 33, 62), Row("Energetic", 80, 83), Row("Calm", 71, 73), Row("Groovy", 48, 69),
        Row("Dreamy", 75, 74), Row("Focus", 86, 87), Row("Romantic", 80, 82), Row("Friendship", 76, 76), Row("Sad", 75, 79)),
        all = Row("All ten moods", 70, 76), exact = Row("Every mood of a song right", 38, 47), asked = 89)

    /** "was 33%", or that it's the same. */
    fun was(r: Row) = if (r.before == r.now) "same as before" else "was ${r.before}%"
}
