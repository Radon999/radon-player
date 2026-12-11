package org.omarchy.music

/** Settings › Playback › Songs excluded from Auto mono: songs that play in stereo even while Auto mono has mono on.
 *  A few songs are made to be heard in stereo and lose something in mono (a quiet part that all but disappears when
 *  the two sides are mixed: “Pre-Occupied” by Jon Bellion); every other song is still mixed. The rules alone: the list
 *  as it is kept (a song a line, so two devices' lists merge line by line) and whether a song is on it. Mono turned on
 *  by hand (the Mono switch) is not Auto mono, and isn't changed by this list. */
object AutoMonoSkipRules {
    const val PREF = "auto_mono_skip"

    data class Song(val title: String, val artist: String) {
        val key: String get() = songPickKey(title, artist)
    }

    private fun tidy(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()

    fun parse(text: String): List<Song> = text.split('\n').mapNotNull { l ->
        val f = l.split('\t')
        if (f[0].isBlank()) null else Song(f[0], f.getOrNull(1).orEmpty())
    }
    fun write(songs: List<Song>): String = songs.joinToString("\n") { tidy(it.title) + "\t" + tidy(it.artist) }

    /** Whether the song is on the list: by its name and lead artist, so every copy and version of it counts (your file,
     *  the stream, another album's). */
    fun has(songs: List<Song>, title: String, artist: String): Boolean = songPickKey(title, artist).let { k -> songs.any { it.key == k } }

    fun added(songs: List<Song>, s: Song): List<Song> = if (s.title.isBlank() || has(songs, s.title, s.artist)) songs else songs + s
    fun removed(songs: List<Song>, s: Song): List<Song> = songs.filter { it.key != s.key }

    /** Auto mono for the song playing: on when Auto mono would have it on and the song isn't excluded. */
    fun monoFor(autoOn: Boolean, excluded: Boolean): Boolean = autoOn && !excluded

    fun count(n: Int): String = if (n == 0) "" else "%,d song%s".format(n, if (n == 1) "" else "s")
}
