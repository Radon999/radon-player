package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.StreamInsteadRules as R

/** (9.0.3) A song deleted from the device to stream it instead. */
class StreamInsteadRulesTest {
    private fun file(title: String, album: String = "", secs: Double = 200.0) = Track("f1", "file", title, "Paper Kites", album, secs, file = "/music/$title.flac")
    private fun hit(id: String, title: String, album: String = "", secs: Double = 200.0, artist: String = "Paper Kites") = Track(id, "tidal", title, artist, album, secs)

    @Test fun theSameVersionIsPicked() {
        val live = hit("live", "Harbor Lights (Live)"); val studio = hit("studio", "Harbor Lights")
        assertEquals("studio", R.pick(file("Harbor Lights"), listOf(live, studio))?.id)
        assertEquals("live", R.pick(file("Harbor Lights (Live)"), listOf(studio, live))?.id)
        assertNull("only a live one: not the same song", R.pick(file("Harbor Lights"), listOf(live)))
        assertNull(R.pick(file("Harbor Lights"), listOf(hit("other", "Harbor Lights", artist = "Ninth Floor"))))
        assertNull("another song of theirs with a name like it", R.pick(file("Harbor Lights"), listOf(hit("x", "Harbor Nights Again"))))
        assertEquals("a film's name after it is the same song", "film", R.pick(file("Harbor Lights"), listOf(hit("film", "Harbor Lights (From \"The Docks\")")))?.id)
    }

    @Test fun theSameAlbumFirst() {
        val hits = listOf(hit("best-of", "Harbor Lights", "Best Of"), hit("docks", "Harbor Lights", "Docks"))
        assertEquals("docks", R.pick(file("Harbor Lights", "Docks"), hits)?.id)
        assertEquals("another album's when it's all there is", "best-of", R.pick(file("Harbor Lights", "Stairs"), hits)?.id)
    }

    @Test fun aTrackNumberInTheNameIsLeftOut() = assertEquals("s", R.pick(file("11 Harbor Lights"), listOf(hit("s", "Harbor Lights")))?.id)

    @Test fun itKeepsYourNames() {
        val s = R.inPlaceOf(file("Harbor Lights", "Docks"), hit("s", "Harbor Lights (feat. Someone)", "Best Of", artist = "Paper Kites, Someone").copy(thumb = "pic"))
        assertEquals(listOf("s", "tidal", "Harbor Lights", "Paper Kites", "Docks", "pic"), listOf(s.id, s.source, s.title, s.artist, s.album, s.thumb))
        assertFalse(s.isFile); assertNull(s.file)
        assertEquals("the same song: its moods, plays and favorite are found", StreamLibraryRules.key(file("Harbor Lights")), StreamLibraryRules.key(s))
    }

    @Test fun theOnesWaitingAreRemembered() {
        val t = file("Harbor Lights")
        assertEquals(listOf(t), R.parse(R.write(listOf(t, t)) + "\nnot json\n"))
        assertFalse("each device's own", SyncRules.prefSyncs(R.WAITING)); assertFalse(SyncRules.prefSyncs(R.NOWHERE))
    }

    @Test fun whatItSays() {
        assertEquals("Found to stream on Tidal.", R.foundText(1, 1, emptyList(), "Tidal"))
        assertTrue("can't play" in R.foundText(1, 0, listOf("A"), ""))
        assertTrue("online" in R.foundText(2, 1, emptyList(), "Tidal"))
        assertEquals("1 of 3 weren't found to stream, so they won't play once deleted: B", R.foundText(3, 2, listOf("B"), "Tidal"))
        assertEquals("“A” streams now, in the same playlists", R.doneText(listOf("A"), emptyList(), 0))
        assertEquals("2 songs stream now, in the same playlists. “C” wasn't found to stream", R.doneText(listOf("A", "B"), listOf("C"), 0))
        assertEquals("", R.doneText(emptyList(), emptyList(), 0))
    }

    @Test fun removingFromTheLibraryWarnsFirst() {
        assertEquals("Remove “A” from your library?\n\nThis also takes it out of My music, your favorites and the 2 playlists with it (“Gym”, “Road”).",
            R.removeAsk(listOf("A"), listOf("Gym", "Road"), favorite = true))
        assertEquals("Remove “A” from your library?\n\nThis also takes it out of My music and the playlist “Gym”.", R.removeAsk(listOf("A"), listOf("Gym"), false))
        assertEquals("Remove 2 songs from your library?\n\nThis also takes them out of My music.", R.removeAsk(listOf("A", "B"), emptyList(), false))
    }
}
