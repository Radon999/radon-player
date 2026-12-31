package org.omarchy.music

/** The rules of which tab a release of yours is in (Albums, EPs or Singles), and how your genres are listed. */
object ReleaseTabRules {
    /** A song's key for Tagger › Tab: its file's address (else its id), written one way. */
    fun key(address: String): String = address.replace('\\', '/').lowercase()

    /** The tab a release was put in by hand (Tagger › Tab): only when more than half of its songs were put somewhere,
     *  and then where most of those are; else null (its folder and tags decide). picks: the tab of each song that
     *  has one; songs: how many songs the release has. */
    fun byHand(picks: List<String>, songs: Int): String? = picks.takeIf { it.size * 2 > songs }?.let(::most)

    /** The one most often among kinds, or null of none. */
    fun most(kinds: List<String>): String? = kinds.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    /** What a release's album tag says it is: "ep", "single" (also when it is known to be one), or null (says nothing). */
    fun ofTitle(title: String, single: Boolean): String? =
        if (isEp(title)) "ep" else if (single || isSingleRelease(title)) "single" else null

    /** (9.2.8, the owner's: "if there is more than one song in a single, that's just visible proof that it is not actually a
     *  single") A release said to be a single with several songs of yours on it is an EP. */
    fun bySongs(kind: String, songs: Int): String = if (kind == "single" && songs > 1) "ep" else kind

    /** How many songs a release has, by their titles: a song's other versions (acoustic, a remix, live) and a second copy
     *  of it aren't more songs. */
    fun songs(titles: List<String>): Int = titles.map { t -> norm(bareTitle(t)).ifEmpty { norm(t) } }.distinct().size

    /** Of what a service lists under a release's name (each its kind), which one it is: one of the kind its own label says
     *  when there is one (a single and an EP often share a name), else the first. -1: none. */
    fun pick(kinds: List<String?>, label: String?): Int =
        kinds.indexOf(label).takeIf { label != null && it >= 0 } ?: kinds.indexOfFirst { it != null }

    /** An artist's page (8.4.48): which drop-down a release goes in, "album", "single" or "ep". What the service calls
     *  it decides ([service]: "EP", "SINGLE"…), then a sub line reading "Single", then its name ("- EP", "- Single");
     *  [own] is what your own copy is sorted as, used when the service says nothing; and (9.2.8) your own EP is one whatever
     *  the service says. */
    fun artistKind(title: String, service: String, sub: String, own: String? = null): String = when {
        service.equals("EP", true) || isEp(title) || own == "ep" -> "ep"
        service.equals("SINGLE", true) || sub.split(" · ").any { it.trim().equals("Single", true) } || isSingleRelease(title) -> "single"
        service.isEmpty() && own != null -> own
        else -> "album"
    }

    /** What one song's album tag says: as [ofTitle]; and a song with no album at all, in a plainly named folder, is a single. */
    fun ofSong(album: String, folder: String?): String? = when {
        isEp(album) -> "ep"
        isSingleRelease(album) -> "single"
        album.isBlank() && folder == null -> "single"
        else -> null
    }

    /** What Tagger › Tab says once it has moved songs (null: back to the usual way). */
    fun movedText(kind: String?): String =
        if (kind == null) "Back where their tags put them" else "Moved to ${mapOf("album" to "Albums", "ep" to "EPs", "single" to "Singles")[kind]}"

    const val UNKNOWN_GENRE = "Unknown genre"

    /** Genres in the order they are listed: the most songs first, Unknown genre last. */
    fun <T> genreOrder(groups: List<Pair<String, List<T>>>): List<Pair<String, List<T>>> =
        groups.sortedWith(compareBy<Pair<String, List<T>>>({ it.first == UNKNOWN_GENRE }, { -it.second.size }))
}
