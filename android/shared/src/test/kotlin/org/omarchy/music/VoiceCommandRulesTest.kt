package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandRulesTest {
    private fun p(s: String) = VoiceCommandRules.parse(s)
    private fun kind(s: String) = p(s).kind
    private fun all(kind: String, vararg said: String) = said.forEach { assertEquals("“$it”", kind, kind(it)) }

    @Test fun theWakeWordAndPoliteWordsAreDropped() {
        assertEquals("pause", kind("Hey DJ, pause"))
        assertEquals("pause", kind("hey radon can you please pause the music for me"))
        assertEquals("next", kind("Radon, skip this song please."))
    }

    @Test fun onlyInTheDj() {
        all("skip_set", "skip set", "skip this set", "skip the set", "skip to the next set", "skip the whole set")
        all("switch", "next set", "new set", "change the set", "give me a new set", "another set please")
        all("switch", "switch it up", "something else", "play something else")
        all("what_set", "what set is this", "what kind of set is this")
        all("quiet", "be quiet", "skip the talk", "stop talking")
        all("dj_stop", "stop the DJ", "turn off the DJ")
        assertTrue(p("skip set").djOnly)
        assertTrue(!p("pause").djOnly)
        all("dj_start", "start the DJ", "DJ, take over", "take over")
    }

    @Test fun playing() {
        all("pause", "pause", "stop", "stop the music", "hold on")
        all("play", "play", "resume", "keep going", "unpause")
        all("next", "skip", "next", "next song", "skip this")
        all("prev", "go back", "previous", "last song", "play that again")
        all("restart", "restart", "start this song over", "from the top", "run it back")
        assertEquals(30, p("skip ahead 30 seconds").n)
        assertEquals(-10, p("go back 10 seconds").n)
        assertEquals(-15, p("rewind fifteen seconds").n)
        all("volume_up", "louder", "turn it up", "volume up")
        all("volume_down", "quieter", "turn it down", "volume down", "too loud")
        assertEquals(VoiceCommandRules.Cmd("volume", n = 50), p("volume 50"))
        assertEquals(VoiceCommandRules.Cmd("volume", n = 40), p("set the volume to 40 percent"))
        assertEquals(VoiceCommandRules.Cmd("sleep", n = 30), p("stop in 30 minutes"))
        assertEquals(VoiceCommandRules.Cmd("sleep", n = 60), p("sleep timer one hour"))
        assertEquals(VoiceCommandRules.Cmd("sleep", n = 20), p("set a sleep timer for 20 minutes"))
        all("sleep_off", "cancel the sleep timer", "turn off the sleep timer")
    }

    @Test fun theQueue() {
        all("reshuffle", "reshuffle", "shuffle again", "mix it up")
        all("shuffle_on", "shuffle on", "turn shuffle on", "turn on shuffle", "shuffle")
        all("shuffle_off", "shuffle off", "turn shuffle off", "turn off shuffle", "stop shuffling")
        all("repeat_all", "set repeat", "repeat on", "repeat all", "turn repeat on")
        all("repeat_one", "set repeat one", "repeat one", "repeat this song", "repeat 1")
        all("repeat_off", "turn repeat off", "repeat off", "stop repeating")
    }

    @Test fun asking() {
        all("what_playing", "what's playing", "what song is this", "who sings this")
        all("whats_next", "what's next", "what's coming up")
        all("about", "what's this song about", "what does this song mean")
        all("play_count", "how many times have I played this")
    }

    @Test fun thisSong() {
        all("to_playlist", "add this song to a playlist", "add this to a playlist", "add the playing song to a playlist", "add the current song to a playlist")
        assertEquals(VoiceCommandRules.Cmd("to_playlist", a = "road trip"), p("add this to my road trip playlist"))
        assertEquals(VoiceCommandRules.Cmd("to_playlist", a = "gym"), p("put this song in the playlist gym"))
        all("like", "like this song", "add this to my favorites", "favorite this", "I love this song")
        all("unlike", "unfavorite this", "remove this from my favorites")
        all("later", "save this for later", "add this to listen later")
        all("library", "add this to my library", "keep this one")
        all("download", "download this song")
        all("follow", "follow this artist")
        assertEquals(VoiceCommandRules.Cmd("follow", a = "hippo campus"), p("follow Hippo Campus"))
        all("more_like", "more like this")
        all("less_like", "less like this")
        all("never", "never play this again", "I don't like this", "don't play this in the DJ")
        all("mood_right", "the mood is right", "that mood is right", "right mood")
        all("mood_wrong", "the mood is wrong", "wrong mood")
        assertEquals(VoiceCommandRules.Cmd("not_mood", a = "Happy"), p("this isn't a happy song"))
        assertEquals(VoiceCommandRules.Cmd("not_mood", a = "Calm"), p("this is not chill"))
        assertEquals(VoiceCommandRules.Cmd("not_mood", a = "Sad"), p("not sad"))
        all("queue_mood", "queue a mood edit", "add this to the mood correction queue", "fix this song's mood later")
        all("queue_lyrics", "queue a lyrics edit", "the lyrics are wrong", "add the current song to the lyrics edit queue")
        all("queue_clean", "queue a clean version", "I want the clean version", "swap this for the explicit version", "queue an explicit change")
        all("queue_cut", "queue a cut", "this song needs cutting", "there's a hidden track in this")
        all("queue_colour", "queue a colour correction", "queue a color correction", "the colours are wrong on this")
        all("soundtrack", "mark this as a soundtrack", "mark this song as soundtrack", "this is a soundtrack")
        all("not_soundtrack", "this isn't a soundtrack", "not a soundtrack")
        all("this_album", "play this album", "play the album this song is from")
        all("radio", "start a radio from this song", "song radio", "play songs like this")
    }

    @Test fun songsAlbumsPlaylists() {
        assertEquals(VoiceCommandRules.Cmd("play_song", "ashtray", "hippo campus"), p("play Ashtray by Hippo Campus"))
        assertEquals(VoiceCommandRules.Cmd("add_next", "ashtray", "hippo campus"), p("add Ashtray by Hippo Campus next"))
        assertEquals(VoiceCommandRules.Cmd("add_next", "ashtray", "hippo campus"), p("can you play Ashtray by Hippo Campus next"))
        assertEquals(VoiceCommandRules.Cmd("add_end", "ashtray", "hippo campus"), p("add Ashtray by Hippo Campus to the end of the queue"))
        assertEquals(VoiceCommandRules.Cmd("album", "bambi", "hippo campus"), p("play the album Bambi by Hippo Campus"))
        assertEquals(VoiceCommandRules.Cmd("album", "bambi", ""), p("play the Bambi album"))
        assertEquals(VoiceCommandRules.Cmd("playlist", a = "road trip"), p("play my road trip playlist"))
        assertEquals(VoiceCommandRules.Cmd("playlist", a = "road trip", n = 1), p("shuffle my road trip playlist"))
        all("favorites", "play my favorites", "play my liked songs")
        all("play_later", "play my listen later")
        assertEquals(VoiceCommandRules.Cmd("ask", a = "songs by daft punk"), p("play songs by Daft Punk"))
        assertEquals(VoiceCommandRules.Cmd("ask", a = "the 80s"), p("play the 80s"))
        assertEquals(VoiceCommandRules.Cmd("ask", a = "indie"), p("put on some indie"))
    }

    @Test fun sets() {
        fun set(s: String) = p(s).let { assertEquals("“$s”", "set", it.kind); it.a }
        assertEquals("mood:Focus", set("give me a focus set"))
        // (8.4.41) the songs you ask for most, hands-free
        assertEquals("voiceasked", set("play the songs I always ask for"))
        assertEquals("voiceasked", set("play my most requested songs"))
        assertEquals("voiceasked", set("my requests"))
        assertEquals("mood:Focus", set("something to work out to"))
        assertEquals("mood:Happy", set("play something happy"))
        assertEquals("mood:Calm", set("I want something calm"))
        assertEquals("mood:Calm", set("something to relax to"))
        assertEquals("mood:Energetic", set("put on some energetic music"))
        assertEquals("mood:Romantic", set("give me some romantic songs"))
        assertEquals("mood:Bittersweet", set("a bittersweet set"))
        assertEquals("mostplayedby:hippo campus", set("give me a set of my most played songs by Hippo Campus"))
        assertEquals("mostplayedby:hippo campus", set("my top Hippo Campus songs"))
        assertEquals("mostplayedby:surfaces", set("play my most played Surfaces"))
        assertEquals("loopsby:cavetown", set("give me a set of my most replayed songs by Cavetown"))
        assertEquals("loopsby:cavetown", set("the Cavetown songs I put on repeat"))
        assertEquals("repeat", set("give me a set based on what I've been listening to recently"))
        assertEquals("repeat", set("play what I've been into lately"))
        assertEquals("repeat", set("my recent favorites"))
        assertEquals("mostplayed", set("my most played songs"))
        assertEquals("loops", set("can't let go"))
        assertEquals("throwback", set("throwbacks"))
        assertEquals("rediscover", set("songs I haven't heard in a while"))
        assertEquals("yearago", set("what was I listening to a year ago"))
        assertEquals("fresh", set("something new"))
        assertEquals("discover", set("discover new music"))
        assertEquals("deep", set("deep cuts"))
        assertEquals("nightdrive", set("night drive"))
        assertEquals("samemood", set("more of this mood"))
        assertEquals("journey", set("build it up"))
    }

    @Test fun more() {
        assertEquals(VoiceCommandRules.Cmd("skip_n", n = 2), p("skip two songs"))
        assertEquals(VoiceCommandRules.Cmd("skip_n", n = 3), p("skip 3 songs"))
        all("remove_next", "skip the next song", "remove the next song")
        all("mute", "mute"); all("unmute", "unmute")
        all("what_mood", "what mood is this", "why is this happy")
        all("what_album", "what album is this from"); all("what_year", "when did this come out")
        all("what_tempo", "what's the tempo", "what's the bpm")
        all("time_left", "how much time is left", "how long is this song")
        all("queue_left", "how many songs are left")
        all("this_artist", "more from this artist", "play more by them", "play this artist")
        all("again_later", "play this again later", "add this to the end of the queue", "queue this again")
        all("surprise", "surprise me", "play something random", "you pick")
    }

    @Test fun nothingUnderstood() {
        assertEquals("unknown", kind("the weather is nice"))
        assertEquals("unknown", kind(""))
    }

    @Test fun playlistNamesAreFound() {
        val names = listOf("Road Trip 2024", "Chill", "Gym hype", "Road")
        assertEquals(1, VoiceCommandRules.bestName("chill", names))
        assertEquals(1, VoiceCommandRules.bestName("my chill playlist", names))
        assertEquals(0, VoiceCommandRules.bestName("road trip", names))
        assertEquals(3, VoiceCommandRules.bestName("road", names))
        assertEquals(2, VoiceCommandRules.bestName("the gym", names))
        assertNull(VoiceCommandRules.bestName("jazz", names))
        assertNull(VoiceCommandRules.bestName("", names))
    }

    @Test fun artistSetsAndSongActions() {
        assertEquals("mostplayedby:hippo campus", VoiceCommandRules.parse("Hey DJ, play my most played Hippo Campus").a)
        assertEquals("to_playlist", VoiceCommandRules.parse("hey radon add this song to a playlist").kind)
        assertEquals("skip_set", VoiceCommandRules.parse("hey dj skip set").kind)
        // (8.4.35) "Hey DJ, listen" before the command
        assertEquals("skip_set", VoiceCommandRules.parse("hey dj listen skip set").kind)
        assertEquals("skip_set", VoiceCommandRules.parse("Hey DJ, listen. Skip set.").kind)
        assertTrue(VoiceCommandRules.parse("hey dj skip set").djOnly)
        assertEquals("repeat_one", VoiceCommandRules.parse("hey dj repeat this song").kind)
    }

    // ---- (8.4.34, the owner's) ----
    private fun set(s: String) = p(s).let { assertEquals("“$s”", "set", it.kind); it.a }

    @Test fun setsAskedForInOtherWords() {
        assertEquals("mood:Focus", set("Hey DJ, switch it up to something like focus"))
        assertEquals("mood:Happy", set("give me a happy set with the DJ"))
        assertEquals("mood:Happy", set("hey dj give me a happy set"))
        assertEquals("mood:Calm", set("change it to something chill"))
        assertEquals("mood:Calm", set("make the next set calm"))
        assertEquals("mood:Sad", set("the next set should be sad songs"))
        assertEquals("mood:Energetic", set("let's do a party set next"))
        assertEquals("mood:Happy", set("I'm in the mood for something happy"))
        assertEquals("mood:Romantic", set("how about some love songs"))
        assertEquals("mood:Dreamy", set("switch to dreamy"))
        assertEquals("mood:Focus", set("can the next set be a workout one"))
        assertEquals("throwback", set("switch it up to throwbacks"))
        assertEquals("mood:Groovy", set("I'm feeling groovy"))
        assertEquals("ask", kind("switch it up to some indie rock"))
        assertEquals("indie rock", p("switch it up to some indie rock").a)
        // the plain ones stay as they were
        all("switch", "switch it up", "change it up", "something different", "shake things up")
        all("volume", "turn it up to 80", "set the volume at 40")
    }

    @Test fun aSongByNameAlone() {
        assertEquals("title", p("play Creep").b)
        assertEquals("creep", p("play Creep").a)
        assertEquals("", p("play some indie rock").b)
        assertEquals("", p("play songs by Radiohead").b.let { if (kind("play songs by Radiohead") == "ask") it else "" })
        assertEquals("add_title", kind("add Ashtray to the queue"))
        assertEquals("add_title", kind("queue up Ashtray"))
        assertEquals(1, p("add Ashtray to the end of the queue").n)
        assertEquals("ashtray", p("add Ashtray next").a)
        assertEquals("again_later", kind("add this to the queue"))
        assertEquals("play_song", kind("play Creep by Radiohead"))
    }

    @Test fun whichArtistIsAnswered() {
        val names = listOf("Beach House", "Radiohead", "Imagine Dragons")
        assertEquals(1, VoiceCommandRules.whichOne("Radiohead", names))
        assertEquals(1, VoiceCommandRules.whichOne("the one by Radiohead", names))
        assertEquals(2, VoiceCommandRules.whichOne("imagine dragons please", names))
        assertEquals(0, VoiceCommandRules.whichOne("the first one", names))
        assertEquals(1, VoiceCommandRules.whichOne("the second one", names))
        assertEquals(2, VoiceCommandRules.whichOne("the last one", names))
        assertEquals(0, VoiceCommandRules.whichOne("beach house", names))
        assertNull(VoiceCommandRules.whichOne("Taylor Swift", names))
    }

    @Test fun moreWaysToSayThings() {
        all("pause", "hold up", "give me a second", "pause it for a sec")
        all("play", "carry on", "hit play", "go ahead", "start it back up")
        all("next", "change the song", "another song", "not feeling this one", "I'm not feeling this")
        all("prev", "back one", "play the previous one", "the song before")
        all("restart", "start over", "take it from the top", "replay this")
        all("volume_up", "a little louder", "I can't hear it", "bump it up", "too quiet")
        all("volume_down", "tone it down", "bring it down", "not so loud", "a little bit quieter")
        all("like", "this slaps", "love it", "great song", "this song is fire")
        all("what_playing", "what's this", "what song is playing", "who's the artist")
        all("whats_next", "what comes next", "what's playing next")
        all("switch", "I'm done with this set", "move on to the next set", "ditch this set", "give me a new set")
        all("quiet", "hush", "no more talking", "zip it")
        all("dj_start", "be my DJ", "switch to the DJ", "I want the DJ")
        all("dj_stop", "I'm done with the DJ", "exit DJ mode")
        all("surprise", "you choose", "up to you", "your call")
        all("never", "I never want to hear this again", "get rid of this song")
    }

    @Test fun yourTopSongsByAnArtist() {
        assertEquals("topby:5:hooks", set("play my top 5 from Hooks"))
        assertEquals("topby:10:hippo campus", set("Hey DJ, play my top ten from Hippo Campus"))
        assertEquals("topby:15:radiohead", set("play my top 15 songs by Radiohead"))
        assertEquals("topby:10:radiohead", set("my top 10 Radiohead songs"))
        assertEquals("topby:5:1975", set("give me my top five by The 1975"))
        assertEquals("mostplayedby:hippo campus", set("my most played songs by Hippo Campus"))
    }

    @Test fun numbersInNames() {
        assertEquals(VoiceCommandRules.Cmd("play_song", "5", "hoax"), p("play 5 by Hoax"))
        assertEquals(VoiceCommandRules.Cmd("play_song", "five", "hoax"), p("Hey DJ, play five by Hoax"))
        assertEquals(1, VoiceCommandRules.whichOne("Maroon five", listOf("Hoax", "Maroon 5")))
        assertEquals(0, VoiceCommandRules.whichOne("twenty one pilots", listOf("21 Pilots", "Hoax")))
    }

    /** (9.2.4, the owner's: "play more Owl City… it said it couldn't find… then just play Owl City… perfectly found") */
    @Test fun moreOfAnArtist() {
        for (s in listOf("play more Owl City", "Hey DJ, play some more Owl City", "can you play more Owl City please", "more Owl City",
            "give me more Owl City", "I want more Owl City", "I want to hear more Owl City", "play a little more Owl City", "play more Owl City songs",
            "add more Owl City", "add more Owl City to the queue", "play more Owl City next", "queue up some more Owl City"))
            assertEquals("“$s”", VoiceCommandRules.Cmd("ask", "owl city", "more"), p(s))
        for (s in listOf("play more by Owl City", "play more songs by Owl City", "more songs by Owl City", "play more from Owl City",
            "play more music by Owl City", "play some more of Owl City", "add more songs by Owl City next", "I want to hear more songs by Owl City"))
            assertEquals("“$s”", VoiceCommandRules.Cmd("ask", "owl city", "more_by"), p(s))
        for (s in listOf("play a song by Owl City", "play another song by Owl City", "play something else by Owl City", "play songs by Owl City", "I want to hear a song by Owl City"))
            assertEquals("“$s”", VoiceCommandRules.Cmd("ask", "songs by owl city"), p(s))
        assertEquals("the killers", p("play more The Killers").a)
        // what "more" already meant stays
        all("more_like", "more like this", "more of this")
        all("this_artist", "more from this artist", "play more by them", "play more of them", "play more songs by him")
        all("radio", "play more songs like this", "play more like this")
        all("surprise", "play more", "play some more music")
        all("favorites", "play more of my favorites")
        assertEquals("samemood", p("more of this mood").a)
        assertEquals(VoiceCommandRules.Cmd("set", "mood:Sad"), p("play more sad songs"))
        assertEquals(VoiceCommandRules.Cmd("set", "mood:Happy"), p("give me more happy music"))
        assertEquals("mood:Happy", p("switch it up to something more upbeat").a)
        assertEquals("rock", p("play more rock").a)
        // songs whose name begins with it
        assertEquals(VoiceCommandRules.Cmd("ask", "more than a feeling", "title"), p("play More Than a Feeling"))
        assertEquals(VoiceCommandRules.Cmd("play_song", "more than this", "roxy music"), p("play More Than This by Roxy Music"))
        assertEquals("add_next", kind("add More Than This by Roxy Music next"))
        assertEquals("unknown", kind("no more"))
    }

    /** (9.2.4, the owner's: "play a lot of Owl City… or play a lot more of Owl City… it would queue up 10 songs") */
    @Test fun aLotOfAnArtist() {
        for (s in listOf("play a lot of Owl City", "play a lot more of Owl City", "play a lot more Owl City", "Hey DJ, can you play a lot of Owl City please",
            "play a lot of songs by Owl City", "play a lot more songs by Owl City", "play a lot of Owl City songs", "play lots of Owl City", "a lot more Owl City",
            "a lot of Owl City", "I want to listen to a lot of Owl City", "I want to hear a lot more of Owl City", "add a lot of Owl City to the queue",
            "play a lot of Owl City next", "play alot of Owl City", "play a whole lot of Owl City", "I'm in the mood for a lot of Owl City"))
            assertEquals("“$s”", VoiceCommandRules.Cmd("ask", "owl city", "lot", VoiceCommandRules.LOT), p(s).copy(title = ""))
        assertEquals(10, VoiceCommandRules.LOT)
        // a song can be called "A Lot"
        assertEquals(VoiceCommandRules.Cmd("ask", "21 savage", "lot_by", 10, "a lot"), p("play A Lot by 21 Savage"))
        // the small set stays
        assertEquals(0, p("play Owl City").n)
        assertEquals("more", p("play a little more Owl City").b)
        assertEquals(VoiceCommandRules.Cmd("ask", "sad", "lot", 10, "a lot of sad songs"), p("play a lot of sad songs"))
        all("favorites", "play a lot of my favorites")
        all("radio", "play a lot more like this")
        assertEquals("owl city", VoiceCommandRules.lotOf("a lot of Owl City"))
        assertEquals(null, VoiceCommandRules.lotOf("Owl City"))
        assertEquals(null, VoiceCommandRules.lotOf("more Owl City"))
    }

    /** (9.2.5, the owner's: "play a ton of Owl City, play a bunch of Owl City… so that the command always goes through") */
    @Test fun aLotOfAnArtistSaidInOtherWords() {
        val many = listOf("a ton of", "a bunch of", "tons of", "loads of", "a load of", "heaps of", "a heap of", "piles of", "plenty of", "stacks of", "a slew of",
            "a whole bunch of", "a whole ton of", "a huge bunch of", "a good amount of", "a large amount of", "a great deal of", "a good bit of", "quite a bit of", "quite a lot of",
            "an awful lot of", "bunch of", "ton of", "whole lot of", "a boatload of", "a big dose of", "lots and lots of", "tons and tons of", "a lotta", "a whole lotta", "lotsa",
            "a buncha", "a bunch a", "a ton uh", "a ton more", "way more", "much more", "tons more", "a bunch more", "plenty more of", "loads more songs by", "many more songs by",
            "a ton of songs by", "a bunch of songs from", "a bunch songs by", "a bunch of music by", "quite a few songs by", "many songs by", "so many songs by", "multiple songs by",
            "a big set of", "a marathon of")
        val said = many.flatMap { listOf("play $it Owl City", "Hey DJ, listen, can you play me $it Owl City please", "I want to hear $it Owl City", "$it Owl City", "queue up $it Owl City next") } +
            many.filter { !it.endsWith("by") && !it.endsWith("from") }.map { "play $it Owl City songs" } +
            listOf("play as much Owl City as you can", "play as many Owl City songs as possible", "play as many songs by Owl City as you can", "play many Owl City songs",
                "play an Owl City marathon", "let's do an Owl City marathon", "let's have an Owl City marathon", "binge Owl City", "fill the queue with Owl City", "fill up my queue with a bunch of Owl City",
                "load up on Owl City", "load me up with Owl City", "go heavy on Owl City", "keep playing Owl City", "keep the Owl City coming", "keep the Owl City songs coming", "play Owl City a lot", "play Owl City a bunch",
                "blast a bunch of Owl City", "hit me with a ton of Owl City", "gimme a bunch of Owl City", "get me a ton of Owl City", "throw on a bunch of Owl City", "I need a ton of Owl City",
                "I'd love to hear a bunch of Owl City", "I feel like hearing a ton of Owl City", "I'm in the mood for a ton of Owl City", "how about a bunch of Owl City", "play a bunch of Owl City tonight",
                "play a ton of Owl City for a while", "play a bunch of Owl City's music", "play a ton of Owl City's best songs", "play a ton of Owl City right now", "add a bunch of Owl City to the queue")
        val missed = said.filter { p(it).copy(title = "") != VoiceCommandRules.Cmd("ask", "owl city", "lot", 10) }.map { "$it -> ${p(it)}" }
        assertEquals("every one of ${said.size}", emptyList<String>(), missed)
        // the DJ asked, typed or answering its question
        for (x in many) assertEquals(x, "owl city", VoiceCommandRules.lotOf("$x Owl City"))
        assertEquals(VoiceCommandRules.Cmd("ask", "owl city", "lot_by", 10, "a bunch"), p("play a bunch by Owl City"))
    }

    /** (9.2.6, the owner's: "I said, play 10 songs by Hoax… I happen to have a song… named Songs… it played that") */
    @Test fun songsIsNeverTheTitle() {
        for (s in listOf("play 10 songs by hoax", "play tin songs by Hoax", "play then songs by Hoax", "play tensongs by Hoax", "play 10 song by Hoax", "play 10 songs buy Hoax",
            "play the 10 songs by Hoax", "queue 10 songs by Hoax", "10 songs by Hoax", "play ten song's by Hoax", "play attend songs by Hoax"))
            p(s).let { assertEquals("$s: $it", listOf("ask", "hoax", "lot", 10), listOf(it.kind, it.a, it.b, it.n)) }
        for (s in listOf("play songs by hoax", "play song's by hoax", "play the songs by hoax", "play my songs by hoax", "queue songs by hoax", "play them songs by hoax"))
            p(s).let { assertEquals("$s: $it", listOf("ask", "songs by hoax", "", 0), listOf(it.kind, it.a, it.b, it.n)) }
        for (s in listOf("play 10 songs", "play ten songs by", "play tin songs", "10 songs")) p(s).let { assertEquals(s, "by_who" to 10, it.kind to it.n) }
        assertEquals("by_who" to 0, p("play songs").let { it.kind to it.n })
        // the song of that name, and the titles that only end so
        assertEquals("songs" to "title", p("play the song Songs").let { it.a to it.b })
        assertEquals(listOf("play_song", "songs", "ostrel vane"), p("play the song Songs by Ostrel Vane").let { listOf(it.kind, it.a, it.b) })
        assertEquals("play_song", p("play Sad Songs by Ostrel Vane").kind); assertEquals("play_song", p("play Swan Song by Ostrel Vane").kind)
        for ((a, b) in listOf("Hoax" to "hoax", "by Hoax" to "hoax", "songs by Hoax" to "hoax", "I said Hoax" to "hoax", "it's by The Killers" to "the killers"))
            assertEquals(a, b, VoiceCommandRules.whoSaid(a))
        assertNull(LibraryFind.best("songs", "hopes", listOf(LibraryFind.Song("Songs", "half•alive"))))
        assertEquals(0, LibraryFind.best("songs", "half alive", listOf(LibraryFind.Song("Songs", "half•alive"))))
    }

    @Test fun aNumberOfSongsByAnArtist() {
        fun n(s: String) = p(s).let { if (it.kind == "ask" && it.a == "owl city" && it.b == "lot") it.n else -1 }
        assertEquals(10, n("play ten songs by Owl City")); assertEquals(20, n("queue up 20 songs by Owl City")); assertEquals(5, n("give me five more Owl City songs"))
        assertEquals(12, n("play a dozen songs by Owl City")); assertEquals(6, n("half a dozen songs by Owl City")); assertEquals(100, n("play a hundred songs by Owl City"))
        // (9.2.6, the owner's: "Can I ask it to play as many as I want?")
        for (all in listOf("play every song by Owl City", "play all songs by Owl City", "queue up all the songs by Owl City")) { assertEquals(all, VoiceCommandRules.MOST, n(all)); assertEquals("owl city", p(all).a) }
        assertEquals(VoiceCommandRules.MOST, n("play 9999 songs by Owl City"))
        // a number that is part of a name
        assertEquals("21 savage", p("play a bunch of 21 Savage").a); assertEquals("21 savage", p("play ten songs by 21 Savage").a)
        assertEquals("title", p("play Twenty One Pilots").b)
        // a few of them: the small set
        for (s in listOf("play a couple of songs by Owl City", "play a few songs by Owl City", "play several songs by Owl City", "add a song by Owl City"))
            assertTrue(s, p(s).let { it.n == 0 && "owl city" in it.a })
        assertEquals("more", p("play a few more Owl City songs").b)
    }

    @Test fun songsWhoseNamesSoundLikeALotStayThemselves() {
        assertEquals(VoiceCommandRules.Cmd("ask", "whole lotta love", "title"), p("play Whole Lotta Love"))
        assertEquals(VoiceCommandRules.Cmd("play_song", "whole lotta love", "led zeppelin"), p("play Whole Lotta Love by Led Zeppelin"))
        assertEquals(VoiceCommandRules.Cmd("play_song", "lots of love", "somebody"), p("play Lots of Love by Somebody"))
        for ((s, t) in listOf("Thanks a Lot" to "thanks a lot", "I Like You a Lot" to "i like you a lot", "So Much for Stardust" to "so much for stardust", "All of Me" to "all of me", "Marathon" to "marathon"))
            assertEquals(VoiceCommandRules.Cmd("ask", t, "title"), p("play $s"))
        assertEquals("a ton of bricks", p("play A Ton of Bricks").title)   // (looked for among your songs first)
        assertEquals("nothing but thieves", p("play Nothing But Thieves").a)
        all("play", "keep playing", "keep playing the music"); all("next", "next song")
    }

    @Test fun theNameInWhatsAsked() {
        assertEquals("Owl City", DjCommandRules.askedName("from Owl City"))
        assertEquals("Owl City", DjCommandRules.askedName("another Owl City"))
        assertEquals("U2", DjCommandRules.askedName("by U2"))
        assertEquals("Owl City", DjCommandRules.askedName("Owl City"))
        assertEquals("Another", DjCommandRules.askedName("Another"))
    }

    @Test fun aSetFilledFromSongsHeardLately() {
        val all = (1..8).map { Track("t$it", title = "Song $it", artist = "Band") }
        val got = SetRules.filled(all.take(1), all, 6)
        assertEquals(6, got.size); assertEquals(6, got.distinct().size); assertEquals(all[0], got[0])
        assertEquals(2, SetRules.filled(emptyList(), all.take(2), 6).size)
        assertEquals(all.take(6), SetRules.filled(all.take(6), all, 6))
    }

    /** (9.2.5, the owner's: "add several ways of saying it to undo hands-free queue") */
    @Test fun undoHandsFreeQueueHoweverItsSaid() {
        all("undo_hands", "undo hands-free queue", "undo hands free cue", "undo the handsfree queue", "undo my hands-free Q", "undo hands-free", "undo hand free queue",
            "can you please undo the hands-free queue", "clear the hands-free queue", "clear out the hands-free songs", "cancel the hands-free queue", "remove the hands-free songs",
            "remove all hands-free songs", "remove all of the hands-free songs from the queue", "delete the hands-free songs", "get rid of the hands-free songs", "take out the hands-free songs",
            "take the hands-free songs out", "take all the hands-free songs out of the queue", "unqueue the hands-free songs", "skip the hands-free songs", "no more hands-free songs",
            "undo hands-free mode queue", "undo everything I added with hands-free", "remove the songs I queued with hands-free", "remove all the songs I've added to the queue using hands-free",
            "take out everything I queued up with my voice", "remove everything I asked for", "clear the songs I asked for", "undo everything I've requested",
            "go back to my normal queue", "go back to the normal cue", "back to my regular queue", "return to my normal queue", "take me back to the original queue", "resume my normal queue",
            "go back to my queue", "back to the queue", "go back to the DJ's set", "put my queue back to normal", "put the queue back how it was")
    }

    @Test fun undoHandsFreeTakesNothingElse() {
        all("prev", "go back", "back one"); all("next", "skip this song"); all("sleep_off", "cancel the sleep timer"); all("play", "back to the music")
        assertEquals("voiceasked", p("my requests").a)
        for (s in listOf("play Undo", "play Back to the Queue", "play my road trip playlist", "remove the next song", "take the next song out", "play the queue"))
            assertTrue("“$s” isn't it: ${p(s)}", p(s).kind != "undo_hands")
    }
}
