package org.omarchy.music

/** (8.4.57, the owner's: "a second drop-down… stream quality for mobile data, and the one we have now would be stream
 *  quality for Wi-Fi… it shouldn't auto set it") Two stream qualities, each picked by you: one for Wi-Fi and one for
 *  mobile data. Until the mobile one is picked it is the Wi-Fi one, so nothing changes by itself. Pure. */
object StreamQualityRules {
    const val MOBILE = "stream_quality_mobile"
    val NAMES = linkedMapOf("aac" to "320 kbps", "flac16" to "FLAC 16-bit", "flac24" to "FLAC 24-bit")

    /** The mobile-data quality: the one picked, else the Wi-Fi one. */
    fun mobile(picked: String, wifi: String): String = picked.takeIf { it in NAMES } ?: wifi
    /** The quality to stream in now: on mobile data ([metered]) the mobile one, else the Wi-Fi one. */
    fun now(wifi: String, mobilePicked: String, metered: Boolean): String = if (metered) mobile(mobilePicked, wifi) else wifi

    private fun rank(q: String) = when (q) { "aac" -> 0; "flac16" -> 1; else -> 2 }
    /** Whether a kept copy fetched when [had] was the quality asked for will do now that [want] is: it was asked for
     *  at least as good (a hi-res copy kept from Wi-Fi plays on mobile data, costing nothing; a 320 kbps one kept from
     *  mobile data isn't played on Wi-Fi with hi-res picked). A copy from before this was noted ("") will do. */
    fun goodEnough(had: String, want: String): Boolean = had.isEmpty() || rank(had) >= rank(want)
}
