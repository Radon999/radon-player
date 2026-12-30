package org.omarchy.music

import java.io.DataInputStream
import java.util.zip.GZIPInputStream
import kotlin.math.exp

/** The new mood scan (the owner's, 30 Dec 2026): what a song's moods are, learnt from the owner's own mood examples (the
 *  complete ones, over 1,200 songs) instead of worked out by rules: from the whole song's sound ([SoundFeatures] and
 *  [SongEar]'s numbers), its words' reading, its genre and its artist's Last.fm tags. For each mood, many small yes/no
 *  questions (decision trees) say how likely the owner would give it; [judge] turns that into a song's moods, and how
 *  sure they are. Taught by android/tools/moodmodel (docs/rebuild/MOOD_EXAMPLES.md); the trees are in mood-model.bin.
 *  Songs heard before the new numbers were measured, and songs whose words weren't read, go by [MoodRules] as before. */
object MoodModel {
    /** The words looked for in the artist's tags and the genre. */
    private val GENRES = listOf("rock", "metal", "punk", "hip", "rap", "trap", "electronic", "house", "edm", "dance", "pop", "indie",
        "folk", "acoustic", "country", "r&b", "rnb", "soul", "alternative", "dream", "ambient", "shoegaze", "chill", "emo", "singer",
        "soundtrack", "jazz", "classical", "synth", "lo-fi", "experimental", "psychedelic", "new wave", "party", "sad", "mellow",
        "love", "female", "ballad", "funk", "disco", "reggae", "beats", "drill", "instrumental")
    /** The words looked for in the themes of a song's words. */
    private val THEMES = listOf("friend", "loyal", "brother", "love", "heart", "party", "hope", "resil", "pain", "lone", "nostalg",
        "memory", "self", "confid", "death", "desire", "freedom", "regret")

    /** Everything the model goes by, in the order it was taught; null: the song's new numbers aren't known (not heard
     *  since there were any). artistTags: Last.fm's counts, 0–100. Never change the order or a number without teaching it
     *  again. */
    fun inputs(sound: SoundFeatures?, words: LyricsReading?, genre: String, artistTags: Map<String, Int>, seconds: Double): FloatArray? {
        val f = sound ?: return null
        val ear = EarCode.read(f.ear) ?: return null
        val o = ArrayList<Double>(300)
        val bpm = if (f.bpm >= 150 && f.onsets < 4.7) f.bpm / 2 else f.bpm
        val loud = if (f.most != 0.0) f.most else f.loud
        o += loud; o += f.loud; o += f.range; o += bpm; o += f.bpm; o += f.beat; o += f.bright; o += f.onsets; o += f.major; o += f.vary
        o += f.sections.toDouble(); o += f.calm; o += f.lively; o += f.build; o += seconds
        o += f.sections / maxOf(1.0, seconds / 60); o += f.onsets * 60 / maxOf(50.0, if (bpm > 0) bpm else 100.0)
        o += f.beat * f.onsets; o += (loud + 14) * f.bright / 1000
        for (v in ear) o += v
        val w = words?.scores.orEmpty(); fun s(m: String) = w[m] ?: 0.0
        for (m in MoodRules.ALL) o += s(m)
        o += words?.valence ?: 0.0; o += words?.energy ?: 0.5; o += words?.confidence ?: 0.0; o += if (words?.instrumental == true) 1.0 else 0.0
        val at = artistTags.map { it.key.lowercase() to it.value.toDouble() }; val g = genre.lowercase()
        for (x in GENRES) o += at.maxOfOrNull { (k, v) -> if (x in k) v else 0.0 } ?: 0.0
        for (x in GENRES) o += if (x in g) 100.0 else 0.0
        val th = words?.themes.orEmpty().map { it.lowercase() }
        for (x in THEMES) o += th.count { x in it }.toDouble()
        o += s("Romantic") - s("Friendship"); o += s("Sad") - s("Happy"); o += minOf(s("Sad"), s("Happy"))
        return FloatArray(o.size) { o[it].toFloat() }
    }

    /** Trees written one after another: for each point of one, which input it asks about ([LEAF]: none, it's an answer), the
     *  line (or the answer), and how far on its "no" side starts (its "yes" side follows straight after). */
    private class Trees(val starts: IntArray, val asks: ShortArray, val line: FloatArray, val no: ShortArray) {
        fun sum(x: FloatArray): Double {
            var s = 0.0
            for (st in starts) {
                var i = st
                while (true) { val a = asks[i].toInt(); if (a == LEAF) { s += line[i]; break }; i += if (x[a] <= line[i]) 1 else no[i].toInt() }
            }
            return s
        }
    }
    private const val LEAF = -1
    /** One mood's: [boosted] (their sum is odds), [many] (their average is a likelihood), and [cut], from which it's given. */
    private class Head(val cut: Float, val boosted: Trees, val many: Trees) {
        fun of(x: FloatArray): Double = (1 / (1 + exp(-boosted.sum(x))) + many.sum(x) / many.starts.size) / 2
    }

