package org.omarchy.music

/** The numbers in a song file's tags, read and written: the four bytes of each as its format has them (ID3's sizes are
 *  "syncsafe": 7 bits a byte). One place for every reader and writer of tags. */
internal object TagBytes {
    private fun u(b: ByteArray, i: Int) = b[i].toInt() and 0xff

    fun syncsafe(b: ByteArray, i: Int): Int = ((u(b, i) and 0x7f) shl 21) or ((u(b, i + 1) and 0x7f) shl 14) or ((u(b, i + 2) and 0x7f) shl 7) or (u(b, i + 3) and 0x7f)
    fun syncsafe(n: Int): ByteArray = byteArrayOf(((n shr 21) and 0x7f).toByte(), ((n shr 14) and 0x7f).toByte(), ((n shr 7) and 0x7f).toByte(), (n and 0x7f).toByte())

    /** Biggest byte first (negative past 2 GB: a size that can't be). */
    fun be32(b: ByteArray, i: Int): Int = (u(b, i) shl 24) or (u(b, i + 1) shl 16) or (u(b, i + 2) shl 8) or u(b, i + 3)
    fun be32(n: Int): ByteArray = byteArrayOf((n shr 24).toByte(), (n shr 16).toByte(), (n shr 8).toByte(), n.toByte())
    /** The same, never negative. */
    fun be32u(b: ByteArray, i: Int): Long = be32(b, i).toLong() and 0xffffffffL

    /** Smallest byte first, never negative. */
    fun le32(b: ByteArray, i: Int): Long = ((u(b, i + 3) shl 24) or (u(b, i + 2) shl 16) or (u(b, i + 1) shl 8) or u(b, i)).toLong() and 0xffffffffL
    fun le32(n: Long): ByteArray = byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte())

    /** How a tag's words are written, from the byte in front of them. */
    fun charset(enc: Int) = when (enc) { 1 -> Charsets.UTF_16; 2 -> Charsets.UTF_16BE; 3 -> Charsets.UTF_8; else -> Charsets.ISO_8859_1 }
    /** The words of a text frame, from the byte at from (its first byte says how they're written). */
    fun words(d: ByteArray, from: Int = 1): String = String(d, from, d.size - from, charset(d[0].toInt()))
}
