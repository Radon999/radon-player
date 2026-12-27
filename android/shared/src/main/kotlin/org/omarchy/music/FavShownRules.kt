package org.omarchy.music

/** Show (the menu beside Sort on every list of songs): every song, or only one kind of them. Each kind is a fact
 *  about a song and whether it's wanted true or false: a favorite or not, on this device or streamed, played or
 *  never, with lyrics or without, lossless or not, with a mood or without, added lately, tagged or edited lately, not played in a year, often
 *  skipped, one of several with its name and artist, in no playlist, missing tags, a mood example or not, or of one decade ("decade:1990": the fact is the key itself). */
object FavShownRules {
    const val ALL = "all"
    const val FAV = "fav"
    const val NOT = "not"
    const val HERE = "here"
    const val STREAM = "stream"
    const val PLAYED = "played"
    const val UNPLAYED = "unplayed"
    const val LYRICS = "lyrics"
    const val NO_LYRICS = "nolyrics"
    const val LOSSLESS = "lossless"
    const val LOSSY = "lossy"
    const val MOOD = "mood"
    const val NO_MOOD = "nomood"
    const val SOUND_ONLY = "soundonly"
    const val FEEL_ONLY = "feelonly"
    const val EXAMPLE = "example"
    const val NO_EXAMPLE = "noexample"
    const val RECENT = "recent"
    const val EDITED = "edited"
    const val STALE = "stale"
    const val SKIPPED = "skipped"
    const val SAME_NAME = "samename"
    const val NO_PLAYLIST = "noplaylist"
    const val UNTAGGED = "untagged"
    /** (9.0.5, the owner's) In a playlist of yours only: the songs in your music that aren't in it, in place of its own. */
    const val OUTSIDE = "outside"
    /** (9.0.5, the owner's) On lists of artists only: the ones whose plays and songs are under more than one artist. */
    const val SEVERAL = "several"
    /** "Added in the last 30 days". */
    const val RECENT_DAYS = 30

    /** One choice: its key, the menu's words, the fact it goes by with the answer wanted, and what an empty list says. */
    class Kind(val key: String, val name: String, val fact: String, val want: Boolean, val none: String, val group: String = "")

