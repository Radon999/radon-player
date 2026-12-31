package org.omarchy.music

import kotlinx.serialization.builtins.serializer

/** Settings › Albums, EPs and singles: each release of yours looked up on Deezer (else Apple Music) to learn what it
 *  really is, an album, an EP or a single, and its name made to say so (" - Single", " - EP"; an album's name without
 *  them), so nothing shows in two of the three tabs. Releases no service knows are asked about (unsure). */
object AlbumTruth {
    /** A release of yours: what it's called and is now, what a service says it is, the name it'd get. */
    data class Row(val album: String, val artist: String, val songs: List<Track>, val now: String, val truth: String?,
                   val source: String, val tracks: Int?) {
        val unsure get() = truth == null
    }

    private val SUFFIX = Regex("\\s*[-–]\\s*(?:single|ep)\\s*$|\\s*[(\\[](?:single|ep)[)\\]]\\s*$", RegexOption.IGNORE_CASE)

    /** What a name says a release is. */
    fun kindOf(name: String, title: String = ""): String = when {
        isEp(name) -> "ep"
        isSingle(name, title) -> "single"
        else -> "album"
    }

    /** The name a release gets as kind: its own name, " - Single" or " - EP" after it. */
    fun named(album: String, kind: String): String {
        val base = SUFFIX.replace(album, "").trim().ifEmpty { album.trim() }
        return when (kind) { "single" -> "$base - Single"; "ep" -> "$base - EP"; else -> base }
    }

    private fun lead(a: String) = a.split(Regex(",|;| feat\\.? | ft\\.? | featuring |(?-i: with )| & ", RegexOption.IGNORE_CASE)).first().trim()

    private fun deezer(url: String) = runCatching { Pictures.deezerPace(); httpJson(url) }.getOrNull()

    /** (kind, tracks, source) from Deezer, else Apple Music; null if neither knows it. now: what its label says it is. A single
     *  and an EP (or the album) often share a name: the one of that kind is the one meant, when either service has it. */
    fun lookUp(album: String, artist: String, now: String? = null): Triple<String, Int?, String>? {
        val bare = bareTitle(SUFFIX.replace(album, "")).ifEmpty { album }
        val q = "artist:\"${lead(artist)}\" album:\"$bare\""
        val onDeezer = deezer("https://api.deezer.com/search/album?q=${enc(q)}&limit=10")?.get("data")?.list?.filter {
            similar(norm(bareTitle(it["title"].str ?: "")), norm(bare)) > 0.9 && similar(norm(lead(it["artist"]["name"].str ?: "")), norm(lead(artist))) > 0.85
        }.orEmpty().map { d ->
            when (d["record_type"].str) { "single" -> "single"; "ep" -> "ep"; "album", "compile" -> "album"; else -> null } to d["nb_tracks"].long?.toInt()
        }.let { l -> l.getOrNull(ReleaseTabRules.pick(l.map { it.first }, now))?.let { (kind, n) -> Triple(kind!!, n, "Deezer") } }
        if (onDeezer != null && (now == null || onDeezer.first == now)) return onDeezer
        val res = runCatching { httpJson("https://itunes.apple.com/search?term=${enc("${lead(artist)} $bare")}&entity=album&limit=15") }.getOrNull()
        val onApple = res?.get("results")?.list?.filter {
            similar(norm(bareTitle(SUFFIX.replace(it["collectionName"].str ?: "", ""))), norm(bare)) > 0.9 &&
                similar(norm(lead(it["artistName"].str ?: "")), norm(lead(artist))) > 0.85
        }.orEmpty().map { r ->
            val name = r["collectionName"].str ?: ""
            when { Regex("\\s-\\sSingle$").containsMatchIn(name) -> "single"; Regex("\\s-\\sEP$").containsMatchIn(name) -> "ep"; else -> "album" } to r["trackCount"].long?.toInt()
        }.let { l -> l.getOrNull(ReleaseTabRules.pick(l.map { it.first }, now))?.let { (kind, n) -> Triple(kind, n, "Apple Music") } }
        return onApple?.takeIf { onDeezer == null || it.first == now } ?: onDeezer
    }

    // ---- what a release really is, remembered (Wrapped's top singles) ----

    private val KINDS_SER = kotlinx.serialization.builtins.MapSerializer(String.serializer(), String.serializer())
    private val known = java.util.concurrent.ConcurrentHashMap<String, String>()
    @Volatile private var knownRead = false
    private val knownFile get() = java.io.File(Music.ctx.filesDir, "release-kinds.json")

    /** (blocking) What a service says a release is ("album", "ep", "single"), or null if none knows it: looked up once
     *  and remembered (in release-kinds.json). A "single" of four songs or more is counted an EP, as the stores do. now: what
     *  its label says (see [lookUp]). */
    fun kindKnown(album: String, artist: String, now: String): String? {
        if (album.isBlank()) return null
        val key = now + "|" + norm(bareTitle(SUFFIX.replace(album, ""))) + "|" + norm(lead(artist))   // (9.2.8: what was remembered without the label could be another release's of that name)
        if (!knownRead) {
            knownRead = true
            runCatching { readText(knownFile)?.let { JSON.decodeFromString(KINDS_SER, it) } }
                .getOrNull()?.let { known.putAll(it) }
        }
        known[key]?.let { return it.ifEmpty { null } }
        val got = runCatching { lookUp(album, artist, now) }.getOrNull()
        val kind = got?.let { (k, n, _) -> if (k == "single" && (n ?: 0) >= 4) "ep" else k }.orEmpty()
        known[key] = kind
        runCatching { writeAtomic(knownFile, JSON.encodeToString(KINDS_SER, known.toMap())) }
        return kind.ifEmpty { null }
    }

    /** Your releases (the files the app can change), each looked up (blocking): the ones whose name doesn't match what
     *  they are, and the ones no service knows. */
    fun scan(progress: (String) -> Unit = {}): List<Row> {
        val songs = Music.mySongs().filter { it.album.isNotBlank() && Tags.editableAny(it) != null }
        val groups = songs.groupBy { Covers.albumKey(it) }.values.toList()
        val out = ArrayList<Row>()
        groups.forEachIndexed { i, g ->
            progress("Looking up your releases… ${i + 1} of ${groups.size}")
            val first = g.first()
            val now = kindOf(first.album, first.title)
            val found = runCatching { lookUp(first.album, first.artist, now) }.getOrNull()
            // (9.2.8) a service's single with more songs than one here is an EP
            val truth = found?.first?.let { ReleaseTabRules.bySongs(it, ReleaseTabRules.songs(g.map { t -> t.title })) }
            if (truth == null) { if (now != "album" || g.size == 1) out += Row(first.album, first.artist, g, now, null, "", null); return@forEachIndexed }
            if (named(first.album, truth) != first.album) out += Row(first.album, first.artist, g, now, truth, found.third, found.second)
        }
        return out.sortedWith(compareBy({ norm(it.artist) }, { norm(it.album) }))
    }
}
