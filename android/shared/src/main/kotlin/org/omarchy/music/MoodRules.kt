package org.omarchy.music

import kotlin.math.abs

/** How a song's moods are worked out, from its clues, each adding points to the moods it suggests:
 *  - its tags (Last.fm's, for the song and, at a bit less, its artist): words like “chill”, “sad”, “party”,
 *    and genres too (most Last.fm tags are genres). The strongest clue: people chose them.
 *  - its file's genre: “Death Metal” leans Energetic, “Lo-fi” leans Chill and Focus, “House” leans Party.
 *  - its sound (see [SoundMood]): loud, fast and busy leans Energetic; slow, quiet and sparse leans Calm;
 *    a minor key leans Sad or Dark, a major one Happy; a steady danceable beat leans Party. Sound only says
 *    which moods stand out from the rest, so it can tip a choice but rarely outweighs real tags.
 *  - its words (see [LyricsMood]), when they've been read: Sad, Romantic and Dark most.
 *  Each mood's points become its score (0–1); the song is in every mood that scores high enough, the top one its main
 *  mood (see [judge]). */
object MoodRules {
    /** (8.4.42, the owner's: "make sure that it never mentions happy words or sad sound. Just say happy and sad at the
     *  same time. The DJ has no clue whether the sound is what's happy and the lyrics are what's sad") Whether a line
     *  says which part of a song is happy and which is sad (its sound, music or beat against its words or lyrics): the
     *  DJ never says one of those. */
    fun splitsHappySad(text: String): Boolean {
        val t = text.lowercase()
        val part = Regex("\\b(sound|sounds|sounding|music|musically|melody|melodies|melodic|tune|tunes|beat|beats|upbeat|instrumental|instrumentation|production|arrangement|chords|tempo|lyrics|lyric|lyrically|words)\\b")
        val feel = Regex("\\b(happy|happier|sad|sadder|sadness|glad|cheerful|cheery|bright|upbeat|joyful|joyous|melancholy|melancholic|gloomy|somber|sombre|sorrowful|mournful|hopeful|dark|bittersweet|contrast|contrasts|belies|belie|hides|masks|despite)\\b")
        return part.containsMatchIn(t) && feel.findAll(t).count() + (if (Regex("\\bupbeat\\b").containsMatchIn(t)) 1 else 0) >= 2
    }

    /** (8.4.22, the owner's) What Scan moods is about to do: the new songs it hears, the songs whose words it reads (never
     *  read before), and the rest only have their moods written into their files. */
    fun scanPlanText(hear: Int, read: Int, all: Int): String {
        val f = java.util.Locale.ENGLISH
        fun n(x: Int, one: String, many: String) = String.format(f, "%,d %s", x, if (x == 1) one else many)
        val write = (all - maxOf(hear, read)).coerceAtLeast(0)
        val parts = listOfNotNull(
            if (hear > 0) n(hear, "new song", "new songs") + " to hear" else null,
            if (read > 0) n(read, "song's words", "songs' words") + " to read" else null,
            if (write > 0) n(write, "file", "files") + " to write the moods into (nothing heard again)" else null)
        return if (parts.isEmpty()) "nothing to do" else parts.joinToString(", ")
    }

    /** The moods, in the order the Moods tab shows them. */
    val ALL = listOf("Happy", "Bittersweet", "Energetic", "Calm", "Groovy", "Dreamy", "Focus", "Romantic", "Friendship", "Sad")

    /** (8.4.25, the owner's) Friendship: songs about friends, a brother or sister, the people who have your back (My Blood
     *  by Twenty One Pilots), which the words made Romantic before. Like Romantic it goes by the words, and a song is never
     *  both: whichever its words say more stands. */
    const val FRIENDSHIP = "Friendship"

    /** (8.4.3, the owner's) Where a song sits between calm and lively: Calm, Groovy (calm and energetic in one song,
     *  at once or across it) or Energetic. Every song that's been heard is one of them. */
    val AXIS = listOf("Calm", "Groovy", "Energetic")

    /** (8.4.3, the owner's) The mixed lists under the moods: not moods of their own, only the songs of these moods
     *  together, named "Calm + Groovy". */
    val MIXES: List<List<String>> = listOf(
        listOf("Happy", "Bittersweet"), listOf("Sad", "Bittersweet"), listOf("Happy", "Bittersweet", "Sad"),
        listOf("Energetic", "Groovy"), listOf("Calm", "Groovy"), listOf("Calm", "Energetic", "Groovy"))

    fun mixName(moods: List<String>): String = moods.joinToString(" + ")

    /** A mixed list's moods from its name ("Calm + Groovy"), or null when it isn't one. */
    fun mixOf(name: String): List<String>? = MIXES.firstOrNull { mixName(it) == name }

    /** A mixed list's songs: each mood's songs in turn (its best fits first), every song once. */
    fun <T> mixSongs(lists: List<List<T>>, id: (T) -> String): List<T> {
        val seen = HashSet<String>(); val out = ArrayList<T>()
        val most = lists.maxOfOrNull { it.size } ?: 0
        // Taken in turn, a song from each, so the start of the list has all its moods in it
        for (i in 0 until most) for (l in lists) l.getOrNull(i)?.let { if (seen.add(id(it))) out += it }
        return out
    }

    /** (8.4, the owner's wish) Moods that were the same thing, now one: Party and Hype are Energetic, Chill is Calm, and
     *  Dark and Intense are Sad (Intense was only a higher level of sad). A song that was one of them (in its file, in a backup, set by hand, read in its words) is the
     *  mood it joined. */
    val INTO = mapOf("Party" to "Energetic", "Hype" to "Energetic", "Chill" to "Calm", "Dark" to "Sad", "Intense" to "Sad")
    val MERGED: Set<String> get() = INTO.keys
    fun canon(m: String): String = INTO.entries.firstOrNull { it.key.equals(m.trim(), true) }?.value ?: m.trim()
    /** Points or scores with each merged mood's given to the mood it joined (the most of them, not their sum). */
    fun fold(m: Map<String, Double>): Map<String, Double> {
        if (m.keys.none { canon(it) != it }) return m
        val out = LinkedHashMap<String, Double>()
        for ((k, v) in m) out.merge(canon(k), v) { a, b -> maxOf(a, b) }
        return out
    }
    /** A list of moods, merged ones as the mood they joined, each once. */
    fun canonAll(moods: List<String>): List<String> = moods.map { canon(it) }.filter { it.isNotEmpty() }.distinct()

    /** (8.4, the owner's rules) Moods a song can't have both of: a sad song isn't happy, and a calm one isn't
     *  energetic. The one it is more of stands. Romantic, Dreamy and Focus go with any mood. (8.4.3) Groovy is calm and
     *  energetic at once, so it's neither of them; and a Sad song is never Energetic (sad words on an energetic song
     *  are Bittersweet). */
    private val APART = listOf("Happy" to "Sad", "Calm" to "Energetic", "Bittersweet" to "Happy", "Bittersweet" to "Sad",
        "Groovy" to "Calm", "Groovy" to "Energetic", "Sad" to "Energetic", "Friendship" to "Romantic")
        .flatMap { (x, y) -> listOf(x to y, y to x) }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    fun apart(a: String, b: String): Boolean = canon(b) in APART[canon(a)].orEmpty()
    /** (9.1.5, the owner's: a song that fits both) Moods the app never gives together by itself, but you can: Friendship
     *  and Romantic. The scan keeps to [apart]. */
    private val BY_HAND = setOf(FRIENDSHIP, "Romantic")
    /** [apart], for moods picked by hand and ones already kept (in a file, a backup, from the other device). */
    fun apartByHand(a: String, b: String): Boolean = apart(a, b) && setOf(canon(a), canon(b)) != BY_HAND
    /** A song's moods in the shape the rules allow: in order (the first, the one it is most, stands), each one left out
     *  that can't go with one before it; at most [MOST]. Merged moods as the mood they joined. */
    fun shape(moods: List<String>, most: Int = MOST): List<String> = shaped(moods, most, ::apart)
    /** [shape] for moods already kept, which can be ones you picked: Friendship and Romantic both stay ([apartByHand]). */
    fun shapeKept(moods: List<String>, most: Int = MOST): List<String> = shaped(moods, most, ::apartByHand)
    private fun shaped(moods: List<String>, most: Int, never: (String, String) -> Boolean): List<String> {
        val out = ArrayList<String>()
        for (m in canonAll(moods)) if (out.size < most && out.none { never(it, m) }) out += m
        return out
    }

