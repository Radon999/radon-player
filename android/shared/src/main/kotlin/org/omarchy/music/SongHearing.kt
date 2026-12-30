package org.omarchy.music

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Sound of any rate and any number of channels (interleaved) made into one channel at [outRate] samples a second, as
 *  cleanly as the PC's ffmpeg does it (a filter against false tones, not a plain average), so a song's numbers come out
 *  the same on the phone and the PC. Handed on to [each] a block at a time. */
class CleanRate(private val inRate: Int, channels: Int, private val outRate: Int, private val each: (FloatArray, Int) -> Unit) {
    private val chs = channels.coerceAtLeast(1)
    private val factor = minOf(0.97 * outRate / inRate, 0.97)
    private val half = ceil(16 / factor).toInt()   // samples of the sound either side of each new one
    private val taps = 2 * half
    private val g = gcd(inRate, outRate); private val up = outRate / g; private val down = inRate / g
    private val phases = minOf(up, 512)
    private val filter = Array(if (inRate == outRate) 0 else phases) { p ->
        val at = p.toDouble() / phases
        val f = DoubleArray(taps) { i -> val x = (i - half + 1) - at; sinc(x * factor) * kaiser(x / half) }
        val sum = f.sum(); FloatArray(taps) { (f[it] / sum).toFloat() }
    }
    private var held = FloatArray(1 shl 15); private var n = half - 1      // (silence before the first sample)
    private var next = 0L                                                  // where the next new sample is, in 1/up samples from held[half - 1]
    private var frame = 0f; private var ch = 0
    private val out = FloatArray(4096); private var o = 0

    fun feed(buf: FloatArray, count: Int) {
        for (i in 0 until count) {
            frame += buf[i]
            if (++ch < chs) continue
            val v = frame / chs; frame = 0f; ch = 0
            if (inRate == outRate) { put(v); continue }
            if (n == held.size) make()
            held[n++] = v
        }
        if (inRate != outRate) make()
    }

    fun finish() {
        if (inRate != outRate) { repeat(half) { if (n == held.size) make(); held[n++] = 0f }; make() }
        if (o > 0) { each(out, o); o = 0 }
    }

    private fun put(v: Float) { out[o++] = v; if (o == out.size) { each(out, o); o = 0 } }

    /** Every new sample whose whole surroundings are here; what's no longer needed is let go. */
    private fun make() {
        while (true) {
            val at = (next / up).toInt()
            if (at + taps > n) break
            val f = filter[((next % up) * phases / up).toInt()]
            var s = 0f
            for (i in 0 until taps) s += held[at + i] * f[i]
            put(s)
            next += down
        }
        val gone = minOf((next / up).toInt(), n)
        if (gone > 0) { System.arraycopy(held, gone, held, 0, n - gone); n -= gone; next -= gone.toLong() * up }
    }

    private companion object {
        fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
        fun sinc(x: Double) = if (x == 0.0) 1.0 else sin(PI * x) / (PI * x)
        fun bessel(x: Double): Double { var s = 1.0; var t = 1.0; var k = 1; while (k < 40) { t *= (x / 2 / k) * (x / 2 / k); s += t; k++ }; return s }
        val TOP = bessel(9.0)
        fun kaiser(x: Double) = if (x <= -1 || x >= 1) 0.0 else bessel(9.0 * sqrt(1 - x * x)) / TOP
    }
}

/** A whole song heard for its moods, a block at a time, start to end (both apps feed it the same way): [SoundFeatures]
 *  as ever, with the new scan's numbers beside them ([SongEar], kept in [SoundFeatures.ear]). */
class SongHearing(inRate: Int, channels: Int) {
    private val song = WholeSong(); private val ear = SongEar()
    private val windows = MonoWindows(SongEar.RATE, 1, SongEar.RATE, WholeSong.WINDOW) { song.add(it) }
    // The older numbers were always measured on the PC, where two channels made into one come out 3 dB louder than their
    // average (the phone took the plain average: every song seemed softer, so calmer, there). Both as the PC now.
    private val louder = if (channels >= 2) sqrt(2f) else 1f
    private var loud = FloatArray(4096)
    private val clean = CleanRate(inRate, channels, SongEar.RATE) { x, n ->
        ear.feed(x, n)
        if (loud.size < n) loud = FloatArray(n)
        for (i in 0 until n) loud[i] = x[i] * louder
        windows.feed(loud, n)
    }

    /** The next [count] samples, the channels one after the other. */
    fun feed(buf: FloatArray, count: Int) = clean.feed(buf, count)

    /** What it sounds like; null: too short, or silent. */
    fun result(): SoundFeatures? {
        clean.finish(); windows.finish()
        if (windows.heard < 1) return null
        return song.result()?.let { f -> f.copy(ear = ear.numbers()?.let { EarCode.write(it) } ?: EarCode.TOO_SHORT) }
    }
}
