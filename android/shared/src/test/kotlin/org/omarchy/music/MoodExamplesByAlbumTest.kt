package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (9.0.4, the owner's: two songs called "Clouds" by Imagine Dragons, and marking one marked the other) Mood examples go
 *  by the album too, and every example made before that still counts. */
class MoodExamplesByAlbumTest {
    private val r = MoodExampleRules
    private val old = Track("a", title = "Clouds", artist = "Made Up Band", album = "First Songs EP", duration = 251.0)
    private val session = Track("b", title = "Clouds", artist = "Made Up Band", album = "Later Sessions", duration = 198.0)
    private fun before(vararg moods: String, at: Long = 1) = MoodExampleRules.Example("Clouds", "Made Up Band", moods.toList(), true, at = at)
    private fun look(text: String) = MoodExampleRules.Lookup(r.all(text))

    @Test fun eachOfTwoSongsOfOneNameHasItsOwn() {
        var text = r.add("", listOf(r.of(old, listOf("Sad"), true, at = 5)))
        assertEquals(listOf("Sad"), look(text).moods(old))
        assertNull("the other one isn't marked", look(text).find(session))
        text = r.add(text, listOf(r.of(session, listOf("Sad"), false, listOf("Happy"), 6)))
        assertEquals(listOf("Sad"), look(text).moods(old))
        assertEquals(listOf("Happy"), look(text).moods(session))
        assertEquals(2, r.all(text).size)
        // both marked in one go
        assertEquals(2, r.all(r.add("", listOf(r.of(old, listOf("Sad"), true, at = 5), r.of(session, listOf("Happy"), true, at = 5)))).size)
    }

    @Test fun anExampleFromBeforeStillCountsForEveryCopy() {
        val text = r.line(before("Bittersweet", "Groovy"))
        assertEquals("the line as it always was", 5, text.count { it == '\t' })
        assertEquals(listOf("Bittersweet", "Groovy"), look(text).moods(old))
        assertEquals(listOf("Bittersweet", "Groovy"), look(text).moods(session))
        // one marked again on its own: that one changes, the other keeps what it had, and nothing is removed
        val now = r.add(text, listOf(r.of(session, listOf("Bittersweet", "Groovy"), false, listOf("Calm"), 9)))
        assertEquals(listOf("Calm"), look(now).moods(session))
        assertEquals(listOf("Bittersweet", "Groovy"), look(now).moods(old))
        assertTrue(text in now.lines())
        // counted and told to the AI once
        assertEquals(1, r.current(r.all(now)).size)
        assertEquals(1, r.forAi(r.all(now), listOf(before("Sad"))).lines().count { it.startsWith("- Clouds") })
    }

    @Test fun everyExampleThatComesWithTheAppIsStillFound() {
        val all = r.all(MoodExamplesShipped.TEXT)
        val l = MoodExampleRules.Lookup(all)
        // (from 9.1.8 some were made on one album's copy: those are found on their album, and only there or on a copy of that length)
        val byAlbum = all.filter { !it.anyCopy }.map { it.song }.toSet()
        assertTrue(byAlbum.size >= 100)
        for (e in all) {
            if (!e.anyCopy) assertEquals(e.title, e, l.find(e.title, e.artist, e.album, e.length.toDouble()))
            else if (e.song !in byAlbum) {
                assertEquals(e.title, e, l.find(e.title, e.artist, "Whatever Album", 123.0))
                assertEquals(e.title, e, l.find(e.title, e.artist, "", 0.0))
            }
        }
        // the owner's two Clouds: each its own moods
        assertEquals(listOf("Bittersweet", "Groovy"), l.find("Clouds", "Imagine Dragons", "Evolve - Sessions", 227.0)!!.should)
        assertTrue(l.find("Clouds", "Imagine Dragons", "Speak To Me", 298.0)!!.right)
        // and written again, each line is what it was
        assertEquals(all, r.all(r.add("", all)))
        val plain = all.filter { it.anyCopy }
        assertEquals("a song's example for any copy gives way to a newer one made on an album", emptyList<String>(),
            all.filter { it !in r.current(all) && (!it.anyCopy || all.none { o -> !o.anyCopy && o.song == it.song && o.at >= it.at }) }.map { it.title })
        // re-marking every one of them on its album loses none
        val again = r.add(r.add("", plain), plain.map { r.of(Track("x", title = it.title, artist = it.artist, album = "Album", duration = 100.0), listOf("Calm"), true, at = Long.MAX_VALUE) })
        assertEquals(plain.map { it.key }.toSet(), r.all(again).filter { it.anyCopy }.map { it.key }.toSet())
        assertEquals(plain.size, r.current(r.all(again)).size)
    }

    @Test fun theSameRecordingElsewhereIsTheSameSong() {
        val l = look(r.line(r.of(old, listOf("Sad"), true, at = 5)))
        // the album's other edition, whatever its length; the single or a compilation with the same recording
        assertEquals(listOf("Sad"), l.moods(old.copy(album = "First Songs (Deluxe Edition)", duration = 0.0)))
        assertEquals(listOf("Sad"), l.moods(old.copy(album = "Clouds - Single", duration = 251.6)))
        assertEquals(listOf("Sad"), l.moods(old.copy(album = "", duration = 250.2)))
        // another length on another album, or no length to go by: not it
        assertNull(l.moods(old.copy(album = "Clouds - Single", duration = 260.0)))
        assertNull(l.moods(old.copy(album = "Clouds - Single", duration = 0.0)))
    }

    @Test fun aSongWithNoAlbumIsToldApartToo() {
        val bare = old.copy(album = "")
        val text = r.add("", listOf(r.of(bare, listOf("Sad"), true, at = 5)))
        assertEquals(listOf("Sad"), look(text).moods(bare))
        assertNull(look(text).moods(session))
    }

    @Test fun theLineGoesAndComesBackAndOlderAppsReadIt() {
        val e = r.of(old, listOf("Happy"), false, listOf("Sad"), 7)
        assertEquals(e, r.parse(r.line(e)))
        assertEquals(e.copy(words = "About rain."), r.parse(r.line(e.copy(words = "About rain."))))
        assertEquals(listOf("Clouds", "Made Up Band", "Happy", "wrong", "Sad", "7", "", "First Songs EP", "251"), r.line(e).split("\t"))
    }

    @Test fun aSyncBringsBoth() {
        val a = r.line(r.of(old, listOf("Sad"), true, at = 5)); val b = r.line(r.of(session, listOf("Happy"), true, at = 6))
        assertEquals(2, r.all(a + "\n" + b).size)
        assertEquals(listOf("Later Sessions"), r.came(a, a + "\n" + b).map { it.album })
    }

    @Test fun putInTheBaseAppTheyLeaveYours() {
        val mine = listOf(r.of(old, listOf("Sad"), true, at = 5), r.of(session, listOf("Happy"), true, at = 5))
        // with its album: only that one leaves; without (a line made as before): matched by the moment
        assertEquals(listOf(mine[1]), r.yours(mine, listOf(mine[0])))
        assertEquals(emptyList<MoodExampleRules.Example>(), r.yours(listOf(mine[0]), listOf(before("Sad", at = 5))))
    }
}
