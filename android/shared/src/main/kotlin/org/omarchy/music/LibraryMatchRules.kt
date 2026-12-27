package org.omarchy.music

/** The songs your other device has that this one hasn't. At each Sync the phone and the PC tell each other every song
 *  they have; each then knows what it lacks, and lists it for you to tick: download the ones you want here, leave the
 *  rest out (those aren't offered again). So the two libraries can be kept the same without moving files across by
 *  hand or downloading everything twice. A song is the same song as Most played matches them (its title tidied, its
 *  lead artist, the same kind of version): however each device's file happens to be tagged or named. */
object LibraryMatchRules {
    /** A song as the two libraries are compared: its name and lead artist, and the kind of version ("Song (Live)" is
     *  not "Song"; the single's, the album's and the EP's version are one). */
    fun key(title: String, artist: String): String {
        // ("$uicideboy$" on one device is "Suicideboys" on the other: a $ is an s)
        val plain = GeniusRules.plainTitle(title.replace('_', ' ').replace('$', 's'))
        val k = statsKey(plain, artist.replace('_', ' ').replace('$', 's'))
        return k.first + "|" + k.second + "|" + CopyRules.versionWords(plain).sorted().joinToString(",")
    }

    private fun noArtist(artist: String): Boolean = noArtistNamed(artist)

    /** A song by its name alone (and its kind of version): for a file with no artist in its tags. */
    private fun nameKey(title: String): String = key(title, "").let { k -> k.substringBefore('|') + "||" + k.substringAfterLast('|') }

    /** Every way a song may be named on the other device. A file with no tags is named by each device in its own way:
     *  one reads "Jon Bellion - Graveyard [DEMO]" as the whole title, the other takes the artist out of it (or out of
     *  the folder's name); one keeps the underscores of a file's name, the other has had them tidied away. So: as it is;
     *  with its artist's name taken off the front or the end of its title; and, when the title is "A - B", as B by A and
     *  as A by B. */
    internal fun keys(title: String, artist: String): Set<String> {
        val t = title.replace('_', ' ').trim(); val a = artist.replace('_', ' ').trim()
        val out = LinkedHashSet<String>()
        out += key(t, a)
        // …and without a soundtrack note ("Lose Yourself (From "8 Mile")", "Song - From the Motion Picture …"): one
        // device's copy often has the note in its title and the other's not
        movieName(t)?.let { out += keys(it, a) }
        if (!noArtist(a)) {
            if (t.lowercase().startsWith(a.lowercase() + " - ")) out += key(t.substring(a.length + 3), a)
            if (t.lowercase().endsWith(" - " + a.lowercase())) out += key(t.dropLast(a.length + 3), a)
        }
        val dash = t.indexOf(" - ")
        if (dash > 0 && dash + 3 < t.length) {
            val left = t.substring(0, dash).trim(); val right = t.substring(dash + 3).trim()
            out += key(right, left); out += key(left, right)
        }
        // …and without the track number a file's name starts with ("11 Ruby")
        val bare = withoutTrackNumber(t)
        if (bare != t) out += keys(bare, a)
        return out
    }

    /** A song's name alone, each way it may be: as it is, without a leading track number, and each side of a dash. */
    private fun names(title: String): List<String> {
        val t = title.replace('_', ' ').trim()
        val whole = listOfNotNull(t, withoutTrackNumber(t), movieName(t)).distinct()
        return (whole + whole.flatMap { w -> w.split(" - ").map { it.trim() }.filter { it.isNotEmpty() } }).distinct().map { nameKey(it) }
    }

