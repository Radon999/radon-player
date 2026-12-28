package org.omarchy.music

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.MoodExampleFileRules as F
import org.omarchy.music.MoodExampleRules.Example

/** (9.1.8, the owner's) Mood examples backed up to a file and restored from it. */
class MoodExampleFileTest {
    private val a = Example("One", "Band", listOf("Calm"), true, at = 10)
    private val b = Example("Two “x” \\ é", "Band", listOf("Sad"), false, listOf("Happy", "Groovy"), 20, album = "Album", length = 200)
    private val base = Example("Base", "Other", listOf("Focus"), true, at = 5, words = "About something.")
    private fun file(h: F.Held, more: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()) = JsonObject(mapOf("app" to JsonPrimitive(F.APP)) + more + F.parts(h)).toString()

    @Test fun whatIsSavedComesBackAsItWas() {
        val all = F.Held(listOf(a, b), listOf(a), listOf(base))
        assertEquals(all, F.read(file(all)))
        assertEquals("only yours", F.Held(listOf(a, b)), F.read(file(F.Held(listOf(a, b)))))
        assertEquals("every one that comes with the app", MoodExampleRules.all(MoodExamplesShipped.TEXT),
            F.read(file(F.Held(base = MoodExampleRules.all(MoodExamplesShipped.TEXT))))!!.base)
    }

    @Test fun aFileFromBeforeIsRead() {
        fun l(vararg s: String) = JsonArray(s.map { JsonPrimitive(it) })
        val old = JsonObject(mapOf("app" to JsonPrimitive(F.APP), "count" to JsonPrimitive(2), "examples" to JsonArray(listOf(
            JsonObject(mapOf("title" to JsonPrimitive("One"), "artist" to JsonPrimitive("Band"), "verdict" to JsonPrimitive("right"), "had" to l("Calm"), "at" to JsonPrimitive(10), "album" to JsonPrimitive("for information"))),
            JsonObject(mapOf("title" to JsonPrimitive(b.title), "artist" to JsonPrimitive("Band"), "verdict" to JsonPrimitive("wrong"), "had" to l("Sad"), "should" to l("Happy", "Groovy"),
                "at" to JsonPrimitive(20), "album" to JsonPrimitive("Album"), "length" to JsonPrimitive(200), "made_on" to JsonPrimitive(true))))))).toString()
        assertEquals(F.Held(listOf(a, b)), F.read(old))
        for (no in listOf("", "hello", "[]", "{}", "{\"app\":\"something else\",\"own\":[]}")) assertEquals(no, null, F.read(no))
    }

    @Test fun nothingHereIsLostAndTheNewestCounts() {
        val newer = a.copy(right = false, should = listOf("Happy"), at = 30)
        val here = F.Held(listOf(newer), base = listOf(base))
        val after = F.restored(here, F.Held(listOf(a, b), base = listOf(base)))
        assertEquals(setOf(newer, b), after.own.toSet()); assertEquals(listOf(base), after.base)
        assertEquals(1, F.new(here, after))
        assertEquals("again: nothing new", 0, F.new(after, F.restored(after, F.Held(listOf(a, b)))))
        assertEquals("on a new phone", setOf(a, b), F.restored(F.Held(), F.Held(listOf(a, b))).own.toSet())
        assertTrue(F.said(0, here).startsWith("Everything")); assertEquals("Restored: 1 mood example from the backup was new here", F.said(1, here))
    }
}
