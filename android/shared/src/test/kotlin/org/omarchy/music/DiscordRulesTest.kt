package org.omarchy.music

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
}
