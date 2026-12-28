package org.omarchy.music

import kotlinx.coroutines.launch

/** Your playlists and the folders you keep them in: making, naming, filling and deleting them, copying a service's
 *  playlist into yours, and downloading whole playlists. The playlists themselves are kept by [Playlists] and the
 *  folders by [PlaylistFolders]; this is what the screens ask for, with what it tells you. [Music] keeps the names
 *  the screens call and hands on. */
object YourPlaylists {
    private val lists get() = Music.lists
    private val folders get() = Music.playlistFolders
    private fun toast(text: String) = Music.toast(text)
    private fun changed() { Music.musicVersion++ }

    // ---- your playlists ----
    fun create(name: String, synced0: Boolean? = null): String {
        val made = lists.create(name, synced = synced0)
        val id = made.id; val synced = made.synced == true
        toast(if (synced) "Made the synced playlist “$name”: it's on the ${if (Remote.paired) "PC" else "other device"} too after the next sync" else "Made “$name”")
        changed()
        return id
    }

    /** What adding songs to a playlist says: asked is how many you added, new how many of them weren't in it. */
    fun addedText(name: String, asked: Int, new: Int): String = when {
        new == 0 -> "Already in “$name”"
        asked == 1 -> "Added to “$name”"
        else -> "$new songs added to “$name”" + if (new < asked) " (${asked - new} were in it)" else ""
    }

    /** The same for several playlists at once: added is each one's name and how many of the songs were new to it. */
    fun addedText(asked: Int, added: List<Pair<String, Int>>): String {
        if (added.size == 1) return addedText(added[0].first, asked, added[0].second)
        val (got, had) = added.partition { it.second > 0 }
        fun names(l: List<Pair<String, Int>>) = l.take(3).joinToString(", ") { "“${it.first}”" } + if (l.size > 3) " and ${l.size - 3} more" else ""
        if (got.isEmpty()) return "Already in " + names(had)
        return (if (asked == 1) "Added to " else "$asked songs added to ") + names(got) + when {
            had.isNotEmpty() -> " (already in ${names(had)})"
            got.any { it.second < asked } -> " (without the ones already there)"
            else -> ""
        }
    }

    fun add(id: String, tracks: List<Track>) = addAll(listOf(id), tracks)

    /** The songs into each of these playlists (9.1.7, the owner's: several ticked at once). */
    fun addAll(ids: List<String>, tracks: List<Track>) {
        val to = ids.distinct().mapNotNull { lists.get(it) }.ifEmpty { return }
        if (tracks.any { it.source == SoundCloud.KEY }) toast("SoundCloud songs can't go in your playlists: like them on SoundCloud instead")
        // A streaming song you have as your own file (or a download) goes in as yours: your files come first, and the
        // same song can't be in a playlist twice, once streamed and once yours
        val ok = tracks.filter { it.source != SoundCloud.KEY }.map { Music.localOf(it) }
        if (ok.isEmpty()) return
        toast(addedText(ok.size, to.map { it.name to lists.add(it.id, ok) }))
        changed()
    }

    /** Streaming songs in your playlists that you have as your own file or download (the same song: name, artist and
     *  version, as [YourCopies.localOf] tells): your copy in their place, or, where your copy is in the playlist already,
     *  the streamed one taken out. They came in as streams before you had the song, from the other device's copy of a
     *  synced playlist, or from a service's list. Run after your folders are read; the playlists changed sync. */
    private var localBusy = false
    private var localAgain = false   // (asked for while it was at it: gone through once more after, or a song just added stayed a stream)
    fun localFirst() {
        if (localBusy) { localAgain = true; return }
        val streams = lists.items.flatMap { it.tracks }.filter { !it.isFile && !Music.lib.has(it.id) }.distinctBy { it.id }
        if (streams.isEmpty()) return
        localBusy = true
        Music.bg({
            streams.mapNotNull { t -> Music.localOf(t).takeIf { it.id != t.id && (it.isFile || Music.lib.has(it.id)) }?.let { t.id to it.slim() } }.toMap()
        }) { swap, _ ->
            localBusy = false
            if (localAgain) { localAgain = false; Music.scope.launch { localFirst() } }   // (after this one's swaps are in)
            if (swap.isNullOrEmpty()) return@bg
            val had = lists.items.sumOf { p -> p.tracks.count { it.id in swap } }
            lists.remap({ t -> swap[t.id] ?: t }, touch = true)
            changed()
            toast("Your own files in place of $had streaming song${if (had != 1) "s" else ""} in your playlists")
        }
    }

    fun remove(id: String, ids: Set<String>) { lists.remove(id, ids); changed() }
    fun rename(id: String, name: String) { lists.rename(id, name); changed() }

