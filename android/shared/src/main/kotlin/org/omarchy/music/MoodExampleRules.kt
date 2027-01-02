package org.omarchy.music

/** (8.4.4, the owner's) Your mood examples: songs you marked "Mood is right" or "Mood is wrong" (a song's options, one
 *  or many), kept as a setting, a line each, so they go across with Sync (merged line by line) and into backups. Each
 *  line: title, artist, the moods the app gave it, right or wrong, the moods it should have (wrong only), and when. A
 *  song marked again: the newest line counts. (9.0.4) Then its words, its album and its length: two songs of one name by
 *  one artist (Imagine Dragons' two "Clouds") each have their own. Lines from before have no album: they count for every
 *  song of that name, as they always did, until one is marked on its own. They're what the scan is tuned from (they are copied for Claude to read). */
object MoodExampleRules {
    const val PREF = "mood_examples"

    data class Example(val title: String, val artist: String, val had: List<String>, val right: Boolean,
                       val should: List<String> = emptyList(), val at: Long = 0,
                       /** (8.4.31) What its words are about, in a sentence (the AI's reading of them; "" not known): told
                        *  to the AI with the example, so it learns why the song has its moods, not only which. */
                       val words: String = "",
                       /** (9.0.4) The album and the length (seconds) of the copy it was made on; [anyCopy]: neither known. */
                       val album: String = "", val length: Int = 0) {
        /** The song by its name and lead artist alone, whatever its album. */
        val song by lazy(LazyThreadSafetyMode.PUBLICATION) { statsKey(title, artist) }   // (worked out once: it takes a few regexes)
        /** Made before albums were kept (or on a song that says neither its album nor its length): for every song of that name. */
        val anyCopy get() = album.isBlank() && length <= 0
        /** One example per key: the song, told apart by its album when that's known. */
        val key by lazy(LazyThreadSafetyMode.PUBLICATION) { song.let { if (anyCopy) it else it.first to it.second + "\u0001" + albumPart(album) } }
        /** The moods it had that it shouldn't (wrong only). */
        val wrongOnes get() = if (right) emptyList() else had.filter { it !in should }
        /** The moods it should have that it didn't. */
        val missing get() = if (right) emptyList() else should.filter { it !in had }
    }

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').trim()

    fun line(e: Example): String = (listOf(clean(e.title), clean(e.artist), e.had.joinToString(";"), if (e.right) "right" else "wrong",
        e.should.joinToString(";"), e.at.toString()) + (if (!e.anyCopy) listOf(clean(e.words), clean(e.album), e.length.toString())
        else listOfNotNull(clean(e.words).takeIf { it.isNotEmpty() }))).joinToString("\t")

    fun parse(l: String): Example? {
        val f = l.split("\t")
        if (f.size < 4 || f[0].isBlank() || f[3] !in setOf("right", "wrong")) return null
        fun moods(s: String?) = s.orEmpty().split(';').map { it.trim() }.filter { it.isNotEmpty() }
        return Example(f[0], f[1], moods(f[2]), f[3] == "right", moods(f.getOrNull(4)), f.getOrNull(5)?.toLongOrNull() ?: 0,
            f.getOrNull(6).orEmpty().trim(), f.getOrNull(7).orEmpty().trim(), f.getOrNull(8)?.trim()?.toIntOrNull() ?: 0)
    }

    /** (9.0.4) An example made on this very copy of a song. */
    fun of(t: Track, had: List<String>, right: Boolean, should: List<String> = emptyList(), at: Long = 0) =
        Example(t.title, t.artist, had, right, should, at, album = t.album.trim(), length = Math.round(t.duration).toInt())

    /** Two copies on the same album (its editions as one; both with none said counts too). */
    fun sameAlbum(a: String, b: String): Boolean {
        val x = PlaysApart.albumKey(a); val y = PlaysApart.albumKey(b)
        if (x.isEmpty() && y.isEmpty()) return a.trim().equals(b.trim(), ignoreCase = true)   // (albums named only by a sign: "+", "÷")
        return x == y || (x.isNotEmpty() && y.isNotEmpty() && PlaysApart.versionOf(a, listOf(listOf(y))) != null)
    }

