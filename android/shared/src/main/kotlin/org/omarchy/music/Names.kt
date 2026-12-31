package org.omarchy.music

import java.text.Normalizer

// Names of songs, artists and albums, tidied and compared: the same on the phone and the PC (the desktop's norm,
// clean_title, similar, album_edition, is_single, album_kind, is_ep and strip_live). Shared by every app.

private val NON_WORD = Regex("[^\\w\\s]")
private val SPACES = Regex("\\s+")

private fun squash(s: String) = s.split(SPACES).filter { it.isNotEmpty() }.joinToString(" ")

/** What a name comes to, worked out once and kept: the same titles, artists and albums are asked about over and over
 *  (every comparison of a sort, every row of a list, every play added up), and each answer takes a few regexes. Sorting
 *  a 3,000-song playlist by title worked the same names out a few hundred thousand times, on the screen's own thread.
 *  Emptied when it gets big (the names in use come straight back). */
internal class Memo<K : Any, V : Any>(private val cap: Int) {
    private val kept = java.util.concurrent.ConcurrentHashMap<K, V>()
    fun of(k: K, make: () -> V): V {
        kept[k]?.let { return it }
        if (kept.size > cap) kept.clear()
        return make().also { kept[k] = it }
    }
    fun clear() = kept.clear()
}
private val NORMS = Memo<String, String>(200_000)
private val CLEAN_TITLES = Memo<String, String>(100_000)
private val ALBUM_BASES = Memo<String, String>(50_000)
private val SEARCH_TEXTS = Memo<String, Pair<String, String>>(100_000)

/** Lowercase letters and digits only, accents dropped: for comparing names across services. */
fun norm(s: String?): String {
    val text = s ?: ""
    if (text.isEmpty()) return ""
    return NORMS.of(text) {
        val ascii = Normalizer.normalize(text, Normalizer.Form.NFKD).filter { it.code < 128 }.ifEmpty { text }
        squash(NON_WORD.replace(ascii.lowercase(), " "))
    }
}

/** Text as searches compare it: [norm] (no commas, dots or other symbols, any case or accent), with an apostrophe
 *  joining its word ("Don't" is "dont"), so what's typed matches with or without them. */
fun searchNorm(s: String?): String = norm((s ?: "").replace(APOSTROPHES, ""))
private val APOSTROPHES = Regex("['’‘`´]")   // (built once: every row is matched against a search as you type)

/** The words of a search. */
fun searchWords(q: String): List<String> = searchNorm(q).split(" ").filter { it.isNotEmpty() }

/** Whether every word of a search is in text, with or without the spaces symbols left ("heysoul" finds "Hey, Soul"). */
fun searchHit(words: List<String>, text: String): Boolean {
    // (a row's text is tidied once and kept: it was tidied again for every row at every letter typed)
    val (t, tight) = SEARCH_TEXTS.of(text) { searchNorm(text).let { it to it.replace(" ", "") } }
    return words.all { it in t || it in tight }
}

private val NOISE_BRACKETS = Regex(
    "[(\\[][^)\\]]*\\b(official|video|audio|lyrics?|visuali[sz]er|hd|4k|mv|remaster(ed)?|feat|ft|with" +
        "|original|album version|explicit|clean|single version)\\b[^)\\]]*[)\\]]"
)
// "Song - Clean", "Song - Explicit Version": the clean or explicit version is the same song (its plays together)
private val VERSION_DASH = Regex("\\s[-–]\\s(explicit|clean|edited|censored|uncensored|dirty)( version| edit)?\\s*$")
private val VERSION_BRACKETS = Regex("[(\\[]\\s*(edited|censored|uncensored|dirty)( version| edit)?\\s*[)\\]]")
private val NOISE_DASH = Regex("\\s[-–]\\s[^-–]*\\b(official|video|audio|lyrics?|remaster(ed)?)\\b.*$")
private val FEAT_TAIL = Regex("\\b(feat|ft)\\b\\.?\\s.*$")
// No Unicode flag ("?U"): Android's ICU regex rejects it, and its \b knows Unicode letters anyway.
private val FEATURING = Regex("\\b(?:feat|ft|with)\\b\\.?\\s*([^)\\]]+)", RegexOption.IGNORE_CASE)

