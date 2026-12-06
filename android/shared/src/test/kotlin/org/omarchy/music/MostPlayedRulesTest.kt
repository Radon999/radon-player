package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class MostPlayedRulesTest {
    private data class Row(val id: String, val title: String, val artist: String, val yours: Boolean, val copy: String? = null)
    private fun one(rows: List<Row>) = MostPlayedRules.oneEach(rows, { it.yours }, { statsKey(it.title, it.artist) }, { it.id }, { it.copy }).map { it.id }

    @Test fun aSongOfYoursIsNeverThereAgainAsAStream() {
        // Your "Nothing Left to Say" (the anniversary edition's) and the same song streamed from the first album
        assertEquals(listOf("mine", "other"), one(listOf(Row("mine", "Nothing Left to Say", "Imagine Dragons", true),
            Row("stream", "Nothing Left To Say", "Imagine Dragons", false), Row("other", "Radioactive", "Imagine Dragons", false))))
    }

    @Test fun twoCopiesOfYoursBothStay() {
        assertEquals(listOf("album", "deluxe"), one(listOf(Row("album", "Demons", "Imagine Dragons", true), Row("deluxe", "Demons", "Imagine Dragons", true),
            Row("stream", "Demons", "Imagine Dragons", false))))
    }

    @Test fun theNameItHadBeforeItWasSeparatedIsTheSameSong() {
        assertEquals(listOf("mine"), one(listOf(Row("mine", "Nothing Left to Say", "Imagine Dragons", true),
            Row("old", "Nothing Left to Say / Rocks", "Imagine Dragons", false, copy = "mine"))))
    }

    @Test fun songsYouDontHaveStayAsTheyAre() {
        val rows = listOf(Row("a", "One", "X", false), Row("b", "One", "X", false), Row("c", "Two", "X", false, copy = "gone"))
        assertEquals(listOf("a", "b", "c"), one(rows))
    }
}
