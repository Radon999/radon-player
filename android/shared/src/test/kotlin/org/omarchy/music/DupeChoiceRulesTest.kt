package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class DupeChoiceRulesTest {
    private val R = DupeChoiceRules
    private val asked = listOf("new", "a", "b", "c")
    private val dupes = setOf("a", "b", "c")

    @Test fun `three duplicates, three different answers`() {
        val ch = mapOf("a" to R.KEEP, "b" to R.REPLACE, "c" to R.SKIP)
        assertEquals(listOf("new", "a", "b"), R.toDownload(asked, dupes, ch))
        assertEquals(listOf("b"), R.toReplace(dupes, ch))
        assertEquals("Download 3 (replace 1, leave out 1)", R.said(asked, dupes, ch))
    }

    @Test fun `one not answered is kept beside yours, nothing taken away`() {
        assertEquals(asked, R.toDownload(asked, dupes, emptyMap()))
        assertEquals(emptyList<String>(), R.toReplace(dupes, mapOf("a" to "delete")))
        assertEquals("Download 4", R.said(asked, dupes, emptyMap()))
    }

    @Test fun `a song that is no duplicate is always downloaded`() {
        assertEquals(listOf("new"), R.toDownload(asked, dupes, dupes.associateWith { R.SKIP }))
        assertEquals("Download nothing (leave out 1)", R.said(listOf("a"), setOf("a"), mapOf("a" to R.SKIP)))
    }
}