private const val IN_BRACKETS = "[^()\\[\\]]*(?:[(\\[][^()\\[\\]]*[)\\]][^()\\[\\]]*)*[)\\]]"
private val FEAT_BRACKETS = Regex("\\s*[(\\[]\\s*(?:feat|ft|featuring)\\b\\.?$IN_BRACKETS", RegexOption.IGNORE_CASE)
// "(with Juice WRLD)" is a credit; "(With You)", "(with my friends)" are the title's own words
private val WITH_BRACKETS = Regex("\\s*[(\\[]\\s*with\\s+(?!(?:You|Your|U|Me|My|Myself|Us|Love|No|Or|Out)\\b)(?=[\\p{Lu}\\p{N}])$IN_BRACKETS")
private val FEAT_LOOSE = Regex("\\s+(?:[-–]\\s+)?(?:feat\\.?|ft\\.?|featuring)\\s+[^(\\[]*", RegexOption.IGNORE_CASE)

/** (9.2.6, the owner's: "just mention the main artist and not the feature") A song's title as the DJ says it: without who is
 *  featured on it. A song put under its featured artist's name was "Song featuring X" by X. */
fun saidTitle(title: String): String = title.replace(FEAT_BRACKETS, "").replace(WITH_BRACKETS, "").replace(FEAT_LOOSE, " ").trim().ifEmpty { title }

/** The same in a line of the DJ's: in brackets anywhere, and in a “title”. */
fun withoutFeatures(line: String): String = line.replace(Regex("“([^”]*)”")) { "“" + saidTitle(it.groupValues[1]) + "”" }.replace(FEAT_BRACKETS, "").replace(WITH_BRACKETS, "")

/** A title without what YouTube adds: (Official Video), feat. credits, remaster notes, punctuation. */
fun cleanTitle(s: String): String = if (s.isEmpty()) "" else CLEAN_TITLES.of(s) {
    var t = Censored.plain(s.lowercase())   // "F**k" is "Fuck": a censored copy is the same song
    t = NOISE_BRACKETS.replace(t, " ")
    t = NOISE_DASH.replace(t, " ")
    t = VERSION_DASH.replace(t, " ")
    t = VERSION_BRACKETS.replace(t, " ")
    t = FEAT_TAIL.replace(t, " ")
    squash(NON_WORD.replace(t, " "))
}

/** A release's name (or anything typed) as a cover search should send it: its kind left off ("Lone Survivor - EP",
 *  "Talk (Single)", "Nectar EP" as Lone Survivor, Talk, Nectar) and signs (slashes, dashes, colons…) made spaces; the
 *  words themselves, apostrophes and ampersands kept. Searches found nothing with them in. */
fun coverWords(s: String): String {
    val ic = RegexOption.IGNORE_CASE
    // Brackets holding only its kind and/or a year: "(EP)", "[2013]", "(EP, 2013)", "(Single)"
    var t = " " + s + " "
    t = t.replace(Regex("[(\\[][^)\\]]*[)\\]]")) { m ->
        if (Regex("^[(\\[][\\s,.\\-]*((ep|e\\.p\\.|single|(19|20)\\d\\d)[\\s,.\\-]*)+[)\\]]$", ic).matches(m.value)) " " else m.value }
    // "EP" (or "E.P.") as a word anywhere: "Lone Survivor EP 2013"
    t = t.replace(Regex("(?<=[\\s\\-–—/_:])(ep|e\\.p\\.)(?=[\\s\\-–—/_:,.)]|$)", ic), " ")
    // …and at the end, a year and "Single" ("… 2013", "… - Single", "… - 2019")
    repeat(3) { t = t.replace(Regex("[\\s\\-–—/_:,]+((19|20)\\d\\d|single)[\\s.]*$", ic), " ") }
    t = t.replace(Regex("[^\\p{L}\\p{N}'’&]+"), " ")
    return t.trim().replace(Regex("\\s+"), " ").ifEmpty { s.trim() }
}

