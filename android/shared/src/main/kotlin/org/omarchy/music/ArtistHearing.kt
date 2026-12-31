package org.omarchy.music

/** (9.2.6, the owner's: "I kept asking it for 10 songs by Hoax… it couldn't find an artist named Hopes… even though it
 *  misheard me, it should understand what artist I'm talking about") An artist asked for by voice, among all of yours, by
 *  how the names are said: each made into its sounds, and compared sound for sound, where sounds easily taken for one
 *  another (p and k, m and n, two vowels) count as nearly the same. [SoundAlike] goes by letters, which is right for a few
 *  names already narrowed down but too loose for a whole library ("Hopes" has more of Hozier's letters than of Hoax's). */
object ArtistHearing {
    /** One of your artists. plays: how much you play them (any measure: only compared). */
    data class Artist(val name: String, val plays: Int = 0)

    private const val VOWELS = "aeiouy"
    private val PAIRS = listOf("ph" to "f", "ck" to "k", "sh" to "S", "ch" to "C", "th" to "T", "wh" to "w", "qu" to "kw", "wr" to "r", "dg" to "j")

    /** A word's sounds, one letter each: vowels A (as in cat), E (bed, see), I (hit, high), O (hope), U (cup, food). */
    private fun wordSounds(word: String): String {
        var w = word.lowercase().filter { it in 'a'..'z' }
        if (w.isEmpty()) return ""
        if (w.startsWith("kn") || w.startsWith("gn")) w = w.drop(1)
        w = w.replace("igh", "i").replace(Regex("(?<=.)gh(?=t|$)"), "")
        for ((a, b) in PAIRS) w = w.replace(a, b)
        w = w.replace(Regex("([a-zSCT])\\1+")) { m -> if (m.value[0] in "eo") m.value.take(2) else m.value.take(1) }
        if (w.length > 2) w = w.replace(Regex("(?<=[^$VOWELS])es$"), "s")                                 // hopes: hops
        if (w.length > 2 && w.last() == 'e' && w[w.length - 2] !in VOWELS) w = w.dropLast(1)              // hope: hop
        val out = StringBuilder()
        var i = 0
        while (i < w.length) {
            val c = w[i]
            val next = w.getOrNull(i + 1)
            when (c) {
                'x' -> out.append(if (i == 0) "z" else "ks")
                'c' -> out.append(if (next != null && next in "eiy") 's' else 'k')
                'q' -> out.append('k')
                'y' -> out.append(if (i == 0 && next != null && next in VOWELS) 'Y' else 'I')
                'a', 'e', 'i', 'o', 'u' -> {
                    var j = i
                    while (j < w.length && w[j] in "aeiou") j++
                    out.append(when (w.substring(i, j)) { "oa", "o", "oe" -> 'O'; "oo", "u", "ou", "ew", "ue" -> 'U'; "a", "ai", "au" -> 'A'
                        "e", "ee", "ea" -> 'E'; "i", "ie", "ei" -> 'I'; else -> c.uppercaseChar() })
                    i = j - 1
                }
                else -> out.append(c)
            }
            i++
        }
        return out.toString()
    }

    /** A name's sounds, its words run together, as the listener cuts them where it likes ("radio head"). */
    fun sounds(name: String): String = SpokenNumbers.key(name).split(' ').filter { it.isNotBlank() && it != "the" }
        .joinToString("") { w -> if (w.all { it.isDigit() }) w else wordSounds(w) }.replace(Regex("([a-zA-Z])\\1+"), "$1")

    private val NEAR = listOf("pkt", "bdg", "pb", "td", "kg", "sz", "sS", "SC", "Cj", "zj", "fv", "fT", "vT", "mn", "lr", "wv", "fs", "Ts", "fp", "vb")
    private fun vowel(c: Char) = c in "AEIOU"
    /** What it costs to take one sound for another, 0 (the same) to 1. */
    private fun swap(a: Char, b: Char): Double = when {
        a == b -> 0.0
        vowel(a) && vowel(b) -> 0.35
        NEAR.any { a in it && b in it } -> 0.4
        else -> 1.0
    }
    /** What it costs that a sound is missing: hardly anything for an h, less for a vowel. */
    private fun gone(c: Char): Double = if (c == 'h') 0.4 else if (vowel(c)) 0.6 else 0.9

