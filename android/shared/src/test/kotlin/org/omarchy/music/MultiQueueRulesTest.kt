package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiQueueRulesTest {
    @Test fun keepListening() {
        assertEquals("play Soju by Hoax" to true, MultiQueueRules.keepListening("play Soju by Hoax and keep listening"))
        assertEquals("skip" to true, MultiQueueRules.keepListening("skip, keep listening"))
        assertEquals("louder" to true, MultiQueueRules.keepListening("louder and continue"))
        assertEquals("play Soju by Hoax" to false, MultiQueueRules.keepListening("play Soju by Hoax"))
    }

    @Test fun startingMultiQueue() {
        assertEquals("", MultiQueueRules.start("multi-queue"))
        assertEquals("", MultiQueueRules.start("Multi queue"))
        assertEquals("", MultiQueueRules.start("hey dj listen multiqueue"))
        assertEquals("play Drew by Hoax", MultiQueueRules.start("multi queue, play Drew by Hoax"))
        assertEquals("", MultiQueueRules.start("start a multi queue"))
        // (8.4.36) as the PC's listening model heard it
        assertEquals("", MultiQueueRules.start("MultiQ."))
        assertEquals("", MultiQueueRules.start("Multi here."))
        assertEquals("", MultiQueueRules.start("multi-cue"))
        assertNull(MultiQueueRules.start("play Soju by Hoax"))
        assertNull(MultiQueueRules.start("add this to my queue"))
    }

    @Test fun stopping() {
        assertEquals("" to true, MultiQueueRules.stop("stop listening"))
        assertEquals("play 5 by Hoax" to true, MultiQueueRules.stop("play 5 by Hoax, stop listening"))
        assertEquals("" to true, MultiQueueRules.stop("that's it"))
        assertEquals("" to true, MultiQueueRules.stop("Done"))
        assertEquals("play Drew by Hoax" to false, MultiQueueRules.stop("play Drew by Hoax"))
        assertFalse(MultiQueueRules.stop("play Done for Me by Charlie Puth").second)
    }

    @Test fun cancelling() {
        for (s in listOf("cancel", "Cancel.", "never mind", "nevermind", "cancel that", "forget it", "oh wait, cancel", "hey dj listen cancel", "cancel multi-queue"))
            assertTrue(s, MultiQueueRules.cancel(s))
        for (s in listOf("play Cancel by Someone", "cancel the sleep timer", "play nothing compares", "stop listening"))
            assertFalse(s, MultiQueueRules.cancel(s))
    }

    @Test fun theSongsNamed() {
        val got = MultiQueueRules.songs("play Drew by Hoax play Soju by Hoax play 5 by Hoax play I'm in the Band")
        assertEquals(listOf(MultiQueueRules.Ask("Drew", "Hoax"), MultiQueueRules.Ask("Soju", "Hoax"),
            MultiQueueRules.Ask("5", "Hoax"), MultiQueueRules.Ask("I'm in the Band", "")), got)
        assertEquals(listOf(MultiQueueRules.Ask("Separator", "Radiohead"), MultiQueueRules.Ask("Creep", "Radiohead")),
            MultiQueueRules.songs("Separator by Radiohead, and Creep by Radiohead"))
        assertEquals(listOf(MultiQueueRules.Ask("Soju", "Hoax")), MultiQueueRules.songs("add Soju by Hoax to the queue"))
        assertTrue(MultiQueueRules.songs("").isEmpty())
    }
}
