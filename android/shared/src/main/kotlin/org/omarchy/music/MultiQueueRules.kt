package org.omarchy.music

/** (8.4.36, the owner's) Saying more than one thing hands-free.
 *  - "…and keep listening" after any command: it's done, then a beep, and the DJ listens again ("so while I'm driving,
 *    say there were 5 songs I really wanted to listen to, I could queue all 5 of them one by one").
 *  - "Multi-queue": the DJ keeps listening, beep after beep, gathering the songs you name ("play Drew by Hoax, play
 *    Soju by Hoax…"), until you say "stop listening"; then they're all added to the queue, in order. Always added,
 *    whatever Command behaviors says, never played at once. */
object MultiQueueRules {
    private val KEEP = Regex("[ ,.]*(?:\\b(?:and|then|&)\\s+)?(?:keep|continue|carry on|go on|stay)\\s+(?:listening|going)\\s*(?:please)?[.!?]*$|[ ,.]*\\band\\s+continue[.!?]*$|[ ,.]*\\band\\s+keep\\s+going[.!?]*$", RegexOption.IGNORE_CASE)

    /** (what to do, keep listening after it): "play Soju by Hoax and keep listening" is ("play Soju by Hoax", true). */
    fun keepListening(said: String): Pair<String, Boolean> {
        val m = KEEP.find(said) ?: return said to false
        return said.substring(0, m.range.first).trim() to true
    }

    private val START = Regex("^(?:(?:hey|hi|okay|ok) )?(?:(?:dj|d j|deejay|radon|raydon)\\b[ ,.]*)?(?:listen\\b[ ,.]*)?(?:start |do |let's do |let me |go |begin |into )?(?:a )?(?:multi|multiple|multy|molty|mult)[ -]?(?:queue|q|cue|queuing|queueing|cueing|here|kew|cute)\\b(?: mode)?[ ,.:]*", RegexOption.IGNORE_CASE)

    /** Whether multi-queue was asked for; with the rest said after it ("multi-queue, play Drew by Hoax…": "play Drew by
     *  Hoax…"), or null. */
    fun start(said: String): String? = START.find(said.trim())?.let { said.trim().substring(it.range.last + 1).trim() }

    private val STOP = Regex("(?:^|[ ,.]+)(?:(?:okay|ok|alright|and|now)\\s+)?(?:stop listening|stop the listening|that'?s it|that is it|that'?s all|that is all|i'?m done|i am done|done listening|finish(?:ed)?|end (?:the )?(?:multi[ -]?queue|list)|stop multi[ -]?queue|queue them(?: all)?|that'?s everything)(?: (?:now|please|for now))?[ .!?]*$", RegexOption.IGNORE_CASE)

    /** (what was said before it, stop listening): "play 5 by Hoax, stop listening" is ("play 5 by Hoax", true). */
    fun stop(said: String): Pair<String, Boolean> {
        val t = said.trim()
        if (t.equals("done", true) || t.equals("stop", true)) return "" to true
        val m = STOP.find(t) ?: return t to false
        return t.substring(0, m.range.first).trim() to true
    }

    private val CANCEL = Regex("^(?:(?:hey|hi|okay|ok) )?(?:(?:dj|d j|deejay|radon)\\b[ ,.]*)?(?:listen\\b[ ,.]*)?(?:(?:no|oh|um|uh|wait|sorry|actually)[ ,.]+)*(?:cancel(?: that| it| this| the list| everything| multi[ -]?queue)?|never ?mind|forget (?:it|that|about it)|scratch that|nothing|no thanks)(?: please)?[ .!?]*$", RegexOption.IGNORE_CASE)

    /** (8.4.36, the owner's: "I also want a cancel command") "cancel", "never mind": nothing done (in multi-queue, the
     *  list dropped). */
    fun cancel(said: String): Boolean = CANCEL.matches(said.trim())

    /** A song asked for: its title and (if said) its artist. */
    data class Ask(val title: String, val artist: String)

    private val SPLIT = Regex("(?:[,;.]\\s*|\\s+)(?:(?:and|then|and then|also|plus)\\s+)?(?=(?:play|add|put on)\\b)", RegexOption.IGNORE_CASE)
    private val LEAD = Regex("^(?:(?:and|then|and then|also|plus|next|after that)\\s+)?(?:play|add|queue|put on)?\\s*(?:me\\s+)?(?:the song\\s+)?", RegexOption.IGNORE_CASE)
    private val TAIL = Regex("\\s*(?:to (?:the|my) queue|next|to the end|please|too|as well)\\s*$", RegexOption.IGNORE_CASE)

    /** The songs named in what was said, in order: "play Drew by Hoax play Soju by Hoax, 5 by Hoax and I'm in the Band"
     *  is Drew / Hoax, Soju / Hoax, 5 / Hoax, I'm in the Band. Split at each "play" (or "add", "queue"), and at commas. */
    fun songs(said: String): List<Ask> {
        val parts = SPLIT.split(said.trim()).flatMap { it.split(Regex("\\s*[,;]\\s*")) }
        return parts.mapNotNull { p ->
            var s = LEAD.replace(p.trim().trimEnd('.', '!', '?'), "").trim()
            s = TAIL.replace(s, "").trim()
            if (s.isBlank()) return@mapNotNull null
            val by = Regex("^(.+?)\\s+(?:by|from)\\s+(.+)$", RegexOption.IGNORE_CASE).find(s)
            if (by != null) Ask(by.groupValues[1].trim(), by.groupValues[2].trim()) else Ask(s, "")
        }
    }
}
