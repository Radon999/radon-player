package org.omarchy.music

/** (9.2.14, the owner's) The latest test of the mood scan, for everyone to see in the ⓘ of How the moods get better: the
 *  app's own code on the base app's mood examples only, each song judged by a copy of the scan that wasn't told its moods.
 *  Every number comes from the songs themselves, in mood-test.tsv: a line each, its title, artist, album, its right moods
 *  (the example's), what the scan said, and what the scan from before the examples said of it. After the next test that
 *  file, [DAY] and [ASKED] are its own (docs/rebuild/MOOD_EXAMPLES.md, "The plan once every song has an example"). */
object MoodTestRules {
    const val DAY = "30 December 2026"
    /** The average of all ten moods (%) once the third of the songs the scan was least sure of were set right by hand. */
    const val ASKED = 89
    /** The groups the songs were tested in, each by a copy that learnt only from the others. */
    const val GROUPS = 4

    data class Song(val title: String, val artist: String, val album: String, val right: Set<String>, val said: Set<String>, val before: Set<String>) {
        val allRight get() = said == right
        val noneRight get() = said.none { it in right }
    }

    /** How one mood went: songs that have it, times the scan said it, and how many of those were right. */
    data class Tally(val have: Int, val said: Int, val hit: Int) {
        /** 0 to 100: songs missed and songs wrongly given it both bring it down (F). */
        val score: Double get() = if (have + said == 0) 0.0 else 200.0 * hit / (have + said)
    }

    data class Mood(val mood: String, val now: Tally, val before: Tally)

    /** [score] and [scoreBefore]: all ten moods' average. exact: songs with every mood right. */
    class Results(val songs: List<Song>) {
        private fun tally(mood: String, of: (Song) -> Set<String>) =
            Tally(songs.count { mood in it.right }, songs.count { mood in of(it) }, songs.count { mood in it.right && mood in of(it) })
        /** The best first. */
        val moods = MoodRules.ALL.map { m -> Mood(m, tally(m) { it.said }, tally(m) { it.before }) }.sortedByDescending { it.now.score }
        val score = if (songs.isEmpty()) 0.0 else moods.map { it.now.score }.average()
        val scoreBefore = if (songs.isEmpty()) 0.0 else moods.map { it.before.score }.average()
        val exact = songs.count { it.allRight }
        val exactBefore = songs.count { it.before == it.right }
        val none = songs.count { it.noneRight }
        val some get() = songs.size - exact - none
    }

    fun parse(text: String): List<Song> = text.lines().mapNotNull { l ->
        fun moods(s: String) = s.split(';').filter { it.isNotEmpty() }.toSet()
        l.split('\t').takeIf { it.size == 6 && it[0].isNotBlank() }?.let { Song(it[0], it[1], it[2], moods(it[3]), moods(it[4]), moods(it[5])) }
    }

    val latest: Results by lazy {
        Results(runCatching { parse(MoodTestRules::class.java.getResourceAsStream("/mood-test.tsv")!!.use { it.readBytes().decodeToString() }) }.getOrDefault(emptyList()))
    }

    fun whole(score: Double) = Math.round(score).toInt()

    /** "was 33%", or that it's the same. */
    fun was(before: Int, now: Int) = if (before == now) "same as before" else "was $before%"

    /** "Found 231 of the 287 Happy songs (80%). Said Happy 301 times, right 231 (77%)." */
    fun line(m: Mood): String = m.now.run {
        "Found %,d of the %,d %s songs (%d%%). Said %s %,d times, right %,d (%d%%).".format(hit, have, m.mood, MoodExampleRules.percentOf(hit, have),
            m.mood, said, hit, MoodExampleRules.percentOf(hit, said))
    }

    private fun named(s: Set<String>) = MoodRules.ALL.filter { it in s }.joinToString(", ").ifEmpty { "no moods" }

    fun line(s: Song): String = if (s.allRight) "All right: " + named(s.said) else "The scan said ${named(s.said)}. The right moods: ${named(s.right)}"
}
