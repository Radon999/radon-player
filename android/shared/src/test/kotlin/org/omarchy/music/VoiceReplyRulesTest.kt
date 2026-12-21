package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceReplyRulesTest {
    /** Every command the parser gives has something to say back. */
    @Test fun everyCommandHasReplies() {
        val kinds = listOf("skip_set", "switch", "quiet", "dj_stop", "dj_start", "pause", "play", "next", "skip_n", "remove_next",
            "prev", "restart", "seek_ahead", "seek_back", "volume_up", "volume_down", "volume", "mute", "unmute", "sleep", "sleep_off",
            "reshuffle", "shuffle_on", "shuffle_off", "repeat_all", "repeat_one", "repeat_off", "play_song", "add_next", "add_end",
            "again_later", "album", "this_album", "this_artist", "playlist", "favorites", "play_later", "radio", "set_dj", "set_queue",
            "ask_dj", "ask_queue", "surprise", "like", "unlike", "later", "library", "download", "follow", "more_like", "less_like",
            "never", "mood_right", "mood_wrong", "not_mood", "queue_mood", "queue_lyrics", "queue_clean", "queue_cut", "queue_colour",
            "soundtrack", "not_soundtrack", "to_playlist", "which_playlist", "what_playing", "whats_next", "what_album", "what_year",
            "what_tempo", "time_left", "queue_left", "play_count", "what_mood", "not_found", "unknown", "nothing_playing")
        for (k in kinds) assertTrue(k, (VoiceReplyRules.LINES[k]?.size ?: 0) >= 2 || k in setOf("quiet"))
    }
    @Test fun namesFilledIn() = assertEquals("Okay, Ashtray is up next.",
        VoiceReplyRules.fill(VoiceReplyRules.LINES.getValue("add_next")[0], song = "Ashtray", artist = "Hippo Campus"))
    @Test fun timeLeftSaid() {
        assertEquals("3 minutes and 20 seconds", VoiceReplyRules.duration(200))
        assertEquals("1 minute", VoiceReplyRules.duration(60))
        assertEquals("45 seconds", VoiceReplyRules.duration(45))
    }
}
