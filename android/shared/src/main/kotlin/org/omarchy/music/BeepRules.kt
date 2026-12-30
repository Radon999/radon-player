package org.omarchy.music

/** (9.2.1, the owner's: "I didn't hear the beep or the voice talking on the speaker… I would like hands-free to work with
 *  the DAC as well") The beep made as samples, for when Android's own tone can't be heard: with bit-perfect the app has
 *  the USB DAC to itself, and only what the app sends there is heard. And the rules for a sound put in while the music
 *  is paused on the DAC. Pure. */
object BeepRules {
    /** The beep: the DJ is listening. (how high in Hz, how many ms) */
    val LISTENING = listOf(1200 to 250)
    /** Two rising notes: done. (0 Hz: silence) */
    val DONE = listOf(1200 to 110, 0 to 50, 1600 to 140)
    /** Silence before it on a DAC: many take a moment to open up when the sound begins, and a short beep fell in it. */
    const val LEAD_MS = 150

    /** One channel of samples (-1..1) at [rate], each note eased in and out so it doesn't click. */
    fun samples(notes: List<Pair<Int, Int>>, rate: Int, leadMs: Int = 0, level: Double = 0.8): FloatArray {
        val out = ArrayList<FloatArray>()
        if (leadMs > 0) out += FloatArray(rate * leadMs / 1000)
        for ((hz, ms) in notes) {
            val n = rate * ms / 1000
            val edge = maxOf(1, rate / 200)
            out += FloatArray(n) { i ->
                if (hz == 0) 0f else {
                    val fade = minOf(1.0, i / edge.toDouble(), (n - 1 - i) / edge.toDouble())
                    (Math.sin(2 * Math.PI * hz * i / rate) * level * fade).toFloat()
                }
            }
        }
        val all = FloatArray(out.sumOf { it.size })
        var at = 0
        for (p in out) { p.copyInto(all, at); at += p.size }
        return all
    }

    /** How many frames of the song have been heard: while a voice or a beep has the DAC's stream, what had been heard
     *  before it ([before]), so its own length isn't counted as the song's. */
    fun songFrames(before: Long, played: Long, speaking: Boolean): Long = if (speaking) before else before + played

    /** A sound being mixed into music that has stopped flowing: given up on (and said on its own) once it has stood
     *  still for [stillMs]. Paused music won't flow again by itself, so it isn't waited for. */
    fun stopMixing(musicPlaying: Boolean, stillMs: Int): Boolean = stillMs > if (musicPlaying) 4000 else 60

    /** Whether the phone's volume is read now for the DAC: not while the app itself has the phone's sounds muted (the
     *  listening), when it reads 0 and the DJ's answer began in silence. Unless no volume is known yet. */
    fun readVolume(quieted: Boolean, known: Boolean): Boolean = !quieted || !known
}
