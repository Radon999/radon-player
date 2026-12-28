package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.io.File

/** Artists' pictures and album covers from Google's image search (with a key of yours, in
 *  Settings), else Genius, else Wikipedia; artists' bios from Wikipedia, else Genius. Each is
 *  looked for once and kept in pictures.json; the desktop does the same. Everything here blocks:
 *  call it from [Music.bg]. A service that can't be reached is skipped. */
object Pictures {
    @Serializable
    data class Artist(val image: String = "", val imageFrom: String = "", val bio: String = "", val bioFrom: String = "",
                      val bioUrl: String = "", val chosen: Boolean = false, val t: Double = 0.0, val v: Int = 0,
                      val failed: Boolean = false, val saved: String = "",   // saved: the picture's copy on the phone
                      val at: Double = 0.0,   // at: when you picked the picture (0: before that was noted, or not picked)
                      val bioV: Int = 0, val bioPick: String = "")   // the rule the bio was found by, and the bio you picked then (ArtistBioRules)

    /** A picture to pick from, and where it's from ("Google", "Genius", "Wikipedia"). */
    data class Choice(val url: String, val thumb: String, val from: String)

    @Serializable
    private data class Saved(val artists: Map<String, Artist> = emptyMap(), val covers: Map<String, String> = emptyMap())

    private const val RETRY = 14 * 86400   // an artist nothing was found for is looked for again after this long
    private const val RETRY_FAILED = 3600   // …or after this long, when Deezer didn't answer (rather than had nothing)
    const val V = 3   // 3: Deezer paced; the ones found with no picture before it are looked for again, once
    private val deezerGap = Any()
    private var deezerLast = 0L
    private const val WIKI_API = "https://en.wikipedia.org/w/api.php"
    private const val GENIUS_BLANK = "assets.genius.com/images/default_"   // Genius's grey placeholder
    private val MUSIC_WORDS = Regex("singer|band|music|rapper|group|producer|\\bdj\\b|composer|songwriter|duo|trio|artist|" +
        "vocalist|orchestra|ensemble|guitarist|pianist|drummer", RegexOption.IGNORE_CASE)
    private val ALBUM_WORDS = Regex("album|\\bep\\b|mixtape|soundtrack|compilation|record", RegexOption.IGNORE_CASE)

    /** The keys from Settings (google_key, google_cx). */
    internal var keys: () -> Map<String, String> = { Music.apiKeys }
    internal var fetch: (String, Map<String, String>) -> JsonElement = { url, h -> httpJson(url, h) }   // tests swap it
    private val artists = HashMap<String, Artist>()
    private val covers = HashMap<String, String>()
    private var untrusted: Set<String>? = null   // covers that can't be believed (untrustedCovers): worked out again after a change
    private var file: File? = null

    private var picsDir: File? = null   // where artists' pictures are kept on the phone (not looked up again)

    fun init(c: Ctx) {
        val f = File(appCtx(c).filesDir, "pictures.json")
        file = f
        picsDir = File(appCtx(c).filesDir, "artist-pics")
        SongCovers.init(c)
        CoverCache.init(c)
        Music.bg({ readText(f)?.let { runCatching { JSON.decodeFromString(Saved.serializer(), it) }.getOrNull() } }) { s, _ ->
            if (s != null) synchronized(this) { s.artists.forEach { (k, v) -> artists.putIfAbsent(k, v) }; s.covers.forEach { (k, v) -> covers.putIfAbsent(k, v) }; untrusted = null }
        }
    }

    private fun save() {
        val f = file ?: return
        val text = synchronized(this) { JSON.encodeToString(Saved.serializer(), Saved(artists.toMap(), covers.toMap())) }
        writeAtomic(f, text)
    }

    private fun <T> tried(what: String, work: () -> T): T? = try { work() } catch (e: Exception) {
        runCatching { logWarn("pictures: $what: $e") }   // (not on the JVM tests' fake Android)
        null
    }

    /** Waits its turn to ask Deezer: about nine a second at most, for everything that asks it (it allows fifty in five). */
    fun deezerPace() = synchronized(deezerGap) {
        val wait = deezerLast + 110 - System.currentTimeMillis()
        if (wait > 0) Thread.sleep(wait)
        deezerLast = System.currentTimeMillis()
    }

    // ---- the services ----
    /** Deezer's photo of the artist (no key needed), if one is named closely enough; its blank one isn't. */
    internal fun deezer(name: String): String? {
        val url = "https://api.deezer.com/search/artist?q=${enc(name)}&limit=5"
        // Paced, about nine a second (Deezer allows fifty in five): Most played's hundreds at once went over the
        // limit and came back empty, as if there were no picture. Still over it: an error, asked again soon.
        fun ask(): JsonElement { deezerPace(); return fetch(url, emptyMap()) }
        var res = ask()
        if (res["error"]["code"].long == 4L) { Thread.sleep(5000); res = ask() }
        if (res["error"] is kotlinx.serialization.json.JsonObject && res["data"] == null)
            throw java.io.IOException("Deezer: ${res["error"]["message"].str ?: "busy"}")
        val data = res["data"].list
            .sortedByDescending { similar(norm(it["name"].str), norm(name)) }
        val best = data.firstOrNull() ?: return null
        if (similar(norm(best["name"].str), norm(name)) <= 0.85) return null
        return (best["picture_xl"].str ?: best["picture_big"].str)?.takeIf { it.isNotEmpty() && "/artist//" !in it }
    }

