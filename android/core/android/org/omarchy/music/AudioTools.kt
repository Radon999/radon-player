package org.omarchy.music

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.PI

/** The phone's side of the PC's ffmpeg checks, done with Android's own decoders: Loudness check (clipping, a hi-res file
 *  that isn't) and the song's sound as AcoustID knows it (Chromaprint, the same fingerprint ffmpeg makes on the PC). */
object AudioTools {
    val supported = true

    /** The phone cuts what [SongCut] cuts (every kind but WMA); it has no ffmpeg for the rest. */
    const val CUTS_ANY = false
    fun cutCopy(src: java.io.File, out: java.io.File, from: Double, to: Double): Boolean = false

    /** The phone checks songs only while it's charging, so the check never costs battery. */
    fun canRunNow(): Boolean = runCatching {
        (Music.ctx.getSystemService(android.content.Context.BATTERY_SERVICE) as android.os.BatteryManager).isCharging
    }.getOrDefault(false)
    const val WHEN = ". The phone checks only while it's charging, so it never costs battery"

    /** When a song's file last changed (null: it's gone), for checking it again when it changes. */
    fun modified(path: String): Long? = if (path.startsWith("content:")) runCatching {
        Music.ctx.contentResolver.query(android.net.Uri.parse(path), arrayOf(android.provider.MediaStore.MediaColumns.DATE_MODIFIED), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getLong(0) * 1000 else null }
    }.getOrNull() else java.io.File(path).takeIf { it.isFile }?.lastModified()

