package org.omarchy.music.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import org.omarchy.music.Music
import org.omarchy.music.Track
import org.omarchy.music.sizedThumb
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/** The cover inside a song file (on the phone, or Android's thumbnail of it; on the PC, the file's own picture, else its
 *  folder's cover.jpg); fallback (a picture's path or address) when it has none. */
data class FileArt(val uri: String, val fallback: String = "")

/** Whether a kept cover's file is there, asked of the disk at most every half minute a file (it was asked for every row
 *  drawn, on the screen's own thread). */
private fun thereLately(path: String): Boolean {
    val now = System.currentTimeMillis()
    coverThere[path]?.let { (at, there) -> if (now - at < 30_000) return there }
    if (coverThere.size > 20_000) coverThere.clear()
    return File(path).exists().also { coverThere[path] = now to it }
}
private val coverThere = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Boolean>>()

/** What to draw for a song's art: the saved cover, the service's picture, or the file's own. */
fun artModel(t: Track, px: Int = 226): Any? {
    Music.lib.items[t.id]?.art?.takeIf { it.isNotEmpty() && thereLately(it) }?.let { return File(it) }
    fun pic(it: String): Any = if (it.startsWith("/") || (it.length > 2 && it[1] == ':')) File(it) else it
    val name = t.album.ifEmpty { t.title }
    org.omarchy.music.Pictures.cover(t.artist, name).takeIf { it.isNotEmpty() }?.let { return pic(it) }   // one you picked
    // One picked before 3.0.0 (its album's name may only look like this one's): after the song's own cover.
    val old = org.omarchy.music.Pictures.oldCover(t.artist, name)
    if (old.isNotEmpty() && t.file == null) return pic(old)
    if (t.thumb.isNotEmpty()) return pic(sizedThumb(t.thumb, px))
    // A song that isn't yours with no picture of its own (Last.fm's, a demo's): the cover looked up for it, else
    // its artist's picture (SongCovers), not the blank note.
    // (9.0.5) …and the other device's file, in a playlist synced from it: its cover can't be read here.
    val theirs = t.isFile && !org.omarchy.music.FilesHere.here(t)
    if (theirs) TopArt.tick   // (drawn again once it's found)
    if (t.file == null || theirs) org.omarchy.music.SongCovers.shown(t.title, t.artist).takeIf { it.isNotEmpty() }?.let { return pic(sizedThumb(it, px)) }
    return t.file?.let { FileArt(it, old) }
}

/** What a cover is kept under: the picture and its edition, so one changed since is read again. */
fun coverKey(model: Any?): Any? = when (model) {
    is FileArt -> model to org.omarchy.music.CoverStamp.of(model.uri)
    is File -> model to model.lastModified()
    else -> model
}