    val KINDS = listOf(
        // (9.1.2, the owner's: first, and in these words; "On this device only", further down, wasn't seen for what it is)
        Kind(HERE, "Downloaded only (every file on this device)", "here", true, "None of these is a file on this device"),
        Kind(STREAM, "Streaming only (not on this device)", "here", false, "Every song here is a file on this device"),
        Kind(FAV, "Favorites only", "fav", true, "No favorites here"),
        Kind(NOT, "Non-favorites only", "fav", false, "Every song here is a favorite"),
        Kind(PLAYED, "Played only", "played", true, "You haven't played any of these"),
        Kind(UNPLAYED, "Never played only", "played", false, "You've played every song here"),
        Kind(LYRICS, "With lyrics only", "lyrics", true, "No song here has lyrics the app knows of"),
        Kind(NO_LYRICS, "Without lyrics only", "lyrics", false, "Every song here has lyrics"),
        Kind(LOSSLESS, "Lossless only", "lossless", true, "No lossless files here"),
        Kind(LOSSY, "Not lossless only", "lossless", false, "Every song here is lossless"),
        Kind(MOOD, "With a mood only", "mood", true, "No song here has a mood yet"),
        Kind(NO_MOOD, "No mood yet only", "mood", false, "Every song here has a mood"),
        // (8.4.56, the owner's) songs whose moods are all of the sound, or all of the feeling: most songs have both,
        // so these few are worth a second look
        Kind(SOUND_ONLY, "Only sound moods (Energetic, Calm, Dreamy, Groovy)", "soundonly", true,
            "No song here has only sound moods: each has a feeling mood too"),
        Kind(FEEL_ONLY, "Only feeling moods (Happy, Bittersweet, Focus, Romantic, Friendship, Sad)", "feelonly", true,
            "No song here has only feeling moods: each has a sound mood too"),
        // (8.4.11, the owner's) the songs whose moods you've set or marked (a mood example: the face on its row), or not yet
        Kind(EXAMPLE, "Mood examples only", "example", true, "No song here is a mood example yet"),
        Kind(NO_EXAMPLE, "Not a mood example yet", "example", false, "Every song here is a mood example"),
        Kind(RECENT, "Added in the last $RECENT_DAYS days", "recent", true, "Nothing here was added in the last $RECENT_DAYS days"),
        // (9.1.1, the owner's) the songs whose files you changed: tags, cover, lyrics, a cut
        Kind(EDITED, "Tagged or edited in the last $RECENT_DAYS days", "edited", true, "You haven't changed any of these songs' files in the last $RECENT_DAYS days"),
        Kind(STALE, "Not played in the last year", "stale", true, "You've played every song here in the last year"),
        Kind(SKIPPED, "Often skipped", "skipped", true, "No song here that you often skip"),
        // (9.1.4, the owner's: songs of one name were taken for one song once, and are missing from playlists)
        Kind(SAME_NAME, "Same name and artist (more than one song)", "samename", true, "No two songs here have the same name and artist"),
        Kind(NO_PLAYLIST, "Not in any playlist", "listed", false, "Every song here is in a playlist of yours"),
        Kind(UNTAGGED, "Missing tags", "untagged", true, "No song here is missing its title, artist or album"),
    )
    /** The moods that describe how a song sounds, and those that describe what it feels like. */
    val SOUND_MOODS = setOf("Energetic", "Calm", "Dreamy", "Groovy")
    val FEEL_MOODS = setOf("Happy", "Bittersweet", "Focus", "Romantic", "Friendship", "Sad")
    /** Whether a song's [moods] are all sound moods (none: false). */
    fun soundOnly(moods: Collection<String>): Boolean = moods.isNotEmpty() && moods.all { it in SOUND_MOODS }
    /** Whether a song's [moods] are all feeling moods (none: false). */
    fun feelOnly(moods: Collection<String>): Boolean = moods.isNotEmpty() && moods.all { it in FEEL_MOODS }
    /** The decades the menu offers (By decade ›), the newest first. */
    val DECADES = (2020 downTo 1950 step 10).toList()
    /** A decade's key: "decade:1990". */
    fun decade(start: Int) = "decade:$start"
    private fun decadeOf(mode: String): Int? = mode.removePrefix("decade:").takeIf { it != mode }?.toIntOrNull()
    /** Whether a song of [year] (0: not known) is of the decade starting at [start] (1950: that decade and all before). */
    fun inDecade(year: Int, start: Int): Boolean = year > 0 && (year / 10 * 10 == start || (start == DECADES.last() && year < start))
    /** The year in a file's date tag ("1997", "1997-05-12", "12/05/1997"); 0 when it has none. */
    fun yearOf(date: String?): Int = Regex("(?<!\\d)(1[5-9]\\d\\d|20\\d\\d)(?!\\d)").find(date.orEmpty())?.value?.toIntOrNull() ?: 0
    /** A song's name and main artist, as Same name and artist compares them: capitals, punctuation, "(feat. …)" and
     *  "(Remastered)" don't count, "(Live)" or "(Remix)" do; its album isn't looked at. null: it has no name or no artist. */
    fun nameKey(title: String, artist: String): String? {
        if (title.isBlank() || title == "Unknown" || noArtistNamed(artist)) return null
        // (letters of other scripts are left out of the tidied name: put beside it, or every Japanese title would be one)
        fun other(s: String) = s.lowercase().filter { it.isLetter() && it.code > 0x24F }
        val (t, a) = statsKey(title, artist)
        val name = (t + other(title)).ifEmpty { title.trim().lowercase() }
        return name + "|" + (a + other(WholeArtists.lead(artist))).ifEmpty { artist.trim().lowercase() }
    }
    /** The names ([nameKey]) that more than one song of [songs] has. */
    fun sharedNames(songs: List<Track>): Set<String> = songs.distinctBy { it.id }.mapNotNull { nameKey(it.title, it.artist) }
        .groupingBy { it }.eachCount().filterValues { it > 1 }.keys

    /** Often skipped: skipped at least [SKIPS] times, and more often than heard to the end. */
    const val SKIPS = 3
    fun oftenSkipped(skips: Int, full: Int): Boolean = skips >= SKIPS && skips > full
    /** Missing tags: no title, no artist or no album (as the app shows a song with none: "Unknown", "Unknown artist"). */
    fun untagged(title: String, artist: String, album: String): Boolean =
        title.isBlank() || title == "Unknown" || artist.isBlank() || artist == "Unknown artist" || album.isBlank()
    /** Not played in the last year: never, or last more than 365 days before [now] (seconds). */
    fun stale(last: Long, now: Long): Boolean = last <= 0 || now - last > 365L * 86_400
    val MODES = listOf(ALL) + KINDS.map { it.key }
    private fun kind(mode: String): Kind? = KINDS.firstOrNull { it.key == mode } ?: decadeOf(mode)?.takeIf { it in DECADES }?.let { d ->
        val name = if (d == DECADES.last()) "${d}s and before" else "${d}s"
        Kind(mode, "$name only", mode, true, "No song here is from the $name (a song with no year in its file isn't counted)") }

