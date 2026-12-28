package org.omarchy.music

/** What Discord can show as a cover: a picture already on the web, at an address that opens. Nothing of yours is put
 *  there for it (9.1.6 could, on a site that refused; the owner's, 9.1.7: "without having to upload anything"). */
object DiscordCoverRules {
    /** Nothing found, or a service couldn't be asked: looked for again after this long (ms). */
    const val RETRY_MS = 10 * 60_000L
    /** How big a cover is made to compare it, across. */
    const val PX = 512

    /** A picture's address Discord takes: on the web, 256 characters at most (a longer one makes it refuse the whole activity). */
    fun usable(u: String?): String? = u?.takeIf { it.startsWith("https://") && it.length <= 256 }

    /** Whether what came back from an address is a picture: its code, what it says it is, and how it begins. */
    fun isPicture(code: Int, type: String?, start: ByteArray): Boolean {
        if (code !in 200..299) return false
        if (type != null && type.startsWith("image/")) return "svg" !in type
        fun at(i: Int) = start.getOrNull(i)?.toInt()?.and(0xff) ?: -1
        return (at(0) == 0xff && at(1) == 0xd8) || (at(0) == 0x89 && at(1) == 0x50) || (at(0) == 0x47 && at(1) == 0x49) ||
            (at(0) == 0x52 && at(1) == 0x49 && at(8) == 0x57 && at(9) == 0x45)
    }
}
