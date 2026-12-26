package org.omarchy.music

/** (8.4.57, the owner's: the app used a lot of battery) The dither's random numbers, made quickly. Every sample of the
 *  music takes two of them at each step that dithers, and Java's own Random does each with a locked update made for
 *  sharing between threads: a small cost a hundred thousand times a second, all day. This is the same triangular
 *  dither (two even random numbers, one taken from the other: -1 to 1, most often near 0), from a generator kept by
 *  one thread alone (xorshift). The sound is the same; only the work is less. */
class FastDither(seed: Long = System.nanoTime()) {
    private var s = if (seed == 0L) 0x2545F4914F6CDD1DL else seed
    private fun bits(): Long { var x = s; x = x xor (x shl 13); x = x xor (x ushr 7); x = x xor (x shl 17); s = x; return x }
    /** Evenly between 0 (in) and 1 (out). */
    fun uniform(): Double = (bits() ushr 11) * (1.0 / (1L shl 53))
    /** Triangular, between -1 and 1: one 16-bit step's dither. */
    fun next(): Double = uniform() - uniform()
}
