package org.omarchy.music

import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The Visualizer tab's bars from Android's Visualizer FFT: [BANDS] bands spaced evenly in pitch
 *  (like the desktop's), each 0..1 on a decibel scale. */
object Spectrum {
    const val BANDS = 48
    private const val LOW_HZ = 30.0
    private const val HIGH_HZ = 16000.0
    private const val FLOOR_DB = -60.0   // this quiet and below: an empty bar

    /** fft: Visualizer's capture (DC, Nyquist, then real/imaginary byte pairs); rate: its sampling rate in Hz. */
    fun bands(fft: ByteArray, rate: Int): FloatArray {
        val n = fft.size / 2                   // bins
        val hzPerBin = rate / 2.0 / n
        val out = FloatArray(BANDS)
        for (b in 0 until BANDS) {
            val lo = LOW_HZ * (HIGH_HZ / LOW_HZ).pow(b.toDouble() / BANDS)
            val hi = LOW_HZ * (HIGH_HZ / LOW_HZ).pow((b + 1.0) / BANDS)
            val from = max(1, (lo / hzPerBin).toInt())
            val to = min(n - 1, max(from, (hi / hzPerBin).toInt()))
            var peak = 0.0
            for (k in from..to) peak = max(peak, hypot(fft[2 * k].toDouble(), fft[2 * k + 1].toDouble()))
            val db = 20 * ln(max(peak, 1e-3) / 128.0) / ln(10.0)
            out[b] = ((db - FLOOR_DB) / -FLOOR_DB).coerceIn(0.0, 1.0).toFloat()
        }
        return out
    }

    /** The spectrum of [size] samples of sound (-1..1) in the form Android's visualizer gives it: DC, Nyquist, then the real and
     *  imaginary bytes of each bin (for [bands]). size: a power of two. */
    fun capture(size: Int = 1024, sample: (Int) -> Float): ByteArray {
        val re = DoubleArray(size); val im = DoubleArray(size)
        for (i in 0 until size) {
            val w = 0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * i / (size - 1))   // Hann
            re[i] = sample(i) * 128.0 * w
        }
        SoundMood.fft(re, im)
        val k = 4.0 / size   // a full-scale sine's bin about 128, as Android's
        fun b(x: Double) = (x * k).toInt().coerceIn(-128, 127).toByte()
        val out = ByteArray(size)
        out[0] = b(re[0]); out[1] = b(re[size / 2])
        for (i in 1 until size / 2) { out[2 * i] = b(re[i]); out[2 * i + 1] = b(im[i]) }
        return out
    }

    /** What the visualizers hear at each picture of a video ([fps] a second, for [secs]). samples: how many there are; sample:
     *  one of them, one channel. As on Now playing, the sound is listened to [HEARD] times a second and the bars ease from one
     *  to the next; between two they go in a straight line. (30 Dec 2026, the owner's: each picture had a spectrum of its own,
     *  and the bars trembled.) Each picture is given the sound of its own middle, less [LAG]: with the easing after it, a
     *  beat's bars are half up as it is heard (they came 40 ms before it). late: how long after its place in the video the sound is
     *  heard, in seconds (the phone's coder puts a little silence first). */
    fun levels(samples: Int, rate: Int, fps: Int, secs: Double, late: Double = 0.0, sample: (Int) -> Float): List<FloatArray> {
        val size = if (rate <= 24000) 512 else 1024
        fun heard(i: Int): FloatArray {
            val from = (i.toLong() * rate / HEARD).toInt() - size / 2
            return bands(capture(size) { k -> val at = from + k; if (at in 0 until samples) sample(at) else 0f }, rate)
        }
        var n = 0; var here = heard(0); var next = heard(1)
        return List((secs * fps).toInt().coerceAtLeast(1)) { i ->
            val t = (((i + 0.5) / fps - late - LAG) * HEARD).coerceAtLeast(0.0)
            while (t >= n + 1) { n++; here = next; next = heard(n + 1) }
            val part = (t - n).toFloat(); val a = here; val b = next
            FloatArray(BANDS) { k -> a[k] + (b[k] - a[k]) * part }
        }
    }

    /** [levels], each spread over the pictures around it ([SPREAD] each way, the nearest the most), as many before as after, so a
     *  beat stays where it is: for a video shown with half its pictures, whose bars would leap from one to the next. With 4, of
     *  60 a second, the biggest leaps at 30 are as small as they were at 60, and the bars a tenth less tall. */
    fun spread(levels: List<FloatArray>): List<FloatArray> = List(levels.size) { i ->
        val sum = FloatArray(levels[i].size); var all = 0f
        for (d in -SPREAD..SPREAD) { val x = levels.getOrNull(i + d) ?: continue; val c = (SPREAD + 1 - kotlin.math.abs(d)).toFloat(); all += c; for (k in sum.indices) sum[k] += c * x[k] }
        for (k in sum.indices) sum[k] /= all
        sum
    }
    private const val SPREAD = 4
    private const val HEARD = 20
    private const val LAG = 0.012
}
