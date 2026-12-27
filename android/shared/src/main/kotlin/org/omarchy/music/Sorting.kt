package org.omarchy.music

// Sorting for every list: songs (My music, a playlist, Downloads, Favorites…) and groups of songs (albums, artists,
// genres, folders, playlists). (9.0.5, the owner's) Every list of songs has the same sorts, every list of groups too, and
// each sort goes both ways; the one you pick is kept per list.

/** One thing to sort by, both ways: its key and name going up (A to Z, oldest, fewest) and going down, and which of the
 *  two it starts with. Keys are kept in settings and sent in a Sync: never renamed. */
class SortBy(val menu: String, val up: String, val upName: String, val upWay: String,
             val down: String, val downName: String, val downWay: String, val startsDown: Boolean = false) {
    val first: String get() = if (startsDown) down else up
}

val SORT_BY: List<SortBy> = run {
    fun az(menu: String, up: String, down: String) = SortBy(menu, up, menu, "A to Z", down, menu, "Z to A")
    fun most(menu: String, down: String, up: String, least: String, downWay: String, upWay: String) =
        SortBy(menu, up, least, upWay, down, menu, downWay, startsDown = true)
    listOf(
        SortBy("Order", "order", "Order", "First to last", "order-desc", "Order", "Last to first"),
        az("Name", "name", "name-desc"), az("Title", "title", "title-desc"), az("Artist", "artist", "artist-desc"), az("Album", "album", "album-desc"),
        most("Recently added", "added", "added-old", "Oldest added", "Newest first", "Oldest first"),
        most("Most played", "plays", "plays-least", "Least played", "Most first", "Least first"),
        most("Recently played", "played", "played-old", "Not played in a while", "Latest first", "Longest ago first"),
        most("Most songs", "songs", "songs-least", "Fewest songs", "Most first", "Fewest first"),
        most("Length", "length", "length-short", "Length", "Longest first", "Shortest first"),
        most("Newest made", "created", "created-old", "Oldest made", "Newest first", "Oldest first"),
        most("Recently changed", "updated", "updated-old", "Not changed in a while", "Latest first", "Longest ago first"),
        most("Release year", "year", "year-old", "Release year", "Newest first", "Oldest first"),
        az("Genre", "genre", "genre-desc"),
        most("Favorites first", "fav", "fav-last", "Favorites last", "Most first", "Least first"),
        most("Most skipped", "skips", "skips-least", "Least skipped", "Most first", "Least first"),
        most("Heard to the end", "heard", "heard-least", "Heard to the end", "Most first", "Least first"),
        most("Energy", "energy", "energy-low", "Energy", "High to low", "Low to high"),
        most("Tempo", "tempo", "tempo-slow", "Tempo", "Fastest first", "Slowest first"),
        most("Sound quality", "rate", "rate-low", "Sound quality", "Best first", "Lowest first"),
        az("Folder", "folder", "folder-desc"),
        SortBy("Shuffled", "random", "Shuffled", "", "random", "Shuffled", ""),
    )
}
private val BY_KEY: Map<String, SortBy> = SORT_BY.flatMap { listOf(it.up to it, it.down to it) }.toMap()

/** Every sort's name, by its key. */
val SORT_NAMES: Map<String, String> = SORT_BY.flatMap { listOf(it.up to it.upName, it.down to it.downName) }.toMap()

fun sortBy(key: String): SortBy? = BY_KEY[key]
/** The same sort the other way round (itself for Shuffled, which has no way round). */
fun sortFlipped(key: String): String = BY_KEY[key]?.let { if (key == it.up) it.down else it.up } ?: key
fun sortGoesUp(key: String): Boolean = BY_KEY[key]?.let { key == it.up } ?: true
/** Which way it goes, in words: "A to Z", "Newest first"; "" when there is no way round. */
fun sortWay(key: String): String = BY_KEY[key]?.let { if (key == it.up) it.upWay else it.downWay }.orEmpty()

private fun keys(vararg first: String): List<String> = first.flatMap { k -> BY_KEY.getValue(k).let { listOf(it.first, sortFlipped(it.first)) } }.distinct()
private val SONG_SORTS = keys("title", "artist", "album", "added", "plays", "played", "length", "year", "genre", "fav", "skips", "heard",
    "energy", "tempo", "rate", "folder", "random")

/** The sorts of a list of songs, the same in every one (order: the list's own, where it has one to go by). */
fun songSorts(withOrder: Boolean): List<String> = (if (withOrder) keys("order") else emptyList()) + SONG_SORTS

private val GROUP_MORE = keys("added", "plays", "played", "songs", "length", "year", "genre", "fav", "skips", "heard", "energy", "tempo", "rate", "random")
/** The sorts of a list of groups (albums, artists, genres, playlists…), the same in every one; only these come and go by
 *  what a group has: an order of its own, an artist (albums), the days it was made and last changed (playlists). */
