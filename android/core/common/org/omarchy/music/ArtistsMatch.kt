package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Base64
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.omarchy.music.ArtistsMatchRules as R

/** (9.1.3, the owner's: the artists' pictures put right on the PC stayed as they were on the phone, and artists of one
 *  name were there under several) The Artists tab the same on both devices: with Tags match on, a sync carries the
 *  artists' pictures the main device shows, and the names it lists. It all goes in what Tags match sends ([TagMatch.Sent]). */
object ArtistsMatch {
    /** What was taken from the main device: the names it lists ([norm]), and the songs here it has too that name an
     *  artist it doesn't list (each file, with whom it was credited to here then). */
    @Serializable
    private data class Main(val names: Set<String> = emptySet(), val under: Map<String, String> = emptyMap())

    /** How much of pictures goes across in one sync, at most (web addresses cost nothing; the rest at the next one). */
    private const val BUDGET = 8_000_000
    private const val HAVE = "pic#"
    private val file get() = File(Music.ctx.filesDir, "main-artists.json")
    @Volatile private var main: Main? = null
    /** Goes up when what is known of the main device changes (the Artists tab is drawn again). */
    var version by mutableStateOf(0)
        private set
    private val sentThisRun = HashSet<String>()

    private fun main(): Main = main ?: (readText(file)?.let { runCatching { JSON.decodeFromString(Main.serializer(), it) }.getOrNull() } ?: Main()).also { main = it }
    private fun songs() = runCatching { Music.mySongs() }.getOrDefault(emptyList())
    private fun creditOf(t: Track) = t.artist + "\n" + Covers.albumArtistOf(t).orEmpty()
    private fun namesOf(t: Track): List<String> = (ownArtists(t.artist) + ArtistSongs.billedTo(t))
        .flatMap { n -> listOfNotNull(n, Music.artistPicks[pairKey(n)]?.takeIf { it.isNotEmpty() }) }.map { norm(it) }

    /** Every artist of yours ([norm]): of your songs, their albums, and the ones you have plays of. */
    fun yours(): Set<String> = songs().flatMapTo(HashSet()) { namesOf(it) }.apply { runCatching { Stats.artists }.getOrNull()?.forEach { add(norm(it.name)) } }

    /** (the main device) The names its Artists tab has. */
    fun names(): List<String> = (runCatching { Stats.artists.map { it.name } }.getOrDefault(emptyList()) + ArtistSongs.others(songs(), emptySet(), Music.artistPicks)).distinctBy { norm(it) }

    /** The marks of the pictures here, as part of what this device says it has. */
    fun have(): Map<String, String> = runCatching { Pictures.marksHere(Music.ctx).associate { HAVE + it to it } }.getOrDefault(emptyMap())

    class Out(val artists: Map<String, ArtistPic>, val pics: Map<String, String>, val more: Boolean)

    /** (blocking) The artists' pictures that go across: every one from the main device, from the other the ones you
     *  picked. peer: what the other device said it has. fresh: a new run of syncs. */
    fun out(asMain: Boolean, peer: Map<String, String>, fresh: Boolean): Out {
        val all = Pictures.toSend(asMain)
        val pics = LinkedHashMap<String, String>(); var size = 0; var more = false
        synchronized(sentThisRun) { if (fresh) sentThisRun.clear() }
        for ((p, f) in all.values) {
            if (f == null || p.pic in pics || HAVE + p.pic in peer || synchronized(sentThisRun) { p.pic in sentThisRun }) continue
            if (size >= BUDGET) { more = true; break }
            val b = runCatching { Covers.jpeg(f.readBytes()) }.getOrNull() ?: continue
            if (size > 0 && size + b.size > BUDGET) { more = true; break }
            size += b.size
            pics[p.pic] = Base64.getEncoder().encodeToString(b)
            synchronized(sentThisRun) { sentThisRun += p.pic }
        }
        return Out(all.mapValues { it.value.first }, pics, more)
    }

    /** (blocking) The other device's pictures taken here. How many artists got another. */
    fun takePictures(artists: Map<String, ArtistPic>, pics: Map<String, String>, theyAreMain: Boolean): Int {
        if (artists.isEmpty()) return 0
        return Pictures.takeSent(Music.ctx, artists, theyAreMain, yours()) { m -> pics[m]?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() } }
    }

    /** (blocking) The names the main device lists, and the songs here it has as well: the artists only those songs name
     *  here are its artists under another name. */
    fun takeNames(names: List<String>, both: List<Pair<Track, String>>) {
        if (names.isEmpty()) return   // (an app from before this sends none)
        val theirs = names.mapTo(HashSet()) { norm(it) }
        val now = Main(theirs, both.filter { (t, _) -> namesOf(t).any { it !in theirs } }.associate { (t, f) -> f to creditOf(t) })
        if (now == main()) return
        main = now
        writeAtomic(file, JSON.encodeToString(Main.serializer(), now))
        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { version++ }
    }

    /** The Artists tab's names as the main device has them (names as they are on the main device itself, and without
     *  Tags match). One you gave a song here since stays. */
    fun shown(names: List<String>, songs: List<Track>): List<String> {
        if (!TagMatch.on || TagMatch.isMain) return names
        val m = main()
        if (m.names.isEmpty() || names.all { norm(it) in m.names }) return names
        val own = HashSet<String>()
        for (t in songs) {
            val f = Music.lib.items[t.id]?.file ?: t.file
            if (f != null && m.under[f] == creditOf(t)) continue
            own += namesOf(t)
        }
        return R.asOnMain(names, m.names, own)
    }
}
