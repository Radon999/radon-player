package org.omarchy.music

/** 8.3: beside the song's format on Now playing ("FLAC 24-bit/48 kHz"), "Bit-perfect - " and the DAC's name while the
 *  song really is going out bit-perfect. Never said when it is not: the phone's own words for what bit-perfect is doing
 *  ([note]) have to say so. The PC has no such words; there, bit-perfect on is what is known. */
object BitPerfectMarkRules {
    fun mark(now: Boolean, phone: Boolean, note: String, device: String): String? {
        if (!now) return null
        if (phone && !(note.startsWith("Bit-perfect") && "stopped" !in note)) return null
        val name = device.trim()
        return if (name.isEmpty()) "Bit-perfect" else "Bit-perfect - $name"
    }
}
