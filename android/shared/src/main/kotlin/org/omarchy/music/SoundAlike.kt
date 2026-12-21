package org.omarchy.music

/** (8.4.34, the owner's: "play Drew by Hoax… it is struggling to find it") Speech recognition writes a name the way it
 *  sounds, not always the way it's spelled ("Hooks" for Hoax, "Radio Head" for Radiohead). Names are matched by sound
 *  too: each word's sound code (a Soundex), or near enough letter for letter. */
object SoundAlike {
    private const val CODES = "01230120022455012623010202"   // a..z

    /** A word's sound: its first letter and the next three consonant sounds ("hoax", "hooks": h200). */
    fun code(word: String): String {
        val w = word.lowercase().filter { it in 'a'..'z' }
        if (w.isEmpty()) return word.lowercase()   // digits and the like: as they are
        val out = StringBuilder().append(w[0])
        var last = CODES[w[0] - 'a']
        for (c in w.drop(1)) {
            val d = CODES[c - 'a']
            if (d != '0' && d != last) out.append(d)
            if (c != 'h' && c != 'w') last = d
            if (out.length == 4) break
        }
        while (out.length < 4) out.append('0')
        return out.toString()
    }

    private fun words(s: String) = SpokenNumbers.key(s).split(' ').filter { it.isNotBlank() && it != "the" }

    /** A name's sound: its words run together ("radio head" and "radiohead" sound alike). */
    fun key(name: String): String = code(words(name).joinToString(""))

    /** How alike two names are letter for letter, 0 to 1 (spaces and case set aside). */
    fun similar(a: String, b: String): Double {
        val x = words(a).joinToString(""); val y = words(b).joinToString("")
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val d = IntArray(y.length + 1) { it }
        for (i in 1..x.length) {
            var prev = d[0]; d[0] = i
            for (j in 1..y.length) {
                val t = d[j]
                d[j] = minOf(d[j] + 1, d[j - 1] + 1, prev + if (x[i - 1] == y[j - 1]) 0 else 1)
                prev = t
            }
        }
        return 1.0 - d[y.length].toDouble() / maxOf(x.length, y.length)
    }

    /** Whether a name heard could be this one: the same, the same sound, or near enough letter for letter. */
    fun close(said: String, name: String): Boolean = score(said, name) >= 0.7

    private fun score(said: String, name: String): Double {
        val s = similar(said, name)
        if (s == 1.0) return 1.0
        val sameSound = key(said) == key(name) && words(said).size == words(name).size
        return if (sameSound) maxOf(s, 0.85) else s
    }

    /** Which of names the name heard means: the best match of at least 0.7, or null. */
    fun best(said: String, names: List<String>): Int? {
        if (said.isBlank()) return null
        return names.indices.map { it to score(said, names[it]) }.filter { it.second >= 0.7 }.maxByOrNull { it.second }?.first
    }

    /** (8.4.36, the owner's: "play 5 by Hopes"… "it said that Hopes didn't exist") How alike two names are, more
     *  loosely: letter for letter, their sound codes, and their consonants alone ("hopes" and "hoax": h, a sound or two
     *  apart). Only for choosing among a few names already narrowed down, such as the artists who have a song of the
     *  title you said. */
    fun loose(said: String, name: String): Double {
        val a = words(said).joinToString(""); val b = words(name).joinToString("")
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val sk = { w: String -> w.replace("ph", "f").replace("x", "ks").replace("ck", "k").replace(Regex("[aeiouyhw]"), "")
            .replace(Regex("(.)\\1+"), "$1") }
        val letters = similar(said, name)
        val sound = similar(code(a), code(b))
        val bones = similar(sk(a).ifEmpty { a }, sk(b).ifEmpty { b })
        val first = if (a[0] == b[0]) 0.15 else 0.0
        return minOf(1.0, maxOf(letters, sound * 0.8, bones * 0.8) + first)
    }

    /** Which of a few names (already narrowed down) the name heard most likely means: the loosest match of at least
     *  min, clearly ahead of the next one; or null. */
    fun bestLoose(said: String, names: List<String>, min: Double = 0.45): Int? {
        if (said.isBlank() || names.isEmpty()) return null
        val scored = names.indices.map { it to loose(said, names[it]) }.sortedByDescending { it.second }
        val top = scored[0]
        if (top.second < min) return null
        if (scored.size > 1 && top.second - scored[1].second < 0.1) return null
        return top.first
    }
}
