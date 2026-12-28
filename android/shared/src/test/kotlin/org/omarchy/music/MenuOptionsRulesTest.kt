package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuOptionsRulesTest {
    private val R = MenuOptionsRules

    @Test fun eachRowOfTheMenuIsItsOption() {
        assertEquals("q_cut", R.idOf("Queue a cut/separate (cut its ends, or separate a hidden track, later)"))
        assertEquals("cut", R.idOf("Cut/Separate… (take silence off its ends, or make a hidden track its own song)"))
        assertEquals("fav", R.idOf("Remove from favorites")); assertEquals("fav", R.idOf("Add to favorites"))
        assertEquals("album", R.idOf("Go to album “Night Visions”")); assertEquals("artist", R.idOf("Go to Imagine Dragons"))
        assertEquals("download", R.idOf("Remove download")); assertEquals("share", R.idOf("Share")); assertEquals("card", R.idOf("Share as a picture card…"))
        assertEquals("more", R.idOf("More like this: on (tap to undo)")); assertEquals("noauto", R.idOf("Let autoplay, radios and the DJ put it in again"))
        assertEquals("follow", R.idOf("Unfollow 2 artists")); assertEquals("later_album", R.idOf("Listen later: the album's songs I don't have"))
    }

    /** (9.1.7, the owner's) Every option can be moved and left out, the ones only some places have too. */
    @Test fun theOnesOfAPlaceAreOptionsToo() {
        for ((l, id) in listOf("Play" to "play", "Play now" to "play_now", "Play after the current song" to "next", "Select…" to "select", "Remove from this playlist" to "unlist",
            "Remove from the queue" to "unqueue", "Hide from stats" to "unstat", "Remove from Listen later" to "later", "Hide from Imagine Dragons's page" to "artist_page",
            "Show on Imagine Dragons's page" to "artist_page", "Copy from the PC" to "copy_there", "Copy the names" to "copy", "Delete from the PC…" to "delete_there",
            "Delete permanently…" to "delete", "Add to “Rayman”" to "add_open", "Undo: 2 other songs counted as this one" to "mine_undo", "Not this mood…" to "not_mood"))
            assertEquals(l, id, R.idOf(l))
        assertNull(R.idOf(R.footText(2)))
    }

    /** The owner's: Remove from this playlist at the top; in a list where it isn't, the rest are as they were. */
    @Test fun removeFromThisPlaylistAtTheTop() {
        val order = R.dragged(R.order(""), "unlist", -999)
        assertEquals(listOf("Remove from this playlist", "Play", "Shuffle play", "Select…"), R.ordered(listOf("Play", "Shuffle play", "Remove from this playlist", "Select…"), order) { it })
        assertEquals(listOf("Play", "Shuffle play", "Select…"), R.ordered(listOf("Play", "Shuffle play", "Select…"), order) { it })
        assertEquals(order, R.order(R.writeOrder(order)))
    }

    @Test fun theOnesLeftOutAreNotInTheMenu() {
        val rows = listOf("Play", "Shuffle play", "Song radio (songs like this)", "Queue a mood edit (look at its moods later)", "Select…")
        val hidden = R.toggled(R.toggled(emptySet(), "radio"), "q_mood")
        assertEquals(listOf("Play", "Shuffle play", "Select…") to 2, R.shown(rows, hidden) { it })
        assertEquals(rows to 0, R.shown(rows, emptySet()) { it })
        assertEquals("ticked again: back", setOf("q_mood"), R.toggled(hidden, "radio"))
        assertEquals("an option that isn't in this menu takes nothing off", rows to 0, R.shown(rows, setOf("delete")) { it })
    }

    @Test fun theOptionsGoInYourOrder() {
        val rows = listOf("Play", "Shuffle play", "Song radio (songs like this)", "Add to the queue", "Remove from this playlist", "Select…")
        val order = R.moved(R.moved(R.order(""), "queue", -1), "queue", -1).let { o -> generateSequence(o) { R.moved(it, "queue", -1) }.first { it[0] == "queue" } }
        assertEquals(listOf("Add to the queue", "Play", "Shuffle play", "Song radio (songs like this)", "Remove from this playlist", "Select…"),
            R.ordered(rows, order) { it })
        assertEquals("the app's own order changes nothing", rows, R.ordered(rows, R.order("")) { it })
    }

    /** The ☰ menu's hidden entries were kept under the same name: one's choice wiped the other's. */
    @Test fun keptApartFromTheMainMenusHiddenEntries() {
        assertEquals("what was left out before is still", setOf("speed", "radio"), R.hidden("", "speed\nradio"))
        assertEquals("the other menu's are no options", setOf("speed"), R.hidden("", "speed;music|dj;eq|"))
        assertEquals(setOf("play"), R.hidden(R.keep(setOf("play")), "speed")); assertEquals("none left out is remembered", emptySet<String>(), R.hidden(R.keep(emptySet()), "speed"))
    }

    @Test fun theOrderIsKeptAndNewOptionsGoAfterIt() {
        val all = R.ALL.map { it.id }
        assertEquals(all, R.order("")); assertEquals("", R.writeOrder(all))
        val mine = R.moved(all, "shuffle", 1)
        assertEquals(1, mine.indexOf("shuffle") - mine.indexOf("radio"))
        assertEquals(mine, R.order(R.writeOrder(mine)))
        assertEquals("dragged three places down", listOf("radio", "more", "less", "shuffle"), R.dragged(all, "shuffle", 3).drop(all.indexOf("shuffle")).take(4))
        assertEquals("dragged past the top: first", "queue", R.dragged(all, "queue", -99)[0])
        assertEquals("…past the foot: last", "shuffle", R.dragged(all, "shuffle", 999).last())
        assertEquals(all.size, R.dragged(all, "queue", -3).toSet().size); assertEquals(all, R.dragged(all, "queue", 0))
        assertEquals("at the top already", all, R.moved(all, all[0], -1)); assertEquals(all, R.moved(all, all.last(), 1))
        // an order saved before some options existed (9.1.6's had no Play, Select… or place's own): each goes after the one it follows
        val new = setOf("play_now", "unqueue", "play", "pair", "not_mood", "plays_why", "have_here", "unstat", "copy_there", "delete_there", "mine_undo", "artist_page", "add_open", "unlist", "select")
        val old = R.moved(all.filter { it !in new }, "speed", -1)
        val now = R.order(old.joinToString("\n") + "\nnothing\nspeed")
        assertEquals(old, now.filter { it !in new }); assertEquals(all.toSet(), now.toSet()); assertEquals(all.size, now.size)
        assertEquals(listOf("play_now", "unqueue", "play", "shuffle"), now.take(4)); assertEquals("select", now.last())
        assertEquals("2 options left out, in your own order", R.note(setOf("speed", "radio"), mine))
        assertEquals("Every option is in the menu", R.note(emptySet(), all))
    }

    @Test fun theChoiceIsKeptAndEveryOptionIsItsOwn() {
        val hidden = setOf("speed", "radio")
        assertEquals(hidden, R.parse(R.write(hidden)))
        assertTrue(R.parse("nothing\n\nplays?").isEmpty())
        assertEquals(R.ALL.size, R.ALL.map { it.id }.toSet().size)
        for (o in R.ALL) for (s in o.starts) assertEquals("“$s” is ${o.id}'s", o.id, R.idOf(s))
        assertEquals("2 options left out", R.note(hidden)); assertEquals("Every option is in the menu", R.note(emptySet()))
    }
}
