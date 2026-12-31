package org.omarchy.music

import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer

private typealias Taste = TasteService.Taste
private typealias Facts = TasteService.Facts

/** The DJ, like Spotify's, as on the desktop: sets of a few songs, each begun with a line from the DJ,
 *  made from your listening: what you've had on repeat, what you play at this time of day, your
 *  favourites, throwbacks to a year you played something to death, songs you loved and haven't heard
 *  in months, and new ones like yours (Tidal's and YouTube Music's radios). Skips don't keep a song out
 *  (you may just not be in the mood for it): they're only counted, for the DJ to tell you about. Your history is every play Most played counts: Last.fm's scrobbles, your Spotify
 *  and Apple Music imports, and the plays here. "Switch it up" starts another kind of set, and you can
 *  ask for one: an artist, a genre, a decade or a vibe. Building a set
 *  blocks (run it in [Music.bg]); [Music] plays them. */
object Dj {
    const val SET = 6   // songs in a set
    /** The most words in one break (a set's line with its hello and its fact), as said out loud: about 15 seconds. */
    const val MOST_WORDS = ScriptRules.MOST_WORDS
    /** The mood sets: one for each of these (moods alike share one), "mood:" and its moods joined by "+"
     *  ("mood:Happy"). Songs of any of its moods; the DJ says which ("let's switch it up: some happy songs"). */
    // (Happy, Chill and Calm were one set, and Sad and Dark another, from 3.2 until the rebuild: a chill song isn't
    // always a happy one, nor a dark one sad, so each is its own set again. Only the high-energy three stay together.)
    // (8.4: Party and Hype are Energetic now, so the high-energy set is Energetic's)
    // (8.4: Chill is Calm, and Dark and Intense are Sad, now too)
    val MOOD_GROUPS = listOf(listOf("Energetic"), listOf("Happy"), listOf("Calm"), listOf("Groovy"), listOf("Dreamy"),
        listOf("Focus"), listOf("Romantic"), listOf("Friendship"), listOf("Sad"), listOf("Bittersweet"))
    val MOOD_KINDS: List<String> get() = MOOD_GROUPS.map { "mood:" + it.joinToString("+") }
    /** A mood set's name: "Energetic, Party & Hype". */
    private fun groupName(g: List<String>) = if (g.size == 1) g[0] else g.dropLast(1).joinToString(", ") + " & " + g.last()
    val ORDER: List<String> get() = listOf("repeat", "fresh", "hour", "throwback", "discover", "spotlight", "deep", "rediscover", "yearago",
        "mostplayed", "album", "genre", "decade", "like", "neverskip", "streak", "onehit", "second", "unreleased", "voiceasked",
        "loops", "loopsmonth", "loopsthen", "likeloops",
        "journey", "nightdrive", "samemood", "opposite", "tempo", "about", "moodyearago").filter { moodSetsOn || it !in MOOD_BASED } +
        (if (moodSetsOn) MOOD_KINDS else emptyList())
    /** (8.4.5, the owner's) Mood sets on (the DJ tab's switch; on at first): moods are in beta, so they can be left out
     *  of the DJ: its mood sets, the sets made from a song's mood, its mood turns ("a change?"),
     *  and everything it says about a song's mood or yours ([MoodTalkRules]). */
    const val MOOD_SETS_KEY = "dj_mood_sets"
    val moodSetsOn: Boolean get() = Prefs.on(MOOD_SETS_KEY, true)
    /** (8.4.42, the owner's: "a toggleable switch in the DJ tab… to disable the DJ telling you what a song is about…
     *  sometimes I just want the music to play") What songs are about (the DJ tab's switch; on at first): off, the DJ
     *  doesn't tell you what a song is about between songs. (Asked by voice, "what's this song about", it still says.) */
    const val SONG_ABOUT_KEY = "dj_song_about"
    val songAboutOn: Boolean get() = Prefs.on(SONG_ABOUT_KEY, true)
    /** The sets that go by moods (left out with the mood sets). */
    private val MOOD_BASED = setOf("samemood", "opposite", "moodyearago", "journey")
    /** The kinds made for songs you picked (a playlist, a folder, an album), from only those songs. */
    private val FROM_KINDS = listOf("mostplayed", "unplayed", "hour", "artist", "throwback", "mix")
    /** The kinds that bring songs new to you (not from what the DJ plays from). */
    private val NEW_KINDS = setOf("fresh", "like", "discover", "deep", "likeloops")
    /** Playing from songs you picked: every kind of set there is, of only those songs (the ones made for them, then
     *  every kind playing from everything has, kept to them), but for the kinds of new songs. */
    val FROM_ORDER: List<String> get() = FROM_KINDS + ORDER.filter { it !in FROM_KINDS && it !in NEW_KINDS }
    // …and with new songs too: the kinds of new ones like them too.
    val FROM_NEW_ORDER: List<String> get() = FROM_KINDS + ORDER.filter { it !in FROM_KINDS }
    /** A kind of set's name, as the DJ screen and the queue show it ("Happy songs" for a mood's set), or null. */
    fun kindName(k: String?): String? = if (k == null) null else if (k.startsWith("mood:")) groupName(k.removePrefix("mood:").split("+")) + " songs"
        else KINDS[k] ?: DjSetRules.named(k)
    @Volatile var withNew = true   // with a scope: new songs like those too
    /** Which songs a set may have, as the queue will take them (DjDirector: with new music off, only yours); all, until
     *  it's set (the tests' songs). */
    @Volatile var playable: (Track) -> Boolean = { true }
    val KINDS = mapOf("repeat" to "On repeat", "fresh" to "New for you", "throwback" to "Throwback", "deep" to "Deep cuts",
        "genre" to "Your genre", "like" to "More like this", "ask" to "You asked", "loved" to "Most played", "mostplayed" to "Most played",
        "unplayed" to "Not played yet", "artist" to "One artist", "mix" to "Mix", "hour" to "This time of day",
        "rediscover" to "Rediscover", "favorites" to "Your favourites", "discover" to "Artists for you", "mood" to "Your mood",
        "moodmix" to "Mood mix", "spotlight" to "Artist spotlight", "album" to "Album moment", "yearago" to "On this day",
        "decade" to "Decade trip", "onehit" to "One-hit wonders", "neverskip" to "Not skipped this month", "second" to "Second chances",
        "unreleased" to "Unreleased corner", "streak" to "Streaks", "loops" to "Can't let go", "loopsmonth" to "This month's obsessions",
        "loopsthen" to "Old obsessions", "likeloops" to "Like your repeats", "voiceasked" to "Searched & asked for",
        // (8.4, the owner's)
        "journey" to "Mood journey", "nightdrive" to "Night drive", "samemood" to "Same mood, new artist", "opposite" to "Opposite day",
        "tempo" to "Tempo matched", "about" to "Songs about", "moodyearago" to "Your mood a year ago")
    /** Words in a request and the Last.fm tags they mean. */
    val WORDS = mapOf(
        "chill" to listOf("chill", "chillout"), "chilled" to listOf("chill", "chillout"), "relax" to listOf("chill", "relaxing"),
        "relaxing" to listOf("relaxing", "chill"), "calm" to listOf("calm", "chill"), "study" to listOf("study", "chill"),
        "studying" to listOf("study", "chill"), "focus" to listOf("focus", "instrumental"), "work" to listOf("focus", "chill"),
        "sleep" to listOf("sleep", "ambient"), "lofi" to listOf("lo-fi"), "sad" to listOf("sad", "melancholic"),
        "happy" to listOf("happy", "feel good"), "upbeat" to listOf("upbeat", "happy"), "hype" to listOf("energetic", "hype"),
        "energy" to listOf("energetic"), "workout" to listOf("workout", "energetic"), "gym" to listOf("workout", "energetic"),
        "running" to listOf("running", "workout"), "party" to listOf("party", "dance"), "dance" to listOf("dance"),
        "love" to listOf("love", "romantic"), "romantic" to listOf("romantic", "love"), "angry" to listOf("aggressive"),
        "rainy" to listOf("rainy day", "chill"), "summer" to listOf("summer"), "driving" to listOf("driving"),
        "drive" to listOf("driving"), "night" to listOf("night", "late night"), "morning" to listOf("morning"),
    )
    /** Tags that say nothing about how a song sounds. */
    private val JUNK_TAGS = setOf("seen live", "favorites", "favourites", "favorite", "favourite", "albums i own", "under 2000 listeners",
        "spotify", "youtube", "male vocalists", "female vocalists", "american", "british", "usa", "uk")
    private val FILLER = setOf("play", "some", "something", "songs", "song", "music", "me", "for", "a", "the", "please", "mix", "of",
        "like", "more", "vibes", "vibe", "tunes", "stuff", "give", "i", "want", "to", "listen", "put", "on", "and")
    private val WORD = Regex("[\\p{L}\\p{N}_'-]+")
    private val DECADE = Regex("(19|20)?\\d0s")

    /** The DJ's sets in the queue (a song's [Track.dj] is its number) and the one whose line was shown. */
    @Serializable
    data class Info(val kind: String, val line: String, val fact: String = "", val detail: String = "",   // detail (9.2.5): which year, genre, artist, mood… ([DjSetRules])
                    val bridge: String = "")   // (9.2.7) what the line begins with about the song before the set and its first one ([bridged])

    /** What the DJ plays from: kind "all" (everything), "mine" (all your songs), "folder" (path, as
     *  "Music/Album/"), "playlist" (id, one of yours) or "songs" (an album's or a service playlist's). */
    @Serializable
    data class From(val kind: String, val id: String = "", val path: String = "", val name: String = "", val songs: List<Track> = emptyList())

    @Serializable
    data class State(val on: Boolean = false, val sets: Map<String, Info> = emptyMap(), val shown: String? = null, val from: From? = null,
                     val said: Set<String> = emptySet())   // (9.2.4) the sets whose line was said: never said again

    /** What the DJ screen shows: on, what it's doing, the kind of set playing and its line, what it plays from. */
    data class Shown(val on: Boolean = false, val busy: String = "", val kind: String = "", val line: String = "",
                     val kinds: Map<String, String> = emptyMap(), val from: String = "", val fact: String = "")

    /** A set made. id: its own number, for what it holds until it's played ([commit]) or let go ([discard]).
     *  opener: the hello (first: the DJ's first set) or the word about the day its line begins with, "" for none, and
     *  timeKey: the part of the day it was made in ([timeKey]), so a set made ahead isn't said with another time's
     *  words ([asOfNow], [stale]). */
    data class Built(val kind: String, val songs: List<Track>, val line: String, val fact: String = "", val id: Long = 0,
                     val opener: String = "", val first: Boolean = false, val timeKey: String = "", val detail: String = "")

    /** (9.2.5) What the set being made on this thread is of (a throwback's year, a genre, an artist…), for DJ History. */
    private val setIsOf = ThreadLocal<String>()
    private fun of(what: String) { setIsOf.set(what) }

    // ---- the parts that don't need the app ----

    /** The Last.fm tags a request means: its words ("chill", "workout"), its decade ("80s", "2010s"), else the
     *  request itself as a genre ("house", "k-pop"). */
    fun tags(text: String): List<String> {
        val every = WORD.findAll(text.lowercase()).map { it.value }.toMutableList()
        val out = LinkedHashSet<String>()
        for (w in every) if (w !in FILLER) {
            if (DECADE.matches(w)) out += w   // "80s", "1980s", "2010s"
            WORDS[w]?.let { out += it }
        }
        while (every.isNotEmpty() && every.first() in FILLER) every.removeAt(0)   // "play some drum and bass music": "drum and bass"
        while (every.isNotEmpty() && every.last() in FILLER) every.removeAt(every.size - 1)
        if (out.isEmpty() && every.isNotEmpty()) out += every.joinToString(" ")
        return out.toList()
    }

    /** n songs of pool at random, the ones nearer the top likelier, none twice and none in used
     *  (song keys of what the DJ played already). */
    fun pick(pool: List<Track>, n: Int, used: Set<Pair<String, String>>, rng: Random = Random.Default): List<Track> {
        return SetRules.pick(pool, n, used, rng)
    }

    /** "A and B": the lead artists of tracks, each once. */
    fun names(tracks: List<Track>, n: Int = 2): String {
        val ns = tracks.map { WholeArtists.lead(it.artist) }.filter { it.isNotEmpty() }.distinct().take(n)
        return if (ns.size < 3) ns.joinToString(" and ") else ns.dropLast(1).joinToString(", ") + " and " + ns.last()
    }

    /** The time the DJ goes by for what it says about the hour and the day (the clock's; a test sets its own). */
    @Volatile var clock: () -> LocalDateTime = { LocalDateTime.now() }

    /** The day and the part of it now (morning, afternoon, evening, night: as the hellos split it). */
    private fun timeKey(): String {
        return SetRules.timeKey(clock())
    }

    /** A set made ahead, as it should be said now. Its hello and its word about the day were written when it was made
     *  (the first set up to half an hour before it's started, the sets kept ready longer): in another part of the day
     *  now, the first set gets a new hello, and any other set loses its word about the day. (Before, a set made in the
     *  morning still said good morning in the afternoon.) */
    fun asOfNow(b: Built): Built {
        val (line, opener) = ScriptRules.asOfNow(b.line, b.opener, b.first, b.timeKey, timeKey()) { hello() } ?: return b

        return b.copy(line = line, opener = opener, timeKey = timeKey())
    }

    /** A set of what you play at this time of day, made in another part of the day: no longer right, to be let go. */
    fun stale(b: Built): Boolean = b.kind == "hour" && b.timeKey.isNotEmpty() && b.timeKey != timeKey()

    /** A set about to be queued behind the song after, with the thread from that song to its first one said before
     *  its line, when there is one that's known of both songs (see [thread]) and the break stays within MOST_WORDS.
     *  Not for the first set (it has its hello) nor a set that opens with a word about the day. */
    fun bridged(b: Built, after: Track?): Built {
        val next = b.songs.firstOrNull()
        if (after == null || next == null || b.first || b.opener.isNotEmpty()) return b
        val t = runCatching { thread(after, next) }.getOrDefault("")
        if (!ScriptRules.threadFits(t, b.line, b.fact)) return b
        return b.copy(line = "$t ${b.line}")
    }

    /** (9.2.7, the owner's) A set begun from a song further in than its first: what's said of it, without what was about the
     *  songs passed over (gone; left: those that play). */
    fun startingAt(set: Info, gone: List<Track>, left: List<Track>): Info {
        val t = left.firstOrNull() ?: return set
        if (gone.isEmpty()) return set
        fun of(l: List<Track>) = l.map { saidTitle(it.title) to leadOf(it) }
        val it = "“${saidTitle(t.title)}” by ${names(listOf(t))}"
        val first = say("starting-at", "We start with $it.", "First up, $it.", "$it goes first.")
        val name = DjSetRules.title(kindName(set.kind) ?: "", set.detail).replace(" · ", ", ")
        return set.copy(line = LeadRules.startingAt(set.line.removePrefix(set.bridge).trim(), of(gone), of(left), name, first), bridge = "",
            fact = if (LeadRules.names(set.fact, of(gone), of(left))) "" else set.fact)
    }

    /** What links the song before a set to the set's first song, as the DJ says it, or "": the same artist, a genre
     *  both files are tagged with, or the same decade (both files' year). Only what the songs' own tags say: nothing
     *  about how they sound is claimed. (Looked up, never read from a file here: this runs on the app's own thread.) */
    private fun thread(a: Track, n: Track): String {
        val artist = leadOf(a)
        if (artist.isNotEmpty() && norm(artist) == norm(leadOf(n)))
            return say("bridge-artist", "Staying with $artist for a moment.", "More $artist to start.")
        fun genres(t: Track) = genreParts(runCatching { Music.genreOf(t) }.getOrDefault("").takeIf { it != "Unknown genre" } ?: "").map { it.lowercase() }
        val theirs = genres(n).toSet()
        // (not one it said this of the last few times: with one genre you play most, it was "keeping the alternative going" at
        // nearly every set)
        val lately = said(BRIDGE_HISTORY).takeLast(3)
        genres(a).firstOrNull { it in theirs && it !in lately && !notAGenre(it) }?.let { g ->
            remember(BRIDGE_HISTORY, g, keep = 3)
            return say("bridge-genre", "Staying with $g.", "More $g from here.", "Keeping the $g going.") }
        fun decade(t: Track) = t.file?.let { tagInfo[it] }?.first?.takeIf { it in 1950..2100 }?.let { it / 10 * 10 }
        val d = decade(a)
        if (d != null && d == decade(n)) {
            val said = if (d < 2000) "the ${d % 100}s" else "the ${d}s"
            return say("bridge-decade", "Staying in $said.", "Still in $said for this next one.")
        }
        return ""
    }

    /** The DJ's hello on the first set, for the time of day, a different one each time. */
    fun hello(h: Int = clock().hour): String = dayHello(h) ?: hourHello(h)

    /** Half the time on a day with a feel of its own (Friday night, the weekend, Monday morning), a hello for it. */
    private fun dayHello(h: Int): String? {
        if (Random.nextBoolean()) return null
        val d = clock().dayOfWeek
        return when {
            d == DayOfWeek.FRIDAY && h in 17..23 -> say("hello-friday",
                "Friday evening, and the week's behind you. Let's play some records.",
                "It's Friday night. The good stuff comes out now.",
                "Friday night, finally. Let's start it properly.")
            (d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY) && h in 6..12 -> say("hello-weekend-morning",
                "Happy ${if (d == DayOfWeek.SATURDAY) "Saturday" else "Sunday"}. No alarms today, just records.",
                "Weekend morning, no rush. We'll start slow.",
                "Good morning, and happy weekend. Plenty of time for music today.")
            d == DayOfWeek.SATURDAY && h in 17..23 -> say("hello-saturday-night",
                "Saturday night. Let's play the ones that fill a room.",
                "It's Saturday night, the long one. Let's get into it.")
            d == DayOfWeek.SUNDAY && h in 17..23 -> say("hello-sunday-night",
                "Sunday evening, one more stretch of music before the week.",
                "It's Sunday night. Let's make the weekend last a few more songs.")
            d == DayOfWeek.MONDAY && h in 5..11 -> say("hello-monday",
                "Good morning, it's Monday. We'll take it one song at a time.",
                "Monday morning. Music first, everything else after.")
            else -> null
        }
    }

    private fun hourHello(h: Int): String =
        if (h in 5..11) say("hello-morning",
            "Good morning. Let's get some music on.",
            "Morning. First records of the day, coming up.",
            "Good morning, let's open the day with something good.",
            "Morning. I've lined up a few to get you going.",
            "Good morning. We'll start easy and build from there.")
        else if (h in 12..16) say("hello-afternoon",
            "Good afternoon. Let's keep the music going through the rest of the day.",
            "Good afternoon, time for a fresh run of songs.",
            "Afternoon. Here's the next stretch of music.",
            "Good afternoon. I've held a few back for this part of the day.",
            "It's the afternoon stretch. Let's put something good on.")
        else if (h in 17..22) say("hello-evening",
            "Good evening. Let's settle in with some music.",
            "Evening, the best hours for listening start now.",
            "Good evening. Sit back, the next few are on me.",
            "Good evening. Let's see where the music takes the night.",
            "Evening. I've got a few picked out for tonight.")
        else say("hello-night",
            "It's late. Good. This is when records sound their best.",
            "Still up? Then let's keep the music on.",
            "A late one tonight. We'll keep it low and keep it playing.",
            "After hours now. Just you and the music.",
            "It's late, and the music's still on.")

    // ---- not saying the same thing twice ----
    // What the DJ said lately, kept (Prefs) so a restart doesn't start it over: the kinds of set played (from
    // everything, and from songs you picked), the facts told, and each line's shuffle bag.
    private const val KIND_HISTORY = "dj_kind_history"
    private const val SPOT_HISTORY = "dj_spotlight_history"   // the artists in the spotlight lately
    private const val FROM_HISTORY = "dj_kind_history_from"
    private const val FACT_HISTORY = "dj_fact_history"
    private const val BRIDGE_HISTORY = "dj_bridge_history"   // the genres it last said it was staying with
    private const val LINE_BAGS = "dj_line_bags"
    private const val NO_REPEAT = 15   // a kind of set (or a fact) comes back after about this many others
    private val lock = Any()
    private val saidCache = HashMap<String, List<String>>()
    private var bags: HashMap<String, List<Int>>? = null
    private val dead = ConcurrentHashMap<String, Double>()   // "history:kind": when that kind last couldn't make a set

    /** (the tests) As after a restart: nothing remembered but what is written down. */
    internal fun asAfterRestart() {
        synchronized(lock) { saidCache.clear(); bags = null; holds.clear() }
        synchronized(recentLock) { recentSongs = null; usedCache = null }
    }

    /** Kept to Prefs on the main thread (sets are built in the background). */
    private fun keep(key: String, text: String) { runCatching { Music.scope.launch { Prefs.setText(key, text) } } }

    // What a set being made would add to those histories (its kind, its fact, its mood, decade or spotlight artist) is
    // only held until the set is played ([commit]) or let go ([discard]). Before, it was written when the set was
    // made: a set made ahead and never played had used up its kind's turn, and a milestone told in it was never heard.
    // While held it still counts for the sets made after it (the three kept ready don't repeat each other).
    private class Hold(val set: Long, val key: String, val what: String, val keep: Int)
    private val holds = ArrayList<Hold>()
    private val building = ThreadLocal<Long?>()   // the set being made on this thread (its Built.id)
    private val setIds = java.util.concurrent.atomic.AtomicLong()

    /** What's written (kept across restarts). Under [lock]. */
    private fun kept(key: String): List<String> =
        saidCache.getOrPut(key) { runCatching { NoRepeat.decode(Prefs.text(key)) }.getOrDefault(emptyList()) }

    /** What was said lately: what's written, then what the sets made but not yet played hold. */
    private fun said(key: String): List<String> = synchronized(lock) {
        kept(key).let { k -> if (holds.isEmpty()) k else k + holds.filter { it.key == key }.map { it.what } }
    }