    internal fun google(q: String, n: Int = 6): List<Choice> {
        val k = keys()
        val key = k["google_key"].orEmpty(); val cx = k["google_cx"].orEmpty()
        if (key.isEmpty() || cx.isEmpty()) return emptyList()
        val res = fetch("https://www.googleapis.com/customsearch/v1?key=${enc(key)}&cx=${enc(cx)}&q=${enc(q)}" +
            "&searchType=image&num=$n&imgSize=large&safe=active", emptyMap())
        return res["items"].list.mapNotNull { i ->
            val link = i["link"].str ?: return@mapNotNull null
            Choice(link, i.path("image", "thumbnailLink").str ?: link, "Google")
        }
    }

    private data class GeniusArtist(val id: Long, val name: String, val image: String, val url: String)

    private fun geniusArtists(q: String, n: Int): List<GeniusArtist> =
        fetch("https://genius.com/api/search/artist?q=${enc(q)}&per_page=$n", emptyMap())
            .path("response", "sections", 0, "hits").list.map { it["result"] }.filter { it["name"].str != null }.map { a ->
                val img = a["image_url"].str ?: ""
                GeniusArtist(a["id"].long ?: 0, a["name"].str ?: "", if (GENIUS_BLANK in img) "" else img, a["url"].str ?: "")
            }

    /** The artist of this very name on Genius (9.0.5: a name only close to it is someone else's, ArtistBioRules). */
    private fun geniusArtist(name: String): GeniusArtist? = geniusArtists(name, 10).firstOrNull { ArtistBioRules.same(name, it.name) }

    // ---- whose bio ----
    /** A bio to pick from: what's kept for it (ArtistBioRules), whose it is, its words, where it's from and its page. */
    data class Bio(val pick: String, val name: String, val text: String, val from: String, val url: String)

    /** The bio you picked for this artist, else the one of the Genius artist their songs are sorted with; "": found by itself. */
    internal var bioPick: (String) -> String = { n -> Prefs.text(ArtistBioRules.key(n)).ifEmpty { GeniusArtists.picked(n)?.let { ArtistBioRules.genius(it) } ?: "" } }
    /** Whether you picked it yourself. */
    fun bioIsPicked(name: String): Boolean = Prefs.text(ArtistBioRules.key(name)).isNotEmpty()

    /** (blocking) The bio picked ([pick]), or with nothing picked the one found by itself: Wikipedia's, else Genius's.
     *  null: there is none. A service that can't be reached is an error. */
    private fun bioOf(name: String, pick: String): Bio? {
        if (pick == ArtistBioRules.NONE) return null
        val (from, id) = ArtistBioRules.read(pick) ?: run {
            wikiArtist(name)?.takeIf { it.bio.isNotEmpty() }?.let { return Bio("", it.title, it.bio, "Wikipedia", it.url) }
            val g = geniusArtist(name)?.takeIf { it.id > 0 } ?: return null
            return geniusBio(g.id).takeIf { it.isNotEmpty() }?.let { Bio("", g.name, it, "Genius", g.url) }
        }
        if (from == "wiki") return wikiPages("titles=${enc(id)}").firstOrNull()?.let(::wikiPage)?.takeIf { it.bio.isNotEmpty() }?.let { Bio(pick, it.title, it.bio, "Wikipedia", it.url) }
        val a = fetch("https://genius.com/api/artists/${enc(id)}?text_format=plain", emptyMap()).path("response", "artist")
        val text = a.path("description", "plain").str?.trim().orEmpty()
        return if (text.isEmpty() || text == "?") null else Bio(pick, a["name"].str ?: name, text, "Genius", a["url"].str ?: "")
    }

    /** (blocking) An artist's kept bio read again if it's due: found by the looser rule before 9.0.5, or you (or your
     *  other device) picked another since. Whether it changed. Unreachable: what's kept stays. */
    fun checkBio(name: String): Boolean {
        val have = known(name) ?: return false
        val pick = runCatching { bioPick(name) }.getOrDefault("")
        if (!ArtistBioRules.again(have.bioV, have.bioPick, pick)) return false
        val b = try { bioOf(name, pick) } catch (e: Exception) { tried("bio") { throw e }; return false }
        synchronized(this) {
            val now = artists[norm(name)] ?: return false
            artists[norm(name)] = now.copy(bio = b?.text.orEmpty(), bioFrom = b?.from.orEmpty(), bioUrl = b?.url.orEmpty(), bioV = ArtistBioRules.V, bioPick = pick)
        }
        save()
        return true
    }

    /** (blocking) Bios to pick from for what's typed: Genius's artists and Wikipedia's musicians found for it, the ones of
     *  that very name first. Only ones that have a bio. */
    fun bioChoices(q: String): List<Bio> {
        val out = ArrayList<Bio>()
        for (p in tried("wikipedia") { wikiPages("generator=search&gsrsearch=${enc("$q musician")}&gsrlimit=5") }.orEmpty())
            if (p["pageprops"]["disambiguation"] == null && MUSIC_WORDS.containsMatchIn(about(p))) tried("wikipedia") { wikiPage(p) }?.takeIf { it.bio.isNotEmpty() }
                ?.let { out += Bio(ArtistBioRules.wikipedia(it.title), it.title, it.bio, "Wikipedia", it.url) }
        for (g in tried("genius") { geniusArtists(q, 10) }.orEmpty().filter { it.id > 0 }.sortedBy { !ArtistBioRules.same(q, it.name) }.take(8))
            tried("genius bio") { geniusBio(g.id) }?.takeIf { it.isNotEmpty() }?.let { out += Bio(ArtistBioRules.genius(g.id.toString()), g.name, it, "Genius", g.url) }
        return out.sortedBy { !ArtistBioRules.same(q, it.name) }
    }

    private fun geniusBio(id: Long): String {
        val text = fetch("https://genius.com/api/artists/$id?text_format=plain", emptyMap())
            .path("response", "artist", "description", "plain").str?.trim() ?: ""
        return if (text == "?") "" else text
    }

