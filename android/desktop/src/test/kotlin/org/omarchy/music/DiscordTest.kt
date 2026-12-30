package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What Discord shows of the song: its title with your plays after a dash, and the kind it shows as. */
class DiscordTest {
    @Test fun theTitleHasItsPlaysAfterADash() {
        assertEquals("Halo - 12 plays", Discord.details("Halo", 12))
        assertEquals("Halo - 1 play", Discord.details("Halo", 1))
        assertEquals("Halo - 1,234 plays", Discord.details("Halo", 1234))
        assertEquals("not played yet: the title alone", "Halo", Discord.details("Halo", 0))
    }

    /** (9.1.8) The PC starts it while the window is being put together: its thread knows it's on all the same, and doesn't sleep. */
    @Test fun itsThreadSeesItIsOnWhileTheWindowIsMade() {
        Harness.ctx
        val was = Harness.ui { Discord.on }
        fun seen(): Pair<Boolean, Boolean> { var r = false to false; Thread { r = Discord.awake to Discord.on }.apply { start(); join() }; return r }
        try {
            Harness.ui { Discord.setOn(false) }
            val window = androidx.compose.runtime.snapshots.Snapshot.takeMutableSnapshot()
            window.enter { Discord.setOn(true); assertEquals("its own thread sees it; the screen's state isn't there yet", true to false, seen()) }
            window.dispose()   // (left, not applied: its thread, awake now, writes its status too, and the two could clash)
            Harness.ui { Discord.setOn(true) }
            assertEquals(true to true, seen())
        } finally { Harness.ui { Discord.setOn(was) } }
    }

    @Test fun theArtistIsBetweenTheTitleAndThePlaysAndTheDjIsFirst() {
        assertEquals("Halo - Beyoncé - 12 plays", Discord.details("Halo", 12, "Beyoncé"))
        assertEquals("Halo - Beyoncé", Discord.details("Halo", 0, "Beyoncé"))
        assertEquals("DJ · Halo - Beyoncé - 12 plays", Discord.details("Halo", 12, "Beyoncé", dj = true))
        assertEquals("not the DJ's: no DJ", "Halo - Beyoncé - 12 plays", Discord.details("Halo", 12, "Beyoncé", dj = false))
        val d = Discord.details("x".repeat(200), 7, "y".repeat(200), dj = true)
        assertEquals(128, d.length)
        assertTrue(d.startsWith("DJ · x")); assertTrue(d.endsWith("y - 7 plays"))
    }

    /** (8.4.45, the owner's) Repeat one shows, after the DJ. */
    @Test fun repeatOneShows() {
        assertEquals("On repeat · Halo - Beyoncé - 12 plays", Discord.details("Halo", 12, "Beyoncé", repeatOne = true))
        assertEquals("DJ · On repeat · Halo - Beyoncé - 12 plays", Discord.details("Halo", 12, "Beyoncé", dj = true, repeatOne = true))
        val d = Discord.details("x".repeat(200), 7, "y".repeat(200), dj = true, repeatOne = true)
        assertEquals(128, d.length); assertTrue(d.startsWith("DJ · On repeat · x")); assertTrue(d.endsWith(" - 7 plays"))
    }

    @Test fun aLongTitleIsCutSoThePlaysStillShow() {
        val d = Discord.details("x".repeat(200), 7)
        assertEquals("Discord takes 128 characters", 128, d.length)
        assertTrue(d.endsWith(" - 7 plays"))
    }

    @Test fun alwaysOnTopIsCompeting() {
        assertEquals("Competing: above games and Go Live", 5, Discord.typeOf(Discord.TOP))
        assertEquals(0, Discord.typeOf(Discord.GAME))
        assertEquals(2, Discord.typeOf(Discord.LISTEN))
    }

    private fun answer(json: String) = kotlinx.serialization.json.Json.parseToJsonElement(json) as kotlinx.serialization.json.JsonObject

    @Test fun aKindDiscordKeptIsTaken() {
        assertTrue(Discord.kindTaken(5, answer("""{"cmd":"SET_ACTIVITY","data":{"type":5,"details":"Halo"},"evt":null}""")))
        assertTrue(Discord.kindTaken(2, answer("""{"cmd":"SET_ACTIVITY","data":{"type":2},"evt":null}""")))
    }

    @Test fun anotherKindKeptMeansFallingBack() {
        assertEquals(false, Discord.kindTaken(5, answer("""{"cmd":"SET_ACTIVITY","data":{"type":0,"details":"Halo"},"evt":null}""")))
    }

    @Test fun anAnswerWithoutTheActivityCantTell() {
        assertTrue(Discord.kindTaken(5, answer("""{"cmd":"SET_ACTIVITY","data":{},"evt":null}""")))
        assertTrue(Discord.kindTaken(5, answer("""{"cmd":"SET_ACTIVITY","evt":null}""")))
        assertTrue(Discord.kindTaken(5, answer("""{"cmd":"SET_ACTIVITY","data":{"details":"Halo"},"evt":null}""")))
    }

    /** (9.2.5, the owner's) The end of the line says where it was queued from. */
    @Test fun whereItWasQueuedFromIsLast() {
        assertEquals("Halo - Beyoncé - 12 plays - queued from Only bangers", Discord.details("Halo", 12, "Beyoncé", queued = "queued from Only bangers"))
        assertEquals("DJ · Halo - Beyoncé - queued with hands-free mode", Discord.details("Halo", 0, "Beyoncé", dj = true, queued = "queued with hands-free mode"))
    }
}
