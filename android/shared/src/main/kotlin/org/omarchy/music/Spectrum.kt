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

    /** What the visualizers hear at each picture of a video ([fps] a second, for [secs]): the bands of the sound playing at
     *  that moment. samples: how many there are; sample: one of them, one channel. */
    fun levels(samples: Int, rate: Int, fps: Int, secs: Double, sample: (Int) -> Float): List<FloatArray> {
        val size = if (rate <= 24000) 512 else 1024
        return List((secs * fps).toInt().coerceAtLeast(1)) { i ->
            val from = ((i + 1L) * rate / fps).toInt() - size / 2
            bands(capture(size) { k -> val at = from + k; if (at in 0 until samples) sample(at) else 0f }, rate)
        }
    }
}
