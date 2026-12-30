package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** (The owner's, 30 Dec 2026: a lyrics card's visualizer "extremely choppy and seemingly not timed correctly") What the bars
 *  of a clip do: a kick twice a second over a held chord with a hiss between, eased as the visualizers ease (VisState.step). */
class ClipBeatTest {
    private val rate = 44100; private val secs = 8.0
    private val beats = (1..14).map { it * 0.5 }
    private val sound = FloatArray((rate * secs).toInt()).also { x ->
        val rnd = java.util.Random(3)
        for (i in x.indices) { val t = i.toDouble() / rate; x[i] = (0.06 * sin(2 * PI * 220 * t) + 0.05 * sin(2 * PI * 330 * t) + 0.04 * sin(2 * PI * 880 * t)).toFloat() + 0.01f * rnd.nextGaussian().toFloat() }
        for (b in beats) { val at = (b * rate).toInt(); for (k in 0 until rate / 4) if (at + k < x.size) x[at + k] += (0.6 * exp(-k / (0.07 * rate)) * sin(2 * PI * 60 * k / rate)).toFloat() }
        for (b in 0..31) { val at = (b * 0.25 * rate).toInt(); for (k in 0 until rate / 12) if (at + k < x.size) x[at + k] += (0.15 * exp(-k / (0.02 * rate)) * rnd.nextGaussian()).toFloat() }
    }
    /** The bars at each picture. */
    private fun bars(fps: Int, first: (List<FloatArray>) -> List<FloatArray> = { it }): List<FloatArray> {
        val steps = 60 / fps; val now = FloatArray(Spectrum.BANDS); val up = 1 - 0.3f; val down = 1 - 0.7f
        return first(Spectrum.levels(sound.size, rate, fps, secs) { sound[it] }).map { want ->
            repeat(steps) { for (b in now.indices) now[b] += (want[b] - now[b]) * (if (want[b] > now[b]) up else down) }; now.copyOf() }
    }

    @Test fun theyMoveSmoothlyAndDontTremble() {
        val v = bars(ClipRules.movingFps(true)); assertEquals(480, v.size)
        val jumps = (1 until v.size).map { i -> v[i].indices.maxOf { abs(v[i][it] - v[i - 1][it]) } }.sorted()
        assertTrue("from one picture to the next, nine times in ten: ${jumps[jumps.size * 9 / 10]}", jumps[jumps.size * 9 / 10] < 0.2f)
        var back = 0
        for (b in 0 until Spectrum.BANDS) for (i in 2 until v.size) { val a = v[i - 1][b] - v[i - 2][b]; val c = v[i][b] - v[i - 1][b]
            if (abs(a) > 0.03f && abs(c) > 0.03f && sign(a) != sign(c)) back++ }
        val each = back / Spectrum.BANDS.toDouble() / secs
        assertTrue("up one picture and down the next, times a second for a bar: $each", each < 0.3)
    }

    @Test fun aKickShowsAsItIsHeard() {
        for (fps in listOf(60, 30)) {
            val v = bars(fps); val low = v.map { (it[0] + it[1] + it[2] + it[3]) / 4 }
            val late = beats.map { b -> val from = ((b - 0.1) * fps).toInt(); val part = low.subList(from, from + fps / 4); val half = (part.min() + part.max()) / 2
                (from + part.indexOfFirst { it > half }) / fps.toDouble() - b }
            assertTrue("$fps a second: ${late.map { (it * 1000).toInt() }} ms", abs(late.average()) < 0.02 && late.all { abs(it) < 0.036 })
        }
    }

    /** (9.2.2: "when I share it to Facebook, it's still a little choppy") Half the pictures left out, and each two of the sixty blended. */
    @Test fun oneMadeForFacebookGoesLessFarBetweenPictures() {
        fun leap(x: List<FloatArray>) = (1 until x.size).map { i -> x[i].indices.maxOf { abs(x[i][it] - x[i - 1][it]) } }.sorted().let { it[it.size * 98 / 100] }
        fun half(x: List<FloatArray>) = x.chunked(2).map { (a, b) -> FloatArray(a.size) { (a[it] + b[it]) / 2 } }
        val whole = bars(60); val made = half(bars(60) { Spectrum.spread(it) }); assertEquals(240, made.size)
        val left = (0..1).map { ph -> leap(whole.filterIndexed { i, _ -> i % 2 == ph }) }.average()
        assertTrue("its biggest leaps ${leap(made)}, with half left out $left, at 60 ${leap(whole)}", leap(made) < left * 0.65 && leap(made) < leap(whole) * 1.1)
        // still tall, and still on the beat
        fun low(x: List<FloatArray>) = x.map { (it[0] + it[1] + it[2] + it[3]) / 4 }
        fun tall(x: List<Float>, fps: Int) = beats.map { b -> x.subList(((b - 0.1) * fps).toInt(), ((b + 0.2) * fps).toInt()).let { it.max() - it.min() } }.average()
        assertTrue("${tall(low(made), 30)} of ${tall(low(whole), 60)}", tall(low(made), 30) > tall(low(whole), 60) * 0.85)
        val v = low(made); val late = beats.map { b -> val from = ((b - 0.1) * 30).toInt(); val part = v.subList(from, from + 7); val mid = (part.min() + part.max()) / 2; (from + part.indexOfFirst { it > mid }) / 30.0 - b }
        assertTrue("${late.map { (it * 1000).toInt() }} ms", abs(late.average()) < 0.02)
    }
    @Test fun aVideoWhoseSoundComesLateHasItsBarsAsLate() {
        val late = 0.05; fun at(l: Double) = Spectrum.levels(sound.size, rate, 60, secs, l) { sound[it] }
        val a = at(0.0); val b = at(late); for (i in 30 until 400) for (k in 0 until Spectrum.BANDS) assertEquals(a[i][k], b[i + 3][k], 0.001f)
    }
}
