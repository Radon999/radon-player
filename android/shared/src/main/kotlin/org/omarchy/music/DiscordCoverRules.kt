package org.omarchy.music

/** (9.1.6, the owner's: "would it be possible to make it to where it did [use the file's cover], so that it's never
 *  missing album covers on Discord?") Discord shows only pictures that are on the web. A song whose cover isn't there
 *  (an unreleased one) has the cover in its file put on [SITE], which deletes it again after a few hours, and Discord
 *  is given that address. Off until it's turned on, on each device by itself. */
object DiscordCoverRules {
    /** The switch: this device's own (as everything "discord…"), and never turned on by another device's backup. */
    const val PREF = "discord_cover_upload"
    const val NAME = "Upload covers for Discord"
    const val SITE = "uguu.se"
    const val UPLOAD = "https://uguu.se/upload"

    /** How big the picture sent is at most, across: enough for Discord, and small to send. */
    const val PX = 512
    /** How long an uploaded picture's address is used (ms): the site deletes it after about three hours. */
    const val KEEP_MS = 150 * 60_000L
    /** Nothing found, or the site couldn't be reached: tried again after this long (ms). */
    const val RETRY_MS = 10 * 60_000L

    /** A picture's address Discord takes: on the web, 256 characters at most (a longer one makes it refuse the whole activity). */
    fun usable(u: String?): String? = u?.takeIf { it.startsWith("https://") && it.length <= 256 }

    /** The address in the site's answer, or null when it didn't take the picture (or gave an address that isn't its own). */
    fun uploaded(answer: String): String? {
        val o = runCatching { JSON.parseToJsonElement(answer) }.getOrNull() ?: return null
        if (o["success"].bool != true) return null
        val u = usable(o.path("files", 0, "url").str) ?: return null
        val host = runCatching { java.net.URI(u).host }.getOrNull()?.lowercase() ?: return null
        return u.takeIf { host == SITE || host.endsWith(".$SITE") }
    }

    /** Whether what came back from an address is a picture: its code, what it says it is, and how it begins. */
    fun isPicture(code: Int, type: String?, start: ByteArray): Boolean {
        if (code !in 200..299) return false
        if (type != null && type.startsWith("image/")) return "svg" !in type
        fun at(i: Int) = start.getOrNull(i)?.toInt()?.and(0xff) ?: -1
        return (at(0) == 0xff && at(1) == 0xd8) || (at(0) == 0x89 && at(1) == 0x50) || (at(0) == 0x47 && at(1) == 0x49) ||
            (at(0) == 0x52 && at(1) == 0x49 && at(8) == 0x57 && at(9) == 0x45)
    }

    /** What the row says under its name. */
    fun line(on: Boolean): String = if (on) "On. A cover that isn't found online is put on $SITE for a few hours, so Discord can show it"
        else "Off. A song whose cover isn't found online shows the app's icon on Discord"
}
