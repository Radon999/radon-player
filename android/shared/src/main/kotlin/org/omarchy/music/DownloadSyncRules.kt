package org.omarchy.music

/** (8.4.25, the owner's) Synced downloads: what a Sync or Compare songs brought over (each device's downloads, which
 *  the other then downloads from the streaming service), said plainly so nobody wonders where they went. */
object DownloadSyncRules {
    private fun songs(n: Int) = "%,d song%s".format(n, if (n != 1) "s" else "")

    /** Added to Compare songs' message: the other device's downloads now coming down here ("" none). */
    fun cameText(n: Int, from: String): String = if (n <= 0) "" else ". ${songs(n)} downloaded on $from now downloading here"

    /** Added to Compare songs' message on the phone: this phone's downloads the PC started ("" none). */
    fun wentText(n: Int, to: String): String = if (n <= 0) "" else ". ${songs(n)} downloaded here now downloading on $to"

    /** The Synced downloads line: what the last Sync or Compare songs brought, both ways where known. here: "this phone"
     *  or "this PC"; ago: when, in words ("2 h ago"); went: -1 when not known on this device. */
    fun line(came: Int, from: String, ago: String, went: Int, here: String): String {
        if (from.isEmpty()) return "Nothing yet: a Sync or Compare songs brings each device's downloads to the other"
        val inText = if (came > 0) "${songs(came)} downloaded on $from came to $here" else "no downloads came from $from to $here"
        val outText = when {
            went > 0 -> "; ${songs(went)} downloaded on $here went to $from"
            went == 0 -> "; none went from $here to $from"
            else -> ""
        }
        return "Last Sync or Compare songs ($ago): " + inText + outText
    }
}
