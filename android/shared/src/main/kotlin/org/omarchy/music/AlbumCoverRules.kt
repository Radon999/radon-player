package org.omarchy.music

/** (9.1.7, the owner's: "could it not detect that [Smoke + Mirrors - Sessions] is also just Smoke and Mirrors and grab
 *  the album cover from Deezer?") Which album's cover a song's album can show: its own, else that of the album its
 *  sessions, demos or outtakes belong to. Only for covers: everywhere else the two stay two albums. */
object AlbumCoverRules {
    data class Found(val title: String, val artist: String, val cover: String)

    private const val EXTRA = "sessions?|demos?|unreleased|outtakes?|leaks?|leaked|b[- ]?sides?|rarities|scrapped|unused|early versions?|" +
        "era|extras|instrumentals?|acoustics?|stems|alternates?|work ?tapes?"
    private val IN_BRACKETS = Regex("""\s*[(\[][^)\]]*\b(?:$EXTRA)\b[^)\]]*[)\]]""", RegexOption.IGNORE_CASE)
    private val AFTER_DASH = Regex("""\s*(?:\s[-–—|]|:)\s*[^-–—|:]*\b(?:$EXTRA)\b[^-–—|:]*$""", RegexOption.IGNORE_CASE)
    private val AT_END = Regex("""(?:\s+(?:the|studio|recording|recorded|album|lost|original|early|extra|other|and|&|\+))*\s+(?:$EXTRA)(?:\s+(?:vol\.?|volume|pt\.?|part|disc|cd)?\s*\d+)?\s*$""", RegexOption.IGNORE_CASE)

    /** The album without the words that say it's its sessions or demos, or "" when there are none (or nothing else). */
    fun parent(album: String): String {
        var t = album.trim()
        for (i in 0 until 4) {
            val was = t
            t = AT_END.replace(AFTER_DASH.replace(IN_BRACKETS.replace(t, ""), ""), "").trim().trimEnd('-', '–', '—', ':', '|', ',').trim()
            if (t == was) break
        }
        return if (t.equals(album.trim(), true) || norm(t).isEmpty()) "" else t
    }

    private val SMALL = setOf("and", "the", "a", "ep", "lp", "album")
    /** A name to compare by: editions aside, "+", "&" and "and" the same. */
    private fun key(album: String): String {
        val b = albumBase(album)
        return b.split(" ").filter { it !in SMALL }.joinToString(" ").ifEmpty { b }
    }

    /** Of a service's albums, the cover of the artist's album of this name (not an edition of it first), or null. */
    fun pick(artist: String, album: String, found: List<Found>): String? {
        val want = key(album)
        if (want.isEmpty()) return null
        val who = norm(artist)
        return found.filter { f -> f.cover.isNotEmpty() && !blank(f.cover) && key(f.title) == want &&
                (splitArtists(f.artist) + f.artist).any { norm(it) == who } }
            .minByOrNull { if (norm(it.title) == norm(album)) 0 else 1 }?.cover?.let(::safe)
    }

    /** Deezer's and Genius's pictures for "no cover". */
    private fun blank(u: String) = "/images/cover//" in u || "default_cover" in u || "assets.genius.com/images/default_" in u
    private fun safe(u: String) = if (u.startsWith("http://")) "https://" + u.removePrefix("http://") else u
}