    /** The album as a key has it ("-": none). */
    fun albumPart(album: String): String = norm(albumBase(album)).ifEmpty { norm(album) }.ifEmpty { album.trim().lowercase() }.ifEmpty { "-" }   // (a name of only signs as it is: the examples kept have it so)

    /** How far apart (seconds) two copies on different albums may be and still be one recording (a single and its album's). */
    const val SAME_LENGTH = 4.0   // (as MoodBackup: two services, or a phone and a PC, give one song's length a bit apart)

    /** (9.0.4, the owner's: marking one "Clouds" by Imagine Dragons marked the other too) Which example is a song's: the
     *  one made on its album; else the newest of the ones for any copy (from before albums were kept) and the ones made
     *  on another album's copy of the same length (the same recording). Another song of the same name has neither.
     *  examples: a later one goes ahead of one of the same moment. named: what an example's song is called now, when it was
     *  renamed since ([nowNamed]); an example made under the name it has now goes ahead of those. */
    class Lookup(examples: List<Example>, named: (Example) -> Pair<String, String>? = { null }) {
        private val newestFirst = examples.asReversed().sortedByDescending { it.at }
        private val bySong = newestFirst.groupBy { it.song }
        private val byNewName = HashMap<Pair<String, String>, MutableList<Example>>().also { m ->
            for (e in newestFirst) named(e)?.let { m.getOrPut(it) { ArrayList() } += e } }
        val isEmpty get() = bySong.isEmpty()
        fun find(title: String, artist: String, album: String, duration: Double): Example? {
            val k = statsKey(title, artist)
            return fitting(bySong[k], album, duration) ?: fitting(byNewName[k], album, duration)
        }
        private fun fitting(l: List<Example>?, album: String, duration: Double): Example? {
            if (l == null) return null
            return l.firstOrNull { !it.anyCopy && sameAlbum(it.album, album) }
                ?: l.firstOrNull { it.anyCopy || (it.length > 0 && duration > 0 && kotlin.math.abs(it.length - duration) <= SAME_LENGTH) }
        }
        fun find(t: Track): Example? = find(t.title, t.artist, t.album, t.duration)
        /** The moods it gives the song (null: no example, or one that names none). */
        fun moods(t: Track): List<String>? = find(t)?.let { moodsOf(it) }?.ifEmpty { null }
    }

    /** (9.1.2, the owner's: 7 songs were an example on the phone and not yet one on the PC, where their tags were edited)
     *  What an example's song is called now: a song renamed in the Tagger keeps its example, as it keeps its plays
     *  ([FormerNameRules]' notes: songPicks), and so does one whose artist was merged into another (artistPicks). Null
     *  when it's still called what it was. */
    fun nowNamed(songPicks: Map<String, String>, artistPicks: Map<String, String>): (Example) -> Pair<String, String>? = { e ->
        val said = songPicks["${e.song.first}|${e.song.second}"]?.takeIf { it.isNotEmpty() }?.split("\u0000")
        val title = said?.get(0) ?: e.title; val artist = said?.getOrNull(1) ?: e.artist
        val into = if (artistPicks.isEmpty() || artist.isBlank()) null else
            (artistPicks[pairKey(artist)] ?: artistPicks[pairKey(WholeArtists.lead(artist))])?.takeIf { it.isNotEmpty() }
        if (said == null && into == null) null else statsKey(title, into ?: artist).takeIf { it != e.song }
    }

