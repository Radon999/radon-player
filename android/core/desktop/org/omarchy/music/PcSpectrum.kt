package org.omarchy.music

import java.io.File

/** The music's spectrum on the PC (the visualizer, Now playing's bars): the song playing decoded a second time by ffmpeg,
 *  in step with the player (from where it is, at its pace), its sound cut into Spectrum.BANDS levels as Android's
 *  visualizer gives them on the phone. Started while something shows it; stopped when nothing does. */
object PcSpectrum {
    val levels = FloatArray(Spectrum.BANDS)
    @Volatile private var users = 0
    @Volatile private var proc: Process? = null
    /** The next one, until its first sound is there: the one before goes on till then (the bars stood still at every skip). */
    @Volatile private var coming: Process? = null
    private var key = ""
    private var startedAt = 0L
    private var startedPos = 0.0

    private fun ffmpeg(): String = Bins.ffmpeg

    fun use() { synchronized(this) { if (users++ == 0) Thread({ watch() }, "spectrum").apply { isDaemon = true }.start() } }
    fun done() { synchronized(this) { users = maxOf(0, users - 1) } }

    /** Every so often: is the decoder where the player is? If not (a new song, a seek, a pause), start it again there. */
    private fun watch() {
        while (users > 0) {
            val t = Music.current()
            // Your own file of the song when it's on this PC, else what the player is playing (a stream)
            val uri = t?.let { WinOutputRules.spectrumSource(listOf(it.file, Music.lib.items[it.id]?.file), (Music.player as? MpvEngine)?.currentUri) { f ->
                runCatching { File(if (f.startsWith("file:")) java.net.URI(f).path else f).isFile }.getOrDefault(false) } }
            val playing = !Music.paused && uri != null
            val expected = startedPos + (System.currentTimeMillis() - startedAt) / 1000.0
            val drift = kotlin.math.abs(expected - Music.position)
            val k = if (playing) "$uri" else ""
            if (k != key || (playing && drift > 1.5)) {
                key = k
                if (playing) start(uri!!, Music.position)
                else { stop(); levels.fill(0f) }
            }
            Thread.sleep(150)
        }
        stop(); key = ""; levels.fill(0f)
    }

    private fun stop() { val c = coming; coming = null; c?.destroy(); val p = proc; proc = null; p?.destroy() }

    private fun start(uri: String, pos: Double) {
        val src = if (uri.startsWith("file:")) java.net.URI(uri).path else uri
        val p = runCatching {
            ProcessBuilder(WinOutputRules.spectrumArgs(ffmpeg(), src, pos))
                .redirectError(ProcessBuilder.Redirect.DISCARD).start()
        }.getOrNull() ?: return
        val c = coming; coming = p; c?.destroy()
        startedAt = System.currentTimeMillis(); startedPos = pos
        Thread({ read(p) }, "spectrum-read").apply { isDaemon = true }.start()
    }

    /** The decoded sound, taken at the music's own pace (ffmpeg decodes ahead and waits): every HOP samples, the last N
     *  through the FFT, so the bars move about 86 times a second, evenly, as the phone's do. (Before, ffmpeg was held to
     *  real time itself and handed the sound over a packet at a time, so the bars jumped about ten times a second.) */
    private fun read(p: Process) {
        val n = 1024; val hop = 512
        val buf = ByteArray(hop * 4)
        val ring = FloatArray(n)
        val re = DoubleArray(n); val im = DoubleArray(n)
        val window = DoubleArray(n) { 0.5 - 0.5 * kotlin.math.cos(2 * Math.PI * it / (n - 1)) }
        val fft = ByteArray(n)
        val ins = java.io.BufferedInputStream(p.inputStream, 1 shl 16)
        val began = startedAt
        var step = 0L
        try {
            while (proc === p || coming === p) {
                var got = 0
                while (got < buf.size) { val k = ins.read(buf, got, buf.size - got); if (k < 0) return; got += k }
                if (coming === p) { val old = proc; proc = p; coming = null; old?.destroy() }
                val bb = java.nio.ByteBuffer.wrap(buf).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                System.arraycopy(ring, hop, ring, 0, n - hop)
                for (i in 0 until hop) ring[n - hop + i] = bb.getFloat(i * 4)
                step++
                // When this sound is heard: wait for it (decoding runs ahead), or, running late, skip drawing it.
                val due = began + step * hop * 1000L / 44100
                val wait = due - System.currentTimeMillis()
                if (wait > 0) Thread.sleep(wait) else if (wait < -60) continue
                if (step * hop < n) continue   // not a full window yet
                for (i in 0 until n) { re[i] = ring[i] * window[i] * 2; im[i] = 0.0 }
                transform(re, im)
                // As Android's visualizer hands it over: DC, Nyquist, then (real, imaginary) pairs, a full-scale sine near 128
                val k = 128.0 / (n / 2)
                fft[0] = (re[0] * k).toInt().coerceIn(-128, 127).toByte(); fft[1] = (re[n / 2] * k).toInt().coerceIn(-128, 127).toByte()
                for (i in 1 until n / 2) {
                    fft[2 * i] = (re[i] * k).toInt().coerceIn(-128, 127).toByte()
                    fft[2 * i + 1] = (im[i] * k).toInt().coerceIn(-128, 127).toByte()
                }
                Spectrum.bands(fft, 44100).copyInto(levels)
            }
        } catch (_: Exception) {
        }
    }

    /** In-place radix-2 FFT. */
    private fun transform(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * Math.PI / len
            val wr = kotlin.math.cos(ang); val wi = kotlin.math.sin(ang)
            var i = 0
            while (i < n) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until len / 2) {
                    val ur = re[i + k]; val ui = im[i + k]
                    val vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                    re[i + k] = ur + vr; im[i + k] = ui + vi
                    re[i + k + len / 2] = ur - vr; im[i + k + len / 2] = ui - vi
                    val nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
