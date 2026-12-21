package org.omarchy.music

/** (8.4.33, the owner's) Hands-free: what was said after "Hey DJ" or "Hey Radon" (or after the DJ's beep), as a
 *  command. Each command can be said several ways; docs/rebuild/HANDS_FREE_PLAN.md lists them, and [HELP] (the DJ tab's
 *  ⓘ) tells the listener. Nothing here does anything: the app carries the command out (VoiceCommands). */
object VoiceCommandRules {
    /** kind: what to do; a, b: the names said (a song and its artist, an album and its artist, a playlist, a mood);
     *  n: a number said (seconds, minutes, a volume). */
    data class Cmd(val kind: String, val a: String = "", val b: String = "", val n: Int = 0) {
        val djOnly: Boolean get() = kind in DJ_ONLY
    }

    /** The commands that only make sense in the DJ (the ⓘ lists them apart). */
    val DJ_ONLY = setOf("skip_set", "switch", "what_set", "quiet", "dj_stop")

    /** The two wake words (the owner's): both always listened for. */
    val WAKE = listOf("hey dj", "hey radon")

    /** The ten moods, and the other words that mean them. */
    private val MOOD_WORDS = linkedMapOf(
        "Happy" to listOf("happy", "upbeat", "feel good", "feel-good", "cheerful", "joyful", "sunny"),
        "Sad" to listOf("sad", "depressing", "melancholy", "melancholic", "heartbreak", "heartbroken", "crying"),
        "Bittersweet" to listOf("bittersweet", "bitter sweet", "nostalgic"),
        "Romantic" to listOf("romantic", "love", "love songs", "romance"),
        "Friendship" to listOf("friendship", "friends", "friend", "about friends"),
        "Dreamy" to listOf("dreamy", "dream", "dreamlike", "spacey", "ethereal"),
        "Focus" to listOf("focus", "focused", "workout", "work out", "gym", "pump me up", "pump up", "motivation", "motivating", "confidence", "confident", "hype me up"),
        "Calm" to listOf("calm", "chill", "chilled", "relaxing", "relax", "mellow", "quiet", "peaceful", "soft"),
        "Groovy" to listOf("groovy", "groove", "funky", "grooving"),
        "Energetic" to listOf("energetic", "energy", "hype", "party", "loud", "high energy", "upbeat energetic", "intense"),
    )

    /** The mood a word means ("chill": Calm), or null. */
    fun moodOf(word: String): String? {
        val w = word.trim().lowercase()
        return MOOD_WORDS.entries.firstOrNull { (_, ws) -> w in ws }?.key
    }