    /** Mood words in tags (whole words): the moods they mean, and how much. */
    private val WORDS: List<Pair<List<String>, Map<String, Double>>> = listOf(
        listOf("chill", "chillout", "chill out", "chilled", "laid back", "laidback", "lounge", "downtempo", "trip hop", "chillhop",
            "lofi", "lo fi", "chillwave", "rainy day") to mapOf("Chill" to 1.0),
        listOf("mellow") to mapOf("Calm" to 0.8, "Chill" to 0.5),
        listOf("relax", "relaxing", "calm", "peaceful", "soft", "gentle", "soothing", "quiet", "tranquil", "serene") to mapOf("Calm" to 1.0),
        listOf("sleep", "sleepy", "lullaby") to mapOf("Calm" to 1.0, "Dreamy" to 0.4),
        listOf("sad", "melancholic", "melancholy", "melancholia", "depressing", "depressive", "heartbreak", "heartbroken", "sorrow",
            "crying", "lonely", "grief") to mapOf("Sad" to 1.0),
        listOf("bittersweet") to mapOf("Bittersweet" to 1.0),
        listOf("groovy", "groove") to mapOf("Groovy" to 1.0),
        listOf("nostalgic", "nostalgia", "wistful") to mapOf("Bittersweet" to 0.6),
        listOf("emotional") to mapOf("Sad" to 0.5, "Romantic" to 0.2),
        listOf("happy", "feel good", "feelgood", "cheerful", "joyful", "joy", "fun", "sunny", "summer", "uplifting", "optimistic",
            "good vibes", "positive") to mapOf("Happy" to 1.0),
        listOf("upbeat") to mapOf("Happy" to 0.7, "Energetic" to 0.6),
        listOf("energetic", "energy", "workout", "running", "gym", "power", "fast", "adrenaline") to mapOf("Energetic" to 1.0),
        listOf("driving", "road trip") to mapOf("Energetic" to 0.6, "Happy" to 0.3),
        listOf("party", "dance", "club", "dancefloor", "clubbing", "danceable") to mapOf("Party" to 1.0),
        listOf("hype", "banger", "bangers", "turn up", "pump up", "hard hitting") to mapOf("Hype" to 1.0),
        listOf("epic", "anthem", "anthemic") to mapOf("Energetic" to 0.5, "Hype" to 0.4),
        // (8.4.25) Friendship
        listOf("friendship", "friends", "friend", "best friends", "best friend", "brotherhood", "bromance", "loyalty") to mapOf("Friendship" to 1.0),
        listOf("romantic", "love", "love songs", "love song", "sensual", "sexy", "seductive", "slow jams", "slow jam") to mapOf("Romantic" to 1.0),
        listOf("ballad", "ballads") to mapOf("Romantic" to 0.6, "Sad" to 0.3),
        // (8.4: Intense is Sad now; an angry, aggressive song is a charged one, Energetic)
        listOf("angry", "aggressive", "rage", "anger", "heavy", "brutal", "furious", "violent") to mapOf("Energetic" to 0.9),
        listOf("intense") to mapOf("Sad" to 0.6, "Energetic" to 0.4),
        listOf("dark", "sinister", "haunting", "creepy", "eerie", "noir", "ominous", "evil") to mapOf("Dark" to 1.0),
        listOf("dreamy", "dream", "ethereal", "atmospheric", "spacey", "hazy", "floating", "hypnotic") to mapOf("Dreamy" to 1.0),
        // (8.4) Focus is the owner's: inspirational workout music, songs to work hard and keep moving to. Study and
        // background music is Calm now.
        listOf("motivation", "motivational", "motivating", "inspirational", "inspiring", "empowering", "workout", "work out",
            "gym", "training", "running", "pump up", "pump-up", "fitness", "sport", "sports", "victory", "anthem", "anthems",
            "triumphant", "uplifting rock", "workout music", "gym music", "running music", "beast mode", "hype up") to mapOf("Focus" to 1.0),
        // (8.4, the owner's) Music to focus to, by its tags, is Focus too (its quiet, even sound alone says Calm)
        listOf("focus", "focused", "study", "studying", "study music", "concentration", "concentrate", "background", "coding",
            "programming", "productivity", "deep work") to mapOf("Focus" to 1.0),
    ).map { (ws, m) -> ws.map { " $it " } to fold(m) }

    /** Genre names (as part of a genre or a tag: “metal” is in “Death Metal” and “metalcore”) and the moods they lean to. */
    private val GENRES: List<Pair<List<String>, Map<String, Double>>> = listOf(
        listOf("metal", "hardcore", "grindcore", "deathcore", "thrash") to mapOf("Energetic" to 0.9, "Dark" to 0.3),
        listOf("punk") to mapOf("Energetic" to 0.8),
        listOf("hard rock") to mapOf("Energetic" to 0.6),
        listOf("rock") to mapOf("Energetic" to 0.5),
        listOf("grunge") to mapOf("Sad" to 0.5, "Energetic" to 0.3),
        listOf("emo ", "emocore", "midwest emo") to mapOf("Sad" to 0.8),
        listOf("goth", "darkwave", "industrial", "dark") to mapOf("Dark" to 0.9),
        listOf("phonk") to mapOf("Hype" to 0.7, "Dark" to 0.5),
        listOf("trap") to mapOf("Hype" to 0.9),
        listOf("hip hop", "hiphop", "rap", "drill", "grime") to mapOf("Hype" to 0.8, "Energetic" to 0.3),
        listOf("drum and bass", "drum & bass", "drum&bass", "dnb", "dubstep", "jungle", "hardstyle", "breakbeat") to mapOf("Energetic" to 0.9, "Hype" to 0.5),
        listOf("house", "techno", "edm", "electro", "disco", "dance", "club", "garage") to mapOf("Party" to 0.8, "Energetic" to 0.5),
        listOf("trance", "psytrance") to mapOf("Energetic" to 0.6, "Dreamy" to 0.4, "Party" to 0.4),
        listOf("reggaeton", "latin", "salsa", "cumbia", "afrobeat", "dancehall", "amapiano", "soca") to mapOf("Party" to 0.8, "Happy" to 0.4),
        listOf("bachata", "bolero") to mapOf("Romantic" to 0.8),
        listOf("funk") to mapOf("Party" to 0.6, "Happy" to 0.5),
        listOf("reggae", "ska") to mapOf("Chill" to 0.6, "Happy" to 0.5),
        listOf("k pop", "kpop", "j pop", "jpop", "bubblegum") to mapOf("Happy" to 0.6, "Party" to 0.5),
        listOf("hyperpop") to mapOf("Hype" to 0.7, "Happy" to 0.3),
        listOf("pop", "synthpop", "electropop", "indiepop", "dancepop") to mapOf("Happy" to 0.5, "Party" to 0.2),
        listOf("r&b", "rnb", "r and b", "rhythm and blues", "neo soul") to mapOf("Romantic" to 0.7, "Chill" to 0.4),
        listOf("soul") to mapOf("Romantic" to 0.6, "Chill" to 0.3),
        listOf("jazz") to mapOf("Chill" to 0.6, "Romantic" to 0.3),
        listOf("bossa nova") to mapOf("Chill" to 0.7, "Romantic" to 0.5),
        listOf("blues") to mapOf("Sad" to 0.6, "Romantic" to 0.2),
        listOf("lofi", "lo fi", "chillhop") to mapOf("Chill" to 0.9),
        listOf("chill", "lounge") to mapOf("Chill" to 0.9),
        listOf("downtempo", "trip hop") to mapOf("Chill" to 0.8, "Dreamy" to 0.4, "Dark" to 0.2),
        listOf("ambient", "drone") to mapOf("Calm" to 0.6, "Dreamy" to 0.5),
        listOf("new age", "meditation") to mapOf("Calm" to 1.0),
        listOf("classical", "baroque", "piano", "chamber") to mapOf("Calm" to 0.7),
        listOf("soundtrack", "score", "cinematic", "orchestral", "film score", "video game music", "game music", "trailer music",
            "epic music") to mapOf("Dreamy" to 0.3),   // (8.4, the owner's: soundtracks go by their sound, not Focus)
        listOf("opera") to mapOf("Romantic" to 0.4, "Sad" to 0.3),
        listOf("shoegaze", "dream pop", "dreampop") to mapOf("Dreamy" to 1.0),
        listOf("synthwave", "vaporwave", "chillwave", "retrowave") to mapOf("Dreamy" to 0.7, "Chill" to 0.4),
        listOf("psychedelic", "psych") to mapOf("Dreamy" to 0.7),
        listOf("post rock") to mapOf("Dreamy" to 0.6),
        listOf("indie") to mapOf("Dreamy" to 0.3, "Chill" to 0.3),
        listOf("folk", "acoustic", "singer songwriter", "americana") to mapOf("Calm" to 0.6, "Sad" to 0.3),
        listOf("country") to mapOf("Happy" to 0.4, "Sad" to 0.2, "Romantic" to 0.2),
        listOf("gospel", "worship", "christian") to mapOf("Happy" to 0.4, "Calm" to 0.4),
        listOf("children", "kids", "christmas", "holiday") to mapOf("Happy" to 0.7),
    ).map { (gs, m) -> gs to fold(m) }

