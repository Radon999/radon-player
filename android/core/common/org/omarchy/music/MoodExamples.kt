package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/** (8.4.4, the owner's) Your mood examples: songs you marked "Mood is right" or "Mood is wrong" (a song's options, one
 *  song or many selected). Each one is kept as an example ([MoodExampleRules], a setting a line each: synced, backed up):
 *  - right: the song keeps its moods and leaves Check these;
 *  - wrong: it gets the moods you ticked (yours, as in the Tagger; songs like it learn a little from it).
 *  The AI reads them (yours, and the owner's that come with the app and are fetched now and then from the published
 *  branch: [MoodExampleRules.LIVE_URL]) whenever it reads a song's words, so it judges others the same way. And they
 *  can be copied for Claude (with what the app measured of each song), to tune the scan for everyone. */
object MoodExamples {
    /** Bumped when the examples change. */
    var version by mutableStateOf(0)
        private set
    /** (8.4.27) The screens look again (the removed moods kept changed). */
    fun touched() { version++ }

    private const val LIVE_KEY = "mood_examples_live"        // the published branch's examples, as last fetched
    private const val LIVE_AT_KEY = "mood_examples_live_at"  // when they were fetched (once a day at most)

    fun own(): List<MoodExampleRules.Example> = MoodExampleRules.all(Prefs.text(MoodExampleRules.PREF))

    /** The base app's examples: the ones that come with the app, or the newer ones fetched from the published branch. */
    fun base(): List<MoodExampleRules.Example> = MoodExampleRules.baseWith(shipped(), Prefs.text(MoodExampleRules.MOVED))

    /** The examples that really come with the app (shipped or fetched), without the ones moved by hand. */
    private fun shipped(): List<MoodExampleRules.Example> = MoodExampleRules.shipped(Prefs.text(LIVE_KEY))

    /** (8.4.4, the owner's) For the creator: your examples moved to the base app's count (after putting them in an
     *  update), so Your mood examples goes back to 0. The password is checked first; returns how many were moved,
     *  or null when the password is wrong. They're still sent with Copy for Claude until they really are in the app. */
    fun moveToBase(password: String): Int? {
        if (!unlock(password)) return null
        val mine = yours()
        if (mine.isNotEmpty()) Prefs.setText(MoodExampleRules.MOVED, MoodExampleRules.add(Prefs.text(MoodExampleRules.MOVED), mine))
        changed()
        return mine.size
    }

    /** Your examples, without the ones in the base app now (the owner's own, once put in the app as they were). */
    fun yours(): List<MoodExampleRules.Example> = MoodExampleRules.current(MoodExampleRules.yours(own(), base()))

    private const val CREATOR_KEY = "mood_examples_creator"   // the creator's password was given on this account (synced, backed up)

    /** (8.4.4, the owner's) The creator's account: the password was given once (For the creator…). Then the base app's
     *  examples are marked as the creator's own too (they're the ones the creator gave). */
    val isCreator: Boolean get() { version; return Prefs.on(CREATOR_KEY) }

    /** (blocking) The creator's password given: true when it's right (this account is then the creator's, for good). */
    fun unlock(password: String): Boolean {
        if (!MoodExampleRules.isCreator(password)) return false
        if (!Prefs.on(CREATOR_KEY)) { Prefs.set(CREATOR_KEY, true); version++ }
        return true
    }

    @Volatile private var foundFor: Pair<Any, MoodExampleRules.Lookup>? = null
    /** What the examples' songs are called now goes by these notes (renamed songs, merged artists): the very maps, told
     *  apart by which they are (each change makes a new one). */
    private class Notes(val songs: Map<String, String>, val artists: Map<String, String>) {
        override fun equals(other: Any?) = other is Notes && other.songs === songs && other.artists === artists
        override fun hashCode() = System.identityHashCode(songs) * 31 + System.identityHashCode(artists)
        val named get() = MoodExampleRules.nowNamed(songs, artists)
    }
    private fun notes() = Notes(Music.songPicks, Music.artistPicks)

