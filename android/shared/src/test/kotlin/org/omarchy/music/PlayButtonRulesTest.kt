package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The small rules behind the play buttons, casting and a song's radio. */
class PlayButtonRulesTest {
    @Test fun aCastDeviceIsToldTheKindOfFile() {
        assertEquals("audio/mpeg", CastRules.mime("/music/Song.MP3"))
        assertEquals("audio/mp4", CastRules.mime("http://192.168.1.2:8080/a.m4a?token=x.flac"))
        assertEquals("audio/ogg", CastRules.mime("a.opus"))
        assertEquals("audio/wav", CastRules.mime("a.wav"))
        assertEquals("audio/flac", CastRules.mime("a.flac"))
        assertEquals("anything else is sent as FLAC", "audio/flac", CastRules.mime("http://host/stream"))
    }

    @Test fun aSongsRadioAsksItsOwnServiceFirst() {
        assertEquals(listOf("soundcloud", "tidal", "ytm"), RadioRules.order("soundcloud", "tidal"))
        assertEquals(listOf("ytm", "tidal"), RadioRules.order("ytm", "ytm"))
        assertEquals(listOf("local", "apple", "ytm", "tidal"), RadioRules.order("local", "apple"))
    }

    @Test fun servicesWithoutARadioAreSkipped() {
        assertTrue(RadioRules.skips("apple", signedIn = true))
        assertTrue(RadioRules.skips("spotify", signedIn = true))
        assertTrue(RadioRules.skips("tidal", signedIn = false))
        assertFalse(RadioRules.skips("tidal", signedIn = true))
        assertFalse(RadioRules.skips("ytm", signedIn = false))
    }


    @Test fun pauseThenNextIsTheWakeWord() {
        assertTrue(PlayButtonRules.nextWakes(remote = false, paused = true, djTalking = false, hasSong = true))
        assertFalse("playing: Next skips a song", PlayButtonRules.nextWakes(false, paused = false, djTalking = false, hasSong = true))
        assertFalse("the desktop's remote", PlayButtonRules.nextWakes(remote = true, paused = true, djTalking = false, hasSong = true))
        assertFalse("the DJ talking", PlayButtonRules.nextWakes(false, true, djTalking = true, hasSong = true))
        assertFalse("nothing there", PlayButtonRules.nextWakes(false, true, false, hasSong = false))
    }

    /** (9.0) The app's own Next, paused: the DJ listens, Hands-free on or off; playing, it skips. */
    @Test fun theAppsNextPausedMakesTheDjListen() {
        assertTrue(PlayButtonRules.appNextWakes(remote = false, paused = true, djTalking = false, hasSong = true))
        assertFalse("Hands-free off: the buttons are plain buttons", PlayButtonRules.buttonsWake(handsFree = false))
        assertTrue(PlayButtonRules.buttonsWake(handsFree = true))
        assertFalse("playing: Next skips", PlayButtonRules.appNextWakes(false, paused = false, djTalking = false, hasSong = true))
        assertFalse("the desktop's remote", PlayButtonRules.appNextWakes(true, paused = true, djTalking = false, hasSong = true))
        assertTrue(WakeRules.listens(handsFree = true, buttonsOnly = false))
        assertFalse(WakeRules.listens(handsFree = true, buttonsOnly = true))
        assertFalse(WakeRules.listens(handsFree = false, buttonsOnly = false))
    }

    @Test fun nextThenPreviousIsTheWakeWord() {
        assertTrue(PlayButtonRules.previousWakes(remote = false, sinceNextMs = 800, hasSong = true))
        assertFalse("long after Next: Previous as always", PlayButtonRules.previousWakes(false, sinceNextMs = 5000, hasSong = true))
        assertFalse("no Next before", PlayButtonRules.previousWakes(false, sinceNextMs = -1, hasSong = true))
        assertFalse("the desktop's remote", PlayButtonRules.previousWakes(remote = true, sinceNextMs = 500, hasSong = true))
    }
}