    private fun write(key: String, what: String, n: Int) {
        val h = NoRepeat.remember(kept(key), what, n)
        saidCache[key] = h
        keep(key, NoRepeat.encode(h))
    }

    private fun remember(key: String, what: String, keep: Int = 40): Unit = synchronized(lock) {
        val set = building.get()
        if (set != null) holds += Hold(set, key, what, keep) else write(key, what, keep)
    }

    /** The set is played (queued for good): what it held is written now. */
    fun commit(set: Long): Unit = synchronized(lock) {
        val mine = holds.filter { it.set == set }
        holds.removeAll(mine.toSet())
        mine.forEach { write(it.key, it.what, it.keep) }
    }

    /** The set was let go unplayed: what it held is forgotten, as if it had never been made. */
    fun discard(set: Long) { unhold(set); life.move(set, SetState.DROPPED) }
    private fun unhold(set: Long) { synchronized(lock) { holds.removeAll { it.set == set } } }

    // Where each set made lately is in its life (the plan's DjSet record: planned, scripted, voiced, queued,
    // announced, or dropped): kept as the sets move on, to be asked (a test, Problems), changing nothing they do.
    private val life = SetLife.Book()
    fun stateOf(set: Long): SetState? = life.of(set)
    /** The set's line was made as speech ahead. */
    fun voiced(set: Long) { life.move(set, SetState.VOICED) }
    /** The set's songs went into the queue as set number n. */
    fun queuedAs(set: Long, n: Int) { life.queuedAs(set, n) }
    /** Set number n of the queue began: its line was shown or said. */
    fun announced(n: Int) { life.announced(n) }

    /** One of lines, from a shuffle bag kept for key: none said again until all the others have been. */
    private fun say(key: String, vararg lines: String): String = synchronized(lock) {
        val all = bags ?: HashMap<String, List<Int>>().also { m ->
            runCatching { Prefs.text(LINE_BAGS) }.getOrDefault("").split("\n").forEach { row ->
                val kv = row.split("=", limit = 2)
                if (kv.size == 2) m[kv[0]] = kv[1].split(",").mapNotNull { it.toIntOrNull() }
            }
            bags = m
        }
        val bag = NoRepeat.bag(all[key].orEmpty(), lines.size)
        all[key] = bag
        keepBagsSoon()
        lines[bag.last()]
    }

    // Many lines ask for their wording each time the facts are gathered: their turns are written once, a moment later
    private var bagsWaiting = false
    private fun keepBagsSoon() {
        if (bagsWaiting) return
        bagsWaiting = true
        runCatching { Music.scope.launch {
            kotlinx.coroutines.delay(1_000)
            val text = synchronized(lock) { bagsWaiting = false; bags.orEmpty().entries.joinToString("\n") { "${it.key}=${it.value.joinToString(",")}" } }
            Prefs.setText(LINE_BAGS, text)
        } }.onFailure { bagsWaiting = false }
    }

    /** A kind as the history keeps it: playing from a playlist, "Your favourites" is the same kind as from everything. */
    private fun canon(k: String) = SetRules.canon(k)

    /** The kinds of set to try next, best first: the one played longest ago first, so none comes back until every
     *  other kind has had its turn. One history for every set, whatever the DJ plays from (switching to a playlist,
     *  turning the DJ off, closing the app don't start it over). A kind never played yet takes a place at random among
     *  the rest (new kinds don't all come at once). Kinds that couldn't make a set in the last ten minutes after them,
     *  and avoid (the kind playing now) last of all. */
    private fun kindsToTry(order: List<String>, key: String, avoid: String?): List<String> {
        val t = now()
        return SetRules.kindsToTry(order, said(KIND_HISTORY), { t - (dead["$key:$it"] ?: -1e12) <= 600 }, avoid)
    }

    private fun q(t: Track) = "“${saidTitle(t.title)}”"
    private fun by(t: Track) = names(listOf(t))
    private fun num(n: Int) = ScriptRules.num(n)

    private val taste: Taste? get() = TasteService.current   // what your listening adds up to, as it is now (TasteService)
    /** How many songs the DJ plays before one can come back: none of its last [SONG_GAP] songs (kept across restarts,
     *  counted from 3.2.26 on) is picked again for any set till then; every set takes another song of its kind in its
     *  place. A song's turn comes back as the count goes on (the oldest drops off as each new one comes). */
    const val SONG_GAP = 300
    private const val RECENT_SONGS = "dj_recent_songs"
    private val recentLock = Any()
    private var recentSongs: ArrayDeque<String>? = null   // each song the DJ played, oldest first: "title|artist\ttitle|artist" (its two keys)
    private var usedCache: Triple<Int, Int, Set<Pair<String, String>>>? = null   // (window, count when made, keys)
    private var recentCount = 0

    private fun recent(): ArrayDeque<String> = recentSongs ?: ArrayDeque<String>().also { q ->
        Prefs.text(RECENT_SONGS).split('\n').filter { it.isNotBlank() }.forEach { q += it }
        while (q.size > SONG_GAP) q.removeFirst()
        recentSongs = q
    }

    private fun keysOf(entry: String): List<Pair<String, String>> = SetRules.recentKeys(entry)

    /** How many of the last songs are kept out now: all [SONG_GAP], or playing from a few songs (a playlist), fewer, so
     *  there are always some to pick (the ones played longest ago come back first). */
    private fun window(): Int = SetRules.window(scope?.second?.size, SONG_GAP, SET)

    /** Song keys (both of each: the DJ's and Most played's) of the DJ's last songs: none is picked again yet. */
    val used: Set<Pair<String, String>> get() = outNow.get() ?: usedInLast(window())

    /** While a set is being made (on this thread): the DJ's last songs and the songs still to come in the queue, all
     *  kept out of it from the start, so its line is written for the songs the set really has. (Before, the songs still
     *  to come were only taken out after the line was written: the DJ could name a song its set no longer had.) */
    private val outNow = ThreadLocal<Set<Pair<String, String>>?>()

    /** songs without the ones out picks, for a line already written for them: null when the line names one of those
     *  (its title, or its artist) or fewer than three are left, so a line never names a song its set hasn't got. */
    private fun without(songs: List<Track>, line: String, out: (Track) -> Boolean): List<Track>? = SetRules.without(songs, line, out)

    /** Songs the DJ is about to play (a set queued): counted, none comes back for [SONG_GAP] songs. */
    fun played(tracks: List<Track>) {
        val text = synchronized(recentLock) {
            val q = recent()
            for (t in tracks.let(StreamLibraryRules::once)) {
                q += TrackKey.of(t).entry()
            }
            while (q.size > SONG_GAP) q.removeFirst()
            recentCount++
            q.joinToString("\n")
        }
        Prefs.setText(RECENT_SONGS, text)
    }

    /** Song keys of the DJ's last n songs. */
    private fun usedInLast(n: Int): Set<Pair<String, String>> = synchronized(recentLock) {
        usedCache?.let { (w, c, k) -> if (w == n && c == recentCount && recentSongs != null) return k }
        val k = recent().toList().takeLast(n).flatMap { keysOf(it) }.toHashSet()
        usedCache = Triple(n, recentCount, k)
        k
    }
    private fun isUsed(t: Track, keys: Set<Pair<String, String>>) = TrackKey.of(t) inAny keys   // either of its two keys

    /** Whether any of these songs is one the DJ played lately (its memory) or one of also (keys of other songs: what's
     *  still to come, the other sets made ahead). For a set made ahead, asked again as it is about to be used: what
     *  was right when it was picked may not be by then. */
    fun anyUsed(tracks: List<Track>, also: Set<Pair<String, String>> = emptySet()): Boolean {
        val keys = usedInLast(window()) + also
        return tracks.any { isUsed(it, keys) }
    }

    /** How many times songs have been put in the memory: unchanged, nothing was played since. */
    val playedTimes: Int get() = recentCount

    /** Both keys of each song (as the memory keeps them). */
    fun keysOf(tracks: Collection<Track>): Set<Pair<String, String>> =
        tracks.flatMapTo(HashSet()) { TrackKey.of(it).let { k -> listOf(k.song, k.stats) } }

    /** (on starting) What the last sets played, read in. */
    fun loadRecent() { synchronized(recentLock) { recent() } }
    @Volatile var scope: Pair<String, List<Track>>? = null   // (name, songs) the DJ plays from; null: everything
        private set

    /** Your whole library (the DJ's one group of songs): the new songs' sets go by your listening, as from everything. */
    @Volatile var whole = false
        private set

    /** Play only songs (named name: your library), or with null everything. */
    fun playFrom(name: String?, songs: List<Track>?, whole: Boolean = false) {
        this.whole = whole && songs != null
        // A playlist's songs from a service that you have yourself: your copies (file, tags, cover) from the start
        scope = if (name != null && !songs.isNullOrEmpty()) name to Music.localsOf(songs) else null
        dead.clear()   // other songs: every kind may work again
    }

    // What your listening adds up to is TasteService's own (the plays it goes by, the counting, keeping it fresh): these hand on.
    fun moodPlays(): List<MoodPlay> = TasteService.moodPlays()
    fun moodSong(song: String): Track? = TasteService.moodSong(song)
    private fun loadTaste(): Taste = TasteService.get()
    /** In a test: the plays the DJ goes by, in place of Last.fm, the imports and the plays here (null in the app). */
    var historyStandIn: (() -> List<Heard>)? get() = TasteService.historyStandIn; set(v) { TasteService.historyStandIn = v }
    /** In a test: what your listening adds up to is made again at the next asking (after the plays were changed). */
    fun retaste() = TasteService.clear()

    private fun lastPlayed(taste: Taste, t: Track) = taste.lastOf(t)
    /** The songs of a pool the DJ may play: all but its last 300 (see [SONG_GAP]). Skips never keep a song out of its
     *  sets (you may just not be in the mood for it); they're only counted, for Skips and the DJ's facts. */
    @Suppress("UNUSED_PARAMETER")
    private fun ok(taste: Taste, pool: List<Track>): List<Track> { val u = used; return pool.filter { inScope(it) && !isUsed(it, u) && Signals.djMay(it) } }

    /** While a set of a kind made for everything is made for songs you picked (on this thread: sets are made side
     *  by side), the songs it may have; null: any. */
    private val only = ThreadLocal<Set<Pair<String, String>>?>()
    private fun inScope(t: Track): Boolean = only.get()?.let { TrackKey.of(t) inAny it } ?: true
    private fun newToYou(t: Track, known: Set<Pair<String, String>>) = !(TrackKey.of(t) inAny known)

    // (9.0) the part that comes from your taste alone is worked out once for each taste (it never changes once made):
    // every kind of set with new songs asked for it again, keying every song of yours twice each time
    private fun known(taste: Taste): Set<Pair<String, String>> {
        val base = knownOf?.takeIf { it.first === taste }?.second
            ?: (taste.mine.keys + taste.all.map { songKey(it) } + taste.all.map { Stats.statsKey(it.title, it.artist) } + (taste.last.keys + taste.facts.count.keys).map { NamesApart.plain(it) })
                .also { knownOf = taste to it }
        return base + playedHere()
    }
    @Volatile private var knownOf: Pair<Taste, Set<Pair<String, String>>>? = null

    /** A song's plays, from Last.fm and your imports (the plays here only when there are none of those at all; see
     *  loadTaste), matched as Most played matches songs (its lead artist, featurings and punctuation aside). */
    private fun playsOf(taste: Taste, t: Track) = taste.playsOf(t)

    /** A song's plays as the DJ says them: its own. Two songs of one name on different albums (the two "Yesterday"s)
     *  each have theirs, as Most played and the rows show ([PlaysApart]); said from the name alone, the lesser one was
     *  given the other's plays ("your 300th play" of a song played four times). A song of one album: all its plays. */
    private fun saidPlays(taste: Taste, t: Track): Int {
        val k = Stats.statsKey(t.title, t.artist)
        val all = playsOf(taste, t)
        val counted = if ((PlaysApart.split[k]?.size ?: 0) < 2) all else runCatching { PlaySorts.counts()[PlaysApart.playKey(t)] }.getOrNull() ?: all
        return counted + playedSince(t)
    }

    /** The song's plays here since the DJ's numbers were last added up (they are, every ten minutes to half an hour): on
     *  top of them, so "your 100th play" is said at the hundredth, not missed because the 99th wasn't counted yet. */
    private fun playedSince(t: Track): Int = runCatching {
        val since = TasteService.builtAt
        if (since <= 0) return 0
        val key = PlaysApart.playKey(t)
        Music.plays.items.values.filter { PlaysApart.playKey(it.track) == key }.sumOf { e -> e.at.count { it > since } }
    }.getOrDefault(0)

    /** Everything you've played, most played first, without what you hid from the stats: the list Most played shows, so
     *  "number four" is the fourth on your screen. */
    private var shownFor: Pair<Any, Int>? = null
    private var shownList: List<Track> = emptyList()
    private fun shown(taste: Taste): List<Track> {
        if (!StatHides.any) return taste.all
        val stamp = taste.all as Any to StatHides.version
        if (shownFor?.first !== stamp.first || shownFor?.second != stamp.second) {
            shownList = taste.all.filter { !StatHides.play(it.title, it.artist, it.album) }
            shownFor = stamp
        }
        return shownList
    }
    /** Artists' plays without the ones you hid from the stats. */
    private fun shownArtists(m: Map<String, Int>): Map<String, Int> = if (!StatHides.any) m else m.filterKeys { !StatHides.artist(it) }

    /** Where the song stands among everything you've played (0: first), or -1: the song itself (its copy), else the one
     *  of its name when there is only one of that name. */
    private fun rankOf(taste: Taste, t: Track): Int {
        if (StatHides.any && StatHides.play(t.title, t.artist, t.album)) return -1   // hidden from the stats: no place said
        val all = shown(taste)
        all.indexOfFirst { it.id == t.id }.takeIf { it >= 0 }?.let { return it }
        if ((PlaysApart.split[Stats.statsKey(t.title, t.artist)]?.size ?: 0) >= 2) return -1
        return all.indexOfFirst { songKey(it) == songKey(t) }
    }

    private fun daysText(d: Int) = if (d == 1) "a day" else "$d days"

    /** When you first played a song, and how often since, for "you found it N days ago, played M times since" and "you
     *  first played it back in…": (the first play, the plays from then on), or null when it can't be said. The first
     *  play is told from the plays that have a time. A song with more plays than those has older ones with no date (an
     *  import's totals): it wasn't found then, so nothing is said of when (before: "found 5 days ago, played 300 times
     *  since", the 300 being every play it ever had). The plays since are the dated ones, on its own album where two
     *  songs share its name, with the plays here not added up yet. */
    private fun firstAndSince(taste: Taste, t: Track): Pair<Long, Int>? {
        val f = taste.facts
        val k = taste.apart.key(t)
        val first = f.first[k] ?: return null
        val dated = f.timed[k] ?: return null
        if ((f.count[k] ?: 0) > dated) return null
        return first to minOf(dated + playedSince(t), saidPlays(taste, t))
    }

    /** The songs you've ever played in the app (one of those is never said to be new to you, even with no Last.fm). */
    private fun playedHere(): Set<Pair<String, String>> = runCatching {
        Music.plays.items.values.filter { it.plays > 0 }.mapTo(HashSet()) { Stats.statsKey(it.track.title, it.track.artist) }
    }.getOrDefault(emptySet())

    private fun radio(seed: Track, key: String): List<Track> {
        val src = Music.sources[key] ?: return emptyList()
        if (key == "tidal" && !src.signedIn) return emptyList()
        // (9.0) kept for a few days (DjKept): not asked of the service again for every set
        return DjKept.songs("radio:$key:${seed.id}") { runCatching { src.radio(seed) }.getOrNull()?.let { "" to it } }?.second ?: emptyList()   // the other service, then
    }

    /** (blocking) An artist's name as the service writes it and their top songs, kept for a few days (DjKept): the whole
     *  artist page was fetched again for every set that looked at them. Null when they can't be found. */
    private class ArtistTop(val name: String, val top: List<Track>)
    private fun artistTop(name: String): ArtistTop? =
        DjKept.songs("artist:" + norm(name)) { runCatching { Music.artistInfo(name, null) }.getOrNull()?.let { it.name to it.top } }?.let { ArtistTop(it.first, it.second) }

    /** The services new songs come from: Tidal and YouTube Music both, when both are there. */
    private fun services() = listOfNotNull("tidal".takeIf { Music.sources["tidal"]?.signedIn == true }, "ytm")

