package org.omarchy.music

/** (8.4.33, the owner's) Hands-free: what was said after "Hey DJ, listen" (or after the DJ's beep), as a
 *  command. Each command can be said several ways; docs/rebuild/HANDS_FREE_PLAN.md lists them, and [HELP] (the DJ tab's
 *  ⓘ) tells the listener. Nothing here does anything: the app carries the command out (VoiceCommands). */
object VoiceCommandRules {
    /** kind: what to do; a, b: the names said (a song and its artist, an album and its artist, a playlist, a mood);
     *  n: a number said (seconds, minutes, a volume, how many songs); title: "a lot of …" as said, as a song may be called that. */
    data class Cmd(val kind: String, val a: String = "", val b: String = "", val n: Int = 0, val title: String = "") {
        val djOnly: Boolean get() = kind in DJ_ONLY
    }

    /** The commands that only make sense in the DJ (the ⓘ lists them apart). */
    val DJ_ONLY = setOf("skip_set", "switch", "what_set", "quiet", "dj_stop")

    /** The two wake words (the owner's): both always listened for. */
    // (8.4.35, the owner's: "There is one song I have that does say hey DJ… I want the first command to be hey DJ listen")
    // (8.4.36, the owner's: "get rid of the hey Radon command and just keep it at hey DJ listen": it once woke by itself)
    val WAKE = listOf("hey dj listen")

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
        "a hundred" to 100, "one hundred" to 100, "two hundred" to 200, "hundred" to 100, "an" to 1, "a" to 1, "half an" to 30)
    private fun num(s: String): Int? = s.trim().toIntOrNull() ?: NUMBERS[s.trim()]
    private const val NUM = "(\\d+|one hundred|two hundred|one|two|three|four|five|six|seven|eight|nine|ten|fifteen|twenty|thirty|forty five|forty|fifty|sixty|seventy|eighty|ninety|a hundred|hundred|half an|an|a)"

    /** What was said, tidied: lower case, no punctuation, no wake word, no "please" or "can you". */
    fun clean(said: String): String {
        var t = said.lowercase().replace('’', '\'').replace(Regex("[^\\p{L}\\p{N}' %-]"), " ").replace(Regex("\\s+"), " ").trim()
        t = t.replace(Regex("^(?:(?:hey|hi|okay|ok) )?(?:dj|d j|deejay|radon|raydon|radio)\\b[ ,]*(?:listen\\b[ ,.]*)?"), "")
        repeat(3) {
            t = t.replace(Regex("^$FILL_START "), "")
            t = t.replace(Regex("^$ASK_START"), "")
            t = t.replace(Regex("^$WANT_START "), "")
            t = t.replace(Regex(" $FILL_END$"), "")
            t = t.replace(Regex("^$WANT_START "), "")
        }
        return t.trim()
    }

    /** The words around a command that change nothing (the full list names them): at the start, then at the end. */
    private const val FILL_START = "(?:please|so|um|uh|umm|er|okay|ok|now|hey|and|alright|all right|yo|well|oh|actually|also|hmm)"
    private const val ASK_START = "(?:can|could|would|will) you (?:please )?"
    private const val WANT_START = "(?:i want you to|i'd like you to|i need you to|go ahead and|let's|lets|could you|can you|would you|will you|i wanna|i want to|i'd like to|try to|just|maybe)"
    private const val FILL_END = "(?:please|for me|now|right now|thanks|thank you|thanks dj|real quick|quickly|if you can|if you could|would you|okay|ok)"

    private val THIS = "(?:this|this song|this one|this track|it|the song|the playing song|the current song|the song playing|what's playing|the current track)"
    private val MY = "(?:my |the )?"

    // ---- (9.2.5) "undo hands-free queue" ----
    private const val UNDO_VERB = "(?:undo|remove|clear|clear out|cancel|delete|drop|empty|erase|wipe|reset|scrap|dump|ditch|unqueue|get rid of|take out|take away|take off|take back|throw out|end|stop|exit|leave|skip|forget)"
    private const val HANDS_QUEUE = "hands free (?:mode )?(?:queue|queues|songs?|music|tracks?|ones|list|additions|requests|picks|stuff)"
    private const val OF_QUEUE = "(?: (?:from|out of|off|in) (?:the |my )?queue)?"
    private const val OWN_QUEUE = "(?:queue|list|songs|music|playlist)"

    /** label: which command it is, for the full list of ways to say each one (ALL_HELP). */
    private class Rule(val pattern: String, val label: String, val make: (MatchResult) -> Cmd?) { val re = Regex("^(?:$pattern)$") }
    private fun r(pattern: String, kind: String) = Rule(pattern, kind) { Cmd(kind) }
    private fun r(pattern: String, label: String, make: (MatchResult) -> Cmd?) = Rule(pattern, label, make)
    private fun g(m: MatchResult, i: Int) = m.groupValues.getOrNull(i).orEmpty().trim()

    /** A name said (an artist, an album): without "the" or "some" in front. */
    private fun name(s: String) = s.trim().replace(Regex("^(?:some|the|a|an) "), "").replace(Regex(" (?:songs|music|tracks)$"), "").trim()

    /** (9.2.5) The words music is asked for with, before "more …" or "a lot of …". */
    private const val ASK_VERB = "(?:play|put on|throw on|throw in|put in|give|get|gimme|let me hear|let me get|let me have|let's hear|hear|listen to|i want|i need|i'd like|i'd love|i'd love to hear|i could use|i'm craving|i feel like|i feel like hearing|can i get|can i hear|can i have|can we get|can we hear|add|queue|queue up|line up|start|start playing|spin|blast|bump|shuffle|hit me with)(?: me| us)?"
    /** What "more" is asked with: "play more …", "I want to hear some more …", "add more …", or nothing before it. */
    private const val MORE_VERB = "(?:$ASK_VERB )?"
    private const val MORE = "$MORE_VERB(?:some |a little |a little bit |a bit |a few |a couple |a couple of |even )?"
    /** (9.2.4, the owner's: "play a lot of Owl City… or play a lot more of Owl City… it would queue up 10 songs"; 9.2.5:
     *  "different ways of saying it so that the command always goes through") */
    private const val BIG = "(?:whole|big|huge|giant|good|great|large|long|massive|solid|decent|fair|serious|crazy|ridiculous|insane|awful|real)"
    private const val LOTS = "(?:(?:a |an |quite a |such a )?(?:$BIG )?(?:lot|bunch|ton|load|heap|pile|stack|slew|boatload|truckload)|(?:a |an )$BIG (?:amount|number|deal|bit|few|dose|helping|batch|chunk|block|set)|quite a bit|quite a few|alot|lots|bunches|tons|loads|heaps|piles|stacks|boatloads|truckloads|oodles|plenty)"
    private const val THINGS = "(?:songs|music|tracks|stuff|hits|tunes|jams)"
    /** How many songs "a lot of" an artist is (a set is up to six). */
    const val LOT = 10
    /** "… next", "… to the queue": where more of something goes anyway. */
    private val MORE_TAIL = Regex(" (?:(?:up )?next(?: up)?|after this(?: song| one)?|(?:to|in|on|into) (?:the |my )?queue|(?:to|at) the end(?: of the queue)?)$")

    /** (9.2.4) "More <what>": a set or a list of yours as without "more" ("more sad songs", "more of my favorites"), else
     *  what's asked for (an artist, a genre, a vibe), b saying it was "more" of it, as a song of yours may be called just
     *  that ("More", by an artist: "more_by"). A title by its sound ("More Than a Feeling") is one. */
    private fun more(said: String, by: Boolean): Cmd? {
        val x = said.replace(Regex("^(?:some|a|an) "), "").replace(Regex(" (?:songs?|music|tracks|stuff)$"), "").trim()
        if (x.isEmpty() || Regex("$THIS|that|those|these|them|him|her|the same|songs?|music|tracks|stuff").matches(x)) return null
        if (Regex("^(?:(?:songs?|music|stuff|tracks|something) )?like\\b").containsMatchIn(x)) return null
        if (!by && Regex("^(?:than|and|more|or)\\b").containsMatchIn(x)) return Cmd("ask", a = "more $said", b = "title")
        rules("play $said")?.takeIf { it.kind in LISTS }?.let { return it }
        return Cmd("ask", a = x, b = if (by) "more_by" else "more")
    }
    /** (9.2.4) "A lot of <what>", "a lot more of <what>": [LOT] songs of it (or n of them); a list of yours as without it.
     *  b: "lot", or "lot_by" for "a lot by …", as a song of yours may be called "A Lot" (Cmd.title: what was said). */
    private fun lot(said: String, b: String = "lot", n: Int = LOT): Cmd? {
        val x = said.replace(Regex("^(?:some|a|an) "), "").replace(Regex("^$THINGS (?:by|from|of) "), "")
            .replace(Regex("(?<=.) (?:today|tonight|for a while|for a bit|this time|in a row|back to back|if you have (?:it|them|any))$"), "")
            .replace(Regex("'s (?:best |greatest |biggest |top )?(?:songs?|$THINGS)$"), "").replace(Regex(" (?:songs?|$THINGS)$"), "").trim()
        if (x.isEmpty() || Regex("$THIS|that|those|these|the same|the|(?:the )?(?:songs?|$THINGS)|$ASK_VERB").matches(x)) return null   // ("play Marathon": a song)
        if (Regex("^(?:than|and|or)\\b").containsMatchIn(x)) return null
        // ("a lot of love by …": a song and its artist)
        if (b == "lot" && Regex(". by .").containsMatchIn(x)) return null
        if (Regex("^(?:(?:songs?|music|stuff|tracks|something) )?like\\b").containsMatchIn(x)) return rules("play more $x")
        if (Regex("them|him|her|this artist|this band").matches(x)) return Cmd("this_artist")
        rules("play $x")?.takeIf { it.kind in LISTS && !(it.kind == "set" && it.a.startsWith("mood:")) }?.let { return it }
        return Cmd("ask", a = x, b = b, n = n)
    }
    /** (9.2.5) "Play Owl City a lot", but not "Thanks a Lot" or "I Like You a Lot". */
    private fun lotAfter(said: String): Cmd? = if (Regex("thanks|thank you|.* (?:you|me|it|us|her|him|them)|you|me|it|us").matches(said)) null else lot(said)

    /** (9.2.6, the owner's: "Can I ask it to play as many as I want?") As many as anyone has of an artist, and "every song by". */
    const val MOST = 500
    private val DOZENS = mapOf("a dozen" to 12, "half a dozen" to 6, "two dozen" to 24)
    /** (9.2.5) "Ten songs by <artist>": that many, 2 to [MOST]. */
    private fun many(n: String, said: String): Cmd? = (DOZENS[n] ?: num(n))?.takeIf { it >= 2 }?.let { lot(said, "lot", it.coerceAtMost(MOST)) }

    /** (9.2.5) As it's said out loud, or written down by the listener: "a lotta", "lotsa", "a buncha", "a bunch a",
     *  "lots and lots of". ("Whole Lotta …", with no "a" before it, is a song's name.) */
    private fun spokenLot(t: String): String = t
        .replace(Regex("\\b(a (?:whole )?)lotta\\b"), "$1lot of").replace(Regex("\\b(lots|loads|tons)a\\b"), "$1 of").replace(Regex("\\bbuncha\\b"), "bunch of")
        .replace(Regex("\\b(lots?|tons?|loads?|heaps?|bunch|bunches)(?: (?:and )?(?:a )?\\1)+\\b"), "$1")
        .replace(Regex("\\b(lots?|tons?|loads?|heaps?|bunch|bunches) (?:a|o|o'|uh|off) (?=.)"), "$1 of ")

    /** (9.2.5) "Hands-free" and "queue" however the listener writes them ("handsfree", "hand free", "hands-free cue", "Q"). */
    private fun spokenHands(t: String): String = t
        .replace(Regex("\\b(?:hands?|hand's|hans)[ -]?(?:free|3|three)\\b"), "hands free")
        .let { x -> if ("hands free" in x || Regex("\\b(?:back to|return to|normal|regular|original|undo)\\b").containsMatchIn(x)) x.replace(Regex("\\b(?:cues?|q|kew|que|key)(?=$| (?:back|normal|with|using|by|from)\\b)"), "queue") else x }

    private val LISTS = setOf("set", "favorites", "playlist", "play_later", "this_album", "this_artist", "surprise")

    private val RULES: List<Rule> = listOf(
        // ---- only in the DJ ----
        // (8.4.34, the owner's: "If I want it to skip the set, I will specifically say skip the set") only "skip" skips
        r("skip (?:this |the |to the next |to another |over this |past this )?(?:whole |entire |current )?set(?: please)?|skip sets?|skip ahead to the next set", "skip_set"),
        // everything else a new set is asked with: the DJ's next set, after the song that's on
        r("(?:next|new|change|another|different|switch|change the|the next|go to the next|move on to the next|on to the next|jump to the next|go to another|start a new|start another|give me a new|give me another|give me a different|play a new|play another|play a different) set(?: please)?|(?:i'm |i am )?(?:done|bored|tired|over) with this set|end (?:this|the) set|this set is (?:boring|bad|not it|not working)|move on(?: from this set)?|i don't like this set|lose this set|ditch this set|drop this set|switch it up|switch things up|change it up|change things up|mix things up|shake it up|shake things up|something else|something different|play something else|play something different|give me something else|give me something different|i'm bored of this|i'm bored|change the vibe|change the mood|switch the vibe|switch the mood|new vibe|different vibe|switch it|change it|something new please|surprise me with something else", "switch"),
        r("what set is this|what (?:kind of )?set (?:is this|are we on|is playing|is on|are we in|am i on|am i listening to)|what's this set(?: called)?|which set is this|what are we listening to|what's the set|what is the set|what set are we on|what's the theme(?: of this set)?|what's this set about|what kind of set is playing|name this set|what's playing in the dj", "what_set"),
        r("be quiet|quiet|stop talking|skip the talk(?:ing)?|shut up|enough talking|less talking|no talking|hush|quiet down|keep it down|don't talk|zip it|just play(?: the music)?|no more talking|cut the talking|skip the intro|stop the talking|that's enough", "quiet"),
        r("stop the dj|turn off the dj|turn the dj off|dj off|end the dj|stop dj|exit the dj|leave the dj|quit the dj|close the dj|i'm done with the dj|no more dj|get out of the dj|switch off the dj|turn dj off|stop dj mode|end dj mode|exit dj mode", "dj_stop"),
        // ---- the DJ, anywhere ----
        r("start the dj|turn on the dj|turn the dj on|dj on|start dj|dj mode|take over|dj take over|you take over|take it away|start a dj set|play the dj|open the dj|go to the dj|switch to the dj|put on the dj|start dj mode|turn on dj mode|dj time|let the dj play|you pick the music|be my dj|dj for me|go dj mode|start the dj up|fire up the dj|i want the dj", "dj_start"),
        // ---- playing ----
        r("pause|stop|stop the music|stop playing|stop it|hold on|wait|hang on|pause (?:the )?(?:music|song|it|this|track|playback)|hold up|one sec(?:ond)?|give me a (?:sec|second|minute)|stop the song|freeze|pause for a (?:sec|second|minute)|pause it for a (?:sec|second|minute)|put it on pause|stop for a (?:sec|second|minute)", "pause"),
        r("play|resume|keep going|unpause|continue|keep playing(?: (?:the )?music)?|play (?:the )?music|start (?:the )?music|resume (?:the )?music|go on|carry on|resume playing|start playing|play it|keep it going|back to the music|press play|hit play|start it(?: again| back up)?|play again|resume it|let it play|music please|okay go|go ahead|start (?:the )?song", "play"),
        r("(?:skip|go|jump|fast forward|move) (?:ahead|forward)(?: by)? $NUM seconds?|fast forward $NUM seconds?", "seek_ahead") { m -> num(g(m, 1))?.let { Cmd("seek", n = it) } },
        r("(?:skip|go|jump|move) back(?:wards)?(?: by)? $NUM seconds?|rewind(?: by)? $NUM seconds?|back $NUM seconds?", "seek_back") { m -> num(g(m, 1).ifEmpty { g(m, 2) }.ifEmpty { g(m, 3) })?.let { Cmd("seek", n = -it) } },
        r("skip $NUM (?:songs|tracks)(?: ahead)?|skip (?:the next )?$NUM(?: songs)?", "skip_n") { m -> num(g(m, 1).ifEmpty { g(m, 2) })?.takeIf { it in 2..20 }?.let { Cmd("skip_n", n = it) } },
        r("$UNDO_VERB (?:all )?(?:of )?(?:the |my )?$HANDS_QUEUE$OF_QUEUE" +
            "|(?:undo|clear|cancel|remove|reset) (?:the |my )?hands free(?: mode)?" +
            "|take (?:all )?(?:of )?(?:the |my )?$HANDS_QUEUE (?:out|off|away|back|back out)(?: of (?:the |my )?queue)?" +
            "|$UNDO_VERB (?:everything|all|what|whatever|(?:all )?(?:of )?(?:the )?(?:songs|music|tracks|stuff|ones|things)) (?:that )?i(?:'ve| have)? (?:just )?(?:added|queued|queued up|asked for|requested|put in|put on|played)$OF_QUEUE(?: to (?:the |my )?queue)? (?:with|using|by|through|via|in|on) (?:the )?(?:hands free(?: mode)?|my voice|voice|voice commands?)" +
            "|$UNDO_VERB (?:everything|all|(?:all )?(?:of )?(?:the )?(?:songs|music|tracks|stuff|ones|things)) (?:that )?i(?:'ve| have)? (?:just )?(?:asked for|requested|asked you for|asked you to play|told you to play)$OF_QUEUE" +
            "|(?:no more|enough|enough of the|i'm done with the|done with the) $HANDS_QUEUE" +
            "|(?:(?:go|get|switch|take me|bring me|get me|put me) )?back to (?:my|the) (?:normal|regular|original|usual|old|main|first|real|other) $OWN_QUEUE" +
            "|(?:return to|resume|play|continue|restore|bring back) (?:my|the) (?:normal|regular|original|usual|old|main|real) queue" +
            "|(?:go |get |switch |take me |bring me )?back to (?:my|the) queue|return to (?:my|the) queue" +
            "|(?:go |get |switch )?back to (?:the )?(?:dj's|djs) (?:set|songs|queue|picks|music|list)" +
            "|(?:put|set) (?:my|the) queue back(?: (?:to normal|how it was|like it was|the way it was|to how it was))?|(?:make|get) (?:my|the) queue (?:back to )?normal(?: again)?", "undo_hands"),
        r("skip the next (?:song|one|track)|remove the next (?:song|one|track)|take (?:out )?the next (?:song|one) out|don't play the next (?:song|one)", "remove_next"),
        r("skip|next|next song|next track|skip (?:this|this song|this one|the song|it|song|track|this track|ahead a song)|play the next song|skip ahead|next one|i don't want this one|not this one|not feeling this(?: one| song)?|move on to the next song|go to the next song|change the song|change song|another song|a different song|next please|skip it|skip that|skip this one please|on to the next one|not this song|i'm not feeling this|i don't like this one", "next"),
        r("go back|previous|previous song|previous track|last song|back|play (?:that|the last song|the previous song|the last one|that last song|that last one) again|go back a song|go back one|the last one|back one|back a song|go to the previous song|go to the last song|play the previous (?:song|track|one)|play the last (?:song|track|one)|rewind a song|the song before|play the one before", "prev"),
        r("restart|restart (?:this|this song|the song|it|this track|this one)|start (?:this|this song|the song|it|this one) (?:over|again|from the (?:top|beginning|start))|(?:play it |take it |go |start )?(?:back )?from the (?:top|beginning|start)|play this (?:one |song )?again|play it again|again|one more time|run it back|replay(?: this| it| this song)?|from the beginning|back to the (?:start|beginning)|start over|take it from the top|rewind (?:this|it|the song)(?: to the start)?|go back to the (?:start|beginning)(?: of (?:the|this) song)?", "restart"),
        r("(?:set )?(?:the )?volume (?:to |at )?$NUM(?: percent| %)?|turn (?:it|the volume|the music|the sound)(?: up| down)? to $NUM(?: percent| %)?|(?:put|set|make) (?:the )?(?:volume|it|the music|the sound) (?:at|to) $NUM(?: percent| %)?", "volume") { m -> num(g(m, 1).ifEmpty { g(m, 2) }.ifEmpty { g(m, 3) })?.let { Cmd("volume", n = it.coerceIn(0, 100)) } },
        r("mute|mute (?:it|the music|the sound)|silence", "mute"),
        r("unmute|unmute (?:it|the music|the sound)|sound on|bring the sound back", "unmute"),
        r("louder|turn it up|volume up|turn (?:the )?(?:volume|music|sound) up|turn up (?:the )?(?:volume|music|sound)|up the volume|crank it(?: up)?|a (?:bit|little|little bit) louder|make it louder|pump it up|raise the volume|increase the volume|i can't hear (?:it|this|the music)|too quiet|it's too quiet|bump it up|turn it up a (?:bit|notch|little)|more volume|louder please|blast it", "volume_up"),
        r("quieter|softer|turn it down|volume down|turn (?:the )?(?:volume|music|sound) down|turn down (?:the )?(?:volume|music|sound)|lower (?:the )?(?:volume|music|sound)|a (?:bit|little|little bit) quieter|make it quieter|too loud|it's too loud|decrease the volume|lower it|bring it down|turn it down a (?:bit|notch|little)|less volume|not so loud|quieter please|tone it down", "volume_down"),
        r("(?:cancel|stop|turn off|end|clear) (?:the )?sleep timer|no sleep timer|sleep timer off", "sleep_off"),
        r("(?:stop|pause|turn off|end|sleep)(?: the)?(?: music| playing| playback)? in $NUM (minutes?|hours?)|(?:set )?(?:a )?sleep timer(?: for)? $NUM (minutes?|hours?)|sleep in $NUM (minutes?|hours?)", "sleep") { m ->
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
        r("what's playing|what is playing|what song is this|what song is playing|what's this|what is this|what track is this|what's the song|what's on|what song are we on|who's the artist|who is the artist|what's this track|who made this(?: song)?|tell me what's playing|what song|which song is this|what's this song(?: called)?|what is this song(?: called)?|what's this called|what is this called|who (?:sings|sang|is singing|is) this(?: song| one)?|who is this|who's this|who's singing|name this song|what am i listening to|what's the name of this song", "what_playing"),
        r("what mood is this|what moods? (?:is|does) this (?:song )?(?:have|in)|why is this (?:song )?(?:in )?(?:a |an )?([a-z]+)(?: song)?|what's the mood(?: of this(?: song)?)?|what mood is this song", "what_mood"),
        r("what album is this(?: from| on)?|which album is this(?: from)?|what's the album|what album is this song (?:from|on)", "what_album"),
        r("what year is this(?: from)?|when did this come out|how old is this song|when was this (?:song )?(?:released|made)", "what_year"),
        r("what's the tempo|what tempo is this|what's the bpm|how fast is this(?: song)?|what bpm is this", "what_tempo"),
        r("how much (?:time )?is left(?: in this song)?|how long is (?:this|this song|left)|how long until this (?:song )?ends|how much longer(?: is this song)?", "time_left"),
        r("how many songs are left|how many songs (?:are )?in the queue|how long is the queue|how much is left in the queue|how many (?:songs )?(?:are )?(?:still )?to come", "queue_left"),
        r("what's next|what is next|what's coming up|what is coming up|what's up next|what song is next|what's after this|what is after this|what plays next|what's the next song|what comes next|what song comes next|what's playing next|what's on next|what are we hearing next|what's the next track|what will play next|what's after this (?:song|one)", "whats_next"),
        r("what's this song about|what is this song about|what does this song mean|tell me about this song|what's it about|what is it about|what's the meaning of this song", "about"),
        r("how many times have i (?:played|heard|listened to) (?:this|this song|it)|how often (?:have i played|do i play) (?:this|this song|it)|how many plays (?:does this have|is this)", "play_count"),
        // ---- this song ----
        r("(?:the |that |its |this |this song's )?moods? (?:is|are) (?:right|correct|good|spot on)|right mood|correct mood|good mood call|that's the right mood|mood is right", "mood_right"),
        r("(?:the |that |its |this |this song's )?moods? (?:is|are) (?:wrong|off|bad|incorrect)|wrong mood|that's the wrong mood|bad mood|mood wrong", "mood_wrong"),
        r("(?:this|this song|it|that)(?:'s| is)? (?:not|isn't|is not|ain't) (?:a |an )?([a-z -]+?)(?: song| one| at all)?|not ([a-z -]+?)(?: song)?", "not_mood") { m ->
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
        r("(?:like|love|favou?rite|heart|star) $THIS|add $THIS to (?:my )?(?:favou?rites|liked songs|likes|loved songs)|save $THIS to (?:my )?(?:favou?rites|liked songs)|i love this(?: song| one| track)?|i like this(?: song| one| track)?|this (?:song )?is (?:great|amazing|fire|so good|a banger)|this slaps|what a song|great song|love it|like it|i love it|i like it|that's a favou?rite|make (?:this|it) a favou?rite|mark (?:this|it) as a favou?rite", "like"),
        r("save $THIS for later|add $THIS to (?:my )?listen later|listen to (?:this|it) later|save for later", "later"),
        r("add $THIS to (?:my )?library|keep this(?: one| song)?|save $THIS to (?:my )?library|add to my library", "library"),
        r("download $THIS|save $THIS (?:offline|to my phone|to the phone)|make $THIS available offline", "download"),
        r("follow (?:this artist|them|him|her|this band|the artist|this singer)", "follow"),
        r("follow ([a-z0-9' &.-]+)", "follow") { m -> Cmd("follow", a = name(g(m, 1))) },
        r("less like this|fewer (?:songs )?like this|not so many like this|less of this", "less_like"),
        r("more like this|i want more like this|more of this kind|more songs like this one|more of this|i want more of this", "more_like"),
        r("never play $THIS(?: again)?|i never want to hear (?:this|it|this song) again|get rid of this(?: song)?|take this out of the dj|no more of this song|don't ever play (?:this|it) again|don't play $THIS (?:again|in the dj|anymore|ever again)|i don't like this(?: song| one)?|i hate this(?: song| one)?|ban $THIS|not for me|i'm sick of this(?: song)?|i'm tired of this(?: song)?|block $THIS", "never"),
        r("play this album|play the album this (?:song )?is (?:from|on)|play (?:the rest of )?this album|put on this album|play the whole album|play the album", "this_album"),
        r("more (?:from|by) this artist|play more (?:from|by) (?:this artist|them|him|her)|more of this artist|play this artist|play more of (?:this artist|them)|other songs by (?:this artist|them)|(?:play )?more songs by (?:this artist|them|him|her)", "this_artist"),
        r("(?:play |add )?$THIS again later|add $THIS to the end(?: of the queue)?|queue $THIS again|put $THIS at the end(?: of the queue)?|play $THIS again at the end", "again_later"),
        r("surprise me|play (?:some )?more(?: music| songs)?|play anything|play something random|random set|anything|you pick|dealer's choice|whatever you want|play whatever|you choose|your choice|i don't care|whatever|anything's fine|anything is fine|pick something|pick for me|choose for me|play me something|play something|something random|random|your call|up to you|dj's choice", "surprise"),
        r("(?:start|make|play|give me) a (?:song )?radio(?: from this(?: song)?| for this(?: song)?| based on this(?: song)?)?|song radio|radio from this(?: song)?|play songs like this(?: one)?|play more songs like this|play more (?:like|of) this(?: one)?|similar songs|songs like this", "radio"),
        r("(?:add|put|save|stick) $THIS (?:to|in|into|on) (?:a |my |the )?playlist|add $THIS to one of my playlists|add to (?:a )?playlist", "to_playlist"),
        r("(?:add|put|save|stick) $THIS (?:to|in|into|on) ${MY}(.+?) playlist|(?:add|put|save|stick) $THIS (?:to|in|into|on) (?:the |my )?playlist (.+)", "to_playlist") { m ->
            Cmd("to_playlist", a = g(m, 1).ifEmpty { g(m, 2) })
        },
        // ---- songs, albums, playlists ----
        r("(?:add|put|queue)(?: up)? (?:the song )?(.+?) by (.+?) (?:to the end(?: of the queue)?|at the end(?: of the queue)?|last|to the queue later|to the back(?: of the queue)?|later)", "add_end") { m -> Cmd("add_end", g(m, 1), g(m, 2)) },
        r("(?:play|put on|queue up|queue) (?:the )?album (.+?)(?: by (.+))?|play (.+?) by (.+?),? the album|play the (.+?) album(?: by (.+))?|put on (?:the )?(.+?) album(?: by (.+))?", "album") { m ->
            val pairs = listOf(1 to 2, 3 to 4, 5 to 6, 7 to 8).firstOrNull { (a, _) -> g(m, a).isNotEmpty() } ?: return@r null
            Cmd("album", name(g(m, pairs.first)), g(m, pairs.second))
        },
        r("(?:play|put on|start) (?:my |the )?listen later(?: playlist)?", "play_later"),
        r("(?:play|put on|shuffle) (?:my |the )?(?:favou?rites|liked songs|favou?rite songs|likes|loved songs|hearted songs)", "favorites"),
        r("(shuffle|play|put on|start) (?:my |the )?(.+?) playlist|(shuffle|play|put on) (?:my |the )?playlist (.+)", "playlist") { m ->
            val shuffle = g(m, 1) == "shuffle" || g(m, 3) == "shuffle"
            Cmd("playlist", a = g(m, 2).ifEmpty { g(m, 4) }, n = if (shuffle) 1 else 0)
        },
        // ---- sets ----
        // (8.4.34, the owner's) "play my top 5 / 10 / 15 from <artist>": exactly those, all time, played lately or not
        r("(?:give me |play |put on |start |queue up |queue |shuffle )?(?:me )?(?:my |the )?(?:all ?time )?top $NUM (?:songs |tracks |hits |most played )?(?:by|from|of) (.+?)(?: of all time| all time| ever)?|(?:give me |play |put on )?(?:my |the )?(?:all ?time )?top $NUM (.+?) songs(?: of all time| all time| ever)?|(?:play |give me )?my $NUM most played (?:songs )?(?:by|from) (.+)", "topby") { m ->
            val n = listOf(1, 3, 5).firstNotNullOfOrNull { i -> num(g(m, i)) } ?: return@r null
            val a = listOf(2, 4, 6).map { g(m, it) }.firstOrNull { it.isNotEmpty() } ?: return@r null
            Cmd("set", a = "topby:${n.coerceIn(1, 50)}:" + name(a))
        },
        r("(?:give me |play |put on |start )?(?:a set of |a set with )?my (?:most played|top|most listened to|most listened|most streamed|favou?rite|best) (?:songs |tracks |hits )?(?:by|from) (.+)|my top (.+?) songs|play my most played (.+)|my favou?rite (.+?) songs|(?:play |give me )?(?:the )?(.+?) songs i play (?:the )?most", "mostplayedby") { m ->
            val a = (1..5).map { g(m, it) }.firstOrNull { it.isNotEmpty() } ?: return@r null
            Cmd("set", a = "mostplayedby:" + name(a))
        },
        r("(?:give me |play |put on )?(?:a set of )?my most (?:replayed|repeated|looped|re played) (?:songs |tracks )?(?:by|from) (.+)|(?:play )?the (.+?) songs i (?:put |had |have |keep |kept )?on repeat|my most (?:replayed|repeated|looped) (.+?)(?: songs)?", "loopsby") { m ->
            val a = (1..3).map { g(m, it) }.firstOrNull { it.isNotEmpty() } ?: return@r null
            Cmd("set", a = "loopsby:" + name(a))
        },
        r("(?:give me |play )?(?:a set of )?my (?:most played|top)(?: songs| tracks| hits)?(?: ever| of all time)?|play my top songs|my all ?time favou?rites|my most listened(?: to)?(?: songs)?|my greatest hits", "set:mostplayed"),
        r("(?:give me )?(?:a set |something |songs )?based on what i've been (?:listening to|playing|into)(?: recently| lately| this week)?|(?:play )?what i've been (?:into|playing|listening to)(?: recently| lately| this week)?|my recent favou?rites|my current favou?rites|what i've had on repeat(?: lately| recently)?|(?:what i have |my )?on repeat|heavy rotation|recent favou?rites|my recent (?:songs|plays|music)|what i('ve| have) been (?:loving|bumping) lately", "set:repeat"),
        r("my repeat songs this month|this month's obsessions|what i've had on repeat this month|my obsessions this month", "set:loopsmonth"),
        r("(?:songs i )?can't let go(?: of)?|songs i (?:always |keep )?replay|my most (?:replayed|repeated|looped)(?: songs)?|the songs i (?:replay|repeat) (?:the )?most", "set:loops"),
        r("my old obsessions|old obsessions|what i used to have on repeat", "set:loopsthen"),
        r("(?:play |give me |put on )?(?:the )?songs i (?:always |usually |often |keep )?ask (?:you )?(?:for|to play)(?: most)?|(?:play |give me |put on )?my (?:most )?(?:requested|requests)(?: songs)?|(?:play |give me )?(?:my )?most requested(?: songs)?", "set:voiceasked"),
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
        r("(?:give me |play |put on |i want |i need |i'd like |can i get |start )?(?:a |an |some |me |me a |me some )?(?:something |songs |music )?(?:to |that's |that are )?([a-z -]+?)(?: mood)?(?: set| songs| music| vibes| tracks| stuff| mix| playlist)?", "moodset") { m ->
            val w = g(m, 1).removePrefix("something ").trim().replace(Regex("^(?:work out|relax|chill|focus|party|dance) to$")) { it.value.removeSuffix(" to") }
            moodOf(w)?.let { Cmd("set", a = "mood:$it") }
        },
        // ---- anything else asked for: a song by an artist, an artist, a genre, a decade, a vibe ----
        r("$ASK_VERB (?:some |a |any |another |one more |a few |a couple |a couple of |a handful of |several |other |some other )?(?:songs?|music|tracks?|stuff|something|something else|anything) (?:by|from) (.+)", "ask_by") { m -> Cmd("ask", a = "songs by " + name(g(m, 1))) },
        // (9.2.4, the owner's: "play more Owl City… it said it couldn't find") more of an artist: "more" isn't part of the
        // name, and "more", "more songs" aren't a song's title. Before the song by an artist, which they'd be taken as
        r("$MORE_VERB$LOTS (?:more(?: of| by| from)?|of) (?:$THINGS (?:by |from |of )?)?(.+)", "ask_lot") { m -> lot(g(m, 1)) },
        r("$MORE_VERB$LOTS by (.+)", "ask_lot") { m -> lot(g(m, 1), "lot_by") },
        // (9.2.5) the other ways it's said
        r("$MORE_VERB$LOTS $THINGS (?:by|from|of) (.+)", "ask_lot") { m -> lot(g(m, 1)) },
        r("$MORE_VERB(?:way|much|far|so much|many|so many) more (?:of |by |from )?(?:$THINGS (?:by |from |of )?)?(.+)", "ask_lot") { m -> lot(g(m, 1)) },
        r("$MORE_VERB(?:so |a good |a great )?(?:many|multiple|numerous) $THINGS (?:by|from|of) (.+)", "ask_lot") { m -> lot(g(m, 1)) },
        r("$MORE_VERB(?:so |a good |a great )?(?:many|multiple|numerous) (.+?) $THINGS", "ask_lot") { m -> lot(g(m, 1)) },
        r("$MORE_VERB(?:as much|as many)(?: of)? (.+?) as (?:you can|you can find|you have|you've got|you got|i have|i've got|possible|there is|there are|you want|you like)", "ask_lot") { m -> lot(g(m, 1)) },
        r("$MORE_VERB(?:a |an )?marathon of (.+)|(?:$ASK_VERB |do |have )?(?:a |an )?(.+?) marathon|binge (?:on )?(.+)", "ask_lot") { m -> lot(g(m, 1) + g(m, 2) + g(m, 3)) },
        r("(?:fill|load|pack|stack|flood)(?: up)? (?:the |my )?queue(?: up)? with (?:$LOTS of |some |more )?(.+)", "ask_lot") { m -> lot(g(m, 1)) },
        r("(?:load|fill|stock)(?: me)? up (?:on|with) (?:$LOTS of |some |more )?(.+)|go (?:heavy|hard|big|all in|all out|crazy) on (.+)", "ask_lot") { m -> lot(g(m, 1) + g(m, 2)) },
        r("keep playing (.+)|keep (?:the |that )?(.+?) coming", "ask_lot") { m -> lot(g(m, 1) + g(m, 2)) },
        r("$ASK_VERB (.+?) (?:a lot|a whole lot|a bunch|a ton)", "ask_lot") { m -> lotAfter(g(m, 1)) },
        r("$MORE_VERB(?:$NUM|(a dozen|half a dozen|two dozen)) (?:more )?$THINGS (?:by|from|of) (.+)", "ask_n") { m -> many(g(m, 1) + g(m, 2), g(m, 3)) },
        r("$MORE_VERB(?:every|every single|each) (?:song|track) (?:by|from|of) (.+)", "ask_n") { m -> lot(g(m, 1), "lot", MOST) },
        r("$MORE_VERB(?:all|all of|all the|all of the) (?:songs|music|tracks) (?:by|from|of) (.+)", "ask_n") { m -> lot(g(m, 1), "lot", MOST) },
        r("$MORE_VERB(?:$NUM|(a dozen|half a dozen|two dozen)) more (.+?) $THINGS", "ask_n") { m -> many(g(m, 1) + g(m, 2), g(m, 3)) },
        r("${MORE}more (?:(?:songs|music|tracks|stuff|hits) )?(?:by|from|of) (.+)", "ask_more") { m -> more(g(m, 1), by = true) },
        r("play (?:the song )?(.+?) by (.+)", "play_song") { m -> Cmd("play_song", g(m, 1), g(m, 2)) },
        r("${MORE}more (.+)", "ask_more") { m -> more(g(m, 1), by = false) },
    )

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

    /** (8.4.34, the owner's) The answer to "which one: Beach House, Radiohead or Imagine Dragons?": an artist's name (or
     *  close to it), "the first one", "the second", "the last one", "the one by …". Index into artists, or null. */
    fun whichOne(said: String, artists: List<String>): Int? {
        val t = clean(said).replace(Regex("^(?:the one by|the one from|the|by|from|it's|it is|i mean|i meant|the version by|the song by) "), "")
            .replace(Regex(" (?:one|version|song|please)$"), "").trim()
        if (artists.isEmpty() || t.isEmpty()) return null
        val ord = listOf("first" to 0, "1st" to 0, "one" to 0, "second" to 1, "2nd" to 1, "two" to 1, "third" to 2, "3rd" to 2,
            "three" to 2, "fourth" to 3, "4th" to 3, "four" to 3, "fifth" to 4, "five" to 4)
        ord.firstOrNull { (w, _) -> t == w || t == "the $w" }?.let { (_, i) -> return i.takeIf { it < artists.size } }
        if (t == "last" || t == "the last" || t == "last one") return artists.size - 1
        fun words(x: String) = SpokenNumbers.digits(x.lowercase()).replace(Regex("[^\\p{L}\\p{N} ]"), " ").split(' ').filter { it.isNotBlank() && it != "the" }
        val w = words(t)
        artists.indexOfFirst { words(it) == w }.takeIf { it >= 0 }?.let { return it }
        artists.indexOfFirst { a -> words(a).isNotEmpty() && words(a).all { it in w } }.takeIf { it >= 0 }?.let { return it }
        return bestName(t, artists)
    }

    /** What was said, as a command; "ask" (a: what was asked for) when it's a request for music the DJ looks for (an
     *  artist, a genre, a decade, a vibe), "unknown" otherwise. */
    fun parse(said: String): Cmd {
        // "Add <song> by <artist> next" (as the DJ's question already takes it)
        val t = clean(said)
        if (t.isEmpty()) return Cmd("unknown")
        // (9.2.4) "add more songs by Owl City next": more of an artist, not a song called "more songs"
        songsBy(t)?.let { return it }
        moreOrLot(t)?.let { return it }
        DjCommandRules.addNext(t)?.let { if (!Regex("\\b(?:to the end|at the end|last|later|to the back)\\b").containsMatchIn(t)) return Cmd("add_next", it.title, it.artist) }
        // (8.4.34) "give me a happy set with the DJ": the DJ named at the end ("stop the DJ" is kept whole)
        val bare = t.replace(Regex(" (?:with|in|on|for|from|through|using) (?:the )?(?:dj|d j|deejay|radon)$| (?:dj|deejay|radon)$"), "").trim()
        rules(t)?.let { return it }
        spokenLot(t).takeIf { it != t }?.let { x -> rules(x)?.let { return it } }   // ("a lotta my favorites")
        spokenHands(t).takeIf { it != t }?.let { x -> rules(x)?.takeIf { it.kind == "undo_hands" }?.let { return it } }
        if (bare != t && bare.isNotEmpty()) rules(bare)?.let { return it }
        // (8.4.34, the owner's: "hey DJ, switch it up to something like focus", "give me a happy set") a set asked for
        // inside other words: in the DJ it's the next set, after the song that's on; anywhere else it's added
        (setWanted(t) ?: setWanted(bare))?.let { return it }
        // (8.4.34, the owner's) a song by name, no artist said: "add Creep", "queue up Ashtray", "add Ashtray to the end"
        Regex("^(?:add|queue|queue up|stick|line up)(?: the song)? (.+?)(?: (?:to|in|on|into) (?:the |my )?queue| next| after this(?: song| one)?| (?:to|at) the (?:end|back)(?: of the queue)?)?$").matchEntire(bare)?.let { m ->
            val a = g(m, 1)
            if (Regex("^$THIS$").matches(a)) return Cmd("again_later")
            if (a.isNotEmpty() && !setLike(a)) return Cmd("add_title", a = a, n = if (Regex(" (?:to|at) the (?:end|back)").containsMatchIn(t)) 1 else 0)
        }
        Regex("^(?:play|put on|give me|i want|i'd like|i wanna hear|i want to hear|let me hear|hear|can i get|can i hear|start|throw on|queue up|spin|bump|blast|play me) (some |a |me |me some |me a )?(.+)$").matchEntire(bare)?.let {
            val a = it.groupValues[2].trim()
            val some = it.groupValues[1].isNotBlank()
            // (8.4.34) a song's name or an artist's (the app looks: a song of that name is played, the DJ asking whose when
            // several artists have one; else songs by that artist, a genre, a vibe), or plainly a request (b empty)
            if (a.isNotEmpty()) return Cmd("ask", a = a, b = if (some || setLike(a)) "" else "title")
        }
        return Cmd("unknown", a = t)
    }

    // (what the listener writes for a number before "songs": "tin songs", "to songs", "for songs")
    private val MISHEARD = mapOf("tin" to 10, "tan" to 10, "then" to 10, "than" to 10, "tent" to 10, "attend" to 10, "at ten" to 10, "a ten" to 10, "ten's" to 10, "10th" to 10,
        "to" to 2, "too" to 2, "tree" to 3, "for" to 4, "fore" to 4, "sex" to 6, "ate" to 8, "nein" to 9)
    private val SONGS = Regex("(?:$ASK_VERB )?(?:(the|my|some|them|those|these|in|their) )?(?:(?:$NUM|(${MISHEARD.keys.joinToString("|")})) ?)?(songs|songs'|song's|song|tracks|track)(?: (?:by|buy|bye|bi)(?: (.+))?)?")

    /** (9.2.6, the owner's: "I said, play 10 songs by Hoax, and I happen to have a song named Songs… it played that
     *  immediately") "Songs", with a number or not, is how many songs of an artist are wanted, never the title of one, however
     *  the listener wrote the number or the "by". Only the number and the "songs" caught: asked by whom ("by_who"). A song that
     *  is called Songs is "the song Songs". null: something else was said. */
    private fun songsBy(t0: String): Cmd? {
        val t = t0.replace(MORE_TAIL, "")
        if (Regex("(?:$ASK_VERB )?the song songs").matches(t)) return Cmd("ask", a = "songs", b = "title")
        val m = SONGS.matchEntire(t) ?: return null
        val n = num(g(m, 2)) ?: MISHEARD[g(m, 3)] ?: 0
        val one = g(m, 4) == "song" || g(m, 4) == "track"
        val who = g(m, 5)
        val verb = Regex("^$ASK_VERB ").containsMatchIn(t)
        if (one && n < 2) return null                                  // "play the song by …", "a song by …": as before
        if (who.isEmpty()) return if (verb || n >= 2) Cmd("by_who", n = if (n >= 2) n.coerceAtMost(MOST) else 0) else null
        if (n >= 2) return lot(who, "lot", n.coerceAtMost(MOST))?.copy(title = "$n songs by $who")
        return if (verb) Cmd("ask", a = "songs by " + name(who)) else null
    }

    /** The answer to "by who?": the artist's name in it. */
    fun whoSaid(heard: String): String = clean(heard).replace(Regex("^(?:(?:it's|its|i said|i mean|i meant|play|songs|music|some|them) )*(?:(?:by|buy|bye|from) )?"), "").trim()

    private fun moreOrLot(t: String): Cmd? {
        val said = t.replace(MORE_TAIL, "")
        val c = rules(spokenLot(said))?.takeIf { it.kind == "ask" && (it.b.startsWith("more") || it.b.startsWith("lot")) } ?: return null
        // (a song may be called what was said: "Tons of Love", "A Lot" by …)
        return if (!c.b.startsWith("lot")) c else c.copy(title = said.replace(Regex("^$MORE_VERB"), "").let { if (c.b == "lot_by") it.substringBefore(" by ") else it })
    }

    /** (9.2.4) What's asked for when it's "a lot of" something ("a lot of Owl City": Owl City), typed or as an answer; or null. */
    fun lotOf(text: String): String? = moreOrLot(clean(text))?.takeIf { it.b.startsWith("lot") }?.a

    private fun rules(t: String): Cmd? {
        for (rule in RULES) {
            val m = rule.re.matchEntire(t) ?: continue
            val c = rule.make(m) ?: continue
            return if (c.kind.startsWith("set:")) Cmd("set", a = c.kind.removePrefix("set:")) else c
        }
        return null
    }

    /** Words that make a request a set rather than one song: "some indie", "songs by", "music", "a set". */
    private fun setLike(x: String) = Regex("^(?:some|a|an|any|more|something|anything|me some)\\b|\\b(?:songs?|music|set|tracks|stuff|vibes?|mix|hits|playlist|radio|genre|kind of|type of|anything|something|by|from the|era|decade|\\d0s)\\b").containsMatchIn(x.trim())

    /** (8.4.34) The ways a set is asked for around its name: "switch it up to …", "change it to …", "make the next set …",
     *  "the next set should be …", "let's do a … set", "… next", "I'm in the mood for …", "how about …". */
    private val SET_WRAP_PATTERNS = listOf(
        "(?:switch|change|turn|flip|shift|move|take|bring|steer|swap)(?: it| things| this| the music| the vibe| the mood| us| the set| the dj| everything| it all)?(?: up| over| around| back)? (?:to|into|towards|for|with) (.+)",
        "(?:make|let) (?:the |my |your )?next (?:set|one|batch|few songs) (?:be )?(.+)",
        "(?:can|could|would|will|should) (?:the |my |your )?next (?:set|one) be (.+)",
        "(?:the |my |your )?next set (?:should be |can be |could be |will be |is |be |to be |has to be |needs to be |gotta be |must be )?(.+)",
        "(?:do|have|go with|try|hear|get|play|queue up|queue|line up|put on|give me|start|throw on|bring|pick) (?:a |an |some |me |me a |me some )?(.+?)(?: set)? (?:next|after this(?: song| one)?|for the next set|as the next set|for my next set|after this set|later|in a bit|when this (?:song|one) ends|once this (?:song |one )?(?:ends|is over|finishes))",
        "(?:i'm in the mood for|in the mood for|i'm feeling|i feel like|feel like|i'm up for|up for|i need|i could use|i'm craving|craving|i'm after|i'm looking for|looking for|i'm into|i want to feel|make me feel|i'm in a|in a) (.+)",
        "(?:how about|what about|maybe|could we do|can we do|can we have|can we get|could we get|could i get|go with|let's hear|we need|time for|it's time for|switch to|change to|go to|move to|on to|onto) (.+)",
        "(?:queue|line|set|cue) up (.+?) set",
        "(?:do|have|try|start|begin|make|build|put together|run) (?:me )?(?:a |an |some |another )(.+?) (?:set|mix|block|run)",
        "(.+?) set (?:next|please|now|after this|for me)",
    )
    private val SET_WRAPS = SET_WRAP_PATTERNS.map { Regex("^$it$") }

    private fun setWanted(t: String): Cmd? {
        for (re in SET_WRAPS) {
            val m = re.matchEntire(t) ?: continue
            setNamed(g(m, 1))?.let { return it }
        }
        return null
    }

    /** What's inside "switch it up to …": a mood, one of the DJ's sets, or anything else as a request. */
    private fun setNamed(said: String): Cmd? {
        var x = said.trim()
        moreOrLot(x)?.takeIf { it.b == "lot" }?.let { return it }
        repeat(4) {
            x = x.replace(Regex("^(?:a |an |some |something |more |a bit more |a little more |kind of |sort of |like |something like |something more |the |some more |a few |few |more of a |that's |that is |songs that are |music that's |stuff that's |songs that make me feel |feeling |mood |vibe |type of |kind of )"), "")
            x = x.replace(Regex("(?: set| sets| songs| song| music| vibes?| mix| one| stuff| kind of thing| type of thing| tracks| mood| please| instead| for a while| for now| next| again| mode| energy| feeling| feels)$"), "")
            x = x.trim()
        }
        if (x.isEmpty() || x in setOf("it", "this", "that", "something", "else", "something else", "up")) return null
        moodOf(x)?.let { return Cmd("set", a = "mood:$it") }
        rules(x)?.let { if (it.kind == "set" || it.kind == "surprise" || it.kind == "dj_start") return it }
        rules("$x set")?.let { if (it.kind == "set") return it }
        return Cmd("ask", a = x)
    }

    /** The ⓘ in the DJ tab: everything you can say, the DJ's own commands apart. */
    val HELP: String get() = buildString {
        // (8.4.34, the owner's: "organize by type of command, what it does, and also show the variance in different
        // ways you can say the command, with spaces in between separate commands") Each command: what it does, then the
        // ways to say it, then a blank line.
        fun head(h: String) { if (isNotEmpty()) append('\n'); append("━━ $h ━━\n\n") }
        fun cmd(what: String, vararg ways: String) {
            append("• ").append(what).append('\n')
            append("   ").append(ways.joinToString("  ·  ") { "\"$it\"" }).append("\n\n")
        }
        fun note(t: String) = append(t).append("\n\n")

        head("HOW IT WORKS")
        note("1. Switch Hands-free on (here in the DJ tab).")
        note("2. Say \"Hey DJ, listen\", anywhere in the app: the DJ, My Music, a playlist, any queue, even with another app in front.")
        note("   OR: pause the music (with your headphones, the car's buttons or the lock screen), then press Next. That's the same as saying \"Hey DJ, listen\", Hands-free on or not. Best when your phone is in your pocket.")
        note("   OR (the phone, playing): press Next, then Previous within 2 seconds, on your headphones or the car's steering wheel. Nothing is skipped: the song you were on comes back where it was, and the DJ listens. Not with the app's own buttons, nor on the PC.")
        note("   OR (the car): tap the microphone button on Android Auto's player screen.")
        note("3. The music pauses and you hear a beep. THEN say what you want. You have 10 seconds to begin; once you've begun, take as long as you need: it waits until you stop talking, then does it straight away. Said nothing in those 10 seconds? It's taken as nothing, and the music plays again.")
        note("4. The DJ always answers, saying what it did (\"Okay, Soju by Hoax comes on next\"), so you know it got it right. With the DJ's voice off, you hear a short two-note sound instead and see the answer on screen.")
        note("Changed your mind, or it misheard you? Say \"cancel\" (or \"never mind\"): nothing is done. In multi-queue, \"cancel\" drops the whole list.")
        note("The DJ answers in the voice chosen here. When the DJ asks YOU something, the music pauses until you answer.")
        note("Every command can be said in many ways: just say it naturally. The ways below are examples, not the only ones.")

        // (8.4.36, the owner's: "because keep listening can be used with any command, it should be at the top of the
        // command list… so people know that they can do multiple commands") These two work differently from the rest.
        head("MORE THAN ONE COMMAND (works with every command below)")
        note("Normally the DJ does one command, answers, and stops listening: to say another, you wake it again. These two are different: they keep the DJ listening, so you can say several things in a row.")
        cmd("KEEP LISTENING: put \"and keep listening\" at the end of ANY command below. The DJ does it and answers, then you hear another beep and it listens again, with no need to say \"Hey DJ, listen\" again. Say \"and keep listening\" each time you want to go on. To end, say \"stop listening\", or just say nothing after the beep. Handy in the car: queue five songs one by one.",
            "play Soju by Hoax and keep listening", "skip, keep listening", "turn it up and continue", "add Drew by Hoax and keep going", "stop listening")
        cmd("MULTI-QUEUE: a quicker way to queue many songs. Say \"multi-queue\", then name the songs, all in one go or a few at a time (a beep after each). It does NOT stop listening until you say \"stop listening\" (or say nothing twice in a row), so take your time. Nothing is added while you're naming them: once you say \"stop listening\", all of them go into the queue together, in the order you said them, after the song that's on. Multi-queue always ADDS them, it never plays them at once, whatever Command behaviors is set to. Only your songs (on the device and in your library); any it can't find, it tells you. Only songs: other commands aren't carried out during multi-queue.",
            "multi-queue", "multi-queue, play Drew by Hoax, play Soju by Hoax, play 5 by Hoax, play I'm in the Band", "Separator by Radiohead, Creep by Radiohead", "stop listening")

        note("No need to say \"Hey DJ, listen\": pause the music and press Next. Or, on the phone, with your headphones' or the car's buttons (not the app's own, nor the PC), press Next and then Previous within 2 seconds, without pausing: the song you were on comes back where it was, and the DJ listens. Just the steering wheel's buttons are enough. In the car, Android Auto's player screen also has a Hey DJ button.")

        head("GOOD TO KNOW")
        note("Outside the DJ, nothing is ever replaced: whatever you ask for is ADDED after the song that's on, and the rest of your queue follows.")
        note("In the DJ, a set you ask for (a new one, a happy one, anything) is the DJ's NEXT set, after the song that's on. It never cuts in. Only \"skip set\" skips one.")
        note("When a set is added outside the DJ, the DJ says how many songs it added, and tells you when the set is over.")
        note("No repeats: every set leaves out the songs played in your last 300.")
        note("Bluetooth headphones (or a car) with a microphone: on the phone, what you say after the beep (and voice search) is heard through their microphone. The wake words are heard by the phone's own microphone, so say them clearly. Android uses a Bluetooth microphone only as a call, so the car switches to a call for those seconds (DJ tab › Hands-free: the phone's mic instead). In a loud car, pause and press Next: the music stops and you're heard easily.")
        note("Everything is heard on this device: nothing is recorded or sent anywhere.")

        head("ONLY IN THE DJ")
        cmd("Skip this set, now (the only command that skips one)", "skip set", "skip this set", "skip the set", "skip to the next set")
        cmd("A new set next (after the song that's on)", "new set", "next set", "give me a new set", "I'm done with this set", "switch it up", "something else", "shake things up")
        cmd("A set of your choice next", "switch it up to something like focus", "give me a happy set", "make the next set chill", "I'm in the mood for something sad")
        cmd("What set this is", "what set is this?", "what kind of set is this?", "what are we listening to?")
        cmd("The DJ stops talking", "be quiet", "skip the talk", "hush", "no more talking")
        cmd("Stop the DJ (the song keeps playing)", "stop the DJ", "turn off the DJ", "exit DJ mode", "I'm done with the DJ")

        head("THE DJ, FROM ANYWHERE")
        cmd("Start the DJ (after the song that's on)", "start the DJ", "take over", "be my DJ", "switch to the DJ")

        head("PLAYING")
        cmd("Pause", "pause", "stop", "hold up", "give me a second")
        cmd("Play", "play", "resume", "keep going", "carry on")
        cmd("Skip this song", "skip", "next song", "change the song", "not feeling this one")
        cmd("Skip several songs", "skip two songs", "skip 3 songs")
        cmd("Take the next song out", "skip the next song", "don't play the next song")
        cmd("Undo the hands-free queue (every song you asked for hands-free that hasn't played yet is taken out, and your own queue, or the DJ's set, goes on; the song that's on finishes)",
            "undo hands-free queue", "clear the hands-free songs", "take out the hands-free songs", "remove everything I asked for", "go back to my normal queue")
        cmd("The song before", "go back", "previous song", "back one", "the song before")
        cmd("This song from the start", "restart", "start over", "from the top", "run it back")
        cmd("Jump ahead or back", "skip ahead 30 seconds", "fast forward 15 seconds", "go back 10 seconds", "rewind 20 seconds")

        head("VOLUME AND SLEEP")
        cmd("Louder", "louder", "turn it up", "a little louder", "I can't hear it")
        cmd("Quieter", "quieter", "turn it down", "too loud", "tone it down")
        cmd("A set volume", "volume 50", "set the volume to 30", "turn it up to 80")
        cmd("Mute and unmute", "mute", "silence", "unmute", "sound on")
        cmd("Sleep timer", "stop in 30 minutes", "sleep timer for an hour", "pause the music in 20 minutes")
        cmd("No sleep timer", "cancel the sleep timer", "sleep timer off")

        head("SHUFFLE AND REPEAT")
        cmd("Shuffle again (what's still to come, with the songs already played put back in)", "reshuffle", "shuffle again", "mix it up")
        cmd("Shuffle on or off", "shuffle on", "shuffle", "turn shuffle off", "stop shuffling")
        cmd("Repeat everything", "set repeat", "repeat all", "loop the queue")
        cmd("Repeat this song", "repeat this song", "repeat one", "put this on repeat", "loop this")
        cmd("No repeat", "turn repeat off", "stop repeating", "no repeat")

        head("SONGS")
        cmd("Play a song (right after the song that's on, never cutting it off)", "play <song> by <artist>", "play <song>")
        cmd("A song after this one", "add <song> by <artist> next", "add <song>", "queue up <song>")
        cmd("A song at the end of the queue", "add <song> by <artist> to the end", "add <song> to the end of the queue")
        note("With just a song's name: if several artists have one, the DJ names them (\"Radiohead, Kings of Leon or Stone Temple Pilots?\") and you say which: the artist, \"the first one\", \"the second one\" or \"the last one\".")

        head("ALBUMS, ARTISTS, PLAYLISTS")
        cmd("An album", "play the album <album> by <artist>", "play the album <album>", "put on the <album> album")
        note("With just an album's name: if several artists have an album by that name, the DJ names them and you say which, as for songs.")
        cmd("The rest of this song's album", "play this album", "play the whole album")
        cmd("An artist", "play <artist>", "play more <artist>", "play songs by <artist>", "more songs by <artist>", "play another song by <artist>")
        cmd("A lot of an artist ($LOT songs)", "play a lot of <artist>", "play a ton of <artist>", "play a bunch of <artist>", "play lots of <artist>", "play plenty of <artist>", "play a lot more <artist>", "play many songs by <artist>", "play as much <artist> as you can", "play an <artist> marathon", "keep playing <artist>")
        cmd("A number of songs by an artist, or all of them", "play ten songs by <artist>", "play 20 songs by <artist>", "five more <artist> songs", "play every song by <artist>", "play all songs by <artist>")
        cmd("More by this song's artist", "more from this artist", "play more by them")
        cmd("Songs like this one", "song radio", "songs like this", "similar songs")
        cmd("A playlist of yours", "play my <name> playlist", "shuffle my <name> playlist")
        cmd("Your favorites or Listen later", "play my favorites", "play my liked songs", "play my listen later")
        cmd("This song again at the end", "play this again later", "add this to the end")
        cmd("Anything the DJ picks", "surprise me", "you choose", "up to you")

        head("SETS")
        cmd("A mood (Happy, Sad, Bittersweet, Romantic, Friendship, Dreamy, Focus, Calm, Groovy, Energetic)", "give me a focus set", "play something happy", "something to work out to", "something to relax to", "I'm feeling groovy")
        cmd("Exactly your top 5, 10 or 15 by an artist (all-time plays, even if you heard them lately)", "play my top 5 from <artist>", "play my top 10 from <artist>", "my top 15 <artist> songs")
        cmd("Your most played by an artist (most played first, the ones heard lately wait their turn)", "my most played songs by <artist>", "my top <artist> songs")
        cmd("Your most replayed by an artist (always the top ones, even if you heard them lately)", "my most replayed songs by <artist>", "the <artist> songs I put on repeat")
        cmd("What you've been into lately", "a set based on what I've been listening to recently", "my recent favorites", "on repeat")
        cmd("Your most played and replayed", "my most played songs", "can't let go", "this month's obsessions", "old obsessions")
        cmd("The songs you search for or ask for most", "my most requested songs", "the songs I always ask for")
        cmd("Back in time", "throwbacks", "rediscover", "a year ago today", "my mood a year ago")
        cmd("Something new", "something new", "discover new artists", "deep cuts", "artist spotlight")
        cmd("More sets", "songs I never skip", "one-hit wonders", "second chances", "unreleased", "streaks")
        cmd("Sets that follow the music", "night drive", "tempo matched", "more of this mood", "the opposite", "build it up", "wind it down", "this time of day")
        cmd("Anything else: an artist, a genre, a decade, a vibe", "play the 80s", "some indie", "songs about summer")

        head("THIS SONG")
        cmd("Favorite", "like this song", "love it", "this slaps", "add this to my favorites")
        cmd("Not a favorite any more", "unfavorite this", "remove this from my favorites")
        cmd("Save for later", "save this for later", "listen to this later")
        cmd("Into your library, or downloaded", "add this to my library", "keep this one", "download this")
        cmd("Follow the artist", "follow this artist", "follow <artist>")
        cmd("Into a playlist (the DJ asks which, if you don't say)", "add this to a playlist", "add this to my <name> playlist")
        cmd("More or less like it", "more like this", "less like this")
        cmd("Never again (skipped, and left out from now on)", "never play this again", "I hate this song", "get rid of this song")

        head("MOODS AND CORRECTIONS")
        cmd("The mood is right or wrong", "the mood is right", "wrong mood")
        cmd("Not this mood", "this isn't a happy song", "not sad")
        cmd("A correction queue", "queue a mood edit", "queue a lyrics edit", "I want the clean version", "queue an explicit change", "queue a cut", "queue a colour correction")
        cmd("Soundtracks", "mark this as a soundtrack", "this isn't a soundtrack")

        head("ASKING")
        cmd("This song", "what's playing?", "what's this?", "who's the artist?")
        cmd("What's next", "what's next?", "what comes next?")
        cmd("About the song", "what's this song about?", "what mood is this?", "what album is this?", "when did this come out?", "what's the tempo?")
        cmd("Time and plays", "how much time is left?", "how many songs are left?", "how many times have I played this?")

        head("NEVER BY VOICE")
        note("Deleting anything, and what needs the screen (the tagger, the EQ, sharing). The DJ says so when it couldn't find something or didn't catch you.")
    }

    // ---- (8.4.54, the owner's) every command and every way to say it ----

    /** One command in the full list: its section, what it does, the patterns it is (by label), and the names of their
     *  open places ("song", "artist"). */
    private class Entry(val section: String, val title: String, val labels: List<String>, val caps: List<String> = emptyList())

    /** The full list's sections and commands, in the order the ⓘ lists them. Every pattern's label is here (a test checks:
     *  a new command can't be left out of the list). */
    private val ENTRIES: List<Entry> = listOf(
        Entry("ONLY IN THE DJ", "Skip this set, now (the only command that skips one)", listOf("skip_set")),
        Entry("ONLY IN THE DJ", "A new set next (after the song that's on)", listOf("switch")),
        Entry("ONLY IN THE DJ", "What set this is", listOf("what_set")),
        Entry("ONLY IN THE DJ", "The DJ stops talking", listOf("quiet")),
        Entry("ONLY IN THE DJ", "Stop the DJ (the song keeps playing)", listOf("dj_stop")),
        Entry("THE DJ, FROM ANYWHERE", "Start the DJ (after the song that's on)", listOf("dj_start")),
        Entry("PLAYING", "Pause", listOf("pause")),
        Entry("PLAYING", "Play", listOf("play")),
        Entry("PLAYING", "Skip this song", listOf("next")),
        Entry("PLAYING", "Skip several songs (2 to 20)", listOf("skip_n")),
        Entry("PLAYING", "Take the next song out", listOf("remove_next")),
        Entry("PLAYING", "Undo the hands-free queue (the songs you asked for that haven't played yet go, your own queue or the DJ's set goes on; the song that's on finishes)", listOf("undo_hands")),
        Entry("PLAYING", "The song before", listOf("prev")),
        Entry("PLAYING", "This song from the start", listOf("restart")),
        Entry("PLAYING", "Jump ahead", listOf("seek_ahead")),
        Entry("PLAYING", "Jump back", listOf("seek_back")),
        Entry("VOLUME AND SLEEP", "Louder", listOf("volume_up")),
        Entry("VOLUME AND SLEEP", "Quieter", listOf("volume_down")),
        Entry("VOLUME AND SLEEP", "A set volume (0 to 100)", listOf("volume")),
        Entry("VOLUME AND SLEEP", "Mute", listOf("mute")),
        Entry("VOLUME AND SLEEP", "Unmute", listOf("unmute")),
        Entry("VOLUME AND SLEEP", "Sleep timer (minutes or hours)", listOf("sleep")),
        Entry("VOLUME AND SLEEP", "No sleep timer", listOf("sleep_off")),
        Entry("SHUFFLE AND REPEAT", "Shuffle again (what's still to come, with the songs already played put back in)", listOf("reshuffle")),
        Entry("SHUFFLE AND REPEAT", "Shuffle on", listOf("shuffle_on")),
        Entry("SHUFFLE AND REPEAT", "Shuffle off", listOf("shuffle_off")),
        Entry("SHUFFLE AND REPEAT", "Repeat everything", listOf("repeat_all")),
        Entry("SHUFFLE AND REPEAT", "Repeat this song", listOf("repeat_one")),
        Entry("SHUFFLE AND REPEAT", "No repeat", listOf("repeat_off")),
        Entry("SONGS", "Play a song (right after the song that's on, never cutting it off)", listOf("play_song"), listOf("song", "artist")),
        Entry("SONGS", "A song at the end of the queue", listOf("add_end"), listOf("song", "artist")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "An album", listOf("album"), listOf("album", "artist", "album", "artist", "album", "artist", "album", "artist")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "The rest of this song's album", listOf("this_album")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "Songs by an artist", listOf("ask_by"), listOf("artist")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "A lot of an artist: $LOT songs (or of a genre, a mood, a vibe)", listOf("ask_lot"), List(4) { "artist" }),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "A number of songs by an artist, or all of them", listOf("ask_n"), listOf("artist")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "More of an artist (or of a genre, a mood, a vibe)", listOf("ask_more"), listOf("artist")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "More by this song's artist", listOf("this_artist")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "Songs like this one (a song radio)", listOf("radio")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "A playlist of yours (\"shuffle\" shuffles it)", listOf("playlist"), listOf("name", "name")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "Your favorites", listOf("favorites")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "Your Listen later", listOf("play_later")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "This song again at the end", listOf("again_later")),
        Entry("ALBUMS, ARTISTS, PLAYLISTS", "Anything the DJ picks", listOf("surprise")),
        Entry("SETS", "Exactly your top 5, 10 or 15 (any number up to 50) by an artist, all-time plays", listOf("topby"), listOf("artist", "artist", "artist")),
        Entry("SETS", "Your most played by an artist (most played first, the ones heard lately wait their turn)", listOf("mostplayedby"), listOf("artist", "artist", "artist", "artist", "artist")),
        Entry("SETS", "Your most replayed by an artist", listOf("loopsby"), listOf("artist", "artist", "artist")),
        Entry("SETS", "Most played: your most played songs of all", listOf("set:mostplayed")),
        Entry("SETS", "On repeat: what you've been into lately", listOf("set:repeat")),
        Entry("SETS", "This month's obsessions: your repeat songs this month", listOf("set:loopsmonth")),
        Entry("SETS", "Can't let go: your most replayed songs", listOf("set:loops")),
        Entry("SETS", "Old obsessions: what you used to have on repeat", listOf("set:loopsthen")),
        Entry("SETS", "Most requested: the songs you search for or ask for most", listOf("set:voiceasked")),
        Entry("SETS", "Throwback: old favorites", listOf("set:throwback")),
        Entry("SETS", "Rediscover: songs you haven't heard in a while", listOf("set:rediscover")),
        Entry("SETS", "Your mood a year ago", listOf("set:moodyearago")),
        Entry("SETS", "A year ago today", listOf("set:yearago")),
        Entry("SETS", "Discover: new artists for you", listOf("set:discover")),
        Entry("SETS", "Fresh: new music for you", listOf("set:fresh")),
        Entry("SETS", "Deep cuts: songs you rarely play", listOf("set:deep")),
        Entry("SETS", "Artist spotlight", listOf("set:spotlight")),
        Entry("SETS", "Never skipped: songs you never skip", listOf("set:neverskip")),
        Entry("SETS", "One-hit wonders", listOf("set:onehit")),
        Entry("SETS", "Second chances: songs to give another go", listOf("set:second")),
        Entry("SETS", "Unreleased", listOf("set:unreleased")),
        Entry("SETS", "Streaks", listOf("set:streak")),
        Entry("SETS", "Night drive", listOf("set:nightdrive")),
        Entry("SETS", "Tempo matched: songs at this tempo", listOf("set:tempo")),
        Entry("SETS", "Same mood: more of this mood", listOf("set:samemood")),
        Entry("SETS", "The opposite", listOf("set:opposite")),
        Entry("SETS", "A mood journey: build it up or wind it down", listOf("set:journey")),
        Entry("SETS", "This time of day", listOf("set:hour")),
        Entry("THIS SONG", "Favorite", listOf("like")),
        Entry("THIS SONG", "Not a favorite any more", listOf("unlike")),
        Entry("THIS SONG", "Save for later", listOf("later")),
        Entry("THIS SONG", "Into your library", listOf("library")),
        Entry("THIS SONG", "Download it", listOf("download")),
        Entry("THIS SONG", "Follow the artist", listOf("follow"), listOf("artist")),
        Entry("THIS SONG", "Into a playlist (the DJ asks which, if you don't say)", listOf("to_playlist"), listOf("name", "name")),
        Entry("THIS SONG", "More like it", listOf("more_like")),
        Entry("THIS SONG", "Less like it", listOf("less_like")),
        Entry("THIS SONG", "Never again (skipped, and left out from now on)", listOf("never")),
        Entry("MOODS AND CORRECTIONS", "The mood is right", listOf("mood_right")),
        Entry("MOODS AND CORRECTIONS", "The mood is wrong", listOf("mood_wrong")),
        Entry("MOODS AND CORRECTIONS", "Not this mood (any mood, or a word for it)", listOf("not_mood"), listOf("mood", "mood")),
        Entry("MOODS AND CORRECTIONS", "Queue a mood edit", listOf("queue_mood")),
        Entry("MOODS AND CORRECTIONS", "Queue a lyrics edit", listOf("queue_lyrics")),
        Entry("MOODS AND CORRECTIONS", "Queue a clean or explicit change", listOf("queue_clean")),
        Entry("MOODS AND CORRECTIONS", "Queue a cut (or a hidden track to separate)", listOf("queue_cut")),
        Entry("MOODS AND CORRECTIONS", "Queue a colour correction", listOf("queue_colour")),
        Entry("MOODS AND CORRECTIONS", "It's a soundtrack", listOf("soundtrack")),
        Entry("MOODS AND CORRECTIONS", "It isn't a soundtrack", listOf("not_soundtrack")),
        Entry("ASKING", "What's playing", listOf("what_playing")),
        Entry("ASKING", "What's next", listOf("whats_next")),
        Entry("ASKING", "What the song is about", listOf("about")),
        Entry("ASKING", "What mood it is", listOf("what_mood"), listOf("mood")),
        Entry("ASKING", "What album it's from", listOf("what_album")),
        Entry("ASKING", "What year it's from", listOf("what_year")),
        Entry("ASKING", "Its tempo", listOf("what_tempo")),
        Entry("ASKING", "Time left in the song", listOf("time_left")),
        Entry("ASKING", "Songs left in the queue", listOf("queue_left")),
        Entry("ASKING", "How many times you've played it", listOf("play_count")),
    )

    /** Labels written out by hand in the full list (the mood set: its words are listed mood by mood instead). */
    private val BY_HAND = setOf("moodset")

    /** (tests) Every pattern's label that the full list leaves out: none, or a command would be missing. */
    internal fun unlisted(): List<String> {
        val listed = ENTRIES.flatMap { it.labels }.toSet() + BY_HAND
        return RULES.map { it.label }.distinct().filter { it !in listed }
    }

    private val MARKS: Map<String, String> get() = mapOf(LOTS to "<a lot>", ASK_VERB to "<play>", THINGS to "<songs>", UNDO_VERB to "<undo>", HANDS_QUEUE to "<hands-free queue>", NUM to "<number>", THIS to "<this song>", MY to "[my / the] ")

    /** (tests) The ways a label's patterns are said, as the full list shows them. */
    internal fun waysOf(label: String): List<String> {
        val e = ENTRIES.firstOrNull { label in it.labels }
        return RULES.filter { it.label == label }.flatMap { RegexWords.ways(it.pattern, e?.caps ?: emptyList(), MARKS) }.distinct()
    }

    /** (8.4.54, the owner's) The "All commands" ⓘ in the DJ tab: every command and every way to say it, word for word,
     *  organized as the Hands-free ⓘ is. Made from the patterns themselves. */
    val ALL_HELP: String get() = buildString {
        fun head(h: String) { if (isNotEmpty()) append('\n'); append("━━ $h ━━\n\n") }
        fun note(t: String) = append(t).append("\n\n")
        fun cmd(what: String, ways: List<String>) {
            append("• ").append(what).append('\n')
            for (w in ways) append("   \"").append(w).append("\"\n")
            append('\n')
        }
        fun say(what: String, vararg ways: String) = cmd(what, ways.map { RegexWords.tidy(it) })

        head("HOW TO READ THIS LIST")
        note("Every command, and every way the DJ understands it, word for word. (The Hands-free ⓘ has the short version, and how to wake the DJ.)")
        note("[words in square brackets]: say them or leave them out.")
        note("(one / or another): say one of them.")
        note("<song>, <artist>, <album>, <name>, <mood>: say the real one. <number>: in figures or in words (one, two, ten, fifteen, forty five, a hundred, \"an hour\", \"half an hour\"…).")
        note("<this song> means any of: " + RegexWords.ways(THIS.removePrefix("(?:").removeSuffix(")")).joinToString(" · ") { "\"$it\"" } + ".")
        for ((word, p) in listOf("<play>" to ASK_VERB, "<a lot>" to LOTS, "<songs>" to THINGS, "<undo>" to UNDO_VERB, "<hands-free queue>" to HANDS_QUEUE))
            note("$word means any of: " + (if (p == ASK_VERB) RegexWords.ways(p.removePrefix("(?:").removeSuffix(")(?: me| us)?")) else RegexWords.ways(p.removePrefix("(?:").removeSuffix(")")))
                .joinToString(" · ") { "\"$it\"" } + (if (p == ASK_VERB) ", with \"me\" or \"us\" after it or not." else "."))
        note("A letter in round brackets, \"second(s)\": with it or without it.")
        note("AROUND ANY COMMAND, you can also say:\n" +
            "• at the start: " + RegexWords.ways(FILL_START.removePrefix("(?:").removeSuffix(")")).joinToString(" · ") { "\"$it\"" } + "\n" +
            "• at the start: \"" + RegexWords.ways(ASK_START).joinToString("\" · \"") + "\" · " +
            RegexWords.ways(WANT_START.removePrefix("(?:").removeSuffix(")")).joinToString(" · ") { "\"$it\"" } + "\n" +
            "• at the end: " + RegexWords.ways(FILL_END.removePrefix("(?:").removeSuffix(")")).joinToString(" · ") { "\"$it\"" } + "\n" +
            "• at the end: \"with the DJ\", \"in the DJ\", \"on the DJ\", \"for the DJ\", \"from the DJ\", \"through the DJ\", \"using the DJ\", or just \"DJ\"\n" +
            "So \"can you please skip this song for me\" is \"skip this song\".")

        head("WAKING THE DJ, AND MORE THAN ONE COMMAND")
        say("Wake the DJ (Hands-free on)", "hey DJ, listen")
        say("Cancel (nothing is done; in multi-queue the whole list is dropped)",
            "cancel", "cancel that", "cancel it", "cancel this", "cancel the list", "cancel everything", "cancel multi-queue",
            "never mind", "nevermind", "forget it", "forget that", "forget about it", "scratch that", "nothing", "no thanks")
        say("Keep listening: at the end of ANY command",
            "<command> [and / then] (keep / continue / carry on / go on / stay) (listening / going) [please]",
            "<command> and continue", "<command> and keep going")
        say("Multi-queue: name many songs, all added together at the end",
            "[start / do / let's do / let me / go / begin / into] [a] multi-queue [mode]", "multiple queue")
        say("Stop listening (in multi-queue: the songs named are added)",
            "[okay / ok / alright / and / now] (stop listening / stop the listening / that's it / that is it / that's all / that is all / I'm done / I am done / done listening / finish / finished / end the multi-queue / end the list / stop multi-queue / queue them / queue them all / that's everything) [now / please / for now]")

        var section = ""
        for (e in ENTRIES) {
            if (e.section != section) {
                section = e.section
                head(section)
                if (section == "SETS") {
                    // The moods: every word for each of them, and the ways around a mood
                    say("A mood set: say the mood, or a word for it, in any of the ways below",
                        "[give me / play / put on / I want / I need / I'd like / can I get / start] [a / an / some / me / me a / me some] [something / songs / music] [to / that's / that are] <mood> [mood] [set / songs / music / vibes / tracks / stuff / mix / playlist]",
                        "something to work out to", "something to relax to", "something to chill to", "something to focus to", "something to party to", "something to dance to")
                    for ((mood, ws) in MOOD_WORDS) append("   ").append(mood).append(": ").append(ws.joinToString(" · ") { "\"$it\"" }).append('\n')
                    append('\n')
                }
            }
            cmd(e.title, e.labels.flatMap { waysOf(it) }.distinct())
            if (e.labels == listOf("play_song")) {
                say("A song by its name alone, or anything else to play (an artist, a genre, a decade, a vibe)",
                    "(play / put on / give me / I want / I'd like / I wanna hear / I want to hear / let me hear / hear / can I get / can I hear / start / throw on / queue up / spin / bump / blast / play me) [some / a / me / me some / me a] <anything>")
                say("A song after this one",
                    "(add / queue / queue up / stick / line up) [the song] <song> [to the queue / in the queue / on the queue / into the queue / next / after this / after this song / after this one]",
                    "[can you / could you / would you / will you] [please] (add / put / queue / queue up / play) [the song] <song> by <artist> (next / up next / next up / to play next / in the queue / to the queue / on my queue / into the queue) [for me / please]")
                say("A song at the end, by its name alone", "(add / queue / queue up / stick / line up) [the song] <song> (to the end / at the end / to the back / at the back) [of the queue]")
            }
        }

        head("ANY SET, ASKED FOR IN OTHER WORDS")
        note("<set> is any mood or any set above (\"focus\", \"deep cuts\", \"night drive\", \"my most requested songs\"…). In the DJ it's the next set; anywhere else it's added after the song that's on.")
        for (w in SET_WRAPS_SAID) append("   \"").append(w).append("\"\n")
        append('\n')

        head("WHEN THE DJ ASKS YOU SOMETHING")
        note("After its beep: yes or no, \"add <song> by <artist> next\" (as above), or anything else, which is taken as the next set.")

        head("NEVER BY VOICE")
        note("Deleting anything, and what needs the screen (the tagger, the EQ, sharing). The DJ says so when it couldn't find something or didn't catch you.")
    }

    /** The ways a set is asked for around its name, as said. */
    private val SET_WRAPS_SAID: List<String> get() = SET_WRAP_PATTERNS.flatMap { RegexWords.ways(it, listOf("set")) }.distinct()
}