    /** Of the other device's songs, the ones this device hasn't got and you haven't left out: each once, in the other
     *  device's order. The same song is one this device has under any of its names ([keys]); and a song that has no
     *  artist on either device is the same when its name is. */
    fun <T> missing(theirs: List<T>, mine: List<T>, leftOut: Set<String>, title: (T) -> String, artist: (T) -> String,
                    seconds: (T) -> Double = { 0.0 }): List<T> {
        val have = HashSet<String>(); val haveNames = HashSet<String>(); val haveNamesNoArtist = HashSet<String>()
        val haveBare = HashMap<String, MutableList<Pair<String, Double>>>()
        for (m in mine) {
            val t = title(m); val a = artist(m)
            have += keys(t, a)
            if (seconds(m) > 0) haveBare.getOrPut(bare(t)) { ArrayList() } += artistKey(a) to seconds(m)
            // its name alone, each way it may be
            for (nk in names(t)) { haveNames += nk; if (noArtist(a)) haveNamesNoArtist += nk }
        }
        val seen = HashSet<String>()
        return theirs.filter { t ->
            val ti = title(t); val ar = artist(t)
            if (ti.isBlank()) return@filter false
            val k = key(ti, ar)
            val names = names(ti)
            val here = keys(ti, ar).any { it in have } || names.any { it in haveNamesNoArtist } || (noArtist(ar) && names.any { it in haveNames })
            // …or the same recording under a name with a note on it ("Song" here, "Song (Demo) [Lyrics]" there): the
            // same name once the notes are taken off, by the same artist, and the very same length (6.2.3)
            val secs = seconds(t); val ak = artistKey(ar)
            val sameLength = secs > 0 && haveBare[bare(ti)]?.any { (a, d) -> kotlin.math.abs(d - secs) <= SAME_LENGTH && (a == ak || a.isEmpty() || ak.isEmpty()) } == true
            !here && !sameLength && k !in leftOut && seen.add(k)
        }
    }

    /** Two files this close in length (seconds) and of the same name are the same recording. */
    private const val SAME_LENGTH = 2.0
    /** Words a file's name carries that aren't the song's name: the kind of version, and what an upload adds. */
    private val NOTES = setOf("demo", "lyrics", "lyric", "video", "official", "audio", "visualizer", "hq", "hd", "explicit", "clean",
        "version", "remaster", "remastered", "unreleased", "leak", "snippet", "full", "original")
    /** A song's name with every note taken off, to compare two files of the same length by. */
    internal fun bare(title: String): String {
        val t = title.replace('_', ' ').replace('$', 's').lowercase()
        val words = t.split(Regex("[^\\p{L}\\p{N}']+")).filter { it.isNotEmpty() }
        val kept = words.filter { it !in NOTES }
        return (if (kept.isEmpty()) words else kept).joinToString(" ")
    }
    private fun artistKey(artist: String): String = if (noArtist(artist)) "" else key("x", artist).split('|').getOrElse(1) { "" }

    /** What the screen says above the list. */
    fun heading(n: Int, device: String): String =
        if (n == 0) "Nothing missing: this device has every song $device has"
        else "%,d song%s on %s that this device doesn't have".format(n, if (n != 1) "s" else "", device)

    /** What a Sync says when the other device has songs this one lacks ("" when it has none). */
    fun afterSync(n: Int, device: String): String =
        if (n <= 0) "" else "%,d song%s on %s %s on this device: Settings › Remote & sync › Other device's songs".format(n, if (n != 1) "s" else "", device, if (n != 1) "aren't" else "isn't")

    /** (8.2) What Compare songs says when the two lists of songs have crossed (nothing else synced). */
    fun afterCompare(n: Int, device: String): String =
        if (n <= 0) "Songs compared with $device: this device has every song it has"
        else "Songs compared with $device: " + afterSync(n, device)