    private val NUMBERS = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7,
        "eight" to 8, "nine" to 9, "ten" to 10, "fifteen" to 15, "twenty" to 20, "thirty" to 30, "forty" to 40,
        "forty five" to 45, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
        "a hundred" to 100, "hundred" to 100, "an" to 1, "a" to 1, "half an" to 30)
    private fun num(s: String): Int? = s.trim().toIntOrNull() ?: NUMBERS[s.trim()]
    private const val NUM = "(\\d+|one|two|three|four|five|six|seven|eight|nine|ten|fifteen|twenty|thirty|forty five|forty|fifty|sixty|seventy|eighty|ninety|a hundred|hundred|half an|an|a)"

    /** What was said, tidied: lower case, no punctuation, no wake word, no "please" or "can you". */
    fun clean(said: String): String {
        var t = said.lowercase().replace('’', '\'').replace(Regex("[^\\p{L}\\p{N}' %-]"), " ").replace(Regex("\\s+"), " ").trim()
        t = t.replace(Regex("^(?:(?:hey|hi|okay|ok) )?(?:dj|d j|deejay|radon|raydon|radio)\\b[ ,]*"), "")
        repeat(3) {
            t = t.replace(Regex("^(?:please|so|um|uh|okay|ok|now|hey|and|alright|yo) "), "")
            t = t.replace(Regex("^(?:can|could|would|will) you (?:please )?"), "")
            t = t.replace(Regex("^(?:i want you to|i'd like you to|i need you to|go ahead and|let's|lets) "), "")
            t = t.replace(Regex(" (?:please|for me|now|right now|thanks|thank you)$"), "")
        }
        return t.trim()
    }

    private val THIS = "(?:this|this song|this one|this track|it|the song|the playing song|the current song|the song playing|what's playing|the current track)"
    private val MY = "(?:my |the )?"

    private class Rule(pattern: String, val make: (MatchResult) -> Cmd?) { val re = Regex("^(?:$pattern)$") }
    private fun r(pattern: String, kind: String) = Rule(pattern) { Cmd(kind) }
    private fun r(pattern: String, make: (MatchResult) -> Cmd?) = Rule(pattern, make)
    private fun g(m: MatchResult, i: Int) = m.groupValues.getOrNull(i).orEmpty().trim()

    /** A name said (an artist, an album): without "the" or "some" in front. */
    private fun name(s: String) = s.trim().replace(Regex("^(?:some|the|a|an) "), "").replace(Regex(" (?:songs|music|tracks)$"), "").trim()

    private val RULES: List<Rule> = listOf(
        // ---- only in the DJ ----
        r("(?:skip|next|new|change|another|different|switch|change the|skip the|skip this|next|go to the next) set|skip (?:this|the) (?:whole )?set|skip to the next set", "skip_set"),
        r("switch it up|switch things up|change it up|something else|play something else|give me something else|i'm bored of this", "switch"),
        r("what set is this|what (?:kind of )?set (?:is this|are we on|is playing|is on)|what's this set|which set is this|what are we listening to", "what_set"),
        r("be quiet|quiet|stop talking|skip the talk(?:ing)?|shut up|enough talking|less talking|no talking", "quiet"),
        r("stop the dj|turn off the dj|turn the dj off|dj off|end the dj|stop dj|exit the dj|leave the dj", "dj_stop"),
        // ---- the DJ, anywhere ----
        r("start the dj|turn on the dj|turn the dj on|dj on|start dj|dj mode|take over|dj take over|you take over|take it away|start a dj set|play the dj", "dj_start"),
        // ---- playing ----
        r("pause|stop|stop the music|stop playing|stop it|hold on|wait|hang on|pause (?:the )?(?:music|song|it|this)", "pause"),
        r("play|resume|keep going|unpause|continue|keep playing|play (?:the )?music|start (?:the )?music|resume (?:the )?music|go on", "play"),
        r("(?:skip|go|jump|fast forward|move) (?:ahead|forward)(?: by)? $NUM seconds?|fast forward $NUM seconds?") { m -> num(g(m, 1))?.let { Cmd("seek", n = it) } },
        r("(?:skip|go|jump|move) back(?:wards)?(?: by)? $NUM seconds?|rewind(?: by)? $NUM seconds?|back $NUM seconds?") { m -> num(g(m, 1).ifEmpty { g(m, 2) }.ifEmpty { g(m, 3) })?.let { Cmd("seek", n = -it) } },
        r("skip $NUM (?:songs|tracks)(?: ahead)?|skip (?:the next )?$NUM(?: songs)?") { m -> num(g(m, 1).ifEmpty { g(m, 2) })?.takeIf { it in 2..20 }?.let { Cmd("skip_n", n = it) } },
        r("skip the next (?:song|one|track)|remove the next (?:song|one|track)|take (?:out )?the next (?:song|one) out|don't play the next (?:song|one)", "remove_next"),
        r("skip|next|next song|next track|skip (?:this|this song|this one|the song|it|song|track|this track)|play the next song|skip ahead|next one|i don't want this one|not this one", "next"),
        r("go back|previous|previous song|previous track|last song|back|play (?:that|the last song|the previous song|the last one) again|go back a song|go back one|the last one", "prev"),
        r("restart|restart (?:this|this song|the song|it|this track)|start (?:this|this song|the song|it|this one) (?:over|again)|from the (?:top|beginning|start)|play this (?:one |song )?again|play it again|again|one more time|run it back", "restart"),
        r("(?:set )?(?:the )?volume (?:to )?$NUM(?: percent| %)?|turn (?:it|the volume|the music) to $NUM(?: percent| %)?") { m -> num(g(m, 1).ifEmpty { g(m, 2) })?.let { Cmd("volume", n = it.coerceIn(0, 100)) } },
        r("mute|mute (?:it|the music|the sound)|silence", "mute"),
        r("unmute|unmute (?:it|the music|the sound)|sound on|bring the sound back", "unmute"),
        r("louder|turn it up|volume up|turn (?:the )?(?:volume|music|sound) up|turn up (?:the )?(?:volume|music|sound)|up the volume|crank it(?: up)?|a bit louder|make it louder|pump it up|raise the volume", "volume_up"),
        r("quieter|softer|turn it down|volume down|turn (?:the )?(?:volume|music|sound) down|turn down (?:the )?(?:volume|music|sound)|lower (?:the )?volume|a bit quieter|make it quieter|too loud", "volume_down"),
        r("(?:cancel|stop|turn off|end|clear) (?:the )?sleep timer|no sleep timer|sleep timer off", "sleep_off"),
        r("(?:stop|pause|turn off|end|sleep)(?: the)?(?: music| playing| playback)? in $NUM (minutes?|hours?)|(?:set )?(?:a )?sleep timer(?: for)? $NUM (minutes?|hours?)|sleep in $NUM (minutes?|hours?)") { m ->
            val v = listOf(1, 3, 5).firstNotNullOfOrNull { i -> num(g(m, i)) } ?: return@r null
            val unit = listOf(2, 4, 6).map { g(m, it) }.firstOrNull { it.isNotEmpty() }.orEmpty()
            Cmd("sleep", n = if (unit.startsWith("hour")) v * 60 else v)
        },
        // ---- the queue ----
        r("reshuffle|re shuffle|re-shuffle|shuffle (?:it |the queue |everything |this )?again|mix it up|mix it up again|shuffle it up again|reshuffle (?:the queue|everything|it)", "reshuffle"),
        r("(?:turn |set )?shuffle off|turn off shuffle|stop shuffling|no shuffle|don't shuffle|unshuffle|shuffle off please|disable shuffle", "shuffle_off"),
        r("(?:turn |set )?shuffle on|turn on shuffle|shuffle|shuffle (?:the queue|it|this|everything)|start shuffling|enable shuffle", "shuffle_on"),
        r("(?:turn |set )?repeat off|turn off repeat|stop repeating|no repeat|don't repeat|repeat none|disable repeat|turn repeat off", "repeat_off"),
        r("(?:set |turn on |turn )?repeat (?:one|1|this song|the song|this one|song|this track|single)|repeat this(?: song| one| track)?|loop this(?: song| one)?|put this (?:song )?on repeat|set repeat one|repeat once", "repeat_one"),
        r("(?:set |turn on |turn )?repeat(?: on| all| everything| the queue| the playlist| the album)?|set repeat|loop (?:the queue|everything|all|the playlist)|turn repeat on", "repeat_all"),
        // ---- asking about the music ----
        r("what's playing|what is playing|what song is this|what's this song(?: called)?|what is this song(?: called)?|what's this called|what is this called|who (?:sings|sang|is singing|is) this(?: song| one)?|who is this|who's this|who's singing|name this song|what am i listening to|what's the name of this song", "what_playing"),
        r("what mood is this|what moods? (?:is|does) this (?:song )?(?:have|in)|why is this (?:song )?(?:in )?(?:a |an )?([a-z]+)(?: song)?|what's the mood(?: of this(?: song)?)?|what mood is this song", "what_mood"),
        r("what album is this(?: from| on)?|which album is this(?: from)?|what's the album|what album is this song (?:from|on)", "what_album"),
        r("what year is this(?: from)?|when did this come out|how old is this song|when was this (?:song )?(?:released|made)", "what_year"),
        r("what's the tempo|what tempo is this|what's the bpm|how fast is this(?: song)?|what bpm is this", "what_tempo"),
        r("how much (?:time )?is left(?: in this song)?|how long is (?:this|this song|left)|how long until this (?:song )?ends|how much longer(?: is this song)?", "time_left"),
        r("how many songs are left|how many songs (?:are )?in the queue|how long is the queue|how much is left in the queue|how many (?:songs )?(?:are )?(?:still )?to come", "queue_left"),
        r("what's next|what is next|what's coming up|what is coming up|what's up next|what song is next|what's after this|what is after this|what plays next|what's the next song", "whats_next"),
        r("what's this song about|what is this song about|what does this song mean|tell me about this song|what's it about|what is it about|what's the meaning of this song", "about"),
        r("how many times have i (?:played|heard|listened to) (?:this|this song|it)|how often (?:have i played|do i play) (?:this|this song|it)|how many plays (?:does this have|is this)", "play_count"),
        // ---- this song ----
        r("(?:the |that |its |this |this song's )?moods? (?:is|are) (?:right|correct|good|spot on)|right mood|correct mood|good mood call|that's the right mood|mood is right", "mood_right"),
        r("(?:the |that |its |this |this song's )?moods? (?:is|are) (?:wrong|off|bad|incorrect)|wrong mood|that's the wrong mood|bad mood|mood wrong", "mood_wrong"),
        r("(?:this|this song|it|that)(?:'s| is)? (?:not|isn't|is not|ain't) (?:a |an )?([a-z -]+?)(?: song| one| at all)?|not ([a-z -]+?)(?: song)?") { m ->
            moodOf(g(m, 1).ifEmpty { g(m, 2) })?.let { Cmd("not_mood", a = it) }
        },
        r("queue a mood (?:edit|correction|fix)|add $THIS to the mood (?:edit |correction )?queue|fix (?:this song's|the|its|this) moods? later|mood edit|queue (?:this|it) for a mood edit|look at (?:its|this song's|the) moods? later", "queue_mood"),
        r("queue a lyrics? (?:edit|correction|fix)|the lyrics are wrong|(?:these|the|its) lyrics are (?:off|wrong|bad)|fix (?:the|its|this song's) lyrics(?: later)?|add $THIS to the lyrics? (?:edit |correction )?queue|lyrics edit|queue (?:this|it) for a lyrics edit", "queue_lyrics"),
        r("queue (?:a |an )?(?:clean|explicit)(?: version| change| swap)?|queue a clean explicit change|(?:i want|get|give me|swap (?:this|it) (?:for|to)|swap to|switch to|change (?:this|it) to) the (?:clean|explicit) version|add $THIS to the (?:clean|explicit|clean explicit)(?: change)? queue|clean version|explicit version", "queue_clean"),
        r("queue a (?:cut|separate|cut or separate)|this (?:song )?needs (?:cutting|a cut|trimming|to be cut)|there's a hidden track(?: in (?:this|here|it))?|cut this(?: song)? later|separate (?:this|the hidden track)(?: later)?|add $THIS to the cut queue", "queue_cut"),
        r("queue a colou?r (?:correction|fix|edit)|the colou?rs? (?:are|is) (?:wrong|off)(?: on this(?: song)?)?|fix the colou?rs?(?: later)?|add $THIS to the colou?r (?:correction )?queue", "queue_colour"),
        r("(?:this|this song|it) (?:isn't|is not|ain't) (?:a |from a )?soundtrack|not a soundtrack|unmark $THIS as (?:a )?soundtrack", "not_soundtrack"),
        r("mark $THIS as (?:a )?soundtrack|(?:this|this song|it) is (?:a |from a )?(?:soundtrack|movie song|game song)|this is from a (?:movie|game|show|film|soundtrack)|soundtrack this", "soundtrack"),
        r("(?:unfavou?rite|unlike|unheart|unlove) $THIS|remove $THIS from (?:my )?(?:favou?rites|liked songs|likes)", "unlike"),
        r("(?:like|love|favou?rite|heart) $THIS|add $THIS to (?:my )?(?:favou?rites|liked songs|likes)|save $THIS to (?:my )?(?:favou?rites|liked songs)|i love this(?: song| one)?|i like this(?: song| one)?", "like"),
        r("save $THIS for later|add $THIS to (?:my )?listen later|listen to (?:this|it) later|save for later", "later"),
        r("add $THIS to (?:my )?library|keep this(?: one| song)?|save $THIS to (?:my )?library|add to my library", "library"),
        r("download $THIS|save $THIS (?:offline|to my phone|to the phone)|make $THIS available offline", "download"),
        r("follow (?:this artist|them|him|her|this band|the artist|this singer)", "follow"),
        r("follow ([a-z0-9' &.-]+)") { m -> Cmd("follow", a = name(g(m, 1))) },
        r("less like this|fewer (?:songs )?like this|not so many like this|less of this", "less_like"),
        r("more like this|i want more like this|more of this kind|more songs like this one", "more_like"),
        r("never play $THIS(?: again)?|don't play $THIS (?:again|in the dj|anymore|ever again)|i don't like this(?: song| one)?|i hate this(?: song| one)?|ban $THIS|not for me|i'm sick of this(?: song)?|i'm tired of this(?: song)?|block $THIS", "never"),
        r("play this album|play the album this (?:song )?is (?:from|on)|play (?:the rest of )?this album|put on this album|play the whole album|play the album", "this_album"),
        r("more (?:from|by) this artist|play more (?:from|by) (?:this artist|them|him|her)|more of this artist|play this artist|play more of (?:this artist|them)|other songs by (?:this artist|them)|(?:play )?more songs by (?:this artist|them|him|her)", "this_artist"),
        r("(?:play |add )?$THIS again later|add $THIS to the end(?: of the queue)?|queue $THIS again|put $THIS at the end(?: of the queue)?|play $THIS again at the end", "again_later"),
        r("surprise me|play anything|play something random|random set|anything|you pick|dealer's choice|whatever you want|play whatever", "surprise"),
        r("(?:start|make|play|give me) a (?:song )?radio(?: from this(?: song)?| for this(?: song)?| based on this(?: song)?)?|song radio|radio from this(?: song)?|play songs like this(?: one)?|play more songs like this|similar songs|songs like this", "radio"),
        r("(?:add|put|save|stick) $THIS (?:to|in|into|on) (?:a |my |the )?playlist|add $THIS to one of my playlists|add to (?:a )?playlist", "to_playlist"),
        r("(?:add|put|save|stick) $THIS (?:to|in|into|on) ${MY}(.+?) playlist|(?:add|put|save|stick) $THIS (?:to|in|into|on) (?:the |my )?playlist (.+)") { m ->
            Cmd("to_playlist", a = g(m, 1).ifEmpty { g(m, 2) })
        },
        // ---- songs, albums, playlists ----
        r("(?:add|put|queue)(?: up)? (?:the song )?(.+?) by (.+?) (?:to the end(?: of the queue)?|at the end(?: of the queue)?|last|to the queue later|to the back(?: of the queue)?|later)") { m -> Cmd("add_end", g(m, 1), g(m, 2)) },
        r("(?:play|put on|queue up|queue) (?:the )?album (.+?)(?: by (.+))?|play (.+?) by (.+?),? the album|play the (.+?) album(?: by (.+))?|put on (?:the )?(.+?) album(?: by (.+))?") { m ->
            val pairs = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8).firstOrNull { (a, _) -> g(m, a).isNotEmpty() } ?: return@r null
            Cmd("album", name(g(m, pairs.first)), g(m, pairs.second))
        },
        r("(?:play|put on|start) (?:my |the )?listen later(?: playlist)?", "play_later"),
        r("(?:play|put on|shuffle) (?:my |the )?(?:favou?rites|liked songs|favou?rite songs|likes|loved songs|hearted songs)", "favorites"),
        r("(shuffle|play|put on|start) (?:my |the )?(.+?) playlist|(shuffle|play|put on) (?:my |the )?playlist (.+)") { m ->
            val shuffle = g(m, 1) == "shuffle" || g(m, 3) == "shuffle"
            Cmd("playlist", a = g(m, 2).ifEmpty { g(m, 4) }, n = if (shuffle) 1 else 0)
        },
        // ---- sets ----
        r("(?:give me |play |put on |start )?(?:a set of |a set with )?my (?:most played|top|most listened to|most listened|most streamed|favou?rite|best) (?:songs |tracks |hits )?(?:by|from) (.+)|my top (.+?) songs|play my most played (.+)|my favou?rite (.+?) songs|(?:play |give me )?(?:the )?(.+?) songs i play (?:the )?most") { m ->
            val a = (1..5).map { g(m, it) }.firstOrNull { it.isNotEmpty() } ?: return@r null
            Cmd("set", a = "mostplayedby:" + name(a))
        },
        r("(?:give me |play |put on )?(?:a set of )?my most (?:replayed|repeated|looped|re played) (?:songs |tracks )?(?:by|from) (.+)|(?:play )?the (.+?) songs i (?:put |had |have |keep |kept )?on repeat|my most (?:replayed|repeated|looped) (.+?)(?: songs)?") { m ->
            val a = (1..3).map { g(m, it) }.firstOrNull { it.isNotEmpty() } ?: return@r null
            Cmd("set", a = "loopsby:" + name(a))
        },
        r("(?:give me |play )?(?:a set of )?my (?:most played|top)(?: songs| tracks| hits)?(?: ever| of all time)?|play my top songs|my all ?time favou?rites|my most listened(?: to)?(?: songs)?|my greatest hits", "set:mostplayed"),
        r("(?:give me )?(?:a set |something |songs )?based on what i've been (?:listening to|playing|into)(?: recently| lately| this week)?|(?:play )?what i've been (?:into|playing|listening to)(?: recently| lately| this week)?|my recent favou?rites|my current favou?rites|what i've had on repeat(?: lately| recently)?|(?:what i have |my )?on repeat|heavy rotation|recent favou?rites|my recent (?:songs|plays|music)|what i('ve| have) been (?:loving|bumping) lately", "set:repeat"),
        r("my repeat songs this month|this month's obsessions|what i've had on repeat this month|my obsessions this month", "set:loopsmonth"),
        r("(?:songs i )?can't let go(?: of)?|songs i (?:always |keep )?replay|my most (?:replayed|repeated|looped)(?: songs)?|the songs i (?:replay|repeat) (?:the )?most", "set:loops"),
        r("my old obsessions|old obsessions|what i used to have on repeat", "set:loopsthen"),
        r("throwbacks?|(?:play )?(?:some )?old favou?rites|(?:play )?some old songs|a throwback set|take me back", "set:throwback"),
        r("rediscover|songs i haven't (?:heard|played|listened to) in a (?:while|long time)|forgotten (?:songs|favou?rites)|bring back some old ones", "set:rediscover"),
        r("my mood a year ago|what mood was i in a year ago", "set:moodyearago"),
        r("(?:what was i listening to |what i was listening to )?a year ago(?: today)?|on this day|this day last year", "set:yearago"),
        r("discover(?: new music| something)?|new artists(?: for me)?|artists for me|find me new artists|introduce me to new artists", "set:discover"),
        r("something new|new music|new songs(?: like mine| for me)?|new for me|play me something new|fresh music|new releases", "set:fresh"),
        r("deep cuts|songs i rarely play|the deep cuts|hidden gems", "set:deep"),
        r("(?:an )?artist spotlight|spotlight an artist|spotlight", "set:spotlight"),
        r("songs i never skip|never skipped|songs i don't skip", "set:neverskip"),
        r("one hit wonders?|one-hit wonders?", "set:onehit"),
        r("second chances?|give songs a second chance", "set:second"),
        r("(?:my )?unreleased(?: songs| music| stuff)?", "set:unreleased"),
        r("streaks?|my streaks?", "set:streak"),
        r("(?:a |some )?night drive(?: music| set)?|late night drive|driving at night|music for a night drive", "set:nightdrive"),
        r("tempo matched|(?:the )?same tempo|songs at this tempo|keep the tempo", "set:tempo"),
        r("more of this mood|same mood(?: other| new| different)?(?: artists?)?|the same mood|keep this mood", "set:samemood"),
        r("(?:the )?opposite(?: of this| day| mood)?|something totally different", "set:opposite"),
        r("build it up|take me from (?:calm|chill|slow) to (?:energetic|hype|loud)|wind it down|take me from (?:energetic|hype|loud) to (?:calm|chill|slow)|(?:a )?mood journey|take me on a journey", "set:journey"),
        r("(?:music for |songs for )?(?:this time of day|right now|the time of day)", "set:hour"),
        r("(?:give me |play |put on |i want |i need |i'd like |can i get |start )?(?:a |an |some |me |me a |me some )?(?:something |songs |music )?(?:to |that's |that are )?([a-z -]+?)(?: mood)?(?: set| songs| music| vibes| tracks| stuff| mix| playlist)?") { m ->
            val w = g(m, 1).removePrefix("something ").trim().replace(Regex("^(?:work out|relax|chill|focus|party|dance) to$")) { it.value.removeSuffix(" to") }
            moodOf(w)?.let { Cmd("set", a = "mood:$it") }
        },
        // ---- anything else asked for: a song by an artist, an artist, a genre, a decade, a vibe ----
        r("(?:play|put on|give me|i want) (?:some )?(?:songs|music|tracks|stuff|something) (?:by|from) (.+)") { m -> Cmd("ask", a = "songs by " + name(g(m, 1))) },
        r("play (?:the song )?(.+?) by (.+)") { m -> Cmd("play_song", g(m, 1), g(m, 2)) },
    )

    /** What was said, as a command; "ask" (a: what was asked for) when it's a request for music the DJ looks for (an
     *  artist, a genre, a decade, a vibe), "unknown" otherwise. */
    /** Which of names (playlists) what was said means: the same words first, then a name holding every word said (the
     *  shortest), then the one sharing most of them (at least half); null if none. "road trip" finds "Road Trip 2024". */
    fun bestName(said: String, names: List<String>): Int? {
        val skip = setOf("the", "my", "a", "playlist", "list")
        fun words(x: String) = x.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").split(' ').filter { it.isNotBlank() && it !in skip }
        val w = words(said)
        if (w.isEmpty() || names.isEmpty()) return null
        val nw = names.map { words(it) }
        nw.indexOfFirst { it == w }.takeIf { it >= 0 }?.let { return it }
        nw.indices.filter { nw[it].containsAll(w) }.minByOrNull { nw[it].size }?.let { return it }
        val (i, shared) = nw.indices.map { it to nw[it].count { x -> x in w } }.maxByOrNull { it.second } ?: return null
        return i.takeIf { shared > 0 && shared * 2 >= w.size }
    }

    fun parse(said: String): Cmd {
        // "Add <song> by <artist> next" (as the DJ's question already takes it)
        val t = clean(said)
        if (t.isEmpty()) return Cmd("unknown")
        DjCommandRules.addNext(t)?.let { if (!Regex("\\b(?:to the end|at the end|last|later|to the back)\\b").containsMatchIn(t)) return Cmd("add_next", it.title, it.artist) }
        for (rule in RULES) {
            val m = rule.re.matchEntire(t) ?: continue
            val c = rule.make(m) ?: continue
            return if (c.kind.startsWith("set:")) Cmd("set", a = c.kind.removePrefix("set:")) else c
        }
        Regex("^(?:play|put on|give me|i want|i'd like|i wanna hear|i want to hear|let me hear|let's hear|can i get|can i hear|start|throw on|queue up) (?:some |a |me |me some |me a )?(.+)$").matchEntire(t)?.let {
            val a = it.groupValues[1].trim()
            if (a.isNotEmpty()) return Cmd("ask", a = a)
        }
        return Cmd("unknown", a = t)
    }

    /** The ⓘ in the DJ tab: everything you can say, the DJ's own commands apart. */
    val HELP: String get() = buildString {
        append("Switch Hands-free on, then say \"Hey DJ\" or \"Hey Radon\" anywhere in the app (the DJ, My Music, a playlist, ")
        append("any queue), even with another app in front. The music pauses and you hear a beep: THEN say what you want ")
        append("(you have at least 6 seconds; the music goes on once you've answered). The DJ answers in the voice chosen ")
        append("here, in the DJ and everywhere else. When the DJ asks YOU something, the music pauses too until you answer.\n\n")
        append("Bluetooth headphones (or a car) with a microphone: on the phone, your answer (and voice search) is heard through their ")
        append("microphone. The wake words themselves are heard by the phone's own microphone.\n\n")
        append("The wake words are heard on this device itself: nothing is recorded or sent anywhere. Say them clearly, a ")
        append("little louder than the music: with loud music right next to the microphone they're heard less often.\n\n")
        append("OUTSIDE THE DJ, NOTHING IS EVER REPLACED: in My Music, a playlist, an album or any other queue, whatever you ask ")
        append("for is ADDED to the queue you already have (a set, an album, an artist or a playlist goes right after the song ")
        append("that's on, and the rest of your queue follows it). The music never stops after one song, and you never lose ")
        append("your queue. \"Play <song> by <artist>\" adds it next and skips to it.\n\n")
        append("When a set is added (outside the DJ), the DJ says how many songs it added, and when the last of them has ")
        append("played it says the set is over and you're back to your own queue, so a song after it isn't taken for part ")
        append("of it. Not for a single song.\n\n")
        append("IN THE DJ: a set you ask for comes after the song that's on finishes (never cutting it off), which also gives ")
        append("it time to load.\n\n")
        append("No repeats: every set, in the DJ or not, leaves out the songs played in your last 300.\n\n")
        append("ONLY IN THE DJ\n")
        append("• Skip the set: \"skip set\", \"next set\", \"new set\"\n")
        append("• \"Switch it up\", \"something else\"\n")
        append("• \"What set is this?\"\n")
        append("• \"Be quiet\", \"skip the talk\"\n")
        append("• \"Stop the DJ\" (the song that's on keeps playing)\n\n")
        append("ANYWHERE\n")
        append("Playing: \"pause\", \"play\", \"skip\", \"skip two songs\", \"skip the next song\", \"go back\", \"restart\", ")
        append("\"skip ahead 30 seconds\", \"go back 10 seconds\", \"louder\", \"quieter\", \"volume 50\", \"mute\", \"unmute\", ")
        append("\"stop in 30 minutes\", \"cancel the sleep timer\"\n")
        append("The queue: \"reshuffle\" (what's still to come shuffled again, with the songs already played put back in), ")
        append("\"shuffle on\", \"turn shuffle off\", \"set repeat\", \"set repeat one\", \"turn repeat off\"\n")
        append("Songs: \"play <song> by <artist>\" (now), \"add <song> by <artist> next\" (after this one), \"add <song> by <artist> ")
        append("to the end\"\n")
        append("Albums, artists, playlists: \"play the album <album> by <artist>\", \"play this album\", \"play <artist>\", \"play ")
        append("songs by <artist>\", \"play my <name> playlist\", \"shuffle my <name> playlist\", \"play my favorites\", \"play my ")
        append("listen later\", \"song radio\", \"more from this artist\", \"play this again later\", \"surprise me\"\n")
        append("Sets:\n")
        append("• A mood: \"give me a focus set\", \"play something happy\", \"something calm\", \"something to work out to\" ")
        append("(Focus), \"something to relax to\" (Calm). The moods: Happy, Sad, Bittersweet, Romantic, Friendship, Dreamy, Focus, ")
        append("Calm, Groovy, Energetic\n")
        append("• \"My most played songs by <artist>\", \"my top <artist> songs\"\n")
        append("• \"My most replayed songs by <artist>\", \"the <artist> songs I put on repeat\"\n")
        append("• \"A set based on what I've been listening to recently\", \"my recent favorites\", \"on repeat\"\n")
        append("• \"My most played songs\", \"can't let go\" (your most replayed), \"this month's obsessions\", \"old obsessions\"\n")
        append("• \"Throwbacks\", \"rediscover\", \"a year ago today\", \"my mood a year ago\"\n")
        append("• \"Something new\", \"discover new artists\", \"deep cuts\", \"artist spotlight\", \"songs I never skip\", ")
        append("\"one-hit wonders\", \"second chances\", \"unreleased\", \"streaks\"\n")
        append("• \"Night drive\", \"tempo matched\", \"more of this mood\", \"the opposite\", \"build it up\", \"wind it down\", ")
        append("\"this time of day\"\n")
        append("• Anything else: an artist, a genre, a decade or a vibe (\"play the 80s\", \"some indie\", \"songs about summer\")\n")
        append("This song:\n")
        append("• \"Add this to a playlist\" (the DJ asks which; or \"add this to my <name> playlist\")\n")
        append("• \"Like this song\", \"unfavorite this\", \"save this for later\", \"add this to my library\", \"download this\", ")
        append("\"follow this artist\"\n")
        append("• \"More like this\", \"less like this\", \"never play this again\" (skipped, and left out from now on)\n")
        append("• Moods: \"the mood is right\", \"wrong mood\", \"this isn't a happy song\"\n")
        append("• The correction queues: \"queue a mood edit\", \"queue a lyrics edit\", \"I want the clean version\" or \"queue ")
        append("an explicit change\", \"queue a cut\", \"queue a colour correction\"\n")
        append("• \"Mark this as a soundtrack\", \"this isn't a soundtrack\"\n")
        append("Asking: \"what's playing?\", \"what's next?\", \"what's this song about?\", \"what mood is this?\", \"what album ")
        append("is this?\", \"when did this come out?\", \"what's the tempo?\", \"how much time is left?\", \"how many songs are ")
        append("left?\", \"how many times have I played this?\"\n\n")
        append("The DJ answers each one in a few words (\"Okay, it's up next\", \"Added to your favorites\"), and says so when it ")
        append("couldn't find something or didn't catch what you said.\n\n")
        append("Never by voice: deleting anything, and what needs the screen (the tagger, the EQ, sharing).")
    }
}
