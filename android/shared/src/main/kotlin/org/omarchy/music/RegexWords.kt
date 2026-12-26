package org.omarchy.music

/** (8.4.54, the owner's: "a list of all possible commands and every possible way to say them") A command's pattern, as
 *  the ways to say it, for people: "skip (?:this |the )?set" is "skip [this / the] set". Square brackets: words you can
 *  say or leave out; round ones: say one of them; <song>, <artist>: what you name. Made from the very patterns the
 *  app matches what you say against, so the list can't leave a way out or go out of date. Pure. */
object RegexWords {
    /** The ways to say pattern, one per line of its own (its top-level choices). caps: names for the open places
     *  ("(.+?) by (.+)": song, artist), in order; marks: pattern text shown as one word ("(\\d+|one|…)": "<number>"). */
    fun ways(pattern: String, caps: List<String> = emptyList(), marks: Map<String, String> = emptyMap()): List<String> {
        var p = pattern
        val words = ArrayList<String>()
        for ((text, word) in marks.entries.sortedByDescending { it.key.length }) {
            if (text.isEmpty() || text !in p) continue
            p = p.replace(text, (MARK + words.size).toString())
            words += word
        }
        val r = Reader(p, caps, words)
        return r.alt().map { tidy(it) }.filter { it.isNotEmpty() }
    }

    private const val MARK = '\uE000'

    /** As said: spaces tidied, "I" and "DJ" written as they are. */
    fun tidy(s: String): String = s.replace(Regex("\\s+"), " ").trim()
        .replace(Regex("(?<![\\p{L}<])i(?=$|[ '’])"), "I")
        .replace(Regex("\\bdj\\b"), "DJ").replace(Regex("\\bd j\\b"), "D J")

    private class Reader(val s: String, val caps: List<String>, val words: List<String>) {
        var i = 0
        var cap = 0

        fun alt(): List<String> {
            val a = arrayListOf(seq())
            while (i < s.length && s[i] == '|') { i++; a += seq() }
            return a
        }

        /** Where the group opened just before from ends (its ')'). */
        fun close(from: Int): Int {
            var d = 1; var j = from
            while (j < s.length) {
                when (s[j]) {
                    '\\' -> j++
                    '(' -> d++
                    ')' -> { d--; if (d == 0) return j }
                }
                j++
            }
            return s.length
        }

        fun seq(): String {
            val out = StringBuilder()
            while (i < s.length && s[i] != '|' && s[i] != ')') {
                val c = s[i]
                when {
                    c == '(' -> {
                        val plain = s.startsWith("(?:", i)
                        val start = if (plain) i + 3 else i + 1
                        if (!plain) {
                            val end = close(start)
                            // An open place (any words: "(.+?)"): named; a choice of words in a capture ("(shuffle|play)") reads as any other
                            if (s.substring(start, minOf(end, s.length)).any { it == '.' || it == '+' || it == '*' || it == '[' || it == '\\' }) {
                                i = minOf(end + 1, s.length)
                                if (i < s.length && s[i] == '?') i++
                                out.append('<').append(caps.getOrElse(cap) { "name" }).append('>')
                                cap++
                                continue
                            }
                        }
                        i = start
                        val a = alt()
                        if (i < s.length && s[i] == ')') i++
                        val opt = i < s.length && s[i] == '?'
                        if (opt) i++
                        val lead = a.any { it.startsWith(" ") }
                        val trail = a.any { it.endsWith(" ") }
                        val body = a.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" / ")
                        if (lead) out.append(' ')
                        out.append(if (opt) "[$body]" else if (a.size > 1) "($body)" else body)
                        if (trail) out.append(' ')
                    }
                    // The letter before is one you can say or not ("seconds?": "second(s)")
                    c == '?' -> {
                        if (out.isNotEmpty() && out.last() != ' ') {
                            val last = out.last()
                            out.setLength(out.length - 1)
                            out.append('(').append(last).append(')')
                        }
                        i++
                    }
                    c == '\\' -> { if (i + 1 < s.length) out.append(s[i + 1]); i += 2 }
                    // A choice of letters ("[ -]", in "multi-queue"): a space
                    c == '[' -> {
                        val j = s.indexOf(']', i + 1)
                        i = if (j < 0) s.length else j + 1
                        if (i < s.length && s[i] == '?') i++
                        out.append(' ')
                    }
                    c >= MARK && c < MARK + words.size -> { out.append(words[c - MARK]); i++ }
                    else -> { out.append(c); i++ }
                }
            }
            return out.toString().replace(Regex(" +"), " ")
        }
    }
}