    /** (9.0.4) The examples as they're counted, listed and told to the AI: one for every copy, from before albums were
     *  kept, gives way to a newer one of that song made on an album. It's only left out here, never removed: the other
     *  song of that name still goes by it. */
    fun current(l: List<Example>): List<Example> {
        val newest = HashMap<Pair<String, String>, Long>()
        for (e in l) if (!e.anyCopy) newest.merge(e.song, e.at, ::maxOf)
        return if (newest.isEmpty()) l else l.filter { !it.anyCopy || (newest[it.song] ?: Long.MIN_VALUE) < it.at }
    }

    /** The base app's examples that yours don't already answer: not the same song on the same album, nor one of them
     *  for any copy of it. */
    fun besides(own: List<Example>, base: List<Example>): List<Example> {
        val by = own.groupBy { it.song }
        return base.filter { b -> by[b.song].orEmpty().none { it.key == b.key || it.anyCopy || b.anyCopy } }
    }

    /** The examples in a setting's text: one per song, the newest (the last of the same time), newest first. */
    fun all(text: String): List<Example> {
        val by = LinkedHashMap<Pair<String, String>, Example>()
        for (e in text.lines().mapNotNull { parse(it) }) {
            val had = by[e.key]
            if (had == null || e.at >= had.at) by[e.key] = e
        }
        return by.values.sortedByDescending { it.at }
    }

    /** The text with these examples added (a song already there, on the same album: replaced by the new one; an example
     *  from before albums were kept stays, for the other songs of that name: see [Lookup]). */
    fun add(text: String, new: List<Example>): String {
        val keys = new.map { it.key }.toSet()
        val kept = all(text).filter { it.key !in keys }
        return (new.distinctBy { it.key } + kept).sortedByDescending { it.at }.joinToString("\n") { line(it) }
    }

    /** (8.4.55, the owner's: mood examples made on the phone, then synced) The examples a sync brought: each song's
     *  newest example in after that isn't its newest in before (new, or newer). */
    fun came(before: String, after: String): List<Example> {
        val had = all(before).associateBy { it.key }
        return all(after).filter { had[it.key] != it }
    }

    // ---- (9.1.2, the owner's) your examples given to the other device by themselves, without a Sync ----

    /** Two devices' examples put together: every song's, the newest where both have one (the same moment: mine). */
    fun together(mine: String, theirs: String): String = all(theirs + "\n" + mine).joinToString("\n") { line(it) }

    /** The button: what it does, as this device is the phone or the PC. */
    fun moveLabel(onPhone: Boolean) = if (onPhone) "Move examples from phone to PC" else "Move examples from PC to phone"

    /** What is said when they're across. new: how many the other hadn't, or had an older one of; all: how many it has now. */
    fun moved(new: Int, all: Int, to: String): String {
        val has = "%,d example%s there now".format(all, if (all == 1) "" else "s")
        return if (new == 0) "$to already had all of these mood examples ($has)"
        else "%,d mood example%s moved to %s (%s). They're kept here too".format(new, if (new == 1) "" else "s", to, has)
    }

    fun remove(text: String, key: Pair<String, String>): String = all(text).filter { it.key != key }.joinToString("\n") { line(it) }

    /** (8.4.11, the owner's) The moods an example says a song has: the ones it had when they were right, else the ones it
     *  should have (empty: none said). */
    fun moodsOf(e: Example): List<String> = MoodRules.canonAll(if (e.right) e.had else e.should).filter { it in MoodRules.ALL }

    /** "%d right, %d wrong". */
    fun counts(list: List<Example>): Pair<Int, Int> = list.count { it.right } to list.count { !it.right }

    // ---- (9.2.13, the owner's) how much of it the app had right by itself, before the examples ----

    /** What the app said of the songs before each was marked. right: every mood was; partly: changed, though some of its
     *  moods were; given and kept: the moods it gave, and how many of those were right. */
    data class Score(val all: Int, val right: Int, val partly: Int, val given: Int, val kept: Int) {
        val changed get() = all - right
        val percent get() = percentOf(right, all)
        val moodPercent get() = percentOf(kept, given)
    }