    private fun geniusCovers(artist: String, album: String): List<Choice> =
        fetch("https://genius.com/api/search/album?q=${enc("$artist $album")}&per_page=5", emptyMap())
            .path("response", "sections", 0, "hits").list.mapNotNull { h ->
                val r = h["result"]
                val img = r["cover_art_url"].str ?: ""
                val who = norm(r.path("artist", "name").str)
                if (img.isEmpty() || GENIUS_BLANK in img || who.startsWith("genius") ||   // its translations
                    similar(norm(bareTitle(r["name"].str ?: "")), norm(bareTitle(album))) < 0.6) null
                else Choice(img, r["cover_art_thumbnail_url"].str ?: img, "Genius")
            }

    private data class WikiPage(val bio: String, val image: String, val url: String, val title: String = "")

    private val WIKI_HDR = mapOf("User-Agent" to APP_UA)
    /** Wikipedia's articles for a search ("generator=search&…") or by name ("titles=…"), as it orders them. */
    private fun wikiPages(which: String): List<JsonElement> =
        fetch("$WIKI_API?action=query&format=json&$which" +
            "&prop=extracts%7Cpageimages%7Cpageprops&exintro=1&explaintext=1&exlimit=max&piprop=original" +
            "&ppprop=wikibase-shortdesc%7Cpage_image%7Cdisambiguation&redirects=1", WIKI_HDR)
            .path("query", "pages").obj?.values.orEmpty().sortedBy { it["index"].long ?: 99 }
    /** What an article is about, in a few words. */
    private fun about(p: JsonElement): String = p["pageprops"]["wikibase-shortdesc"].str ?: (p["extract"].str ?: "").take(200)
    private fun wikiPage(p: JsonElement): WikiPage {
        var image = p.path("original", "source").str ?: ""
        val file = p["pageprops"]["page_image"].str
        if (image.isEmpty() && file != null)   // a cover that isn't free: pageimages leaves it out
            image = fetch("$WIKI_API?action=query&format=json&prop=imageinfo&iiprop=url&titles=${enc("File:$file")}", WIKI_HDR)
                .path("query", "pages").obj?.values?.firstNotNullOfOrNull { it.path("imageinfo", 0, "url").str } ?: ""
        val t = p["title"].str ?: ""
        return WikiPage(wikiText(p["extract"].str ?: ""), image, "https://en.wikipedia.org/wiki/" + enc(t.replace(' ', '_')), t)
    }

    /** The article a search for q finds whose title is the one asked for (named) and whose short description has one of words. */
    private fun wikipedia(q: String, words: Regex, named: (String) -> Boolean): WikiPage? =
        wikiPages("generator=search&gsrsearch=${enc(q)}&gsrlimit=5").firstOrNull { p ->
            p["pageprops"]["disambiguation"] == null && named((p["title"].str ?: "").replace(Regex("\\s*\\([^)]*\\)$"), "")) && words.containsMatchIn(about(p))
        }?.let(::wikiPage)

    /** An article's opening without its pronunciation guides ("(BYURK; Icelandic: [pjœr̥k])"). */
    internal fun wikiText(text: String): String {
        val head = text.substringBefore("\n")
        val rest = if ("\n" in text) text.substringAfter("\n") else ""
        var cut = head
        repeat(2) { cut = Regex("\\s*\\((?:\\s|[^()]*[\\[/;])[^()]*\\)").find(cut)?.let { m -> cut.removeRange(m.range) } ?: cut }
        return (cut + if (rest.isNotEmpty()) "\n$rest" else "").replace(Regex("  +"), " ").trim()
    }

    private fun wikiArtist(name: String): WikiPage? {
        val named = { t: String -> ArtistBioRules.same(name, t) }
        return wikipedia("$name musician", MUSIC_WORDS, named) ?: wikipedia(name, MUSIC_WORDS, named)
    }

    private fun wikiAlbum(artist: String, album: String) = wikipedia("${bareTitle(album)} $artist album", ALBUM_WORDS) { similar(norm(it), norm(bareTitle(album))) >= 0.85 }

    // ---- what the app asks for ----
    /** The artist's picture kept on the phone (downloaded once, then shown from there): its file, or null. */
    fun keepOnPhone(name: String): File? {
        val dir = picsDir ?: return null
        val a = known(name) ?: return null
        if (a.saved.isNotEmpty() && File(a.saved).exists()) return File(a.saved)
        val url = a.image.takeIf { it.startsWith("http") } ?: return null
        val f = File(dir.apply { mkdirs() }, "${java.security.MessageDigest.getInstance("SHA-1")
            .digest("${norm(name)}|$url".toByteArray()).joinToString("") { "%02x".format(it) }.take(24)}.jpg")
        val bytes = runCatching { httpBytes(url) }.getOrNull()?.takeIf { it.size > 100 } ?: return null
        f.writeBytes(bytes)
        synchronized(this) { artists[norm(name)]?.let { if (it.image == url) artists[norm(name)] = it.copy(saved = f.path) } }
        save()
        return f
    }

    /** Forget the artists not in keep (names, normed), and delete their pictures kept on the phone. How many. */
    fun prune(keep: Set<String>): Int {
        val gone = synchronized(this) { artists.filterKeys { it !in keep }.also { g -> g.keys.forEach { artists.remove(it) } } }
        for (a in gone.values) {
            if (a.saved.isNotEmpty()) File(a.saved).delete()
            // (one you picked, copied in; one from your other device can be two artists')
            if (a.image.startsWith("/") && "/artists/" in a.image && synchronized(this) { artists.values.none { it.image == a.image } }) File(a.image).delete()
        }
        if (gone.isNotEmpty()) save()
        return gone.size
    }

