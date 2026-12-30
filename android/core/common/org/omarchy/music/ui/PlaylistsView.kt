package org.omarchy.music.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.omarchy.music.Album
import org.omarchy.music.Dj
import org.omarchy.music.FolderItem
import org.omarchy.music.Music
import org.omarchy.music.SOURCES
import org.omarchy.music.Track

// Playlists (Music): folders, your playlists and one opened.

/** Your folders of playlists, as rows: in the Library tab and in Music › Playlists. */
internal fun androidx.compose.foundation.lazy.LazyListScope.folderRows(ui: Ui) {
    val folders = Music.playlistFolders.all()
    if (folders.isEmpty()) return
    // Select (a long press › Select): folders ticked together, with the options songs have (for the songs of your
    // playlists in them) and Delete… and Rename… for the folders themselves.
    val picking = ui.pickingIn("folders")
    val picked = ui.albumsPicked
    fun songs(f: org.omarchy.music.PlaylistFolder) = org.omarchy.music.YourPlaylists.folderSongs(f)
    fun askDelete(ids: List<String>) {
        val names = ids.mapNotNull { Music.playlistFolders.get(it)?.name }
        if (names.isEmpty()) return
        ui.confirm = ((if (names.size == 1) "Delete the folder “${names[0]}”?" else "Delete ${names.size} folders? " + names.joinToString(", ") { "“$it”" } + ".") +
            " The playlists in ${if (names.size == 1) "it" else "them"} stay, and show in your playlists again.") to {
            org.omarchy.music.YourPlaylists.deleteFolders(ids); picked.clear(); if (picking) ui.pickingAlbums = false }
    }
    item {
        if (picking) PickBar(ui, "folders", listOf(
            "Delete…" to { askDelete(picked.keys.toList()) },
            "Rename…" to {
                fun next(ids: List<String>) {
                    val f = ids.firstOrNull()?.let { Music.playlistFolders.get(it) } ?: return
                    ui.askName = Triple("Rename folder", f.name) { n -> Music.renameFolder(f.id, n); next(ids.drop(1)) }
                }
                next(picked.keys.toList())
            },
            "Download" to { Music.downloadPlaylists(picked.keys.flatMap { id -> Music.playlistFolders.get(id)?.playlists.orEmpty().filter { it.kind == "mine" }.map { it.id } }) }))
        else Section("FOLDERS")
    }
    items(folders.size, key = { "folder-${folders[it].id}" }) { i ->
        val f = folders[i]
        val n = f.playlists.size
        PlaylistRow(Album(f.id, f.name, "Folder · $n playlist${if (n != 1) "s" else ""}"), onLongClick = {
            if (picking) picked[f.id] = songs(f)
            else ui.choices = f.name to listOf(pinChoice(org.omarchy.music.Pin("listfolder", f.id, f.name)),
                "Rename…" to { ui.askName = Triple("Rename folder", f.name) { name -> Music.renameFolder(f.id, name) } },
                "Delete…" to { askDelete(listOf(f.id)) },
                "Select" to { ui.startPick("folders", f.id, songs(f)) })
        }, checked = if (picking) f.id in picked else null) {
            if (picking) { if (f.id in picked) picked.remove(f.id) else picked[f.id] = songs(f) }
            else ui.openFolder = f.id
        }
    }
}

