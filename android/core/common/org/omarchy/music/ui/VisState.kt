@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package org.omarchy.music.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import org.omarchy.music.Music
import org.omarchy.music.Remote
import org.omarchy.music.Spectrum
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// The visualizer's state from frame to frame: levels, sparks, rings, stars.

/** What the drawing works from: the levels eased frame to frame, the peaks, a short history (Terrain and Spectrogram),
 *  and the sparks and rings that the bass sets off (Particles, Pulse). Moved on by step() once a frame. */
class VisState {
    val levels = FloatArray(Spectrum.BANDS)
    val peaks = FloatArray(Spectrum.BANDS)
    val hist = Array(HIST) { FloatArray(Spectrum.BANDS) }
    private var head = 0
    private var histAcc = 0f
    var phase = 0f                              // seconds since it started, for things that drift
        private set
    var bass = 0f                               // the bass's level now
        private set
    private var bassSlow = 0f
    /** How far the music rises above its own quiet moments: what moves in a song whose bass is always at the top. */
    val lift = org.omarchy.music.LevelLift(Spectrum.BANDS)
    private var cool = 0f
    private var sinceLoud = 99f
    private var ambient = 0f
    // The sparks, around the middle, in units of half the smaller side.
    val px = FloatArray(MAXP); val py = FloatArray(MAXP); val vx = FloatArray(MAXP); val vy = FloatArray(MAXP)
    val life = FloatArray(MAXP); val pr = FloatArray(MAXP); val ph = FloatArray(MAXP)
    private var nextP = 0
    // The rings, as a part of half the smaller side, and how strong each still is.
    val ringR = FloatArray(MAXR); val ringA = FloatArray(MAXR)
    private var nextR = 0
    private val rnd = kotlin.random.Random(7)
    /** Ticks each frame something moved: the drawing reads it, so it's drawn again. */
    var frame by mutableIntStateOf(0)

    // The beat: how long since the bass last kicked, and how hard (Fireworks).
    var sinceBeat = 99f
        private set
    /** Turns, faster with the bass (Galaxy, Vinyl, Kaleidoscope, Flower, Tunnel, XY scope); radians. */
    var spin = 0f
        private set
    /** How far the Tunnel has flown (its rings use the part after the point). */
    var travel = 0f
        private set
    /** How fast the stars fly now (Starfield). */
    var warp = 0f
        private set
    // Starfield's stars: their direction, distance out (0 the middle … 1.5 past the corners) and colour.
    val sa = FloatArray(STARS); val sd = FloatArray(STARS); val st = FloatArray(STARS)
    // Fireworks' sparks: their burst's middle (0 … 1 across and down), how far out from it and how fast (in the
    // smaller side), how much life is left, their colour.
    val fox = FloatArray(MAXF); val foy = FloatArray(MAXF); val fdx = FloatArray(MAXF); val fdy = FloatArray(MAXF)
    val fvx = FloatArray(MAXF); val fvy = FloatArray(MAXF); val fl = FloatArray(MAXF); val fc = FloatArray(MAXF)
    private var nextF = 0
    private var fwQuiet = 0f
    // Rain's drops: across (0 … 1), down (0 … 1 the ground), speed, colour, alive (> 0), splash time left (> 0: splashing).
    val rx = FloatArray(MAXD); val ry = FloatArray(MAXD); val rv = FloatArray(MAXD); val rt = FloatArray(MAXD)
    val rl = FloatArray(MAXD); val rs = FloatArray(MAXD)
    private var nextD = 0
    // Bubbles: across, down (1 the bottom), rising speed, size (0 … 1), colour, life (1; less while popping).
    val bx = FloatArray(MAXB); val by = FloatArray(MAXB); val bv = FloatArray(MAXB); val br = FloatArray(MAXB)
    val bt = FloatArray(MAXB); val bl = FloatArray(MAXB)
    private var nextB = 0
    /** Code rain: each column's falling head (0 the top … 1 the bottom). */
    val mHead = FloatArray(MCOLS)
    /** Heartbeat's trace, a ring of samples (ecgHead the newest), -0.4 … 1. */
    val ecg = FloatArray(ECG)
    var ecgHead = 0
        private set
    private var ecgAcc = 0f
    private var ecgAge = 9f
    private var ecgAmp = 0f