fun groupSorts(withOrder: Boolean, artist: Boolean = false, made: Boolean = false, changed: Boolean = made): List<String> =
    (if (withOrder) keys("order") else emptyList()) + keys("name") + (if (artist) keys("artist") else emptyList()) +
        (if (made) keys("created") else emptyList()) + (if (changed) keys("updated") else emptyList()) + (if (made) GROUP_MORE - setOf("added", "added-old") else GROUP_MORE)

/** Does this sort need something looked up for each song first (its plays, its year…)? That takes a moment. The rest go by
 *  what the list itself says. */
fun sortNeedsFacts(sort: String) = sort !in LIGHT
private val LIGHT = setOf("order", "order-desc", "name", "name-desc", "title", "title-desc", "artist", "artist-desc", "album", "album-desc", "added", "added-old",
    "songs", "songs-least", "length", "length-short", "created", "created-old", "updated", "updated-old", "random")

/** What a sort may need to know about a song that the song itself doesn't say (0 or "": not known). */
class SortData(val plays: (Track) -> Int = { it.plays }, val last: (Track) -> Long = { 0L }, val year: (Track) -> Int = { 0 },
               val genre: (Track) -> String = { "" }, val fav: (Track) -> Boolean = { false }, val skips: (Track) -> Int = { 0 }, val heard: (Track) -> Int = { 0 },
               val energy: (Track) -> Int = { 0 }, val tempo: (Track) -> Double = { 0.0 }, val quality: (Track) -> Double = { 0.0 },
               val folder: (Track) -> String = { "" }, val place: (Track) -> Int = { 0 }) {
    companion object { val NONE = SortData() }
}

private fun lead(artist: String) = norm(artist.split(",")[0])

/** One of the list's items as it is sorted: each of its words tidied once, not at every comparison. */
private class Row<T>(val item: T, val t: Track) {
    val title by lazy(LazyThreadSafetyMode.NONE) { norm(t.title) }
    val lead by lazy(LazyThreadSafetyMode.NONE) { lead(t.artist) }
    val album by lazy(LazyThreadSafetyMode.NONE) { norm(t.album) }
}

/** By words, A to Z or Z to A; those with none always last. */
private fun <R> byWords(up: Boolean, key: (R) -> String): Comparator<R> = Comparator { a, b ->
    val x = key(a); val y = key(b)
    when { x.isEmpty() || y.isEmpty() -> x.isEmpty().compareTo(y.isEmpty()); up -> x.compareTo(y); else -> y.compareTo(x) }
}
/** By a number; those with none known (0) always last when noneLast. */
private fun <R> byNumber(up: Boolean, noneLast: Boolean, key: (R) -> Double): Comparator<R> = Comparator { a, b ->
    val x = key(a); val y = key(b)
    when { noneLast && (x <= 0 || y <= 0) -> (x <= 0).compareTo(y <= 0); up -> x.compareTo(y); else -> y.compareTo(x) }
}
/** Sorts where 0 means "not known", not "none": they stay at the end whichever way the list goes. */
private val UNKNOWN_LAST = setOf("added", "length", "year", "energy", "tempo", "rate")

/** tracks sorted by sort (a key of [SORT_NAMES]; "order" and unknown ones leave them be). */
fun sortTracks(tracks: List<Track>, sort: String, d: SortData = SortData.NONE): List<Track> = sortBySong(tracks, sort, d) { it }

/** items sorted by the song each one is (of). */
fun <T> sortBySong(items: List<T>, sort: String, d: SortData = SortData.NONE, of: (T) -> Track): List<T> {
    if (sort == "order") return items
    if (sort == "order-desc") return items.asReversed().toList()
    if (sort == "random") return items.shuffled(SHUFFLE_RANDOM)
    val by = BY_KEY[sort] ?: return items
    val up = sort == by.up
    val rows = items.map { Row(it, of(it)) }
    val title = byWords<Row<T>>(true) { it.title }.then(byWords(true) { it.lead })
    // An album's songs in the album's order, where your files say it
    val place = HashMap<Row<T>, Double>()
    if (by.up == "album" || by.up == "artist") for (r in rows) place[r] = d.place(r.t).toDouble()
    val inAlbum = byNumber<Row<T>>(true, noneLast = true) { place[it] ?: 0.0 }.then(title)
    val album = byWords<Row<T>>(true) { it.album }
    fun number(of: (Track) -> Double): Comparator<Row<T>> {
        val n = rows.associateWith { of(it.t) }   // (asked once a song)
        return byNumber<Row<T>>(up, by.first in UNKNOWN_LAST) { n.getValue(it) }.then(title)
    }
    fun words(of: (Track) -> String): Comparator<Row<T>> {
        val n = rows.associateWith { norm(of(it.t)) }
        return byWords<Row<T>>(up) { n.getValue(it) }.then(byWords(true) { it.lead }).then(album).then(title)
    }
    val how: Comparator<Row<T>> = when (by.first) {
        "title", "name" -> byWords<Row<T>>(up) { it.title }.then(byWords(up) { it.lead })
        "artist" -> byWords<Row<T>>(up) { it.lead }.then(album).then(inAlbum)
        "album" -> byWords<Row<T>>(up) { it.album }.then(byWords(true) { it.lead }).then(inAlbum)
        "added" -> number { it.added }
        "plays" -> number { d.plays(it).toDouble() }
        "played" -> number { d.last(it).toDouble() }
        "length" -> number { it.duration }
        "year" -> number { d.year(it).toDouble() }
        "genre" -> words(d.genre)
        "folder" -> words(d.folder)
        "fav" -> number { if (d.fav(it)) 1.0 else 0.0 }
        "skips" -> number { d.skips(it).toDouble() }
        "heard" -> number { d.heard(it).toDouble() }
        "energy" -> number { d.energy(it).toDouble() }
        "tempo" -> number(d.tempo)
        "rate" -> number(d.quality)
        else -> return items
    }
    return rows.sortedWith(how).map { it.item }
}

