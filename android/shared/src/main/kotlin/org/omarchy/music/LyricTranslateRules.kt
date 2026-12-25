package org.omarchy.music

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Lyrics in another language shown with English under each line (LyricTranslate): which lyrics need it, which lines
 *  are sent, and the translator's answer read back line by line. Google Translate's free web endpoint (no key, no
 *  account) translates them, every language it knows (Japanese, Chinese, Korean, Spanish…); for lyrics in a script that
 *  isn't English letters it also gives how they sound (romaji, pinyin), kept when it comes back line by line. The
 *  lines keep their times, so synced lyrics stay synced. The plain rules, no Android or PC parts, so they can be tested. */
object LyricTranslateRules {
    /** Words common in English lyrics: a line of English letters with few of them is in another language. */
    private val ENGLISH = setOf("the", "you", "i", "and", "me", "my", "to", "a", "it", "in", "of", "is", "that", "your",
        "on", "we", "be", "for", "all", "im", "dont", "love", "this", "so", "what", "with", "know", "just", "like", "but",
        "oh", "no", "up", "baby", "can", "get", "when", "now", "got", "she", "he", "they", "was", "are", "do", "if", "never",
        "go", "one", "time", "make", "say", "out", "at", "want", "let", "take", "have", "need", "feel", "cant", "youre",
        "come", "way", "see", "how", "down", "where", "give", "who", "back", "there", "nothing", "night", "heart", "yeah",
        "will", "gonna", "its", "not", "from", "her", "him", "our", "us", "about", "more", "into", "been", "had", "would")

    /** Letters of the line that aren't English letters (Japanese, Chinese, Korean, Cyrillic, Arabic, Greek, Thai…). */
    fun otherScript(line: String): Int = line.count { c ->
        c.isLetter() && Character.UnicodeScript.of(c.code).let { it != Character.UnicodeScript.LATIN && it != Character.UnicodeScript.COMMON && it != Character.UnicodeScript.INHERITED }
    }