    /** Decode [path] to floats (-1..1), interleaved, a block at a time; stop after [maxSecs] (0: the whole song).
     *  [block] gets (samples, count, sampleRate, channels). [middle]: the [maxSecs] around the song's middle instead of
     *  its start (for Moods), when the file says how long it is. */
    private fun decode(path: String, maxSecs: Int, middle: Boolean = false, lastSecs: Int = 0, block: (FloatArray, Int, Int, Int) -> Unit) {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(Music.ctx, android.net.Uri.parse(path), null)
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
                ?: error("no sound in the file")
            ex.selectTrack(track)
            val inFmt = ex.getTrackFormat(track)
            if (middle && maxSecs > 0 && inFmt.containsKey(MediaFormat.KEY_DURATION)) {
                val from = inFmt.getLong(MediaFormat.KEY_DURATION) / 2 - maxSecs * 500_000L
                if (from > 0) ex.seekTo(from, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            // (8.4.17) only the song's last [lastSecs] seconds (gapless's silence cut)
            if (lastSecs > 0 && inFmt.containsKey(MediaFormat.KEY_DURATION)) {
                val from = inFmt.getLong(MediaFormat.KEY_DURATION) - lastSecs * 1_000_000L
                if (from > 0) ex.seekTo(from, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }
            // FLAC and WAV are unpacked by Android's own reader: the track is plain sound already (audio/raw) in the
            // reader's own sample format (16-bit for FLAC, even a 24-bit one). Asking for decimals there is ignored while
            // the format the "decoder" reports still says decimals, which read 16-bit sound as noise at half its length:
            // so plain sound is read in the format the track says, and decimals are only asked of real decoders.
            val mime = inFmt.getString(MediaFormat.KEY_MIME)!!
            val raw = mime == MediaFormat.MIMETYPE_AUDIO_RAW
            val rawEnc = if (raw && inFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) inFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                else AudioFormat.ENCODING_PCM_16BIT
            if (!raw) inFmt.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_FLOAT)
            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(inFmt, null, null, 0)
                codec.start()
                var rate = inFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                var ch = inFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                var enc = rawEnc
                val info = MediaCodec.BufferInfo()
                var inDone = false
                var buf = FloatArray(16384)
                var frames = 0L
                while (true) {
                    if (!inDone) {
                        val i = codec.dequeueInputBuffer(10_000)
                        if (i >= 0) {
                            val n = ex.readSampleData(codec.getInputBuffer(i)!!, 0)
                            if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                            else { codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                        }
                    }
                    val o = codec.dequeueOutputBuffer(info, 10_000)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val f = codec.outputFormat
                        rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        enc = if (raw) rawEnc else if (f.containsKey(MediaFormat.KEY_PCM_ENCODING)) f.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                    } else if (o >= 0) {
                        val bb = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                        bb.position(info.offset); bb.limit(info.offset + info.size)
                        val bytes = when (enc) {
                            AudioFormat.ENCODING_PCM_FLOAT, AudioFormat.ENCODING_PCM_32BIT -> 4
                            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
                            AudioFormat.ENCODING_PCM_8BIT -> 1
                            else -> 2
                        }
                        val n = info.size / bytes
                        if (buf.size < n) buf = FloatArray(n)
                        when (enc) {
                            AudioFormat.ENCODING_PCM_FLOAT -> bb.asFloatBuffer().get(buf, 0, n)
                            AudioFormat.ENCODING_PCM_32BIT -> { val s = bb.asIntBuffer(); for (k in 0 until n) buf[k] = s.get(k) / 2147483648f }
                            AudioFormat.ENCODING_PCM_24BIT_PACKED -> { val p = bb.position(); for (k in 0 until n) {
                                val i = p + k * 3   // little-endian, the top byte signed
                                buf[k] = ((bb.get(i).toInt() and 0xff) or ((bb.get(i + 1).toInt() and 0xff) shl 8) or (bb.get(i + 2).toInt() shl 16)) / 8388608f
                            } }
                            AudioFormat.ENCODING_PCM_8BIT -> { val p = bb.position(); for (k in 0 until n) buf[k] = ((bb.get(p + k).toInt() and 0xff) - 128) / 128f }
                            else -> { val s = bb.asShortBuffer(); for (k in 0 until n) buf[k] = s.get(k) / 32768f }
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (n > 0) block(buf, n, rate, ch)
                        frames += n / maxOf(ch, 1)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        if (maxSecs > 0 && frames >= maxSecs.toLong() * rate) break
                    }
                }
                codec.stop()
            } finally { codec.release() }
        } finally { ex.release() }
    }

    /** A 2-pole highpass at [f] Hz (ffmpeg's highpass=poles=2, Q 0.707), run twice, as on the PC. */
    private class HighPass(f: Double, rate: Int) {
        private val b0: Double; private val b1: Double; private val b2: Double; private val a1: Double; private val a2: Double
        init {
            val w = 2 * PI * f / rate; val alpha = kotlin.math.sin(w) / (2 * 0.707); val c = kotlin.math.cos(w); val a0 = 1 + alpha
            b0 = (1 + c) / 2 / a0; b1 = -(1 + c) / a0; b2 = (1 + c) / 2 / a0; a1 = -2 * c / a0; a2 = (1 - alpha) / a0
        }
        private var x1 = 0.0; private var x2 = 0.0; private var y1 = 0.0; private var y2 = 0.0
        fun run(x: Double): Double { val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2; x2 = x1; x1 = x; y2 = y1; y1 = y; return y }
    }

    /** (blocking) clipped: samples at full scale (0: none to speak of); peak in dBFS; fake: "" or why it isn't the hi-res it says. */
    fun quality(path: String, rate: Int, bits: Int): QualityResult {
        var peak = 0.0; var peakCount = 0L; var sum = 0.0; var n = 0L; var deep = false
        val hiRes = rate > 48000
        var hp: Array<Pair<HighPass, HighPass>>? = null; var hpSum = 0.0
        decode(path, 0) { buf, count, r, ch ->
            if (hiRes && hp == null) hp = Array(ch) { HighPass(21000.0, r) to HighPass(21000.0, r) }
            for (k in 0 until count) {
                val x = buf[k].toDouble(); val a = abs(x)
                if (a > peak + 1e-9) { peak = a; peakCount = 1 } else if (a >= peak - 1e-9) peakCount++
                sum += x * x
                if (bits >= 24 && !deep) { val v = Math.round(x * 8388608.0); if (v and 0xFF != 0L) deep = true }
                hp?.let { h -> val p = h[k % h.size]; val y = p.second.run(p.first.run(x)); hpSum += y * y }
            }
            n += count
        }
        if (n == 0L) return QualityResult()
        val peakDb = if (peak > 0) 20 * log10(peak) else null
        val rmsDb = if (sum > 0) 10 * log10(sum / n) else null
        val clipped = if (peakDb != null && peakDb >= -0.1 && peakCount >= 200) peakCount.toInt() else 0
        val fake = ArrayList<String>()
        if (bits >= 24 && !deep) fake += "16-bit music in a 24-bit file"
        if (hiRes && rmsDb != null) {
            val top = if (hpSum > 0) 10 * log10(hpSum / n) else -200.0
            if (top - rmsDb < -80) fake += "upsampled: nothing above 21 kHz in a ${"%.1f".format(rate / 1000.0).removeSuffix(".0")} kHz file"
        }
        return QualityResult(clipped, peakDb?.let { Math.round(it * 100) / 100.0 }, fake.joinToString(", "))
    }

    /** (blocking) [secs] seconds from the middle of a song (a minute, for Scan moods), in one channel at about [rate]
     *  samples a second, for Moods. Decoded a block at a time and averaged down as it goes, so only the small result is kept in memory.
     *  songSecs isn't needed here: the file says how long it is. */
    fun moodPcm(path: String, songSecs: Double, secs: Int, rate: Int): Pcm {
        var down: MonoDown? = null
        decode(path, secs, middle = true) { buf, count, r, ch ->
            val d = down ?: MonoDown(r, ch, rate, secs).also { down = it }
            if (!d.full) d.feed(buf, count)
        }
        return down?.result() ?: error("couldn't hear the song")
    }

    /** (blocking) (8.4.17) Gapless's silence cut: seconds of silence before the song's first sound and after its last,
     *  and its length ([GapTrimRules]). (8.4.20) The whole song, start to end, so only silence that runs to the very end
     *  counts: decoded a block at a time, only the loudest sample of each hundredth of a second kept. A song over
     *  [GapTrimRules.LONGEST_S] isn't cut. */
    fun silentEnds(path: String): GapTrimRules.Ends {
        var w: PeakWindows? = null
        val ok = runCatching {
            decode(path, GapTrimRules.LONGEST_S + 1) { buf, count, r, ch ->
                (w ?: PeakWindows(r, ch).also { w = it }).feed(buf, count)
            }
        }.isSuccess
        val win = w ?: return GapTrimRules.Ends(null, null)
        val peaks = win.result()
        if (!ok || peaks.isEmpty()) return GapTrimRules.Ends(null, null)
        val lead = GapTrimRules.leading(peaks)
        if (win.seconds > GapTrimRules.LONGEST_S) return GapTrimRules.Ends(lead, null)
        return GapTrimRules.Ends(lead, GapTrimRules.trailing(peaks), win.seconds)
    }

    private class Stopped : RuntimeException()

    /** (blocking) The whole song, start to end, for Moods' Full scan: decoded a block at a time and cut into windows
     *  (one channel, about [rate] samples a second), each heard and let go, so memory stays low however long the song
     *  is. null: it couldn't be heard, or [stop] said to stop (checked as it goes). */
    fun moodWhole(path: String, rate: Int, stop: () -> Boolean): SoundFeatures? {
        val song = WholeSong()
        var win: MonoWindows? = null
        try {
            decode(path, 0) { buf, count, r, ch ->
                if (stop()) throw Stopped()
                val w = win ?: MonoWindows(r, ch, rate, WholeSong.WINDOW) { song.add(it) }.also { win = it }
                w.feed(buf, count)
            }
        } catch (_: Stopped) { return null }
        val w = win ?: return null
        w.finish()
        return song.result()
    }

    /** (blocking) The whole song in one channel at [rate] samples a second, for auto-sync to listen to (LyricsAutoSync):
     *  decoded a block at a time and averaged down as it goes, ten seconds at a time kept. null: [stop] said to stop, or
     *  the song runs over [maxSecs]. [channel]: -1 all channels averaged, else only that one (the first is 0), for a song
     *  whose channels cancel its voice out when averaged (the voice flipped in one of them). */
    fun songPcm(path: String, rate: Int, maxSecs: Int, channel: Int = -1, stop: () -> Boolean): Pcm? {
        val parts = ArrayList<FloatArray>()
        var win: MonoWindows? = null
        var one = FloatArray(0)
        try {
            decode(path, 0) { buf, count, r, ch ->
                if (stop()) throw Stopped()
                val pick = if (channel < 0 || ch <= 1) -1 else channel.coerceAtMost(ch - 1)
                val w = win ?: MonoWindows(r, if (pick < 0) ch else 1, rate, 10) { parts += it.samples }.also { win = it }
                if (pick < 0) w.feed(buf, count)
                else {
                    val n = count / ch
                    if (one.size < n) one = FloatArray(n)
                    for (k in 0 until n) one[k] = buf[k * ch + pick]
                    w.feed(one, n)
                }
                if (w.heard > maxSecs) throw Stopped()
            }
        } catch (_: Stopped) { return null }
        val w = win ?: return null
        w.finish()
        val out = FloatArray(parts.sumOf { it.size })
        var at = 0
        for (p in parts) { p.copyInto(out, at); at += p.size }
        return Pcm(out, w.rate)
    }

    /** (blocking) A song's sound as AcoustID knows it: (its fingerprint, its length in seconds), from its first two minutes. */
    fun fingerprint(path: String, secs: Int): Pair<String, Int> {
        var cp: Chromaprint? = null
        var shorts = ShortArray(16384)
        decode(path, 120) { buf, count, r, ch ->
            val c = cp ?: Chromaprint(r, ch).also { cp = it }
            if (shorts.size < count) shorts = ShortArray(count)
            for (k in 0 until count) shorts[k] = Math.round(buf[k] * 32768f).coerceIn(-32768, 32767).toShort()
            c.feed(shorts, count)
        }
        val fp = cp?.finish() ?: ""
        if (fp.isEmpty()) error("couldn't hear the song")
        return fp to secs
    }
}

