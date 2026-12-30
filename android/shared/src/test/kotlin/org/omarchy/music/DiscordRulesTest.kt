package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.46) Auto on Discord: which programs running are games. */
class DiscordRulesTest {
    @Test fun gamesAreFound() {
        assertTrue(DiscordRules.isGame("C:\\Program Files (x86)\\Steam\\steamapps\\common\\Path of Exile 2\\PathOfExileSteam.exe"))
        assertTrue(DiscordRules.isGame("D:\\SteamLibrary\\steamapps\\common\\Dead by Daylight\\DeadByDaylight\\Binaries\\Win64\\DeadByDaylight-Win64-Shipping.exe"))
        assertTrue(DiscordRules.isGame("C:\\Riot Games\\VALORANT\\live\\VALORANT.exe"))
        assertTrue(DiscordRules.isGame("C:\\Program Files\\Epic Games\\Fortnite\\FortniteGame\\Binaries\\Win64\\FortniteClient-Win64-Shipping.exe"))
        assertTrue(DiscordRules.isGame("/home/me/.local/share/Steam/steamapps/common/Hades/Hades"))
    }

    @Test fun helpersAndOtherProgramsAreNot() {
        assertFalse(DiscordRules.isGame("C:\\Program Files (x86)\\Steam\\steamapps\\common\\Steamworks Shared\\_CommonRedist\\vcredist.exe"))
        assertFalse("anything in Steam's shared parts", DiscordRules.isGame("C:\\Program Files (x86)\\Steam\\steamapps\\common\\Steamworks Shared\\_CommonRedist\\DirectX\\DXSETUP2.exe"))
        assertFalse(DiscordRules.isGame("C:\\Program Files (x86)\\Steam\\steamapps\\common\\Some Game\\UnityCrashHandler64.exe"))
        assertFalse(DiscordRules.isGame("C:\\Program Files\\Epic Games\\Launcher\\Portal\\Binaries\\Win64\\EpicGamesLauncher.exe"))
        assertFalse(DiscordRules.isGame("C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe"))
        assertFalse(DiscordRules.isGame("C:\\Users\\me\\AppData\\Local\\Discord\\app-1.0\\Discord.exe"))
    }

    /** (9.2.5, the owner's) Where the song was queued from, at the end; the DJ's own songs say so at the start instead. */
    @Test fun whereItWasQueuedFrom() {
        fun line(hands: Boolean = false, djs: Boolean = false, from: String = "", queue: String = "") =
            DiscordRules.line(if (djs) "DJ · " else "", "Halo", "Beyoncé", " - 12 plays", DiscordRules.queued(hands, djs, from, queue))
        assertEquals("Halo - Beyoncé - 12 plays - queued from Only bangers", line(queue = "Only bangers"))
        assertEquals("Halo - Beyoncé - 12 plays - queued from Beyoncé", line(queue = "Beyoncé"))
        assertEquals("put in by hand from another list: that one", "Halo - Beyoncé - 12 plays - queued from Gym", line(from = "Gym", queue = "Only bangers"))
        assertEquals("Halo - Beyoncé - 12 plays - queued with hands-free mode", line(hands = true, queue = "Only bangers"))
        assertEquals("DJ · Halo - Beyoncé - 12 plays", line(djs = true, queue = "Only bangers"))
        assertEquals("asked of the DJ hands-free: both", "DJ · Halo - Beyoncé - 12 plays - queued with hands-free mode", line(hands = true, djs = true))
        assertEquals("what was typed in a search isn't shown", "Halo - Beyoncé - 12 plays - queued from Search", line(queue = "Search: halo beyonce"))
        for (none in listOf("", " ", "Queue", "Now playing")) assertEquals("Halo - Beyoncé - 12 plays", line(queue = none))
    }

    @Test fun aLongLineStillFits() {
        val q = DiscordRules.queued(false, false, "", "z".repeat(200))
        val d = DiscordRules.line("DJ · ", "x".repeat(200), "y".repeat(200), " - 7 plays", q)
        assertEquals(128, d.length); assertTrue(d, d.startsWith("DJ · x")); assertTrue(d, " - 7 plays - queued from zzz" in d)
        val h = DiscordRules.line("", "x".repeat(200), "y".repeat(200), " - 7 plays", DiscordRules.queued(true, false, "", ""))
        assertEquals(128, h.length); assertTrue(h, h.endsWith(" - 7 plays - queued with hands-free mode"))
        assertEquals("only the queue's name is cut", 128, DiscordRules.line("", "Halo", "Beyoncé", " - 7 plays", q).length)
        assertTrue(DiscordRules.line("", "Halo", "Beyoncé", " - 7 plays", q).startsWith("Halo - Beyoncé - 7 plays - queued from zz"))
    }
}
