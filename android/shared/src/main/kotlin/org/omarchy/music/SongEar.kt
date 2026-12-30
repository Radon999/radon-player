package org.omarchy.music

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/** The new mood scan's ear (the owner's, 30 Dec 2026): 138 numbers about a whole song's sound, beside [SoundFeatures]'
 *  few: how loud each part of the range from deep to high is and how it moves, the colour of the sound, how much and how
 *  regularly the bass, the middle and the top jump (kicks, snares, hats), how drum-like and how noisy each part of the
 *  range is, and how much it changes from second to second. The mood model ([MoodModel]) was taught with exactly these,
 *  measured from the owner's own songs, so nothing here may be measured differently without teaching it again.
 *  Fed one channel at [RATE] samples a second ([feed]), a block at a time; only small numbers are kept. */
class SongEar {
    private val buf = FloatArray(N); private val hop = FloatArray(HOP); private var at = 0; private var filled = 0
    private val re = FloatArray(N); private val im = FloatArray(N)
    private val acc = DoubleArray(BANDS); private var inStep = 0
    private val big = DoubleArray(4); private var frames = 0L
    private val sec = ArrayList<DoubleArray>(PER_SEC)
    private val spec = Bytes(); private val rms = Bytes(); private val jump = Bytes(); private val drum = Bytes(); private val noise = Bytes()