    private val heads: Map<String, Head> by lazy { runCatching { read() }.getOrDefault(emptyMap()) }
    /** Whether the model is there (it always is; without it the older rules go on). */
    val ready: Boolean get() = heads.size == MoodRules.ALL.size + MoodRules.AXIS.size
    private const val NO_WORDS = " no words"

    private fun read(): Map<String, Head> = DataInputStream(GZIPInputStream(MoodModel::class.java.getResourceAsStream("/mood-model.bin")!!).buffered(1 shl 16)).use { d ->
        ByteArray(4).also { d.readFully(it) }; check(d.readUnsignedShort() == 1); inputCount = d.readUnsignedShort()
        List(d.readUnsignedShort()) {
            val name = String(ByteArray(d.readUnsignedShort()).also { d.readFully(it) })
            val cut = d.readFloat(); name to Head(cut, trees(d), trees(d))
        }.toMap()
    }
    private var inputCount = 0
    private fun trees(d: DataInputStream): Trees {
        val n = d.readUnsignedShort(); val starts = IntArray(n)
        var asks = ShortArray(1 shl 14); var line = FloatArray(1 shl 14); var no = ShortArray(1 shl 14); var at = 0
        for (t in 0 until n) { starts[t] = at
            repeat(d.readUnsignedShort()) {
                if (at == asks.size) { asks = asks.copyOf(at * 2); line = line.copyOf(at * 2); no = no.copyOf(at * 2) }
                asks[at] = d.readShort(); line[at] = d.readFloat(); if (asks[at].toInt() != LEAF) no[at] = d.readShort()
                at++
            }
        }
        return Trees(starts, asks.copyOf(at), line.copyOf(at), no.copyOf(at))
    }

    /** Which of [inputs] are the words' (blanked for the ones taught without them). */
    private fun wordless(x: FloatArray): FloatArray = x.copyOf().also { for (i in WORDS_AT) it[i] = 0f; for (i in THEMES_AT) it[i] = 0f }
    private val WORDS_AT = 157 until 171
    private val THEMES_AT = 261 until 282

    /** How likely the owner would give each mood (0–1), by the model alone; Calm, Groovy and Energetic also as heard
     *  without the words ("Calm no words"…). Empty: it can't say (the model or the song's new numbers missing). */
    fun likely(x: FloatArray): Map<String, Double> {
        if (!ready || x.size != inputCount) return emptyMap()
        val z = wordless(x)
        return heads.mapValues { (k, h) -> h.of(if (k.endsWith(NO_WORDS)) z else x) }
    }

    /** The feelings a song has at most one of. */
    private val FEELING = listOf("Happy", "Bittersweet", "Sad")
    /** Decided by themselves (Friendship by its words, as [MoodRules] has it: that was right more often than the model). */
    private val ALONE = listOf("Dreamy", "Focus", "Romantic")
    /** Songs this unsure or more (how many of its moods are likely wrong, all told) are for Check these: about the least
     *  sure third of a collection. */
    const val UNSURE = 1.44
    /** How much of a nudge from your own fixes ([MoodLearn]) counts here: tried on the owner's songs, all of it made the
     *  moods worse and half of it about as good; for Calm, Groovy and Energetic none. */
    private const val NUDGE = 0.5

    private fun odds(p: Double) = kotlin.math.ln((p + 0.01) / (1.01 - p))

