package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** (9.2.6, the owner's: "I don't want it to mention features when it talks about songs") */
class SaidTitleTest {
    @Test fun whoIsFeaturedIsLeftOff() {
        for (s in listOf("Paper Kites (feat. Ostrel Vane)", "Paper Kites [ft. Ostrel Vane]", "Paper Kites feat. Ostrel Vane", "Paper Kites - Featuring Ostrel Vane",
            "Paper Kites (with Ostrel Vane)", "Paper Kites (Feat. Ostrel Vane & The (Other) Ones)", "Paper Kites ft Ostrel Vane"))
            assertEquals(s, "Paper Kites", saidTitle(s))
        assertEquals("Paper Kites (Remix)", saidTitle("Paper Kites (feat. Ostrel Vane) (Remix)"))
        assertEquals("Paper Kites (Remix)", saidTitle("Paper Kites feat. Ostrel Vane (Remix)"))
    }

    @Test fun aTitlesOwnWordsStay() {
        for (s in listOf("Paper Kites", "Home (With You)", "Dance (with my friends)", "Defeat the Night", "Left Alone", "With Or Without", "(feat. Nobody)", "Swift Feet"))
            assertEquals(s, saidTitle(s))
    }

    @Test fun inTheDjsLines() {
        assertEquals("“Paper Kites” by Ostrel Vane is next.", withoutFeatures("“Paper Kites (feat. Ostrel Vane)” by Ostrel Vane is next."))
        assertEquals("“Paper Kites” by Ostrel Vane is next.", withoutFeatures("“Paper Kites ft. Ostrel Vane” by Ostrel Vane is next."))
        assertFalse("featuring" in Spoken.humanize("Playing Paper Kites (feat. Ostrel Vane) by Ostrel Vane.", 0.0))
    }

    @Test fun theSongsOfASet() {
        fun t(id: String, dj: Int) = Track(id, title = id, artist = "x", dj = dj)
        val q = listOf(t("a", 1), t("b", 2), t("mine", 0), t("c", 2), t("d", 2), t("e", 3), t("old", 2))
        assertEquals(listOf("b", "c", "d"), DjSetRules.songsOf(q, 1, 2).map { it.id })
        assertEquals("begun in its middle", listOf("b", "c", "d"), DjSetRules.songsOf(q, 3, 2).map { it.id })
        assertEquals(emptyList<Track>(), DjSetRules.songsOf(q, 9, 2)); assertEquals(0, DjSetRules.songsOf(q, 1, 2)[0].dj)
    }
}
