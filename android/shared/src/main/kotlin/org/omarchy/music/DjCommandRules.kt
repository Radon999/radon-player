package org.omarchy.music

/** (8.4.32, the owner's) What you can say back to the DJ after its beep, besides yes and no: "add <song> by <artist>
 *  next" puts that one song next in the queue (the DJ then asks "Anything else?"), and anything else is asked for as
 *  the next set. Made for driving: no screen needed. */
object DjCommandRules {
    data class AddNext(val title: String, val artist: String)

    private val LEAD = Regex("^(?:(?:hey )?(?:dj )?)?(?:(?:can|could|would|will) you (?:please )?|please )?(?:add|put|queue(?: up)?|play)\\s+(?:the song\\s+|song\\s+)?", RegexOption.IGNORE_CASE)
    private val TAIL = Regex("(?:\\s+(?:up next|next up|next|to play next|(?:in|to|on|into) (?:the |my )?queue|for me|please))+\\s*$", RegexOption.IGNORE_CASE)

    /** "Can you add Ashtray by Hippo Campus next?": the song and its artist; null when it isn't that (it must say
     *  next or queue, and the artist after "by"). */
    fun addNext(text: String): AddNext? {
        val t = text.trim().trimEnd('.', '!', '?', ',').trim()
        if (!Regex("\\b(?:next|queue)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t)) return null
        val lead = LEAD.find(t) ?: return null
        var rest = t.substring(lead.range.last + 1)
        rest = TAIL.replace(rest, "").trim().trimEnd(',', '.').trim()
        val by = Regex("\\s+by\\s+", RegexOption.IGNORE_CASE).findAll(rest).lastOrNull() ?: return null
        val title = rest.substring(0, by.range.first).trim().trim('"', '“', '”')
        val artist = rest.substring(by.range.last + 1).trim().trim('"', '“', '”')
        if (title.isEmpty() || artist.isEmpty()) return null
        return AddNext(title, artist)
    }

    /** How often the DJ asks what you'd like next: every set, every 2 or every 3. */
    const val EVERY_KEY = "dj_ask_every"
    /** (8.4.35, the owner's) DJ tab › Command behavior: what you ask for by voice (a song, an album, a set…) is put
     *  next in the queue ("next", as at first) or played now ("now"), the queue you were in going on after it either way. */
    const val BEHAVIOR_KEY = "command_behavior"
    val BEHAVIORS = listOf("next", "now")
    fun behaviorName(b: String) = if (b == "now") "Play now" else "Add next in the queue"
    val EVERY = listOf(1, 2, 3)
    fun everyName(n: Int) = if (n <= 1) "Every set" else "Every $n sets"

    /** The ⓘ: everything you can say after the beep. */
    const val HELP = "After the DJ asks you something, it beeps: then just talk (you have about 8 seconds). You can say:\n\n" +
        "• Add a song next: \"Add Ashtray by Hippo Campus next\" (or \"Can you add … by … next?\", \"Play … by … next\", " +
        "\"Put … by … in the queue\"). Say the song's name, then \"by\" and its artist. It plays straight after the song " +
        "that's on, your own copy if you have it, else from Tidal or YouTube Music; the DJ's set goes on after it. Then " +
        "the DJ asks \"Anything else?\" with another beep, so you can add another song or ask for a set too (the song " +
        "you added still plays first).\n\n" +
        "• Ask for the next set: an artist, a genre, a mood, a decade or a vibe: \"Something happy\", \"Daft Punk\", " +
        "\"The 80s\", \"Something chill\". That becomes the next set, after the song that's on.\n\n" +
        "• Yes: when the DJ offered something (\"Want something happy?\"), that's what comes. After \"Anything you'd " +
        "like next?\", a plain yes makes the DJ ask what, with another beep.\n\n" +
        "• No (or \"keep going\", \"I'm good\"), or nothing at all: the DJ carries on as planned.\n\n" +
        "When it asks: as a set's last song begins (every set, every 2 or every 3: your choice here), and when three " +
        "songs running share a mood like Sad, Calm or Energetic (at most every half hour). Answer by voice must be on; " +
        "on the phone the app needs the Microphone permission (Settings › Permissions)."

    private val ASK_LEAD = Regex("^(?:(?:by|from|an|another|any|only|just|lots|lot|little|bit|few|more|other|else) )+", RegexOption.IGNORE_CASE)
    /** (9.2.4) What was asked for without the words in front that aren't its name: "from Owl City" and "another Owl City"
     *  are Owl City. Looked for as said first (an artist can be called "Another Sunny Day"), then like this. */
    fun askedName(words: String): String = words.replace(ASK_LEAD, "").trim().ifEmpty { words }
}
