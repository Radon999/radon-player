package org.omarchy.music

/** (9.2.6) Your artists' names, for what's said by voice: the phone's listener is told them ahead, its other guesses are
 *  looked through for them, and a name it got a little wrong ("Hopes") is taken for the one of yours it sounds like
 *  ([ArtistHearing]). Those of your songs, on the device and in your library, with how much you play them. */
object HeardNames {
    @Volatile private var made: Pair<Int, List<ArtistHearing.Artist>>? = null

    /** What's known so far, at once (empty: not made yet). The ones you play most first. */
    val known: List<ArtistHearing.Artist> get() = made?.second.orEmpty()

    /** Made in the background, for the listening that's about to begin. */
    fun prepare() { if (made?.first != Music.songsVersion) Music.bg({ all() }) }

    /** (blocking) */
    fun all(): List<ArtistHearing.Artist> {
        val v = Music.songsVersion
        made?.takeIf { it.first == v }?.let { return it.second }
        val songs = (runCatching { Music.mySongs() }.getOrDefault(emptyList()) + runCatching { StreamLibrary.songs() }.getOrDefault(emptyList())).distinctBy { it.id }
        val taste = runCatching { TasteService.get() }.getOrNull()
        val plays = LinkedHashMap<String, Int>()
        for (t in songs) {
            val p = 1 + (taste?.let { runCatching { it.playsOf(t) }.getOrDefault(0) } ?: 0)
            for (a in splitArtists(t.artist)) if (a.isNotBlank()) plays[a.trim()] = (plays[a.trim()] ?: 0) + p
        }
        return plays.map { ArtistHearing.Artist(it.key, it.value) }.sortedByDescending { it.plays }.also { made = v to it }
    }

    /** (blocking) What was asked for by voice ("hopes", or a set's kind with an artist in it, "topby:5:hopes"), with an
     *  artist's name that was heard a little wrong put right; as it was when it's anything else: a mood, years, a genre,
     *  one of yours already, or nothing that sounds like one of them. */
    fun right(asked: String): String {
        val kind = Regex("^(?:mostplayedby|loopsby|topby):").containsMatchIn(asked)
        val said = if (kind) asked.substringAfterLast(':') else DjCommandRules.askedName(asked.trim())
        if (!kind && (Moods.fromWords(said) != null || DecadeAsk.of(said) != null || said.lowercase().split(' ').any { it in Dj.WORDS })) return asked
        val m = ArtistHearing.meant(said, all()) ?: return asked
        if (!kind && runCatching { Music.mySongs() }.getOrDefault(emptyList()).any { genreFits(Music.genreOf(it), said) }) return asked
        PlaybackCore.step("hands-free: \"${said.take(40)}\" taken for ${m.name}, of yours")
        SoundLog.note("heard \"${said.take(40)}\", taken for ${m.name}")
        return if (kind) asked.substringBeforeLast(':') + ":" + m.name else m.name
    }
}
