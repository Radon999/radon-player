package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** (8.4.31, the owner's) Read the words again (review): songs the AI read, read again by it with the mood examples as
 *  they are now; nothing changes then. The songs whose moods came out different wait here, each with its moods before
 *  and after, until you choose which take the new moods (written into their files then, no scan) and which keep theirs. */
object WordsReviewRules {
    /** The file they wait in (the app's own folder; in backups: the readings were paid for). */
    const val FILE = "moods-words-review.json"

    /** One song whose moods came out different: where it is, its name, the new words' reading (the MOOD_LYRICS line),
     *  its moods before and after ("Happy;Calm"). */
    @Serializable
    data class Change(val path: String, val title: String, val artist: String, val lyr: String, val was: String, val now: String)

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String?): List<Change> = runCatching {
        json.decodeFromString(ListSerializer(Change.serializer()), text.orEmpty().ifBlank { "[]" })
    }.getOrDefault(emptyList())

    fun text(l: List<Change>): String = json.encodeToString(ListSerializer(Change.serializer()), l)

    /** l with c added (a newer reading of the same song in place of the old). */
    fun add(l: List<Change>, c: Change): List<Change> = l.filter { it.path != c.path } + c

    /** Whether the moods really differ (the same moods in another order don't). */
    fun differs(was: String, now: String): Boolean = set(was) != set(now)

    private fun set(s: String) = s.split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /** "Happy, Calm → Sad, Calm" */
    fun line(c: Change): String = c.was.split(';').filter { it.isNotBlank() }.joinToString(", ").ifEmpty { "no mood" } + " → " +
        c.now.split(';').filter { it.isNotBlank() }.joinToString(", ").ifEmpty { "no mood" }

    /** What the button says before it starts. */
    fun ask(songs: Int, model: String, cost: String): String =
        "Read the words of %,d song%s again with %s, with your mood examples as they are now? About %s on your Anthropic account. ".format(songs, if (songs != 1) "s" else "", model, cost.removePrefix("about ")) +
            "Nothing changes in your songs or files: the songs whose moods come out different are listed for you to choose which take the new moods. " +
            "Songs that are mood examples, or have moods you set, are left out (their moods are yours already)."

    const val INFO = "Songs whose words the AI read before are read by it again, with your mood examples as they are now (each with what its words are about). Nothing changes while it reads: the songs whose moods come out different are listed on the Moods tab (Review changed moods), each with its moods before and after, and you choose which take the new moods. Those are written into their files then, with no scan; the rest keep theirs. Songs that are mood examples, or have moods you set, are left out. It costs about what the AI model costs a song, for each song read again. Worth doing once if hardly any of your songs come out as Friendship: words the AI read before Friendship was a mood were never asked about it, and Scan moods keeps those readings."
}
