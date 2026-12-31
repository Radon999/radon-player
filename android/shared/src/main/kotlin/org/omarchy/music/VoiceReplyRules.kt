package org.omarchy.music

/** (8.4.33, the owner's) What the DJ says back after a hands-free command ("Okay, added to the queue"), a few ways
 *  each so it doesn't sound the same every time. {song}, {artist}, {name} and {n} are filled in. Said in the voice
 *  chosen in the DJ tab, in the DJ and anywhere else. */
object VoiceReplyRules {
    val LINES: Map<String, List<String>> = mapOf(
        // ---- only in the DJ ----
        "skip_set" to listOf("Okay, new set.", "Skipping this set.", "Fair enough, something different.", "On to the next set.", "Got it, moving on."),
        "switch" to listOf("Okay, a new set after this song.", "Something else, right after this one.", "You got it, a new kind of set once this song's done.", "Sure, something different is next."),
        "quiet" to listOf("Okay.", "Sure, I'll keep it down.", "Got it."),
        "dj_stop" to listOf("Okay, the DJ is off. This song keeps playing.", "DJ off. I'll leave you with this one.", "Alright, signing off."),
        "what_set" to listOf("This is {name}.", "You're in {name}.", "Right now it's {name}."),
        "not_in_dj" to listOf("That only works in the DJ.", "That's one for the DJ. Say start the DJ first.", "The DJ isn't on right now."),
        // ---- the DJ anywhere ----
        "dj_start" to listOf("Okay, I'll take it from here, right after this song.", "DJ on. Starting after this one.", "Leave it to me. After this song, I'm on.", "You got it, the DJ starts after this song."),
        // ---- playing ----
        "pause" to listOf("Paused.", "Okay, pausing.", "Holding it here."),
        "play" to listOf("Okay.", "Here we go.", "Back on."),
        "next" to listOf("Skipping.", "Next one.", "Okay, next."),
        "skip_n" to listOf("Skipping {n} songs.", "Okay, {n} ahead.", "Jumping {n} songs on."),
        "remove_next" to listOf("Okay, {song} is out.", "Skipping {song} when it comes.", "Done, the next one's gone."),
        "undo_hands" to listOf("Okay, {n} songs taken out. Back to your queue after this one.", "Done. The {n} songs you asked for are out, and your queue goes on.", "Your queue is back as it was, without those {n} songs."),
        "undo_hands_one" to listOf("Okay, that song is out. Your queue goes on after this one.", "Done, the song you asked for is out. Back to your queue."),
        "undo_hands_none" to listOf("There's nothing left in the queue that you asked for hands-free.", "Your queue has no hands-free songs waiting."),
        "prev" to listOf("Going back.", "Back one.", "Okay, the last one again."),
        "restart" to listOf("From the top.", "Starting it over.", "One more time."),
        "seek_ahead" to listOf("Skipping ahead {n} seconds.", "Forward {n} seconds."),
        "seek_back" to listOf("Back {n} seconds.", "Going back {n} seconds."),
        "volume_up" to listOf("Louder.", "Turning it up.", "Okay, up a bit."),
        "volume_down" to listOf("Quieter.", "Turning it down.", "Okay, down a bit."),
        "volume" to listOf("Volume {n}.", "Okay, {n} percent."),
        "mute" to listOf("Muted.", "Okay, sound off."),
        "unmute" to listOf("Sound's back.", "Unmuted."),
        "sleep" to listOf("Okay, the music stops in {n} minutes.", "Sleep timer set for {n} minutes.", "Got it, {n} minutes."),
        "sleep_off" to listOf("Sleep timer off.", "Okay, no sleep timer.", "Cancelled the sleep timer."),
        // ---- the queue ----
        "reshuffle" to listOf("Reshuffled. The songs from earlier are back in the mix.", "Okay, shuffled again.", "Mixed it up. Some earlier ones might come back round."),
        "shuffle_on" to listOf("Shuffle on.", "Okay, shuffling."),
        "shuffle_off" to listOf("Shuffle off.", "Okay, in order from here."),
        "repeat_all" to listOf("Repeat on.", "Okay, the queue will go round again.", "Repeating the queue."),
        "repeat_one" to listOf("Repeating this song.", "Repeat one is on.", "Okay, this one on repeat."),
        "repeat_off" to listOf("Repeat off.", "Okay, no more repeats."),
        // ---- songs, albums, playlists, sets ----
        "play_song" to listOf("Here's {song} by {artist}.", "Okay, {song}.", "Playing {song} by {artist} now.", "You got it, {song}."),
        "play_after" to listOf("Okay, {song} plays right after this song.", "{song} by {artist}, coming on after this one.", "Got it, {song} plays next.", "Sure, {song} is next, after this song."),
        "add_next" to listOf("Okay, {song} comes on next.", "{song} by {artist}, right after this one.", "Got it, {song} comes next.", "Added. {song} is next."),
        "add_end" to listOf("Added {song} to the end of the queue.", "Okay, {song} is at the end.", "{song} is in, at the back of the queue."),
        "again_later" to listOf("Okay, this one comes back at the end of the queue.", "Added it to the end again.", "I'll play this one again later."),
        "album" to listOf("Okay, {name} comes on after this song.", "The album {name}, right after this song.", "Added {name} to the queue, after this one."),
        "this_album" to listOf("Okay, the rest of this album comes on after this one.", "This album, after this song.", "Added the album to the queue."),
        "this_artist" to listOf("More from {artist}, after this song.", "Okay, more {artist} coming up.", "Added more songs by {artist}."),
        "playlist" to listOf("Okay, {name} comes on after this song.", "Your {name} playlist, after this song.", "Added {name} to the queue."),
        "favorites" to listOf("Your favorites, after this song.", "Okay, your favorites come on after this one.", "Added your favorites to the queue."),
        "play_later" to listOf("Your listen later songs, after this one.", "Okay, your listen later songs come on after this one."),
        "radio" to listOf("Okay, songs like this one coming up.", "A radio from this song, after this one.", "Got it, more like this, next."),
        "set_dj" to listOf("Okay, {name} after this song.", "You got it. {name}, once this one's done.", "{name}, coming up after this one.", "Sure. {name} is next."),
        "set_queue" to listOf("Okay, {name} added to the queue, after this song.", "{name}, coming right up.", "Added {name} after this one.", "Got it, {name} is in the queue."),
        "ask_dj" to listOf("Okay, {name} after this song.", "You got it, {name} is next.", "Looking for {name}. It's on after this one."),
        // (the owner's) outside the DJ, a set added says how many songs, and says when they've all played
        "set_count" to listOf("Okay, {name}: {n} songs, right after this one.", "Added {n} songs of {name}, after this song.",
            "{name} is in the queue: {n} songs, starting after this one.", "Got it. {n} songs of {name}, starting after this one."),
        "set_count_one" to listOf("Okay, {name}: 1 song, right after this one.", "Added 1 song of {name}, after this song."),
        // (8.4.35) Command behavior: Play now. The same, said as playing now
        "switch_now" to listOf("Okay, a new set, starting now.", "Something else, right now.", "You got it, a new kind of set."),
        "dj_start_now" to listOf("Okay, I'll take it from here.", "DJ on.", "Leave it to me."),
        "album_now" to listOf("Okay, here's {name}.", "The album {name}, playing now.", "Playing {name}."),
        "this_album_now" to listOf("Okay, the rest of this album.", "This album, playing on.", "The rest of the album, now."),
        "this_artist_now" to listOf("More from {artist}, now.", "Okay, more {artist}.", "Playing more by {artist}."),
        "playlist_now" to listOf("Okay, here's {name}.", "Your {name} playlist, playing now.", "Playing {name}."),
        "favorites_now" to listOf("Your favorites, playing now.", "Okay, here are your favorites."),
        "play_later_now" to listOf("Your listen later songs, playing now.", "Okay, here are your listen later songs."),
        "radio_now" to listOf("Okay, songs like that one.", "A radio from that song, playing now."),
        "set_dj_now" to listOf("Okay, {name}, starting now.", "You got it. {name}.", "Here's {name}."),
        "set_queue_now" to listOf("Okay, {name}, playing now.", "{name}, here it is.", "Here's {name}."),
        "ask_dj_now" to listOf("Okay, {name}, starting now.", "You got it, here's {name}."),
        "set_count_now" to listOf("Okay, {name}: {n} songs, starting now.", "Here's {name}, {n} songs.", "{n} songs of {name}, playing now."),
        "set_count_one_now" to listOf("Okay, {name}: 1 song, playing now."),
        "ask_queue_now" to listOf("Okay, {name}, playing now.", "Here's {name}."),
        "surprise_now" to listOf("Leave it to me.", "Okay, something you might not expect.", "Surprise."),
        "set_done" to listOf("That's the end of {name}. Back to your queue.", "{name} is done. Now back to your own queue.",
            "That was the last of {name}. Back to what you had on.", "{name} is over. Back to your queue now."),
        "set_done_last" to listOf("That was the end of {name}.", "{name} is done, and so is the queue."),
        "ask_queue" to listOf("Okay, {name} added to the queue.", "Added {name}, after this song.", "{name}, coming right up."),
        "surprise" to listOf("Leave it to me.", "Okay, something you might not expect, after this one.", "Surprise coming up."),
        // ---- this song ----
        "like" to listOf("Added to your favorites.", "Okay, favorited.", "Saved to your favorites.", "Nice one. It's in your favorites."),
        "unlike" to listOf("Removed from your favorites.", "Okay, unfavorited."),
        "later" to listOf("Saved for later.", "Okay, it's in listen later.", "Added to listen later."),
        "library" to listOf("Added to your library.", "Okay, it's in your library now.", "Kept."),
        "download" to listOf("Downloading it.", "Okay, downloading {song}.", "It's downloading."),
        "follow" to listOf("Following {artist}. You'll hear about their new releases.", "Okay, you're following {artist}.", "Done, following {artist}."),
        "more_like" to listOf("Okay, more like this from now on.", "Got it, more songs like this one.", "Noted, more like this."),
        "less_like" to listOf("Okay, fewer like this.", "Got it, less like this one.", "Noted, less of this."),
        "never" to listOf("Okay, you won't hear that one again.", "Gone. I'll leave it out from now on.", "Got it, skipping it for good.", "Noted. That one's out."),
        "mood_right" to listOf("Thanks, the mood is kept.", "Good to know. Moods kept.", "Okay, marked right."),
        "mood_wrong" to listOf("Okay, it's in the mood edit queue.", "Got it, I'll queue it for a mood edit.", "Noted, queued to fix its mood."),
        "not_mood" to listOf("Okay, not {name}.", "Got it, it's no longer {name}.", "Noted, I'll take {name} off it."),
        "queue_mood" to listOf("Queued for a mood edit.", "Okay, it's in the mood edit queue.", "Added to the mood edits."),
        "queue_lyrics" to listOf("Queued for a lyrics edit.", "Okay, it's in the lyrics edit queue.", "Added to the lyrics edits."),
        "queue_clean" to listOf("Queued to swap for the other version.", "Okay, it's in the clean and explicit queue.", "Added to the clean and explicit changes."),
        "queue_cut" to listOf("Queued for a cut.", "Okay, it's in the cut queue.", "Added to the cuts."),
        "queue_colour" to listOf("Queued for a colour correction.", "Okay, it's in the colour queue.", "Added to the colour corrections."),
        "soundtrack" to listOf("Marked as a soundtrack.", "Okay, it's a soundtrack now.", "Got it, soundtrack."),
        "not_soundtrack" to listOf("Okay, not a soundtrack.", "Unmarked. It's not a soundtrack."),
        "repeat_dj" to listOf("The DJ doesn't repeat. Say play it again later, and I'll bring it back.", "No repeats in the DJ, but I can play it again later."),
        "shuffle_dj" to listOf("The DJ picks the order itself. Say skip set for something different.", "No shuffling in the DJ. Try skip set."),
        "listening" to listOf("Yes?", "I'm listening.", "Go ahead."),
        "which_playlist" to listOf("Which playlist?", "Sure. Which playlist?", "Okay, which one?"),
        "to_playlist" to listOf("Added to {name}.", "Okay, it's in {name}.", "Done, {name} has it now.", "Saved to {name}."),
        "already_in" to listOf("It's already in {name}.", "{name} has it already."),
        // ---- asking ----
        "what_playing" to listOf("This is {song} by {artist}.", "{song}, by {artist}.", "You're listening to {song} by {artist}."),
        "whats_next" to listOf("After this one, {song} by {artist}.", "Coming up, {song} by {artist}.", "After this, {song}."),
        "nothing_next" to listOf("Nothing's queued after this one.", "This is the last one in the queue."),
        "what_album" to listOf("It's from {name}.", "That's on {name}."),
        "what_year" to listOf("It came out in {n}.", "That one's from {n}."),
        "what_tempo" to listOf("About {n} beats a minute.", "It's around {n} BPM."),
        "time_left" to listOf("{name} left.", "About {name} to go."),
        "queue_left" to listOf("{n} songs left in the queue.", "There are {n} more to come."),
        "play_count" to listOf("You've played this {n} times.", "{n} plays so far.", "This one's at {n} plays."),
        "play_count_none" to listOf("I don't have any plays of this one yet.", "This might be your first time."),
        "what_mood" to listOf("It's {name}.", "I have it as {name}."),
        "no_mood" to listOf("It doesn't have a mood yet.", "No mood for this one yet."),
        "no_info" to listOf("I don't know that one.", "I'm not sure about that one."),
        // ---- when it doesn't work ----
        // (8.4.34, the owner's) a song asked for by name, several artists having one: the DJ asks whose
        "which_artist" to listOf("There's more than one {song}. Do you mean the one by {name}?", "I found a few songs called {song}, by {name}. Which one?",
            "Which {song}? There's one by {name}.", "{song} by {name}? Which one would you like?"),
        "which_album" to listOf("There's more than one album called {song}. Do you mean the one by {name}?", "I found a few albums called {song}, by {name}. Which one?",
            "Which {song}? There's an album by {name}."),
        // (9.2.6) "play ten songs", and no artist heard
        "by_who" to listOf("Songs by who?", "Which artist?", "Sure, by who?"),
                "which_unclear" to listOf("Sorry, I didn't catch which one. Ask me again with the artist's name.", "I didn't get which one. Try saying it with the artist too."),
        // (8.4.36, the owner's) multi-queue: listening for song after song until "stop listening"
        "multi_start" to listOf("Go ahead, name your songs. Say stop listening when you're done.", "Okay, list them. Say stop listening when that's all.", "Ready. Name the songs, then say stop listening."),
        "multi_done" to listOf("Added {n} songs to the queue.", "Okay, {n} songs are in the queue.", "Got it, {n} songs queued up in order."),
        "multi_one" to listOf("Added {song} to the queue.", "Okay, {song} is in the queue."),
        "multi_none" to listOf("I didn't catch any songs to add.", "No songs were added, I didn't find any of them."),
        "multi_missed" to listOf("I couldn't find {name}.", "{name} wasn't in your songs."),
        "cancelled" to listOf("Okay, cancelled.", "Never mind, then.", "Alright, nothing done."),
        "multi_cancelled" to listOf("Okay, cancelled. Nothing was added.", "Alright, the list is dropped. Nothing added."),
        "stop_listening" to listOf("Okay.", "Alright.", "Sure."),
        "not_found" to listOf("Sorry, I couldn't find {name}.", "I looked, but {name} isn't anywhere I can play it.", "Hmm, no {name} that I can find."),
        "no_playlist" to listOf("I couldn't find a playlist called {name}.", "There's no playlist called {name}."),
        "nothing_playing" to listOf("Nothing's playing right now.", "There's no song on right now."),
        "cant" to listOf("I can't do that with this song.", "That doesn't work for this one."),
        "unknown" to listOf("Sorry, I didn't catch that.", "I didn't get that. Try again with hey DJ.", "Say that again?"),
    )

    /** The line for key, with the names filled in (the first one; [pick] chooses among them). */
    fun fill(line: String, song: String = "", artist: String = "", name: String = "", n: Int = 0): String =
        line.replace("{song}", song).replace("{artist}", artist).replace("{name}", name).replace("{n}", n.toString())

    /** "3 minutes and 20 seconds" for time left. */
    fun duration(seconds: Int): String {
        val m = seconds / 60; val s = seconds % 60
        return when {
            m == 0 -> "$s second${if (s != 1) "s" else ""}"
            s == 0 -> "$m minute${if (m != 1) "s" else ""}"
            else -> "$m minute${if (m != 1) "s" else ""} and $s second${if (s != 1) "s" else ""}"
        }
    }
}
