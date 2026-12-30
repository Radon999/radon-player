package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** (8.4.54) The "All commands" ⓘ: every command, every way to say it, made from the patterns themselves. */
class AllCommandsTest {
    @Test fun aPatternReadsAsTheWaysToSayIt() {
        assertEquals(listOf("skip [this / the] set", "next set"), RegexWords.ways("skip (?:this |the )?set|next set"))
        assertEquals(listOf("skip ahead <number> second(s)"), RegexWords.ways("skip ahead (\\d+|one) seconds?", marks = mapOf("(\\d+|one)" to "<number>")))
        assertEquals(listOf("play [the song] <song> by <artist>"), RegexWords.ways("play (?:the song )?(.+?) by (.+)", listOf("song", "artist")))
        assertEquals(listOf("(shuffle / play) my <name> playlist"), RegexWords.ways("(shuffle|play) my (.+?) playlist", listOf("name")))
        assertEquals(listOf("I'm done with the DJ"), RegexWords.ways("i'm done with the dj"))
    }

    @Test fun everyCommandIsInTheList() {
        assertEquals("every command is in the All commands list", emptyList<String>(), VoiceCommandRules.unlisted())
    }

    @Test fun theListHasEveryWay() {
        assertTrue(VoiceCommandRules.waysOf("skip_set").contains("skip [this / the / to the next / to another / over this / past this] [whole / entire / current] set [please]"))
        assertTrue(VoiceCommandRules.waysOf("play_song").contains("play [the song] <song> by <artist>"))
        assertTrue(VoiceCommandRules.waysOf("seek_ahead").contains("(skip / go / jump / fast forward / move) (ahead / forward) [by] <number> second(s)"))
        assertTrue(VoiceCommandRules.waysOf("set:voiceasked").any { "most requested" in it })
        val all = VoiceCommandRules.ALL_HELP
        for (s in listOf("Deep cuts", "Most requested", "Night drive", "One-hit wonders", "\"spacey\"", "\"pump me up\"", "never mind", "keep"))
            assertTrue("the list names $s", s in all)
        // (9.2.5) every way to say "a lot of", and what <a lot> and <play> stand for
        for (s in listOf("\"plenty\"", "[a / an / quite a / such a]", "/ bunch / ton /", "\"put on\"", "<artist> marathon", "keep playing <artist>", "[<play>] <a lot> by <artist>"))
            assertTrue("the list has $s", s in all)
        for (s in listOf("<hands-free queue>", "<undo>", "Undo the hands-free queue", "(normal / regular / original")) assertTrue("the list has $s", s in all)
        assertTrue("undo hands-free queue" in VoiceCommandRules.HELP)
        assertTrue("play a bunch of <artist>" in VoiceCommandRules.HELP && "ten songs by" in VoiceCommandRules.HELP)
        assertTrue("it is long: every way (${all.length} letters)", all.length > VoiceCommandRules.HELP.length * 2)
        // Kept for the checks to show (the shared module's build folder)
        java.io.File(System.getProperty("user.dir"), "build").apply { mkdirs() }.resolve("all-commands.txt").writeText(all)
    }
}