    /** Rounded, but 100 only when it's all of them and 0 only when it's none. */
    fun percentOf(n: Int, all: Int): Int = when {
        all <= 0 || n <= 0 -> 0
        n >= all -> 100
        else -> Math.round(n * 100.0 / all).toInt().coerceIn(1, 99)
    }

    fun score(l: List<Example>): Score {
        var partly = 0; var given = 0; var kept = 0
        for (e in l) {
            val had = MoodRules.canonAll(e.had); val ok = if (e.right) had.size else MoodRules.canonAll(e.should).count { it in had }
            given += had.size; kept += ok
            if (!e.right && ok > 0) partly++
        }
        return Score(l.size, l.count { it.right }, partly, given, kept)
    }

    /** An example as the window says it: what the app said, and what it was changed to. */
    fun verdictLine(e: Example): String = when {
        e.right -> "Right already: " + e.had.joinToString(", ").ifEmpty { "no moods" }
        else -> "The app said " + e.had.joinToString(", ").ifEmpty { "nothing" } + " → " +
            (if (e.should.isEmpty()) "marked wrong" else "changed to " + e.should.joinToString(", "))
    }

    /** A song marked while it has [now] as its moods, [should] being what it's to have. One you changed before has your
     *  moods, not the app's, so what the app first said is kept: marking it right later never counts as the app's own. */
    fun marked(t: Track, before: Example?, now: List<String>, should: List<String>, at: Long): Example {
        val had = before?.takeIf { !it.right && it.should.isNotEmpty() && it.should.toSet() == now.toSet() }?.had ?: now
        return if (had.toSet() == should.toSet()) of(t, had, true, at = at) else of(t, had, false, should, at)
    }

    /** The examples file on the published branch: fetched now and then, so new ones reach everyone without an update. */
    const val LIVE_URL = "https://raw.githubusercontent.com/Radon999/radon-player/radon-player/docs/mood-examples.tsv"

    /** How many examples the AI is shown at most (the wrong ones first: they teach it most). */
    const val AI_MAX = 160

    /** One example as the AI reads it: "better by Cavetown: Sad (not Bittersweet)". */
    fun aiLine(e: Example): String = "- ${e.title} by ${e.artist}: " + when {
        e.right -> e.had.joinToString(", ") + " (right)"
        e.should.isEmpty() -> "not " + e.wrongOnes.joinToString(" or ")
        else -> e.should.joinToString(", ") + (if (e.wrongOnes.isNotEmpty()) " (not " + e.wrongOnes.joinToString(" or ") + ")" else "")
    } + (if (e.words.isNotBlank()) ". Words: " + e.words.trim().take(WORDS_MAX) else "")

    private val COMMON = setOf("the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "with", "about", "is", "are", "it",
        "its", "his", "her", "their", "your", "you", "i", "my", "me", "we", "our", "they", "he", "she", "that", "this", "from",
        "by", "at", "as", "be", "being", "but", "not", "no", "so", "who", "while", "through", "into", "despite", "song",
        "singer", "someone", "one", "own", "still", "even", "after", "before", "over")

    private fun bag(words: String) = words.lowercase().split(Regex("[^a-z']+")).filter { it.length > 2 && it !in COMMON }
        .map { it.removeSuffix("'s").removeSuffix("s") }.toSet()

    /** (8.4.31) How different song c is from the songs already picked for a mood (0 the same … 1 nothing alike): its
     *  words' theme against theirs (the words they share), and a little for another artist. */
    fun variety(c: Example, had: List<Example>): Double {
        if (had.isEmpty()) return 1.0
        val b = bag(c.words)
        val words = if (b.isEmpty()) 0.5 else 1.0 - had.maxOf { h ->
            val o = bag(h.words); if (o.isEmpty()) 0.0 else (b intersect o).size.toDouble() / (b union o).size
        }
        val artist = if (had.any { statsKey("", it.artist) == statsKey("", c.artist) }) 0.0 else 0.2
        return words + artist
    }