    private fun words(line: String) = line.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).map { it.replace("'", "") }.filter { it.isNotEmpty() }

    /** A section name ("[Chorus]") or nothing sung. */
    fun skip(line: String): Boolean { val t = line.trim(); return t.isEmpty() || (t.startsWith("[") && t.endsWith("]")) || t.none { it.isLetter() } }

    /** A line in English: English letters only, and (from three words) a fair share of common English words. */
    fun english(line: String): Boolean {
        if (otherScript(line) > 0) return false
        val ws = words(line)
        if (ws.size < 3) return ws.all { it in ENGLISH || it.length <= 2 } || ws.isEmpty()
        return ws.count { it in ENGLISH } >= ws.size * 0.25
    }

    /** Whether the lyrics are worth translating: a quarter of the lines in another script, or lines in English letters
     *  with hardly any English words (Spanish, French…); not when they already come with English under the lines (as
     *  some uploads do: about as many English lines as the others). */
    fun needs(lines: List<String>): Boolean {
        val sung = lines.filterNot(::skip)
        if (sung.isEmpty()) return false
        val other = sung.count { otherScript(it) > 0 }
        val eng = sung.count(::english)
        if (other > 0 && eng >= other * 0.6) return false   // translated already
        if (other >= sung.size * 0.25) return true
        val ws = sung.flatMap(::words)
        if (romaji(ws)) return true
        return ws.size >= 20 && ws.count { it in ENGLISH } < ws.size * 0.1
    }

    /** The lines to send (each once): the sung ones not in English. */
    fun toSend(lines: List<String>): List<String> = lines.map { it.trim() }.filter { !skip(it) && !english(it) }.distinct()

    /** The lines in groups the translator takes in one request (joined by new lines, about [max] characters each). */
    fun groups(lines: List<String>, max: Int = 1500): List<List<String>> {
        val out = ArrayList<List<String>>(); var cur = ArrayList<String>(); var n = 0
        for (l in lines) {
            if (cur.isNotEmpty() && n + l.length + 1 > max) { out += cur; cur = ArrayList(); n = 0 }
            cur += l; n += l.length + 1
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    /** What came back for [sent]: (English for each line, how each sounds or null, the language it was in), or null when
     *  the lines can't be matched up (it then isn't shown, rather than shown against the wrong lines). */
    data class Back(val english: List<String>, val sound: List<String>?, val lang: String)

    fun read(answer: JsonElement, sent: List<String>): Back? {
        val top = answer as? JsonArray ?: return null
        val parts = top.getOrNull(0) as? JsonArray ?: return null
        val text = StringBuilder(); var sound: String? = null
        for (p in parts) {
            val a = p as? JsonArray ?: continue
            val t = (a.getOrNull(0) as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
            if (t != null) text.append(t)
            else (a.getOrNull(3) as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let { sound = it }
        }
        val en = text.toString().split('\n').map { it.trim() }
        if (en.size != sent.size) return null
        val snd = sound?.split('\n')?.map { it.trim() }?.takeIf { it.size == sent.size }
        val lang = (top.getOrNull(2) as? JsonPrimitive)?.contentOrNull.orEmpty()
        return Back(en, snd, lang)
    }

    private fun bare(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

    /** The English to show under [line], or null when it adds nothing (the same words: English already, or romaji the
     *  translator couldn't read). */
    fun shown(line: String, english: String?): String? = english?.trim()?.takeIf { it.isNotEmpty() && bare(it) != bare(line) }

    /** How [line] sounds, to show: only for lines in another script, and when it differs from the English shown. */
    fun sound(line: String, sound: String?, english: String?): String? =
        sound?.trim()?.takeIf { it.isNotEmpty() && otherScript(line) > 0 && bare(it) != bare(line) && bare(it) != bare(english ?: "") }

    // ---- romaji (Japanese in English letters): turned back into hiragana, which the translator reads ----

    private val KANA: Map<String, String> = buildMap {
        val rows = mapOf("" to "あいうえお", "k" to "かきくけこ", "s" to "さしすせそ", "t" to "たちつてと", "n" to "なにぬねの",
            "h" to "はひふへほ", "m" to "まみむめも", "r" to "らりるれろ", "g" to "がぎぐげご", "z" to "ざじずぜぞ",
            "d" to "だぢづでど", "b" to "ばびぶべぼ", "p" to "ぱぴぷぺぽ")
        for ((c, ks) in rows) "aiueo".forEachIndexed { i, v -> put(c + v, ks[i].toString()) }
        putAll(mapOf("ya" to "や", "yu" to "ゆ", "yo" to "よ", "wa" to "わ", "wo" to "を", "shi" to "し", "chi" to "ち",
            "tsu" to "つ", "fu" to "ふ", "ji" to "じ", "si" to "し", "ti" to "ち", "tu" to "つ", "hu" to "ふ", "zi" to "じ",
            "di" to "ぢ", "du" to "づ", "fa" to "ふぁ", "fi" to "ふぃ", "fe" to "ふぇ", "fo" to "ふぉ", "je" to "じぇ",
            "she" to "しぇ", "che" to "ちぇ", "ye" to "いぇ", "we" to "うぇ", "wi" to "うぃ", "va" to "ゔぁ", "vi" to "ゔぃ", "vu" to "ゔ"))
        val y = mapOf("ky" to "き", "gy" to "ぎ", "ny" to "に", "hy" to "ひ", "by" to "び", "py" to "ぴ", "my" to "み", "ry" to "り")
        val small = mapOf('a' to "ゃ", 'u' to "ゅ", 'o' to "ょ")
        for ((c, k) in y) for ((v, sm) in small) put(c + v, k + sm)
        for ((c, k) in mapOf("sh" to "し", "ch" to "ち", "j" to "じ")) for ((v, sm) in small) put(c + v, k + sm)
    }

    /** One word of romaji as hiragana, or null when it isn't romaji (an English word such as "dreamer"). Long vowels
     *  with a bar (ō) are doubled; a doubled consonant is the small っ; n before a consonant or at the end is ん. */
    fun kanaWord(word: String): String? {
        val w = word.lowercase().replace("ā", "aa").replace("ī", "ii").replace("ū", "uu").replace("ē", "ee").replace("ō", "ou")
        if (w.isEmpty() || w.any { it !in 'a'..'z' && it != '\'' }) return null
        // particles as they're sung: は (wa), を (o/wo), へ (e)
        when (w) { "wa" -> return "は"; "wo" -> return "を"; "e" -> return "へ" }
        val out = StringBuilder(); var i = 0
        while (i < w.length) {
            val c = w[i]
            if (c == '\'') { i++; continue }
            if (c == 'n' && (i + 1 == w.length || w[i + 1] == '\'' || (w[i + 1] !in "aiueoy"))) {
                out.append('ん'); i += if (i + 1 < w.length && w[i + 1] == 'n' && (i + 2 == w.length || w[i + 2] !in "aiueoy")) 2 else 1; continue
            }
            if (c !in "aiueon" && i + 1 < w.length && w[i + 1] == c) { out.append('っ'); i++; continue }
            if (c == 't' && w.startsWith("tch", i)) { out.append('っ'); i++; continue }
            val k = (3 downTo 1).firstNotNullOfOrNull { n -> if (i + n <= w.length) KANA[w.substring(i, i + n)]?.let { it to n } else null }
                ?: return null
            out.append(k.first); i += k.second
        }
        return out.toString()
    }

    /** A line of romaji as hiragana (its English words kept as they are), or null when most of it isn't romaji. */
    fun kana(line: String): String? {
        if (otherScript(line) > 0) return null
        val parts = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        var ok = 0
        val out = parts.joinToString(" ") { p ->
            val core = p.trim { !it.isLetter() && it != '\'' }
            val k = core.split('-').map { kanaWord(it) }
            if (core.isNotEmpty() && k.all { it != null }) { ok++; p.replace(core, k.joinToString("")) } else p
        }
        return out.takeIf { ok >= 2 && ok >= parts.size * 0.6 }
    }

    /** Lyrics in romaji: most of their words read as Japanese syllables (English words seldom do: few end in a vowel). */
    fun romaji(ws: List<String>): Boolean = ws.size >= 20 && ws.count { kanaWord(it) != null } >= ws.size * 0.65
}