    // ---- the kinds of set ----
    // Each returns its songs and the DJ's line for them (the first set's hello goes before it, in build).
    private fun setRepeat(taste: Taste): Pair<List<Track>, String>? {
        val songs = pick(ok(taste, taste.recent.take(60)).take(25), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        return songs to say("repeat",
            "Here's what you've had on repeat lately, starting with ${q(s)} by ${by(s)}.",
            "Heavy rotation time. ${names(songs, 3)}, you know every one of these.",
            "The songs you can't leave alone right now. We start with ${q(s)}.",
            "These have barely left your speakers lately. We start with ${q(s)}.",
            "${names(songs, 3)}, all on repeat lately, and for good reason.",
            "If a song's been stuck in your head this month, it's probably here. ${q(s)} opens.",
            "The current favourites, back to back. ${q(s)} by ${by(s)} leads off.",
            "You've played these again and again lately. Here's ${q(s)} one more time.",
            "Right now it's all about these. Starting with ${q(s)} by ${by(s)}.")
    }

    /** A year you played something to death: that year's most played, the ones you haven't played in two months. */
    private fun setThrowback(taste: Taste): Pair<List<Track>, String>? {
        val t = now().toLong()
        val thisYear = LocalDate.now().year
        for (y in taste.years.keys.filter { it < thisYear }.shuffled()) {
            val pool = ok(taste, taste.years.getValue(y)).filter { KindRules.longUnplayed(lastPlayed(taste, it), t) }
            val songs = pick(pool.take(80), SET, used)
            if (songs.size < 3) continue
            val s = songs[0]
            val n = num(s.plays)
            of("$y")
            return songs to if (s.plays > 1) say("throwback-plays",
                    "Back to $y. You played ${q(s)} $n times that year, here it is again.",
                    "This one owned your $y. ${q(s)} by ${by(s)}, $n plays that year.",
                    "Remember $y? ${q(s)} was on constantly, $n times.",
                    "Let's go back to $y, and to ${q(s)}, which you played $n times.",
                    "A set from $y. ${q(s)} was in constant rotation then, $n plays.",
                    "Your $y, in a few songs. ${q(s)} got $n plays that year, make it one more.",
                    "If one song was your $y, it was ${q(s)} by ${by(s)}. $n plays.")
                else say("throwback",
                    "Back to $y, starting with ${q(s)} by ${by(s)}.",
                    "Here's what you were listening to in $y.",
                    "Let's pull out your $y. ${q(s)} first.",
                    "Remember $y? These were your songs that year.",
                    "From your $y: ${names(songs, 3)}.",
                    "A few from $y you haven't played in a while. ${q(s)} opens.")
        }
        return null
    }

    /** Songs you've played a lot, all told, but not for three months. */
    private fun setRediscover(taste: Taste): Pair<List<Track>, String>? {
        val t = now().toLong()
        val recent = taste.recent.map { songKey(it) }.toSet()
        val pool = ok(taste, taste.all).filter { KindRules.shelved(it.plays, lastPlayed(taste, it), t, songKey(it) in recent) }
        val songs = pick(pool, SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        val since = lastPlayed(taste, s).takeIf { it > 0 }?.let { "since ${month(it)}" } ?: "in ages"
        val times = if (s.plays > 0) num(s.plays) else "a lot of"
        return songs to say("rediscover",
            "Remember this one? ${q(s)} by ${by(s)}. You've played it $times times, but not $since.",
            "Some old favourites you haven't heard $since. ${q(s)} first.",
            "Here's one you used to love. ${q(s)}, not played $since.",
            "Off the back of the shelf, ${q(s)}. $times plays, and nothing $since.",
            "These were big for you once. Starting with ${q(s)} by ${by(s)}.",
            "It's been a while. ${q(s)} by ${by(s)}, not played $since.",
            "${q(s)}, $times plays, then nothing $since. Time to hear it again.",
            "A few you'd forgotten you loved. ${q(s)} first.")
    }

    /** What you usually play around this hour. */
    private fun setHour(taste: Taste): Pair<List<Track>, String>? {
        val songs = pick(ok(taste, taste.hour.take(60)), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        val (whenText, part) = KindRules.dayPart(clock().hour)
        of(part)
        return songs to say("hour",
            "Here's what you usually play $whenText, starting with ${q(s)}.",
            "Your usual for this time of day: ${names(songs, 3)}.",
            "You tend to reach for these $whenText. ${q(s)} first.",
            "These are the songs you come back to $whenText.",
            "Your $part regulars, led by ${q(s)} by ${by(s)}.",
            "${names(songs, 3)}, the sound of your $part.",
            "Around now you usually reach for ${q(s)}, so here it is.",
            "The $part set, the way you like it. ${names(songs, 3)}.",
            "This time of day belongs to ${q(s)}. Here it is.")
    }

    // ---- Mood mix: one mood at a time, a different one each time ----
    private const val MOODMIX_HISTORY = "dj_moodmix_history"
    private val artistMoodCache = ConcurrentHashMap<String, List<String>>()

    /** (blocking) The moods an artist's Last.fm tags point to (the same rules Moods uses for a song's tags), best first;
     *  empty with no Last.fm key or no tags. Kept while the app runs; a failed lookup is tried again next time. */
    private fun artistMoods(artist: String): List<String> {
        val lead = WholeArtists.lead(artist)
        val k = norm(lead)
        if (k.isEmpty() || LastFm.key.isEmpty()) return emptyList()
        artistMoodCache[k]?.let { return it }
        val tags = LastFmKept.tags(lead) ?: return emptyList()
        val got = MoodRules.decide(null, "", tags.filter { it.first.isNotBlank() && it.second > 0 && it.first.lowercase() !in JUNK_TAGS }
            .associate { it.first.lowercase() to it.second / 100.0 }).map { it.first }
        artistMoodCache[k] = got
        return got
    }

    /** Whether a song you don't have (a stream, a new one) fits mood, judged by its artist's tags: its top two moods.
     *  unknownFits: what to say when there's nothing to judge by (no Last.fm key, no tags). */
    private fun fitsMood(t: Track, mood: String, unknownFits: Boolean): Boolean {
        val ms = artistMoods(t.artist)
        return if (ms.isEmpty()) unknownFits else mood in ms.take(2)
    }

    /** What the DJ says to open a mood mix: a few lines per mood, in his own words. */
    private fun switchUp(mood: String, s: Track): Array<String> {
        val m = mood.lowercase()
        return arrayOf("Let's change the mood. Some $m songs now, starting with ${q(s)}.",
            "A change of pace: $m songs, and ${q(s)} goes first.",
            "Time for something different. A few $m songs, starting with ${q(s)} by ${by(s)}.")
    }

    /** What the DJ says to open a set of moods alike. */
    private fun groupIntro(group: List<String>, s: Track): String {
        val key = "moodset-" + group.joinToString("+")
        return when (group[0]) {
            "Energetic" -> say(key, *switchUp("high-energy", s),
                "Let's lift the energy. ${q(s)} starts a louder set.",
                "Turning it up now. High-energy songs, and ${q(s)} gets us going.",
                "A faster set now, built for moving. ${q(s)} first.")
            else -> say(key, *switchUp(groupName(group).lowercase().replace(" & ", " and "), s))
        }
    }

    private fun moodIntro(mood: String, s: Track): String = when (mood) {
        "Happy" -> say("moodmix-Happy", *switchUp(mood, s), "A brighter set now, starting with ${q(s)}.",
            "Some happy ones for a while. ${q(s)} first.", "Happy songs only for the next few, and ${q(s)} goes first.")
        // (8.4: Party and Hype are Energetic now, and their lines with them)
        "Energetic" -> say("moodmix-Energetic", *switchUp(mood, s), "Let's pick up the pace. Energy up, starting with ${q(s)}.",
            "A set that moves. ${q(s)} gets us going.", "All energy for the next few, and ${q(s)} leads off.",
            "Let's lift the energy. ${q(s)} starts a louder set.", "Turning it up now. High-energy songs, and ${q(s)} gets us going.",
            "A faster set now, built for moving. ${q(s)} first.", "Songs for a full room. We start with ${q(s)}.",
            "A dance set for the next few. ${q(s)} opens.", "The loud ones now. ${q(s)}, and it builds from here.",
            "Turning it all the way up. ${q(s)} is first.", "Full volume for the next few, starting with ${q(s)}.")
        // (8.4: Chill is Calm now, and its lines with it)
        "Calm" -> say("moodmix-Calm", *switchUp(mood, s), "Let's bring it right down. Calm and quiet, starting with ${q(s)}.",
            "A quiet one now. Here's ${q(s)}.", "Room to breathe for a few songs. ${q(s)} first.",
            "Let's ease off. ${q(s)}, then a few more to sink into.", "Slowing it down now. ${q(s)} first.",
            "Something unhurried, starting with ${q(s)}.")
        // (8.4.3, the owner's) Groovy: calm and energetic in one song
        "Groovy" -> say("moodmix-Groovy", *switchUp(mood, s), "Something with a groove now, laid back and lively at once. ${q(s)} first.",
            "Easy to move to, easy to sit back to. ${q(s)}, and a few more like it.", "A groovy stretch, starting with ${q(s)}.",
            "Not too loud, not too quiet: right in the pocket. Here's ${q(s)}.")
        "Dreamy" -> say("moodmix-Dreamy", *switchUp(mood, s), "Let's drift for a while. Something dreamy, starting with ${q(s)}.",
            "Hazy, floating songs now. ${q(s)} first.", "A dreamier set, starting with ${q(s)}.")
        // (8.4: Focus is inspirational workout music now)
        "Focus" -> say("moodmix-Focus", *switchUp(mood, s), "Time to get to work. ${q(s)}, and a few more to keep you moving.",
            "Songs to push through to, starting with ${q(s)}.", "Head down, keep going. ${q(s)} first.")
        // (8.4, the owner's) Bittersweet: happy and sad at once
        "Bittersweet" -> say("moodmix-Bittersweet", *switchUp(mood, s), "Happy and sad at once for a while. ${q(s)} first.",
            "Songs that smile and ache at the same time, starting with ${q(s)}.", "A bittersweet stretch now. Here's ${q(s)}.",
            "The kind you dance to and feel anyway. ${q(s)} opens.")
        "Romantic" -> say("moodmix-Romantic", *switchUp(mood, s), "Love songs now, starting with ${q(s)}.",
            "A romantic stretch. ${q(s)} first.", "Lights low. Slow, close songs, starting with ${q(s)}.")
        // (8.4.25, the owner's) Friendship: songs about friends and the people who have your back
        "Friendship" -> say("moodmix-Friendship", *switchUp(mood, s), "Songs about friends now, starting with ${q(s)}.",
            "For the people who've got your back. ${q(s)} first.", "A few for your friends, starting with ${q(s)}.",
            "Ride or die for the next few. Here's ${q(s)}.")
        // (8.4: Dark and Intense are Sad now, and their lines with it)
        "Sad" -> say("moodmix-Sad", *switchUp(mood, s), "The sad ones now, starting with ${q(s)}.",
            "Sometimes only a sad song will do. Here's ${q(s)}.", "A few to feel something to, ${q(s)} first.",
            "Something with weight now, starting with ${q(s)}.", "A darker set now. ${q(s)} opens it.",
            "Lights down. Something heavy, starting with ${q(s)}.", "Heavier, shadowed songs for a while. ${q(s)} first.")
        else -> say("moodmix-other", *switchUp(mood, s), "Let's change the mood. Something ${Moods.adjective(mood)}, starting with ${q(s)}.",
            "${withArticle(Moods.adjective(mood), true)} set now, starting with ${q(s)}.")
    }

    /** Mood mix: one mood (a different one from last time, rotating through them all), songs in it you know (yours, or
     *  played from a service, its mood from its file or its artist's tags) and, with new songs on, a couple you haven't
     *  heard that the DJ thinks you'll like (radios of the known ones, artists like yours) in that mood too. pool: the
     *  songs the DJ plays from (null: everything). */
    private fun setMoodMix(taste: Taste, pool: List<Track>?, only: String? = null): Pair<List<Track>, String>? {
        val withNewSongs = pool == null || withNew
        val t0 = now().toLong()
        // Songs you've played that aren't files (streams): judged by their artists' tags, a few artists at a time.
        val streamed = (taste.recent + taste.hour + taste.all.take(150))
            .filter { it.file.isNullOrEmpty() && runCatching { Moods.of(it) }.getOrNull() == null }.let(StreamLibraryRules::once)
        var lookups = 0
        for (group in if (only != null) listOf(only.split("+")) else timedMoods(MoodTally.moodOrder(Moods.ALL, said(MOODMIX_HISTORY))).map { listOf(it) }) {
            val mood = group[0]
            // Known: your songs in the moods (or the ones you picked to play from), those not played lately first
            val mine = (pool?.filter { s -> Moods.all(s).any { it in group } } ?: group.flatMap { Moods.songs(it) }.let(StreamLibraryRules::once))
            var have = ok(taste, mine).filter { songKey(it) !in used }.shuffled().sortedBy { (t0 - lastPlayed(taste, it)) < 7 * 86_400L }
            if (pool == null && have.size < 6) {
                val more = streamed.filter { s ->
                    val k = norm(WholeArtists.lead(s.artist))
                    if (!artistMoodCache.containsKey(k)) { if (lookups >= 12) return@filter false; lookups++ }
                    group.any { fitsMood(s, it, unknownFits = false) }
                }
                have = have + ok(taste, more).filter { songKey(it) !in used }.shuffled()
            }
            val knownPick = pick(have.take(60), if (withNewSongs) 4 else SET, used)
            if (knownPick.size < 2) continue
            val fresh = ArrayList<Track>()
            if (withNewSongs) {
                val notNew = known(taste) + used + knownPick.map { songKey(it) }
                val noKey = LastFm.key.isEmpty()
                // Radios of two of the known ones: songs like them, so likely in the same mood; checked by their artist's tags
                val keys = services()
                for ((i, seed) in knownPick.take(2).withIndex()) {
                    if (fresh.size >= 3) break
                    val got = Signals.djNew(seed, radio(seed, keys[i % keys.size]).filter { newToYou(it, notNew) && songKey(it) !in fresh.map { f -> songKey(f) }.toSet() })
                    fresh += got.take(10).filter { t -> group.any { fitsMood(t, it, unknownFits = noKey) } }.take(2)
                }
                // Artists like yours whose sound is this mood
                if (fresh.size < 2 && !noKey) for ((name, _) in artistsForYou(taste).take(8)) {
                    if (fresh.size >= 3) break
                    if (artistMoods(name).take(2).none { it in group }) continue
                    val info = artistTop(name) ?: continue
                    fresh += Signals.djNew(null, info.top.filter { newToYou(it, notNew) }).take(1)
                }
            }
            val news = pick(fresh, 2, used)
            // Known, known, new, known, new, known…
            val songs = KindRules.withNewOnes(knownPick, news, SET)
            if (songs.size < 3) continue
            remember(MOODMIX_HISTORY, mood); of(groupName(group))
            val intro = if (group.size > 1) groupIntro(group, songs[0]) else moodIntro(mood, songs[0])
            val tail = if (news.isNotEmpty()) " " + say("moodmix-new",
                "There are a couple of new ones in there too.",
                "And one or two you haven't heard before.",
                "Listen for a few new songs along the way, in the same mood.",
                "A new find or two is mixed in.") else ""
            return songs to intro + tail
        }
        return null
    }

    /** Your most played songs: from well down the list too (the top 150 not played by the DJ lately), at random, so
     *  it's never just the same few at the top. */
    private fun setMostPlayed(taste: Taste): Pair<List<Track>, String>? {
        val top = ok(taste, taste.all.filter { playsOf(taste, it) > 0 }).filter { !isUsed(it, used) }.take(150)
        if (top.size < 3) return null
        val songs = top.shuffled().take(SET)
        val s = songs[0]
        return songs to say("mostplayed",
            "Some of your most played, starting with ${q(s)} by ${by(s)}.",
            "From deep in your most played list. ${q(s)} first.",
            "The songs you keep coming back to, starting with ${q(s)}.",
            "${names(songs, 3)}, all from your most played.",
            "A run through your most played, with ${q(s)} by ${by(s)} to open.")
    }

    /** (blocking) n of your songs to find new music from: the ones that show most that you like them (played a lot,
     *  heard to the end, More like this, favourites, on repeat, by artists you've lately fallen for), taken in turns
     *  from what you play lately and from long-time favourites still played this year ([NewMusicRules.seeds]); none
     *  the DJ may not play. Playing from songs you picked: only from those. */
    private fun seeds(taste: Taste, n: Int): List<Track> {
        val t = now().toLong()
        val lately = taste.recent.take(30)
        val latelyKeys = lately.mapTo(HashSet()) { songKey(it) }
        val everything = scope == null || whole
        val loops = if (everything) runCatching { RepeatLoops.all().songs }.getOrDefault(emptyMap()) else emptyMap()
        val extra = if (!everything) emptyList() else runCatching { Music.favorites.tracks().take(60) }.getOrDefault(emptyList()) +
            loops.values.sortedByDescending { it.n }.take(20).map { Music.mineOf(it.track) }
        val long = (taste.all.take(150).filter { playsOf(taste, it) > 0 && t - lastPlayed(taste, it) < 365 * 86_400L } + extra)
            .filter { songKey(it) !in latelyKeys }.let(StreamLibraryRules::once)
        val phase = taste.habits?.phase.orEmpty()
        fun cand(s: Track, lately: Boolean): NewMusicRules.SeedCand<Track> {
            val (skips, full) = runCatching { Music.songStats.get(s) }.getOrDefault(0 to 0)
            return NewMusicRules.SeedCand(s, lately, plays = playsOf(taste, s), full = full, skips = skips,
                up = SignalRules.thumb(Signals.of(s)) > 0, fav = runCatching { Music.favorites.has(s) }.getOrDefault(false),
                loops = if (loops.isEmpty()) 0 else RepeatLoops.of(s)?.n ?: 0, phase = phase[statsKey("", s.artist).second].orEmpty())
        }
        val cands = (lately.map { cand(it, true) } + long.map { cand(it, false) }).filter { Signals.djMay(it.item) }
        return NewMusicRules.seeds(cands, n).ifEmpty { pick(taste.all.take(40), n, emptySet()) }
    }

    /** New for you: radios of two of your songs (see [seeds]), the songs you've never played, the ones that fit you best
     *  likelier ([Signals.djNew]). */
    private fun setFresh(taste: Taste): Pair<List<Track>, String>? {
        val seeds = seeds(taste, 2)
        if (seeds.isEmpty()) return null
        val known = known(taste) + used
        val keys = services()
        val found = seeds.mapIndexed { i, seed ->
            val got = radio(seed, keys[i % keys.size]).ifEmpty { radio(seed, keys[(i + 1) % keys.size]) }
            Signals.djNew(seed, got.filter { newToYou(it, known) })
        }
        val mixed = KindRules.interleave(found)
        val songs = pick(mixed.take(30), SET, used)
        if (songs.size < 3) return null
        val from = names(seeds)
        of("near $from")
        return songs to say("fresh",
            "Something new, picked because of $from. See what you think.",
            "Music you haven't heard yet, close to $from.",
            "A few new songs that sit next to $from. Skip anything that isn't you.",
            "New to you. If you like $from, these should fit right in.",
            "I went looking near $from, and a few songs stood out. Here they are.",
            "You've been playing $from, so here are some new songs in that direction.",
            "First plays for all of these. They sit close to $from.",
            "Something you've never heard, by way of $from.")
    }

    private fun setDeep(taste: Taste): Pair<List<Track>, String>? {
        for (name in taste.artists.take(10).shuffled().take(3)) {
            val info = artistTop(name) ?: continue   // the next artist
            val known = known(taste) + used
            val songs = Signals.djNew(null, info.top.filter { newToYou(it, known) }).take(SET)
            val who = info.name.ifEmpty { name }
            if (songs.size >= 3) of(who)
            if (songs.size >= 3) return songs to say("deep",
                "Deep cuts from $who, songs of theirs you haven't played yet.",
                "You play a lot of $who. Have you heard these?",
                "You know the big $who songs. Here are the ones further down the records.",
                "Past the singles now. The $who you haven't heard yet.",
                "Let's dig into the $who catalogue. There's good stuff down here.",
                "More $who, and all of it new to you.",
                "There's more to $who than the songs you know. Here's some of it.")
        }
        return null
    }

    private fun setGenre(taste: Taste): Pair<List<Track>, String>? {
        mineGenre(taste)?.let { return it }
        if (LastFm.key.isEmpty()) return null
        val lead = taste.artists.take(6)
        // An artist whose tags couldn't be had brings none: the other artists' tags then
        val tags = lead.map { name -> LastFmKept.tags(name).orEmpty() }
        val month = clock().monthValue
        val names = LinkedHashMap<String, String>()
        KindRules.tagWeights(tags, JUNK_TAGS).keys.filter { KindRules.genreHasSets(it, month) }.forEach { names.putIfAbsent(KindRules.genreKey(it), it) }
        // (each asks Last.fm: a few tries, then another kind of set)
        val (key, songs) = KindRules.genreOrder(names, said(GENRE_HISTORY)).take(4).firstNotNullOfOrNull { k ->
            tagSongs(names.getValue(k), taste).takeIf { it.size >= 3 }?.let { k to it } } ?: return null
        remember(GENRE_HISTORY, key, keep = GENRES_KEPT)
        val tag = names.getValue(key)
        val a = lead[tags.indexOfFirst { l -> l.take(6).any { KindRules.genreKey(it.first) == key } }.coerceAtLeast(0)]   // whose tag it is
        of(tag)
        return songs to say("genre",
            "Some $tag, since you've been playing so much $a.",
            "You've had $a on a lot lately, so let's stay with $tag.",
            "${withArticle(tag, true)} set. If you like $a, this is the same neighbourhood.",
            "$tag for the next few. You can trace this one back to $a.",
            "With $a in your ears lately, here's more $tag.",
            "Following $a a little further into $tag.")
    }

    /** Radio of what's playing (or, when no service has one of it, of one of your songs that shows most that you like
     *  it: see [seeds]): songs you've never played, as the other kinds of new songs (its lines promise "songs you might
     *  not know"), the ones that fit you best likelier. */
    private fun setLike(taste: Taste): Pair<List<Track>, String>? {
        val known = known(taste) + used
        val seeds = (listOfNotNull(Music.current()?.takeIf { Signals.djMay(it) }) + seeds(taste, 3)).let(StreamLibraryRules::once)
        for (seed in seeds.take(4)) for (key in services()) {
            val got = radio(seed, key).filter { songKey(it) != songKey(seed) && newToYou(it, known) }
            val songs = pick(Signals.djNew(seed, got).take(25), SET, used)
            if (songs.size >= 3) of("${q(seed)} by ${by(seed)}")
            if (songs.size >= 3) return songs to say("like",
                "More like ${q(seed)} by ${by(seed)}.",
                "If ${q(seed)} did something for you, stay for these.",
                "Staying close to ${q(seed)}, with a few songs from the same neighbourhood.",
                "Picking up where ${q(seed)} left off, with songs you might not know.",
                "This set starts from ${q(seed)} by ${by(seed)}, and follows on from there.",
                "${q(seed)} set the tone. Here's more in that vein.",
                "The same lane as ${q(seed)}, with songs you might not know.")
        }
        return null
    }

    private const val GENRE_HISTORY = "dj_genre_history"
    private const val GENRES_KEPT = 500   // more than there are genres: a genre forgotten would have its turn early
    /** A set from your own songs' genre tags, the genres taking turns: every one you have three songs of or more has its set
     *  before one comes back (it was always one of the three you play most: nearly always the same one). Only of one of
     *  those three does the DJ say you've been playing a lot of it. Null when no genre has enough songs now. */
    private fun mineGenre(taste: Taste): Pair<List<Track>, String>? {
        val month = clock().monthValue
        val songsOf = LinkedHashMap<String, MutableList<Track>>(); val spelt = HashMap<String, HashMap<String, Int>>()
        for (t in mySongs()) for (g in countedGenres(Music.genreOf(t)).distinctBy { KindRules.genreKey(it) }) {
            if (!KindRules.genreHasSets(g, month)) continue
            val k = KindRules.genreKey(g)
            songsOf.getOrPut(k) { ArrayList() } += t; spelt.getOrPut(k) { HashMap() }.merge(g, 1, Int::plus)
        }
        val names = songsOf.filter { it.value.size >= 3 }.keys.associateWith { k -> spelt.getValue(k).maxByOrNull { it.value }!!.key }
        if (names.isEmpty()) return null
        val weight = HashMap<String, Int>()
        // (the last 30 days' songs only: with your most played of all time, and your songs never played after them, a genre
        // you only own was one you'd been "deep in lately")
        for (t in taste.recent) for (g in countedGenres(genreOf(t))) weight.merge(KindRules.genreKey(g), 1, Int::plus)
        val lots = KindRules.playedALot(weight)
        for (k in KindRules.genreOrder(names, said(GENRE_HISTORY))) {
            val songs = pick(ok(taste, songsOf.getValue(k)).shuffled(), SET, used)
            if (songs.size < 3) continue   // (its songs played lately: its turn is kept for the next time)
            remember(GENRE_HISTORY, k, keep = GENRES_KEPT)
            val name = names.getValue(k).lowercase()
            of(name)
            return songs to if (k in lots) say("genre-mine",
                "Some $name from your collection. You've been playing a lot of it lately.",
                "You've been deep in $name lately. Here's more of yours.",
                "Let's go through your $name, starting with ${q(songs[0])}.",
                "${withArticle(name, true)} set, all from your own shelves.",
                "$name for the next few, from your collection.")
            else say("genre-turn",
                "Time for some $name, from your own collection.",
                "Let's go through your $name, starting with ${q(songs[0])}.",
                "${withArticle(name, true)} set, all from your own shelves.",
                "Switching over to $name for the next few.",
                "It's $name's turn. ${q(songs[0])} first.")
        }
        return null
    }

    /** A song's genre tag as its file says ("" when it has none): of your copy of it, when it's a song you have. */
    private fun genreOf(t: Track): String {
        val mine = t.takeIf { it.file != null } ?: (taste ?: loadTaste()).mine[songKey(t)] ?: return ""
        return Music.genreOf(mine).takeIf { it != "Unknown genre" } ?: ""
    }

    /** Your songs whose genre tag fits genre ("rock": Rock, Indie Rock…), the ones you play less often first, so a
     *  genre set brings back songs as well as favourites. */
    private fun genreSongs(genre: String, taste: Taste): List<Track> {
        val fits = mySongs().filter { genreFits(Music.genreOf(it), genre) }
        if (fits.size < 3) return emptyList()
        if (lot.get() != null) return askedOf(fits)
        return pick(ok(taste, fits).ifEmpty { fits }.shuffled(), SET, used)
    }

    /** Songs Last.fm files under tag, the ones by artists you play first. */
    private fun tagSongs(tag: String, taste: Taste): List<Track> {
        if (LastFm.key.isEmpty()) return emptyList()
        val rows = runCatching { LastFm.call("tag.getTopTracks", params = mapOf("tag" to tag, "limit" to 100)).path("tracks", "track").list }
            .getOrNull() ?: return emptyList()
        val yours = taste.artists.map { norm(it) }.toSet()
        val pool = KindRules.yoursFirst(rows.mapNotNull { x ->
            val name = x["name"].str ?: return@mapNotNull null
            val artist = x["artist"]["name"].str ?: return@mapNotNull null
            val img = x["image"].list.reversed().firstNotNullOfOrNull { it["#text"].str?.takeIf { s -> s.isNotEmpty() } } ?: ""
            Music.fmSong(name, artist, img, taste.mine)
        }, yours)   // stable: Last.fm's order within each
        return pick(pool, SET, used)
    }

    // ---- what the DJ tells you between sets ----
    // How the DJ says numbers and times is ScriptRules' own: these hand on.
    private fun month(t: Long): String = ScriptRules.month(t, ZoneId.systemDefault())
    private fun hoursText(h: Double) = ScriptRules.hoursText(h)
    private fun hourName(h: Int) = ScriptRules.hourName(h)
    private fun ordinal(n: Int) = ScriptRules.ordinal(n)

    /** (blocking) Something the DJ can tell you, about the songs coming up or your listening: how long you've spent
     *  on a song, when you first played it, that you never skip it (or always do), your artists, genres and moods, the
     *  hours you listen at, a year's number one… Each fact has a key ("hours:<song>", "top-artist-month"); one is
     *  picked at random from the ones not told in the last 15 (fewer when there are few to tell). Null when it knows
     *  nothing worth saying. */
    fun fact(next: List<Track> = emptyList()): String? = runCatching {
        val taste = loadTaste()
        val f = taste.facts
        val nowS = now().toLong()
        val out = LinkedHashMap<String, String>()   // key to what the DJ says
        val rows = runCatching { Music.songStats.rows() }.getOrDefault(emptyList())
        val artistRank = FactRules.artistRanks(shownArtists(f.artistAll))
        // A milestone coming up (a song's 100th play…) is always told
        for (s in next.take(4)) {
            val n = saidPlays(taste, s) + 1
            if (KindRules.milestone(n)) {
                val key = "milestone:${songKey(s)}:$n"
                if (key !in said(FACT_HISTORY)) {
                    remember(FACT_HISTORY, key)
                    return@runCatching say("fact-milestone",
                        "One to notice, coming up is your ${num(n)}th play of ${q(s)}.",
                        "In this set, ${q(s)} reaches ${num(n)} plays.",
                        "${q(s)} is about to hit ${num(n)} plays. Worth marking.")
                }
            }
        }
        val topMood = FactRules.topMood(f.calMood)   // (this month: the calendar month, as everything the DJ calls a month)
        val streakDays = taste.streak.associate { songKey(it.first) to it.second }
        val yearAgo = taste.dayAgo[1].orEmpty().map { songKey(it) }.toSet()
        // The songs coming up
        for (s in next.take(4)) {
            val k = Stats.statsKey(s.title, s.artist)
            val id = "${k.first}|${k.second}"
            val n = saidPlays(taste, s)
            streakDays[songKey(s)]?.let { d -> out["streak:$id"] = say("v-streak", "You've played ${q(s)} on $d of the last seven days. It's in this set too.", "${q(s)} has been on $d of your last seven days. It's here again.", "$d days out of the last seven, you've played ${q(s)}. It's in this set.") }
            if (songKey(s) in yearAgo) out["year-ago:$id"] = say("v-year-ago", "A year ago this week you were playing ${q(s)} as well.", "This week last year, ${q(s)} was in your rotation too.", "${q(s)} was on for you a year ago this week.")
            if (topMood != null && topMood in runCatching { Moods.all(s) }.getOrDefault(emptyList()))
                out["mood-next:$id"] = say("v-mood-next", "${q(s)} is ${withArticle(Moods.adjective(topMood))} one, the mood you've played most this month.", "The mood you've played most this month is ${Moods.adjective(topMood)}, and ${q(s)} fits it.")
            WholeArtists.lead(s.artist).takeIf { it.isNotEmpty() }?.let { a ->
                f.artistFirst[a]?.let { t ->
                    val m = f.calArtist[a] ?: 0
                    val monthStart = TasteRules.monthStarts(LocalDate.now(), ZoneId.systemDefault()).first
                    // ("found this month": first played in this calendar month, and this month's plays)
                    when (FactRules.artistSince(nowS, t, m).takeIf { it != "new" || t >= monthStart }) {
                        "since" -> out["artist-since:$a"] = say("v-artist-since", "You've been listening to $a since ${month(t)}.", "$a has been with you since ${month(t)}.", "Your first play of $a was back in ${month(t)}.")
                        "new" -> out["artist-new:$a"] = say("v-artist-new", "You only found $a this month, and you've played them ${num(m)} times already.", "$a is new to you this month. ${num(m)} plays so far.", "${num(m)} plays of $a already, and you only found them this month.")
                        else -> {}
                    }
                }
            }
            val dur = s.duration.takeIf { it > 0 } ?: taste.mine[songKey(s)]?.duration ?: 0.0
            FactRules.timeWith(n, dur)?.let { (unit, amount) ->
                if (unit == "hours") out["hours:$id"] = say("v-hours", "You've spent about ${hoursText(amount)} hours with ${q(s)}. That's ${num(n)} plays.", "${num(n)} plays of ${q(s)} comes to about ${hoursText(amount)} hours.", "About ${hoursText(amount)} hours of your listening is ${q(s)} alone. ${num(n)} plays.")
                else out["minutes:$id"] = say("v-minutes", "You've played ${q(s)} ${num(n)} times, about ${amount.toInt()} minutes of it.", "${num(n)} plays of ${q(s)}, about ${amount.toInt()} minutes in all.")
            }
            firstAndSince(taste, s)?.let { (t, n) ->   // (n here: the plays since that first one)
                val days = ((nowS - t) / 86_400L).toInt()
                when (FactRules.firstPlay(nowS, t, n)) {
                    "first" -> out["first:$id"] = say("v-first", "You first played ${q(s)} back in ${month(t)}.", "${q(s)} goes back to ${month(t)} for you.", "Your first play of ${q(s)} was in ${month(t)}.")
                    "crush" -> out["crush:$id"] = say("v-crush", "You found ${q(s)} ${daysText(days)} ago, and you've played it ${num(n)} times since.", "${q(s)} is only ${daysText(days)} old for you, and it's at ${num(n)} plays.", "${num(n)} plays of ${q(s)} in the $days days since you found it.")
                    else -> {}
                }
            }
            runCatching { Music.songStats.get(s) }.getOrNull()?.takeIf { it.first + it.second > 0 }?.let { (sk, full) ->
                when (FactRules.skipsOf(sk, full)) {
                    "never" -> out["never-skipped:$id"] = say("v-never-skipped-song", "You've heard ${q(s)} all the way through ${num(full)} times, and never skipped it.", "${num(full)} full plays of ${q(s)}, and not one skip.", "You've never skipped ${q(s)}. ${num(full)} times, start to finish.")
                    "skipped" -> out["skipped:$id"] = say("v-skipped", "You've skipped ${q(s)} ${num(sk)} times. Maybe today it lands.", "${q(s)} has been skipped ${num(sk)} times. Here it is again.")
                    else -> {}
                }
            }
            rankOf(taste, s).takeIf { KindRules.topTen(it, n) }?.let { i ->
                out["top-ten:$id"] = if (i == 0) say("v-top-ten-first", "${q(s)} is your most played song of all time.", "Nothing has more plays from you than ${q(s)}.", "${q(s)} sits at number one for you, all time.")
                    else say("v-top-ten", "${q(s)} is in your all time top ten. Number ${ordinal(i + 1)}.", "${q(s)} is number ${ordinal(i + 1)} among your most played songs of all time.")
            }
            val lead = WholeArtists.lead(s.artist)
            artistRank[lead.lowercase()]?.takeIf { FactRules.rankTold(it.second) }?.let { (r, plays) ->
                out["artist-rank:$lead"] = if (r == 1) say("v-artist-rank-first", "$lead is your most played artist of all time, with ${num(plays)} plays.", "Nobody has more plays from you than $lead. ${num(plays)} in all.")
                    else say("v-artist-rank", "$lead is number ${ordinal(r)} among your most played artists, with ${num(plays)} plays.", "With ${num(plays)} plays, $lead is your number ${ordinal(r)} artist of all time.")
            }
        }
        // Your moods
        FactRules.moodShare(f.calMood, MoodTally.plays(taste.moodPlays,
            TasteRules.monthStarts(LocalDate.now(), ZoneId.systemDefault()).first, Long.MAX_VALUE))?.let { (m, percent) ->
            out["mood-month"] = say("v-mood-month", "Lately it's been mostly ${Moods.adjective(m)} songs, $percent percent of what you played from your collection this month.", "$percent percent of what you played from your collection this month was ${Moods.adjective(m)}.")
        }
        taste.moodHour.maxByOrNull { it.value }?.takeIf { it.value >= 10 }?.let { (m, _) ->
            out["mood-hour"] = say("v-mood-hour", "Around this time of day, you usually go for something ${Moods.adjective(m)}.", "At this hour you tend to play ${Moods.adjective(m)} songs.", "This time of day usually means something ${Moods.adjective(m)} for you.")
        }
        moodFacts(taste, nowS, out)
        // Your artists and songs
        val byMonth = shownArtists(f.calArtist).entries.sortedByDescending { it.value }
        byMonth.getOrNull(0)?.takeIf { it.value >= 10 }?.let { (a, n) -> out["top-artist-month"] = say("v-top-artist-month", "Your most played artist this month is $a, with ${num(n)} plays.", "$a leads your month so far. ${num(n)} plays.", "Nobody has had more plays from you this month than $a. ${num(n)} of them.") }
        byMonth.getOrNull(1)?.takeIf { it.value >= 8 }?.let { (b, n) ->
            out["second-artist-month"] = say("v-second-artist-month", "Second most played this month: $b, with ${num(n)} plays, just behind ${byMonth[0].key}.", "$b is second for you this month with ${num(n)} plays, right behind ${byMonth[0].key}.")
        }
        shownArtists(f.artistAll).maxByOrNull { it.value }?.takeIf { it.value >= 50 }?.let { (a, n) -> out["top-artist-all"] = say("v-top-artist-all", "All time, you've played $a ${num(n)} times. More than anyone else.", "$a is your most played artist of all. ${num(n)} plays.", "${num(n)} plays of $a over the years. That's your highest for any artist.") }
        if (f.artistAll.size >= 50) out["artists-count"] = say("v-artists-count", "You've listened to ${num(f.artistAll.size)} different artists.", "${num(f.artistAll.size)} different artists have had a play from you.")
        if (f.count.size >= 200) out["songs-count"] = say("v-songs-count", "You've played ${num(f.count.size)} different songs. That's a deep collection.", "${num(f.count.size)} different songs have come through your rotation.")
        f.calTop?.takeIf { it.second >= 5 && !StatHides.play(it.first.title, it.first.artist, "") }
            ?.let { (h, n) -> Track("", title = h.title, artist = h.artist, plays = n) }?.let { s ->
            out["top-song-month"] = say("v-top-song-month", "Your most played song this month is ${q(s)} by ${by(s)}, with ${num(s.plays)} plays.", "${q(s)} by ${by(s)} is your song of the month so far. ${num(s.plays)} plays.", "This month's most played is ${q(s)} by ${by(s)}, ${num(s.plays)} times.")
        }
        // Your genre lately, as your own files name it
        val genres = HashMap<String, Int>()
        for (t in taste.recent) for (g in countedGenres(genreOf(t))) genres.merge(g.lowercase(), maxOf(1, t.plays), Int::plus)
        genres.maxByOrNull { it.value }?.takeIf { it.value >= 15 }?.let { (g, _) ->
            out["top-genre-month"] = say("v-top-genre-month", "Your top genre lately is $g. More of it than anything else these last few weeks.", "It's been a $g stretch for you lately. More of that than anything else.")
        }
        // When you listen
        FactRules.peakHour(f.hours)?.let { out["peak-hour"] = say("v-peak-hour", "You do most of your listening around ${hourName(it)}.", "Your busiest hour for music is around ${hourName(it)}.") }
        FactRules.nightShare(f.hours, f.total)?.let { night -> out["night-share"] = say("v-night-share", "About $night percent of your listening happens after midnight.", "After midnight accounts for about $night percent of your listening.") }
        FactRules.morningShare(f.hours, f.total)?.let { early -> out["morning-share"] = say("v-morning-share", "About $early percent of your listening happens before 10 AM.", "Before 10 AM accounts for about $early percent of your listening.") }
        if (f.monthPlays >= 100) out["month-plays"] = say("fact-month-plays",
            "You've played ${num(f.monthPlays)} songs so far this month.",
            "${num(f.monthPlays)} plays this month, and it's not over.")
        val calStart = TasteRules.monthStarts(LocalDate.now(), ZoneId.systemDefault()).first
        f.artistFirst.entries.filter { it.value >= calStart && (f.calArtist[it.key] ?: 0) >= 15 && !StatHides.artist(it.key) }.maxByOrNull { f.calArtist[it.key] ?: 0 }?.let { (a, _) ->
            out["new-artist-month"] = say("v-new-artist-month", "Your discovery of the month is $a. ${num(f.calArtist[a] ?: 0)} plays since you found them.", "$a is this month's find. ${num(f.calArtist[a] ?: 0)} plays already.")
        }
        if (f.total >= 1000) out["total-plays"] = say("v-total-plays", "That's ${num(f.total)} plays, all told.", "All together, you're at ${num(f.total)} plays.")
        FactRules.yearsBack(nowS, f.since)?.let { years -> out["since"] = say("v-since", "Your listening goes back to ${month(f.since)}, over ${num(years)} years of music.", "Over ${num(years)} years of your music are on record, back to ${month(f.since)}.") }
        // Your years
        val thisYear = LocalDate.now().year
        for ((y, top) in f.yearTop) if (y < thisYear && top.second >= 10)
            out["year-top:$y"] = say("v-year-top", "Your number one song of $y was “${saidTitle(top.first.title)}” by ${WholeArtists.lead(top.first.artist)}, with ${num(top.second)} plays.", "In $y, “${saidTitle(top.first.title)}” by ${WholeArtists.lead(top.first.artist)} had more plays from you than any other song. ${num(top.second)} of them.")
        FactRules.busiestYear(f.yearPlays)?.let { (y, n) ->
            out["busiest-year"] = if (y == thisYear) say("v-busiest-year-now", "This is already your biggest year for music, with ${num(n)} plays so far.", "${num(n)} plays so far, and this is already your biggest year for music.")
                else say("v-busiest-year", "Your biggest year for music was $y, with ${num(n)} plays.", "$y is still your biggest year for music. ${num(n)} plays.")
        }
        // Skips
        rows.filter { it.second >= 5 }.maxByOrNull { it.second }?.let { (t, sk, _) ->
            out["most-skipped"] = say("v-most-skipped", "The song you skip most is ${q(t)}, with ${num(sk)} skips. It stays in rotation for when the mood is right.", "${q(t)} is your most skipped song, at ${num(sk)}. It stays in rotation all the same.")
        }
        rows.filter { it.second == 0 }.maxByOrNull { it.third }?.takeIf { it.third >= 15 }?.let { (t, _, full) ->
            out["never-skipped"] = say("v-never-skipped", "You've never skipped ${q(t)}. ${num(full)} times, start to finish.", "${num(full)} plays of ${q(t)}, every one to the end.")
        }
        val skips = rows.sumOf { it.second }; val outs = rows.sumOf { it.third }
        if (skips >= 25) out["skips-all"] = say("v-skips-all", "You've skipped ${num(skips)} songs in all. A skip never takes a song out of rotation, it only means the mood wasn't right.", "${num(skips)} skips in all. A skipped song stays in rotation, it only means the mood wasn't right.")
        runCatching { Music.songStats.rows(nowS - 7 * 86_400L) }.getOrNull()?.let { wk ->
            val n = wk.sumOf { it.second }
            if (n >= 10) out["skips-week"] = say("v-skips-week", "You've skipped ${num(n)} songs this week. I'll keep looking for the right ones.", "${num(n)} skips this week. I'll keep adjusting.")
            wk.filter { it.second >= 3 }.maxByOrNull { it.second }?.let { (t, sk, _) ->
                out["skipped-week:${songKey(t)}"] = say("v-skipped-week", "This week you skipped ${q(t)} ${num(sk)} times. It'll come round again another day.", "${q(t)} got skipped ${num(sk)} times this week. It'll be back another day.")
            }
        }
        FactRules.heardOutPercent(skips, outs)?.let { percent -> out["heard-out"] = say("v-heard-out", "You hear $percent percent of songs all the way through.", "$percent percent of the songs you start, you finish.") }
        collectionFacts(taste, nowS, next, out)
        // The subjects take turns (FactTopics): skips, moods, an artist, your collection… each waits for the others
        if (!moodSetsOn) out.keys.removeAll { MoodTalkRules.tells(it) }
        val key = NoRepeat.pickTurn(out.keys.toList(), said(FACT_HISTORY), FactTopics::of, NO_REPEAT) ?: return@runCatching null
        remember(FACT_HISTORY, key)
        out.getValue(key)
    }.getOrNull()

    /** Facts about your collection and the songs coming up in it: how big it is and how long it would play, who you
     *  have most of, its longest song, its albums and genres, what you added lately and haven't played yet, your
     *  starred songs and your playlists, last year's plays; and of a song coming up, how long since you played it, how
     *  many songs of its artist, its album and its genre you have, and that you starred it. Into out, by key. */
    private fun collectionFacts(taste: Taste, nowS: Long, next: List<Track>, out: MutableMap<String, String>) {
        val f = taste.facts
        val mine = runCatching { mySongs() }.getOrDefault(emptyList())
        fun lead(t: Track) = WholeArtists.lead(t.artist)
        val byArtist = FactRules.songsByArtist(mine.map { lead(it) })
        val genres = FactRules.genreCounts(mine.map { genreOf(it) })
        if (mine.size >= 50) {
            out["library-size"] = say("fact-library-size",
                "Your collection holds ${num(mine.size)} songs by ${num(byArtist.size)} artists.",
                "${num(mine.size)} songs in your collection, from ${num(byArtist.size)} artists.")
            val secs = mine.sumOf { it.duration }
            FactRules.libraryHours(secs)?.let { hours -> out["library-hours"] = say("v-library-hours", "Played end to end, your collection would run about ${num(hours)} hours.", "There are about ${num(hours)} hours of music in your collection.") }
            byArtist.maxByOrNull { it.value }?.takeIf { it.value >= 10 }?.let { (a, n) ->
                out["library-artist"] = say("v-library-artist", "You have more songs by $a than by anyone else. ${num(n)} of them.", "$a has the most songs in your collection. ${num(n)}.")
            }
            mine.filter { it.duration >= 420 }.maxByOrNull { it.duration }?.let { t ->
                out["library-longest"] = say("v-library-longest", "The longest song in your collection is ${q(t)} by ${by(t)}, at ${(t.duration / 60).toInt()} minutes.", "At ${(t.duration / 60).toInt()} minutes, ${q(t)} by ${by(t)} is the longest song you have.")
            }
            val albums = mine.filter { it.album.isNotBlank() }.map { norm(lead(it)) to albumBase(it.album) }.distinct().size
            if (albums >= 20) out["library-albums"] = say("v-library-albums", "There are ${num(albums)} albums and singles in your collection.", "Your collection holds ${num(albums)} albums and singles.")
            val unplayed = mine.count { playsOf(taste, it) == 0 }
            if (FactRules.unplayedTold(f.total, unplayed)) out["library-unplayed"] = say("v-library-unplayed", "${num(unplayed)} songs in your collection are still waiting for a first play.", "${num(unplayed)} songs you have haven't had their first play yet.")
            val added = FactRules.addedLately(mine.map { it.added }, nowS)
            if (added >= 5) out["library-added"] = say("v-library-added", "You've added ${num(added)} songs to your collection in the last month.", "${num(added)} new songs have joined your collection in the last month.")
            genres.maxByOrNull { it.value }?.takeIf { it.value >= 20 }?.let { (g, n) -> out["library-genre"] = say("v-library-genre", "The genre you own the most of is $g. ${num(n)} songs.", "$g makes up more of your collection than any other genre. ${num(n)} songs.") }
            if (genres.size >= 8) out["library-genres"] = say("v-library-genres", "Your collection covers ${num(genres.size)} genres.", "There are ${num(genres.size)} genres in your collection.")
        }
        val starred = runCatching { mine.count { Music.favorites.has(it) } }.getOrDefault(0)
        if (starred >= 5) out["favorites-count"] = say("v-favorites-count", "You've starred ${num(starred)} songs in your collection.", "${num(starred)} songs in your collection carry a star.")
        runCatching { Music.lists.all().filter { it.discovery == null } }.getOrNull()?.takeIf { it.size >= 3 }?.let { lists ->
            val big = lists.maxByOrNull { it.tracks.size }
            out["playlists"] = if (big != null && big.tracks.size >= 10) say("v-playlists-biggest", "You keep ${num(lists.size)} playlists. The biggest is ${big.name}, with ${num(big.tracks.size)} songs.", "Of your ${num(lists.size)} playlists, ${big.name} is the biggest, with ${num(big.tracks.size)} songs.")
                else say("v-playlists", "You keep ${num(lists.size)} playlists.", "You've built ${num(lists.size)} playlists.")
        }
        val thisYear = LocalDate.now().year
        f.yearPlays[thisYear - 1]?.takeIf { it >= 100 }?.let { n -> out["year-plays:${thisYear - 1}"] = say("v-year-plays", "Last year you played ${num(n)} songs.", "Last year came to ${num(n)} plays.") }
        f.yearPlays[thisYear]?.takeIf { it >= 100 }?.let { n -> out["year-so-far"] = say("v-year-so-far", "${num(n)} plays so far this year.", "This year you're at ${num(n)} plays.") }
        // The songs coming up
        for (s in next.take(4)) {
            val k = Stats.statsKey(s.title, s.artist)
            val id = "${k.first}|${k.second}"
            lastPlayed(taste, s).takeIf { FactRules.longUnheard(nowS, it) }?.let { t ->
                out["last-played:$id"] = say("v-last-played", "You haven't played ${q(s)} since ${month(t)}. It's in this set.", "${q(s)} hasn't had a play since ${month(t)}. It's coming up.", "It's been since ${month(t)} for ${q(s)}. It's in this set.")
            }
            val a = lead(s)
            byArtist[a]?.takeIf { it >= 8 }?.let { n -> out["artist-songs:$a"] = say("v-artist-songs", "You have ${num(n)} songs by $a in your collection.", "There are ${num(n)} songs by $a in your collection.") }
            // (How many songs of its album you have was told here for a day: the owner found it said little. Taken out.)
            val g = genreOf(s)
            genres[g]?.takeIf { it >= 10 }?.let { n -> out["genre-song:$id"] = say("v-genre-song", "${q(s)} is one of ${num(n)} $g songs you have.", "You have ${num(n)} $g songs. ${q(s)} is one of them.") }
            if (runCatching { Music.favorites.has(s) }.getOrDefault(false)) out["favorite:$id"] = say("v-favorite", "${q(s)} is one of the songs you've starred.", "${q(s)} carries one of your stars.")
        }
    }

    /** Facts about your moods (see [MoodTally]), from every play of your songs whose mood is known: this week's and
     *  all time's top mood, a mood you've gone for more than usual this month, your go-to song in a mood, the time of
     *  day you lean to a mood, how much of it is Hype, and a mood you've drifted away from. Into out, by key. */
    private fun moodFacts(taste: Taste, nowS: Long, out: MutableMap<String, String>) {
        val plays = taste.moodPlays
        if (plays.size < 20) return
        val day = 86_400L
        val week = MoodTally.counts(plays, nowS - 7 * day, nowS + 1)
        // This month and last: calendar months (not the last thirty days and the thirty before)
        val (monthStart, lastStart) = TasteRules.monthStarts(LocalDate.now(), ZoneId.systemDefault())
        val month = MoodTally.counts(plays, monthStart, nowS + 1)
        val before = MoodTally.counts(plays, lastStart, monthStart)
        val all = MoodTally.counts(plays, Long.MIN_VALUE, Long.MAX_VALUE)
        // (8.4.12) each span's plays, each once: a song counts in every one of its moods, so the moods add up to more
        val weekN = MoodTally.plays(plays, nowS - 7 * day, nowS + 1); val monthN = MoodTally.plays(plays, monthStart, nowS + 1)
        val beforeN = MoodTally.plays(plays, lastStart, monthStart); val allN = MoodTally.plays(plays, Long.MIN_VALUE, Long.MAX_VALUE)
        fun adj(m: String) = Moods.adjective(m)
        MoodTally.top(week, minPlays = 15)?.let { (m, n) ->
            out["mood-week"] = say("fact-mood-week",
                "This week it's been mostly ${adj(m)} songs. ${num(n)} plays of them.",
                "The mood of your week is ${m}. ${MoodTally.percent(week, m, weekN)} percent of what you played from your collection.",
                "If this week had a mood, it'd be $m. You played ${num(n)} ${adj(m)} songs.")
        }
        // Now and then a mood other than your top one: any mood you've played enough of, picked at random each time
        // (each is its own fact, so they take turns), so you hear how much of everything you play, not just the most
        for (m in all.filter { it.value >= 15 }.keys.shuffled().take(3)) {
            val n = all.getValue(m)
            val mo = month[m] ?: 0
            out["mood-any:$m"] = say("fact-mood-any",
                "${MoodTally.percent(all, m, allN)} percent of what you play from your collection is ${adj(m)}. That's ${num(n)} plays.",
                "${m.replaceFirstChar { it.uppercase() }} songs: ${num(n)} plays all told" + (if (mo > 0) ", and ${num(mo)} this month." else ", but none this month."),
                "You've played ${num(n)} ${adj(m)} songs, ${MoodTally.percent(all, m, allN)} percent of your listening.",
                if (mo > 0) "This month you've played ${num(mo)} ${adj(m)} songs, ${MoodTally.percent(month, m, monthN)} percent of the month."
                    else "${m.replaceFirstChar { it.uppercase() }} songs: ${num(n)} plays all told, though none this month.")
        }
        MoodTally.top(all, minPlays = 100)?.let { (m, n) ->
            out["mood-all"] = say("v-mood-all", "All time, the mood you play most is $m. ${num(n)} plays, ${MoodTally.percent(all, m, allN)} percent of your music.", "$m is your most played mood of all. ${num(n)} plays, ${MoodTally.percent(all, m, allN)} percent of your music.")
        }
        MoodTally.shift(month, before, nowTotal = monthN, beforeTotal = beforeN)?.let { (m, was, pct) ->
            out["mood-shift:$m"] = say("fact-mood-shift",
                "You've been going for more $m than usual. Up from $was percent last month to $pct percent now.",
                "Your $m songs went from $was percent of your plays to $pct percent this month.",
                "More ${adj(m)} songs from you lately. About $pct percent this month, from $was percent before.")
        }
        // Your go-to song in your top mood of the month (else of all time)
        val topMood = MoodTally.top(month, minPlays = 20)?.first ?: MoodTally.top(all, minPlays = 50)?.first
        if (topMood != null) MoodTally.topSong(plays, topMood, minPlays = 5)?.let { (song, n) ->
            moodSong(song)?.let { t ->
                out["mood-song:$topMood"] = say("v-mood-song", "Your most played ${adj(topMood)} song is ${q(t)} by ${by(t)}. ${num(n)} plays.", "Of your ${adj(topMood)} songs, ${q(t)} by ${by(t)} has the most plays. ${num(n)}.")
            }
        }
        // The time of day you lean to a mood
        val zone = ZoneId.systemDefault()
        MoodTally.leanings(plays, { Instant.ofEpochSecond(it).atZone(zone).hour }).entries
            .maxByOrNull { it.value.second }?.let { (m, lean) ->
                val part = lean.first
                out["mood-time:$m"] = when (part) {
                    "late night" -> say("v-mood-time-night", "Late at night you turn to ${adj(m)} songs. Your $m plays climb after ten.", "After ten at night is when your ${adj(m)} songs get most of their plays.")
                    "morning" -> say("v-mood-time-morning", "Mornings are for $m. That's when you play the most ${adj(m)} songs.", "Your ${adj(m)} songs get most of their plays in the morning.")
                    "afternoon" -> say("v-mood-time-afternoon", "Your afternoons lean $m. That's when the ${adj(m)} songs come out.", "Afternoon is when your ${adj(m)} songs get most of their plays.")
                    else -> say("v-mood-time-evening", "Evenings are when you play the most ${adj(m)} music.", "Your ${adj(m)} songs get most of their plays in the evening.")
                }
            }
        // (8.4, the owner's) The month this past year most given to one mood: "December was your most Calm month"
        run {
            val since = now().toLong() - 365L * 86_400
            val byMonth = HashMap<Int, HashMap<String, Int>>()
            for (p in plays) if (p.t >= since && p.mood.isNotBlank())
                byMonth.getOrPut(Instant.ofEpochSecond(p.t).atZone(zone).monthValue - 1) { HashMap() }.merge(MoodRules.canon(p.mood), 1, Int::plus)
            val playsIn = plays.filter { it.t >= since && it.mood.isNotBlank() }.map { it.t to it.song }.toSet()
                .groupingBy { Instant.ofEpochSecond(it.first).atZone(zone).monthValue - 1 }.eachCount()
            MoodTally.moodiestMonth(byMonth, minPlays = 40, playsIn = playsIn)?.let { (m, mood, pct) ->
                val month = Wrapped.MONTH_NAMES[m]
                out["mood-month:$mood"] = say("fact-mood-month",
                    "$month was your most ${Moods.adjective(mood)} month this year. $pct percent of what you played was $mood.",
                    "Of all your months this year, $month leaned $mood the most. About $pct percent.",
                    "Your most $mood month this year? $month, at $pct percent of your plays.")
            }
        }
        // Energetic's share (8.4: Hype's until Party and Hype became Energetic)
        val hype = MoodTally.percent(all, "Energetic", allN)
        if (allN >= 100 && hype >= 5) out["mood-hype"] = if (hype >= 25) say("v-mood-hype-lots", "About $hype percent of your listening is high energy. You like it loud.", "Energetic songs make up about $hype percent of your listening. That's a lot of it.")
            else say("v-mood-hype", "About $hype percent of your music is Energetic.", "Energetic songs account for about $hype percent of your music.")
        // A mood you've drifted away from
        MoodTally.neglected(all, month, allTotal = allN, recentTotal = monthN)?.let { m ->
            out["mood-neglected:$m"] = say("v-mood-neglected", "You used to play a lot of ${adj(m)} songs, but hardly any lately. One might turn up soon.", "Your ${adj(m)} songs got a lot of plays once. Not so much lately.")
        }
    }

    // ---- artists you might like ----
    @Serializable
    private data class Similar(val at: Long, val names: List<Pair<String, Double>>)
    private val similarCache = ConcurrentHashMap<String, Similar>()
    private val SIMILAR_MAP by lazy { kotlinx.serialization.builtins.MapSerializer(String.serializer(), Similar.serializer()) }
    private val similarFile get() = File(Music.ctx.filesDir, "similar-artists.json")
    @Volatile private var similarLoaded = false

    private fun deezer(url: String) = runCatching { Pictures.deezerPace(); httpJson(url) }.getOrNull()

    /** In a test: the artists like an artist, in place of asking Last.fm and Deezer (null in the app). */
    @Volatile var similarStandIn: ((String) -> List<Pair<String, Double>>)? = null
    /** (blocking) Artists like name, each with how alike (0–1): Last.fm's similar artists, else Deezer's related ones;
     *  kept for a month (and used however old while neither can be reached). */
    internal fun similarTo(name: String): List<Pair<String, Double>> {
        similarStandIn?.let { return it(name) }
        synchronized(similarCache) {
            if (!similarLoaded) {
                similarLoaded = true
                runCatching { readText(similarFile)?.let { JSON.decodeFromString(SIMILAR_MAP, it) } }.getOrNull()?.let { similarCache.putAll(it) }
            }
        }
        val key = norm(name)
        val had = similarCache[key]
        if (had != null && LastFmKeepRules.fresh(had.at, now().toLong(), had.names.isEmpty())) return had.names
        var answered = false   // (9.1.9: neither reached: not kept as "nobody's like them", for a month)
        var got: List<Pair<String, Double>> = emptyList()
        if (LastFm.key.isNotEmpty() && !LastFm.away) got = runCatching {
            LastFm.call("artist.getSimilar", params = mapOf("artist" to name, "limit" to 30, "autocorrect" to 1)).path("similarartists", "artist").list
                .mapNotNull { a -> (a["name"].str ?: return@mapNotNull null) to (a["match"].str?.toDoubleOrNull() ?: a["match"].dbl ?: 0.5) }
        }.onSuccess { answered = true }.onFailure { if (it is LastFmError && it.code == 6) answered = true }.getOrDefault(emptyList())   // (6: it doesn't know them)
        if (LastFm.away && had != null && had.names.isNotEmpty()) return had.names
        if (got.isEmpty()) got = runCatching {
            val id = deezer("https://api.deezer.com/search/artist?q=${java.net.URLEncoder.encode(name, "UTF-8")}&limit=3")!!.also { answered = true }["data"].list
                .firstOrNull { norm(it["name"].str ?: "") == key }?.let { it["id"].long } ?: return@runCatching emptyList()
            deezer("https://api.deezer.com/artist/$id/related?limit=25")!!["data"].list.mapIndexedNotNull { i, a ->
                (a["name"].str ?: return@mapIndexedNotNull null) to (1.0 - i / 30.0) }
        }.getOrDefault(emptyList())
        if (!answered) return had?.names.orEmpty()
        similarCache[key] = Similar(now().toLong(), got)
        runCatching { writeAtomic(similarFile, JSON.encodeToString(SIMILAR_MAP, similarCache.toMap())) }
        return got
    }

    /** (blocking) The artists you might like, best first, each with the ones of yours it's like: the artists you play
     *  most (all told, from Last.fm and every import, and lately counted double), each one's similar artists added up,
     *  the ones you already play left out. */
    private fun artistsForYou(taste: Taste): List<Pair<String, List<String>>> {
        val f = taste.facts
        val known = (f.artistAll.filterValues { it >= 3 }.keys + taste.mine.values.map { WholeArtists.lead(it.artist) }).map { norm(it) }.toSet()
        // Similar artists: Last.fm's blended with the ones you play in the same sittings; artists whose new songs went
        // badly before (skipped, not kept) and the ones you said no to are left out
        val near = taste.habits?.near.orEmpty()
        val bad = Signals.introSuccess().filterValues { it < 0.25 }.keys
        return KindRules.artistsForYou(f.artistAll, f.artistMonth, taste.artists, known, taste.habits?.phase.orEmpty()) { a -> HabitRules.similar(similarTo(a), near[statsKey("", a).second].orEmpty()) }
            .filter { (a, _) -> statsKey("", a).second !in bad && Signals.ofArtist(a).let { s -> s == null || (s.noAuto == 0L && SignalRules.thumb(s) >= 0) } }
    }

    private val introduced: MutableSet<String> = ConcurrentHashMap.newKeySet()   // the artists for you the DJ played already

    /** Artists you might like: two you don't play yet, a few of each one's best known songs. */
    private fun setDiscover(taste: Taste): Pair<List<Track>, String>? {
        val known = known(taste) + used
        val picked = ArrayList<Pair<String, List<String>>>(); val songs = ArrayList<Track>()
        for ((name, because) in artistsForYou(taste).filter { norm(it.first) !in introduced }.take(12).shuffled()) {
            val info = artistTop(name) ?: continue
            val top = Signals.djNew(null, info.top.filter { newToYou(it, known) }).take(3)
            if (top.size < 2) continue
            picked += (info.name.ifEmpty { name }) to because; songs += top
            introduced += norm(name)
            if (picked.size == 2) break
        }
        if (songs.size < 3) return null
        val (a, why) = picked[0]
        val like = why.take(2).joinToString(" and ")
        val both = if (picked.size > 1) "$a and ${picked[1].first}" else a
        of(both)
        return songs to say("discover",
            "Someone new for you: $a. If you like $like, start here.",
            "Meet $both. You play a lot of $like, and this sits close by.",
            "People who play $like tend to play $a too. Here's why.",
            "$a, for anyone who loves $like. That's you.",
            "New to you: $both. Not far from $like.",
            "You should know $a. You'll find them close to $like.",
            "Let me play you $both. If $like is your thing, give this a few minutes.")
    }

    // ---- more kinds of set (3.2.15) ----
    private fun leadOf(t: Track) = WholeArtists.lead(t.artist)
    private fun mySongs(): List<Track> = only.get()?.let { scope?.second } ?: runCatching { Music.mySongs() + streamedOk() }.getOrDefault(emptyList())
    /** (8.4.27, the owner's) The streamed songs of your library (they have moods too), for the sets made from your songs;
     *  none when the set may only have what [playable] lets in and that says no to them. */
    private fun streamedOk(): List<Track> = runCatching { StreamLibrary.songs() }.getOrDefault(emptyList()).filter { playable(it) }

    // A song file's release year and track number, read from its tags once and kept (dj-tags.txt): for Decade trip and
    // Album moment. A file read once is never read again.
    private val tagInfo = ConcurrentHashMap<String, Pair<Int, Int>>()
    @Volatile private var tagInfoLoaded = false
    private val tagFile get() = File(Music.ctx.filesDir, "dj-tags.txt")
    private fun tagsLoaded() {
        if (tagInfoLoaded) return
        tagInfoLoaded = true
        runCatching { tagFile.readLines().forEach { l ->
            val p = l.split('\t'); if (p.size == 3) tagInfo[p[0]] = (p[1].toIntOrNull() ?: 0) to (p[2].toIntOrNull() ?: 0) } }
    }
    private fun saveTags() = runCatching {
        tagFile.writeText(tagInfo.entries.joinToString("\n") { "${it.key}\t${it.value.first}\t${it.value.second}" })
    }
    /** In a test: a song's (year, track number), in place of reading its file's tags (null in the app). */
    @Volatile var tagStandIn: ((Track) -> Pair<Int, Int>?)? = null
    /** (year, track number) of your song (0 where its tags don't say), reading its file the first time; null when it
     *  isn't a file or can't be read. */
    private fun tagOf(t: Track): Pair<Int, Int>? {
        tagStandIn?.let { return it(t) }
        val f = t.file ?: return null
        tagsLoaded()
        tagInfo[f]?.let { return it }
        val tags = runCatching { FileTags.read(Music.ctx, f) }.getOrNull() ?: return null
        val year = Regex("(19|20)\\d\\d").find(tags["date"].orEmpty())?.value?.toIntOrNull() ?: 0
        val no = trackNo(tags["tracknumber"]).takeIf { it in 1..999 } ?: 0
        return (year to no).also { tagInfo[f] = it }
    }

    /** Artist spotlight: one artist you love, a few of their songs you play most and a few you hardly do. */
    private fun setSpotlight(taste: Taste): Pair<List<Track>, String>? {
        // Any artist in your library with five songs or more, at random (the ones you play more a little likelier), and
        // none of the last ones in the spotlight until most of the others have had a turn
        val byArtist = mySongs().groupBy { norm(leadOf(it)) }.filterKeys { it.isNotEmpty() }
        val names = byArtist.mapValues { (_, songs) -> songs.groupingBy { leadOf(it) }.eachCount().maxByOrNull { it.value }?.key ?: leadOf(songs[0]) }
        val plays = taste.facts.artistAll.entries.associate { norm(it.key) to it.value }
        val all = byArtist.filter { it.value.size >= 5 }.keys.toList()
        val lately = KindRules.spotlightWaits(said(SPOT_HISTORY), all.size)
        val cands = (all.filter { it !in lately }.ifEmpty { all })
            .map { k -> k to Math.pow(Random.nextDouble(), 1.0 / (1.0 + kotlin.math.ln(1.0 + (plays[k] ?: 0)) / 3)) }
            .sortedByDescending { it.second }.map { (k, _) -> names.getValue(k) to (plays[k] ?: 0) }
        for ((a, n) in cands.take(4)) {
            val theirs = byArtist[norm(a)].orEmpty().filter { songKey(it) !in used }.sortedByDescending { playsOf(taste, it) }
            val hits = pick(theirs.take(10), 3, used)
            val deep = pick(theirs.drop(10).ifEmpty { theirs.drop(3) }.shuffled(), 2, used + hits.map { songKey(it) })
            val songs = (hits + deep).let(StreamLibraryRules::once)
            if (songs.size < 4) continue
            val s = songs[0]
            remember(SPOT_HISTORY, norm(a), keep = 60)
            of(a)
            return songs to say(if (n >= 20) "spotlight" else "spotlight-few",
                if (n >= 20) "Artist spotlight: $a. ${num(n)} plays from you, so here are the big ones and a few deeper cuts, starting with ${q(s)}."
                    else "Artist spotlight: $a. Here are a few of theirs from your collection, starting with ${q(s)}.",
                "A few songs with $a. Some you play a lot, some you don't, and ${q(s)} goes first.",
                if (n >= 20) "Spotlight on $a now, ${num(n)} plays and counting. Here's ${q(s)}." else "Spotlight on $a now, from your collection. Here's ${q(s)}.",
                "A set of $a. The well-worn ones and the overlooked ones, starting with ${q(s)}.",
                "Five songs, one artist: $a. We start with ${q(s)}.")
        }
        return null
    }

    /** Album moment: three in a row from an album of yours you play a lot, in the album's order. */
    private fun setAlbum(taste: Taste): Pair<List<Track>, String>? {
        val groups = mySongs().filter { it.album.isNotBlank() }.groupBy { norm(it.album) + "|" + norm(leadOf(it)) }.values.filter { it.size >= 4 }
        val ranked = groups.sortedByDescending { g -> g.sumOf { playsOf(taste, it) } }.take(15).shuffled()
        var read = 0
        for (g in ranked.take(4)) {
            val withNo = g.take(30).map { t -> if (read < 40) { read++; t to (tagOf(t)?.second ?: 0) } else t to 0 }
            val ordered = KindRules.albumOrder(withNo) ?: continue
            //
            // Three in a row, the run you play most (none the DJ played lately)
            val runs = KindRules.runsOfThree(ordered) { songKey(it) in used }
            val run = runs.maxByOrNull { r -> r.sumOf { playsOf(taste, it) } + Random.nextInt(20) } ?: continue
            saveTags()
            val s = run[0]
            val album = s.album
            of("$album by ${by(s)}")
            return run to say("album",
                "Three in a row from $album by ${by(s)}, in order, the way the record runs.",
                "Let's stay with $album for a while. Three straight from the record, starting with ${q(s)}.",
                "From $album, back to back: ${q(s)} and the two that follow it.",
                "No shuffling here. $album by ${by(s)}, three songs in sequence.")
        }
        if (read > 0) saveTags()
        return null
    }

    /** One year ago today (or two, or five): what you were playing around this date back then. */
    private fun setYearAgo(taste: Taste): Pair<List<Track>, String>? {
        for (ya in taste.dayAgo.keys.shuffled()) {
            val songs = pick(ok(taste, taste.dayAgo.getValue(ya)).take(30), SET, used)
            if (songs.size < 3) continue
            val s = songs[0]
            val ago = if (ya == 1) "One year ago" else "${ordinal(ya).replaceFirstChar { it.uppercase() }} years ago"
            of(ago)
            return songs to say("yearago",
                "$ago this week, this is what you were listening to. Starting with ${q(s)} by ${by(s)}.",
                "This week, ${ago.lowercase()}, you had ${q(s)} on.",
                "$ago, give or take a few days, these were your songs. ${q(s)} first.",
                "From this week ${ago.lowercase()}: ${names(songs, 3)}.")
        }
        return null
    }

    private const val DECADE_HISTORY = "dj_decade_history"
    /** Decade trip: your songs released in one decade (their files' year), a different decade from last time. */
    private fun setDecade(taste: Taste): Pair<List<Track>, String>? {
        val mine = mySongs()
        if (mine.size < 20) return null
        tagsLoaded()
        // What's known already, plus a few more files read each time (so it learns your whole library over time)
        var read = 0
        val sample = mine.shuffled().take(400).mapNotNull { t ->
            val known = t.file?.let { tagInfo[it] }
            val info = known ?: if (read < 60) { read++; tagOf(t) } else null
            info?.first?.let { KindRules.decadeOf(it) }?.let { t to it }
        }
        if (read > 0) saveTags()
        val byDecade = KindRules.decades(sample)
        if (byDecade.isEmpty()) return null
        val decade = MoodTally.moodOrder(byDecade.keys.map { it.toString() }, said(DECADE_HISTORY)).firstOrNull()?.toIntOrNull()
            ?: byDecade.keys.random()
        val songs = pick(ok(taste, byDecade.getValue(decade)).shuffled(), SET, used)
        if (songs.size < 3) return null
        remember(DECADE_HISTORY, decade.toString())
        val d = KindRules.decadeName(decade)
        val s = songs[0]
        of(d)
        return songs to say("decade",
            "Everything in this set came out in $d. It starts with ${q(s)}.",
            "Heading to $d now, with ${q(s)} by ${by(s)}.",
            "Records from $d, all from your collection. ${q(s)} first.",
            "A set from $d, straight off your shelves.")
    }

    /** One-hit wonders of yours: artists you have only a song or two from. */
    private fun setOneHit(taste: Taste): Pair<List<Track>, String>? {
        val few = KindRules.fewOfAnArtist(mySongs())
        if (few.size < 6) return null
        val songs = pick(ok(taste, few).shuffled(), SET, used).distinctBy { norm(leadOf(it)) }
        if (songs.size < 3) return null
        val s = songs[0]
        return songs to say("onehit",
            "Artists you've only got a song or two from. Starting with ${q(s)} by ${by(s)}.",
            "Some artists are in your collection just once or twice. Here are a few, like ${by(s)}.",
            "A song or two each, and that was enough. Starting with ${q(s)}.",
            "${names(songs, 3)}, each with only a song or two on your shelves.")
    }

    /** Not skipped this month: songs you've played this month and heard to the end every time. */
    private fun setNeverSkipped(taste: Taste): Pair<List<Track>, String>? {
        // Only songs you've played this month, heard to the end every time (not one skip this month); each month they all
        // count again, so a song you once skipped isn't out for good. The more often you've heard one out (and the fewer
        // times you've ever skipped it), the likelier it comes up. Early in the month, with few plays yet, the last 30
        // days instead.
        val zone = ZoneId.systemDefault()
        val monthStart = LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toEpochSecond()
        fun heardOut(since: Long) = runCatching { Music.songStats.rows(since) }.getOrDefault(emptyList()).let { KindRules.heardOut(it) }
        var rows = heardOut(monthStart)
        if (rows.size < 12) rows = heardOut(now().toLong() - 30 * 86_400L)
        val pool = rows.map { (t, _, full) ->
                val (sk, all) = Music.songStats.get(t)
                val w = KindRules.heardWeight(full, SongStats.rate(sk, all))
                (taste.mine[songKey(t)]?.takeIf { StreamLibraryRules.fits(it, t) } ?: t) to Math.pow(Random.nextDouble(), 1.0 / w.coerceAtLeast(0.01))
            }.sortedByDescending { it.second }.map { it.first }
        val songs = ok(taste, pool).filter { songKey(it) !in used }.take(SET)
        if (songs.size < 3) return null
        val s = songs[0]
        return songs to say("neverskip",
            "Songs you've played this month and never skipped. Starting with ${q(s)}.",
            "Every time these came on this month, you heard them through. ${q(s)} first.",
            "Not one skip between them this month. Starting with ${q(s)} by ${by(s)}.",
            "You've let these play out all month. ${names(songs, 3)}.")
    }

    /** Second chances: songs you've skipped a lot this month, played in a different set, in case the mood's right this time. */
    private fun setSecondChance(taste: Taste): Pair<List<Track>, String>? {
        // (8.4.56, the owner's: "sometimes songs grow on you, and sometimes you stop wanting to skip them") only this
        // month's skips, as Not skipped this month goes by this month's plays: a song skipped a lot long ago but heard
        // through lately isn't in it, and each month they all start again. Early in the month, with too few yet, the
        // last 30 days instead.
        val zone = ZoneId.systemDefault()
        val monthStart = LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toEpochSecond()
        fun skipped(since: Long) = KindRules.secondChances(runCatching { Music.songStats.rows(since) }.getOrDefault(emptyList()))
        var found = skipped(monthStart)
        if (found.size < 6) found = skipped(now().toLong() - 30 * 86_400L)
        val pool = found.map { t -> taste.mine[songKey(t)]?.takeIf { StreamLibraryRules.fits(it, t) } ?: t }
        val songs = pick(ok(taste, pool).shuffled(), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        return songs to say("second",
            "Second chances. You've been skipping these lately, but maybe today. ${q(s)} first.",
            "You've skipped these a lot this month, the mood might be right this time. Starting with ${q(s)}.",
            "A few songs that rarely get their full run. Let's give ${q(s)} another go.",
            "Another try for a few you tend to skip. If one still isn't for you, skip on.")
    }

    /** (8.4.41, the owner's: "a new set type for the DJ… songs that are frequently asked for with hands-free. When the
     *  set comes on, you could say something like, you frequently search for or ask me to play these ones") The songs
     *  you've searched for (the search bar) or asked for by name most, hands-free (a song at a time, or multi-queue; not
     *  albums or sets): twice or more each, the most looked for likeliest. Your own copies. */
    private fun setVoiceAsked(taste: Taste): Pair<List<Track>, String>? {
        val counts = ListenLog.voiceCounts().filter { it.second >= 2 }
        if (counts.size < 3) return null
        val byKey = HashMap<Pair<String, String>, Track>()
        for (t in mySongs()) byKey.putIfAbsent(Stats.statsKey(t.title, t.artist), t)
        val pool = counts.mapNotNull { (k, n) -> byKey[k]?.let { t -> (taste.mine[songKey(t)]?.takeIf { StreamLibraryRules.fits(it, t) } ?: t) to Math.pow(Random.nextDouble(), 1.0 / n) } }
            .sortedByDescending { it.second }.map { it.first }
        val songs = pick(ok(taste, pool), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        return songs to say("voiceasked",
            "You frequently search for or ask me to play these ones, so here they are. Starting with ${q(s)}.",
            "The ones you keep looking for. You search for or ask me for these a lot, like ${q(s)} by ${by(s)}.",
            "You frequently search for or ask me to play these. ${q(s)} first.",
            "Saving you the search: ${names(songs, 3)}, the ones you look for most.")
    }

    /** Unreleased corner: songs from your Unreleased folders. */
    private fun setUnreleased(taste: Taste): Pair<List<Track>, String>? {
        val paths = runCatching { Music.local.paths }.getOrDefault(emptyMap())
        val pool = mySongs().filter { t -> KindRules.unreleased(paths[t.file ?: ""] ?: t.file ?: "") }
        val songs = pick(ok(taste, pool).shuffled(), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        return songs to say("unreleased",
            "The unreleased corner. Songs you won't hear anywhere else, starting with ${q(s)}.",
            "Off the record now. Unreleased ones from your vault, like ${q(s)} by ${by(s)}.",
            "From the vault, unreleased tracks only. ${q(s)} first.",
            "These never came out officially, but you've got them. Here's ${q(s)}.")
    }

    /** Listening streaks: songs you've played on most days this past week. */
    private fun setStreak(taste: Taste): Pair<List<Track>, String>? {
        val days = taste.streak.associate { songKey(it.first) to it.second }
        val songs = pick(ok(taste, taste.streak.map { it.first }), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        val n = days[songKey(s)] ?: 4
        return songs to say("streak",
            "You've played ${q(s)} on $n of the last seven days. Here it is again, with a few more you keep returning to.",
            "${q(s)} has been on almost every day this week. No reason to stop now.",
            "The songs you've played day after day this week, starting with ${q(s)}.",
            "Nearly every day this week: ${names(songs, 3)}.")
    }

    // ---- Repeats (RepeatLoops): the songs you let play again with Repeat one ----
    /** The songs you really had on repeat on days from since up to until ("": open): let play again twice or more on
     *  those days ([RepeatLoopRules.onRepeat]: one repeat is no obsession, and the DJ called a song that started over
     *  once "on repeat lately"), the most repeated first, as your own copies of them, each with its count. One hidden
     *  from the stats lists is left out, as the Repeats tab leaves it out, and one the history shows that you have no
     *  copy of (it can't be played). */
    private fun loopTracks(since: String = "", until: String = ""): List<Pair<Track, Int>> =
        RepeatLoopRules.onRepeat(RepeatLoops.all(), since, until).filter { !StatHides.song(it.first.track) }
            .map { (l, n) -> Music.mineOf(l.track) to n }.filter { !it.first.id.startsWith("repeat:") && !StatHides.song(it.first) }

    /** The artist you put on repeat most (ten times or more), and how often. */
    private fun loopArtist(): Pair<String, Int>? =
        RepeatLoops.all().songs.values.groupBy { WholeArtists.lead(it.track.artist) }.map { (a, ls) -> a to ls.sumOf { it.n } }
            .maxByOrNull { it.second }?.takeIf { it.second >= 10 }

    /** Can't let go: the songs you've let play again most, ever. */
    private fun setLoops(taste: Taste): Pair<List<Track>, String>? {
        val counts = loopTracks()
        val times = counts.associate { songKey(it.first) to it.second }
        val songs = pick(ok(taste, counts.take(40).map { it.first }), SET, used)
        if (songs.size < 3) return null
        val s = songs.maxByOrNull { times[songKey(it)] ?: 0 } ?: songs[0]
        val n = times[songKey(s)] ?: 2
        return songs to say("loops",
            "The songs you can't let go of. ${q(s)} has gone round ${num(n)} times on repeat.",
            "Once was never enough for these. ${names(songs, 3)}, all of them played again and again.",
            "You hit repeat on these more than anything else. ${q(s)} by ${by(s)} leads, with ${num(n)} repeats.",
            "The repeat button's favourites, back to back. We start with ${q(songs[0])}.",
            "These are the ones you let play again. And again. ${q(s)} most of all.",
            "A set of songs you've kept on repeat, starting with ${q(songs[0])} by ${by(songs[0])}.")
    }

    /** This month's obsessions: what you've had on Repeat one in the last thirty days. */
    private fun setLoopsMonth(taste: Taste): Pair<List<Track>, String>? {
        val counts = loopTracks(since = RepeatLoops.since(30))
        val songs = pick(ok(taste, counts.take(30).map { it.first }), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        of("the last 30 days")
        return songs to say("loopsmonth",
            "This month's obsessions: the songs you've had on repeat lately, starting with ${q(s)}.",
            "You've been looping these this month. ${names(songs, 3)}.",
            "The ones you couldn't play just once lately. ${q(s)} by ${by(s)} first.",
            "Fresh obsessions. Every one of these has been on repeat in the last few weeks.")
    }

    /** Old obsessions: what you had on Repeat one about a year ago. */
    private fun setLoopsThen(taste: Taste): Pair<List<Track>, String>? {
        val counts = loopTracks(since = RepeatLoops.since(425), until = RepeatLoops.since(305))
        val songs = pick(ok(taste, counts.take(30).map { it.first }), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        of("about a year ago")
        return songs to say("loopsthen",
            "About a year ago you had these on repeat. Starting with ${q(s)} by ${by(s)}.",
            "A year back, ${q(s)} was the song you couldn't stop playing. Here it is again, with the others from then.",
            "Last year's obsessions: ${names(songs, 3)}.",
            "The songs you looped this time last year. Let's see how they've held up.")
    }

    /** Like your repeats: songs close to the ones you repeat most, that you haven't let play again yet. */
    private fun setLikeLoops(taste: Taste): Pair<List<Track>, String>? {
        val looped = RepeatLoops.all().songs.keys
        val seeds = loopTracks().filter { it.second >= 3 }.take(6).map { it.first }.shuffled()
        for (seed in seeds.take(3)) for (key in services()) {
            val songs = pick(Signals.djNew(seed, radio(seed, key).filter { songKey(it) != songKey(seed) && RepeatLoopRules.key(it) !in looped }).take(25), SET, used)
            if (songs.size >= 3) of("${q(seed)} by ${by(seed)}")
            if (songs.size >= 3) return songs to say("likeloops",
                "You've had ${q(seed)} on repeat so often, so here are songs close to it that you haven't worn out yet.",
                "If ${q(seed)} is worth playing again and again, these might be too.",
                "Songs from the same place as ${q(seed)} by ${by(seed)}, the one you keep on repeat.",
                "Next candidates for your repeat button, starting from ${q(seed)}.")
        }
        return null
    }

    /** What the DJ says as a song starts over with Repeat one (RepeatFactsRules.remark says when): three or five in a
     *  row, a milestone, a new longest run (and every five after it), or, after a long run, an offer to move on. */
    fun loopLine(kind: String, t: Track, run: Int, total: Int): String = when (kind) {
        "milestone" -> say("loop-milestone",
            "That makes ${num(total)} times you've let ${q(t)} play again. It's clearly a keeper.",
            "${q(t)}, repeated ${num(total)} times now. You really like this one.",
            "A milestone: ${num(total)} repeats of ${q(t)}. Here's the next one.",
            "${num(total)} times round for ${q(t)}, and it still isn't old.")
        "record" -> say("loop-record",
            "New record. ${q(t)}, $run times in a row. The old one was ${run - 1}.",
            "That's $run in a row for ${q(t)}, the longest you've ever kept it going.",
            "You've just beaten your own record with ${q(t)}: $run times in a row.")
        "roll" -> say("loop-roll",
            "You're on a roll. ${q(t)}, $run times in a row, and the record keeps going up.",
            "$run in a row for ${q(t)} now. Every one of them is a new record.",
            "Still going with ${q(t)}: $run times in a row, further than you've ever taken it.")
        "nudge" -> say("loop-nudge",
            "$run times in a row now. Whenever you want a change, switch repeat off and I'll carry on from here.",
            "Still ${q(t)}, $run times running. No complaints from me, but I've got more when you're ready.",
            "That's $run in a row. I can keep this up as long as you can. Switch repeat off when you want something else.")
        else -> say("loop-run",
            "That's $run times in a row for ${q(t)}. You really like this one.",
            "${q(t)} again. $run in a row, and counting.",
            "Round $run for ${q(t)}. I get it, it's a good one.",
            "$run times in a row. ${q(t)} has got hold of you.")
    }

    // ---- (8.4, the owner's) mood journeys, the time of day, and new kinds of set ----
    /** The sets that keep the order they're made in: an album's, a journey's (it moves from one mood to another), a
     *  tempo-matched one (each song's tempo close to the last). */
    private val KEEP_ORDER = setOf("album", "journey", "tempo")
    /** The energy (1–10) of the last song of the set before, so the next mood set doesn't jump (no Calm straight after a
     *  loud song). */
    @Volatile var lastSetEnergy: Int? = null

    /** The next mood sets to try, in their turns (rotation), the moods that suit the time of day first, and none a
     *  jump away from where the last set ended (unless nothing else is left). */
    private fun timedMoods(order: List<String>): List<String> {
        val n = clock()
        val timed = MoodSetRules.timeMoods(n.hour, n.dayOfWeek.value)
        val next = order.take(5).sortedBy { if (it in timed) timed.indexOf(it) else 99 }
        val e = lastSetEnergy
        return next.filter { MoodSetRules.fitsAfter(e, it) }.ifEmpty { next }
    }

    /** Your songs in a mood, best fit first, those the DJ may play now. */
    private fun moodSongs(taste: Taste, mood: String): List<Track> = ok(taste, Moods.songs(mood))   // (ok: none played lately)
    private fun energyOf(t: Track): Int = runCatching { Moods.energy(t) }.getOrDefault(EnergySceneRules.UNKNOWN)
    private const val JOURNEY_HISTORY = "dj_journey_history"

    /** Mood journey: a few songs of one mood moving into another (calm to lively, sad to happy…), a different one each
     *  time; late at night, the wind-down ones first. */
    private fun setJourney(taste: Taste): Pair<List<Track>, String>? {
        val names = MoodSetRules.JOURNEYS.map { it.name }
        var order = MoodTally.moodOrder(names, said(JOURNEY_HISTORY))
        if (MoodSetRules.windDown(clock().hour)) order = order.sortedBy { n -> if (MoodSetRules.JOURNEYS.first { it.name == n }.to == "Calm") 0 else 1 }
        for (name in order.take(3)) {
            val j = MoodSetRules.JOURNEYS.first { it.name == name }
            journeySongs(taste, j)?.let { songs ->
                remember(JOURNEY_HISTORY, name); of(name)
                val s = songs[0]
                return songs to say("journey",
                    "A little journey now, ${j.name}. We start with ${q(s)} by ${by(s)}.",
                    "Let's go somewhere: ${j.name}, starting with ${q(s)}.",
                    "This set moves, ${j.name}. ${q(s)} first.",
                    "${j.name.replaceFirstChar { it.uppercase() }}, over the next few songs. Here's ${q(s)}.")
            }
        }
        return null
    }

    /** A journey's songs from your music: the start mood's, then the end mood's, each half in order of energy. */
    private fun journeySongs(taste: Taste, j: MoodSetRules.Journey): List<Track>? {
        val from = pick(moodSongs(taste, j.from).take(40), 5, used)
        val to = if (j.to == j.from) emptyList() else pick(moodSongs(taste, j.to).take(40), 5, used)
        val songs = if (j.to == j.from) arc(from + pick(moodSongs(taste, j.from).take(60), 3, used + from.map { songKey(it) }))
            else MoodSetRules.journey(from, to, { energyOf(it) }, SET) { songKey(it) }
        return songs.let(StreamLibraryRules::once).takeIf { it.size >= 3 }
    }

    /** What you said you feel ("I'm stressed", "pump me up"), as a journey of your songs; null when it says no feeling
     *  or there aren't songs for it. */
    private fun askFeeling(text: String, taste: Taste): Built? {
        val j = MoodSetRules.feeling(text) ?: return null
        val songs = journeySongs(taste, j) ?: return null
        val s = songs[0]
        return Built("ask", songs, say("ask-feeling",
            "Got it. Here's ${j.name}, starting with ${q(s)} by ${by(s)}.",
            "I hear you. ${j.name.replaceFirstChar { it.uppercase() }}, starting with ${q(s)}.",
            "Say no more: ${j.name}. ${q(s)} first."))
    }

    /** Night drive: songs with a steady beat at a cruising pace and middling energy, in the evening and at night only. */
    private fun setNightDrive(taste: Taste): Pair<List<Track>, String>? {
        if (!MoodSetRules.nightTime(clock().hour)) return null
        val pool = ok(taste, mySongs()).filter { t -> MoodSetRules.nightDrive(Moods.sound(t), energyOf(t), Moods.all(t)) }
        val songs = pick(pool.shuffled().take(80), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        return songs to say("nightdrive",
            "Night drive. Steady beats, empty roads. ${q(s)} by ${by(s)} first.",
            "Something for driving at night, starting with ${q(s)}.",
            "Headlights on. Here's a night drive, led by ${q(s)}.",
            "For the late roads: ${names(songs, 3)}.")
    }

    /** Same mood, new artist: the mood of what's playing, from artists of yours you hardly play. */
    private fun setSameMood(taste: Taste): Pair<List<Track>, String>? {
        val seed = runCatching { Music.current() }.getOrNull()?.takeIf { Moods.of(it) != null } ?: taste.recent.firstOrNull { Moods.of(it) != null } ?: return null
        val lots = taste.artists.take(25).map { norm(it) }.toSet() + norm(WholeArtists.lead(seed.artist))
        // (8.4.12, the owner's: every mood counts, not only the main one) any of the song's moods, a different one each time
        var mood = ""; var songs = emptyList<Track>()
        for (m in Moods.all(seed).shuffled()) {
            songs = pick(moodSongs(taste, m).filter { norm(WholeArtists.lead(it.artist)) !in lots }.take(80), SET, used)
            if (songs.size >= 3) { mood = m; break }
        }
        if (songs.size < 3) return null
        val s = songs[0]
        of(mood)
        return songs to say("samemood",
            "Same ${Moods.adjective(mood)} mood as ${q(seed)}, different artists. ${q(s)} by ${by(s)} first.",
            "Staying ${Moods.adjective(mood)}, but with artists you don't play much. Here's ${by(s)}.",
            "More of that ${Moods.adjective(mood)} feeling, from voices you hear less often. ${q(s)} leads.")
    }

    /** Opposite day: the mood across from the one you've played most lately (sad lately: happy songs). */
    private fun setOpposite(taste: Taste): Pair<List<Track>, String>? {
        val lately = taste.recent.take(40).flatMap { runCatching { Moods.all(it) }.getOrDefault(emptyList()) }
        val usual = lately.groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 5 }?.key ?: return null
        val flip = MoodSetRules.opposite(usual)
        val songs = pick(moodSongs(taste, flip).take(60), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        of("$flip, as it has been $usual lately")
        return songs to say("opposite",
            "Opposite day. You've been playing a lot of $usual, so here's some $flip. ${q(s)} first.",
            "Lots of ${Moods.adjective(usual)} songs from you lately. Let's flip it: ${Moods.adjective(flip)}, starting with ${q(s)}.",
            "Time for the other side. After all that $usual, some $flip, led by ${q(s)} by ${by(s)}.")
    }

    /** Tempo matched: songs with nearly the same tempo as what's playing (or one of yours), so each runs into the next. */
    private fun setTempo(taste: Taste): Pair<List<Track>, String>? {
        val mine = mySongs()
        val now = runCatching { Music.current() }.getOrNull()
        val seed = listOfNotNull(now).plus(taste.recent.take(20).shuffled()).firstOrNull { (Moods.sound(it)?.bpm ?: 0.0) > 0 } ?: return null
        val bpm = Moods.sound(seed)?.bpm ?: return null
        val pool = ok(taste, mine).filter { t -> songKey(t) != songKey(seed) && MoodSetRules.tempoMatch(bpm, Moods.sound(t)?.bpm ?: 0.0) }
        val songs = pick(pool.shuffled().take(80), SET, used).sortedBy { Moods.sound(it)?.bpm ?: 0.0 }
        if (songs.size < 3) return null
        val b = bpm.roundToInt()
        of("about $b beats a minute")
        return songs to say("tempo",
            "Everything here sits around $b beats a minute, like ${q(seed)}. ${q(songs[0])} first.",
            "Tempo matched at about $b BPM, so each song runs into the next. Starting with ${q(songs[0])}.",
            "Same pace all the way, about $b beats a minute. Here's ${q(songs[0])} by ${by(songs[0])}.")
    }

    private const val ABOUT_HISTORY = "dj_about_history"
    /** Songs about…: songs whose words share a theme (night, summer, heartbreak…), a different one each time. */
    private fun setAbout(taste: Taste): Pair<List<Track>, String>? {
        val byTheme = HashMap<String, MutableList<Track>>()
        // (a sample: each song's reading is read from text)
        for (t in ok(taste, mySongs()).shuffled().take(1500)) for (th in Moods.themes(t).take(3)) byTheme.getOrPut(th.lowercase().trim()) { ArrayList() } += t
        val usable = byTheme.filter { it.key.isNotEmpty() && it.value.size >= 4 }.keys.toList()
        for (theme in MoodTally.moodOrder(usable, said(ABOUT_HISTORY)).take(3)) {
            val songs = pick(byTheme.getValue(theme).shuffled(), SET, used)
            if (songs.size < 3) continue
            remember(ABOUT_HISTORY, theme); of(theme)
            val s = songs[0]
            return songs to say("about",
                "Songs about $theme. ${q(s)} by ${by(s)} first.",
                "A set with one thing in common: they're all about $theme. Starting with ${q(s)}.",
                "Let's hear what your music has to say about $theme. ${q(s)} leads.")
        }
        return null
    }

    /** Your mood a year ago: the mood you played most around this week a year ago, and songs in it. */
    private fun setMoodYearAgo(taste: Taste): Pair<List<Track>, String>? {
        val then = taste.dayAgo[1] ?: return null
        val mood = then.flatMap { runCatching { Moods.all(it) }.getOrDefault(emptyList()) }.groupingBy { it }.eachCount()
            .maxByOrNull { it.value }?.takeIf { it.value >= 3 }?.key ?: return null
        val thenKeys = then.map { songKey(it) }.toSet()
        val pool = ok(taste, then).filter { mood in Moods.all(it) } + moodSongs(taste, mood).filter { songKey(it) !in thenKeys }
        val songs = pick(pool.take(60), SET, used)
        if (songs.size < 3) return null
        val s = songs[0]
        of(mood)
        return songs to say("moodyearago",
            "A year ago this week, you were mostly in a ${Moods.adjective(mood)} mood. Here's that feeling again, starting with ${q(s)}.",
            "This week last year leaned $mood for you. Back there for a few songs, ${q(s)} first.",
            "Your mood a year ago? $mood. So here's some, led by ${q(s)} by ${by(s)}.")
    }

    // ---- (8.4, the owner's) what the DJ says asking you ----

    /** The same mood several songs running: a question, and what a yes brings. */
    fun runQuestion(mood: String, n: Int, other: String): String {
        val th = ordinal(n)
        return say("run-question",
            "That's your $th ${Moods.adjective(mood)} song in a row. Want something ${Moods.adjective(other)}?",
            "$n ${Moods.adjective(mood)} songs running now. Should I switch to something ${Moods.adjective(other)}?",
            "We've been ${Moods.adjective(mood)} for a while. Fancy something ${Moods.adjective(other)}?")
    }

    /** (8.4.32) As a set's last song begins: what you'd like next (said back after a beep), and the lines after it. */
    fun openQuestion(): String = say("open-question",
        "Anything you'd like to hear next? Just say it after the beep.",
        "What should come next? Tell me after the beep, or I'll pick.",
        "Got a request for the next one? Say it after the beep.",
        "Any requests? After the beep, or I'll keep picking.")
    fun openWhat(): String = say("open-what", "Sure, what would you like?", "Go ahead, what should I play?", "Okay, what are you in the mood for?")
    fun addedNext(t: Track): String = say("add-next", "${saidTitle(t.title)} by ${names(listOf(t))} comes on right after this one. Anything else?",
        "Done, ${saidTitle(t.title)} comes next. Anything else?", "Got it, ${saidTitle(t.title)} after this one. Anything else?")
    fun addNotFound(title: String, artist: String): String = say("add-none", "Sorry, I couldn't find $title by $artist.",
        "I looked, but $title by $artist isn't anywhere I can play it.")
    fun askQueued(): String = say("ask-next", "You got it, that's coming up after this one.", "Okay, that's next.", "On it, right after this song.")
    /** (8.4.35) Command behavior: Play now. */
    fun askNow(): String = say("ask-now", "You got it, here it is.", "Okay, starting it now.", "On it.")
    fun askNothing(asked: String): String = say("ask-none", "I couldn't find anything for $asked. I'll keep picking.",
        "Nothing came up for $asked, so I'll carry on.")
    fun openNoLine(): String = say("open-no", "Okay, I'll keep picking.", "Alright, leave it to me.", "No problem, I've got the next one.")

    /** After your answer: yes (a new set coming), or no (on as before). */
    fun answerLine(yes: Boolean): String = if (yes) say("answer-yes", "You got it.", "On it.", "Sure thing.")
        else say("answer-no", "Fair enough, we'll stay here.", "Okay, staying with it.", "No problem, carrying on.")

    // ---- variety, a mood arc and your own way from song to song, for every set ----
    /** Every set flows by mood (calm building up, loud easing down), then goes from song to song the way you do yourself
     *  (what you play after what: [NewMusicRules.flow]), and no artist comes twice in a row: SetRules and NewMusicRules
     *  have the rules. */
    private fun arc(songs: List<Track>): List<Track> = SetRules.arcEnergy(songs, { t ->
        // (8.4) the one energy score per song; none for a song nothing is known of (not heard, no moods)
        runCatching { if (Moods.sound(t) == null && Moods.all(t).isEmpty()) null else Moods.energy(t) }.getOrNull()
    }) { t -> runCatching { MoodRules.buildsUp(Moods.sound(t)) }.getOrDefault(false) }
    private fun flow(songs: List<Track>, taste: Taste): List<Track> = NewMusicRules.flow(songs, taste.habits)
    private fun spread(songs: List<Track>, cap: Boolean): List<Track> = SetRules.spread(songs, cap)

    // ---- what the DJ says about the time, and between songs ----
    /** Now and then, a word about the day before a set's line ("Friday night, let's go."), "" most of the time. */
    private fun timeFlavor(): String {
        if (Random.nextInt(10) >= 3) return ""
        val n = clock()
        return when (KindRules.timeFlavor(n.dayOfWeek, n.hour)) {
            "t-fri" -> say("t-fri", "Friday night at last.", "Friday night, and the weekend starts here.", "Happy Friday.")
            "t-sat" -> say("t-sat", "Saturday, no rush.", "It's the weekend. Time for records.", "Saturday listening, coming up.")
            "t-sun" -> say("t-sun", "Easy Sunday morning.", "A slow Sunday. Good.", "Sunday mornings are for music.")
            "t-mon" -> say("t-mon", "Monday morning. Let's ease into the week.", "New week, new songs.", "Mondays go better with music.")
            "t-late" -> say("t-late", "It's late, and we're still playing.", "Past midnight, and the music's still on.", "The late shift now.")
            "t-early" -> say("t-early", "Early start today.", "Up before most. Good time for music.")
            else -> ""
        }
    }

    /** (quick: from what's known already, nothing loaded) What the DJ might say before a song in the middle of a set:
     *  a milestone this play reaches (always), else now and then something about the song (your top ten, never skipped,
     *  a new obsession, an old friend). Null for nothing. */
    private val milestonesAhead = ConcurrentHashMap<String, String>()
    /** The word made for this song ([songComment]) was said: a milestone in it is told now. */
    fun commentSaid(t: Track) { milestonesAhead.remove(t.id)?.let { runCatching { remember(FACT_HISTORY, it) } } }

    fun songComment(t: Track): String? = runCatching {
        val taste = Dj.taste ?: return null
        val f = taste.facts
        val k = Stats.statsKey(t.title, t.artist)
        val n = saidPlays(taste, t)
        val mk = "milestone:${songKey(t)}:${n + 1}"
        if (KindRules.milestone(n + 1) && mk !in said(FACT_HISTORY)) {
            // Remembered as told only once it is said ([commentSaid]): this is made a song ahead, and a skip before it
            // was said lost the milestone for good
            milestonesAhead[t.id] = mk
            return "This is your ${num(n + 1)}th play of ${q(t)}."
        }
        if (Random.nextInt(10) >= 3) return null
        val out = LinkedHashMap<String, String>()
        val id = songKey(t).toString()
        rankOf(taste, t).takeIf { KindRules.topTen(it, n) }?.let { i ->
            out["c-top:$id"] = if (i == 0) say("v-c-top-first", "Your most played song of all time, coming up.", "Coming up, the song you've played more than any other.") else say("v-c-top", "This one's in your all time top ten. Number ${ordinal(i + 1)}.", "This one is number ${ordinal(i + 1)} among your most played songs of all time.")
        }
        Music.songStats.get(t).let { (sk, full) ->
            if (KindRules.neverSkipped(sk, full)) out["c-never:$id"] = say("v-c-never", "You've never skipped this one. ${num(full)} times, start to finish.", "${num(full)} plays of this one, and never a skip.")
        }
        firstAndSince(taste, t)?.let { (first, n) ->   // (n here: the plays since that first one)
            val days = ((now().toLong() - first) / 86_400L).toInt()
            if (KindRules.newObsession(days, n)) out["c-crush:$id"] = say("v-c-crush", "You found this one ${daysText(days)} ago, and you've played it ${num(n)} times already.", "This one is ${daysText(days)} old for you, and already at ${num(n)} plays.")
            if (KindRules.oldFriend(days)) out["c-old:$id"] = say("v-c-old", "You first played this one back in ${month(first)}.", "This one goes back to ${month(first)} for you.")
        }
        // Repeats: how often you let it play again with Repeat one, its longest run, how long since, and your most repeated artist
        RepeatLoops.of(t)?.let { l ->
            if (l.n >= 5) out["c-loop:$id"] = say("v-c-loop", "You've had this one on repeat ${num(l.n)} times.", "${num(l.n)} times, you've let this one play again.", "This one has gone round again for you ${num(l.n)} times.")
            if (l.best >= 4) out["c-looprun:$id"] = say("v-c-looprun", "Your record with this one is ${l.best} times in a row.", "${l.best} times in a row is your longest run with this one.")
            val ago = ((System.currentTimeMillis() - l.last) / 86_400_000L).toInt()
            if (l.n >= 3 && l.last > 0 && ago >= 60) out["c-loopback:$id"] = say("v-c-loopback", "You used to have this one on repeat, a long time ago. You haven't in a while.", "You wore this one out once. Not lately.", "This one used to be on repeat for you. It's been a while.")   // (it named the month it was last on repeat: the owner asked for it said plainly, 2026-11-19)
        }
        // (8.4, the owner's) The DJ talks about moods: a song that sounds one way and says another, what it's about, its energy
        val (sounds, words, meaning) = Moods.soundAndWords(t)
        // (8.4.32, 8.4.42, the owner's: "make sure that it never mentions happy words or sad sound. Just say happy and sad
        // at the same time. The DJ has no clue whether the sound is what's happy and the lyrics are what's sad, or the
        // other way around") a song that's happy and sad (Bittersweet, or its sound and words disagreeing): happy and
        // sad at once, never which part is which
        val bitter = "Bittersweet" in runCatching { Moods.all(t) }.getOrDefault(emptyList())
        if (bitter || (sounds == "Happy" && words == "Sad") || (sounds == "Sad" && words == "Happy")) out["c-moodclash:$id"] = say("v-c-bittersweet",
            "This one's bittersweet. Happy and sad, both at once.", "A bittersweet one: a little happy, a little sad.",
            "Happy and sad at the same time, this one.")
        if (songAboutOn && meaning.isNotEmpty() && meaning.length <= 140 && !MoodRules.splitsHappySad(meaning) &&
            (moodSetsOn || !MoodTalkRules.namesMood(meaning))) out["c-meaning:$id"] = say("v-c-meaning", "What this one's about: $meaning", "The story here: $meaning")
        val step = runCatching { Moods.energy(t) }.getOrDefault(EnergySceneRules.UNKNOWN)
        // (9.1.10, the owner's) 9 and 10 are only ever songs in Energetic, 1 and 2 only ones in Calm (EnergySceneRules)
        if (Moods.sound(t) != null && (step >= 9 || step <= 2)) out["c-energy:$id"] = when (step) {
            10 -> say("v-c-energy-top", "Turn it up. This is one of your liveliest songs, energy 10 out of 10.", "Energy 10 out of 10 on this one. Here we go.")
            1 -> say("v-c-energy-calmest", "Something gentle now. One of your calmest, energy 1 out of 10.", "About as quiet as your music gets. Energy 1 out of 10.")
            else -> if (step >= 9) say("v-c-energy-high", "Here's a lively one. Energy $step out of 10.", "Energy $step out of 10 on this one. Here we go.")
                else say("v-c-energy-low", "A calm one now. Energy $step out of 10.", "A quiet one. Energy $step out of 10.")
        }
        loopArtist()?.let { (a, times) ->
            if (norm(a) == norm(WholeArtists.lead(t.artist))) out["c-loopartist:${norm(a)}"] = say("v-c-loopartist", "You put $a on repeat more than anyone else. ${num(times)} times so far.", "Nobody gets repeated by you more than $a. ${num(times)} times so far.")
        }
        if (!moodSetsOn) out.keys.removeAll { MoodTalkRules.tells(it) }
        val key = NoRepeat.pickTurn(out.keys.toList(), said(FACT_HISTORY), FactTopics::of, NO_REPEAT) ?: return null
        remember(FACT_HISTORY, key)
        out.getValue(key)
    }.getOrNull()

    // ---- playing from songs you picked ----
    /** A set of kind from the songs the DJ plays from, or null. coming: the song keys still to come in the queue. */
    private fun fromSet(kind: String, taste: Taste, coming: Set<Pair<String, String>>): Pair<List<Track>, String>? {
        val (name, pool) = scope ?: return null
        var fresh = pool.filter { !isUsed(it, used) && songKey(it) !in coming }
        // Too few left: the ones played longest ago come back first, never the very last ones or ones still to come
        var gap = window()
        while (fresh.size < minOf(3, pool.size) && gap > 0) {
            gap /= 2
            val lately = usedInLast(gap)
            fresh = pool.filter { !isUsed(it, lately) && songKey(it) !in coming }
        }
        if (fresh.size < minOf(3, pool.size)) fresh = pool.filter { songKey(it) !in coming }.ifEmpty { pool }
        // Each song's plays: Last.fm's and your imports' (Most played); the plays here only when there are none of those
        // (playsOf: matched the way Most played matches, so "Song (feat. X)" by "A & B" is the song you scrobbled as
        // "Song" by "A"; before, a song you'd played could count as never played)
        val recent = taste.recent.map { songKey(it) }.toSet()
        val t = now().toLong()
        val n = minOf(SET, fresh.size)
        val least = minOf(3, fresh.size)
        var songs: List<Track> = emptyList()
        var line = ""
        when (kind) {
            "loved", "mostplayed" -> {
                // From well down the list too, not only the very top (those played lately are kept out anyway)
                songs = fresh.filter { playsOf(taste, it) > 0 }.sortedByDescending { playsOf(taste, it) }.take(150).shuffled().take(n)
                if (songs.isNotEmpty()) line = say("from-loved",
                    "From $name, the ones you keep coming back to, like ${q(songs[0])} by ${by(songs[0])}.",
                    "The most played corner of $name. ${q(songs[0])} first.",
                    "Your top songs from $name, starting with ${q(songs[0])}.",
                    "The songs from $name you play the most.")
            }
            "unplayed" -> {
                val here = runCatching { Music.plays.items.values.filter { it.plays > 0 }.mapTo(HashSet()) { taste.apart.key(it.track) } }.getOrDefault(emptySet())
                songs = fresh.filter { playsOf(taste, it) == 0 && lastPlayed(taste, it) == 0L && taste.apart.key(it) !in here }.shuffled().take(n)
                if (songs.isNotEmpty()) line = say("from-unplayed",
                    "Some from $name you haven't played yet, starting with ${q(songs[0])} by ${by(songs[0])}.",
                    "Sitting in $name, never played. Starting with ${q(songs[0])}.",
                    "First plays, all of them, and all from $name.",
                    "There are songs in $name you haven't heard yet. Here's ${q(songs[0])}.")
            }
            "throwback" -> {
                of("not played for three weeks or more")
                songs = fresh.filter { playsOf(taste, it) > 0 && songKey(it) !in recent && t - lastPlayed(taste, it) > 21 * 86_400L }
                    .shuffled().take(n)
                if (songs.isNotEmpty()) line = say("from-throwback",
                    "From $name, a few you haven't played in a while, like ${q(songs[0])}.",
                    "Back to some of $name you haven't heard lately. ${q(songs[0])} first.",
                    "It's been a while for these, from $name. We start with ${q(songs[0])}.",
                    "A few from $name that are overdue, starting with ${q(songs[0])} by ${by(songs[0])}.")
            }
            "hour" -> {
                of(KindRules.dayPart(clock().hour).second)
                val at = taste.hour.withIndex().associate { songKey(it.value) to it.index }
                songs = pick(fresh.filter { songKey(it) in at }.sortedBy { at[songKey(it)] }, n, emptySet())
                if (songs.isNotEmpty()) line = say("from-hour",
                    "From $name, what you usually play around now, like ${q(songs[0])}.",
                    "From $name, your usual for this hour, starting with ${q(songs[0])}.",
                    "From $name, the ones that come out around this time. ${q(songs[0])} first.",
                    "The songs from $name you reach for at this hour, starting with ${q(songs[0])}.")
            }
            "artist" -> {
                val lead = { s: Track -> WholeArtists.lead(s.artist) }
                val count = fresh.groupingBy(lead).eachCount().filter { it.key.isNotEmpty() && it.value >= least }
                if (count.size > 1) {   // one artist in it all: that's not a set of its own
                    var r = Random.nextInt(count.values.sum())
                    val who = count.entries.first { r -= it.value; r < 0 }.key
                    of(who)
                    songs = fresh.filter { lead(it) == who }.shuffled().take(n)
                    if (songs.isNotEmpty()) line = say("from-artist",
                        "A few from $who, from $name.",
                        "Spotlight on $who now, from $name.",
                        "Some time with $who. A few of theirs from $name.",
                        "From $name, a run of $who, starting with ${q(songs[0])}.")
                }
            }
            else -> {
                songs = fresh.shuffled().take(n)
                if (songs.isNotEmpty()) line = say("from-mix",
                    "More from $name: ${names(songs, 3)}.",
                    "A bit of everything from $name. ${q(songs[0])} opens.",
                    "Back into $name, ${q(songs[0])}, by ${by(songs[0])}.",
                    "A mix from $name. ${names(songs, 3)}.")
            }
        }
        if (songs.isEmpty() || songs.size < least || line.isEmpty()) return null
        return songs to line
    }

    /** (9.2.4) Of the songs that are what you asked for: the ones not heard lately, and when hardly any are left the
     *  others too (more of an artist you've been playing: "couldn't find" was said once all of theirs had been heard). */
    private fun askedOf(hits: List<Track>): List<Track> =
        lot.get()?.let { l ->
            // (a lot of it: all of its songs, those not heard lately first, never the one on or one you've queued)
            val may = hits.shuffled().filter { songKey(it) !in l.not }.ifEmpty { hits }
            SetRules.filled(pick(may, l.n, used), may, l.n)
        } ?: pick(hits.shuffled(), SET, used).let { if (it.size >= 3) it else SetRules.filled(it, hits, SET) }

    /** (9.2.4, the owner's: "play a lot of Owl City… it would queue up 10 songs from the artist, instead of just the small
     *  set") What's being asked for on this thread when it's a lot of it: how many songs, and the ones never to pick. */
    private class Lot(val n: Int, val not: Set<Pair<String, String>>)
    private val lot = ThreadLocal<Lot?>()

    /** A set of the songs the DJ plays from that match what you asked (artist, title, album). */
    private fun askFrom(text: String): Built? {
        val (name, pool) = scope ?: return null
        val words = WORD.findAll(text).map { it.value }.filter { it.lowercase() !in FILLER }.map { norm(it) }.filter { it.isNotEmpty() }.toList()
        if (words.isEmpty()) return null
        // A mood ("something chill"): the ones of them with that mood
        Moods.fromWords(text)?.takeIf { words.size <= 2 }?.let { mood ->
            val hits = pool.filter { mood in Moods.all(it) }
            val songs = if (lot.get() != null) askedOf(hits) else pick(hits.shuffled(), SET, used)   // none of the last sets' songs: others of the mood in their place
            if (songs.size >= minOf(3, hits.size) && songs.isNotEmpty())
                return Built("ask", songs, "From $name, something ${Moods.adjective(mood)}: “${saidTitle(songs[0].title)}” by ${names(songs.take(1))} first.")
        }
        fun having(ws: List<String>) = pool.filter { t -> val all = norm("${t.title} ${t.artist} ${t.album} ${genreOf(t)}"); ws.all { it in all } }
        // (9.2.4) as said, else without "by", "from", "another"… in front
        val named = DjCommandRules.askedName(words.joinToString(" "))
        val hits = having(words).ifEmpty { having(named.split(" ")) }
            // (a lot of an artist: theirs only, not a song that only has their name in its title or album)
            .let { h -> if (lot.get() == null) h else h.filter { byArtist(it, text) || byArtist(it, named) }.ifEmpty { h } }
        val songs = askedOf(hits)
        if (songs.isEmpty()) return null
        return Built("ask", songs, "From $name, you asked for ${text.trim()}: “${saidTitle(songs[0].title)}” by ${names(songs.take(1))} first.")
    }

    /** (blocking) A set for what you asked: an artist, a genre, a decade or a vibe; null if nothing fits.
     *  Playing from songs you picked: the ones of them that match, else from everywhere. */
    fun ask(text: String, n: Int = 0, not: List<Track> = emptyList()): Built? {
        // (9.2.4) "a lot of …", asked for by voice (n), or typed or answered to the DJ (in the words)
        val much = if (n > 0) text else VoiceCommandRules.lotOf(text)
        if (much != null) lot.set(Lot(if (n > 0) n else VoiceCommandRules.LOT, not.mapTo(HashSet()) { songKey(it) }))
        try {
            return askAny(much ?: text)?.let { it.copy(songs = Music.localsOf(it.songs).distinctBy { t -> t.id }, detail = text.trim()) }   // your own copies (each once)
        } finally { lot.remove() }
    }

    /** "Play the 80s": your own songs that came out then, by the year in their files (the ones read so far, and some
     *  more read now); null when fewer than four are known (then it is looked for as before: a genre, a tag, a mix).
     *  Before, a decade asked for never looked at your files' years, though the DJ's own decade sets do. */
    private fun askDecade(text: String): Built? {
        val decade = DecadeAsk.of(text) ?: return null
        val pool = scope?.second ?: runCatching { Music.mySongs() }.getOrDefault(emptyList())
        tagsLoaded()
        var read = 0
        val hits = pool.shuffled().filter { t ->
            val info = t.file?.let { tagInfo[it] } ?: if (read < 150 && t.file != null) { read++; tagOf(t) } else null
            info?.first?.let { KindRules.decadeOf(it) } == decade
        }
        if (read > 0) runCatching { saveTags() }
        val songs = if (lot.get() != null) askedOf(hits) else pick(hits, SET, used)
        if (songs.size < 4) return null
        return Built("ask", songs, "You asked for ${KindRules.decadeName(decade)}: from your own music, “${saidTitle(songs[0].title)}” by ${names(songs.take(1))} first.")
    }

    private fun askAny(text: String): Built? {
        askDecade(text)?.let { return it }
        val sc = scope ?: return askAll(text)
        askFrom(text)?.let { return it }
        if (!withNew) return null   // Only my songs: nothing from anywhere else
        return askAll(text)?.let { it.copy(line = "There's nothing like that in ${sc.first}, so from everywhere: ${it.line}") }
    }

    /** A set of your songs with mood, for what you asked; null when fewer than three have it. */
    private fun askMood(mood: String, asked: String, taste: Taste): Built? {
        val have = Moods.songs(mood)
        val songs = ok(taste, have).ifEmpty { have }.let { if (lot.get() != null) askedOf(it) else pick(it.shuffled(), SET, used) }
        if (songs.size < 3) return null
        return Built("ask", songs, "You asked for $asked: here's something ${Moods.adjective(mood)} from your music, starting with “${saidTitle(songs[0].title)}” by ${names(songs.take(1))}.")
    }

    private fun askAll(text: String): Built? {
        val taste = loadTaste()
        val asked = text.trim()
        val words = Regex("[\\p{L}\\p{N}_'&.-]+").findAll(asked).map { it.value }.filter { it.lowercase() !in FILLER }.joinToString(" ")
        val named = HashMap<String, String>()
        taste.artists.forEach { named[norm(it)] = it }
        taste.mine.values.forEach { val a = WholeArtists.lead(it.artist); if (a.isNotEmpty()) named[norm(a)] = a }
        // (8.4) How you feel ("I'm stressed", "pump me up", "sad but don't want to wallow"): a journey of your songs
        if (lot.get() == null) askFeeling(asked, taste)?.let { return it }   // (a lot of a mood is that mood, not a journey)
        // A mood ("something chill", "sad songs"): your own songs with that mood first (Moods), when that's all you asked
        val mood = Moods.fromWords(words)
        val justMood = mood != null && words.split(" ").count { it.isNotBlank() } <= 2
        if (justMood) askMood(mood!!, asked, taste)?.let { return it }
        // (9.2.4, the owner's: "play more Owl City") as said, else without "by", "from", "another"… in front
        val asName = listOf(words, DjCommandRules.askedName(words)).distinct().filter { it.isNotEmpty() }
        var who = asName.firstNotNullOfOrNull { w -> bestNamed(named.values.toList(), w) { it } }
        val vibe = justMood || words.lowercase().split(" ").any { it in WORDS } || Regex("\\d0s").containsMatchIn(words)
        if (!vibe) for (w in asName) {
            if (who != null) break
            val info = runCatching { Music.artistInfo(w, null) }.getOrNull()   // else not an artist
            // Only an artist called just that: "drum and bass" isn't DrymBass.
            val the = Regex("^the ", RegexOption.IGNORE_CASE)
            if (info != null && norm(info.name.replace(the, "")) == norm(w.replace(the, ""))) who = info.name
        }
        if (who != null) {
            val info = artistTop(who)
            val theirs = taste.mine.values.filter { t -> norm(who) in splitArtists(t.artist).map { norm(it) } }
            // (9.2.4) a lot of them: ten of yours by them (all you have, if fewer)
            if (lot.get() != null && theirs.isNotEmpty()) askedOf(theirs).let { return Built("ask", it, "A lot of ${info?.name?.ifEmpty { null } ?: who}, coming up, starting with “${saidTitle(it[0].title)}”.") }
            val songs = pick(pick(theirs, 2, used) + (info?.top ?: emptyList()), SET, used).let { if (it.size >= 3) it else SetRules.filled(it, theirs, SET) }
            if (songs.isNotEmpty()) return Built("ask", songs, "${info?.name?.ifEmpty { null } ?: who}, coming up: some you know, and some you might not.")
        }
        if (mood != null) askMood(mood, asked, taste)?.let { return it }
        val tags = tags(asked)
        // Your own songs' genres first ("rock": your songs tagged Rock or Indie Rock), then Last.fm's
        for (g in (listOf(words) + tags).filter { it.isNotBlank() }.distinct()) {
            val songs = genreSongs(g, taste)
            if (songs.size >= 3) remember(GENRE_HISTORY, KindRules.genreKey(g), keep = GENRES_KEPT)   // it has had its turn
            if (songs.size >= 3) return Built("ask", songs, "You asked for $asked: here's ${g.lowercase()} from your music, starting with “${saidTitle(songs[0].title)}” by ${names(songs.take(1))}.")
        }
        for (tag in tags) {
            val songs = tagSongs(tag, taste)
            if (songs.size >= 3) return Built("ask", songs, "You asked for $asked, so here's some $tag, starting with “${saidTitle(songs[0].title)}” by ${names(songs.take(1))}.")
        }
        // A playlist of it: named by its mood ("chill"), which finds a curated one more often than a sentence.
        for (q in (tags.take(1) + asked).distinct()) for (key in services()) {
            val found = runCatching { Music.sources[key]?.mixFor(q) ?: emptyList() }.getOrDefault(emptyList())   // else the other service
            val songs = pick(found, SET, used)
            if (songs.size >= 3) return Built("ask", songs, "You asked for $asked. Here's a mix of it, starting with “${saidTitle(songs[0].title)}” by ${names(songs.take(1))}.")
        }
        return null
    }

    /** A set of kind as playing from everything makes it (or for songs you picked, with [only] set). */
    private fun regularSet(k: String, taste: Taste): Pair<List<Track>, String>? = when (k) {
        "repeat" -> setRepeat(taste)
        "throwback" -> setThrowback(taste)
        "fresh" -> setFresh(taste)
        "deep" -> setDeep(taste)
        "genre" -> setGenre(taste)
        "like" -> setLike(taste)
        "hour" -> setHour(taste)
        "rediscover" -> setRediscover(taste)
        "mostplayed" -> setMostPlayed(taste)
        "discover" -> setDiscover(taste)
        "spotlight" -> setSpotlight(taste)
        "album" -> setAlbum(taste)
        "yearago" -> setYearAgo(taste)
        "decade" -> setDecade(taste)
        "onehit" -> setOneHit(taste)
        "neverskip" -> setNeverSkipped(taste)
        "second" -> setSecondChance(taste)
        "unreleased" -> setUnreleased(taste)
        "voiceasked" -> setVoiceAsked(taste)
        "streak" -> setStreak(taste)
        "loops" -> setLoops(taste)
        "loopsmonth" -> setLoopsMonth(taste)
        "loopsthen" -> setLoopsThen(taste)
        "likeloops" -> setLikeLoops(taste)
        "journey" -> setJourney(taste)
        "nightdrive" -> setNightDrive(taste)
        "samemood" -> setSameMood(taste)
        "opposite" -> setOpposite(taste)
        "tempo" -> setTempo(taste)
        "about" -> setAbout(taste)
        "moodyearago" -> setMoodYearAgo(taste)
        // (8.4.33, the owner's: hands-free) one artist's songs you play most, or put on repeat most
        else -> when {
            // (8.4.34) an artist heard the way it sounds ("Hooks"): the one of yours it sounds like (Hoax)
            k.startsWith("mostplayedby:") || k.startsWith("loopsby:") || k.startsWith("topby:") -> {
                val said = k.substringAfterLast(':')
                val who = if (taste.all.any { byArtist(it, said) }) said
                    else taste.all.map { WholeArtists.lead(it.artist) }.filter { it.isNotBlank() }.distinct()
                        .let { names -> SoundAlike.best(said, names)?.let { names[it] } ?: ArtistHearing.meant(said, names.map { ArtistHearing.Artist(it) })?.name } ?: said
                val k2 = k.substringBeforeLast(':') + ":" + who
                when {
                    k2.startsWith("mostplayedby:") -> setMostPlayedBy(taste, who)
                    k2.startsWith("topby:") -> setTopBy(taste, who, k2.removePrefix("topby:").substringBefore(':').toIntOrNull() ?: 10)
                    else -> setLoopsBy(taste, who)
                }
            }
            else -> null
        }
    }

    /** (8.4.33) Whether t is by the artist said ("hippo campus"): its lead artist, or one it credits. */
    private fun byArtist(t: Track, said: String): Boolean {
        // (8.4.34) numbers either way: "maroon five" is Maroon 5
        val want = SpokenNumbers.key(said)
        if (want.isEmpty()) return false
        return splitArtists(t.artist).any { a -> SpokenNumbers.key(a) == want } || SpokenNumbers.key(WholeArtists.lead(t.artist)) == want
    }

    /** The songs the DJ may play (in scope, not "never in the DJ"), the ones played lately kept. */
    private fun allowed(pool: List<Track>): List<Track> = pool.filter { inScope(it) && Signals.djMay(it) }

    /** (8.4.34, the owner's: "it should always choose the most played ones first, unless those are songs that you have
     *  heard within the last 300 songs… if there are no other options… it would then allow the other ones") Songs in
     *  order of how much you play them, most first, leaving out those played in your last 300 (in the DJ or added
     *  hands-free); only when too few are left do those come back, the most played of them first. Before, it picked at
     *  random among the top 40, so songs you rarely play came up. */
    private fun mostFirst(ranked: List<Track>): List<Track> {
        val all = ranked.let(StreamLibraryRules::once)
        val (fresh, lately) = all.partition { !isUsed(it, used) }
        return (fresh + lately).take(SET)
    }

    /** (8.4.33, the owner's) Your most played songs by one artist, most played first (see [mostFirst]). */
    private fun setMostPlayedBy(taste: Taste, artist: String): Pair<List<Track>, String>? {
        val ranked = allowed(taste.all.filter { byArtist(it, artist) && playsOf(taste, it) > 0 }).sortedByDescending { playsOf(taste, it) }
        val songs = mostFirst(ranked)
        if (songs.size < 3) return null
        val who = WholeArtists.lead(songs[0].artist)
        of(who)
        return songs to say("mostplayedby",
            "Your most played $who, starting with ${q(songs[0])}.",
            "All $who, all songs you keep coming back to. ${q(songs[0])} first.",
            "A run of your favourite $who songs, opening with ${q(songs[0])}.")
    }

    /** (8.4.34, the owner's: "play my top 5 / 10 / 15 from <artist>… they don't want to have that rule of the 300 songs…
     *  it would always be the top 5, top 15, or top 10 songs… from all time") Exactly your top n songs by the artist,
     *  by all-time plays, most played first, whether or not they've played lately. */
    private fun setTopBy(taste: Taste, artist: String, n: Int): Pair<List<Track>, String>? {
        val songs = allowed(taste.all.filter { byArtist(it, artist) && playsOf(taste, it) > 0 })
            .sortedByDescending { playsOf(taste, it) }.let(StreamLibraryRules::once).take(n.coerceIn(1, 50))
        if (songs.isEmpty()) return null
        val who = WholeArtists.lead(songs[0].artist)
        of("top ${songs.size}, $who")
        return songs to say("topby",
            "Your top ${songs.size} $who, all time. Number one is ${q(songs[0])}.",
            "The $who songs you've played most, ever. ${q(songs[0])} leads.",
            "Your all-time top ${songs.size} $who, starting at the top with ${q(songs[0])}.")
    }

    /** (8.4.33, the owner's) The songs by one artist you've let play again most (Repeat one), most replayed first.
     *  (8.4.34, the owner's: "it would not use the 300 song rule. It would always just play the most repeated songs,
     *  even if it means playing the same ones again") Always the top ones, played lately or not. */
    private fun setLoopsBy(taste: Taste, artist: String): Pair<List<Track>, String>? {
        val counts = loopTracks().filter { byArtist(it.first, artist) }.sortedByDescending { it.second }
        val songs = allowed(counts.map { it.first }).let(StreamLibraryRules::once).take(SET)
        if (songs.size < 3) return null
        val who = WholeArtists.lead(songs[0].artist)
        of(who)
        return songs to say("loopsby",
            "The $who songs you put on repeat most. ${q(songs[0])} leads.",
            "$who, the ones you couldn't let go of. Starting with ${q(songs[0])}.",
            "Your most replayed $who, beginning with ${q(songs[0])}.")
    }

    /** (8.4.33) A set added to a queue outside the DJ (hands-free): what it held is kept, and its songs count as played
     *  for the next 300, as the DJ's own do. */
    fun usedOutside(b: Built) { runCatching { commit(b.id) }; played(b.songs) }

    /** (8.4.33) A song's year, from its file's tags (null unknown). */
    fun yearOf(t: Track): Int? = runCatching { tagOf(t)?.first?.takeIf { it > 0 } }.getOrNull()

    /** (8.4.33) One of lines for key, from a shuffle bag (none said again until the others have been). */
    fun line(key: String, lines: List<String>): String = if (lines.isEmpty()) "" else say("voice-$key", *lines.toTypedArray())

    /** (blocking) The next set: of kind, else a kind picked at random that has songs, none of the kinds of the last
     *  15 sets (fewer when there are few kinds to choose from; see [kindsToTry]), avoid (the kind playing now) only
     *  when no other has. first: the DJ's first set, with its hello. coming: the song keys still to come in the
     *  queue. Null if there are none. */
    fun build(kind: String? = null, avoid: String? = null, first: Boolean = false, coming: Set<Pair<String, String>> = emptySet()): Built? {
        loadRecent()   // the last sets' songs (kept across restarts), so none comes back too soon
        val taste = loadTaste()
        val sc0 = scope
        val order = if (sc0 != null) (if (withNew) FROM_NEW_ORDER else FROM_ORDER) else ORDER
        val key = if (sc0 != null) FROM_HISTORY else KIND_HISTORY
        val tries = if (kind != null) listOf(kind) else kindsToTry(order, key, avoid)
        outNow.set(usedInLast(window()) + coming)   // kept out of every set from the start (see outNow)
        val id = setIds.incrementAndGet()
        building.set(id)   // what it adds to the histories is held until it's played (see Hold)
        life.planned(id)
        try {
        for (k in tries) {
            setIsOf.remove()
            val sc = sc0   // (the songs it plays from, as they were when the set was begun: read again at each kind, a change half-way mixed two)
            val built = if (k.startsWith("mood:")) setMoodMix(taste, sc?.second, k.removePrefix("mood:"))   // the mood's songs, known and new
            else if (sc != null && k in FROM_KINDS) fromSet(k, taste, coming)
            else if (sc != null) {
                // A kind made for everything, for the songs picked: of only them; the kinds of new songs go by them
                // (songs like them, their artists)
                val keys = HashSet<Pair<String, String>>()
                sc.second.forEach { keys += songKey(it); keys += Stats.statsKey(it.title, it.artist) }
                if (k in NEW_KINDS && whole) regularSet(k, taste)   // new songs like what you listen to
                else if (k in NEW_KINDS) {
                    val artists = sc.second.groupingBy { WholeArtists.lead(it.artist) }.eachCount().entries
                        .filter { it.key.isNotEmpty() }.sortedByDescending { it.value }.map { it.key }.take(20)
                    regularSet(k, Taste(taste.mine, sc.second.shuffled().take(20), sc.second, artists, taste.last, taste.hour, taste.years,
                        taste.facts, taste.moods, taste.moodHour, taste.moodPlays, taste.dayAgo, taste.streak, taste.habits, taste.apart))
                } else {
                    only.set(keys)
                    try {
                        regularSet(k, taste)?.let { (songs, line) -> without(songs, line) { !inScope(it) }?.let { it to line } }
                    } finally { only.set(null) }
                }
            } else regularSet(k, taste)
            // Never a song the DJ played in its last 300 (or one still to come), whatever the kind: the kinds made for the
            // songs picked keep to that themselves (letting the longest-ago back in when there are few)
            // (8.4.34) an artist's top songs, most played or most replayed keep to their own rule (see mostFirst, setTopBy)
            val ownRule = k.startsWith("topby:") || k.startsWith("mostplayedby:") || k.startsWith("loopsby:")
            val got0 = if (built == null || (sc != null && k in FROM_KINDS)) built
            else if (ownRule) without(built.first, built.second) { songKey(it) in coming }?.let { it to built.second } ?: built
            else {
                // (A last look: the sets keep these out themselves now. One that still has such a song loses it only if
                // its line doesn't name it; else the set is left for another time.)
                val avoidNow = used
                without(built.first, built.second) { isUsed(it, avoidNow) || songKey(it) in coming }?.let { it to built.second }
            }
            // Songs that can't be queued (new music off: a stream, with no copy of yours: DjDirector.queueable) out now,
            // the same way: queuing took them out after the line was written, and the DJ named a song that then didn't
            // play, another one first (the owner's, twice)
            val got = if (got0 == null) null else {
                val loc = Music.localsOf(got0.first)
                val out = got0.first.indices.filter { i -> loc.getOrNull(i)?.let(playable) != true }.map { songKey(got0.first[it]) }.toSet()
                if (out.isEmpty()) got0 else without(got0.first, got0.second) { songKey(it) in out }?.let { it to got0.second }
            }
            if (got == null) {   // can't make one now: tried after the others for a while, and not counted
                if (kind == null) dead["$key:$k"] = now()
                unhold(id)   // nothing of a kind that made no set is held
                continue
            }
            dead.remove("$key:$k")
            if (k in order) remember(KIND_HISTORY, canon(k), keep = 200)   // played: it waits until every other kind has had a turn
            // Every set flows by mood (calm building up, loud easing down), song to song the way you play them yourself, and
            // no artist comes twice in a row (nor more than twice in a set, but for an artist's own set); an album moment
            // stays in the album's order
            // …and the song the line names first is the one that plays first ("leads", "gets us going", "we start with")
            val songs = if (k in KEEP_ORDER || ownRule) got.first
                else LeadRules.leadFirst(spread(flow(arc(got.first), taste), cap = k !in setOf("spotlight", "deep", "artist", "discover")), got.second,
                    { leadOf(it) }) { saidTitle(it.title) }
            lastSetEnergy = songs.lastOrNull()?.let { runCatching { Moods.energy(it) }.getOrNull() }   // (8.4) for the next set's mood
            val opener0 = if (first) hello() else timeFlavor()
            val (opener, line) = ScriptRules.opened(opener0, got.second, first)
            // A break is MOST_WORDS words at most, as said: a word about the day goes first if it's over (a hello stays)

            // Now and then (and never on the first set: that has its hello) something the DJ knows about you
            var fact = if (!first && Random.nextInt(5) < 2) fact(songs) ?: "" else ""
            if (!ScriptRules.factFits(line, fact)) {   // no room for it: told another time
                fact = ""
                synchronized(lock) { holds.removeAll { it.set == id && it.key == FACT_HISTORY } }
            }
            // Every song you have yourself (a file or a download) plays from your copy, its cover and tags shown from the start
            life.move(id, SetState.SCRIPTED)
            return Built(k, Music.localsOf(songs), line, fact, id, opener, first, timeKey(), detail = setIsOf.get().orEmpty())
        }
        } finally { outNow.set(null); building.set(null) }
        life.move(id, SetState.DROPPED)   // no kind could make a set
        return null
    }
}