/** A folder open: its playlists, yours and your services', each opening as it does anywhere. */
internal fun androidx.compose.foundation.lazy.LazyListScope.folderView(ui: Ui, f: org.omarchy.music.PlaylistFolder) {
    item { BackRow(f.name) { ui.openFolder = null } }
    item {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PinPill(org.omarchy.music.Pin("listfolder", f.id, f.name))
            Pill("Rename", quiet = true) { ui.askName = Triple("Rename folder", f.name) { n -> Music.renameFolder(f.id, n) } }
            Pill("Delete", quiet = true) { ui.confirm = "Delete the folder “${f.name}”? Its playlists stay where they are." to { Music.deleteFolder(f.id); ui.openFolder = null } }
        }
    }
    val every = f.playlists.filter { it.kind != "mine" || Music.lists.get(it.id) != null }   // yours deleted since: gone
    if (every.isEmpty()) { item { Empty("Nothing in it yet", "${LONG_PRESS.cap()} a playlist and pick this folder.") }; return }
    val items = every.filter { fits(ui, (if (it.kind == "mine") Music.lists.get(it.id)?.name else null) ?: it.title) }
    if (items.isEmpty()) { noneFound(ui); return }
    item { Section("${items.size} PLAYLIST${if (items.size != 1) "S" else ""}") }
    items(items.size, key = { "fi-${items[it].key}" }) { i ->
        val it = items[i]
        val mine = if (it.kind == "mine") Music.lists.get(it.id) else null
        val sub = if (mine?.smart != null) "smart" else if (mine != null) "yours" else "Playlist · ${SOURCES[it.source] ?: it.source}"
        val songs = if (mine?.smart != null) org.omarchy.music.SmartLists.songs(mine) else mine?.tracks   // a smart one's: as last worked out
        PlaylistRow(Album(it.id, mine?.name ?: it.title, sub, it.thumb, songs?.size?.toString() ?: ""),
            songs?.firstOrNull { t -> t.thumb.isNotEmpty() || t.isFile }?.let { t -> artModel(t) },
            onLongClick = { ui.confirm = "Take “${mine?.name ?: it.title}” out of “${f.name}”?" to { Music.removeFromFolder(f.id, it) } }) {
            ui.openFolder = null
            if (mine != null) { ui.tab = "music"; ui.musicView = if (mine.smart != null) "smartlists" else "playlists"; ui.openMine = mine.id; return@PlaylistRow }
            openServicePlaylist(ui, it.id, it.title, it.thumb, it.source)
        }
    }
}

/** A playlist's key for Show: All / Favorites only / Non-favorites only (see FavShown). */
internal fun playlistFavKey(id: String?) = "pl:" + id.orEmpty()

/** A playlist's Sort (as every list's), Show and Select all: the sort is kept for the playlist it is picked in (id); one
 *  never sorted follows the last pick anywhere. */
@Composable
internal fun PlaylistSortRow(id: String? = null, ui: Ui? = null, songs: List<Track> = emptyList(), mine: Boolean = false) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        SortDrop(Music.playlistSortOf(id), org.omarchy.music.songSorts(true), mapOf("order" to "Playlist order")) { Music.pickPlaylistSort(it, id) }
        FavMenu(playlistFavKey(id), inPlaylist = mine)   // Show: All / Favorites only / Non-favorites only…
        if (ui != null) SelectAll(ui, FavShown.only(playlistFavKey(id), songs))   // every song listed (what Show left)
    }
}

