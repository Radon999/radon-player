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

    fun isGame(path: String): Boolean {
        val p = path.replace('\\', '/').lowercase()
        if (GAME_DIRS.none { it in p } || "/steamworks shared/" in p) return false
        val file = p.substringAfterLast('/')
        // (Minecraft runs as Java from its own folder: that's the game, though "launcher" is in the folder's name)
        if ("/minecraft" in p && (file.startsWith("java") || file.startsWith("minecraft.windows"))) return true
        return NOT_GAMES.none { it in file }
    }
}