    /** Every example, to look a song up in: the base app's first, then the moved ones, then yours (a later one of the
     *  same moment wins). Kept until they change. Safe off the screen's thread. */
    private fun lookup(): MoodExampleRules.Lookup {
        val k = Triple(Prefs.text(MoodExampleRules.PREF), Prefs.text(MoodExampleRules.MOVED), Prefs.text(LIVE_KEY))
        val notes = notes(); val mark = k to notes
        foundFor?.takeIf { it.first == mark }?.let { return it.second }
        return MoodExampleRules.Lookup(base() + MoodExampleRules.all(k.second) + MoodExampleRules.all(k.first), notes.named).also { foundFor = mark to it }
    }

    /** (8.4.4, the owner's) Whether a song already has an example (a 🙂 on its row): every one you marked, kept after
     *  they move to the base app; on the creator's account the base app's too. Quick: a set kept until they change. */
    fun marked(t: Track): Boolean = markOf(t) != NOT_MARKED

    const val NOT_MARKED = 0
    /** Its moods were wrong and you changed them: the face. */
    const val CHANGED = 1
    /** Its moods were right already (Mood is right, or set to what it had): the face with a green tick. */
    const val RIGHT = 2

    /** (8.4.11, the owner's) Which example a song is: [NOT_MARKED], [CHANGED] or [RIGHT] (the newest example of it counts).
     *  (8.4.27, the owner's) The base app's examples count for everyone, not only on the creator's account: a song the
     *  app already has an example of shows its face, and isn't one to make an example of again. */
    fun markOf(t: Track): Int {
        version
        return when (lookup().find(t)?.right) { null -> NOT_MARKED; true -> RIGHT; false -> CHANGED }
    }

    /** (8.4.11, the owner's) The moods your examples give a song, on any copy of it (clean or explicit, a new download of
     *  it): what you marked right, or what you set it to. (9.0.4) Another song of the same name isn't a copy of it. Null when it has none. Safe off the screen's thread. */
    fun moodsOf(t: Track): List<String>? {
        return if (t.title.isBlank()) null else lookup().moods(t)
    }

    /** The example of a song, if it has one. */
    fun of(t: Track): MoodExampleRules.Example? = ownLookup().find(t)

    @Volatile private var ownFor: Pair<Any, MoodExampleRules.Lookup>? = null
    /** Only your own examples, to look a song up in; kept until they change. */
    private fun ownLookup(): MoodExampleRules.Lookup {
        val k = Prefs.text(MoodExampleRules.PREF)
        val notes = notes(); val mark = k to notes
        ownFor?.takeIf { it.first == mark }?.let { return it.second }
        return MoodExampleRules.Lookup(MoodExampleRules.all(k), notes.named).also { ownFor = mark to it }
    }