    /** What's known of the artist, if it was looked up already (no network). */
    fun known(name: String): Artist? = synchronized(this) { artists[norm(name)] }

    /** Whether the artist's picture needn't be looked for (again): picked by you, found (since Deezer was
     *  asked), or not found lately. */
    fun settled(a: Artist?): Boolean = a != null && (a.chosen || (a.image.isNotEmpty() && a.v >= 2) ||
        (a.v >= V && now() - a.t < (if (a.failed) RETRY_FAILED else RETRY)))

    /** The artist's picture and bio ("" where none was found), looked up the first time. */
    fun artist(name: String, refresh: Boolean = false): Artist {
        val k = norm(name)
        val have = known(name)
        // (one looked for before Deezer was asked, and not picked by you: looked for again, once)
        if (have != null && !refresh && settled(have)) return have
        var out = Artist(t = now(), v = V)
        if (have?.chosen == true) out = out.copy(image = have.image, imageFrom = have.imageFrom, chosen = true, at = have.at)   // a picture you picked stays
        if (out.image.isEmpty()) {   // Deezer first: the artist's own photo; "Surfaces & Quinn XCII": Surfaces's, if the pair has none
            val lead = ownArtists(name).firstOrNull().orEmpty()
            for (n in listOf(name) + listOfNotNull(lead.takeIf { it.isNotEmpty() && norm(it) != k })) {
                val pic = try { deezer(n) } catch (e: Exception) {
                    tried("deezer") { throw e }
                    out = out.copy(failed = true); null
                } ?: continue
                out = out.copy(image = pic, imageFrom = "Deezer", failed = false); break
            }
        }
        if (out.image.isEmpty()) tried("google") { google("$name musician", 1) }?.firstOrNull()?.let { out = out.copy(image = it.url, imageFrom = "Google") }
        val genius = tried("genius") { geniusArtist(name) }
        if (out.image.isEmpty() && !genius?.image.isNullOrEmpty()) out = out.copy(image = genius!!.image, imageFrom = "Genius")
        val wiki = tried("wikipedia") { wikiArtist(name) }
        if (out.image.isEmpty() && !wiki?.image.isNullOrEmpty()) out = out.copy(image = wiki!!.image, imageFrom = "Wikipedia")
        // The bio you picked; else Wikipedia's, else Genius's. (Yours can't be had now: asked again when the page is next opened.)
        val pick = runCatching { bioPick(name) }.getOrDefault("")
        out = out.copy(bioV = ArtistBioRules.V, bioPick = pick)
        if (pick.isNotEmpty()) {
            val b = tried("bio picked") { listOf(bioOf(name, pick)) }
            if (b == null) out = out.copy(bioV = 0)
            b?.firstOrNull()?.let { out = out.copy(bio = it.text, bioFrom = it.from, bioUrl = it.url) }
        } else if (wiki != null && wiki.bio.isNotEmpty()) out = out.copy(bio = wiki.bio, bioFrom = "Wikipedia", bioUrl = wiki.url)
        else if (genius != null && genius.id > 0)
            tried("genius bio") { geniusBio(genius.id) }?.takeIf { it.isNotEmpty() }?.let { out = out.copy(bio = it, bioFrom = "Genius", bioUrl = genius.url) }
        synchronized(this) {
            val now = artists[k]
            // You picked one while this was being looked up: yours stays (the bio found comes along).
            if (now != null && now.chosen && !(have?.chosen == true && have.image == now.image))
                out = out.copy(image = now.image, imageFrom = now.imageFrom, chosen = true, saved = now.saved, at = now.at)
            artists[k] = out
        }
        save()
        return out
    }

    /** Pictures of the artist to pick from: Deezer's, Google's, Genius's and Wikipedia's. */
    fun artistChoices(name: String): List<Choice> {
        val out = ArrayList<Choice>()
        tried("deezer") { deezer(name) }?.let { out += Choice(it, it, "Deezer") }
        out += tried("google") { google("$name musician") }.orEmpty()
        tried("genius") { geniusArtist(name) }?.image?.takeIf { it.isNotEmpty() }?.let { out += Choice(it, it, "Genius") }
        tried("wikipedia") { wikiArtist(name) }?.image?.takeIf { it.isNotEmpty() }?.let { out += Choice(it, it, "Wikipedia") }
        return out.distinctBy { it.url }
    }

    /** Covers for artist's album to pick from: Google's, then Genius's, then Wikipedia's. */
    fun coverChoices(artistIn: String, albumIn: String): List<Choice> {
        // (searched for without its kind and signs: "Lone Survivor - EP" as Lone Survivor)
        // ("Artist / Album - EP" typed: split at its " - ", the album part is only its kind: all of it is the search)
        val kindOnly = albumIn.trim().lowercase() in setOf("ep", "e.p.", "single")
        val artist = if (kindOnly || artistIn.isBlank()) "" else coverWords(artistIn)
        // (anything in brackets left off too: "Nectar (Deluxe)" is looked for as Nectar)
        fun bare(s: String) = coverWords(s.replace(Regex("[(\\[][^)\\]]*[)\\]]"), " ")).ifBlank { coverWords(s) }
        val album = if (kindOnly) bare(artistIn) else bare(albumIn)
        val out = ArrayList(tried("google") { google("$artist ${bareTitle(album)} album cover") }.orEmpty())
        out += tried("genius") { geniusCovers(artist, album) }.orEmpty()
        tried("wikipedia") { wikiAlbum(artist, album) }?.image?.takeIf { it.isNotEmpty() }?.let { out += Choice(it, it, "Wikipedia") }
        return out.distinctBy { it.url }
    }