/** Just the song's name: no brackets, nothing after " - ". */
fun bareTitle(s: String) = cleanTitle(Regex("[(\\[][^)\\]]*[)\\]]|\\s[-–]\\s.*$").replace(s, " "))

/** An album's name for telling albums apart: its edition left out ("Nectar (Deluxe Edition)", "Nectar - EP" are Nectar),
 *  but not the rest of it ("Mercury - Act 1", "Mercury - Act 2" and "Loom - Sessions" are each their own album). */
fun albumBase(s: String): String = if (s.isEmpty()) "" else ALBUM_BASES.of(s) { albumBaseNow(s) }
private fun albumBaseNow(s: String): String {
    var t = s.lowercase()
    t = ALBUM_EDITION_BRACKETS.replace(t, " ")
    t = ALBUM_EDITION_DASH.replace(t, " ")
    // …after a colon ("Night Visions: 10th Anniversary Edition"), or just at its end ("Night Visions Deluxe Edition",
    // "Night Visions Expanded"): every edition of an album is the one album, so a new edition keeps the plays of the old
    t = ALBUM_EDITION_COLON.replace(t, " ")
    t = ALBUM_EDITION_END.replace(t, "")
    // A name of only signs ("÷ (Deluxe)", "= (Tour Edition)", "+"): the signs themselves, so it stays one album.
    return norm(cleanTitle(t)).ifEmpty { t.trim().replace(Regex("\\s+"), " ") }
}
private val ALBUM_EDITION_WORDS = "deluxe|edition|expanded|remaster(ed)?|anniversary|bonus|explicit|clean|version|extended|complete|special|collector'?s?|super|reissue"
private val ALBUM_EDITION_BRACKETS = Regex("[(\\[][^)\\]]*\\b($ALBUM_EDITION_WORDS)\\b[^)\\]]*[)\\]]")
private val ALBUM_EDITION_DASH = Regex("\\s[-–]\\s(ep|single|[^-–]*\\b($ALBUM_EDITION_WORDS)\\b[^-–]*)\\s*$")
private val ALBUM_EDITION_COLON = Regex(":\\s[^:]*\\b($ALBUM_EDITION_WORDS)\\b[^:]*$")
// (only after another word: an album called "Deluxe" stays itself)
private val ALBUM_EDITION_END_ANY by lazy { Regex(ALBUM_EDITION_END.pattern, RegexOption.IGNORE_CASE) }
private val ALBUM_EDITION_END = Regex("(?<=\\S)\\s+((\\d+(st|nd|rd|th)|\\d+\\s?year|super|tour|platinum|gold|expanded|special|complete|collector'?s?)\\s+)*" +
    "(deluxe|expanded|anniversary|remaster(ed)?|special|complete|platinum|collector'?s?|reissue)(\\s+(edition|version|reissue|remaster(ed)?))?\\s*$")

/** Artists credited in a title: "Song (feat. A & B)" -> {a, b}. */
fun featured(title: String): Set<String> {
    val m = FEATURING.find(title) ?: return emptySet()
    return artistNames(listOf(m.groupValues[1]))
}

/** Each artist in names, lowercased; splits "A, B & C" and drops "- Topic". */
fun artistNames(names: Iterable<String>): Set<String> {
    val out = linkedSetOf<String>()
    for (n0 in names) {
        val n = Regex("\\s*-\\s*topic$|vevo$").replace(n0.lowercase().trim(), "")
        for (part in WholeArtists.split(n) { it.split(Regex(",|&|\\bx\\b|\\band\\b|\\bfeat\\b\\.?|\\bft\\b\\.?")) }) {
            val p = squash(NON_WORD.replace(part, " "))
            if (p.isNotEmpty()) out += p
        }
    }
    return out
}

/** The artists in a credit, as written: "A, B feat. C" -> [A, B, C]. "A & B" may be a
 *  duo's name, so it is offered whole and as each of them. */
fun splitArtists(text: String?): List<String> {
    val out = linkedSetOf<String>()
    // (a name that stays whole, "Tyler, The Creator", is never cut: WholeArtists)
    for (part0 in WholeArtists.split(text ?: "") { it.split(SPLIT_ARTISTS) }) {
        val part = part0.trim()
        if (part.isEmpty() || part.lowercase() == "unknown artist") continue
        out += part
        if (" & " in part) part.split(" & ").map { it.trim() }.filter { it.isNotEmpty() }.forEach { out += it }
    }
    return out.toList()
}