    /** (8.4.31, the owner's) Songs most like this one: up to [CLOSE_MAX] examples sent with the song being read (after
     *  the 160 every song gets), so the AI sees how songs like it were labelled. Chosen by what their words are about
     *  first (their "Words:" sentence against this song's lyrics), then by the same artist; never more than
     *  [CLOSE_SAME_ARTIST] by its artist, so one artist's moods don't decide it. Never the song itself. */
    fun closest(title: String, artist: String, lyrics: String, all: List<Example>, max: Int = CLOSE_MAX): List<Example> {
        val me = statsKey(title, artist)
        val lead = statsKey("", artist.split(",")[0]).second
        val words = bag(lyrics)
        fun sameArtist(e: Example) = statsKey("", e.artist.split(",")[0]).second == lead && lead.isNotEmpty()
        val others = all.filter { it.song != me }.distinctBy { it.key }
        val byTheme = others.mapNotNull { e ->
            val b = bag(e.words)
            val shared = (b intersect words).size
            if (b.isEmpty() || shared < 2) null else (shared.toDouble() / b.size).takeIf { it >= 0.3 }?.let { e to it }
        }.sortedWith(compareByDescending<Pair<Example, Double>> { it.second }.thenByDescending { it.first.at }).map { it.first }
        val out = ArrayList<Example>()
        var mine = 0
        for (e in byTheme + others.filter { sameArtist(it) }.sortedByDescending { it.at }) {
            if (out.size >= max) break
            if (e in out) continue
            if (sameArtist(e)) { if (mine >= CLOSE_SAME_ARTIST) continue; mine++ }
            out += e
        }
        return out
    }

    const val CLOSE_MAX = 5
    const val CLOSE_SAME_ARTIST = 2

    /** What the AI is told of [closest] ("" none). */
    fun closeText(l: List<Example>): String = if (l.isEmpty()) "" else
        "\n\nSongs most like this one, from the listener's examples (similar in theme or by the same artist, NOT necessarily " +
            "in mood: judge this song by its own words):\n" + l.joinToString("\n") { aiLine(it) }

    /** (8.4.31) The moods an example teaches about: the ones it has (right), should have (wrong), or, wrong with none
     *  given, the ones it shouldn't have. */
    fun moodsTaught(e: Example): List<String> = when {
        e.right -> e.had
        e.should.isNotEmpty() -> e.should
        else -> e.wrongOnes
    }.filter { it.isNotBlank() }

    /** (8.4.31) How much of an example's words line the AI is told (characters). */
    const val WORDS_MAX = 160

    /** (8.4.31) Examples given what their words are about where they have none yet: words(e) gives it ("" none). */
    fun withWords(l: List<Example>, words: (Example) -> String): List<Example> =
        l.map { if (it.words.isNotBlank()) it else runCatching { words(it) }.getOrDefault("").let { w -> if (w.isBlank()) it else it.copy(words = w.trim()) } }

