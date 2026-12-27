package org.omarchy.music

/** Censored words in a title. One copy of a song is named "Just Don't Give a F**k" and another "Just Don't Give A
 *  Fuck": the same song, but as names they differ, so the app took your copy for a song you didn't have (it streamed
 *  instead of playing your file, and offered to download it again). When titles are compared, a censored word is read
 *  as the word it stands for: its letters that are there have to fit, the stars (or any other signs, or a gap) stand
 *  for the ones left out. Only the words that get censored are looked for, so an ordinary title with signs in it
 *  ("P!nk", "t-shirt", "N.P.D") is left as it is. Only for comparing: a title is always shown as it is written. */
object Censored {
    /** The words that get censored, the likeliest first (where two fit, "s**t", the first is taken). */
    private val WORDS = listOf("fuck", "shit", "bitch", "nigga", "fucking", "fuckin", "motherfucker", "motherfucking", "motherfuckin",
        "fucked", "fucker", "fucks", "bitches", "niggas", "bullshit", "shitty", "ass", "asshole", "dick", "pussy", "cock", "cunt",
        "damn", "goddamn", "hoe", "hoes", "whore", "slut", "bastard", "piss", "pissed", "dickhead", "hell", "crap", "sex", "sexy")

    // A word with signs standing in for letters: letters, then signs (and more letters) one or more times
    private const val SIGNS = "*#@\$!_•·✱∗×✕✖\\-"
    private val CANDIDATE = Regex("(?<![a-z0-9])[a-z]+(?:[$SIGNS]+[a-z]*)+(?![a-z0-9])")
    // Letters left out with a gap instead of signs ("f  k", just blanks where the letters were): two or three blanks
    // between a word's first and last letters. Any kind of blank: plain spaces, and the no-break and other-width
    // spaces a tagger can leave (which look the same).
    private const val BLANK = "[ \\t\u00A0\u2000-\u200B\u202F\u205F\u3000]"
    private val GAP = Regex("(?<![a-z0-9])([a-z]{1,2})$BLANK{2,3}([a-z]{1,3})(?![a-z0-9])")
    private val QUICK = Regex("[a-z][$SIGNS]|[a-z]$BLANK{2,3}[a-z]")

    /** text (lowercase) with each censored word written out. */
    fun plain(text: String): String {
        if (!QUICK.containsMatchIn(text)) return text
        var t = GAP.replace(text) { m ->
            val joined = m.groupValues[1] + "*".repeat(2) + m.groupValues[2]
            word(joined) ?: m.value
        }
        t = CANDIDATE.replace(t) { m ->
            val c = m.value
            // Signs after the word are just what follows it ("sh*t!" is "shit!", not a longer word): when the word has
            // signs inside it, it is read without the ones at its end, and those are put back. Only a word whose signs
            // are all at its end ("a**", "f***") is read with them.
            val core = c.trimEnd { !it.isLetter() }
            if (core.any { !it.isLetter() }) word(core)?.let { it + c.substring(core.length) } ?: word(c) ?: c
            else word(c) ?: c
        }
        return t
    }

    /** The word a censored one stands for, or null (not one of the words that get censored). */
    fun word(censored: String): String? {
        if (censored.none { !it.isLetter() }) return null
        return WORDS.firstOrNull { fits(censored, 0, it, 0) }
    }

    /** (9.1.3, the owner's: Last Dinosaurs' "Take Your Time", on Wellness, and "Take Your Txme", its other recording on
     *  WELLNXSS, were taken for one song) Whether two names (cleaned: [cleanTitle]) are the same but for vowels written as
     *  an x in one of them: how a new version of an album names its songs, so they are two songs, however alike the
     *  names look. A swear word written so ("fxck") is only censored: the same song. */
    fun otherByX(a: String, b: String): Boolean {
        if (a.length != b.length || a == b) return false
        val x = a.split(' '); val y = b.split(' ')
        if (x.size != y.size) return false
        fun xed(c: String, w: String) = c.length == w.length && w !in WORDS && c.indices.all { c[it] == w[it] || (c[it] == 'x' && w[it] in "aeiouy") }
        val apart = x.zip(y).filter { it.first != it.second }
        return apart.isNotEmpty() && (apart.all { xed(it.first, it.second) } || apart.all { xed(it.second, it.first) })
    }

    /** Whether the censored word c (from i on) can be the word w (from j on): a letter is itself; a run of signs is
     *  one letter or more, up to one more than there are signs ("f*ck", "f**k", "f***", "f*k" are all "fuck"). */
    private fun fits(c: String, i: Int, w: String, j: Int): Boolean {
        if (i == c.length) return j == w.length
        if (c[i].isLetter()) return j < w.length && c[i] == w[j] && fits(c, i + 1, w, j + 1)
        var e = i
        while (e < c.length && !c[e].isLetter()) e++
        val run = e - i
        for (k in 1..minOf(run + 1, w.length - j)) if (fits(c, e, w, j + k)) return true
        return false
    }
}