    /** How alike two names sound, 0 to 1. */
    fun alike(a: String, b: String): Double = alikeSounds(sounds(a), sounds(b))
    private fun alikeSounds(x: String, y: String): Double {
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val d = DoubleArray(y.length + 1)
        for (j in 1..y.length) d[j] = d[j - 1] + gone(y[j - 1])
        for (i in 1..x.length) {
            var prev = d[0]; d[0] += gone(x[i - 1])
            for (j in 1..y.length) {
                val t = d[j]
                d[j] = minOf(d[j] + gone(x[i - 1]), d[j - 1] + gone(y[j - 1]), prev + swap(x[i - 1], y[j - 1]))
                prev = t
            }
        }
        return (1.0 - d[y.length] / maxOf(x.length, y.length)).coerceAtLeast(0.0)
    }

    /** Names this alike are taken for one another. */
    const val ENOUGH = 0.78
    /** Of names about as alike as the best one, the one you play most. */
    private const val AS_GOOD = 0.06

    /** Whether what was said names one of your artists as it is: the name, or whole words of it ("imagine" of Imagine
     *  Dragons). */
    fun isOne(said: String, artists: List<Artist>): Boolean {
        val s = " " + SpokenNumbers.key(said) + " "
        return s.isNotBlank() && artists.any { (" " + SpokenNumbers.key(it.name) + " ").contains(s) }
    }

    /** Which of your artists was meant by a name that isn't one of theirs; null: none sounds enough like it. */
    fun meant(said: String, artists: List<Artist>): Artist? {
        val x = sounds(said)
        if (x.length < 2 || isOne(said, artists)) return null
        val first = { y: String -> y.isNotEmpty() && (swap(x[0], y[0]) < 0.5 || x[0] == 'h' && x.getOrNull(1) == y[0] || y[0] == 'h' && y.getOrNull(1) == x[0]) &&
            // (a famous name heard right isn't taken for another that begins otherwise: Drake for Brake)
            (vowel(x[0]) || vowel(y[0]) || x[0] == y[0] || x[0] == 'h' || y[0] == 'h') }
        val near = artists.mapNotNull { a -> val y = sounds(a.name); if (first(y)) (a to alikeSounds(x, y)).takeIf { it.second >= ENOUGH } else null }
        val top = near.maxOfOrNull { it.second } ?: return null
        return near.filter { it.second >= top - AS_GOOD }.maxWith(compareBy<Pair<Artist, Double>>({ it.first.plays }, { it.second })).first
    }

    /** The name in what's asked for: "songs by Hoax", "from Hoax" and "Hoax" are Hoax. */
    fun asked(words: String): String = DjCommandRules.askedName(words.trim().replace(Regex("^(?:songs|music|tracks|stuff) (?:by|from|of) ", RegexOption.IGNORE_CASE), ""))

    /** The artist a command names, null: it names none. */
    fun of(c: VoiceCommandRules.Cmd): String? = when (c.kind) {
        "ask" -> asked(c.a).takeIf { c.b != "title" }
        "play_song", "add_next", "add_end", "album" -> c.b.takeIf { it.isNotBlank() }
        "set" -> c.a.takeIf { Regex("^(?:mostplayedby|loopsby|topby):").containsMatchIn(it) }?.substringAfterLast(':')
        else -> null
    }

    /** Which of the ways the listener wrote down what it heard (its best guess first) to go by: the first, unless that
     *  names an artist who isn't yours and another names one who is. */
    fun pick(ways: List<String>, artists: List<Artist>): String? {
        val first = ways.firstOrNull { it.isNotBlank() } ?: return null
        fun yours(w: String): Boolean? = of(VoiceCommandRules.parse(MultiQueueRules.keepListening(w).first))?.let { isOne(it, artists) }
        if (artists.isEmpty() || yours(first) != false) return first
        return ways.firstOrNull { it.isNotBlank() && yours(it) == true } ?: first
    }
}
