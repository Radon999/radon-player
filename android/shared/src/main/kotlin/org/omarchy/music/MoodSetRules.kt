package org.omarchy.music

import kotlin.math.abs

/** (8.4, the owner's) The DJ's mood rules that need nothing but the songs: journeys from one mood to another, what you
 *  say you feel, the opposite of a mood, night drives, matching tempos, the moods for the time of day, reading the
 *  room from skips and an answer said back to the DJ. Dj.kt makes the sets with them. */
object MoodSetRules {
    /** A journey: songs from one mood moving to another ("lift me up": Sad to Happy). The same mood twice: a plain
     *  mood set. name: as the DJ says it. */
    data class Journey(val from: String, val to: String, val name: String)

    /** The journeys the Mood journey set takes turns with. */
    val JOURNEYS = listOf(
        Journey("Calm", "Energetic", "from calm to lively"),
        Journey("Sad", "Happy", "a lift, from sad to happy"),
        Journey("Energetic", "Calm", "a wind-down, from lively to calm"),
        Journey("Dreamy", "Focus", "from dreamy to fired up"),
        Journey("Bittersweet", "Happy", "from bittersweet to happy"),
        Journey("Sad", "Calm", "from sad to at peace"),
        Journey("Calm", "Groovy", "from calm to a groove"),
    )

    /** What you might say you feel, and where the DJ takes it. The first that matches wins, so the longer ones come
     *  first ("sad but don't want to wallow" before "sad"). */
    private val FEELINGS: List<Pair<Regex, Journey>> = listOf(
        "(?:sad|down|low|blue).{0,30}(?:don'?t|do not|not) want to (?:wallow|stay|be sad)|cheer me up|lift me up|pick me up" to
            Journey("Sad", "Happy", "a lift, from sad to happy"),
        "let me (?:be sad|wallow)|want to (?:cry|wallow)|in my feelings" to Journey("Sad", "Sad", "sad songs, all the way"),
        "stress|anxious|anxiety|overwhelm|tense|frazzled|panick|nervous|on edge" to Journey("Calm", "Calm", "calm, to slow it all down"),
        "wind down|winding down|bedtime|going to sleep|go to sleep|can'?t sleep|unwind" to Journey("Calm", "Calm", "a wind-down"),
        "tired|sleepy|exhausted|worn out|drained|groggy|wake me up|waking up" to Journey("Calm", "Happy", "a gentle wake-up, from calm to bright"),
        "pump me up|hype me up|get me going|fire me up|let'?s go|psyched|amped|workout|working out|gym|training|running" to
            Journey("Energetic", "Focus", "fired up"),
        "motivat|need to focus|focus|concentrat|get things done|productive|grind" to Journey("Focus", "Focus", "fired up, to get it done"),
        "angry|mad\\b|furious|frustrat|pissed|annoyed|irritat|rage" to Journey("Energetic", "Calm", "something to burn it off, then cool down"),
        "heartbr|broke up|break ?up|dumped|lonely|alone|miss (?:him|her|them|you)|sad|down\\b|depress|upset|crying|blue\\b|low\\b|gloomy" to
            Journey("Sad", "Bittersweet", "sad songs that get a little brighter"),
        "nostalgi|bittersweet|mixed feelings|both happy and sad|happy and sad" to Journey("Bittersweet", "Bittersweet", "bittersweet songs"),
        "friend|buddies|homies|my crew|my boys|my girls|squad" to Journey("Friendship", "Friendship", "songs about friends"),
        "in love|romantic|date night|crush|love\\b" to Journey("Romantic", "Romantic", "love songs"),
        "rain|rainy|cozy|cosy|grey day|gray day|lazy" to Journey("Dreamy", "Calm", "a rainy-day drift"),
        "groov|vibe|vibing|bob my head|head.?nod" to Journey("Groovy", "Groovy", "groovy songs"),
        "bored|boring|meh\\b" to Journey("Happy", "Energetic", "something to wake things up"),
        "happy|great|amazing|good mood|excited|celebrat|fantastic|awesome|good day" to Journey("Happy", "Energetic", "happy, then a bit louder"),
        "chill|relax|calm|peaceful|mellow" to Journey("Calm", "Calm", "calm songs"),
    ).map { (re, j) -> Regex("(?i)\\b(?:$re)") to j }   // each starting a word: "intense" is not "tense"

    /** What you said you feel ("I'm stressed", "pump me up", "sad but don't want to wallow"), as a journey; null when
     *  it says no feeling. */
    fun feeling(text: String): Journey? {
        val t = text.lowercase().replace('’', '\'')
        return FEELINGS.firstOrNull { it.first.containsMatchIn(t) }?.second
    }

    /** A journey's songs: about half from where it starts, the rest from where it goes, each half in order of energy
     *  so the set moves the whole way (up when the end is livelier, down when calmer). A plain mood (from = to): its
     *  songs in an arc. energy: 1–10. */
    fun <T> journey(from: List<T>, to: List<T>, energy: (T) -> Int, n: Int = 6, key: (T) -> Any? = { it }): List<T> {
        val a = from.distinctBy(key).take(n / 2 + 2)
        val aKeys = a.map(key).toSet()
        val b = to.filter { key(it) !in aKeys }.distinctBy(key)
        val firstHalf = a.take(n / 2)
        val second = b.take(n - firstHalf.size)
        val lead = (firstHalf.map(energy).average().takeIf { !it.isNaN() } ?: 5.0)
        val end = (second.map(energy).average().takeIf { !it.isNaN() } ?: lead)
        val up = end >= lead
        fun order(l: List<T>) = l.sortedBy { energy(it) * if (up) 1 else -1 }
        return (order(firstHalf) + order(second)).take(n)
    }