/** Colour sums without Android's helpers (the same maths as android.graphics.Color and ColorUtils). */
object Rgb {
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun alpha(c: Int) = (c ushr 24) and 0xFF
    fun rgb(r: Int, g: Int, b: Int) = argb(255, r, g, b)
    fun argb(a: Int, r: Int, g: Int, b: Int) = (a.coerceIn(0, 255) shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    /** hue 0..360, saturation and value 0..1. */
    fun toHsv(c: Int, out: FloatArray) {
        val r = red(c) / 255f; val g = green(c) / 255f; val b = blue(c) / 255f
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
        var h = when {
            d == 0f -> 0f
            mx == r -> 60f * (((g - b) / d) % 6f)
            mx == g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        if (h < 0) h += 360f
        out[0] = h; out[1] = if (mx == 0f) 0f else d / mx; out[2] = mx
    }

    fun fromHsv(hsv: FloatArray, alpha: Int = 255): Int {
        val h = ((hsv[0] % 360f) + 360f) % 360f; val s = hsv[1].coerceIn(0f, 1f); val v = hsv[2].coerceIn(0f, 1f)
        val c = v * s; val x = c * (1 - kotlin.math.abs((h / 60f) % 2f - 1)); val m = v - c
        val (r, g, b) = when ((h / 60f).toInt()) {
            0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        return argb(alpha, ((r + m) * 255).roundToInt(), ((g + m) * 255).roundToInt(), ((b + m) * 255).roundToInt())
    }

    /** hue 0..360, saturation and lightness 0..1 (as ColorUtils.colorToHSL). */
    fun toHsl(c: Int, out: FloatArray) {
        val r = red(c) / 255f; val g = green(c) / 255f; val b = blue(c) / 255f
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
        val l = (mx + mn) / 2f
        val h: Float; val s: Float
        if (mx == mn) { h = 0f; s = 0f } else {
            h = when (mx) { r -> ((g - b) / d) % 6f; g -> (b - r) / d + 2f; else -> (r - g) / d + 4f }
            s = d / (1f - kotlin.math.abs(2f * l - 1f))
        }
        out[0] = ((h * 60f) % 360f).let { if (it < 0) it + 360f else it }; out[1] = s; out[2] = l
    }

    fun fromHsl(hsl: FloatArray): Int {
        val h = hsl[0]; val s = hsl[1]; val l = hsl[2]
        val c = (1f - kotlin.math.abs(2 * l - 1f)) * s; val m = l - 0.5f * c
        val x = c * (1f - kotlin.math.abs((h / 60f % 2f) - 1f))
        val (r, g, b) = when ((h.toInt() / 60)) {
            0 -> Triple(c + m, x + m, m); 1 -> Triple(x + m, c + m, m); 2 -> Triple(m, c + m, x + m)
            3 -> Triple(m, x + m, c + m); 4 -> Triple(x + m, m, c + m); 5, 6 -> Triple(c + m, m, x + m)
            else -> Triple(0f, 0f, 0f)
        }
        return rgb((r * 255f).roundToInt(), (g * 255f).roundToInt(), (b * 255f).roundToInt())
    }
}

object Tint {
    /** The colour a cover mostly is: its colours ranked by how much of it each fills ([org.omarchy.music.CoverReadRules]),
     *  the main one's. */
    fun artColor(img: ImageBitmap): Int = reading(img)?.rgb?.let { it or (0xFF shl 24) } ?: Rgb.rgb(24, 24, 24)
    /** A cover's main colour and sub-colours, as you see them. */
    fun reading(img: ImageBitmap): org.omarchy.music.CoverReadRules.Reading? {
        val (px, w, h) = pixelsOf(img)
        return org.omarchy.music.CoverReadRules.read(px, w, h)
    }
    /** A cover's main colour and sub-colours (null: no picture). */
    suspend fun readingOf(model: Any?): org.omarchy.music.CoverReadRules.Reading? = seen(model)?.reading

    // (9.2.2) Each cover's colours worked out once, in the background: three places asked at every song, each on the screen's own
    // thread, and the effects stood still while they were
    private class Seen(val reading: org.omarchy.music.CoverReadRules.Reading?)
    private val known = object : LinkedHashMap<Any, Seen>(64, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Any, Seen>?) = size > 400
    }
    private suspend fun seen(model: Any?): Seen? {
        model ?: return null
        val key = coverKey(model) ?: return null
        synchronized(known) { known[key] }?.let { return it }
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            loadImage(model, 64)?.let { img -> Seen(reading(img)).also { synchronized(known) { known[key] = it } } }
        }
    }

    /** The window and the player bar in the cover's colour, dark enough for the text. */
    fun shades(rgb: Int): Pair<Color, Color> {
        val hsl = FloatArray(3)
        Rgb.toHsl(rgb, hsl)
        hsl[1] = min(hsl[1], 0.6f)
        fun shade(l: Float) = Color(Rgb.fromHsl(floatArrayOf(hsl[0], hsl[1], l)))
        return shade(0.15f) to shade(0.09f)
    }

    /** A cover's main colour (null: no picture). */
    suspend fun rgbOf(model: Any?): Int? = seen(model)?.let { s -> s.reading?.rgb?.let { it or (0xFF shl 24) } ?: Rgb.rgb(24, 24, 24) }

    suspend fun of(model: Any?): Pair<Color, Color>? = rgbOf(model)?.let { shades(it) }
}