    // ---- (8.2.1) why the two devices' song counts differ while nothing is missing ----
    /** Each device's songs counted both ways: every one it lists ([hereAll], [thereAll]) and the different songs among
     *  them (the same title, lead artist and kind of version counted once), and how many different songs both have. */
    data class Tally(val hereAll: Int, val hereSongs: Int, val thereAll: Int, val thereSongs: Int, val both: Int,
                     val hereTwice: List<String> = emptyList(), val thereTwice: List<String> = emptyList())
    /** versions: (8.4.25, the owner's) the songs ([key]) you marked Not a copy: their versions are different songs, so
     *  they're counted as such and never listed as there more than once. */
    fun <T> tally(theirs: List<T>, mine: List<T>, title: (T) -> String, artist: (T) -> String, versions: Set<String> = emptySet()): Tally {
        fun songs(l: List<T>): Int = l.filter { title(it).isNotBlank() }.groupBy { key(title(it), artist(it)) }
            .entries.sumOf { (k, g) -> if (k in versions) g.size else 1 }
        val here = mine.filter { title(it).isNotBlank() }.mapTo(HashSet()) { key(title(it), artist(it)) }
        val there = theirs.filter { title(it).isNotBlank() }.mapTo(HashSet()) { key(title(it), artist(it)) }
        return Tally(mine.size, songs(mine), theirs.size, songs(theirs), here.count { it in there },
            twice(mine, title, artist, versions), twice(theirs, title, artist, versions))
    }

    /** (8.4.3) The songs a device lists more than once, by name: "Ruby · Twenty One Pilots (2 copies)", most copies first.
     *  (8.4.25) Not the ones marked Not a copy ([versions]). */
    fun <T> twice(songs: List<T>, title: (T) -> String, artist: (T) -> String, versions: Set<String> = emptySet()): List<String> =
        songs.filter { title(it).isNotBlank() }.groupBy { key(title(it), artist(it)) }.filter { it.key !in versions }.values.filter { it.size > 1 }
            .sortedWith(compareByDescending<List<T>> { it.size }.thenBy { title(it[0]).lowercase() })
            .map { g -> "${title(g[0])} · ${artist(g[0]).split(",")[0].trim()} (${g.size} copies)" }

    /** (8.4.3, the owner's) Said right on the line, not only behind the ⓘ: why the counts differ with nothing missing. */
    fun tallyShort(t: Tally, thisDevice: String, device: String): String {
        val hereExtra = (t.hereAll - t.hereSongs).coerceAtLeast(0); val thereExtra = (t.thereAll - t.thereSongs).coerceAtLeast(0)
        if (t.hereAll == t.thereAll) return ""
        fun n(x: Int) = "%,d".format(x)
        return "This $thisDevice lists ${n(t.hereAll)} songs and $device ${n(t.thereAll)}. " +
            "Second copies of a song (the same song in another album, single or file): ${n(hereExtra)} here, ${n(thereExtra)} on $device. " +
            "Songs here twice… plays them."
    }

    /** That, in words. files and downloads: how this device's songs divide. */
    fun tallyText(t: Tally, thisDevice: String, device: String, files: Int, downloads: Int): String {
        fun n(x: Int) = "%,d".format(x)
        fun copies(all: Int, songs: Int) = (all - songs).coerceAtLeast(0).let { if (it == 0) "no song is there twice" else "${n(it)} ${if (it == 1) "is a second copy" else "are second copies"} of a song already counted (the same title and artist in another album, single or file)" }
        return "Why the two counts can differ with nothing missing:\n" +
            "•  This $thisDevice lists ${n(t.hereAll)} songs (${n(files)} files found in your folders and ${n(downloads)} downloads). They are ${n(t.hereSongs)} different songs: ${copies(t.hereAll, t.hereSongs)}.\n" +
            "•  $device lists ${n(t.thereAll)} songs. They are ${n(t.thereSongs)} different songs: ${copies(t.thereAll, t.thereSongs)}.\n" +
            "•  ${n(t.both)} different songs are on both.\n" +
            "This list goes by the songs themselves: a second copy, or a song named a little differently on each device, is never \"missing\"." +
            list("On this $thisDevice, the songs there more than once", t.hereTwice) + list("On $device, the songs there more than once", t.thereTwice)
    }