    /** Lower case, every run of other characters one space, a space at each end (for whole-word matching). */
    private fun clean(s: String) = " " + s.lowercase().replace(Regex("[^\\p{L}\\p{N}&]+"), " ").trim() + " "

    // The same tags and genres come up again and again: what each one means is worked out once.
    private val wordsSeen = java.util.concurrent.ConcurrentHashMap<String, Map<String, Double>>()
    private val genresSeen = java.util.concurrent.ConcurrentHashMap<String, Map<String, Double>>()

    /** Points from words (whole words of [text]). */
    private fun fromWords(text: String, weight: Double, into: MutableMap<String, Double>) {
        val pts = wordsSeen.getOrPut(text) {
            val t = clean(text)
            val out = HashMap<String, Double>()
            for ((ws, moods) in WORDS) if (ws.any { it in t }) moods.forEach { (m, v) -> out.merge(m, v, Double::plus) }
            out
        }
        pts.forEach { (m, v) -> into.merge(m, v * weight, Double::plus) }
    }

    /** Points from genre names in [text], at the start of any of its words: “metal” is in “Death Metal” and “metalcore”
     *  (a name ending in a space must be a whole word: “emo ” isn't in “emotional”). */
    private fun fromGenre(text: String, weight: Double, into: MutableMap<String, Double>) {
        val pts = genresSeen.getOrPut(text) {
            val t = clean(text)
            val out = HashMap<String, Double>()
            if (t.isNotBlank()) for ((gs, moods) in GENRES) if (gs.any { " $it" in t }) moods.forEach { (m, v) -> out.merge(m, v, Double::plus) }
            out
        }
        pts.forEach { (m, v) -> into.merge(m, v * weight, Double::plus) }
    }

    private fun clamp(v: Double, lo: Double = 0.0, hi: Double = 1.0) = v.coerceIn(lo, hi)

    // The scales the sound's numbers are read on: from quiet to loud, dull to bright, sparse to busy, no beat to a clear
    // one. Set (November 2026) from what a real collection of 3,300 songs measures, its lowest to its highest twentieth.
    // Before, "loud" ended at -10 dB, which four records in five are louder than (so nearly every song came out
    // Energetic, Hype and Intense, and almost none Calm or Chill), and "busy" at 5 notes a second, the middle of the
    // collection. See docs/rebuild/MOOD_SCAN_REVIEW.md.
    private const val LOUD_LO = -14.0; private const val LOUD_HI = -5.0
    private const val BRIGHT_LO = 1300.0; private const val BRIGHT_HI = 2650.0
    private const val BUSY_LO = 3.4; private const val BUSY_HI = 6.0
    private const val BEAT_LO = 0.2; private const val BEAT_HI = 0.68
    /** How much the words count next to the tags and the sound (1.3 until November 2026: with more, the moods set by
     *  hand were matched better). */
    private const val WORDS_K = 1.7

    /** What the sound alone suggests: each mood's fit (0–1), from simple rules a person can check. */
    fun fromSound(f: SoundFeatures): Map<String, Double> {
        val e = clamp((moodLoud(f) - LOUD_LO) / (LOUD_HI - LOUD_LO))       // energy: quiet … loud (most of the song)
        val fast = if (f.bpm <= 0) 0.5 else clamp((pace(f) - 85) / 55)     // 85 BPM slow … 140 BPM fast
        val slow = 1 - fast
        val b = clamp((f.bright - BRIGHT_LO) / (BRIGHT_HI - BRIGHT_LO))    // warm and dark … bright and sharp
        val d = clamp((f.onsets - BUSY_LO) / (BUSY_HI - BUSY_LO))          // sparse … busy (notes and hits a second)
        val beat = clamp((f.beat - BEAT_LO) / (BEAT_HI - BEAT_LO))         // no steady beat … a clear one
        // even … big swings in loudness (within the part heard; for a whole song, from part to part too)
        val r = clamp(maxOf((f.range - 6) / 14, (f.vary - 2) / 6))
        val up = clamp(f.major); val down = clamp(-f.major)                // major key … minor key
        val mid = clamp(1 - abs(e - 0.4) * 2)                              // neither loud nor quiet
        val dance = if (f.bpm <= 0) 0.0 else clamp(1 - abs(pace(f) - 120) / 30)   // 100–135 BPM: danceable
        // a pace to work out to: best near 130 BPM, about 100–160 (studies of workout music: 120–150 most motivating)
        val drive = if (f.bpm <= 0) 0.4 else clamp(1 - abs(pace(f) - 132) / 32)
        // (8.4) Happy and Sad go by the sound now, the owner's wish (the words led them before, and were most often why
        // a song was wrong). The key, major or minor, is only a rough guess, so they lean on tempo, the beat, how bright
        // and how loud too. Energetic is the liveliest of what was Energetic, Party and Hype.
        // (8.4, the owner's) Many instruments playing softly isn't energetic: busy counts toward Energetic (and against
        // Calm) only as far as it's loud too.
        // (8.4.3, the owner's 60 songs) Calm and Energetic go by the song's energy ([liveliness]: how bright, how loud
        // and how busy, never the tempo): see [axis], which picks one of Calm, Groovy and Energetic.
        val s = liveliness(f)
        val calm = clamp((LIVELY_E - s) / (LIVELY_E - 0.1))
        val energetic = clamp((s - CALM_E) / (0.9 - CALM_E))
        return mapOf(
            "Happy" to 0.3 * up + 0.25 * fast + 0.2 * b + 0.1 * e + 0.15 * beat,
            "Energetic" to energetic,
            "Calm" to calm,   // (8.4: what was Calm and Chill)
            "Dreamy" to 0.3 * (1 - beat) + 0.25 * (1 - d) + 0.2 * (1 - b) + 0.25 * mid,
            // (8.4) Focus, inspirational workout music: loud, a strong steady beat, a driving pace (about 100–150 BPM),
            // and building up; major or minor alike (Believer is minor)
            "Focus" to 0.3 * e + 0.3 * beat + 0.25 * drive + 0.15 * r,
            "Romantic" to 0.35 * slow + 0.25 * mid + 0.2 * up + 0.2 * (1 - d),
            // (8.4, the owner's) slow plays a part in Sad, but no more than how quiet and how dark it sounds: a slow song
            // can be calm, or even happy
            "Sad" to 0.3 * down + 0.2 * slow + 0.25 * (1 - e) + 0.25 * (1 - b),
        )
    }

    /** How much a song's words count for each mood, and how much its sound counts. Both always count for every mood,
     *  only weighed differently (8.4, the owner's wish): the sound leads Happy, Sad, Energetic, Calm, Dreamy and Focus
     *  (the words most often made those wrong); the words lead Romantic (8.4: Intense, which they led too, is
     *  Sad now). Neither is ever left out (no weight below [LEAST_SAY]). */
    private val WORDS_SAY = mapOf("Romantic" to 1.4, "Friendship" to 1.4, "Happy" to 0.7, "Sad" to 0.7, "Energetic" to 0.3,
        "Calm" to 0.3, "Dreamy" to 0.3, "Focus" to 1.2)
    private val SOUND_SAYS = mapOf("Happy" to 2.2, "Sad" to 2.2, "Energetic" to 1.6, "Calm" to 1.6, "Dreamy" to 1.6,
        "Focus" to 1.0, "Romantic" to 0.6, "Friendship" to 0.6)
    /** The least either the words or the sound ever counts for a mood (as a share of its full weight). */
    const val LEAST_SAY = 0.2

    /** How much the words count for mood m in a song that's been heard (1.4: a lot … never under [LEAST_SAY] of the
     *  most). Not heard yet, the words are all there is: they count the same for every mood (1.0). */
    fun wordsWeight(m: String, heard: Boolean = true): Double = if (!heard) 1.0 else maxOf(WORDS_SAY[m] ?: 0.7, LEAST_SAY * 1.4)
    /** How much the sound counts for mood m when there are words too (1.0: as much as with no words). */
    fun soundWeight(m: String): Double = maxOf(SOUND_SAYS[m] ?: 1.0, LEAST_SAY)

