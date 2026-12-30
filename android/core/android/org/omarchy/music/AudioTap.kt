package org.omarchy.music

/** The music as it goes to a USB DAC straight from the app (bit-perfect around Android): Android's visualizer hears
 *  nothing then (the sound never passes through Android), so the visualizers read it here instead. The player's
 *  output hands each frame in (mono, -1..1); the spectrum is worked out from what's being heard now (the frames
 *  still queued for the DAC held back), in the same form Android's visualizer gives it. */
object AudioTap {
    private const val N = 1 shl 16
    private val ring = FloatArray(N)
    private var written = 0L
    @Volatile private var done = 0L        // frames written, as last published
    @Volatile var rate = 44100
    @Volatile private var lastAt = 0L
    /** Frames handed in but not heard yet (queued for the DAC). */
    @Volatile var lag: () -> Long = { 0L }

    /** (the player's thread) One frame. */
    fun push(x: Float) { ring[(written and (N - 1).toLong()).toInt()] = x; written++ }
    /** (the player's thread) A buffer's frames are in. */
    fun pushed(rate: Int) { this.rate = rate; done = written; lastAt = System.currentTimeMillis() }

    /** Music has come through here lately (then the visualizers use it). */
    val active get() = System.currentTimeMillis() - lastAt < 1500

    /** The spectrum of the last size frames heard, as Android's Visualizer gives it: DC, Nyquist, then real and
     *  imaginary bytes for each bin. */
    fun fft(size: Int = 1024): ByteArray? {
        val end = done - runCatching { lag() }.getOrDefault(0L).coerceIn(0L, (N - size).toLong())
        if (end < size) return null
        return Spectrum.capture(size) { i -> ring[((end - size + i) and (N - 1).toLong()).toInt()] }
    }
}