    /** (9.1.2, the owner's: 3,742 songs on the phone and 3,740 on the PC, and no way to see which two) The songs My music
     *  counts on one device and not on the other, by name: a song there twice on one and once on the other is one of
     *  them, and one named another way there isn't ([keys]). A streamed song of your library says so. */
    data class Apart(val here: List<String>, val there: List<String>)
    fun <T> apart(mine: List<T>, theirs: List<T>, title: (T) -> String, artist: (T) -> String, kind: String = " (a file)", streamed: (T) -> Boolean): Apart {
        fun by(l: List<T>) = l.groupByTo(LinkedHashMap()) { key(title(it), artist(it)) }
        val a = by(mine); val b = by(theirs)
        // the ones over on each side: the streamed ones first (a file both have is the one that matches)
        fun over(x: Map<String, List<T>>, y: Map<String, List<T>>) = x.flatMap { (k, l) ->
            l.sortedByDescending { streamed(it) }.take((l.size - (y[k]?.size ?: 0)).coerceAtLeast(0)) }
        val here = over(a, b); val there = over(b, a).toMutableList()
        // …without the pairs that are one song named two ways
        val left = here.filter { h ->
            val names = keys(title(h), artist(h))
            val i = there.indexOfFirst { t -> keys(title(t), artist(t)).any { it in names } }
            if (i >= 0) there.removeAt(i)
            i < 0
        }
        val hereKeys = a.keys; val thereKeys = b.keys
        fun name(t: T, other: Set<String>) = "${title(t)} · ${artist(t).split(",")[0].trim()}" + when {
            streamed(t) -> " (streaming)"
            key(title(t), artist(t)) in other -> " (one more copy)"
            else -> kind
        }
        return Apart(left.map { name(it, thereKeys) }, there.map { name(it, hereKeys) })
    }

    /** That, on the line: a few by name (the rest are behind the ⓘ: [apartText]). */
    fun apartShort(a: Apart, thisDevice: String, device: String): String {
        fun some(l: List<String>) = l.take(3).joinToString(", ") + if (l.size > 3) " and %,d more (ⓘ)".format(l.size - 3) else ""
        return listOfNotNull(
            a.here.takeIf { it.isNotEmpty() }?.let { "Counted only on this $thisDevice: ${some(it)}." },
            a.there.takeIf { it.isNotEmpty() }?.let { "Counted only on $device: ${some(it)}." }).joinToString(" ")
    }
    fun apartText(a: Apart, thisDevice: String, device: String): String =
        list("In My music on this $thisDevice only", a.here) + list("In My music on $device only", a.there)

    /** (9.1.2, the owner's: 2,666 songs Not a mood example yet on the phone and 2,673 on the PC) The same of the songs
     *  that aren't a mood example yet: the ones in that list on one device only. here, there: how many each lists. */
    fun examplesShort(a: Apart, here: Int, there: Int, thisDevice: String, device: String): String {
        if (a.here.isEmpty() && a.there.isEmpty()) return ""
        fun some(l: List<String>) = l.take(3).joinToString(", ") + if (l.size > 3) " and %,d more (ⓘ)".format(l.size - 3) else ""
        return "Not a mood example yet: %,d songs on this %s, %,d on %s.".format(here, thisDevice, there, device) +
            (if (a.here.isEmpty()) "" else " In that list only on this $thisDevice: ${some(a.here)}.") +
            (if (a.there.isEmpty()) "" else " Only on $device: ${some(a.there)}.")
    }
    fun examplesText(a: Apart, thisDevice: String, device: String): String =
        list("Not a mood example yet on this $thisDevice only", a.here) + list("Not a mood example yet on $device only", a.there)

    private fun list(head: String, names: List<String>): String = if (names.isEmpty()) "" else
        "\n\n$head (${"%,d".format(names.size)}):\n" + names.take(60).joinToString("\n") { "•  $it" } +
            (if (names.size > 60) "\n…and %,d more".format(names.size - 60) else "")
}