    /** Moods on the gloomy side and the glad side (for when the sound and the words disagree). */
    private val GLOOMY = setOf("Sad")
    private val GLAD = setOf("Happy", "Energetic")

    /** A mood's points turned into its score (0–1): how far it fits. 0.7 points: about half. */
    private const val SPREAD = 0.7
    /** (8.4) A soundtrack's Sad counts for this much (soundtracks are only rarely sad). */
    const val SOUNDTRACK_SAD = 0.75
    /** (8.4.4, the owner's) The only moods a soundtrack can be. */
    val SOUNDTRACK_MOODS = setOf("Happy", "Sad", "Bittersweet", "Calm", "Groovy", "Energetic")
    private val SOUNDTRACK = listOf("soundtrack", "soundtracks", "ost", "score", "film score", "movie score", "cinematic",
        "orchestral", "trailer music", "epic music", "video game music", "game music", "original motion picture", "musical",
        // (8.4.4) games' music by its genre ("Game", "VGM", "Video Game")
        "game", "games", "vgm", "video game", "videogame", "video games", "game soundtrack")
    /** A soundtrack, by its genre or the Last.fm tags that say it plainly (0.3 or more). */
    fun soundtrack(genre: String, tags: Map<String, Double> = emptyMap()): Boolean {
        fun says(s: String): Boolean { val t = " " + s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim() + " "; return SOUNDTRACK.any { " $it " in t } }
        return says(genre) || tags.any { (k, w) -> w >= 0.3 && says(k) }
    }
    /** A soundtrack, by its album's name: "… (Original Motion Picture Soundtrack)", "… (Original Score)", "… OST". */
    fun soundtrackAlbum(album: String): Boolean {
        val a = " " + album.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim() + " "
        return listOf(" soundtrack ", " original score ", " ost ", " motion picture ", " music from the ", " original game ",
            " film score ", " music from and inspired by ").any { it in a }
    }
    /** (8.4.25) The least the words must say Friendship for it, and how much of their love-song side they must reach. */
    const val FRIEND_WORDS = 0.35
    const val FRIEND_OVER_LOVE = 0.8

    /** How much the sound counts: how far each mood stands out from the song's average sound, times this. */
    private const val SOUND_K = 1.1
    /** A mood fits the song when its score is at least this… */
    const val FITS = 0.40
    /** …and at least this share of the song's top score (so a song with one very clear mood isn't in many weak ones). */
    const val NEAR_TOP = 0.45
    /** A song that's been heard: its other moods must score this much and come close to its top one (this share of
     *  it). At 0.26 and 0.30 (until November 2026) nearly every song came out in five moods, which says little about
     *  any of them. */
    const val FITS_HEARD = 0.40
    const val NEAR_TOP_HEARD = 0.70
    /** The most moods a song is in (a song in more says little about any of them; 8.4: three, four until then). */
    const val MOST = 4
    /** (8.4, the owner's) With moods Last.fm's tags for the song plainly name, a song can have more: up to this many (all
     *  the moods that can go together). */
    const val MOST_TAGGED = 5
    /** A tag used by this share of the song's taggers or more (Last.fm's count, top tag 100) names a mood for sure. */
    const val TAG_SURE = 0.25
    /** (8.4.1) A song's own Last.fm tags say a mood when its mood words add up to this (a tag used by 15% of its
     *  taggers, say): enough to back a mood up, not to add one ([TAG_SURE]). */
    const val TAG_SAYS = 0.15
    /** (8.4) A song this sad was Sad alone, until 8.4.3 (now Sad goes with Calm, Groovy, Dreamy and Romantic). */
    const val ONLY_SAD = 0.7

    // ---- The sound check: moods the sound plainly says otherwise of (a loud, fast song only Calm; a soft, slow one Energetic) ----
    /** The calm-sounding moods and the lively one: a song that's plainly loud and lively isn't only calm, and the other
     *  way round. (8.4: Intense is Sad now.) */
    val CALM = setOf("Calm", "Dreamy")   // (8.4: Focus is workout music now, not calm)
    val LIVELY = setOf("Energetic")
    /** At or over this, the sound is plainly lively; at or under [CALM_AT], plainly soft and slow. */
    const val LIVELY_AT = 0.62
    const val CALM_AT = 0.3

    /** (8.4.3, the owner's) How much energy a song's sound has, 0 … 1: how bright it is (sharp, high sound: cymbals,
     *  distorted guitars, synths), how loud and how busy (hits a second), three eighths, three eighths and a quarter.
     *  Set from the owner's 60 labelled songs: brightness alone split their Calm and Energetic ones; the tempo and the
     *  beat's strength said nothing (their Calm songs ran from 75 to 157 BPM), and loudness little on its own (a modern
     *  record is loud even when it's gentle: The Porch Song, Joji's). Under [CALM_E] Calm, over [LIVELY_E] Energetic,
     *  between Groovy (51 of the 64 songs where they should be, from these numbers alone). */
    fun energy(f: SoundFeatures): Double {
        val e = clamp((moodLoud(f) - LOUD_LO) / (LOUD_HI - LOUD_LO))
        val b = clamp((f.bright - BRIGHT_LO) / (BRIGHT_HI - BRIGHT_LO))
        val d = clamp((f.onsets - BUSY_LO) / (BUSY_HI - BUSY_LO))
        // no brightness measured (a few songs heard long ago): by how loud and how busy alone
        return if (f.bright <= 0) clamp(0.6 * e + 0.4 * d) else clamp(0.375 * e + 0.375 * b + 0.25 * d)
    }
    const val CALM_E = 0.38
    /** (8.4.3) A song this bright (and not calm) sounds glad: sad words on it are Bittersweet, not Sad. */
    const val GLAD_BRIGHT = 1800.0
    /** (8.4.3) A song whose loudness moves this much from part to part, in this many parts or more, changes a lot: calm
     *  and lively in turn, Groovy (Separator, Dust In Your Pocket), unless it's three quarters one way. */
    const val CHANGES = 5.0
    const val CHANGES_PARTS = 5
    const val LIVELY_E = 0.56
    /** (8.4.10) A middling song heard whole is Groovy only with this much of it calm; otherwise Energetic. */
    const val GROOVY_CALM = 0.22
    /** (8.4.12) Artist tags that make an Energetic song without read words Focus (see judge). */
    val RAP = setOf("rap", "hip hop", "hiphop", "trap", "gangsta rap", "underground rap", "trap rap")
    /** (8.4.12) ...and lively by less than this much more of it than calm: a song lively far more than it's calm moves throughout. */
    const val GROOVY_LEAN = 0.2
    /** (8.4.10, the owner's Anxiety and All 4 Nothing) The words' Bittersweet makes a song Bittersweet at this much, and at
     *  this share of their gladness or sadness (on a song that doesn't sound Calm). */
    const val BITTER_WORDS = 0.38
    const val BITTER_SHARE = 0.55

    /** How lively a song sounds, 0 … 1 ([energy]); heard whole, as much by how much of it is calm or lively. */
    fun liveliness(f: SoundFeatures): Double {
        val l = energy(f)
        return if (f.parts) clamp(0.6 * l + 0.4 * (0.5 + 0.5 * (f.lively - f.calm))) else l
    }
    /** (8.4) A part of a song (20 seconds of it) at or under this sounds calm; at or over [PART_LIVELY], lively. */
    const val PART_CALM = CALM_E
    const val PART_LIVELY = LIVELY_E
    /** (8.4.3) A song this much one way (by time) is that one, whatever its bursts of the other: a calm song with a loud
     *  bit is Calm, an energetic one with soft breaks Energetic (the owner's 75%). */
    const val MOSTLY = 0.75
    /** (8.4.3) Calm and lively for at least this much of the song each: it's both, Groovy. */
    const val BOTH = 0.25
    /** (8.4.12, the owner's examples: High Again, 24 Hours are Energetic) calm for this much at least, for "both" */
    const val BOTH_CALM = 0.3

    /** (8.4.3) The song's tempo, a tempo counted double put right: a song over 150 BPM that doesn't sound energetic is
     *  almost always half that (The Porch Song: 157, really about 78). New scans check every song's tempo as they hear
     *  it ([SoundMood.tempo]); this catches the ones heard before. */
    fun pace(f: SoundFeatures): Double = if (f.bpm >= 150 && energy(f) < LIVELY_E) f.bpm / 2 else f.bpm