/** A credit cut at its commas and "feat."s, a name that stays whole in one piece ("A & B" is one piece). */
fun creditPieces(text: String?): List<String> = WholeArtists.split(text ?: "") { it.split(SPLIT_ARTISTS) }.map { it.trim() }.filter { it.isNotEmpty() }

/** Whether a credit is of more than one artist: "Cavetown, beabadoobee", "A feat. B", "A & B" (not a band named so,
 *  "Mumford & Sons", nor a name that stays whole, "Tyler, The Creator"). */
fun creditsSeveral(text: String?): Boolean =
    creditPieces(text).size > 1 || ownArtists(text).size > 1

/** Whether a credit names the artist: the whole credit ("Tyler, The Creator", "Earth, Wind & Fire"), or one of
 *  its artists by either way of telling them apart. */
fun creditNames(credit: String?, artist: String): Boolean {
    val n = norm(artist)
    if (n.isEmpty()) return false
    return norm(credit.orEmpty()) == n || splitArtists(credit).any { norm(it) == n } || ownArtists(credit).any { norm(it) == n }
}

private val SPLIT_ARTISTS = Regex("(?i),\\s*|\\s+(?:feat\\.?|ft\\.?|featuring|(?-i:with))\\s+")

fun hasWord(text: String, word: String) = Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(text)

/** difflib.SequenceMatcher(None, a, b).ratio(), the measure the desktop app matches songs with. */
fun similar(a: String, b: String): Double {
    if (a.isEmpty() && b.isEmpty()) return 1.0
    val b2j = HashMap<Char, MutableList<Int>>()
    b.forEachIndexed { j, c -> b2j.getOrPut(c) { mutableListOf() } += j }
    var matches = 0
    val stack = ArrayDeque<IntArray>().apply { add(intArrayOf(0, a.length, 0, b.length)) }
    while (stack.isNotEmpty()) {
        val (alo, ahi, blo, bhi) = stack.removeLast().let { listOf(it[0], it[1], it[2], it[3]) }
        var besti = alo
        var bestj = blo
        var bestsize = 0
        var j2len = HashMap<Int, Int>()
        for (i in alo until ahi) {
            val newj2len = HashMap<Int, Int>()
            for (j in b2j[a[i]] ?: emptyList()) {
                if (j < blo) continue
                if (j >= bhi) break
                val k = (j2len[j - 1] ?: 0) + 1
                newj2len[j] = k
                if (k > bestsize) {
                    besti = i - k + 1
                    bestj = j - k + 1
                    bestsize = k
                }
            }
            j2len = newj2len
        }
        if (bestsize > 0) {
            matches += bestsize
            if (alo < besti && blo < bestj) stack.add(intArrayOf(alo, besti, blo, bestj))
            if (besti + bestsize < ahi && bestj + bestsize < bhi)
                stack.add(intArrayOf(besti + bestsize, ahi, bestj + bestsize, bhi))
        }
    }
    return 2.0 * matches / (a.length + b.length)
}

private val EDITION_END = Regex("\\s*(?:[(\\[]\\s*([^)\\]]{1,60}?)\\s*[)\\]]|\\s[-–:]\\s*([^-–:()\\[\\]]{1,60}?))\\s*$")
private val EDITION_WORDS = Regex("^(?:the\\s+)?(?:[\\w']+\\s+){0,2}(?:deluxe|extended|anniversary|edition|expanded|remaster(?:ed)?|reissue)(?:\\s+[\\w']+){0,2}$", RegexOption.IGNORE_CASE)   // "Full Moon Edition": any edition
private val SESSIONS = Regex("\\bsessions?\\b", RegexOption.IGNORE_CASE)