    /** What the AI is told of the examples, at most [AI_MAX]: (8.4.31, the owner's) the same share for every mood (16
     *  songs each with 10 moods), and within a mood songs whose words are about different things, so the newest ones being all one mood never leaves the
     *  AI without the others. Each mood's own are yours first (they win over the shipped ones for the same song), then
     *  the shipped ones, the newest first, wrong and right ones in turn. A song with two moods counts for both, once.
     *  Empty: none. */
    fun forAi(own: List<Example>, shipped: List<Example>): String {
        @Suppress("NAME_SHADOWING") val own = current(own)
        val theirs = besides(own, shipped)
        val all = own + theirs
        if (all.isEmpty()) return ""
        fun turns(l: List<Example>): List<Example> {
            val w = l.filter { !it.right }.sortedByDescending { it.at }; val r = l.filter { it.right }.sortedByDescending { it.at }
            return (0 until maxOf(w.size, r.size)).flatMap { listOfNotNull(w.getOrNull(it), r.getOrNull(it)) }
        }
        val queues = all.flatMap { moodsTaught(it) }.distinct().sorted().associateWith { m ->
            ArrayDeque(turns(own.filter { m in moodsTaught(it) }) + turns(theirs.filter { m in moodsTaught(it) }))
        }
        // (8.4.31, the owner's) the same share for every mood: 160 / 10 moods = 16 songs picked for each (a mood with
        // fewer gives its places to the others), taken in turn; within a mood, each next song is the one whose words are
        // the least like those of the songs picked for it already (and by another artist), the newest first among equals
        val picked = LinkedHashMap<Any, Example>()
        val forMood = HashMap<String, MutableList<Example>>()
        val share = AI_MAX / maxOf(1, queues.size)
        fun next(m: String): Boolean {
            val q = queues.getValue(m)
            q.removeAll { it.key in picked }
            if (q.isEmpty()) return false
            val had = forMood.getOrPut(m) { mutableListOf() }
            val e = q.withIndex().maxBy { (i, c) -> variety(c, had) - i * 0.001 }.value
            q.remove(e); picked[e.key] = e; had += e
            return true
        }
        for (round in 0 until share) for (m in queues.keys) if (picked.size < AI_MAX) next(m)
        while (picked.size < AI_MAX && queues.keys.any { next(it) && picked.size < AI_MAX }) { }
        return "\n\nSongs the listener checked by ear (the moods each truly has; Calm, Energetic and Groovy come from the " +
            "sound, the others mostly from the words; \"Words:\" says what a song's words are about). Judge other songs the same way:\n" + picked.values.joinToString("\n") { aiLine(it) }
    }

    /** The shipped examples: the newer of the app's own copy and the one fetched (by how many lines: the file only grows). */
    fun shipped(fetched: String): List<Example> {
        val mine = all(MoodExamplesShipped.TEXT)
        val got = all(fetched)
        return if (got.size >= mine.size) got else mine
    }

    /** (8.4.4, the owner's) Your examples that are in the base app now: the same song marked at the very same moment
     *  (the owner's own, sent in and put in the app's file as they were). They count as the base app's, not yours. */
    fun inBase(own: List<Example>, base: List<Example>): Set<Pair<String, String>> {
        // (the same moment, and the same album unless one of the two doesn't say it)
        val b = base.filter { it.at > 0 }.groupBy { it.song to it.at }
        return own.filter { o -> b[o.song to o.at].orEmpty().any { it.key == o.key || it.anyCopy || o.anyCopy } }.map { it.key }.toSet()
    }

    /** Your examples without the ones in the base app now. */
    fun yours(own: List<Example>, base: List<Example>): List<Example> = inBase(own, base).let { gone -> own.filter { it.key !in gone } }

    /** (8.4.4, the owner's) Your examples the creator moved to the base app by hand ("For the creator", with the
     *  creator's password): a line each, as [line]; synced line by line. They count as the base app's on this device. */
    const val MOVED = "mood_examples_moved"

    /** The fingerprint (SHA-256) of the creator's password: the password itself isn't in the app. */
    private const val CREATOR = "0e0699a946ee70de7771f88a8e08492a1aed5afe9df082af6bdadad974cea8de"

    fun isCreator(password: String): Boolean = runCatching {
        java.security.MessageDigest.getInstance("SHA-256").digest(password.trim().toByteArray()).joinToString("") { "%02x".format(it) } == CREATOR
    }.getOrDefault(false)

    /** The base app's examples as this device counts them: the shipped ones, and the ones the creator moved there. */
    fun baseWith(shipped: List<Example>, movedText: String): List<Example> {
        // (the same song can be in both, marked at different moments: both count, so a moved one always leaves yours)
        val moved = all(movedText); val have = inBase(moved, shipped)
        return shipped + moved.filter { it.key !in have }
    }
}