/** A group's facts for sorting: its name, whose (an album's artist), its songs; plays/added/year override
 *  what its songs add up to (an artist's plays from your stats, a playlist's dates). */
class GroupFacts(val name: String, val artist: String = "", val songs: List<Track> = emptyList(), val plays: Int? = null,
                 val added: Double? = null, val created: Double = 0.0, val updated: Double = 0.0, val year: Int? = null)

/** items sorted by sort, each one's facts from facts; "order" leaves them be. A group's plays, skips and favorites are its
 *  songs' added up; its energy and tempo their average; its genre the one most of them have; its year the newest. */
fun <T> sortGroups(items: List<T>, sort: String, d: SortData = SortData.NONE, facts: (T) -> GroupFacts): List<T> {
    if (sort == "order") return items
    if (sort == "order-desc") return items.asReversed().toList()
    if (sort == "random") return items.shuffled(SHUFFLE_RANDOM)
    val by = BY_KEY[sort] ?: return items
    val up = sort == by.up
    class G(val item: T, val f: GroupFacts) { val name = norm(f.name); var n = 0.0; var words = "" }
    val rows = items.map { G(it, facts(it)) }
    val byName = byWords<G>(true) { it.name }
    fun average(songs: List<Track>, of: (Track) -> Double) = songs.map(of).filter { it > 0 }.let { if (it.isEmpty()) 0.0 else it.average() }
    fun number(of: (GroupFacts) -> Double): Comparator<G> {
        rows.forEach { it.n = of(it.f) }
        return byNumber<G>(up, by.first in UNKNOWN_LAST) { it.n }.then(byName)
    }
    fun words(of: (GroupFacts) -> String): Comparator<G> {
        rows.forEach { it.words = of(it.f) }
        return byWords<G>(up) { it.words }.then(byName)
    }
    val how: Comparator<G> = when (by.first) {
        "name", "title" -> byWords<G>(up) { it.name }
        "artist" -> words { lead(it.artist) }
        "added" -> number { g -> g.added ?: g.songs.maxOfOrNull { it.added } ?: 0.0 }
        "plays" -> number { g -> (g.plays ?: g.songs.sumOf { d.plays(it) }).toDouble() }
        "played" -> number { g -> (g.songs.maxOfOrNull { d.last(it) } ?: 0L).toDouble() }
        "songs" -> number { it.songs.size.toDouble() }
        "length" -> number { g -> g.songs.sumOf { it.duration } }
        "created" -> number { it.created }
        "updated" -> number { it.updated }
        "year" -> number { g -> (g.year ?: g.songs.maxOfOrNull { d.year(it) } ?: 0).toDouble() }
        "genre" -> words { g -> g.songs.map { norm(d.genre(it)) }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key.orEmpty() }
        "fav" -> number { g -> g.songs.count { d.fav(it) }.toDouble() }
        "skips" -> number { g -> g.songs.sumOf { d.skips(it) }.toDouble() }
        "heard" -> number { g -> g.songs.sumOf { d.heard(it) }.toDouble() }
        "energy" -> number { g -> average(g.songs) { d.energy(it).toDouble() } }
        "tempo" -> number { g -> average(g.songs, d.tempo) }
        "rate" -> number { g -> average(g.songs, d.quality) }
        else -> return items
    }
    return rows.sortedWith(how).map { it.item }
}

/** A list's songs sorted, each judged by what it is now (now gives a song as its tags stand today). A playlist keeps each
 *  song as it was when you put it in; a song since moved from a single into its album, or given a tidier artist name, was
 *  still sorted under the old one, apart from the album it now belongs to. The list's own songs come back, in the new order. */
fun sortSongsAsNow(tracks: List<Track>, sort: String, d: SortData = SortData.NONE, now: (Track) -> Track): List<Track> =
    if (sort == "order" || sortBy(sort) == null) tracks else sortBySong(tracks, sort, d, now)
