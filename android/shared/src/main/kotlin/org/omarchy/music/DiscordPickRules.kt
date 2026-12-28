package org.omarchy.music

/** (9.1.7, the owner's: "I could right-click an album or a song that's in an album and say, wrong Discord cover displayed,
 *  and find the address for the photo on Google myself") The picture you gave Discord for an album: one address for every
 *  song of the album, or for the one song when it has no album. A line each (artist, album, title, address, when), so two
 *  devices' lists merge line by line; it syncs and is in backups. */
object DiscordPickRules {
    /** (not "discord…": switches of that name are each device's own) */
    const val PREF = "cover_links"
    const val OPTION = "Wrong Discord cover displayed…"

    data class Pick(val artist: String, val album: String, val title: String, val url: String, val at: Long)

    private fun tidy(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()

    /** What the address is for: the album (its editions as one; sessions are an album of their own), else the song. */
    fun of(title: String, album: String): String = if (album.isNotBlank()) "a|" + PlaysApart.albumKey(album) else "t|" + norm(cleanTitle(title))
    private fun Pick.what() = of(title, album)
    private fun artists(credit: String): Set<String> = (splitArtists(credit) + credit).mapTo(HashSet()) { norm(it) }.apply { remove("") }

    fun parse(text: String): List<Pick> = text.split('\n').mapNotNull { l ->
        val f = l.split('\t')
        if (f.size < 5 || DiscordCoverRules.usable(f[3]) == null) null else Pick(f[0], f[1], f[2], f[3], f[4].toLongOrNull() ?: 0)
    }
    fun write(picks: List<Pick>): String = picks.joinToString("\n") { p -> listOf(p.artist, p.album, p.title, p.url, p.at.toString()).joinToString("\t") { tidy(it) } }

    /** The address given for the song: its album's by any artist of it, the newest one (both devices may have given one). */
    fun find(picks: List<Pick>, title: String, artist: String, album: String): Pick? {
        if (picks.isEmpty()) return null
        val what = of(title, album); val who = artists(artist)
        return picks.filter { p -> p.what() == what && artists(p.artist).any { it in who } }.maxByOrNull { it.at }
    }

    /** With an address for this song's album: the ones given before for it are gone. */
    fun set(picks: List<Pick>, p: Pick): List<Pick> = cleared(picks, p.title, p.artist, p.album) +
        p.copy(title = if (p.album.isBlank()) p.title else "")
    fun cleared(picks: List<Pick>, title: String, artist: String, album: String): List<Pick> {
        val what = of(title, album); val who = artists(artist)
        return picks.filterNot { p -> p.what() == what && artists(p.artist).any { it in who } }
    }

    private val ADDRESS = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val WRAPPED = Regex("""^https?://(?:www\.)?google\.[a-z.]+/(?:imgres|url)\?(.*)$""", RegexOption.IGNORE_CASE)

    /** The picture's address in what was pasted, or null when there's none. A link of Google Images' own holds the
     *  picture's address inside it: that one is taken. */
    fun address(pasted: String): String? {
        var u = ADDRESS.find(pasted.trim())?.value ?: return null
        WRAPPED.find(u)?.let { m ->
            val q = m.groupValues[1].substringBefore('#').split('&')
            val inside = q.firstOrNull { it.startsWith("imgurl=") } ?: q.firstOrNull { it.startsWith("url=") } ?: return null
            u = runCatching { java.net.URLDecoder.decode(inside.substringAfter('='), "UTF-8") }.getOrNull()?.takeIf { ADDRESS.matches(it) } ?: return null
        }
        return if (u.startsWith("http://", true)) "https://" + u.substring(7) else "https://" + u.substring(8)
    }

    /** Why what was pasted can't be used, in plain words; "" when its address can be tried. */
    fun problem(pasted: String): String {
        val u = address(pasted)
        return when {
            pasted.isBlank() -> ""
            pasted.trim().startsWith("data:", true) -> "That is the picture itself, not its address. Tap the picture on Google first so it opens large, then copy its address."
            u == null -> "That isn't a picture's address: it starts with https://"
            DiscordCoverRules.usable(u) == null -> "That address is too long for Discord (${u.length} characters, 256 at most). Try the same picture from another site."
            else -> ""
        }
    }
    const val NO_PICTURE = "No picture opens at that address: it may be the page the picture is on. Copy the address of the picture itself."
    const val NO_NET = "Couldn't check that address: that site isn't answering, or you're offline. Try again."

    /** Google Images, searched for the album (in the browser). */
    fun search(artist: String, name: String): String = "https://www.google.com/search?tbm=isch&q=" +
        java.net.URLEncoder.encode("${artist.trim()} ${name.trim()} album cover".trim(), "UTF-8")
}