internal fun androidx.compose.foundation.lazy.LazyListScope.myPlaylists(ui: Ui, import: () -> Unit) {
    val open = ui.openMine?.let { Music.lists.get(it) }?.takeIf { it.smart == null }   // smart ones open in Smart playlists
    val folder = ui.openFolder?.let { Music.playlistFolders.get(it) }
    if (open != null) { minePlaylist(ui, open); return }
    if (folder != null) { folderView(ui, folder); return }
    run {   // your playlists and their folders
        // A new playlist syncs (⇄: the same on the phone and the PC) unless Settings › Your files › New playlists sync is
        // off; the second row makes the other kind
        item { ActionRow("＋  New playlist") { ui.askName = Triple("New playlist", "") { n -> Music.newPlaylist(n) } } }
        item {
            if (org.omarchy.music.Prefs.on(org.omarchy.music.SyncPlaylists.AUTO, true))
                ActionRow("＋  New playlist for this device only") { ui.askName = Triple("New playlist for this device only", "") { n -> Music.newPlaylist(n, synced = false) } }
            else ActionRow("⇄  New synced playlist") { ui.askName = Triple("New synced playlist", "") { n -> Music.newPlaylist(n, synced = true) } }
        }
        item { ActionRow("＋  New folder") { ui.askName = Triple("New folder", "") { n -> Music.newFolder(n) } } }
        // This week's mix: what you have been playing, with songs you haven't heard in a long while among them
        item { ActionRow("✦  Make this week's mix") { org.omarchy.music.YourPlaylists.weeklyMix() } }
        item {
            val busy = Music.importing
            if (busy != null) Text(busy, style = T.sub.copy(color = C.accent), modifier = Modifier.padding(12.dp))
            else ActionRow("⤓  Import a playlist (.m3u8)") { import() }
        }
        folderRows(ui)
        val lists = Music.lists.all()
        if (lists.isNotEmpty() && Music.playlistFolders.items.isNotEmpty()) item { Section("YOUR PLAYLISTS") }
        if (lists.isEmpty()) item {
            Section("NO PLAYLISTS YET")
            Text("Make one here, or $LONG_PRESS any song (or select a few) and pick Add to playlist.", style = T.sub,
                modifier = Modifier.padding(horizontal = 12.dp))
        }
        val plSort = sortNow("playlists", PLAYLISTS_SORTS)
        // A playlist in a folder shows in its folder only
        val inOrder = PlaylistOrder.sorted(org.omarchy.music.YourPlaylists.outsideFolders(lists).let { l -> ShownGroups.of("playlists", l) { { it.tracks } } }.filter { fits(ui, it.name) }) { pl -> pl.id }   // Your order: as you rearranged them
        val shown = org.omarchy.music.SortedLists.of("playlists", inOrder, plSort) { d -> org.omarchy.music.sortGroups(inOrder, plSort, d) { pl ->
            org.omarchy.music.GroupFacts(pl.name, songs = pl.tracks, created = pl.created, updated = pl.updated) } }
            .let { l -> ranked(ui, l) { it.name } }
        val picking = ui.pickingIn("playlists")
        val picked = ui.albumsPicked
        fun menu(pl: org.omarchy.music.Playlist) {
            if (picking) { picked[pl.id] = pl.tracks; return }
            val toGet = pl.tracks.count { !it.isFile && !Music.lib.has(it.id) }
            ui.choices = pl.name to listOfNotNull(pinChoice(org.omarchy.music.Pin("mine", pl.id, pl.name)),
                ("Download ($toGet song${if (toGet != 1) "s" else ""} not on this $DEVICE)" to { Music.downloadPlaylists(listOf(pl.id)) }).takeIf { toGet > 0 },
                "Put in a folder…" to { ui.folderFor = FolderItem.mine(pl) },
                (if (pl.synced == true) "Stop syncing" else "Sync with phone and PC") to { Music.setPlaylistSynced(pl.id, pl.synced != true) },
                ("Send a copy to the ${if (onPhone) "PC" else "phone"}" to { org.omarchy.music.PlaylistSend.send(pl) }).takeIf { org.omarchy.music.PlaylistSend.canSend },
                "Set a cover…" to { ui.playlistCoverFor = pl.id },
                ("Remove its cover" to { PlaylistCovers.clear(pl.id) }).takeIf { PlaylistCovers.of(pl.id) != null },
                "Select" to { ui.startPick("playlists", pl.id, pl.tracks) })
        }
        fun tapList(pl: org.omarchy.music.Playlist) {
            if (picking) { if (pl.id in picked) picked.remove(pl.id) else picked[pl.id] = pl.tracks; return }
            ui.openMine = pl.id
        }
        item {
            if (picking) PickBar(ui, "playlists", listOf(
                "Download" to { Music.downloadPlaylists(picked.keys.toList()) },
                "Delete…" to {
                    val ids = picked.keys.toList()
                    ui.confirm = ("Delete ${ids.size} playlist${if (ids.size != 1) "s" else ""}? " +
                        ids.mapNotNull { Music.lists.get(it)?.name }.joinToString(", ") { "“$it”" } + ". The songs stay in your music.") to {
                        ids.forEach { Music.deletePlaylist(it) }; picked.clear(); ui.pickingAlbums = false }
                },
                "Rename…" to {
                    fun next(ids: List<String>) {
                        val pl = ids.firstOrNull()?.let { Music.lists.get(it) } ?: return
                        ui.askName = Triple("Rename playlist", pl.name) { n -> Music.renamePlaylist(pl.id, n); next(ids.drop(1)) }
                    }
                    next(picked.keys.toList())
                },
                "Edit" to { picked.keys.firstOrNull()?.let { id -> picked.clear(); ui.pickingAlbums = false; ui.openMine = id } },
                "Favorite" to { Music.setFavorite(picked.values.flatten().distinctBy { it.id }, true) },
            ))
            else if (lists.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Select", false) { ui.startPick("playlists") }
                SortMenu("playlists", PLAYLISTS_SORTS, names = mapOf("order" to "Your order"))
                FavMenu("playlists", noun = "playlists")
                if (plSort == "order") Chip("Rearrange…", false) { ui.rearrange = RearrangeWhat.Playlists }
            }
        }
        if (lists.isNotEmpty()) shownNote("playlists", "playlists", shown)
        fun lay(some: List<org.omarchy.music.Playlist>) = laidOutItems(some, ui, key = { "pl-" + some[it].id }, names = { some[it].name }, row = { i ->
            val pl = some[i]
            val songs = pl.tracks
            val cover = songs.firstOrNull { it.thumb.isNotEmpty() || it.isFile }
            PlaylistRow(Album(pl.id, pl.name, ShownPlays.allText(songs), "", songs.size.toString()), PlaylistCovers.of(pl.id) ?: cover?.let { artModel(it) },
                onLongClick = { menu(pl) }, checked = if (picking) pl.id in picked else null,
                badge = org.omarchy.music.Sync.mark(pl), badgeOn = pl.synced == true) { tapList(pl) }
        }) { i, mod, compact ->
            val pl = some[i]
            val songs = pl.tracks
            val cover = songs.firstOrNull { it.thumb.isNotEmpty() || it.isFile }
            Tile(PlaylistCovers.of(pl.id) ?: cover?.let { artModel(it, tilePx(compact)) }, pl.shown, ShownPlays.songsAndPlays(songs), mod, compact, ico = Ico.PLAYLIST, lit = picking && pl.id in picked,
                onLongClick = { menu(pl) }) { tapList(pl) }
        }
        lay(shown.filter { it.discovery == null })
        // The discovery playlists: folded away under one row until you open it.
        val disc = shown.filter { it.discovery != null }
        if (disc.isNotEmpty()) {
            item(key = "disc-fold") {
                ActionRow("${if (Music.showDiscoveryLists) "▾" else "▸"}  Discovery playlists (${disc.size})") {
                    Music.showDiscoveryLists = !Music.showDiscoveryLists
                }
            }
            if (Music.showDiscoveryLists) lay(disc)
        }
        return
    }
}

