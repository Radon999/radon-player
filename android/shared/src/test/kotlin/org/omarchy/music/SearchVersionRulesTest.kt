package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test
import org.omarchy.music.SearchVersionRules.Fact

class SearchVersionRulesTest {
    private fun t(id: String, title: String = "Don't Forget Where You Came From", album: String = "Don't Forget Where You Came From", secs: Double = 194.0) =
        Track(id, "tidal", title, "Imagine Dragons, Lil Baby", album, secs)

    @Test fun `three that differ in nothing are shown once`() {
        val (songs, notes) = SearchVersionRules.tidy(listOf(t("a"), t("b"), t("c", secs = 195.0))) { Fact(true, "Lossless") }
        assertEquals(listOf("a"), songs.map { it.id }); assertEquals(emptyMap<String, String>(), notes)
    }

    @Test fun `explicit and clean are both kept, and say which they are`() {
        val facts = mapOf("a" to Fact(true, "Lossless"), "b" to Fact(false, "Lossless"), "c" to Fact(true, "Lossless"))
        val (songs, notes) = SearchVersionRules.tidy(listOf(t("a"), t("b"), t("c"))) { facts[it.id] }
        assertEquals(listOf("a", "b"), songs.map { it.id })
        assertEquals(mapOf("a" to "Explicit", "b" to "Clean"), notes)
    }

    @Test fun `the single and the album each say where they are, never their quality`() {
        val facts = mapOf("a" to Fact(true, "Hi-res"), "b" to Fact(true, "Lossless"))
        val (songs, notes) = SearchVersionRules.tidy(listOf(t("a", album = "Loom"), t("b", album = "Night Visions"), t("x", title = "Another song"))) { facts[it.id] }
        assertEquals(listOf("a", "b", "x"), songs.map { it.id })
        assertEquals("on Loom", notes["a"]); assertEquals("on Night Visions", notes["b"]); assertEquals(null, notes["x"])
    }

    @Test fun `listings that differ only in quality are one song, the best of them`() {
        val facts = mapOf("a" to Fact(true, "AAC"), "b" to Fact(true, "Hi-res"), "c" to Fact(true, "Lossless"))
        val (songs, notes) = SearchVersionRules.tidy(listOf(t("a"), t("b"), t("c"))) { facts[it.id] }
        assertEquals(listOf("b"), songs.map { it.id }); assertEquals(emptyMap<String, String>(), notes)
    }

    @Test fun `another recording (a different length) and another version are other songs`() {
        val (songs, notes) = SearchVersionRules.tidy(listOf(t("a"), t("b", secs = 251.0), t("c", title = "Don't Forget Where You Came From (Live)"))) { null }
        assertEquals(3, songs.size); assertEquals(emptyMap<String, String>(), notes)
    }

    @Test fun `the quality in words`() {
        assertEquals("Hi-res", SearchVersionRules.quality("HI_RES_LOSSLESS")); assertEquals("Lossless", SearchVersionRules.quality("LOSSLESS"))
        assertEquals("AAC", SearchVersionRules.quality("HIGH")); assertEquals("", SearchVersionRules.quality(null))
    }

    @Test fun `with Explicit picked only the explicit version of a song is shown, and Clean the other way round`() {
        val facts = mapOf("a" to Fact(false, "Lossless"), "b" to Fact(true, "Lossless"), "c" to Fact(true, "Hi-res"))
        val all = listOf(t("a"), t("b"), t("c"))
        val (ex, exNotes) = SearchVersionRules.tidy(all, true) { facts[it.id] }
        assertEquals(listOf("c"), ex.map { it.id }); assertEquals(emptyMap<String, String>(), exNotes)
        val (clean, _) = SearchVersionRules.tidy(all, false) { facts[it.id] }
        assertEquals(listOf("a"), clean.map { it.id })
    }

    @Test fun `a song with only one version is shown whatever is picked`() {
        val facts = mapOf("a" to Fact(false, "Lossless"), "b" to Fact(false, "Lossless"), "x" to Fact(false, "Lossless"))
        val (songs, _) = SearchVersionRules.tidy(listOf(t("a"), t("b"), t("x", title = "Another song")), true) { facts[it.id] }
        assertEquals(listOf("a", "x"), songs.map { it.id })
        // (and one the service says nothing of stays beside the picked version)
        val (kept, _) = SearchVersionRules.tidy(listOf(t("a"), t("n", album = "Loom")), true) { if (it.id == "a") Fact(true, "") else null }
        assertEquals(listOf("a", "n"), kept.map { it.id })
    }
}