/** (the album's name without its edition, the edition) — ("Persona", "Extended") — or (album, ""). */
fun albumEdition(album: String): Pair<String, String> {
    val a = album.trim()
    // (one at its very end, no brackets or dash: "Night Visions Deluxe Edition" is Night Visions, "Deluxe Edition")
    val m = EDITION_END.find(a) ?: return ALBUM_EDITION_END_ANY.find(a)?.let { e ->
        val base = a.substring(0, e.range.first).trim().trimEnd(':', '-', '–').trim()
        if (base.isNotEmpty()) base to e.value.trim() else null } ?: (a to "")
    val inner = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
    val base = a.substring(0, m.range.first).trim()
    return if (EDITION_WORDS.matches(inner) && !SESSIONS.containsMatchIn(inner) && base.isNotEmpty()) base to inner else a to ""
}

private val SINGLE_END = Regex("\\bsingles?\\b", RegexOption.IGNORE_CASE)   // "Talk - Single", "RUN (Single)", "Singles Collection": the word anywhere

/** An album that's a single: named for its song ("Song", "Song - Single"), or called a single. */
fun isSingle(album: String, title: String): Boolean {
    val a = album.trim()
    if (a.isEmpty()) return false
    if (SINGLE_END.containsMatchIn(a)) return true
    return title.isNotBlank() && norm(cleanTitle(a)) == norm(cleanTitle(title))
}

fun albumKind(album: String, title: String = ""): Int {
    val name = album.trim()
    return when {
        isSingle(name, title) -> 0
        Regex("(?:^|[\\s(\\[-])EP\\b").containsMatchIn(name) -> 1
        Regex("\\bsessions?\\b|\\bgreatest hits\\b|\\bbest of\\b", RegexOption.IGNORE_CASE).containsMatchIn(name) -> 1
        albumEdition(name).second.isNotEmpty() -> 3
        else -> 2
    }
}

private val PART_END = Regex("\\s*(?:[:,(\\[]|\\s[-–])?\\s*\\b(?:pt\\.?|part)\\s*(\\d+|[ivx]+|one|two|three|four)\\s*[)\\]]?\\s*$", RegexOption.IGNORE_CASE)

/** An album's name without its part ("The Original Motion Picture Soundtrack: Pt. 2" -> "The Original Motion Picture
 *  Soundtrack"), or the name. The desktop's album_part. */
fun albumWithoutPart(album: String): String {
    val m = PART_END.find(album.trim()) ?: return album.trim()
    val base = album.trim().substring(0, m.range.first).trim().trim(':', '-', '–', ',', ' ')
    return base.ifEmpty { album.trim() }
}


/** An EP: "EP" as a word in its name ("South - EP", "Ruby EP", "Remote EP (Deluxe)"). The desktop's is_ep. */
fun isEp(album: String): Boolean = Regex("(?:^|[\\s(\\[-])EP\\b").containsMatchIn(album)


private val LIVE_PART = Regex("\\s*[(\\[][^)\\]]*\\blive\\b[^)\\]]*[)\\]]|\\s+[-–—]\\s+[^-–—]*\\blive\\b.*$", RegexOption.IGNORE_CASE)

/** A song's name without its live part ("Song (Live)", "Song - Live at Red Rocks" -> "Song"); "Live Forever" stays. */
fun stripLive(title: String): String = LIVE_PART.replace(title, "").trim().ifEmpty { title }

fun hasLive(title: String): Boolean = LIVE_PART.containsMatchIn(title)

/** "(From the original motion picture …)", "[From “Barbie”]", "- From the Netflix Series …", "(Original Motion Picture
 *  Soundtrack)", "(Music from the film …)": a soundtrack's note in a song's name, not the song's own words. Brackets
 *  starting "from" count only with a film/series/soundtrack word or a quoted title, so "(From Me to You)" stays. */
private val MOVIE_WORDS = "(motion picture|soundtrack|film|movie|series|musical|original score|o\\.?s\\.?t\\.?|netflix|disney|pixar|video game|tv show|television|anime|the album)"
private val MOVIE_PART = Regex(
    "\\s*[(\\[]\\s*(?:(?:music\\s+)?from\\s+(?:[^)\\]]*?$MOVIE_WORDS[^)\\]]*|[\"“”'‘][^)\\]]+)|(?:the\\s+)?(?:original\\s+)?(?:motion picture|movie|film|series)?\\s*soundtrack[^)\\]]*)[)\\]]" +
        "|\\s+[-–—]\\s+(?:music\\s+)?from\\s+(?:.*?$MOVIE_WORDS.*|[\"“].+)$",
    RegexOption.IGNORE_CASE)

