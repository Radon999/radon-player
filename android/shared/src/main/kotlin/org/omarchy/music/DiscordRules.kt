package org.omarchy.music

/** (8.4.46, the owner's: "a 4th selection for Discord that switches based on what's going on… if no other activity is
 *  detected, it would show us listening to music… if there are other activities, it will switch to always on top")
 *  Whether a program running is a game Discord would show (so the music goes on top of it): one from a game store's
 *  games folder (Steam, Epic, Riot, Xbox, GOG, EA, Ubisoft, Battle.net) or Minecraft; their helpers (crash reporters,
 *  installers of shared parts) aren't. path: the program's file. */
object DiscordRules {
    private val GAME_DIRS = listOf("/steamapps/common/", "/epic games/", "/riot games/", "/xboxgames/", "/gog galaxy/games/",
        "/gog games/", "/ea games/", "/electronic arts/", "/ubisoft game launcher/games/", "/battle.net/", "/minecraft",
        "/heroic/", "/lutris/")
    private val NOT_GAMES = listOf("crashhandler", "crashreport", "crash_reporter", "unrealcefsubprocess",
        "redist", "installer", "launcher", "easyanticheat", "battleye", "updater", "setup", "cefprocess", "webhelper")

    /** (9.2.5, the owner's) Where a song came from, at the end of its line on Discord: "queued with hands-free mode", or
     *  "queued from Only bangers" (the queue it plays in, or the list it was put in the queue from by hand). A song the DJ
     *  chose says "DJ" at the start instead. What you typed in a search is not shown, only that it was one. */
    fun queued(handsFree: Boolean, djs: Boolean, from: String, queue: String): String {
        if (handsFree) return "queued with hands-free mode"
        if (djs) return ""
        val name = from.ifBlank { queue }.trim().let { if (it.startsWith("Search:")) "Search" else it }
        return if (name.isEmpty() || name.lowercase() in NO_NAMES) "" else "queued from $name"
    }
    private val NO_NAMES = setOf("queue", "up next", "now playing", "radon player")

    /** The song's line, at most 128 characters (Discord's): [head] and the plays always whole, then as much as fits of the
     *  title, the artist and where it came from (a long queue name is cut first, but never below 24 characters). */
    fun line(head: String, title: String, artist: String, plays: String, queued: String): String {
        val a = artist.trim(); val t = title.trim()
        val by = if (a.isEmpty()) "" else " - $a"
        var q = if (queued.isEmpty()) "" else " - $queued"
        val whole = head.length + t.length + by.length + plays.length
        if (whole + q.length > 128 && q.isNotEmpty()) q = q.take(maxOf(128 - whole, " - queued from ".length + 24)).trimEnd()
        val room = (128 - head.length - plays.length - q.length).coerceAtLeast(0)
        if (t.length + by.length <= room) return head + t + by + plays + q
        // (the artist gets at most half the room, the title what is left of it)
        val short = if (a.isEmpty()) "" else " - " + a.take((room / 2 - 3).coerceAtLeast(0)).trimEnd()
        return head + t.take((room - short.length).coerceAtLeast(0)).trimEnd() + short + plays + q
    }

    fun isGame(path: String): Boolean {
        val p = path.replace('\\', '/').lowercase()
        if (GAME_DIRS.none { it in p } || "/steamworks shared/" in p) return false
        val file = p.substringAfterLast('/')
        // (Minecraft runs as Java from its own folder: that's the game, though "launcher" is in the folder's name)
        if ("/minecraft" in p && (file.startsWith("java") || file.startsWith("minecraft.windows"))) return true
        return NOT_GAMES.none { it in file }
    }
}