    /** Opposite day: the mood across from the one you've been playing most. */
    fun opposite(mood: String): String = when (MoodRules.canon(mood)) {
        "Happy" -> "Sad"; "Sad" -> "Happy"; "Calm" -> "Energetic"; "Energetic" -> "Calm"
        "Dreamy" -> "Focus"; "Focus" -> "Dreamy"; "Romantic" -> "Energetic"; "Friendship" -> "Happy"; "Bittersweet" -> "Happy"; "Groovy" -> "Dreamy"
        else -> "Happy"
    }

    /** A night drive song: a steady beat at a cruising pace (about 85–130 BPM), energy in the middle (4–7), and a mood
     *  for the dark (not only Happy). */
    fun nightDrive(f: SoundFeatures?, step: Int, moods: List<String>): Boolean =
        f != null && f.bpm in 85.0..130.0 && f.beat >= 0.3 && step in 4..7 &&
            moods.any { it in setOf("Dreamy", "Calm", "Groovy", "Energetic", "Bittersweet", "Sad", "Romantic", "Friendship", "Focus") }

    /** Whether bpm is close to seed (within 4%), or half or double it (so a crossfade between them still blends). */
    fun tempoMatch(seed: Double, bpm: Double): Boolean {
        if (seed <= 0 || bpm <= 0) return false
        return listOf(bpm, bpm * 2, bpm / 2).any { abs(it - seed) <= seed * 0.04 }
    }

    /** The moods that suit the time first: a wake-up in the morning (Sunday's calm), working out in the afternoon,
     *  love and a party on Friday and Saturday evenings, calm and dreamy late at night. dayOfWeek: 1 Monday … 7 Sunday. */
    fun timeMoods(hour: Int, dayOfWeek: Int): List<String> = when {
        hour in 5..10 && dayOfWeek == 7 -> listOf("Calm", "Dreamy", "Happy")
        hour in 5..10 -> listOf("Happy", "Energetic", "Focus")
        hour in 11..16 -> listOf("Focus", "Energetic", "Happy", "Groovy")
        hour in 17..21 && dayOfWeek in 5..6 -> listOf("Energetic", "Happy", "Romantic")
        hour in 17..21 -> listOf("Romantic", "Happy", "Groovy", "Dreamy")
        else -> listOf("Calm", "Dreamy", "Bittersweet", "Sad")
    }

    /** Late enough for a wind-down: the sets get calmer as they go. */
    fun windDown(hour: Int): Boolean = hour >= 22 || hour < 4

    /** Night drive's time: evening and night. */
    fun nightTime(hour: Int): Boolean = hour >= 19 || hour < 5

    /** The mood a set may follow a song of energy with: none a jump away (no Calm straight after a loud song, nothing
     *  loud straight after a calm one). */
    fun fitsAfter(lastEnergy: Int?, mood: String): Boolean {
        if (lastEnergy == null) return true
        return when (MoodRules.canon(mood)) {
            "Calm", "Sad", "Dreamy" -> lastEnergy <= 7
            "Energetic", "Focus" -> lastEnergy >= 4
            else -> true
        }
    }

    /** Read the room: the last songs played (energy, skipped), newest last. Two skipped in a row, both calm (4 or
     *  less): "lift"; both loud (7 or more): "ease"; else null. */
    fun readRoom(recent: List<Pair<Int, Boolean>>): String? {
        if (recent.size < 2) return null
        val (a, b) = recent.takeLast(2)
        if (!a.second || !b.second) return null
        return when {
            a.first <= 4 && b.first <= 4 -> "lift"
            a.first >= 7 && b.first >= 7 -> "ease"
            else -> null
        }
    }

    /** (8.4.12, the owner's: every mood counts, not only the main one) One mood several songs running share (each song
     *  with all its moods, newest last): the mood and how many, when three or more; the longest run wins. */
    fun runAny(moods: List<List<String>>): Pair<String, Int>? {
        val last = moods.lastOrNull() ?: return null
        return last.map { m -> m to moods.reversed().takeWhile { m in it }.size }
            .filter { it.second >= 3 }.maxByOrNull { it.second }
    }

    /** An answer said back to the DJ: "yes", "no", or anything else (asked for as a request). */
    fun answer(text: String): String {
        val t = text.lowercase().trim().trimEnd('.', '!', '?')
        val yes = Regex("^(?:yes|yeah|yep|yup|sure|ok|okay|please|go for it|do it|why not|alright|all right|definitely|absolutely|sounds good)\\b")
        val no = Regex("^(?:no|nope|nah|not now|no thanks|keep going|keep it|leave it|stay|it'?s fine|i'?m good)\\b")
        return when { yes.containsMatchIn(t) -> "yes"; no.containsMatchIn(t) -> "no"; else -> "ask" }
    }
}