    private class Bytes { var a = ByteArray(4096); var n = 0
        fun add(v: Int) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v.toByte() }
        fun at(i: Int) = a[i].toInt() and 0xFF }

    /** The next [count] samples (-1..1). */
    fun feed(x: FloatArray, count: Int) {
        for (i in 0 until count) {
            // (as 16-bit sound, which is what the model's songs were measured from)
            hop[at++] = round(x[i].toDouble() * 32768).coerceIn(-32768.0, 32767.0).toFloat() / 32768f
            if (at == HOP) { at = 0; frame() }
        }
    }

    private fun frame() {
        System.arraycopy(buf, HOP, buf, 0, N - HOP); System.arraycopy(hop, 0, buf, N - HOP, HOP)
        if (++filled < 2) return
        var sq = 0.0
        for (v in hop) sq += v * v
        for (i in 0 until N) { re[i] = (buf[i] * WIN[i]).toFloat(); im[i] = 0f }
        fft(re, im)
        val mag = if (sec.size < PER_SEC && spare.isNotEmpty()) spare.removeLast() else DoubleArray(BINS)
        for (k in 0 until BINS) mag[k] = sqrt((re[k] * re[k] + im[k] * im[k]).toDouble())
        for (b in 0 until BANDS) {
            var s = 0.0; var c = 0
            var k = LOW[b]; val to = minOf(maxOf(LOW[b] + 1, LOW[b + 2]), BINS)
            while (k < to) { s += mag[k] * mag[k]; c++; k++ }
            acc[b] += s / maxOf(1, c)
        }
        if (++inStep == STEP) {
            for (b in 0 until BANDS) { spec.add(db(acc[b] / STEP / 1000)); acc[b] = 0.0 }
            inStep = 0; rms.add(db(sq / HOP))
        }
        for (k in 0 until BINS) lg[k] = ln(1 + 100 * mag[k])
        for (e in 0 until 4) {
            var f = 0.0; var c = 0
            for (k in JUMP[e] until JUMP_TO[e]) { val d = lg[k] - was[k]; if (d > 0) f += d; c++ }
            big[e] = maxOf(big[e], 100 * f / maxOf(1, c))
        }
        if (frames % 2 == 1L) for (e in 0 until 4) { jump.add(minOf(15.0, round(1.5 * sqrt(big[e]))).toInt()); big[e] = 0.0 }
        System.arraycopy(lg, 0, was, 0, BINS)
        sec += mag; frames++
        if (sec.size == PER_SEC) { drums(); spare += sec; sec.clear() }
    }
    private val lg = DoubleArray(BINS); private val was = DoubleArray(BINS); private val spare = ArrayList<DoubleArray>()

    /** How drum-like (louder than its neighbours in time, and spread over the range) and how noisy 8 parts of the range are. */
    private fun drums() {
        val a = DoubleArray(8); val t = DoubleArray(8); val flat = DoubleArray(8); val lin = DoubleArray(8); val cnt = IntArray(8)
        val w9 = DoubleArray(9); val w17 = DoubleArray(17); val T = sec.size
        for (x in 2 until T step 5) { val here = sec[x]
            for (e in 0 until 8) {
                val k0 = DRUM[e]; val k1 = DRUM_TO[e]; val skip = maxOf(1, (k1 - k0) / 24)
                for (k in k0 until k1 step skip) {
                    for (i in 0 until 9) w9[i] = sec[(x + i - 4).coerceIn(0, T - 1)][k]
                    for (i in 0 until 17) w17[i] = here[(k + i - 8).coerceIn(0, BINS - 1)]
                    w9.sort(); w17.sort()
                    val h = w9[4] * w9[4]; val p = w17[8] * w17[8]; val v = here[k] * here[k]
                    t[e] += v; a[e] += v * p / (p + h + 1e-12); flat[e] += ln(v + 1e-10); lin[e] += v; cnt[e]++
                }
            }
        }
        for (e in 0 until 8) {
            drum.add(round(255 * minOf(1.0, a[e] / (t[e] + 1e-9))).toInt())
            noise.add(round(255 * minOf(1.0, exp(flat[e] / maxOf(1, cnt[e])) / (lin[e] / maxOf(1, cnt[e]) + 1e-10))).toInt())
        }
    }

    /** The song's numbers, in [NAMES]' order; null when there's too little of it (under ten seconds) to say anything. */
    fun numbers(): DoubleArray? {
        val n = rms.n
        if (n < 53) return null
        val s = Array(n) { i -> DoubleArray(BANDS) { b -> spec.at(i * BANDS + b) - 100.0 } }
        val r = DoubleArray(n) { rms.at(it) - 100.0 }
        val j = Array(4) { e -> DoubleArray(jump.n / 4) { val v = jump.at(it * 4 + e) / 1.5; v * v } }
        val d = Array(8) { e -> DoubleArray(drum.n / 8) { drum.at(it * 8 + e) / 255.0 } }
        val q = Array(8) { e -> DoubleArray(noise.n / 8) { noise.at(it * 8 + e) / 255.0 } }
        return numbers(s, r, j, d, q)
    }

    companion object {
        const val RATE = 22050
        private const val N = 1024; private const val HOP = 512; private const val BANDS = 40; private const val STEP = 8
        private const val BINS = N / 2 + 1; private const val PER_SEC = 43
        private val WIN = DoubleArray(N) { 0.5 - 0.5 * cos(2 * Math.PI * it / N) }
        private val COS = FloatArray(N / 2) { cos(-2 * Math.PI * it / N).toFloat() }
        private val SIN = FloatArray(N / 2) { sin(-2 * Math.PI * it / N).toFloat() }
        private fun mel(f: Double) = 2595 * log10(1 + f / 700)
        private fun hz(m: Double) = 700 * (10.0.pow(m / 2595) - 1)
        private val LOW = IntArray(BANDS + 2).also { lo -> val a = mel(30.0); val b = mel(11000.0)
            for (i in lo.indices) { lo[i] = round(hz(a + (b - a) * i / (BANDS + 1)) * N / RATE).toInt(); if (i > 0 && lo[i] <= lo[i - 1]) lo[i] = lo[i - 1] + 1 } }
        private val JUMP_HZ = intArrayOf(20, 150, 500, 2000, 11025)
        private val JUMP = IntArray(4) { maxOf(1, JUMP_HZ[it] * N / RATE) }
        private val JUMP_TO = IntArray(4) { minOf(BINS, JUMP_HZ[it + 1] * N / RATE) }
        private val DRUM_HZ = intArrayOf(20, 80, 160, 320, 640, 1280, 2560, 5120, 11025)
        private val DRUM = IntArray(8) { maxOf(1, DRUM_HZ[it] * N / RATE) }
        private val DRUM_TO = IntArray(8) { minOf(BINS, maxOf(DRUM[it] + 1, DRUM_HZ[it + 1] * N / RATE)) }

        private fun db(p: Double) = round(10 * log10(p + 1e-12) + 100).coerceIn(0.0, 127.0).toInt()   // a dB a step

        private fun fft(re: FloatArray, im: FloatArray) {
            var j = 0
            for (i in 1 until N) { var bit = N shr 1; while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }; j = j xor bit
                if (i < j) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t } }
            var len = 2
            while (len <= N) { val h = len / 2; val st = N / len
                var i = 0
                while (i < N) {
                    for (k in 0 until h) { val wr = COS[k * st]; val wi = SIN[k * st]; val p = i + k; val q = p + h
                        val tr = re[q] * wr - im[q] * wi; val ti = re[q] * wi + im[q] * wr
                        re[q] = re[p] - tr; im[q] = im[p] - ti; re[p] += tr; im[p] += ti }
                    i += len
                }
                len = len shl 1
            }
        }

        /** Every number's name, in order: b, bs, bq: how loud a tenth of the range is, how it varies, how fast it moves;
         *  c: the colour of the sound; j: jumps; dr, ds, no: drum-likeness, how it varies, noise. */
        val NAMES: List<String> = ArrayList<String>().apply {
            this += listOf("loud", "rms_m", "rms_s", "rms_lo")
            for (i in 0 until 40 step 4) this += listOf("b$i", "bs$i", "bq$i")
            for (i in 0 until 14) this += listOf("c${i}_m", "c${i}_s", "cd$i")
            this += listOf("cen_m", "cen_s", "cenm_m", "cenm_s", "cenm_lo", "cenm_hi", "flat_m", "flat_s")
            for (n in listOf("low", "lomid", "mid", "high")) this += listOf("j${n}_m", "j${n}_s", "jp$n", "jr$n", "jpu$n")
            this += listOf("jall_m", "jall_s", "pulse", "pbpm", "hits")
            for (i in 0 until 8) this += listOf("dr$i", "ds$i", "no$i")
            this += listOf("bump", "bumpr", "pr", "pc", "ps")
        }

        private val CF = DoubleArray(BANDS) { hz(mel(30.0) + (mel(11000.0) - mel(30.0)) * (it + 1) / 41) }
        private val DCT = Array(14) { i -> DoubleArray(BANDS) { k -> cos(Math.PI * i * (k + 0.5) / 40) } }
        private fun mean(x: DoubleArray) = x.sum() / maxOf(1, x.size)
        private fun sd(x: DoubleArray): Double { val m = mean(x); var s = 0.0; for (v in x) s += (v - m) * (v - m); return sqrt(s / maxOf(1, x.size)) }
        private fun moves(x: DoubleArray): Double { var s = 0.0; for (i in 1 until x.size) s += abs(x[i] - x[i - 1]); return s / maxOf(1, x.size - 1) }
        private fun pct(x: DoubleArray, p: Double): Double { val o = x.sortedArray(); val at = p / 100 * (o.size - 1); val i = at.toInt()
            return if (i + 1 >= o.size) o.last() else o[i] + (o[i + 1] - o[i]) * (at - i) }
        private const val FS = RATE / 512.0
        /** How regular the jumps are at any tempo from 50 to 200 BPM (0–1), and that tempo. */
        private fun pulse(e: DoubleArray): Pair<Double, Double> {
            val fps = FS / 2; val m = mean(e); val n = e.size; val x = DoubleArray(n) { e[it] - m }
            fun at(l: Int): Double { var s = 0.0; for (i in 0 until n - l) s += x[i] * x[i + l]; return s }
            val a0 = at(0) + 1e-9; val from = (fps * 60 / 200).toInt(); val to = minOf(n - 1, (fps * 60 / 50).toInt())
            if (to - from + 1 < 3) return 0.0 to 0.0
            var best = Double.NEGATIVE_INFINITY; var l = from
            for (i in from..to) { val v = at(i); if (v > best) { best = v; l = i } }
            return best / a0 to 60 * fps / l
        }
        private fun peaks(x: DoubleArray, over: Double): Int { var c = 0; for (i in 1 until x.size - 1) if (x[i] > over && x[i] >= x[i - 1] && x[i] > x[i + 1]) c++; return c }

        fun numbers(s: Array<DoubleArray>, r: DoubleArray, j: Array<DoubleArray>, d: Array<DoubleArray>, q: Array<DoubleArray>): DoubleArray {
            val o = ArrayList<Double>(NAMES.size)
            val top = r.max(); var on = r.indices.filter { r[it] > top - 45 }
            if (on.size < 20) on = r.indices.toList()
            val a = Array(on.size) { s[on[it]] }; val rr = DoubleArray(on.size) { r[on[it]] }
            val p = Array(a.size) { i -> DoubleArray(BANDS) { 10.0.pow(a[i][it] / 10) } }
            val tot = DoubleArray(a.size) { p[it].sum() + 1e-9 }; val all = tot.sum()
            o += 10 * log10(rr.sumOf { 10.0.pow(it / 10) } / rr.size); o += mean(rr); o += sd(rr); o += pct(rr, 10.0) - pct(rr, 90.0)
            for (i in 0 until 40 step 4) {
                val lv = DoubleArray(a.size) { t -> (a[t][i] + a[t][i + 1] + a[t][i + 2] + a[t][i + 3]) / 4 }
                o += log10(p.sumOf { it[i] + it[i + 1] + it[i + 2] + it[i + 3] } / all + 1e-7); o += sd(lv); o += moves(lv)
            }
            for (i in 0 until 14) { val c = DoubleArray(a.size) { t -> var v = 0.0; for (k in 0 until BANDS) v += a[t][k] * DCT[i][k]; v / 40 }
                o += mean(c); o += sd(c); o += moves(c) }
            val cen = DoubleArray(a.size) { t -> var v = 0.0; for (k in 0 until BANDS) v += p[t][k] * CF[k]; v / tot[t] }
            val cm = DoubleArray(a.size) { t -> var v = 0.0; var w = 0.0; for (k in 0 until BANDS) { val g = sqrt(p[t][k]); v += g * CF[k]; w += g }; v / w }
            o += mean(cen); o += sd(cen); o += mean(cm); o += sd(cm); o += pct(cm, 15.0); o += pct(cm, 85.0)
            val flat = DoubleArray(a.size) { t -> a[t].sum() / 40 - 10 * log10(p[t].sum() / 40 + 1e-12) }
            o += mean(flat); o += sd(flat)
            val fps = FS / 2; val jm = DoubleArray(4); val jp = DoubleArray(4)
            for (e in 0 until 4) { val x = j[e]; jm[e] = mean(x); val sx = sd(x); jp[e] = pct(x, 95.0)
                o += jm[e]; o += sx; o += jp[e]; o += peaks(x, jm[e] + sx) / (x.size / fps); o += pulse(x).first }
            val ja = DoubleArray(j[0].size) { j[0][it] + j[1][it] + j[2][it] + j[3][it] }; val jam = mean(ja); val jas = sd(ja); val pu = pulse(ja)
            o += jam; o += jas; o += pu.first; o += pu.second; o += peaks(ja, jam + 0.5 * jas) / (ja.size / fps)
            for (e in 0 until 8) { o += mean(d[e]); o += sd(d[e]); o += mean(q[e]) }
            o += jm[0] - jm[3]; o += jp[0] / (jp[3] + 1)
            // From one stretch of eight seconds to the next: how far apart its loud and soft ones are, how much its sound changes
            val k = 43; val n = maxOf(1, s.size / k)
            val st = Array(n) { g -> DoubleArray(BANDS) { b -> var v = 0.0; val to = minOf(s.size, (g + 1) * k); for (t in g * k until to) v += s[t][b]; v / (to - g * k) } }
            val lv = DoubleArray(n) { st[it].sum() / 40 }
            o += pct(lv, 90.0) - pct(lv, 10.0)
            o += if (n > 1) { var v = 0.0; for (g in 1 until n) for (b in 0 until BANDS) v += abs(st[g][b] - st[g - 1][b]); v / ((n - 1) * BANDS) } else 0.0
            o += (0 until BANDS).sumOf { b -> sd(DoubleArray(n) { st[it][b] }) } / BANDS
            return DoubleArray(o.size) { i -> o[i].takeIf { it.isFinite() } ?: 0.0 }
        }
    }
}
