package org.omarchy.music

/** Listen later: the songs you put aside to hear another time (see [ListenLaterRules]). It is kept as a playlist of
 *  yours named "Listen later", made the first time you add to it, so it is saved, backed up and shown with your
 *  other playlists too, and can be synced like any of them; the Listen later tab is that playlist's songs. */
object ListenLater {
    private const val ID = "listen_later_id"

    /** The playlist behind it (the one remembered, else one of that name), or null: nothing was ever added. */
    fun playlist(): Playlist? =
        Prefs.text(ID).takeIf { it.isNotEmpty() }?.let { Music.lists.get(it) } ?: Music.lists.named(ListenLaterRules.NAME)

    /** Synced with the other device (Settings › Remote & sync › Playlists that sync) or not. The two devices' lists
     *  then become one with the songs of both ([SyncPlaylists.oneOfEach]). Turned on before anything was put aside, the
     *  (empty) list is made, so there is something to sync. */
    fun setSynced(on: Boolean) {
        val pl = playlist() ?: if (on) Music.lists.create(ListenLaterRules.NAME) else return
        Prefs.setText(ID, pl.id)
        Music.setPlaylistSynced(pl.id, on)
    }

    /** The playlist behind it, made if nothing was ever put aside (a playlist sent from the other device lands on it). */
    fun ensure(): Playlist = (playlist() ?: Music.lists.create(ListenLaterRules.NAME)).also { Prefs.setText(ID, it.id) }

    /** Its songs, the last added first. */
    fun tracks(): List<Track> = playlist()?.tracks.orEmpty().asReversed()

    fun has(t: Track): Boolean = playlist()?.tracks?.any { it.id == t.id } == true

    /** New releases put on it (6.0: New releases' menu and Select, and the widgets): each release's songs are found on
     *  your services first, as playing it does; say: a widget's own line for how it goes (null: the app's notes). */
    fun addReleases(rs: List<NewReleases.Release>, say: ((String) -> Unit)? = null) {
        if (rs.isEmpty()) return
        val tell = say ?: { Music.toast(it) }
        tell("Finding the songs of " + if (rs.size == 1) "“${rs[0].title}”…" else "${rs.size} releases…")
        Music.bg({ rs.flatMap { r -> runCatching { Music.releaseTracks(r) }.getOrNull().orEmpty() } }) { songs, _ ->
            if (songs.isNullOrEmpty()) tell(if (rs.size == 1) ReleaseLookup.whyNot(rs[0]) else "None of them could be found on your services")
            // (in the app, add's own note says how many went on; a widget gets a line of its own)
            else { add(songs); say?.invoke(if (rs.size == 1) "“${rs[0].title}” is on Listen later" else "${rs.size} releases are on Listen later") }
        }
    }

    /** Put songs on it (the ones on it already are left where they are), and say how many went on. */
    fun add(tracks: List<Track>) {
        if (tracks.any { it.source == SoundCloud.KEY }) Music.toast("SoundCloud songs can't go on Listen later: like them on SoundCloud instead")
        val ok = tracks.filter { it.source != SoundCloud.KEY }.distinctBy { it.id }
        if (ok.isEmpty()) return
        val pl = playlist() ?: Music.lists.create(ListenLaterRules.NAME)
        Prefs.setText(ID, pl.id)
        val new = Music.lists.add(pl.id, ok)
        Music.toast(ListenLaterRules.addedText(ok.size, new))
        Music.musicVersion++
    }

    /** Take songs off it (heard, or not wanted after all). */
    fun remove(tracks: List<Track>) {
        val pl = playlist() ?: return
        val ids = tracks.map { it.id }.toSet()
        val n = pl.tracks.count { it.id in ids }
        if (n == 0) return
        Music.lists.remove(pl.id, ids)
        Music.toast(ListenLaterRules.removedText(n))
        Music.musicVersion++
    }
}