    /** Keep url (a web address or a file's) as the artist's picture. */
    fun chooseArtist(name: String, url: String, from: String = "you") {
        synchronized(this) { artists[norm(name)] = (artists[norm(name)] ?: Artist(t = now())).copy(image = url, imageFrom = from, chosen = true, saved = "", at = now()) }
        save()
    }

    // ---- the same pictures on your other device (Tags match: ArtistsMatch) ----

    /** What a picture from a file is sent under: made of the picture itself. One that came from the other device keeps
     *  the mark it came with (it is its file's name), so it is never sent back and forth. */
    private fun markOf(f: File): String = f.name.takeIf { it.startsWith("s-") }?.removePrefix("s-")?.substringBeforeLast('.')
        ?: java.security.MessageDigest.getInstance("SHA-1").digest(f.readBytes()).joinToString("") { "%02x".format(it) }.take(20)
    private fun asSent(a: Artist): Pair<ArtistPic, File?>? {
        if (a.image.isEmpty()) return null
        if (a.image.startsWith("http")) return ArtistPic(a.image, a.imageFrom, "", a.chosen, a.at) to null
        val f = File(a.image.removePrefix("file://")).takeIf { it.isFile && it.length() in 1..(8L shl 20) } ?: return null
        return ArtistPic("", a.imageFrom, runCatching { markOf(f) }.getOrNull() ?: return null, a.chosen, a.at) to f
    }

    /** (blocking) The artists' pictures as they go across, by artist ([norm]), with the file of one that is a file.
     *  all: every one shown here (the main device); else only the ones you picked. */
    fun toSend(all: Boolean): Map<String, Pair<ArtistPic, File?>> {
        val now = synchronized(this) { artists.toMap() }
        return now.filterValues { all || it.chosen }.mapNotNull { (k, a) -> asSent(a)?.let { k to it } }.toMap()
    }

    /** The marks of the pictures here that came from the other device (it needn't send them again). */
    fun marksHere(c: Ctx): List<String> = File(appCtx(c).filesDir, "artists").listFiles().orEmpty()
        .filter { it.name.startsWith("s-") }.map { markOf(it) }

    private fun putFile(f: File, b: ByteArray) {
        f.parentFile?.mkdirs()
        val part = File(f.path + ".part").apply { writeBytes(b) }   // (whole or not at all)
        if (!part.renameTo(f)) { f.writeBytes(b); part.delete() }
    }

    /** (blocking) The other device's pictures taken for the artists of yours (ArtistsMatchRules.take). bytes: a picture
     *  that came as a file, by its mark. How many artists got another picture. */
    fun takeSent(c: Ctx, theirs: Map<String, ArtistPic>, theyAreMain: Boolean, yours: Set<String>, bytes: (String) -> ByteArray?): Int {
        val dir = File(appCtx(c).filesDir, "artists")
        var n = 0; var any = false
        for ((k, p) in theirs) {
            if (k !in yours) continue
            val had = synchronized(this) { artists[k] }
            val mine = had?.let { asSent(it)?.first }
            if (!ArtistsMatchRules.take(p, mine, theyAreMain)) continue
            val image = if (p.pic.isEmpty()) p.url.takeIf { it.startsWith("http") } ?: continue else {
                if (p.pic.any { !it.isLetterOrDigit() }) continue   // (it becomes a file's name)
                val f = File(dir, "s-${p.pic}.jpg")
                if (!f.isFile) { val b = bytes(p.pic) ?: continue; putFile(f, b) }   // (not sent yet: at the next sync)
                f.path
            }
            synchronized(this) {
                if (artists[k] == had) {   // (you picked another just now: yours stays)
                    val same = had != null && had.image == image
                    artists[k] = (had ?: Artist(t = now())).copy(image = image, imageFrom = p.from, chosen = p.mine, at = p.at, v = V, failed = false,
                        saved = if (same) had!!.saved else "")
                    any = true; if (!same) n++
                }
            }
        }
        if (any) save()
        return n
    }

    /** An album's key for a cover you picked: its lead artist ("Quinn XCII & Jeremy Zucker" as Quinn XCII, so the
     *  album's songs with someone featured get it too) and its name without its edition (albumBase). */
    private fun lead(artist: String) = norm(artist.split(LEAD_SPLIT)[0])
    private val LEAD_SPLIT = Regex(",| & | x | feat\\.? | ft\\.? | featuring |(?-i: with )", RegexOption.IGNORE_CASE)   // (once: it was made for every row drawn)
    private fun coverKey(artist: String, album: String) = "${lead(artist)}||${albumBase(album)}"
    /** The key covers were picked under before 3.0.0: everything after " - " and in brackets left out, so "Mercury - Act 1"
     *  and "Mercury - Act 2" (and any album called Mercury) shared one. */
    private fun oldKey(artist: String, album: String) = "${lead(artist)}|${norm(bareTitle(album))}"

    /** The picture kept under key, unless it can't be believed: a file that's also the cover of another artist's other
     *  album (the PC app before this one kept every picked cover in one scratch file, so an album showed another artist's).
     *  A picture from one of your files is only shown for that artist's songs. Call it holding the lock. */
    private fun believed(key: String): String? {
        val url = covers[key] ?: return null
        val bad = untrusted ?: untrustedCovers(covers).also { untrusted = it }
        return url.takeIf { key !in bad }
    }

    /** The cover you picked for artist's album, or "". */
    fun cover(artist: String, album: String): String = synchronized(this) { believed(coverKey(artist, album)) ?: "" }

    /** A cover picked before 3.0.0 that may be this album's (or another album's with a name like it): shown only for
     *  songs with no cover of their own. "" if none. */
    fun oldCover(artist: String, album: String): String = synchronized(this) {
        if (covers.containsKey(coverKey(artist, album))) "" else believed(oldKey(artist, album)) ?: "" }