    /** A song's moods by the model, from the same clues as [MoodRules.judge] and in the same shape; by [MoodRules] itself
     *  for a song not heard since there were the new numbers, and for a soundtrack. The words count as the AI read them;
     *  a song without an AI reading (none, an instrumental, this device's own reader) has only its Calm, Groovy or
     *  Energetic from the model (it hears those as well without words), its other moods from the rules.
     *  artistTags: 0–1, as for [MoodRules.judge]. */
    fun judge(sound: SoundFeatures?, genre: String, tags: Map<String, Double>, artistTags: Map<String, Double>, words: LyricsReading?,
              bias: Map<String, Double> = emptyMap(), soundtrack: Boolean = false, seconds: Double = 0.0): MoodRules.Judgement {
        val base = MoodRules.judge(sound, genre, tags, artistTags, words = words, bias = bias, soundtrack = soundtrack)
        if (sound == null || sound.ear.isEmpty() || soundtrack || MoodRules.soundtrack(genre, tags)) return base
        val x = inputs(sound, words, genre, artistTags.mapValues { Math.round(it.value * 100).toInt() }, seconds) ?: return base
        val p = likely(x); if (p.isEmpty()) return base
        val read = words != null && words.by == "ai" && !words.instrumental
        val nudge = MoodRules.fold(bias)
        fun of(m: String) = (p[m]!! + NUDGE * (nudge[m] ?: 0.0)).coerceIn(0.0, 1.0)
        fun cut(m: String) = heads.getValue(m).cut.toDouble()
        fun over(m: String) = odds(of(m)) - odds(cut(m))
        fun round(v: Double) = Math.round(v * 100) / 100.0
        // One of Calm, Groovy and Energetic, always: the likeliest, with the words and without
        val ax = MoodRules.AXIS.associateWith { m -> if (read) (p[m]!! + p[m + NO_WORDS]!!) / 2 else p[m + NO_WORDS]!! }.entries.sortedByDescending { it.value }
        val axis = ax[0].key; val axisScore = round(0.4 + (if (axis == "Energetic") 0.5 else 0.2) * ax[0].value)
        val close = if (ax[0].value - ax[1].value < 0.2) "if it is ${ax[0].key} or ${ax[1].key}" else ""
        if (!read) {
            val rest = base.moods.filter { it.first !in MoodRules.AXIS && !MoodRules.apart(it.first, axis) }
            val moods = (rest.take(MoodRules.MOST - 1) + (axis to axisScore)).sortedByDescending { it.second }
            return base.copy(moods = moods, scores = base.scores - MoodRules.AXIS.toSet() + (axis to axisScore), byModel = true,
                why = base.why - MoodRules.AXIS.toSet() + (axis to mapOf(LEARNT to ax[0].value)),
                unsure = if (close.isEmpty() && base.confidence >= 0.5) "" else "not sure " + close.ifEmpty { "about its other moods: its words weren't read by the AI" },
                confidence = minOf(base.confidence, 0.5 + 0.5 * (ax[0].value - ax[1].value)))
        }
        val given = ArrayList<String>()
        FEELING.filter { over(it) >= 0 && !MoodRules.apart(it, axis) }.maxByOrNull { over(it) }?.let { given += it }
        given += ALONE.filter { over(it) >= 0 }
        // (the ones the song's own Last.fm tags plainly name stay, as they always have)
        given += base.fromTags.filter { m -> m in ALONE && m !in given }
        if (base.moods.any { it.first == MoodRules.FRIENDSHIP }) { given -= "Romantic"; given += MoodRules.FRIENDSHIP }
        fun score(m: String): Double = when {
            m == axis -> axisScore
            m == MoodRules.FRIENDSHIP -> base.scores[m] ?: 0.5
            else -> { val c = cut(m); val v = of(m); round(if (v >= c) 0.5 + 0.5 * (v - c) / (1 - c) else 0.5 * v / c) }
        }
        val moods = (given.sortedByDescending { score(it) }.take(MoodRules.MOST - 1).map { it to score(it) } + (axis to axisScore)).sortedByDescending { it.second }
        // How many of its moods are likely wrong, all told: what's given and may not fit, what isn't and may
        val had = given.toSet()
        var wrong = 1 - ax[0].value
        for (m in FEELING + ALONE + MoodRules.FRIENDSHIP) wrong += if (m in had) 1 - p[m]!! else p[m]!!
        val doubts = (FEELING + ALONE).map { it to kotlin.math.abs(over(it)) }.filter { it.second < 0.7 }.sortedBy { it.second }.take(2).map { it.first }
        val said = listOfNotNull(close.ifEmpty { null }, doubts.takeIf { it.isNotEmpty() }?.joinToString(" or ", "whether it is "))
        return base.copy(moods = moods, scores = MoodRules.ALL.filter { it !in MoodRules.AXIS && it != MoodRules.FRIENDSHIP || it in had || it == axis }.associateWith { score(it) },
            confidence = round((1 - wrong / 4).coerceIn(0.05, 1.0)), conflict = 0.0, byModel = true,
            why = moods.associate { (m, _) -> m to (if (m == MoodRules.FRIENDSHIP) base.why[m].orEmpty() else mapOf(LEARNT to (if (m == axis) ax[0].value else p[m]!!))) },
            unsure = if (wrong < UNSURE) "" else "not sure " + said.joinToString(", or ").ifEmpty { "about its moods" })
    }
    /** The clue "Why this mood?" shows for a mood the model gave ([MoodWhyRules]). */
    const val LEARNT = "learnt"
}