    /** (8.4.3, the owner's) Calm, Groovy or Energetic, and how plainly (0–1). Heard whole the 8.4 way: a song calm (or
     *  lively) for three quarters of it is that one; calm and lively for a quarter each, Groovy. Otherwise by its
     *  [liveliness]. The song's own Last.fm tags: calm ones keep it from Energetic, energetic ones from Calm (Groovy then),
     *  and a groovy tag makes it Groovy. */
    fun axis(f: SoundFeatures, calmTag: Boolean = false, livelyTag: Boolean = false, groovyTag: Boolean = false,
             surelyLively: Boolean = false): Pair<String, Double> {
        val s = liveliness(f)
        var m = when {
            f.parts && f.calm >= MOSTLY -> "Calm"
            f.parts && f.lively >= MOSTLY -> "Energetic"
            f.parts && f.calm >= BOTH_CALM && f.lively >= BOTH -> "Groovy"
            f.vary >= CHANGES && f.sections >= CHANGES_PARTS && s >= 0.2 && (!f.parts || (f.calm >= GROOVY_CALM && f.lively - f.calm < 2 * GROOVY_LEAN)) -> "Groovy"
            s < CALM_E -> "Calm"
            s > LIVELY_E -> "Energetic"
            // (8.4.10, the owner's lists: Backdrifts, All Alone, Girl, Bullet in a Gun are Energetic) in the middle, Groovy
            // only when some of it is calm (it rests and moves in turn); a song that never rests is Energetic
            // (8.4.12, the owner's examples: All That is Energetic) and not lively by much more than it is calm
            !f.parts || (f.calm >= GROOVY_CALM && f.lively - f.calm < GROOVY_LEAN) -> "Groovy"
            else -> "Energetic"
        }
        if (groovyTag || (calmTag && livelyTag) || (m == "Energetic" && calmTag) || (m == "Calm" && livelyTag)) m = "Groovy"
        // a party or dance song by its tags, plainly (a quarter of its taggers or more): it moves, Energetic
        else if (m == "Groovy" && surelyLively && !calmTag) m = "Energetic"
        val how = when (m) {
            "Calm" -> clamp((CALM_E - s) / 0.25)
            "Energetic" -> clamp((s - LIVELY_E) / 0.3)
            else -> clamp(1 - abs(s - (CALM_E + LIVELY_E) / 2) / ((LIVELY_E - CALM_E) / 2))
        }
        return m to how
    }
    /** How loud a song is for its mood: how loud most of it is when it was heard whole, else its average. */
    fun moodLoud(f: SoundFeatures): Double = if (f.most != 0.0) f.most else f.loud

    /** (8.4, the owner's) How plainly the sound says the opposite of one of a song's moods (a happy-sounding song in Sad,
     *  a loud, fast one in Calm): the biggest lead the sound gives a mood that can't go with one shown (Happy–Sad,
     *  Calm–Energetic), and what it says in words ("it sounds Happy, not Sad"); null when nothing clashes or it wasn't
     *  heard. Check these puts the plainest clashes first. */
    fun clash(moods: List<String>, f: SoundFeatures?): Pair<Double, String>? {
        if (f == null || moods.isEmpty()) return null
        val heard = fromSound(f)
        var best: Pair<Double, String>? = null
        for (m in moods.map { canon(it) }.distinct()) for (other in APART[m].orEmpty()) {
            if (other == "Bittersweet" || m == "Bittersweet") continue   // happy and sad at once: the sound can't say otherwise
            val lead = (heard[other] ?: 0.0) - (heard[m] ?: 0.0)
            if (lead >= CLASH && lead > (best?.first ?: 0.0)) best = lead to "it sounds $other, not $m"
        }
        return best
    }
    /** How far ahead the opposite mood's sound must be to count as a clash. */
    const val CLASH = 0.2
    /** (8.4, the owner's) Whether a song's sound and its words (the on-device reading) plainly disagree: it sounds happy
     *  and the words are sad, or the other way, or it sounds calm and the words are charged, or the other way. Only then
     *  is the AI reading given the sound too (to weigh irony and a sad story told cheerfully). */
    fun soundWordsDisagree(f: SoundFeatures?, words: LyricsReading?): Boolean {
        if (f == null || words == null || words.instrumental) return false
        val h = fromSound(f)
        val happy = (h["Happy"] ?: 0.0) - (h["Sad"] ?: 0.0)
        val lively = (h["Energetic"] ?: 0.0) - (h["Calm"] ?: 0.0)
        val wordsSad = words.valence <= -0.2 || canon(words.mood) == "Sad"
        val wordsGlad = words.valence >= 0.2 || canon(words.mood) == "Happy"
        return (happy >= 0.15 && wordsSad) || (happy <= -0.15 && wordsGlad) ||
            (lively <= -0.15 && words.energy >= 0.7) || (lively >= 0.15 && words.energy <= 0.25)
    }

    /** (8.4) A song builds up when its last third is this much livelier than its first (see [SoundFeatures.build]). */
    const val BUILDS = 0.25
    fun buildsUp(f: SoundFeatures?): Boolean = f != null && f.build >= BUILDS
    fun windsDown(f: SoundFeatures?): Boolean = f != null && f.build <= -BUILDS

    /** The moods a song should have instead, and why in a few words; null when its sound agrees with them (or isn't known).
     *  Plainly lively but only calm moods: the calm ones give way to Energetic. Plainly soft and slow but only lively moods: they give way to Chill (Calm when it's minor, sad or dark).
     *  Its other moods (Happy, Sad, Romantic…) stay. */
    class SoundFix(val moods: List<String>, val why: String)
    fun soundCheck(moods: List<String>, f: SoundFeatures?): SoundFix? {
        if (f == null || f.loud <= -60 || moods.isEmpty()) return null
        @Suppress("NAME_SHADOWING") val moods = canonAll(moods)
        val l = liveliness(f)
        val calm = moods.filter { it in CALM }; val lively = moods.filter { it in LIVELY }
        val how = (if (f.bpm > 0) "${Math.round(f.bpm)} BPM, " else "") + "about ${Math.round(f.loud)} dB" +
            (if (f.range >= 6) ", its loud parts ${Math.round(f.range)} dB louder" else "")
        if (l >= LIVELY_AT && calm.isNotEmpty() && lively.isEmpty()) {
            return SoundFix(shape(listOf("Energetic") + moods.filter { it !in CALM }),
                "it sounds loud and lively ($how), not ${calm.joinToString(" or ").lowercase()}")
        }
        if (l <= CALM_AT && lively.isNotEmpty() && calm.isEmpty()) {
            val keep = moods.filter { it !in LIVELY }
            return SoundFix(shape(if (keep.isEmpty()) listOf("Calm") else keep),
                "it sounds soft and slow ($how), not ${lively.joinToString(" or ").lowercase()}")
        }
        return null
    }

    /** A song's moods are settled in its file: the file holds moods ([inFile]) that this device didn't write there
     *  itself ([wrote]), and none you picked here ([picked], which go their own way). Such a song isn't waiting for
     *  Scan moods and the scan leaves it alone (moods written on your other device, then the files copied over). A
     *  reset makes the file's moods the app's own (wrote = inFile), so those songs are scanned again then. */
    /** (8.4.10) Two songs' mood texts ("Happy;Energetic") that say the same: the same main mood and the same moods
     *  (old names read as today's: Party is Energetic). A scan writes a file's moods only when they would really change. */
    fun sameMoods(a: String, b: String): Boolean {
        val x = canonAll(a.split(';').map { it.trim() }.filter { it.isNotEmpty() })
        val y = canonAll(b.split(';').map { it.trim() }.filter { it.isNotEmpty() })
        return x.firstOrNull() == y.firstOrNull() && x.toSet() == y.toSet()
    }

    /** (8.4.10) Whether a scan should write its own moods into this file: never on a device that follows the other's
     *  moods (Moods match / Tags match) for a song that has them, since the main device's moods are what go in its file;
     *  else only when they'd really differ ([sameMoods]). */
    fun shouldWrite(follows: Boolean, hasMains: Boolean, now: String, inFile: String): Boolean =
        !(follows && hasMains) && now.isNotEmpty() && !sameMoods(now, inFile)

    fun settledInFile(picked: String, inFile: String, wrote: String): Boolean =
        picked.isEmpty() && inFile.isNotBlank() && inFile != wrote
    /** Words that say a mood at least this much (0–1) count even against a sound that says otherwise. */
    const val STRONG_WORDS = 0.6