    init {
        for (i in 0 until STARS) { sa[i] = rnd.nextFloat() * VIS_TAU; sd[i] = 0.02f + rnd.nextFloat() * 1.4f; st[i] = rnd.nextFloat() }
        for (i in 0 until MCOLS) mHead[i] = rnd.nextFloat() * 1.5f
    }

    /** A burst of fireworks somewhere in the top half; power 0 … 1. */
    private fun burst(power: Float) {
        val cx = 0.15f + rnd.nextFloat() * 0.7f
        val cy = 0.15f + rnd.nextFloat() * 0.4f
        val hue = rnd.nextFloat()
        repeat(14 + (power * 22).toInt()) {
            val i = nextF; nextF = (nextF + 1) % MAXF
            val a = rnd.nextFloat() * VIS_TAU
            val v = (0.25f + 0.25f * power) * (0.55f + rnd.nextFloat() * 0.45f)
            fox[i] = cx; foy[i] = cy; fdx[i] = 0f; fdy[i] = 0f
            fvx[i] = cos(a) * v; fvy[i] = sin(a) * v
            fl[i] = 1f; fc[i] = (hue + rnd.nextFloat() * 0.15f) % 1f
        }
    }

    /** The heart monitor's shape a seconds after a beat: a small dip, the tall spike, a dip under, then a low bump. */
    private fun heart(a: Float): Float = when {
        a < 0.02f -> -0.12f * a / 0.02f
        a < 0.05f -> -0.12f + 1.12f * (a - 0.02f) / 0.03f
        a < 0.09f -> 1f - 1.35f * (a - 0.05f) / 0.04f
        a < 0.12f -> -0.35f + 0.35f * (a - 0.09f) / 0.03f
        a < 0.22f -> 0f
        a < 0.38f -> 0.25f * sin((a - 0.22f) / 0.16f * PI.toFloat())
        else -> 0f
    }