    /** Settings a playlist to sync with the other device (Sync), or not. */
    fun setSynced(id: String, on: Boolean) {
        // A discovery playlist and its discovered one go together: one without the other would be half a pair there
        val artist = lists.get(id)?.discovery?.artist?.trim()
        val ids = if (artist == null) listOf(id) else lists.all().filter { it.discovery?.artist?.trim().equals(artist, ignoreCase = true) }.map { it.id }
        ids.forEach { lists.setSynced(it, on) }
        changed()
        toast(if (on) "Set to sync. " + SyncPlaylists.notice(Prefs.on(SyncPlaylists.AUTO_SYNC)) else "Not synced any more: each device keeps its own copy")
        if (on) Sync.soon()
    }

    /** Every playlist you have set to sync (Playlists that sync › Switch them all on): the ones made before new
     *  playlists synced by themselves. */
    fun syncAll() {
        val todo = lists.all().filter { it.synced != true }
        todo.forEach { lists.setSynced(it.id, true) }
        changed()
        toast(if (todo.isEmpty()) "All your playlists sync already" else "%,d more playlist%s set to sync: Sync now sends them".format(todo.size, if (todo.size != 1) "s" else ""))
    }

    /** A playlist of yours deleted: out of every folder too. */
    fun delete(id: String) {
        lists.get(id)?.let { toast("Deleted “${it.name}”") }
        folders.forget("mine::$id")
        lists.delete(id)
        changed()
    }

    /** The weekly mix (WeeklyMixRules): made into the playlist "Weekly mix" (its songs replaced each time it is made). */
    fun weeklyMix() {
        toast("Making this week's mix…")
        Music.bg({
            val t = TasteService.get()
            val at = now().toLong()
            val recentKeys = t.recent.map { songKey(it) }.toSet()
            val songs = WeeklyMixRules.pick(t.recent, Music.mySongs(), { t.last[t.apart.key(it)] }, at, { songKey(it).toString() }, at / (7 * 86_400L))
            songs.map { Music.mineOf(it) } to songs.count { songKey(it) !in recentKeys }
        }) { r, err ->
            val (songs, old) = r ?: (emptyList<Track>() to 0)
            if (songs.isEmpty()) { toast(if (err != null) "Couldn't make the mix: ${err.message?.take(80)}" else WeeklyMixRules.said(0, 0)); return@bg }
            val pl = lists.named(WeeklyMixRules.NAME) ?: lists.create(WeeklyMixRules.NAME)
            lists.replaceTracks(pl.id, songs.map { it.slim() })
            changed()
            toast(WeeklyMixRules.said(songs.size, old))
        }
    }

    // ---- folders of playlists ----
    fun newFolder(name: String, item: FolderItem? = null) {
        val f = folders.create(name)
        if (item != null) { folders.add(f.id, item); toast("Put “${item.title}” in the new folder “$name”") }
        changed()
    }

    fun renameFolder(id: String, name: String) { folders.rename(id, name); changed() }

    fun deleteFolder(id: String) {
        folders.get(id)?.let { toast("Deleted the folder “${it.name}”") }
        folders.delete(id)
        changed()
    }

    fun addToFolder(id: String, item: FolderItem) {
        val f = folders.get(id) ?: return
        toast(if (folders.add(id, item)) "Put “${item.title}” in “${f.name}”" else "“${item.title}” is in “${f.name}” already")
        changed()
    }

    fun removeFromFolder(id: String, item: FolderItem) { folders.remove(id, item.key); changed() }

    /** The playlists that are in a folder (their [FolderItem.key]s): they show in their folder only. */
    fun inFolders(): Set<String> = folders.items.flatMapTo(HashSet()) { f -> f.playlists.map { it.key } }

    /** Of your playlists, the ones in no folder: the list beside the folders shows these. */
    fun outsideFolders(mine: List<Playlist>): List<Playlist> = inFolders().let { inside -> mine.filter { FolderItem.mine(it).key !in inside } }

    /** Of a service's playlists, the ones in no folder. */
    fun outsideFolders(theirs: List<Album>, source: String): List<Album> =
        inFolders().let { inside -> theirs.filter { FolderItem.service(it, source).key !in inside } }

    /** The songs of your playlists in the folder, each once (a service's playlists in it aren't read for this). */
    fun folderSongs(f: PlaylistFolder): List<Track> =
        f.playlists.filter { it.kind == "mine" }.flatMap { lists.get(it.id)?.tracks ?: emptyList() }.distinctBy { it.id }

    /** Folders deleted together: their playlists stay, and show beside the folders again. */
    fun deleteFolders(ids: Collection<String>) {
        val names = ids.mapNotNull { folders.get(it)?.name }
        ids.forEach { folders.delete(it) }
        if (names.isNotEmpty()) toast(if (names.size == 1) "Deleted the folder “${names[0]}”" else "Deleted ${names.size} folders")
        changed()
    }

