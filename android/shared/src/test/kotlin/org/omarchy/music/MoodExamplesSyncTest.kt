package org.omarchy.music

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.55, the owner's) Mood examples made on the phone and on the PC come together in a sync, on both devices. */
class MoodExamplesSyncTest {
    private fun ex(title: String, at: Long, should: String = "Calm") =
        MoodExampleRules.Example(title, "Made Up Band", listOf("Happy"), false, listOf(should), at)
    private fun text(vararg e: MoodExampleRules.Example) = e.joinToString("\n") { MoodExampleRules.line(it) }
    private fun switches(t: String) = mapOf(SyncRules.SWITCHES to JsonObject(mapOf(MoodExampleRules.PREF to JsonPrimitive(t))))
    private fun examples(m: Map<String, kotlinx.serialization.json.JsonElement>) =
        MoodExampleRules.all(((m[SyncRules.SWITCHES] as JsonObject)[MoodExampleRules.PREF] as JsonPrimitive).content)

    @Test fun fourOnThePhoneAndFourOnThePcAreEightOnBoth() {
        val base = text(ex("Old One", 1))
        val phone = text(ex("Old One", 1), ex("Phone A", 10), ex("Phone B", 11), ex("Phone C", 12), ex("Phone D", 13))
        val pc = text(ex("Old One", 1), ex("Pc A", 20), ex("Pc B", 21), ex("Pc C", 22), ex("Pc D", 23))
        // On the PC (its own side local) and on the phone (the PC's answer put on top of its own): the same 9
        val onPc = examples(SyncMerge.mergeAll(switches(base), switches(pc), switches(phone), preferLocal = true))
        val onPhone = examples(SyncMerge.mergeAll(switches(base), switches(phone), switches(pc), preferLocal = false))
        assertEquals(9, onPc.size)
        assertEquals(onPc.map { it.key }.toSet(), onPhone.map { it.key }.toSet())
        assertTrue(onPc.any { it.title == "Phone D" } && onPc.any { it.title == "Pc D" })
    }

    @Test fun theSameSongMarkedOnBothKeepsTheNewest() {
        val merged = examples(SyncMerge.mergeAll(switches(""), switches(text(ex("Song", 5, "Sad"))), switches(text(ex("Song", 9, "Dreamy"))), preferLocal = true))
        assertEquals(1, merged.size)
        assertEquals(listOf("Dreamy"), merged[0].should)
    }

    @Test fun theExamplesASyncBroughtAreTheNewOrNewerOnes() {
        val before = text(ex("Kept", 1), ex("Changed", 2, "Sad"))
        val after = text(ex("Kept", 1), ex("Changed", 8, "Dreamy"), ex("New", 9))
        assertEquals(setOf("Changed", "New"), MoodExampleRules.came(before, after).map { it.title }.toSet())
        assertTrue(MoodExampleRules.came(after, after).isEmpty())
    }

    @Test fun theNoteSaysWhichSongsAreOnlyHere() {
        val t = MoodMatchRules.onlyHere(2, "PC", listOf("A · B", "C · D"))
        assertTrue(t, "2 songs with moods here are not on the PC" in t && "A · B; C · D" in t)
    }

    /** (8.4.56) The moods whose counts differ after a sync, in Problems. */
    @Test fun countsApartWords() {
        org.junit.Assert.assertEquals("Moods match: these moods hold a different number of songs here than on the PC: Happy 601 here, 599 on the PC; " +
            "Sad 1,214 here, 1,213 on the PC (the songs behind it are in the notes beside this one)",
            MoodMatchRules.countsApart(listOf(Triple("Happy", 601, 599), Triple("Sad", 1214, 1213)), "PC"))
    }
}
