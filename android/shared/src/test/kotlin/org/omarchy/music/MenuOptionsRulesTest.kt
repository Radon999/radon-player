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

    @Test fun playSelectAndTheOnesOfThePlaceAreAlwaysThere() {
        for (l in listOf("Play", "Play now", "Select…", "Remove from this playlist", "Remove from the queue", "Hide from stats", "Remove from Listen later",
            "Leave out (don't offer again)", "Hide from Imagine Dragons's page", "Copy from the PC")) assertNull(l, R.idOf(l))
    }

    @Test fun theOnesLeftOutAreNotInTheMenu() {
        val rows = listOf("Play", "Shuffle play", "Song radio (songs like this)", "Queue a mood edit (look at its moods later)", "Select…")
        val hidden = R.toggled(R.toggled(emptySet(), "radio"), "q_mood")
        assertEquals(listOf("Play", "Shuffle play", "Select…") to 2, R.shown(rows, hidden) { it })
        assertEquals(rows to 0, R.shown(rows, emptySet()) { it })
        assertEquals("ticked again: back", setOf("q_mood"), R.toggled(hidden, "radio"))
        assertEquals("an option that isn't in this menu takes nothing off", rows to 0, R.shown(rows, setOf("delete")) { it })
    }

    @Test fun theOptionsGoInYourOrderAndTheFixedOnesStayPut() {
        val rows = listOf("Play", "Shuffle play", "Song radio (songs like this)", "Remove from this playlist", "Add to the queue", "Select…")
        val order = R.moved(R.moved(R.order(""), "queue", -1), "queue", -1).let { o -> generateSequence(o) { R.moved(it, "queue", -1) }.first { it[0] == "queue" } }
        assertEquals(listOf("Play", "Add to the queue", "Shuffle play", "Remove from this playlist", "Song radio (songs like this)", "Select…"),
            R.ordered(rows, order) { it })
        assertEquals("the app's own order changes nothing", rows, R.ordered(rows, R.order("")) { it })
    }

    @Test fun theOrderIsKeptAndNewOptionsGoAfterIt() {
        val all = R.ALL.map { it.id }
        assertEquals(all, R.order("")); assertEquals("", R.writeOrder(all))
        val mine = R.moved(all, "shuffle", 1)
        assertEquals("radio", mine[0]); assertEquals("shuffle", mine[1])
        assertEquals(mine, R.order(R.writeOrder(mine)))
        assertEquals("dragged three places down", listOf("radio", "more", "less", "shuffle"), R.dragged(all, "shuffle", 3).take(4))
        assertEquals("dragged past the top: first", "queue", R.dragged(all, "queue", -99)[0])
        assertEquals("…past the foot: last", "shuffle", R.dragged(all, "shuffle", 999).last())
        assertEquals(all.size, R.dragged(all, "queue", -3).toSet().size); assertEquals(all, R.dragged(all, "queue", 0))
        assertEquals("at the top already", all, R.moved(all, "shuffle", -1)); assertEquals(all, R.moved(all, all.last(), 1))
        // an order saved before an option existed: that option comes after the ones named
        assertEquals(listOf("speed", "radio") + all.filter { it != "speed" && it != "radio" }, R.order("speed\nnothing\nradio\nspeed"))
        assertEquals("2 options left out, in your own order", R.note(setOf("speed", "radio"), mine))
        assertEquals("Every option is in the menu", R.note(emptySet(), all))
    }

    @Test fun theChoiceIsKeptAndEveryOptionIsItsOwn() {
        val hidden = setOf("speed", "radio")
        assertEquals(hidden, R.parse(R.write(hidden)))
        assertTrue(R.parse("nothing\n\nplay").isEmpty())
        assertEquals(R.ALL.size, R.ALL.map { it.id }.toSet().size)
        for (o in R.ALL) for (s in o.starts) assertEquals("“$s” is ${o.id}'s", o.id, R.idOf(s))
        assertEquals("2 options left out", R.note(hidden)); assertEquals("Every option is in the menu", R.note(emptySet()))
    }
}