    // ---- a service's playlists, copied into yours ----
    /** What importing one playlist says: made new here, or one of yours by that name given the songs it hadn't got. */
    fun importedText(name: String, service: String?, new: Int, wasHere: Boolean): String =
        if (!wasHere) "Imported “$name” from $service: $new songs. Open it in your playlists to download it"
        else "“$name” was imported already: $new new song${if (new != 1) "s" else ""} added"

    /** What importing all of a service's playlists says at the end. */
    fun importedAllText(service: String?, all: Int, failed: Int, songs: Int): String =
        "Imported ${all - failed} of $all $service playlists ($songs songs)" + if (failed > 0) ", $failed couldn't be read" else ""

    /** Copy a service's playlist (Tidal, YouTube Music, Deezer, Apple Music, Spotify) into your playlists here, its
     *  songs streaming as they are until you download them. A playlist of yours with the same name gets the songs it
     *  hasn't got (importing again brings in what was added there since). */
    fun importFrom(key: String, pl: Album, quiet: Boolean = false, done: ((Int) -> Unit)? = null) {
        if (key == SoundCloud.KEY) { if (!quiet) toast(SoundCloud.APART); done?.invoke(-1); return }
        val src = Music.sources[key] ?: run { toast("Sign in to ${SOURCES[key]} first"); return }
        if (!quiet) toast("Importing “${pl.title}”…")
        Music.bg({ src.playlist(pl.id) }) { tracks, err ->
            if (tracks == null) {
                val why = err?.let { ImportNotes.why(it) } ?: "the service sent nothing back"
                if (!quiet) { ImportNotes.failed("playlists", RuntimeException("“${pl.title}” from ${SOURCES[key]}: $why")); toast("Import failed: $why") }
                done?.invoke(-1); return@bg
            }
            val name = pl.title.ifBlank { "${SOURCES[key]} playlist" }
            val mine = lists.all().firstOrNull { it.name.equals(name, ignoreCase = true) }
            val id = mine?.id ?: lists.create(name).id
            val n = lists.add(id, tracks)
            changed()
            if (!quiet) importedText(name, SOURCES[key], n, wasHere = mine != null).let { ImportNotes.ok("playlists", it); toast("Import worked: $it") }
            done?.invoke(n)
        }
    }

    /** Every playlist of yours on that service imported, one after another. */
    fun importAllFrom(key: String, todo: List<Album>) {
        if (key == SoundCloud.KEY) { toast(SoundCloud.APART); return }
        if (todo.isEmpty()) return
        toast("Importing ${todo.size} ${SOURCES[key]} playlists…")
        var i = 0; var songs = 0; var failed = 0
        fun next() {
            if (i >= todo.size) {
                val text = importedAllText(SOURCES[key], todo.size, failed, songs)
                if (failed == todo.size) ImportNotes.failed("playlists", RuntimeException("none of the ${todo.size} ${SOURCES[key]} playlists could be read"))
                else ImportNotes.ok("playlists", text)
                toast(if (failed == todo.size) "Import failed: none of the playlists could be read" else "Import worked: $text"); return
            }
            importFrom(key, todo[i++], quiet = true) { n -> if (n < 0) failed++ else songs += n; next() }
        }
        next()
    }

    /** The songs of these playlists that aren't on this device yet: each once, your song files and the ones
     *  downloaded already left out. */
    fun toDownload(ids: Collection<String>): List<Track> =
        ids.flatMap { lists.get(it)?.tracks ?: emptyList() }.distinctBy { it.id }.filter { !it.isFile && !Music.lib.has(it.id) }

    /** Download every song of these playlists that isn't on this device yet: your song files are skipped, and so are
     *  songs downloaded already (and Copies decides about songs you have another copy of). */
    fun download(ids: Collection<String>) {
        if (toDownload(ids).isEmpty()) { toast("Every song there is downloaded or one of your files already"); return }
        Music.download(ids.flatMap { lists.get(it)?.tracks ?: emptyList() }.distinctBy { it.id })
    }

    /** Write tracks as an .m3u8 playlist to uri (a file you picked). */
    fun exportM3u8(uri: String, tracks: List<Track>) {
        Music.bg({
            val text = m3u8Text(tracks) { t ->
                val f = Music.lib.items[t.id]?.file ?: t.file
                f?.let { a -> Music.local.paths[a]?.let { p -> "/storage/emulated/0/$p" + (Music.ctx.displayName(a) ?: "") } ?: if (a.startsWith("/")) a else null }
            }
            Music.ctx.openOut(uri)!!.use { it.write(text.toByteArray()) }
        }) { _, err -> toast(if (err != null) "Couldn't save the playlist: ${err.message?.take(80)}" else "Playlist saved: ${tracks.size} songs") }
    }
}