    /** Moves on the newer styles' own things: stars, fireworks, rain, bubbles, code rain, the heart trace. True while any still moves. */
    private fun stepMore(dt: Float, k: Float, loud: Float, beat: Boolean): Boolean {
        spin += dt * (0.25f + bass * 1.8f)
        if (spin > 1000f * VIS_TAU) spin -= 1000f * VIS_TAU   // kept small (by whole turns) so it stays precise
        travel += dt * (0.12f + bass * 0.9f + loud * 0.15f)
        if (travel > 1000f) travel -= 1000f
        warp = 0.06f + bass * 1.4f + loud * 0.25f
        for (i in 0 until STARS) {
            sd[i] += dt * warp * (0.08f + sd[i]) * 1.6f
            if (sd[i] > 1.5f) { sd[i] = 0.01f + rnd.nextFloat() * 0.12f; sa[i] = rnd.nextFloat() * VIS_TAU; st[i] = rnd.nextFloat() }
        }
        // Fireworks: a burst on each beat, and now and then while it's loud with no clear beat.
        fwQuiet += dt
        if (beat) { fwQuiet = 0f; burst(bass) }
        else if (fwQuiet > 1.4f && loud > 0.25f) { fwQuiet = 0f; burst(loud * 0.5f) }
        var alive = false
        val drag = 0.97f.pow(k)
        for (i in 0 until MAXF) if (fl[i] > 0f) {
            fvy[i] += 0.3f * dt
            fvx[i] *= drag; fvy[i] *= drag
            fdx[i] += fvx[i] * dt; fdy[i] += fvy[i] * dt
            fl[i] -= dt * 0.75f
            alive = true
        }
        // Rain: each pair of bands drops more often the louder it is.
        val n = levels.size
        if (!Music.paused) for (g in 0 until n / 2) {
            val v = max(levels[g * 2], levels[g * 2 + 1])
            if (rnd.nextFloat() < v * v * dt * 6f) {
                val i = nextD; nextD = (nextD + 1) % MAXD
                rx[i] = (g + 0.2f + rnd.nextFloat() * 0.6f) / (n / 2); ry[i] = -0.1f
                rv[i] = 0.9f + v * 0.9f + rnd.nextFloat() * 0.3f; rt[i] = g / (n / 2 - 1f)
                rl[i] = 1f; rs[i] = 0f
            }
        }
        for (i in 0 until MAXD) if (rl[i] > 0f) {
            alive = true
            if (rs[i] > 0f) { rs[i] -= dt; if (rs[i] <= 0f) rl[i] = 0f }
            else { ry[i] += rv[i] * dt; if (ry[i] >= 1f) { ry[i] = 1f; rs[i] = SPLASH } }
        }
        // Bubbles: from twelve spots along the bottom, more and bigger the louder their bands.
        if (!Music.paused) for (g in 0 until 12) {
            val per = n / 12
            var v = 0f
            for (b in g * per until (g + 1) * per) v += levels[b]
            v /= per
            if (rnd.nextFloat() < v * v * dt * 2.2f) {
                val i = nextB; nextB = (nextB + 1) % MAXB
                bx[i] = (g + 0.2f + rnd.nextFloat() * 0.6f) / 12f; by[i] = 1.05f
                bv[i] = 0.12f + 0.25f * v + rnd.nextFloat() * 0.08f; br[i] = 0.25f + 0.75f * v; bt[i] = g / 11f; bl[i] = 1f
            }
        }
        for (i in 0 until MAXB) if (bl[i] > 0f) {
            by[i] -= bv[i] * dt
            if (by[i] < 0.02f) bl[i] -= dt * 4f   // pops right at the top (8.1: it was a little below it)
            alive = true
        }
        // Code rain: each column's head falls faster the louder its bands, and starts again at the top.
        for (cI in 0 until MCOLS) {
            val per = n / MCOLS
            var v = 0f
            for (b in cI * per until (cI + 1) * per) v = max(v, levels[b])
            mHead[cI] += dt * (0.2f + v * 1.6f)
            if (mHead[cI] > 1.9f) mHead[cI] = -rnd.nextFloat() * 0.3f
        }
        // Heartbeat: a beat for each kick; a calm one about each second while the music has no clear kick.
        ecgAge += dt
        if (beat) { ecgAge = 0f; ecgAmp = 0.55f + 0.45f * bass }
        else if (ecgAge > 1.1f && loud > 0.03f) { ecgAge = 0f; ecgAmp = 0.3f + 0.4f * loud }
        ecgAcc += dt
        while (ecgAcc >= ECG_STEP) {
            ecgAcc -= ECG_STEP
            ecgHead = (ecgHead + 1) % ECG
            ecg[ecgHead] = heart((ecgAge - ecgAcc).coerceAtLeast(0f)) * ecgAmp + (rnd.nextFloat() - 0.5f) * 0.05f * loud
        }
        return alive
    }

    /** The levels age frames ago (0: the newest kept). */
    fun row(age: Int): FloatArray = hist[((head - age) % HIST + HIST) % HIST]
    /** How far towards the next history row we are (0 … 1), for a smooth scroll. */
    val histFrac: Float get() = (histAcc / HIST_STEP).coerceIn(0f, 1f)

    private fun spark(speed: Float) {
        val i = nextP; nextP = (nextP + 1) % MAXP
        val a = rnd.nextFloat() * 2f * PI.toFloat()
        val v = speed * (0.45f + rnd.nextFloat() * 0.75f)
        px[i] = cos(a) * 0.12f; py[i] = sin(a) * 0.12f
        vx[i] = cos(a) * v; vy[i] = sin(a) * v
        life[i] = 1f; pr[i] = rnd.nextFloat(); ph[i] = rnd.nextFloat()
    }