    fun chooseCover(artist: String, album: String, url: String) {
        synchronized(this) { covers[coverKey(artist, album)] = url; covers.remove(oldKey(artist, album)); untrusted = null }
        save()
    }

    // ---- the pictures you picked, for a backup (the ones the app looked up aren't in it: it finds those again) ----

    @Serializable
    private data class Picked(val artists: Map<String, String> = emptyMap(), val covers: Map<String, String> = emptyMap(),
                              val at: Map<String, Double> = emptyMap())   // at: when each artist's was picked
    private val PICTURE_KINDS = setOf("jpg", "jpeg", "png", "webp")

    /** The artists' pictures and the covers you picked yourself: a text (whose -> a web address, or "file:" and a name)
     *  and the files those names stand for. */
    fun picked(): Pair<String, Map<String, File>> {
        val files = LinkedHashMap<String, File>()
        fun one(v: String): String? {
            if (v.startsWith("http")) return v
            val f = File(v.removePrefix("file://"))
            if (!f.isFile || f.length() > (8L shl 20)) return null
            val name = "p${files.size}." + (f.extension.lowercase().takeIf { it in PICTURE_KINDS } ?: "jpg")
            files[name] = f
            return "file:$name"
        }
        val (a, c) = synchronized(this) { artists.filterValues { it.chosen && it.image.isNotEmpty() }.mapValues { it.value.image } to covers.toMap() }
        val at = synchronized(this) { a.keys.mapNotNull { k -> artists[k]?.at?.takeIf { it > 0 }?.let { k to it } }.toMap() }
        val out = Picked(a.mapNotNull { (k, v) -> one(v)?.let { k to it } }.toMap(), c.mapNotNull { (k, v) -> one(v)?.let { k to it } }.toMap(), at)
        return JSON.encodeToString(Picked.serializer(), out) to files
    }

    /** (blocking) A backup's picked pictures put back: its files copied into the app, each picture given to its artist
     *  or album again. One you picked here since, for the same artist or album, is replaced by the backup's. How many. */
    fun takePicked(c: Ctx, text: String, files: Map<String, ByteArray>): Int {
        val got = runCatching { JSON.decodeFromString(Picked.serializer(), text) }.getOrNull() ?: return 0
        val dir = File(appCtx(c).filesDir, "artists").apply { mkdirs() }
        val put = HashMap<String, String>()
        fun one(v: String): String? {
            if (v.startsWith("http")) return v
            val name = v.removePrefix("file:")
            put[name]?.let { return it }
            val bytes = files[name] ?: return null
            val ext = name.substringAfterLast('.', "jpg").takeIf { it in PICTURE_KINDS } ?: "jpg"
            return runCatching { File(dir, "${randomHex(8)}.$ext").apply { writeBytes(bytes) }.path }.getOrNull()?.also { put[name] = it }
        }
        var n = 0
        val a = got.artists.mapNotNull { (k, v) -> one(v)?.let { k to it } }
        val cv = got.covers.mapNotNull { (k, v) -> one(v)?.let { k to it } }
        synchronized(this) {
            for ((k, url) in a) { artists[k] = (artists[k] ?: Artist(t = now())).copy(image = url, imageFrom = "you", chosen = true, saved = "", at = got.at[k] ?: 0.0); n++ }
            for ((k, url) in cv) { covers[k] = url; n++ }
            untrusted = null
        }
        if (n > 0) save()
        return n
    }
}

/** Covers for songs that aren't yours (Most played, an artist's page: ones only Last.fm or your history knows, demos):
 *  looked for once on the service the song came from (else the one you use), then Deezer, Last.fm and iTunes, and the
 *  address found remembered in song-covers.json, so it's never looked up again. Nothing found: the artist's picture
 *  stands in ([fallback]). Everything here but [known], [settled] and [fallback] blocks: call it off the main thread. */
object SongCovers {
    @Serializable
    private data class Found(val url: String = "", val t: Double = 0.0, val failed: Boolean = false, val v: Int = 0)
    private const val V = 2   // 2: a song nothing was found for before is looked for again, once (the search asks plainly first now)
    @Serializable
    private data class Saved(val songs: Map<String, Found> = emptyMap(), val albums: Map<String, Found> = emptyMap())

    private const val RETRY = 3 * 86400   // nothing found: looked for again after this long
    private const val RETRY_FAILED = 600   // …or after this long, when a service couldn't be reached
    private val found = HashMap<String, Found>()
    private val albums = HashMap<String, Found>()   // an album's cover, by service, artist and name ([ofAlbum])
    private var file: File? = null
    private var dirty = 0

    internal var fetch: (String, Map<String, String>) -> JsonElement = { url, h -> httpJson(url, h) }   // tests swap it
    /** The song's cover from a service of yours (the one it came from, else the one you use), or null. Tests swap it. */
    internal var fromService: (Track) -> String? = { t -> serviceCover(t) }
    /** Last.fm's track.getInfo for the song (null without a Last.fm key). Tests swap it. */
    internal var lastFmInfo: (String, String) -> JsonElement? = { artist, title ->
        if (LastFm.key.isEmpty()) null
        else try { LastFm.call("track.getInfo", params = mapOf("artist" to artist, "track" to title, "autocorrect" to 1)) }
        catch (e: LastFmError) { if (e.code == 6) null else throw e }   // 6: Last.fm doesn't know the song
    }