/** One of your playlists, open (from Playlists, Pinned or Discovery). */
internal fun androidx.compose.foundation.lazy.LazyListScope.minePlaylist(ui: Ui, open: org.omarchy.music.Playlist) {
    // Find duplicates, open: its songs in it more than once, in place of the playlist's songs until Back
    Music.playlistDupes?.takeIf { it.id == open.id }?.let { playlistDupesView(ui, it); return }
    item { BackRow(open.shown) { ui.openMine = null } }
    // (its own songs and streaming ones: everything, only your music or only streaming, as its dropdown says)
    // (9.0.5, the owner's) Show › In my music, not in this playlist: those songs, in place of its own (outside; null: not picked)
    val lacks = FavShown.of(playlistFavKey(open.id)) == org.omarchy.music.FavShownRules.OUTSIDE
    val sorted = ListFrom.filter("playlist", open.tracks).let { if (lacks) it else Music.sortedPlaylist(it, open.id) }   // (one of the two sorted: they'd share a place)
    val found = if (lacks) org.omarchy.music.NotInPlaylist.of(open) else null
    val outside = if (lacks) Music.sortedPlaylist(found.orEmpty(), open.id) else null
    item {
        // (9.0.5) songs whose file is only on the other device: their covers looked up, as for any song that streams
        LaunchedEffect(open.id, Music.musicVersion) { TopArt.lookUp { open.tracks.filter { it.isFile && it.thumb.isEmpty() && !org.omarchy.music.FilesHere.here(it) }
            .map { it.copy(source = "lastfm", file = null) } } }
        ListActions(outside ?: FavShown.only(playlistFavKey(open.id), sorted), onDj = { ui.djFrom(Dj.From("playlist", id = open.id)) }, extra = listOfNotNull(
            // Its own order (the Order sort), put the way you want: drag the songs
            ("Rearrange songs" to { Music.pickPlaylistSort("order", open.id); ui.rearrange = RearrangeWhat.Songs(open.id) }).takeIf { open.tracks.size > 1 },
            // Songs in it more than once (the same song twice, or two copies of it): Keep or Remove each
            ("Find duplicates" to { ui.dupeRemove.keys.removeAll { it.startsWith("pl:") }; Music.findPlaylistDupes(open.id) }).takeIf { open.tracks.size > 1 },
            "Rename" to { ui.askName = Triple("Rename playlist", open.name) { n -> Music.renamePlaylist(open.id, n) } },
            (if (open.synced == true) "Stop syncing" else "Sync with phone and PC") to { Music.setPlaylistSynced(open.id, open.synced != true) },
            ("Send a copy to the ${if (onPhone) "PC" else "phone"}" to { org.omarchy.music.PlaylistSend.send(open) }).takeIf { org.omarchy.music.PlaylistSend.canSend },
            "Set a cover…" to { ui.playlistCoverFor = open.id },
            ("Remove its cover" to { PlaylistCovers.clear(open.id) }).takeIf { PlaylistCovers.of(open.id) != null },
            // A discovered playlist: review just its songs (download them or let them go).
            if (open.discovery?.role == "discovered" && open.tracks.isNotEmpty()) "Review" to { ui.reviewFor = open } else null,
            "Delete" to { ui.confirm = "Delete the playlist “${open.name}”? The songs stay where they are." to { Music.deletePlaylist(open.id); ui.openMine = null } },
            "Export" to { ui.exportFor = open.name to sorted },
        ), pin = org.omarchy.music.Pin("mine", open.id, open.name))
    }
    if (open.tracks.isEmpty()) item { Empty("No songs in it yet", "${LONG_PRESS.cap()} a song anywhere and pick Add to playlist.") }
    else if (outside != null) {
        item {
            PlaylistSortRow(open.id, ui, outside, mine = true)
            Text(when {
                found == null -> "Looking through your music…"
                outside.isEmpty() -> org.omarchy.music.FavShownRules.none(org.omarchy.music.FavShownRules.OUTSIDE)
                else -> "%,d song%s in your music that %s in “%s”. %s one (or Select all) and pick Add to “%s”.".format(outside.size, if (outside.size != 1) "s" else "",
                    if (outside.size != 1) "aren't" else "isn't", open.shown, LONG_PRESS.cap(), open.name)
            }, style = T.sub, modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
            if (outside.isNotEmpty()) Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) {
                Pill("Add all %,d to this playlist".format(outside.size), quiet = true) {
                    ui.confirm = "Add all %,d song%s to “%s”?".format(outside.size, if (outside.size != 1) "s" else "", open.name) to { Music.addToPlaylist(open.id, outside) } }
            }
        }
        tracks(outside, ui, "outside")
    }
    else {
        item { ListFromMenu("playlist", open.tracks); PlaylistSortRow(open.id, ui, sorted, mine = true) }
        if (sorted.isEmpty()) item { Empty("None of that kind in it", "Pick Everything in the dropdown above to see all its songs.") }
        tracks(sorted, ui, "mine", playlistId = open.id, fav = playlistFavKey(open.id))
    }
}