    /** Moves everything on by dt seconds towards the spectrum heard; true while anything still moves. */
    fun step(target: FloatArray, paused: Boolean, dt: Float): Boolean {
        val k = dt * 60f   // the easing was tuned at 60 frames a second
        val up = 1f - 0.3f.pow(k)
        val down = 1f - 0.7f.pow(k)
        var moving = false
        var loud = 0f
        val n = min(levels.size, target.size)
        for (b in 0 until n) {
            val want = if (paused) 0f else target[b]
            val have = levels[b]
            // Android hands over ~20 spectra a second: rise most of the way at once, fall quickly, eased between.
            val new = if (want > have) have + (want - have) * up else have - (have - want) * down
            if (abs(new - have) > 0.002f) moving = true
            levels[b] = new
            loud = max(loud, new)
            peaks[b] = if (new >= peaks[b]) new else max(0f, peaks[b] - 0.45f * dt)
        }
        lift.step(levels, dt)
        phase += dt
        sinceLoud = if (loud > 0.01f) 0f else sinceLoud + dt
        histAcc += dt
        if (histAcc >= HIST_STEP) {
            histAcc = if (histAcc > HIST_STEP * 3) 0f else histAcc - HIST_STEP
            head = (head + 1) % HIST
            levels.copyInto(hist[head])
        }
        // The bass: a kick is a jump above its recent average.
        bass = (levels[0] + levels[1] + levels[2] + levels[3]) / 4f
        bassSlow += (bass - bassSlow) * (1f - 0.92f.pow(k))
        cool -= dt
        sinceBeat += dt
        val beat = bass > bassSlow + 0.07f && bass > 0.22f && cool <= 0f
        if (beat) {
            cool = 0.14f
            sinceBeat = 0f
            repeat(8 + (24 * bass).toInt()) { spark(0.9f + bass * 1.4f) }
            ringR[nextR] = 0.12f; ringA[nextR] = 0.6f + 0.4f * bass; nextR = (nextR + 1) % MAXR
        }
        ambient += loud * dt * 22f
        while (ambient >= 1f) { ambient -= 1f; spark(0.25f) }
        var alive = false
        val drag = 0.975f.pow(k)
        for (i in 0 until MAXP) if (life[i] > 0f) {
            px[i] += vx[i] * dt; py[i] += vy[i] * dt
            vx[i] *= drag; vy[i] *= drag
            life[i] -= dt * 0.8f
            alive = true
        }
        for (i in 0 until MAXR) if (ringA[i] > 0f) {
            ringR[i] += dt * 0.55f; ringA[i] -= dt * 0.7f
            alive = true
        }
        if (stepMore(dt, k, loud, beat)) alive = true
        return moving || alive || sinceLoud < HIST * HIST_STEP + 0.5f
    }

    companion object {
        const val HIST = 64              // rows of history kept
        const val HIST_STEP = 1f / 30f   // one row every 1/30 s: about 2 seconds of history
        const val MAXP = 160             // sparks at once at most
        const val MAXR = 8               // rings at once at most
        const val STARS = 110            // Starfield's stars
        const val MAXF = 200             // fireworks' sparks at once at most
        const val MAXD = 140             // raindrops at once at most
        const val MAXB = 56              // bubbles at once at most
        const val MCOLS = 24             // Code rain's columns
        const val ECG = 160              // Heartbeat's samples across
        const val ECG_STEP = 1f / 70f    // one sample every 1/70 s: about 2.3 seconds across
        const val SPLASH = 0.35f         // how long a raindrop's splash lasts, seconds
    }
}

/** The spectrum, eased frame by frame into a VisState for drawing (null: the visualizer isn't allowed, or isn't there). */
@Composable
fun rememberVis(on: Boolean, failed: (String) -> Unit = {}): VisState? {
    val target = rememberSpectrum(on, failed) ?: return null
    val s = remember { VisState() }
    LaunchedEffect(target) {
        var last = 0L
        while (true) {
            // (asked for frames while paused too: the player is paused for a moment between songs, and a scene that rested
            // then stood still at every skip: 8.4.8, the owner's)
            withFrameNanos { now ->
                val dt = if (last == 0L) 1f / 60f else ((now - last) / 1e9f).coerceIn(0.001f, 0.1f)
                last = now
                val paused = if (org.omarchy.music.Remote.active) org.omarchy.music.Remote.status.paused else Music.paused
                if (s.step(target, paused, dt)) s.frame++
            }
        }
    }
    return s
}

/** Draws a style. backdrop: behind Now playing (no solid backgrounds or faint unlit parts, everything to the bottom edge). */
/** How much farther Starfield's stars fly than its area's half diagonal: Now playing's full screen sets it so they reach
 *  every edge of the screen from the cover's middle, wherever the cover is. */
var starReach: Float by PerThread(1f)
