package org.omarchy.music

/** (The owner's, 30 Dec 2026) With the DJ's Mood sets off, the DJ says nothing about a song's mood, or about your moods:
 *  not that a song is bittersweet, not how calm or lively it is, not your mood of the week. With them on, all of it as before.
 *  What a song is about stays (it has a switch of its own), unless it names a mood. Pure. */
object MoodTalkRules {
    /** Whether something the DJ can say, by its key (Dj.fact, Dj.songComment), tells a mood. */
    fun tells(key: String): Boolean = key.startsWith("mood-") || key.startsWith("c-moodclash") || key.startsWith("c-energy")
    private val MOOD_WORD = Regex("""\b(happy|happiness|sad|sadness|bittersweet|energetic|calm|groovy|dreamy|melanchol\w*|upbeat|mood\w*)\b""", RegexOption.IGNORE_CASE)
    /** Whether what a song is about says its mood too. */
    fun namesMood(text: String): Boolean = MOOD_WORD.containsMatchIn(text)
}