    private val OUT = Kind(OUTSIDE, "In my music, not in this playlist", OUTSIDE, true, "Every song in your music is in this playlist")

    private val SEV = Kind(SEVERAL, "Several artists only", SEVERAL, true, "No artist here has songs tagged with several artists")

    /** Whether an artist is under several names: their own is of several ("Cavetown, beabadoobee"), or the songs of
     *  yours they are on are (credits: each one's artist), or say theirs in more than one way. */
    fun several(name: String, credits: List<String>): Boolean = creditsSeveral(name) || credits.any { creditsSeveral(it) } ||
        credits.map { it.trim() }.filter { it.isNotEmpty() }.distinct().size > 1

    // ---- lists of artists, albums, genres, folders, moods and playlists ----
    /** The kinds a whole one has to be: an album never played has no song that was. Every other kind asks for one such
     *  song at least (an album with a song that has no lyrics is one to look at). */
    private val WHOLE = setOf(NOT, STREAM, UNPLAYED, LOSSY, STALE)

    /** Whether one of these is shown: by its songs' facts, an artist by [several] too. One with no song of yours
     *  (an artist only your play history knows) is only of the streamed. */
    fun <T> group(mode: String, name: String, songs: List<T>, artist: (T) -> String, fact: (String, T) -> Boolean): Boolean {
        if (mode == SEVERAL) return several(name, songs.map(artist))
        val k = kind(mode) ?: return true
        if (songs.isEmpty()) return mode == STREAM
        return if (mode in WHOLE) songs.all { fact(k.fact, it) == k.want } else songs.any { fact(k.fact, it) == k.want }
    }

    /** Whether one song is shown. */
    fun <T> fits(mode: String, song: T, fact: (String, T) -> Boolean): Boolean = kind(mode)?.let { fact(it.fact, song) == it.want } ?: true

    /** The line under the buttons while such a list is narrowed: what is left in it (noun: "artists", "albums"…). */
    fun says(mode: String, noun: String): String = when {
        mode == SEVERAL -> "Only the artists with a song of yours tagged with more than one artist, or with their name written more than one way. Their plays " +
            "are split between those names: give the songs the one main artist (hold the artist › Options… › Tagger…) and they count together."
        noun == "songs" || kind(mode) == null -> ""
        mode in WHOLE -> "Only $noun where every song fits “${name(mode)}”"
        else -> "Only $noun with at least one song that fits “${name(mode)}”"
    }

    /** The menu's words for each. */
    fun name(mode: String): String = if (mode == OUTSIDE) OUT.name else if (mode == SEVERAL) SEV.name else kind(mode)?.name ?: "All songs"
    /** The button's words: what is shown now. */
    fun chip(mode: String): String = when (mode) {
        HERE -> "Show: Downloaded only ▾"; STREAM -> "Show: Streaming only ▾"; FAV -> "★ Favorites only ▾"; NOT -> "☆ Non-favorites only ▾"; OUTSIDE -> "Show: ${OUT.name} ▾"; SEVERAL -> "Show: ${SEV.name} ▾"
        else -> kind(mode)?.let { "Show: ${it.name} ▾" } ?: "Show: All ▾"
    }
    /** What an empty list says while it's narrowed ("" when it isn't). */
    fun none(mode: String): String = if (mode == OUTSIDE) OUT.none else if (mode == SEVERAL) SEV.none else kind(mode)?.none.orEmpty()

    /** Whether a song added at [added] (seconds; 0: not known) came in the last [RECENT_DAYS] days before [now]. */
    fun recent(added: Double, now: Double): Boolean = added > 0 && now - added < RECENT_DAYS * 86_400.0

    /** The songs to show, in the order they came: all of them (the very list, untouched), or only the kind picked.
     *  [fact]: whether a fact ("fav", "here", "played", "lyrics", "lossless", "mood", "recent") is true of a song. */
    fun <T> only(list: List<T>, mode: String, fact: (String, T) -> Boolean): List<T> {
        val k = kind(mode) ?: return list
        return list.filter { fact(k.fact, it) == k.want }
    }

    /** (9.0.5) The songs of your music that aren't in a playlist, each once: by the song, so the same one from another
     *  service or on another edition is in it, and the other of two different songs of one name isn't. */
    fun outside(mine: List<Track>, playlist: List<Track>): List<Track> {
        val ids = playlist.mapTo(HashSet()) { it.id }
        val inIt = StreamLibraryRules.Songs(playlist)
        return StreamLibraryRules.once(mine.filter { it.title.isNotBlank() && it.id !in ids && it !in inIt })
    }
}