    /** Mark songs' moods right: each keeps the moods it has (the app's), is kept as an example, and leaves Check these. */
    fun markRight(tracks: List<Track>) {
        val now = System.currentTimeMillis()
        val list = tracks.filter { it.title.isNotBlank() }.map { t ->
            MoodExampleRules.of(t, runCatching { Moods.all(t) }.getOrDefault(emptyList()), true, at = now)
        }
        if (list.isEmpty()) return
        Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(Prefs.text(MoodExampleRules.PREF), list))
        Moods.looksRightAll(tracks)
        changed()
        Music.toast(if (list.size == 1) "Kept as an example: “${list[0].title}” is right" else "%,d songs kept as examples: right".format(list.size))
    }

    /** Mark songs' moods wrong: each gets the moods you ticked for it (song id to its moods) and is kept as an example
     *  of what it had and what it should be. A song left as it was (nothing changed) isn't marked. */
    fun markWrong(should: List<Pair<Track, List<String>>>, forGood: Boolean) {
        val now = System.currentTimeMillis()
        val changed = should.mapNotNull { (t, moods) ->
            val had = runCatching { Moods.all(t) }.getOrDefault(emptyList())
            if (moods.isEmpty() || moods.toSet() == had.toSet() || t.title.isBlank()) null
            else Triple(t, had, MoodRules.ALL.filter { it in moods })
        }
        if (changed.isEmpty()) { Music.toast("Nothing changed: tick the moods each song should have"); return }
        Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(Prefs.text(MoodExampleRules.PREF),
            changed.map { (t, had, now2) -> MoodExampleRules.of(t, had, false, now2, now) }))
        // The songs given the same moods are set together (one save, one learning pass each)
        changed.groupBy { it.third }.forEach { (moods, songs) -> Moods.pick(songs.map { it.first }, moods, forGood) }
        Moods.looksRightAll(changed.map { it.first })
        changed()
    }

    /** After any change: the screens look again, and the file for Claude is saved again (on the PC a Claude Code session
     *  there reads it straight from %APPDATA%\\Radon Player\\mood-examples.json: nothing to press first). */
    private fun changed() {
        version++
        Music.bg({ saveForClaude(); Unit })
    }

    /** (8.4.4, the owner's) Moods set by hand anywhere (the Tagger, Queued mood edits, Check these, Not this mood, the
     *  Mood quiz) are kept as examples too, so the app always learns from any change. Call it before the change is made:
     *  what the app had is read now. A song changed again keeps what the app first had (the Tagger saves each tick). */
    fun learnFrom(tracks: List<Track>, moods: List<String>?) {
        val should = MoodRules.ALL.filter { it in moods.orEmpty() }
        if (should.isEmpty()) return
        val now = System.currentTimeMillis()
        val ownNow = ownLookup()
        val list = tracks.mapNotNull { YourCopies.moodSong(it) }   // (8.4.11) your own copy of a listed stream; (8.4.27) a download too
            .filter { it.title.isNotBlank() }.distinctBy { it.id }.map { t ->
            val before = ownNow.find(t)
            val had = before?.takeIf { !it.right }?.had ?: runCatching { Moods.all(t) }.getOrDefault(emptyList())
            if (had.toSet() == should.toSet()) MoodExampleRules.of(t, had, true, at = now)
            else MoodExampleRules.of(t, had, false, should, now)
        }
        if (list.isEmpty()) return
        Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(Prefs.text(MoodExampleRules.PREF), list))
        changed()
    }

    /** (8.4.27, the owner's) Remove all moods › Everything: every mood example of yours forgotten (the ones that come
     *  with the app stay in it). */
    fun removeAllOwn() {
        val own = Prefs.text(MoodExampleRules.PREF); val moved = Prefs.text(MoodExampleRules.MOVED)
        // (8.4.27, the owner's) kept first, until they're put back or newer examples are removed in their place (with
        // none to keep, the last ones kept stay kept)
        if (MoodExampleRules.all(own).isNotEmpty() || MoodExampleRules.all(moved).isNotEmpty()) {
            Prefs.setText(REMOVED_KEY, own); Prefs.setText(REMOVED_MOVED_KEY, moved)
            Prefs.setText(REMOVED_AT, (System.currentTimeMillis() / 1000).toString())
        }
        Prefs.setText(MoodExampleRules.PREF, "")
        Prefs.setText(MoodExampleRules.MOVED, "")
        changed()
    }

    /** (8.4.27, the owner's) The mood examples Remove all moods › Every mood took away, kept to put back. */
    private const val REMOVED_KEY = "mood_examples_removed"
    private const val REMOVED_MOVED_KEY = "mood_examples_removed_moved"
    internal const val REMOVED_AT = "mood_examples_removed_at"

    /** How many removed examples are kept to put back (0: none), and when they were removed (seconds). */
    fun removedKept(): Pair<Int, Long> {
        version
        val n = MoodExampleRules.all(Prefs.text(REMOVED_KEY)).size + MoodExampleRules.all(Prefs.text(REMOVED_MOVED_KEY)).size +
            MineBackupRules.parse(Prefs.text(MineBackupRules.PREF)).size   // (8.4.27) and the moods you chose yourself
        return n to (Prefs.text(REMOVED_AT).toLongOrNull() ?: 0L)
    }

    /** Put the removed examples back (with any made since: for a song with both, the newer counts). How many came back. */
    fun restoreRemoved(): Int {
        val mine = runCatching { Moods.restoreMine() }.onFailure { Crashes.caught(it) }.getOrDefault(0)   // (8.4.27) your own moods too
        // (a song given a new example since keeps the new one)
        val now = (MoodExampleRules.all(Prefs.text(MoodExampleRules.PREF)) + MoodExampleRules.all(Prefs.text(MoodExampleRules.MOVED))).mapTo(HashSet()) { it.key }
        val own = MoodExampleRules.all(Prefs.text(REMOVED_KEY)).filter { it.key !in now }
        val moved = MoodExampleRules.all(Prefs.text(REMOVED_MOVED_KEY)).filter { it.key !in now }
        if (own.isEmpty() && moved.isEmpty()) { Prefs.setText(REMOVED_KEY, ""); Prefs.setText(REMOVED_MOVED_KEY, ""); Prefs.setText(REMOVED_AT, ""); changed(); return mine }
        if (own.isNotEmpty()) Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.add(Prefs.text(MoodExampleRules.PREF), own))
        if (moved.isNotEmpty()) Prefs.setText(MoodExampleRules.MOVED, MoodExampleRules.add(Prefs.text(MoodExampleRules.MOVED), moved))
        Prefs.setText(REMOVED_KEY, ""); Prefs.setText(REMOVED_MOVED_KEY, ""); Prefs.setText(REMOVED_AT, "")
        changed()
        Moods.keepNow()   // every song's moods worked out again with them
        return own.size + moved.size + mine
    }

    fun remove(e: MoodExampleRules.Example) {
        Prefs.setText(MoodExampleRules.PREF, MoodExampleRules.remove(Prefs.text(MoodExampleRules.PREF), e.key))
        changed()
    }

    // ---- what the AI reads ----

    private var aiFor: Pair<String, String>? = null
    private var aiText = ""

    /** The examples as the AI reads them (added to what it's told: see [MoodExampleRules.forAi]). */
    fun forAi(): String {
        val own = Prefs.text(MoodExampleRules.PREF); val live = Prefs.text(LIVE_KEY)
        val k = own to live
        if (aiFor != k) {
            // (8.4.31) your own examples with what their words are about (the app's reading of them), as the base app's have
            val words = runCatching { Moods.wordsMeanings() }.getOrDefault(emptyMap<Pair<String, String>, String>())
            aiText = MoodExampleRules.forAi(MoodExampleRules.withWords(MoodExampleRules.all(own)) { words[it.key] ?: words[it.song].orEmpty() },
                MoodExampleRules.shipped(live))
            aiFor = k
        }
        return aiText
    }

    private var allFor: Pair<String, String>? = null
    private var allEx: List<MoodExampleRules.Example> = emptyList()

    /** (8.4.31, the owner's) Songs most like this one, as the AI is told them with the song ([MoodExampleRules.closest]):
     *  from every example, yours (with their words) and the base app's. */
    fun forSong(t: Track, lyrics: String): String = runCatching {
        val own = Prefs.text(MoodExampleRules.PREF); val live = Prefs.text(LIVE_KEY)
        val k = own to live
        if (allFor != k) {
            val words = runCatching { Moods.wordsMeanings() }.getOrDefault(emptyMap<Pair<String, String>, String>())
            val mine = MoodExampleRules.current(MoodExampleRules.withWords(MoodExampleRules.all(own)) { words[it.key] ?: words[it.song].orEmpty() })
            allEx = mine + MoodExampleRules.besides(mine, MoodExampleRules.shipped(live))
            allFor = k
        }
        MoodExampleRules.closeText(MoodExampleRules.closest(t.title, t.artist, lyrics, allEx))
    }.getOrDefault("")

    /** (blocking) Fetches the published branch's examples, once a day at most; quietly does nothing when offline. */
    fun refresh() {
        val at = Prefs.text(LIVE_AT_KEY).toLongOrNull() ?: 0L
        if (System.currentTimeMillis() - at < 24L * 3600 * 1000) return
        runCatching { http(MoodExampleRules.LIVE_URL) }.getOrNull()?.takeIf { MoodExampleRules.all(it).isNotEmpty() }?.let {
            Prefs.setText(LIVE_KEY, it)
            Prefs.setText(LIVE_AT_KEY, System.currentTimeMillis().toString())
        }
    }

    // ---- for Claude ----

    /** Your examples with what the app measured of each song (its sound, its words' reading, its tags; never where the
     *  file is), as JSON: what the scan is tuned from. */
    fun forClaude(): String = JsonObject(claudeParts()).toString()

    private fun claudeParts(): Map<String, kotlinx.serialization.json.JsonElement> {
        val index = runCatching { Music.songIndex() }.getOrDefault(emptyMap())
        // (all of yours not in the app's own file yet: ones moved by hand too, until they really are in it)
        val items = MoodExampleRules.current(MoodExampleRules.yours(own(), shipped())).map { e ->
            // (9.0.4) the very song it was made on, when there are two of that name
            val t = (if (e.anyCopy) null else YourCopies.localCopies[e.song]?.firstOrNull { MoodExampleRules.sameAlbum(it.album, e.album) }) ?: index[e.song]
            val m = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
            m["title"] = JsonPrimitive(e.title); m["artist"] = JsonPrimitive(e.artist)
            m["verdict"] = JsonPrimitive(if (e.right) "right" else "wrong")
            m["had"] = JsonArray(e.had.map { JsonPrimitive(it) })
            m["at"] = JsonPrimitive(e.at)   // kept as it is when put in the base app, so it leaves "Your mood examples" then
            if (!e.right) m["should"] = JsonArray(e.should.map { JsonPrimitive(it) })
            // (9.0.4) the album and length it was made on: both go into the base app's line too ("made_on")
            if (!e.anyCopy) { m["album"] = JsonPrimitive(e.album); m["length"] = JsonPrimitive(e.length); m["made_on"] = JsonPrimitive(true) }
            if (t != null) {
                if (e.anyCopy) m["album"] = JsonPrimitive(t.album)
                runCatching { Moods.trainingJson(t) }.getOrNull()?.let { m["measured"] = it }
            }
            JsonObject(m)
        }
        return mapOf("app" to JsonPrimitive(MoodExampleFileRules.APP), "count" to JsonPrimitive(items.size), "examples" to JsonArray(items))
    }

    // ---- as a file: backed up and restored (9.1.8, the owner's: MoodExampleFileRules) ----

    /** What there is here: all you made (those in the base app now too), the ones moved by hand, and the base app's. */
    fun held(withBase: Boolean) = MoodExampleFileRules.Held(own(), MoodExampleRules.all(Prefs.text(MoodExampleRules.MOVED)), if (withBase) shipped() else emptyList())

    /** (blocking) Back up examples…: the file written to where you chose; what went in. */
    fun backUp(uri: String, withBase: Boolean): MoodExampleFileRules.Held {
        val h = held(withBase)
        val text = JsonObject(claudeParts() + MoodExampleFileRules.parts(h)).toString()
        Music.ctx.openOut(uri)!!.use { it.write(text.toByteArray()) }
        return h
    }

    /** (blocking) Restore examples…: a file's put with the ones here, their moods given to their songs. What to say. */
    fun restore(uri: String): String {
        val file = MoodExampleFileRules.read(Music.ctx.openIn(uri)!!.use { it.readBytes() }.decodeToString()) ?: return MoodExampleFileRules.NOT_ONE
        val before = held(true); val after = MoodExampleFileRules.restored(before, file)
        val new = MoodExampleFileRules.new(before, after)
        if (new == 0) return MoodExampleFileRules.said(0, file)
        fun text(l: List<MoodExampleRules.Example>) = l.joinToString("\n") { MoodExampleRules.line(it) }
        val came = MoodExampleRules.came(text(before.own), text(after.own))
        if (came.isNotEmpty()) Prefs.setText(MoodExampleRules.PREF, text(after.own))
        if (after.moved.toSet() != before.moved.toSet()) Prefs.setText(MoodExampleRules.MOVED, text(after.moved))
        // (the base app's from a newer app than this one: kept as the fetched ones are)
        if (after.base.toSet() != before.base.toSet()) Prefs.setText(LIVE_KEY, text(after.base))
        Moods.takeExamples(came)
        changed()
        return MoodExampleFileRules.said(new, file)
    }

    /** The file [forClaude] is saved to (on the PC: %APPDATA%\Radon Player\mood-examples.json). */
    val file: File get() = File(Music.ctx.filesDir, "mood-examples.json")

    /** (blocking) Saves [forClaude] to [file], with every example you and the base app have (9.1.8: the file is a backup too,
     *  see [restore]); returns only [forClaude]'s text, to copy. */
    fun saveForClaude(): String {
        val parts = claudeParts()
        runCatching { writeAtomic(file, JsonObject(parts + MoodExampleFileRules.parts(held(true))).toString()) }
        return JsonObject(parts).toString()
    }
}