    /** What the sound says in a few plain numbers: energy, fast, major, minor, bright (each 0–1). */
    /** Words read surely enough to go by (not an instrumental, nor a guess). */
    private fun sureWordsFor(words: LyricsReading?, wl: Map<String, Double>): Boolean =
        if (words != null) !words.instrumental && words.confidence >= 0.45 else wl.isNotEmpty()

    private class Cues(f: SoundFeatures) {
        // (8.4.3) how much energy it has ([energy]: bright, loud and busy), not how loud it's mastered
        val e = clamp((MoodRules.energy(f) - 0.15) / 0.7)
        val fast = if (f.bpm <= 0) 0.5 else clamp((pace(f) - 85) / 55)
        val up = clamp(f.major); val down = clamp(-f.major)
        val b = clamp((f.bright - BRIGHT_LO) / (BRIGHT_HI - BRIGHT_LO))
        /** Clearly upbeat (loud, quick, and major or bright): 0 not at all … 1 plainly. */
        val upbeat = clamp((minOf(e, fast) - 0.4) / 0.3) * clamp((maxOf(up, b) - 0.1) / 0.4)
        /** Clearly downbeat (quiet, slow, and minor or dark): 0 … 1. */
        val downbeat = clamp((minOf(1 - e, 1 - fast) - 0.35) / 0.3) * clamp((maxOf(down, 1 - b) - 0.3) / 0.4)
        /** How glad the sound is, -1 … 1. */
        val valence = (0.6 * f.major + 0.5 * (b - 0.5) + 0.4 * (fast - 0.5)).coerceIn(-1.0, 1.0)
        val energy: Double = (0.5 * e + 0.3 * fast + 0.2 * clamp((f.onsets - BUSY_LO) / (BUSY_HI - BUSY_LO))).coerceIn(0.0, 1.0)
    }

    /** A song's moods, worked out: [scores], every mood's fit (0–1); [moods], the ones that fit, best first, each with
     *  its score (the first is its main mood); [confidence], how sure (0–1); [conflict], how much its sound and its words
     *  disagree (0 agree or one of them unknown … 1 plainly opposite); [clues], how many kinds of clue there were. */
    data class Judgement(val scores: Map<String, Double>, val moods: List<Pair<String, Double>>, val confidence: Double,
                         val conflict: Double, val clues: Int,
                         /** (8.4) For each mood, where its points came from ("sound", "words", "tags", "artist", "genre"). */
                         val why: Map<String, Map<String, Double>> = emptyMap(),
                         /** (8.4) The moods Last.fm's tags for the song plainly name (kept whatever the sound check says). */
                         val fromTags: List<String> = emptyList()) {
        val main: String? get() = moods.firstOrNull()?.first
    }

    private val NOTHING = Judgement(emptyMap(), emptyList(), 0.0, 0.0, 0)

    /** A song's moods, best first, each with its score (0–1): every mood that fits (see [judge]); none when nothing
     *  says anything. sound: what its sound says (null: not heard yet); genre: its file's genre ("" none); tags:
     *  Last.fm's tags of the song, and of its artist, each with how much it counts (0–1: Last.fm's count over 100);
     *  lyrics: what its words say ([LyricsReading.points]; empty: none read, or an instrumental). */
    fun decide(sound: SoundFeatures?, genre: String, tags: Map<String, Double> = emptyMap(), artistTags: Map<String, Double> = emptyMap(),
               lyrics: Map<String, Double> = emptyMap()): List<Pair<String, Double>> =
        judge(sound, genre, tags, artistTags, lyrics = lyrics).moods

