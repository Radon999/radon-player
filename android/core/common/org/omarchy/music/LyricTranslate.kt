package org.omarchy.music

import kotlinx.serialization.Serializable
import java.io.File
import java.net.URLEncoder

/** Lyrics in another language with English under each line (Settings › Lyrics › Translate other languages, on at
 *  first): the lines not in English are sent to Google Translate's free web endpoint (no key, no account), which knows
 *  over 100 languages (Japanese, Chinese, Korean, Spanish…) and, for a script that isn't English letters, also says how
 *  they sound (romaji, pinyin). Kept per song's lyrics (the app's cache), so a song is translated once. The rules are
 *  [LyricTranslateRules]; this is the asking and the keeping. Phone and PC alike. */
object LyricTranslate {
    /** A line's English, and how it sounds (null: none to show). */
    @Serializable
    data class Line(val english: String? = null, val sound: String? = null)

    @Serializable
    private data class Saved(val lines: Map<String, Line> = emptyMap(), val lang: String = "")

    private val dir get() = File(Music.ctx.cacheDir, "lyric-translations").apply { mkdirs() }
    private fun fileFor(sent: List<String>) = File(dir, "%08x-%d.json".format(sent.joinToString("\n").hashCode(), sent.size))

    /** The lyrics' translations, by line (trimmed), or null when they don't need any (English already). Blocking: asks
     *  the translator for the lines it hasn't kept. Throws when it couldn't be reached. */
    fun get(lines: List<String>): Map<String, Line>? {
        if (!LyricTranslateRules.needs(lines)) return null
        val sent = LyricTranslateRules.toSend(lines)
        if (sent.isEmpty()) return null
        val f = fileFor(sent)
        readText(f)?.let { runCatching { JSON.decodeFromString(Saved.serializer(), it) }.getOrNull() }?.let { return it.lines }
        val out = HashMap<String, Line>(); var lang = ""
        for (g in LyricTranslateRules.groups(sent, 600)) {
            val back = ask(g)
            if (back != null) {
                lang = back.lang.ifEmpty { lang }
                g.forEachIndexed { i, l -> out[l] = line(l, back.english[i], back.sound?.getOrNull(i)) }
            } else g.forEach { l ->   // didn't come back line by line: each line on its own
                ask(listOf(l))?.let { b -> lang = b.lang.ifEmpty { lang }; out[l] = line(l, b.english.firstOrNull(), b.sound?.firstOrNull()) }
            }
        }
        runCatching { writeAtomic(f, JSON.encodeToString(Saved.serializer(), Saved(out, lang))) }
        return out
    }

    private fun line(l: String, en: String?, sound: String?): Line {
        val e = LyricTranslateRules.shown(l, en)
        return Line(e, LyricTranslateRules.sound(l, sound, e))
    }

    /** One request (tried twice: the endpoint now and then answers with nothing). */
    private fun ask(lines: List<String>): LyricTranslateRules.Back? {
        val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t&dt=rm&q=" +
            URLEncoder.encode(lines.joinToString("\n"), "UTF-8")
        var last: Exception? = null
        repeat(2) { n ->
            try {
                val text = http(url)
                if (text.isNotBlank()) return LyricTranslateRules.read(JSON.parseToJsonElement(text), lines)
            } catch (e: Exception) { last = e }
            if (n == 0) Thread.sleep(1500)
        }
        last?.let { throw it }
        return null
    }
}