    fun init(c: Ctx) {
        val f = File(appCtx(c).filesDir, "song-covers.json")
        file = f
        Music.bg({ readText(f)?.let { runCatching { JSON.decodeFromString(Saved.serializer(), it) }.getOrNull() } }) { s, _ ->
            if (s != null) synchronized(this) { s.songs.forEach { (k, v) -> found.putIfAbsent(k, v) }; s.albums.forEach { (k, v) -> albums.putIfAbsent(k, v) } }
        }
    }

    private fun save() {
        val f = file ?: return
        val text = synchronized(this) { dirty = 0; JSON.encodeToString(Saved.serializer(), Saved(found.toMap(), albums.toMap())) }
        writeAtomic(f, text)
    }

    private fun key(title: String, artist: String) = songPickKey(title, artist)

    /** The cover found for the song before ("" if none yet): no network. */
    fun known(title: String, artist: String): String = synchronized(this) { found[key(title, artist)]?.url ?: "" }

    /** The address found for the song doesn't open any more: forgotten, so it's looked up anew. */
    fun forget(title: String, artist: String) { synchronized(this) { if (found.remove(key(title, artist)) != null) dirty++ } }

    /** Whether the song needn't be looked up (again): found, or nothing found lately. */
    fun settled(title: String, artist: String): Boolean = synchronized(this) {
        val f = found[key(title, artist)] ?: return false
        f.url.isNotEmpty() || (f.v >= V && now() - f.t < (if (f.failed) RETRY_FAILED else RETRY))
    }

    /** What stands in for a song nothing was found for (a demo, an unreleased song): its artist's picture, the
     *  lead artist's when the pair has none; "" if there's none, or the song hasn't been looked up yet. */
    fun fallback(title: String, artist: String): String {
        if (!settled(title, artist) || known(title, artist).isNotEmpty()) return ""
        for (n in listOf(artist) + ownArtists(artist)) {
            val a = Pictures.known(n) ?: continue
            a.saved.takeIf { it.isNotEmpty() && File(it).exists() }?.let { return it }
            if (a.image.isNotEmpty()) return a.image
        }
        return ""
    }

    /** The song's cover: the one found, else the artist's picture standing in, else "". No network. */
    fun shown(title: String, artist: String): String = known(title, artist).ifEmpty { fallback(title, artist) }

    /** (blocking) Look the song's cover up, once: its address, or "" if nothing has one. */
    fun look(t: Track): String {
        if (settled(t.title, t.artist)) return known(t.title, t.artist)
        var failed = false
        fun <T> ask(what: String, work: () -> T?): T? = try { work() } catch (e: Exception) {
            failed = true
            runCatching { logWarn("song covers: $what: $e") }
            null
        }
        // Deezer first: it needs no sign-in, answers quickly and has most songs; then the service the song is from
        val url = ask("deezer") { deezer(t) }?.takeIf { it.isNotEmpty() }
            ?: ask("service") { fromService(t) }?.takeIf { it.isNotEmpty() }
            ?: ask("last.fm") { lastFm(t) }?.takeIf { it.isNotEmpty() }
            ?: ask("itunes") { itunes(t) }?.takeIf { it.isNotEmpty() }
            ?: ask("genius") { genius(t) }?.takeIf { it.isNotEmpty() }   // last: it has songs no shop sells (demos, unreleased)
            ?: ""
        val n = synchronized(this) {
            found[key(t.title, t.artist)] = Found(url, now(), failed = url.isEmpty() && failed, v = V)
            ++dirty
        }
        // Saved when one's found, else every few (an artist's page looks up dozens at once), and by [flush].
        if (url.isNotEmpty() || n >= 5) save()
        return url
    }

    /** (blocking; 9.1.7) The cover of the artist's album of this name on Deezer or Genius ([genius]): its address, "" when
     *  it isn't there, null when the service couldn't be asked. Kept, as the songs' are. */
    fun ofAlbum(artist: String, album: String, genius: Boolean): String? {
        val who = lead(artist)
        val k = (if (genius) "genius|" else "deezer|") + norm(who) + "|" + album.trim().lowercase()
        synchronized(this) { albums[k] }?.let { if (it.url.isNotEmpty() || now() - it.t < RETRY) return it.url }
        val url = try { if (genius) geniusAlbum(who, album) else deezerAlbum(who, album) } catch (e: Exception) {
            runCatching { logWarn("album covers: $e") }
            return null
        }
        synchronized(this) { albums[k] = Found(url, now(), v = V) }
        save()
        return url
    }

    private fun deezerAlbum(who: String, album: String): String {
        val name = album.replace("\"", "")
        for (q in listOf("artist:\"$who\" album:\"$name\"", "$who $name")) {
            Pictures.deezerPace()
            val res = fetch("https://api.deezer.com/search/album?q=${enc(q)}&limit=15", emptyMap())
            if (res["error"] is kotlinx.serialization.json.JsonObject && res["data"] == null)
                throw java.io.IOException("Deezer: ${res["error"]["message"].str ?: "busy"}")
            AlbumCoverRules.pick(who, album, res["data"].list.map { d ->
                AlbumCoverRules.Found(d["title"].str ?: "", d.path("artist", "name").str ?: "", d["cover_xl"].str ?: d["cover_big"].str ?: "") })?.let { return it }
        }
        return ""
    }

    private fun geniusAlbum(who: String, album: String): String =
        AlbumCoverRules.pick(who, album, fetch("https://genius.com/api/search/album?q=${enc("$who $album")}&per_page=10", emptyMap())
            .path("response", "sections", 0, "hits").list.map { h -> val r = h["result"]
                AlbumCoverRules.Found(r["name"].str ?: "", r.path("artist", "name").str ?: "", r["cover_art_url"].str ?: "") }) ?: ""

    /** (blocking) Save what's been looked up and not saved yet. */
    fun flush() { if (synchronized(this) { dirty } > 0) save() }

