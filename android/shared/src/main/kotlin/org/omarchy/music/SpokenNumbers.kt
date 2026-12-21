package org.omarchy.music

/** (8.4.34, the owner's: "I told it to play 5 by Hoax and it couldn't find the song… numbers can be detected by either
 *  the actual number itself, but also the spelling of the number") Speech recognition writes a number either way ("5"
 *  or "five"), and a song, album or artist can be named either way too ("Five", "Maroon 5", "Twenty One Pilots"). Names
 *  are compared with their numbers as digits, and searched for both ways. */
object SpokenNumbers {
    private val ONES = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val TENS = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70,
        "eighty" to 80, "ninety" to 90)
    private val WORD = Regex("\\b(?:((?:one |a )?hundred)|(${TENS.keys.joinToString("|")})(?:[ -](one|two|three|four|five|six|seven|eight|nine))?|(${ONES.joinToString("|")}))\\b", RegexOption.IGNORE_CASE)

    /** The numbers in text as digits: "five" → "5", "twenty one pilots" → "21 pilots", "one hundred" → "100". */
    fun digits(text: String): String = WORD.replace(text) { m ->
        val g = m.groupValues
        when {
            g[1].isNotEmpty() -> "100"
            g[2].isNotEmpty() -> ((TENS[g[2].lowercase()] ?: 0) + (if (g[3].isNotEmpty()) ONES.indexOf(g[3].lowercase()) else 0)).toString()
            else -> ONES.indexOf(g[4].lowercase()).toString()
        }
    }

    /** One number (0 to 99) as words: 5 → "five", 21 → "twenty one". */
    fun word(n: Int): String? = when {
        n < 0 || n > 99 -> null
        n < 20 -> ONES[n]
        else -> TENS.entries.first { it.value == n / 10 * 10 }.key + if (n % 10 != 0) " " + ONES[n % 10] else ""
    }

    /** The numbers in text as words: "5" → "five", "Maroon 5" → "Maroon five" (numbers of up to two digits). */
    fun words(text: String): String = Regex("\\b\\d{1,2}\\b").replace(text) { m -> word(m.value.toInt()) ?: m.value }

    /** text as said, with its numbers as digits, and as words: each different one once. */
    fun variants(text: String): List<String> = listOf(text, digits(text), words(text)).distinct()

    /** Whether two names are the same once their numbers are written alike (and case, spaces and marks set aside). */
    fun same(a: String, b: String): Boolean = key(a) == key(b)

    /** A name tidied for comparing: lower case, numbers as digits, letters and digits only. */
    fun key(s: String): String = digits(s.lowercase()).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
}