/** A song's name with the soundtrack note taken off ("Song (From the Motion Picture “X”)" -> "Song"), or null if it
 *  has none. */
fun movieName(title: String?): String? {
    val t = title ?: return null
    if (!MOVIE_PART.containsMatchIn(t)) return null   // no note: not offered (a space after the name doesn't count as one)
    val plain = MOVIE_PART.replace(t, "").trim()
    return if (plain != t.trim() && plain.isNotEmpty()) plain else null
}

/** The file a song would have after its title changed: the old title in the file's name swapped for the new one, or
 *  else the track number kept ("03 - ") and the new title after it. Same folder, same extension; characters Windows
 *  won't take become "_". Null if the name wouldn't change. */
fun renamedFile(path: String, oldTitle: String, newTitle: String): String? {
    val cut = maxOf(path.lastIndexOf('/'), path.lastIndexOf('\\'))
    val dir = if (cut >= 0) path.substring(0, cut + 1) else ""
    val name = path.substring(cut + 1)
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    fun safe(t: String) = t.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().trimEnd('.')
    val new = safe(newTitle).ifEmpty { return null }
    val old = safe(oldTitle)
    val at = if (old.isNotEmpty()) base.indexOf(old, ignoreCase = true) else -1
    val nb = if (at >= 0) base.substring(0, at) + new + base.substring(at + old.length)
        else (Regex("^\\d{1,3}(?:[ ._-]+|$)").find(base)?.value ?: "") + new
    return if (nb == base) null else dir + nb + ext
}

/** The genres in a song's genre tag: "Alternative; Indie Rock" -> ["Alternative", "Indie Rock"]. */
fun genreParts(tag: String?): List<String> =
    (tag ?: "").split(';', '/', ',', '|', '\u0000').map { it.trim() }.filter { it.isNotEmpty() && !it.equals("Unknown genre", true) }

/** Not a genre to count: "Singer", "Songwriter" or "Singer-Songwriter" (what "Singer/Songwriter" in a tag comes to),
 *  which say who made a song, not what it sounds like. Left out of top genres (Wrapped, your library, the DJ's). */
fun notAGenre(name: String): Boolean = name.lowercase().filter { it.isLetter() } in NOT_GENRES
private val NOT_GENRES = setOf("singer", "songwriter", "singersongwriter", "singersongwriters")

/** A song's genres as they're counted (top genres): its [genreParts], less the ones that aren't genres ([notAGenre]). */
fun countedGenres(tag: String?): List<String> = genreParts(tag).filterNot { notAGenre(it) }

/** Whether a genre tag is (or contains) the genre asked for: "rock" fits "Indie Rock" and "Rock"; "hip hop" fits "Hip-Hop";
 *  whole words only ("rap" doesn't fit "Trap"). */
fun genreFits(tag: String?, asked: String): Boolean {
    val want = asked.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    if (want.isEmpty()) return false
    return genreParts(tag).any { g ->
        val words = g.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        words.joinToString("") == want.joinToString("") ||
            (0..words.size - want.size).any { i -> words.subList(i, i + want.size) == want }
    }
}

/** A single by its album tag, as taggers name them: "Talk - Single", "RUN (Single)", "Talk Single". Not "Singles
 *  Collection", and not an album that only happens to share its song's name. */
fun isSingleRelease(album: String): Boolean = Regex("(?:^|[\\s(\\[-])single[)\\]]?\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(album.trim())

/** An album's name with its kind on the end, as taggers write it: an EP "Title - EP", a single "Title - Single"
 *  (kind as the services give it: "EP", "SINGLE", else an album, left as it is); one already marked stays as it is. */
fun releaseName(album: String, kind: String?): String = when (kind?.uppercase()) {
    "EP" -> if (isEp(album)) album else "$album - EP"
    "SINGLE" -> if (isSingleRelease(album)) album else "$album - Single"
    else -> album
}