    private fun lead(artist: String) = ownArtists(artist).firstOrNull() ?: artist

    /** Deezer's search (no key needed): the song's album's cover. */
    internal fun deezer(t: Track): String {
        val who = lead(t.artist)
        // Asked plainly first ("artist song"): the exact form (artist:"…" track:"…") finds far fewer songs
        for (q in listOf("$who ${bareTitle(t.title)}", "artist:\"$who\" track:\"${t.title}\"")) {
            Pictures.deezerPace()
            val res = fetch("https://api.deezer.com/search/track?q=${enc(q)}&limit=10", emptyMap())
            if (res["error"] is kotlinx.serialization.json.JsonObject && res["data"] == null)
                throw java.io.IOException("Deezer: ${res["error"]["message"].str ?: "busy"}")
            val hit = bestCover(t.title, t.artist, t.album, res["data"].list.map { d ->
                listOf(d["title"].str, d.path("artist", "name").str, d.path("album", "title").str,
                    d.path("album", "cover_xl").str ?: d.path("album", "cover_big").str)
            })
            if (hit.isNotEmpty()) return hit
        }
        return ""
    }

    /** Last.fm's track.getInfo: the biggest picture of the song's album (not its grey star). */
    internal fun lastFm(t: Track): String {
        val res = lastFmInfo(lead(t.artist), t.title) ?: return ""
        val tr = res["track"]
        if (coverFit(t.title, t.artist, tr["name"].str, tr.path("artist", "name").str) == 0) return ""
        return tr.path("album", "image").list.mapNotNull { it["#text"].str }
            .lastOrNull { it.isNotEmpty() && LASTFM_BLANK !in it } ?: ""
    }

    /** Genius's song search (no key needed): the song's own picture there. Not its grey placeholder, and not one of
     *  Genius's translation pages. */
    internal fun genius(t: Track): String {
        val res = fetch("https://genius.com/api/search/song?q=${enc("${lead(t.artist)} ${bareTitle(t.title)}")}&per_page=8", emptyMap())
        return bestCover(t.title, t.artist, t.album, res.path("response", "sections", 0, "hits").list.mapNotNull { h ->
            val r = h["result"]
            val who = r.path("primary_artist", "name").str ?: return@mapNotNull null
            val pic = r["song_art_image_url"].str?.takeIf { it.isNotEmpty() && "assets.genius.com/images/default_" !in it } ?: return@mapNotNull null
            if (who.lowercase().startsWith("genius")) null else listOf(r["title"].str, who, "", pic)
        })
    }

    /** Apple's iTunes search (no key needed): the song's cover, made 600×600. */
    internal fun itunes(t: Track): String {
        val res = fetch("https://itunes.apple.com/search?term=${enc("${lead(t.artist)} ${bareTitle(t.title)}")}" +
            "&media=music&entity=song&limit=10", emptyMap())
        return bestCover(t.title, t.artist, t.album, res["results"].list.map { r ->
            listOf(r["trackName"].str, r["artistName"].str, r["collectionName"].str, r["artworkUrl100"].str)
        }).let { if (it.isEmpty()) it else itunesBig(it) }
    }

    /** The song on the service it came from (else the one you use): its cover, the one on the same album first. */
    private fun serviceCover(t: Track): String? {
        val keys = listOf(t.source, Music.source).filter { it != "file" && it != "lastfm" }.distinct()
        for (k in keys) {
            val src = Music.sources[k] ?: continue
            if (k in setOf("tidal", "spotify") && !src.signedIn) continue
            val hits = src.search("${lead(t.artist)} ${t.title}")
            val hit = bestCover(t.title, t.artist, t.album, hits.map { listOf(it.title, it.artist, it.album, it.thumb) })
            if (hit.isNotEmpty()) return sizedThumb(hit, 640)
        }
        return null
    }
}

/** Pictures from the web kept on disk after their first load (the PC's covers and artists' pictures, the lock screen's
 *  cover on both), so they're shown from there and never downloaded again. The phone's screens have Coil's own disk cache. */
object CoverCache {
    private const val MAX = 512L * 1024 * 1024   // the oldest ones go past this
    @Volatile private var dir: File? = null

    fun init(c: Ctx) {
        dir = File(appCtx(c).cacheDir, "cover-cache")
        Music.bg({ trim() })
    }

    private fun fileFor(url: String): File? = dir?.let { d ->
        File(d, java.security.MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) } + ".img")
    }

    /** The kept copy of url, or null (not loaded yet). */
    fun local(url: String): File? = fileFor(url)?.takeIf { it.isFile && it.length() > 0 }

    /** (blocking) url's picture: the kept copy, else fetched with get (and kept). */
    fun bytes(url: String, get: (String) -> ByteArray?): ByteArray? {
        local(url)?.let { f -> runCatching { f.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it } }
        val b = get(url)?.takeIf { it.size > 100 } ?: return null
        fileFor(url)?.let { f -> runCatching {
            f.parentFile?.mkdirs()
            val tmp = File(f.path + "." + Thread.currentThread().id + ".part")
            tmp.writeBytes(b)
            if (!tmp.renameTo(f)) tmp.delete()
        } }
        return b
    }

    /** Keep url's picture on disk in the background (a web address only; already kept: nothing to do). */
    fun keepLater(url: String) {
        if (!url.startsWith("http") || dir == null || local(url) != null) return
        Music.bg({ bytes(url) { u -> httpBytes(u) } })
    }

    /** The oldest pictures deleted while there are more than [MAX] bytes of them. */
    fun trim() {
        val files = dir?.listFiles()?.filter { it.isFile } ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= MAX * 9 / 10) break
            total -= f.length()
            f.delete()
        }
    }
}
