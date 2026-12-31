package org.omarchy.music

import kotlinx.serialization.builtins.serializer

/** What a service says a release of yours is, an album, an EP or a single: Deezer, else Apple Music. For Wrapped's top
 *  singles, whose downloads' tags can call an EP one. */
object AlbumTruth {
    private val SUFFIX = Regex("\\s*[-–]\\s*(?:single|ep)\\s*$|\\s*[(\\[](?:single|ep)[)\\]]\\s*$", RegexOption.IGNORE_CASE)

    private fun lead(a: String) = a.split(Regex(",|;| feat\\.? | ft\\.? | featuring |(?-i: with )| & ", RegexOption.IGNORE_CASE)).first().trim()

    private fun deezer(url: String) = runCatching { Pictures.deezerPace(); httpJson(url) }.getOrNull()

    /** (kind, tracks) from Deezer, else Apple Music; null if neither knows it. now: what its label says it is. A single
     *  and an EP (or the album) often share a name: the one of that kind is the one meant, when either service has it. */
    private fun lookUp(album: String, artist: String, now: String): Pair<String, Int?>? {
        val bare = bareTitle(SUFFIX.replace(album, "")).ifEmpty { album }
        val q = "artist:\"${lead(artist)}\" album:\"$bare\""
        val onDeezer = deezer("https://api.deezer.com/search/album?q=${enc(q)}&limit=10")?.get("data")?.list?.filter {
            similar(norm(bareTitle(it["title"].str ?: "")), norm(bare)) > 0.9 && similar(norm(lead(it["artist"]["name"].str ?: "")), norm(lead(artist))) > 0.85
        }.orEmpty().map { d ->
            when (d["record_type"].str) { "single" -> "single"; "ep" -> "ep"; "album", "compile" -> "album"; else -> null } to d["nb_tracks"].long?.toInt()
        }.let { l -> l.getOrNull(ReleaseTabRules.pick(l.map { it.first }, now))?.let { (kind, n) -> kind!! to n } }
        if (onDeezer?.first == now) return onDeezer
        val res = runCatching { httpJson("https://itunes.apple.com/search?term=${enc("${lead(artist)} $bare")}&entity=album&limit=15") }.getOrNull()
        val onApple = res?.get("results")?.list?.filter {
            similar(norm(bareTitle(SUFFIX.replace(it["collectionName"].str ?: "", ""))), norm(bare)) > 0.9 &&
                similar(norm(lead(it["artistName"].str ?: "")), norm(lead(artist))) > 0.85
        }.orEmpty().map { r ->
            val name = r["collectionName"].str ?: ""
            when { Regex("\\s-\\sSingle$").containsMatchIn(name) -> "single"; Regex("\\s-\\sEP$").containsMatchIn(name) -> "ep"; else -> "album" } to r["trackCount"].long?.toInt()
        }.let { l -> l.getOrNull(ReleaseTabRules.pick(l.map { it.first }, now))?.let { (kind, n) -> kind to n } }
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
        val kind = got?.let { (k, n) -> if (k == "single" && (n ?: 0) >= 4) "ep" else k }.orEmpty()
        known[key] = kind
        runCatching { writeAtomic(knownFile, JSON.encodeToString(KINDS_SER, known.toMap())) }
        return kind.ifEmpty { null }
    }
}
