package org.omarchy.music

/** (8.4.35, the owner's: "songs that you ask for it to play… should only be getting gathered from songs that are in your
 *  library or on the device, never random streaming songs"; "play Soju by Hoax… it says it couldn't find… it is on my
 *  device") A song asked for by voice, found among yours only: the title as said (its number either way, a "(feat. …)"
 *  or "- Remastered" set aside, a track number in front too), then, of the songs of that title, the artist said or
 *  the one whose name sounds most like it. Then titles that sound like the one said, by that artist. */
object LibraryFind {
    class Song(val title: String, val artist: String)

    private val LEAD_NUMBER = Regex("^\\d{1,3}\\s+")
    /** A title as compared: tidied (cleanTitle), numbers as digits, a track number in front left off ("01 soju"). */
    fun titleKey(title: String): String = SpokenNumbers.key(cleanTitle(title)).let { k -> LEAD_NUMBER.replace(k, "").ifBlank { k } }
    private fun artistKey(a: String) = SpokenNumbers.key(a)

    /** Whether the artist said is this song's (any of its artists' words, or sounding alike). */
    private fun byArtist(said: String, artist: String): Boolean {
        if (said.isBlank()) return true
        val s = artistKey(said)
        val a = artistKey(artist)
        if (s.isBlank()) return true
        if (a == s || a.split(' ').containsAll(s.split(' ')) || a.contains(s)) return true
        return artist.split(Regex("\\s*(?:,|&|/| x | feat\\.? | ft\\.? | and )\\s*", RegexOption.IGNORE_CASE)).any { SoundAlike.close(said, it) }
    }

    /** The index in songs of the one asked for, or null. */
    fun best(title: String, artist: String, songs: List<Song>): Int? {
        val want = titleKey(title)
        if (want.isBlank()) return null
        val keys = songs.map { titleKey(it.title) }
        val titled = songs.indices.filter { keys[it] == want }
        // the title, by the artist said
        titled.firstOrNull { byArtist(artist, songs[it].artist) }?.let { return it }
        // the title, by the artist whose name sounds most like the one said ("Hopes": Hoax)
        if (titled.isNotEmpty()) {
            if (artist.isBlank()) return titled[0]
            SoundAlike.bestLoose(artist, titled.map { songs[it].artist })?.let { return titled[it] }
            if (titled.map { artistKey(songs[it].artist) }.distinct().size == 1 && SoundAlike.loose(artist, songs[titled[0]].artist) >= 0.3) return titled[0]
        }
        // a title that holds every word said, by the artist said
        val words = want.split(' ')
        songs.indices.firstOrNull { keys[it].split(' ').containsAll(words) && artist.isNotBlank() && byArtist(artist, songs[it].artist) }?.let { return it }
        // a title that sounds like it, by the artist said (or sounding like them)
        if (artist.isNotBlank()) {
            val theirs = songs.indices.filter { byArtist(artist, songs[it].artist) }
            SoundAlike.best(title, theirs.map { songs[it].title })?.let { return theirs[it] }
            // (8.4.36) looser, among that artist's songs only ("Sagu", "Sardu" by Hoax: Soju, as the PC heard it)
            SoundAlike.bestLoose(title, theirs.map { cleanTitle(songs[it].title) })?.let { return theirs[it] }
        }
        return null
    }
}