    /** Works out a song's moods from what's known of it (see [decide] for the clues). Each clue adds points to the moods
     *  it suggests; a mood's points become its score (0–1), and the song is in every mood whose score is at least
     *  [FITS] and [NEAR_TOP] of its top one (at most [MOST]); the top one is its main mood.
     *  words: the words' reading (its points, valence and how sure, for when the sound and the words disagree):
     *  - a clearly upbeat sound with words only a little sad (or dark): the words' sadness doesn't count; strongly sad
     *    words still do (both moods then), at a bit less.
     *  - a clearly slow, quiet, minor sound with words only a little glad: the words' gladness doesn't count, likewise.
     *  - the sound and the words agreeing makes it surer; disagreeing, less sure (see [Judgement.conflict]).
     *  bias: what your fixes in the Tagger taught about this song (see [MoodLearn]), added to its scores; a small nudge
     *  that can't take away a mood its own clues say strongly. */
    fun judge(sound: SoundFeatures?, genre: String, tags: Map<String, Double> = emptyMap(), artistTags: Map<String, Double> = emptyMap(),
              words: LyricsReading? = null, lyrics: Map<String, Double> = words?.points().orEmpty(),
              bias: Map<String, Double> = emptyMap(), soundtrack: Boolean = false): Judgement {
        val score = HashMap<String, Double>()
        // (8.4) Where each mood's points came from, for "Why this mood?": mood -> clue ("tags", "artist", "genre", "sound", "words") -> points
        val why = HashMap<String, HashMap<String, Double>>()
        fun add(clue: String, m: String, p: Double) { score.merge(m, p, Double::plus); why.getOrPut(m) { HashMap() }.merge(clue, p, Double::plus) }
        // (8.4.4) or its artist's Last.fm tags plainly say so (a composer of scores)
        val st = soundtrack || soundtrack(genre, tags) || artistTags.any { (k, w) -> w >= 0.5 && soundtrack(k) }
        var clues = 0
        // Tags: mood words count most; genre names in tags a bit less. (8.4, the owner's) Last.fm's tags help, but they
        // don't decide: a mood gets at most 1.1 from the song's tags, and its artist's tags count for less (they're on
        // every song of theirs, the upbeat ones too).
        val tagPts = HashMap<String, Double>(); val artPts = HashMap<String, Double>()
        for ((t, w) in tags) { fromWords(t, w, tagPts); fromGenre(t, 0.5 * w, tagPts) }
        for ((t, w) in artistTags) { fromWords(t, w, artPts); fromGenre(t, 0.5 * w, artPts) }
        if (tagPts.isNotEmpty() || artPts.isNotEmpty()) clues++
        tagPts.forEach { (m, v) -> add("tags", m, 0.9 * minOf(v, 1.2)) }
        artPts.forEach { (m, v) -> add("artist", m, 0.3 * minOf(v, 1.0)) }
        // The file's genre
        val genrePts = HashMap<String, Double>()
        fromGenre(genre, 1.0, genrePts); fromWords(genre, 0.8, genrePts)   // "Chill", "Sad songs" as a genre
        if (genrePts.isNotEmpty()) clues++
        genrePts.forEach { (m, v) -> add("genre", m, 0.8 * minOf(v, 1.2)) }
        // The sound: only how far each mood stands out from the song's average, so it tips rather than decides.
        val cues = sound?.takeIf { it.loud > -60 }?.let { Cues(it) }
        if (sound != null && cues != null) {
            clues++
            val s = fromSound(sound)
            val avg = s.values.average()
            // With words to go by, the sound counts a bit more for the moods you hear and a bit less for the ones you're told.
            // (8.4: weighed the same with words or without: the sound leads the moods it leads either way)
            s.forEach { (m, v) -> add("sound", m, SOUND_K * soundWeight(m) * (v - avg)) }
        }
        // The words (see [LyricsMood]): each mood by how much they say it, weighed by how much words say about it, unless
        // the sound plainly says otherwise and the words only hint.
        var conflict = 0.0; var agree = 0.0
        if (lyrics.isNotEmpty()) {
            clues++
            for ((m, raw) in fold(lyrics)) {
                if (m !in ALL) continue
                val v = raw.coerceIn(0.0, 1.0)
                // (8.4, the owner's) Happy and Sad still go by the words, but the sound comes first: words against a sound that
                // leans the other way (glad or gloomy, not only plainly upbeat or downbeat) count for less.
                val against = when {
                    cues == null -> 0.0
                    m in GLOOMY -> maxOf(cues.upbeat, clamp((cues.valence - 0.1) / 0.4))
                    m in GLAD -> maxOf(cues.downbeat, clamp((-cues.valence - 0.1) / 0.4))
                    else -> 0.0
                }
                // Against a sound that plainly says otherwise, a hint counts for less, but never for nothing.
                val k = maxOf(LEAST_SAY, if (v >= STRONG_WORDS) 1 - 0.6 * against else 1 - against)
                add("words", m, WORDS_K * wordsWeight(m, cues != null) * v * k)
            }
            // Do the sound and the words agree? By how glad each is (the words' only when they say enough).
            if (cues != null && words != null && !words.instrumental) {
                val sure = clamp(words.confidence / 0.6)
                val gap = kotlin.math.abs(cues.valence - words.valence) + 0.5 * kotlin.math.abs(cues.energy - words.energy)
                conflict = clamp((gap - 0.6) / 0.9) * sure
                agree = clamp((0.6 - gap) / 0.6) * sure
            }
        }
        val raw = score.filterValues { it > 0.08 }
        if (raw.isEmpty()) return NOTHING.copy(clues = clues)   // nothing of its own: a nudge alone gives no mood
        // Each mood's score: its points, saturating (0.7 points: about half; 2: nearly all), then your fixes' nudge.
        val fit = HashMap<String, Double>()
        val foldedBias = fold(bias)
        for (m in ALL) {
            val p = raw[m] ?: 0.0
            val own = if (p > 0) 1 - kotlin.math.exp(-p / SPREAD) else 0.0
            val b = foldedBias[m] ?: 0.0
            // A nudge only moves a mood the song's own clues say something of, and down can't take away what they say strongly.
            val nudge = when { b > 0 && own <= 0.0 -> 0.0; b < 0 && own >= 0.7 -> 0.3 * b; else -> b }
            val s = clamp(own + nudge)
            if (s > 0.01) fit[m] = Math.round(s * 100) / 100.0
        }
        // (8.4, the owner's) A soundtrack is only rarely Sad (otherwise it goes by its sound, as any song).
        if (st) fit["Sad"]?.let { fit["Sad"] = Math.round(it * SOUNDTRACK_SAD * 100) / 100.0 }
        // (8.4.1, the owner's) After the first 8.4 scan nearly every song in Bittersweet, Sad, Focus, Calm and Dreamy was
        // wrong: one clue alone put songs there (the sound's major or minor key, which is no better than a coin toss for
        // happy or sad; a few words of a love song; a mid-tempo song with a steady beat). Now each of them needs two
        // clues that agree, or the song's own Last.fm tags saying it. (Happy, Energetic and Romantic are as they were.)
        val before = fit.toMap()
        val wl = fold(lyrics)
        fun w(m: String) = wl[m] ?: 0.0
        val tagMood = HashMap<String, Double>().also { into -> for ((t, wt) in tags) if (wt >= 0.1) fromWords(t, wt, into) }.let { fold(it) }
        fun tagged(m: String) = (tagMood[m] ?: 0.0) >= TAG_SAYS
        val gm = fold(genrePts)
        val live = sound?.takeIf { cues != null }?.let { liveliness(it) }
        val wordsTop = wl.values.maxOrNull() ?: 0.0
        // (8.4.4, the owner's Don't Forget Where You Came From: Bittersweet and Focus at once) Bittersweet doesn't crowd Focus out
        val feelTop = wl.filterKeys { it != "Energetic" && it != "Calm" && it != "Bittersweet" }.values.maxOrNull() ?: 0.0
        // (8.4.3, the owner's) Calm, Groovy or Energetic: by the sound when it's been heard (see [axis]); otherwise Calm
        // from calm words, tags or a calm genre, as before (Groovy needs the sound, or a groovy tag).
        val axis = sound?.takeIf { cues != null }?.let {
            axis(it, calmTag = tagged("Calm"), livelyTag = tagged("Energetic"), groovyTag = tagged("Groovy"),
                surelyLively = (tagMood["Energetic"] ?: 0.0) >= TAG_SURE * 2)
        }
        val calmOk = axis?.first == "Calm" || (axis == null && (tagged("Calm") || w("Calm") >= 0.4 || (gm["Calm"] ?: 0.0) >= 0.6))
        // Dreamy: a dreamy genre or tags (shoegaze, dream pop, ambient, synthwave…), or dreamy words on a song that isn't lively
        // (8.4.4, the owner's: 30 Lives, Come Around, Bandito, The Night Will Always Win weren't Dreamy; Lazuli, Dreamland,
        // Black Car, Sail to the Moon were) by the words only when Dreamy is their main feeling, not a side one; by tags
        // or genre ("dream pop") only when the words don't plainly say otherwise
        val dreamTop = listOf("Happy", "Sad", "Romantic", "Friendship", "Focus", "Bittersweet").maxOf { w(it) }
        val wordsNotDreamy = sureWordsFor(words, wl) && w("Dreamy") < 0.4
        val dreamyOk = ((tagged("Dreamy") || (gm["Dreamy"] ?: 0.0) >= 0.5) && !wordsNotDreamy) ||
            (w("Dreamy") >= 0.5 && w("Dreamy") >= dreamTop && (live == null || live <= 0.45)) ||
            // (8.4.3, the owner's Beach House) the reading's top mood is Dreamy, on a song that isn't Energetic (Dreamy's
            // haze, its echo and washed-out sound, is something the sound's numbers don't catch yet)
            (w("Dreamy") >= 0.6 && w("Dreamy") >= 0.9 * wordsTop && w("Dreamy") >= dreamTop && axis?.first != "Energetic") ||
            // or a plainly floating sound: soft, no steady beat (a soft ballad has one)
            (sound != null && live != null && live <= 0.3 && sound.beat <= 0.25 && (fromSound(sound)["Dreamy"] ?: 0.0) >= 0.7 &&
                // (8.4.4) unless the words plainly have another main feeling (30 Lives: sad)
                !(sureWordsFor(words, wl) && dreamTop - w("Dreamy") >= 0.15))
        // Sad: sad words on a sound that isn't glad (sad words about pushing through, more Focus than Sad, aren't sad);
        // with no words, a plainly slow, quiet, dark sound; or a sad genre (emo, blues…) on a sound that isn't glad
        val notGlad = cues == null || (cues.valence <= 0.15 && cues.upbeat < 0.4)
        val wordsSad = w("Sad") >= 0.35 && w("Sad") > w("Happy") && w("Sad") > w("Focus")
        val sadOk = tagged("Sad") || (notGlad && wordsSad) ||
            // plainly sad words on a sound that isn't plainly glad
            (wordsSad && w("Sad") >= STRONG_WORDS && (cues == null || (cues.upbeat < 0.5 && cues.valence < 0.35))) ||
            // a plainly slow, quiet, dark sound, its words not plainly glad nor pushing on
            // (8.4.10, the owner's A Thousand Bad Times: not Sad) only on a song that sounds Calm: a dark song that moves isn't sad
            (cues != null && cues.downbeat >= 0.5 && w("Happy") < 0.5 && w("Focus") < 0.5 && (axis == null || axis.first == "Calm")) ||
            ((gm["Sad"] ?: 0.0) >= 0.5 && notGlad && (wl.isEmpty() || w("Sad") >= w("Happy")))
        // Focus: words that plainly push you on (the words' main mood, or nearly) on a song with some drive, never a
        // soundtrack's; or its tags (workout, motivation, study…)
        // (8.4.3, the owner's: "it has to be energetic, confidence boosting and uplifting") only on an Energetic song
        // (8.4.4, the owner's: Rocks, Plot Twist, Gods Don't Pray weren't Focus) the words' Focus plain (0.6 and up), nearly
        // their top feeling (the words' Energetic and Calm aside: the sound decides those), and more than their sadness: a song about breaking down with a line about pushing on isn't Focus
        // (8.4.12, the owner's examples: Glorious, 100 Shots, All That, 1993: nearly all their energetic rap is Focus) an
        // Energetic rap song whose words weren't read: confident, driving, workout music
        val rapFocus = !st && wl.isEmpty() && axis?.first == "Energetic" && artistTags.any { (k, v) -> v >= 0.5 && norm(k) in RAP }
        if (rapFocus) fit["Focus"] = maxOf(fit["Focus"] ?: 0.0, 0.8 * (fit["Energetic"] ?: before["Energetic"] ?: 0.5), FITS_HEARD)
        val focusOk = tagged("Focus") || (!st && w("Focus") >= 0.6 && w("Focus") >= 0.9 * feelTop && w("Focus") > w("Sad") &&
            (axis == null || axis.first == "Energetic" ||
            (axis.first == "Groovy" && (live ?: 0.0) >= 0.5))) ||
            rapFocus
        // Bittersweet: its tags, or the sound and the words plainly opposite (clearly glad music with clearly sad words, or
        // the other way), the words read surely
        val gladSound = sound != null && cues != null && sound.bright >= GLAD_BRIGHT && (live ?: 0.0) >= 0.4
        val sureWords = if (words != null) !words.instrumental && words.confidence >= 0.45 else wl.isNotEmpty()
        val contrast = cues != null && sureWords &&
            // (8.4.2) "sounds glad" is plainly upbeat (loud and quick), not the key, which is no better than a guess
            // (8.4.2, the owner's: Migraine) the same line as Sad's: sad words on a sound that isn't gloomy enough for Sad are
            // Bittersweet, so a song with plainly sad words is always one or the other, never Happy
            // (8.4.3) glad-sounding: upbeat, or bright and not calm (Migraine, Morph, Black Star); no longer glad words
            // on gloomy music, which made the owner's calm, happy songs (The Porch Song) Bittersweet
            ((!notGlad || gladSound) && w("Sad") >= 0.5 && w("Sad") >= 2 * w("Happy"))
        // (8.4.3, the owner's) Sad is never Energetic: sad words on an energetic song are Bittersweet (Next Semester,
        // Self-Serving Human Being); and words that are both sad and hopeful (Hug All Ur Friends), or that the reading
        // itself calls bittersweet, are too.
        val energeticSad = axis?.first == "Energetic" && sureWords && wordsSad && w("Sad") >= 0.5 && w("Sad") >= 1.5 * w("Happy")
        val mixedWords = sureWords && notGlad && !gladSound && w("Sad") >= 0.45 && w("Happy") >= 0.45 && abs(w("Sad") - w("Happy")) <= 0.15
        // (8.4.4, the owner's: better and Banana Bread by Cavetown are Sad) on a calm-sounding song, the words' Bittersweet
        // has to be at least as strong as their sadness or gladness: a quiet sad song with a hopeful line stays Sad
        val wordsBitter = w("Bittersweet") >= BITTER_WORDS &&
            w("Bittersweet") >= (if (axis?.first == "Calm") 1.0 else BITTER_SHARE) * maxOf(w("Happy"), w("Sad"))
        val bitterOk = tagged("Bittersweet") || contrast || energeticSad || mixedWords || wordsBitter
        if (axis?.first == "Energetic") fit.remove("Sad")
        if (!calmOk) fit.remove("Calm")
        // (8.4.3) the one of Calm, Groovy and Energetic the sound says, and not the other two
        if (axis != null) {
            for (m in AXIS) if (m != axis.first) fit.remove(m)
            // a lower score than the song's feeling (Happy, Sad…), which comes first when it has one; Energetic keeps the
            // score its tags and sound gave it
            val v = Math.round((0.4 + 0.2 * axis.second) * 100) / 100.0
            fit[axis.first] = maxOf(v, if (axis.first == "Energetic") before["Energetic"] ?: 0.0 else 0.0).coerceAtMost(1.0)
            why.getOrPut(axis.first) { HashMap() }.merge("sound", fit[axis.first]!!, Double::plus)
        } else fit.remove("Groovy").also { if (tagged("Groovy")) fit["Groovy"] = 0.6 }
        if (!dreamyOk) fit.remove("Dreamy")
        // (8.4.25, the owner's) Friendship: words plainly about friends (or the song's tags), as much as or more than about
        // love; then it's not Romantic (a love word or two in a song about a brother isn't a love song). Otherwise none.
        val friendOk = tagged(FRIENDSHIP) || (w(FRIENDSHIP) >= FRIEND_WORDS && w(FRIENDSHIP) >= FRIEND_OVER_LOVE * w("Romantic"))
        if (friendOk) {
            if (w(FRIENDSHIP) >= w("Romantic") || tagged(FRIENDSHIP) && !tagged("Romantic")) {
                fit[FRIENDSHIP] = Math.round(maxOf(fit[FRIENDSHIP] ?: 0.0, before["Romantic"] ?: 0.0, 0.3 + 0.6 * w(FRIENDSHIP)).coerceAtMost(1.0) * 100) / 100.0
                fit.remove("Romantic")
            }
        } else fit.remove(FRIENDSHIP)
        if (!sadOk) fit.remove("Sad")
        if (!focusOk) fit.remove("Focus")
        if (bitterOk) {
            val hi = maxOf(before["Happy"] ?: 0.0, before["Sad"] ?: 0.0)
            fit.remove("Happy"); fit.remove("Sad")
            fit["Bittersweet"] = Math.round(maxOf(before["Bittersweet"] ?: 0.0, tagMood["Bittersweet"]?.coerceAtMost(1.0) ?: 0.0,
                clamp(0.4 + 0.5 * hi)) * 100) / 100.0
            why.getOrPut("Bittersweet") { HashMap() }.merge("words", 0.0, Double::plus)
        } else fit.remove("Bittersweet")
        // (8.4.4, the owner's) A soundtrack is only ever one of the six main moods (Happy, Sad, Bittersweet, Calm, Groovy,
        // Energetic), never Focus, Dreamy or Romantic, whatever its words or tags say
        if (st) {
            fit.keys.retainAll(SOUNDTRACK_MOODS)
            if (fit.isEmpty()) before.filterKeys { it in AXIS && it != "Groovy" }.maxByOrNull { it.value }?.let { fit[it.key] = it.value }
            if (fit.isEmpty()) fit["Calm"] = 0.4
        }
        // However unsure, never no mood at all: the best guess stands
        if (fit.isEmpty()) before.maxByOrNull { it.value }?.let { fit[it.key] = it.value }
        if (fit.isEmpty()) return NOTHING.copy(clues = clues)
        val ranked = fit.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { ALL.indexOf(it.key) })
        val top = ranked[0].value
        // However unsure, the best guess stands (you fix the odd one as you hear it), never no mood at all.
        // (8.4, the owner's rules) The moods it is most, best first, each one left out that can't go with one before it:
        // a sad song isn't happy, a calm one isn't energetic (whichever it is more stands).
        val fits = if (sound != null) FITS_HEARD else FITS; val near = if (sound != null) NEAR_TOP_HEARD else NEAR_TOP
        val moods = ArrayList<Pair<String, Double>>()
        moods += ranked[0].key to top
        for (e in ranked.drop(1)) {
            if (moods.size == MOST || e.value < fits || e.value < near * top) break
            if (moods.any { apart(it.first, e.key) }) continue
            moods += e.key to e.value
        }
        // (8.4.3, the owner's) A song that's been heard is always one of Calm, Groovy and Energetic (in place of its
        // weakest other mood when it already has four). (Until 8.4.3 a plainly sad song was Sad alone; now Sad goes
        // with Calm, Groovy, Dreamy and Romantic, as the owner's sad songs do.)
        if (axis != null && moods.none { it.first == axis.first }) {
            moods.removeAll { apart(it.first, axis.first) }
            if (moods.size >= MOST) moods.removeAt(moods.size - 1)
            val v = fit[axis.first] ?: 0.5
            val at = moods.indexOfFirst { it.second < v }.let { if (it < 0) moods.size else it }
            moods.add(at, axis.first to v)
        }
        // (8.4, the owner's) Last.fm's tags for the song are right: a mood they plainly name (a mood word used by a quarter
        // of its taggers or more) is one of its moods, past the four too, unless it can't go with one it has (Happy, Sad
        // and Bittersweet never together; nor Calm and Energetic). The artist's tags don't (they aren't about this song).
        val tagSays = HashMap<String, Double>()
        for ((t, w) in tags) if (w >= TAG_SURE) fromWords(t, w, tagSays)
        val fromTags = ArrayList<String>()
        for ((m, v) in fold(tagSays).entries.sortedByDescending { it.value }) {
            if (m !in ALL || v < TAG_SURE || moods.size >= MOST_TAGGED || (st && m !in SOUNDTRACK_MOODS) || (m == "Dreamy" && !dreamyOk)) continue
            if (moods.any { it.first == m }) { fromTags += m; continue }
            if (moods.any { apart(it.first, m) }) continue
            moods += m to (fit[m] ?: v.coerceAtMost(1.0)); fromTags += m
        }
        val second = ranked.getOrNull(1)?.value ?: 0.0
        val lead = (top - second) / top
        val sure = clamp(0.2 + 0.12 * clues + 0.2 * lead + 0.25 * top + 0.15 * agree - 0.3 * conflict)
        // Why: each clue's share of a mood's points (Bittersweet's are Happy's and Sad's together)
        val whyOut = LinkedHashMap<String, Map<String, Double>>()
        for (m in fit.keys) {
            val parts = HashMap<String, Double>()
            for (src in if (m == "Bittersweet") listOf("Happy", "Sad", "Bittersweet") else listOf(m)) why[src]?.forEach { (c, p) -> parts.merge(c, p, Double::plus) }
            whyOut[m] = parts.mapValues { Math.round(it.value * 100) / 100.0 }
        }
        return Judgement(fit, moods, Math.round(sure * 100) / 100.0, Math.round(conflict * 100) / 100.0, clues, whyOut, fromTags)
    }
}
