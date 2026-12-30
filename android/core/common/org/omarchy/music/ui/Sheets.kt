package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.statusBarsPadding
import org.omarchy.music.LastFm
import org.omarchy.music.Music
import org.omarchy.music.Remote
import org.omarchy.music.Updater
import androidx.compose.runtime.LaunchedEffect
import org.omarchy.music.SOURCES
import org.omarchy.music.Services
import org.omarchy.music.Tidal

@Composable
fun Sheets(ui: Ui) {
    when (ui.sheet) {
        "accounts" -> AccountsSheet(ui)
        "eq" -> EqSheet(ui)
        "lookmaker" -> LookMaker(ui, ui.makerEdit)
        "layoutmaker" -> LayoutMaker(ui, ui.makerEdit)
        "thememaker" -> ThemeMaker(ui, ui.makerEdit)
        "vismaker" -> VisMaker(ui, ui.makerEdit)
        "wrapmaker" -> WrapMaker(ui, ui.makerEdit)
        "cardmaker" -> CardMaker(ui, ui.makerEdit)
        "colourmaker" -> ColourMaker(ui, ui.makerEdit)
        "tidal-login" -> {
            // Made once for this sign-in: making the address makes the secret half of the sign-in too, and the screen
            // drawn again (coming back from your mail with Tidal's code) made a new one, which Tidal's answer didn't fit
            val loginAt = remember { Music.tidal.loginUrl() }
            WebLogin(loginAt, { it.startsWith(Tidal.REDIRECT) }) { url ->
                ui.sheet = "accounts"; if (url != null) Music.tidalLoggedIn(url)
            }
        }
        "ytm-login" -> WebLogin("https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true&continue=" +
            "https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F",
            { it.startsWith("https://music.youtube.com") && Services.ytmCookiesReady() }) { url ->
            ui.sheet = "accounts"; if (url != null) Services.ytmSignedIn()
        }
        "apple-login" -> WebLogin("https://music.apple.com/login", { Services.appleCookiesReady() }, desktop = true) { url ->
            ui.sheet = "accounts"; if (url != null) Services.appleSignedIn()
        }
        "deezer-login" -> WebLogin("https://www.deezer.com/login", { Services.deezerCookiesReady() }, desktop = true) { url ->
            ui.sheet = "accounts"; if (url != null) Services.deezerSignedIn()
        }
        "spotify-login" -> {
            val loginAt = remember { org.omarchy.music.SpotifyLogin.loginUrl() }   // once, as Tidal's above
            WebLogin(loginAt, { it.startsWith(org.omarchy.music.Spotify.REDIRECT) }) { url ->
                ui.settingsOpen += "Accounts"; ui.sheet = "accounts"; if (url != null) org.omarchy.music.SpotifyLogin.finish(url)
            }
        }
        "soundcloud-login" -> {
            val loginAt = remember { (Music.sources[org.omarchy.music.SoundCloud.KEY] as? org.omarchy.music.SoundCloud)?.loginUrl() ?: "about:blank" }
            WebLogin(loginAt, { it.startsWith(org.omarchy.music.SoundCloud.REDIRECT) }) { url ->
                ui.settingsOpen += "Accounts"; ui.sheet = "accounts"; if (url != null) org.omarchy.music.SoundCloud.finish(url)
            }
        }
        "lastfm-login" -> WebLogin(LastFm.authUrl(), { LastFm.authDone(it) }) { url ->
            ui.sheet = "accounts"; LastFm.finishLogin(quiet = url == null)
        }
        "wrapped" -> WrappedScreen { ui.sheet = null }
    }
    ui.pickPlaylistFor?.let { tracks -> PlaylistPicker(ui, tracks) }
    ui.folderFor?.let { item -> FolderPicker(ui, item) }
    ui.editTagsFor?.let { tracks -> TagsDialog(ui, tracks) }
    ui.cutFor?.let { t -> CutDialog(ui, t) }
    ui.sceneFixFor?.let { t -> SceneFixDialog(ui, t) }
    CutQueueAsk()
    SavedShareDialog()
    ui.playsFor?.let { t -> PlayEditDialog(ui, t) }
    if (ui.menuEdit) MenuOptionsDialog(ui)
    SceneBook.editing?.let { m -> androidx.compose.runtime.key(m.id) { SceneEditDialog(m) } }
    SceneBook.choosing?.let { SceneBaseDialog(it) }
    SceneBook.copying?.let { SceneCopyDialog(it) }
    Convert.asking?.let { ConvertDialog(it) }
    SceneBook.gallery?.let { SceneGallery(it) }
    ui.taggerFor?.let { tracks -> TaggerSheet(ui, tracks) }
    ui.moodVerdict?.let { (tracks, right) -> MoodVerdictSheet(ui, tracks, right) }
    ToolScreens(ui)
    if (ui.guide) GuideScreen(ui)
    if (ui.changelog) GuideScreen(ui, changelog = true)
    WhatsNewCard(ui)
    if (ui.jointArtists) JointArtistsScreen(ui)
    if (ui.similarArtists) SimilarArtistsScreen(ui)
    if (ui.duplicates) DuplicatesScreen(ui)
    if (ui.statHides) StatHidesScreen(ui)
    if (ui.transitionPairs) TransitionPairsScreen(ui)
    if (ui.autoMonoSkip) AutoMonoSkipScreen(ui)
    ui.pairFirst?.let { f -> PairAdder(f) { ui.pairFirst = null } }
    ui.collageFor?.let { kind -> CollageSheet(ui, kind) }
    ui.cardFor?.let { kind -> CardSheet(ui, kind) }
    DeleteDialog(ui)
    DeleteThereDialog(ui)
    Music.importReport?.let { ImportReportDialog(it) }
    ui.coverFor?.let { albums -> CoverDialog(ui, albums) }
    ui.artistPictureFor?.let { name -> ArtistPictureDialog(ui, name) }
    ui.artistBioFor?.let { name -> ArtistBioDialog(ui, name) }
    ui.mergeArtist?.let { name -> MergeArtistDialog(ui, name) }
    ui.mySongFor?.let { t -> MySongDialog(ui, t) }
    ui.speedFor?.let { tracks -> if (tracks.isNotEmpty()) SpeedDialog(ui, tracks) else ui.speedFor = null }
    ui.volumeFor?.let { tracks -> if (tracks.isNotEmpty()) VolumeDialog(ui, tracks) else ui.volumeFor = null }
    ui.songEqFor?.let { tracks -> if (tracks.isNotEmpty()) SongEqDialog(ui, tracks) else ui.songEqFor = null }
    ui.upgradeFor?.let { tracks -> UpgradeDialog(ui, tracks) }
    if (ui.damagedOpen) DamagedDialog(ui)
    Music.upgradeKept?.let { kept -> UpgradeKeptDialog(kept) }
    Music.dupePrompt?.let { (new, dupes) -> DupeDownloadDialog(new, dupes) }
    if (org.omarchy.music.OneArtist.asks.isNotEmpty() && Music.dupePrompt == null) OneArtistDialog()
    Trasher()
    LaterDeleter()
    Exporter(ui)
    ui.askName?.let { ask -> androidx.compose.runtime.key(ask) { val (title, start, done) = ask
        NameDialog(title, start, { ui.askName = null }) { ui.askName = null; done(it) } } }
    ui.confirm?.let { (text, act) ->
        AlertDialog(onDismissRequest = { ui.confirm = null }, containerColor = C.light,
            text = { Text(text, style = T.body) },
            confirmButton = { TextButton({ ui.confirm = null; act() }) { Text("Yes", color = C.red) } },
            dismissButton = { TextButton({ ui.confirm = null }) { Text("Cancel", color = C.muted) } })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountsSheet(ui: Ui) {
    Music.accountsVersion
    var search by remember { mutableStateOf("") }   // Settings' own search: live, as every other search
    FullScreen("Settings", { ui.sheet = null }) {
        SettingsSearchField(search) { search = it }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            LaunchedEffect(Unit) { Updater.checkSoon() }
            val activity = currentActivity()   // the sheet's context wraps the activity's
            // Every section, as one piece: shown below as always, and gone through once more by Favorite settings (at the
            // top), which shows only the lines you starred
            val everything: @Composable () -> Unit = {
            Group("General", ui) {
            val v = Updater.latest
            if (v != null) Line("Update", when (Updater.state) {
                "" -> "Radon Player $v is out (you have ${Updater.version})"
                "working" -> "Downloading Radon Player $v…"
                "confirm" -> "Radon Player $v is downloaded: tap Install"
                else -> Updater.state
            }, false) {
                when (Updater.state) {
                    "working" -> Unit
                    "confirm" -> Pill("Install") { Updater.askAgain(activity) }
                    else -> Pill("Update") { Updater.install() }
                }
            } else Line("Version", if (Updater.checking) "${Updater.version} · checking for a newer version…"
                else Updater.checkError.ifEmpty { "${Updater.version} · the latest version" }.let { if (it.startsWith("couldn't")) "${Updater.version} · $it" else it }, false) {
                if (!Updater.checking) Pill("Check", quiet = true) { Updater.check(quiet = false) }
            }
            // Follow artists by themselves: the artists of your songs and Radon Player playlists followed (New releases)
            Line("Follow artists by themselves", "", org.omarchy.music.Follows.autoOn()) {
                Switch(org.omarchy.music.Follows.autoOn(), { org.omarchy.music.Follows.setAuto(it) }, colors = swColors())
            }
            // All at once, whatever the switch: every artist of your songs on this device and your Radon Player playlists
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Follow all my artists", quiet = true) {
                    Music.bg({ org.omarchy.music.Follows.libraryArtists() }) { names, _ ->
                        val n = names.orEmpty()
                        if (n.isEmpty()) Music.toast("No artists in your songs or playlists yet") else org.omarchy.music.Follows.follow(n)
                    }
                }
                Pill("Unfollow all my artists", quiet = true) {
                    Music.bg({ org.omarchy.music.Follows.libraryArtists() }) { names, _ ->
                        val n = names.orEmpty()
                        if (n.isEmpty()) Music.toast("No artists in your songs or playlists yet")
                        else ui.confirm = "Unfollow all ${n.size} artists of your songs and playlists? Their new releases won't show, and " +
                            "following by themselves leaves them unfollowed (follow anyone again from their menu)." to { org.omarchy.music.Follows.unfollow(n) }
                    }
                }
            }
            // (General's own line, with its other switches: it was put under Support and clean-up in 7.0.4)
            Line("Back arrow", "", BackArrow.on) { Switch(BackArrow.on, { BackArrow.set(it) }, colors = swColors()) }
            // (9.1.7, the owner's) what a selection does once an option is used on it: goes away, or stays for another
            Line("Keep selections after an option", "", !ui.closeAfter) { Switch(!ui.closeAfter, { ui.closeAfter = !it }, colors = swColors()) }
            SubGroup("Support and clean-up", ui) {
            // Everything someone helping would ask for, in one go: the version, the device, how the app is set up and Problems
            val problems = org.omarchy.music.Crashes.last
            Line("Details for support", org.omarchy.music.SupportRules.holds(problems), false) {
                Pill("Copy", quiet = true) { copyText("Radon Player details", Music.supportReport()); Music.toast("Copied: paste it into your message") }
                // The problems noted so far taken out of it (they are Settings › Problems'), once they are fixed
                if (problems.isNotBlank()) Pill("Clear", quiet = true) {
                    ui.confirm = "Clear the problems noted so far? The details will hold only what goes wrong from now on" to { org.omarchy.music.Crashes.clear(); Music.toast("Cleared: the details hold no problems now") }
                }
            }
            // Leftovers only (SpaceCleanup): found first and shown with their sizes, cleared once you say so
            Line("Clear unimportant cache and data", "", false) {
                Pill("Look…", quiet = true) {
                    Music.bg({ org.omarchy.music.SpaceCleanup.look(Music.ctx) }) { kinds, _ ->
                        val k = kinds.orEmpty()
                        if (k.isEmpty()) { Music.toast("Nothing to clear: there are no leftovers"); return@bg }
                        val total = k.sumOf { it.bytes }
                        ui.confirm = ("Clear ${org.omarchy.music.SpaceCleanup.mb(total)} of leftovers?\n\n" +
                            k.joinToString("\n") { "• ${it.what}: ${org.omarchy.music.SpaceCleanup.mb(it.bytes)}" } +
                            "\n\nNothing else is touched.") to {
                            Music.bg({ org.omarchy.music.SpaceCleanup.clear(Music.ctx) }) { freed, err ->
                                Music.toast(if (freed != null) "Freed ${org.omarchy.music.SpaceCleanup.mb(freed)}" else "Couldn't clear it all: ${err?.message}")
                            }
                        }
                    }
                }
            }
            // What went wrong lately (the app closing, or errors it lived through): copy it to send it on.
            if (problems.isNotEmpty()) {
                Line("Problems", problems.lineSequence().first().split(" · ").let { "${it.last()} · ${it.first()}" }, false) {
                    Pill("Copy", quiet = true) {
                        copyText("Radon Player problems", problems)
                        Music.toast("Copied what went wrong")
                    }
                    Pill("Clear", quiet = true) { ui.confirm = "Clear the crash reports?" to { org.omarchy.music.Crashes.clear() } }
                }
            }
            // (8.4.18, the owner's) the PC's own Problems, fetched over the paired connection (Tailscale too), to copy from here
            if (onPhone && org.omarchy.music.Remote.paired) {
                Line("The PC's problems", "Its Settings › Problems, fetched from the PC to copy here", false) {
                    Pill("Copy", quiet = true) {
                        Music.toast("Asking the PC…")
                        Music.bg({ org.omarchy.music.Remote.pcProblems() }) { text, err ->
                            when {
                                err != null -> Music.toast("Couldn't reach the PC: ${err.message?.take(80) ?: "no answer"} (its app must be running and up to date)")
                                text.isNullOrBlank() -> Music.toast("The PC has no problems noted")
                                else -> { copyText("Radon Player problems (the PC)", text); Music.toast("Copied the PC's problems") }
                            }
                        }
                    }
                }
            }
            SlowFramesLine()
            }
            SubGroup("This $DEVICE", ui) {
            if (onPhone) NotificationsLine(activity)
            BatterySaverLine()
            SmoothScreenLine()
            if (org.omarchy.music.Startup.supported) StartupLine()
            if (!onPhone) KeyShortcutsLine()
            // The PC: its desktop widgets and Make desktop shortcuts… (PlatformSheets; nothing on the phone)
            PcWidgetLines(ui) { name, state, ok, actions -> Line(name, state, ok, actions = actions) }
            }
            }
            // (8.4.3, the owner's) every permission any feature needs, allowed or not, with where to allow it
            Group("Permissions", ui) { PermissionLines() }
            Group("Personalization", ui) {
            PersonalizationLines(ui)
            }
            Group("Playback", ui) {
            PlaybackLines(ui)
            }
            Group("Backup", ui) {
            BackupLines(activity)
            }
            Group("Remote & sync", ui) {
            SubGroup("Play on your other device", ui) {
            SyncedDownloadsLine()
            OtherDeviceSongsLine(ui)
            CopyFromOtherLine()
            if (org.omarchy.music.RemoteHost.supported) PhoneRemoteLines()
            // ---- play on ----
            else Line("Play on", if (Remote.active) "Playing on the desktop (${Remote.name})" +
                if (!Remote.reachable) " · it can't be reached right now: check the PC and the app are on, on the same network" else ""
                else if (Remote.paired) "Playing here, on this $DEVICE" else "Not paired with the desktop app yet (below)", Remote.active,
                more = if (Remote.paired && !org.omarchy.music.RemoteHost.supported) "Paired with ${Remote.host}" else "") {
                if (Remote.paired) Switch(Remote.on, { Remote.setOn(it) }, colors = swColors())
            }
            if (org.omarchy.music.RemoteHost.supported) Unit
            else if (!Remote.paired) PairDesktop()
            else Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.weight(1f))
                Pill("Forget this pairing", quiet = true) { Remote.forget() }
            }
            }
            SubGroup("Sync", ui) {
            SyncLines(ui)
            AutoPlaylistSyncLine()
            SyncedPlaylistsLines()
            SendPlaylistLines()
            SyncIgnoreLines()
            }
            SubGroup("Discord, concerts and setlists", ui) {
            if (org.omarchy.music.Discord.supported) DiscordLine()
            ConcertLines()
            SetlistLines()
            }
            }
            Group("Accounts", ui) {
            // What must be read first (a red "!"): Tidal is the way to use the app, and the guide to coming from another service
            InfoRow("Read first: Tidal and the other services", org.omarchy.music.SettingInfo.of("Coming from another service", onPhone), alert = true)
            InfoRow("Last playlist import", importSaid("playlists"), seen = importSeen("playlists"))   // how the last playlist import went
            // ---- services ----
            for (key in listOf("ytm", "apple", "deezer")) {
                val src = Music.sources[key]
                if (src?.signedIn == true) Line(SOURCES[key]!!, "Signed in", true, infoKey = "Sign in to a streaming service") {
                    SyncSwitch(key); Spacer(Modifier.width(6.dp)); Pill("Sign out", quiet = true) { Services.signOut(key) }
                } else Line(SOURCES[key]!!, "Not signed in", false, infoKey = "Sign in to a streaming service") {
                    Pill("Sign in") { ui.sheet = "$key-login" }
                }
            }
            if (Music.tidal.connected) {
                Line("Tidal", "Connected", true) {
                    SyncSwitch("tidal"); Spacer(Modifier.width(6.dp)); Pill("Disconnect", quiet = true) { Music.tidalDisconnect() }
                }
            } else Line("Tidal", "Not connected", false) {
                Pill("Connect") { ui.sheet = "tidal-login" }
            }
            SpotifyLine(ui)
            SoundCloudLine(ui)
            }
            Group("Your music", ui) {
            // ---- your music ----
            // (30 Dec 2026, the owner's: the folders by themselves, in no drop-down; Multiple queues is in Playback)
            run {
            val n = Music.local.files.size
            // Your downloads are files in those folders too, but the app keeps them as downloads, apart from the files
            // it finds: so the folders hold more songs than "found" used to say (the folder chooser counts them all).
            // Said as it is: every song in My music, and how that divides.
            val dl = Music.savedVersion.let { Music.lib.items.size }
            Line("Folders", state = if (Music.local.scanning) "Reading your music folders for songs…" else "%,d song%s in My music: %,d file%s found in the folders below and %,d download%s".format(
                    n + dl, if (n + dl != 1) "s" else "", n, if (n != 1) "s" else "", dl, if (dl != 1) "s" else ""), ok = n > 0,
                // (8.2) the folders chosen, named in the ⓘ under what it found
                more = if (Music.folders.isEmpty()) "No folder is chosen." else "Folder${if (Music.folders.size != 1) "s" else ""} chosen:\n" + Music.folders.joinToString("\n") { "•  $it" }) {
                FolderPicker()
            }
            Music.folders.forEach { f ->
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f, style = T.sub, modifier = Modifier.weight(1f))
                    Pill("Remove", quiet = true) { ui.confirm = "Stop reading “$f”? Its songs leave My music; the files stay where they are." to { Music.removeFolder(f) } }
                }
            }
            }
            SubGroup("Lyrics", ui) {
            Line("Lyrics", "", false) {
                Chip("Genius", Music.lyricsMode == "genius") { Music.setLyricsMode("genius") }
                Spacer(Modifier.width(4.dp))
                Chip("Synced", Music.lyricsMode == "synced") { Music.setLyricsMode("synced") }
            }
            Line("Lyrics into files", if (!Music.lyricsToFiles || Music.canWriteOwnFiles()) ""
                else "For now, only into the songs the app downloaded. For your own music files too, the app needs All files access: tap Allow", Music.lyricsToFiles) {
                if (Music.lyricsToFiles && !Music.canWriteOwnFiles()) {
                    Pill("Allow", quiet = true) { openSystemSettings("allfiles") }
                    Spacer(Modifier.width(6.dp))
                }
                Switch(Music.lyricsToFiles, { Music.setLyricsToFiles(it) }, colors = swColors())
            }
            Line("Translate other languages", "English under each line of lyrics in another language (Japanese, Chinese, Korean, Spanish and over 100 more), " +
                "and how it sounds for other scripts (romaji, pinyin). Synced lyrics stay synced. Free, no account: Google Translate, once a song", Music.lyricsTranslate) {
                Switch(Music.lyricsTranslate, { Music.setTranslateLyrics(it) }, colors = swColors())
            }
            }
            SubGroup("Streaming and downloads", ui) {
            StreamQualityLine()
            DownloadQualityLine()
            OtherServicesLine()
            val space = remember(Music.downloadDir, Music.savedVersion) { runCatching { Music.downloadSpace() }.getOrDefault(-1L to 0L) }
            Line("Downloads", "Saved to ${Music.downloadFolder()}", true,
                note = if (space.first < 0) "" else if (org.omarchy.music.SupportRules.lowSpace(space.first, space.second)) "Nearly full: only ${org.omarchy.music.SupportRules.size(space.first)} free. New downloads may fail"
                    else "${org.omarchy.music.SupportRules.size(space.first)} free of ${org.omarchy.music.SupportRules.size(space.second)}") {
                Box {
                    var open by remember { mutableStateOf(false) }
                    val other = rememberFolderPick { path -> if (path != null) Music.chooseDownloadDir(path) }
                    Pill("Change", quiet = true) { open = true }
                    androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                        Music.folders.forEach { f ->
                            androidx.compose.material3.DropdownMenuItem({ Text(f, style = T.body) }, { open = false; Music.chooseDownloadDir(f) })
                        }
                        androidx.compose.material3.DropdownMenuItem({ Text("A new folder in Music/…", style = T.body) }, {
                            open = false
                            ui.askName = Triple("A folder in Music/ for downloads", "") { n ->
                                Music.chooseDownloadDir("Music/" + org.omarchy.music.pathPart(n, "Downloads") + "/")
                            }
                        })
                        if (other != null) androidx.compose.material3.DropdownMenuItem({ Text("Another folder…", style = T.body) }, {
                            open = false; other()
                        })
                    }
                }
            }
            Line("Copies", "", false) {}
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("ask" to "Ask", "keep" to "Keep both", "replace" to "Replace").forEach { (k, l) ->
                    Chip(l, Music.dupeAction == k) { Music.chooseDupeAction(k) }
                }
            }
            if (Music.local.files.isNotEmpty() || Music.upgrading != null) Line("Upgrade", Music.upgrading
                ?: "",
                Music.upgrading != null) {
                if (Music.upgrading != null) Pill("Stop", quiet = true) { Music.upgradeStop = true }
                else Pill("Upgrade…") { ui.upgradeFor = emptyList() }
            }
            }
            }
            Group("Scanner", ui) {
                ProtectLines()
                SubGroup("Your files", ui) { ToolLines(ui) }
                SubGroup("Lyrics & moods", ui) {
                    LyricsMoodsLines(ui)
                    // Song credits: your songs' looked up in the background, for a name's other songs in a song's Credits
                    Line("Song credits", "",
                        org.omarchy.music.Credits.progress != null, note = creditsScanSaid()) { CreditsScanButton() }
                }
                SubGroup("Last.fm & your stats", ui) {
            run {
                val undecided = remember(Music.artistPicks, org.omarchy.music.Stats.songs) { jointCreditsNow().count { it.third == null } }
                Line("Similar artists", "", false) { Pill("Scan…", quiet = true) { ui.similarArtists = true } }
                Line("Duplicates in Most played", "", false) { Pill("Scan…", quiet = true) { ui.duplicates = true } }
                run {
                    org.omarchy.music.StatHides.version
                    val n = org.omarchy.music.StatHides.all().size
                    Line("Hidden from stats", org.omarchy.music.StatHideRules.count(n), n == 0) { Pill("Show…", quiet = true) { ui.statHides = true } }
                }
                Line("Joint artists",
                    if (undecided > 0) "$undecided pairs aren't clear: pick whose plays each one's are" else "",
                    undecided == 0) { Pill("Choose…", quiet = undecided == 0) { ui.jointArtists = true } }
                WholeArtistsLine()
            }
                }
                SubGroup("Never show", ui) {
            run {   // Never show, undone for every scan at once
                org.omarchy.music.ScanIgnore.version
                val hid = org.omarchy.music.ScanIgnore.total()
                Line("Reset Never show", if (hid == 0) "Nothing is hidden from the scans" else "$hid thing${if (hid != 1) "s are" else " is"} hidden from the scans", false) {
                    if (hid > 0) Pill("Reset", quiet = true) {
                        ui.confirm = "Show everything you marked Never show in the scans again?" to { org.omarchy.music.ScanIgnore.clearAll(); Music.toast("Every scan shows everything again") }
                    }
                }
            }
                }
            }
            Group("Sound quality", ui) {
            SoundQuality(ui)
            }
            Group("Last.fm & your stats", ui) {
            InfoRow("Read first: importing and Last.fm", org.omarchy.music.SettingInfo.of("Before you import", onPhone), alert = true)
            LastFmLine(ui)
            TimeChoiceLine()
            SubGroup("Import your history", ui) {
            SpotifyHistoryLine(ui)
            AppleHistoryLine()
            DeezerHistoryLine()
            OwnHistoryLine()
            ImportLine(org.omarchy.music.YouTubeHistory, "https://takeout.google.com",
                "Bring your YouTube Music listening into Most played, Artists and Wrapped, added alongside your Last.fm scrobbles " +
                    "(importing it again never adds a play twice). To get the file: tap Get the file (takeout.google.com) and sign in, tap Deselect all, " +
                    "tick \"YouTube and YouTube Music\", tap \"All YouTube data included\" and leave only history ticked, tap \"Multiple formats\" " +
                    "and set history to JSON, then Next step › Create export. Google emails you the zip (it can take a while): Import it " +
                    "here (or the watch-history.json inside). Only songs played in YouTube Music are counted, not videos",
                arrayOf("application/zip", "application/json", "application/octet-stream"))
            ImportLine(org.omarchy.music.TidalHistory, "https://tidal.com/privacy",
                "Bring your Tidal listening into Most played, Artists and Wrapped, added alongside your Last.fm scrobbles (importing " +
                    "it again never adds a play twice). To get the file: ask Tidal for a copy of your personal data (Get the file shows how: a " +
                    "data request, from Tidal's privacy page or support). Tidal emails it to you; Import the zip here, or the streaming " +
                    "history file in it (CSV or JSON)",
                arrayOf("application/zip", "text/csv", "text/comma-separated-values", "application/json", "text/plain", "application/octet-stream"))
            Line("Reset plays", "", false) {
                Pill("Reset plays", quiet = true) {
                    ui.confirm = ("Reset your plays? Every play imported from Spotify, Apple Music, Deezer, YouTube Music and Tidal is " +
                        "cleared from Most played, Artists and Wrapped. Your Last.fm scrobbles stay. You can import again afterwards.") to {
                        Music.bg({ Music.resetImportedPlays() }) { _, err ->
                            Music.toast(if (err != null) "Couldn't reset: ${err.message?.take(80)}" else "Imported plays cleared")
                        }
                    }
                }
            }
            }
            }
            }
            // Searching: only the settings found, each with its section under its name; else Settings as always
            if (search.isNotBlank()) SearchLines(everything, search.trim())
            else { FavoriteSettings(ui, everything); everything() }
        }
    }
}

/** What the search finds: every section gone through, only the lines found drawn, one under the other. */
@Composable
private fun SearchLines(everything: @Composable () -> Unit, query: String) {
    var none by remember { mutableStateOf(false) }
    androidx.compose.runtime.CompositionLocalProvider(LocalFavOnly provides true, LocalSettingSearch provides query) {
        androidx.compose.ui.layout.Layout(content = everything) { measurables, constraints ->
            val lines = measurables.filter { it.layoutId == "favline" }.map { it.measure(constraints.copy(minHeight = 0)) }
            none = lines.isEmpty()
            layout(constraints.maxWidth, lines.sumOf { it.height }) { var y = 0; lines.forEach { it.placeRelative(0, y); y += it.height } }
        }
    }
    if (none) Text("No setting found for “$query”", style = T.sub.copy(color = C.muted), modifier = Modifier.padding(top = 16.dp, start = 4.dp))
}

/** The starred lines named in only, one under the other: every section gone through, the others left out. */
@Composable
private fun FavLines(everything: @Composable () -> Unit, only: Set<String>) {
    androidx.compose.runtime.CompositionLocalProvider(LocalFavOnly provides true, LocalFavFilter provides only) {
        androidx.compose.ui.layout.Layout(content = everything) { measurables, constraints ->
            val lines = measurables.filter { it.layoutId == "favline" }.map { it.measure(constraints.copy(minHeight = 0)) }
            layout(constraints.maxWidth, lines.sumOf { it.height }) { var y = 0; lines.forEach { it.placeRelative(0, y); y += it.height } }
        }
    }
}

/** A drop-down of yours in Favorite settings: its name, and open, its settings and what you can do with it. */
@Composable
private fun FavFold(ui: Ui, fold: org.omarchy.music.FavFoldRules.Fold, favs: Set<String>, everything: @Composable () -> Unit) {
    val F = org.omarchy.music.FavFoldRules
    val key = "favfold:" + fold.name
    val open = key in ui.settingsOpen
    val shown = F.shown(fold, favs)
    var choosing by remember(fold.name) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(R.card).background(C.accent.copy(alpha = 0.08f))
        .clickable { if (open) ui.settingsOpen -= key else ui.settingsOpen += key }
        .padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(fold.name, style = T.body.copy(fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), modifier = Modifier.weight(1f))
        Text("${shown.size}  " + if (open) "▾" else "▸", style = T.sub)
    }
    if (open) Column(Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 4.dp)) {
        if (shown.isNotEmpty()) FavLines(everything, shown)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 2.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Choose…") { choosing = true }
            Pill("Rename", quiet = true) {
                ui.askName = Triple("Rename the drop-down", fold.name) { n ->
                    val folds = SettingFavs.folds()
                    val name = F.nameFor(folds, n, fold.name)
                    if (name == null) Music.toast(if (n.isBlank()) "Give it a name" else "A drop-down of yours has that name already")
                    else { if (open) { ui.settingsOpen -= key; ui.settingsOpen += "favfold:$name" }; SettingFavs.saveFolds(F.renamed(folds, fold.name, name)) }
                }
            }
            Pill("▲", quiet = true) { SettingFavs.saveFolds(F.moved(SettingFavs.folds(), fold.name, -1)) }
            Pill("▼", quiet = true) { SettingFavs.saveFolds(F.moved(SettingFavs.folds(), fold.name, 1)) }
            Pill("Delete", quiet = true) {
                ui.confirm = "Delete the drop-down “${fold.name}”? Its settings stay starred: they go back to the top of Favorite settings." to {
                    ui.settingsOpen -= key; SettingFavs.saveFolds(F.removed(SettingFavs.folds(), fold.name)) }
            }
        }
    }
    if (choosing) androidx.compose.material3.AlertDialog(onDismissRequest = { choosing = false }, containerColor = C.light,
        title = { Text("In “${fold.name}”", style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Tick the starred settings that go in this drop-down. A setting is in one drop-down at a time: ticking one that is in " +
                    "another moves it here. To have more to pick from, star (☆) more settings in their own sections.", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
                SettingFavs.version
                val folds = SettingFavs.folds()
                val mine = folds.firstOrNull { it.name == fold.name }?.items.orEmpty()
                favs.forEach { s ->
                    val on = s in mine
                    val other = if (on) null else F.foldOf(folds, s)
                    Row(Modifier.fillMaxWidth().clip(R.card).clickable { SettingFavs.saveFolds(F.toggled(SettingFavs.folds(), fold.name, s)) }
                        .padding(horizontal = 6.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (on) "☑" else "☐", style = T.body.copy(fontSize = 18.sp, color = if (on) C.accent else C.muted), modifier = Modifier.padding(end = 10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s, style = T.body)
                            if (other != null) Text("In “$other” now", style = T.sub)
                        }
                    }
                }
            }
        },
        confirmButton = { Pill("Done") { choosing = false } })
}

/** Settings › Favorite settings, the first section: the settings you starred (the ☆ beside a setting's name), together
 *  in one place. Each stays in its own section too. Every section is gone through with only the starred lines drawn,
 *  so a line here is the very line of its section: the same switch, the same buttons. */
@Composable
private fun FavoriteSettings(ui: Ui, everything: @Composable () -> Unit) {
    SettingFavs.version
    val favs = SettingFavs.of()
    Group("Favorite settings", ui) {
        InfoRow("How favourite settings work", "Tap the ☆ beside the name of any setting you use all the time (Auto mono, say): it shows here, at the " +
            "top of Settings, and stays in its own section too. Tap a ★ to take that setting out of here.\n\n" +
            "New drop-down… makes a drop-down of your own here: name it, then Choose… which of your starred settings go in it. " +
            "A drop-down with nothing in it yet: tap Choose… and tick the starred settings that go there.")
        if (favs.isEmpty()) Unit
        else {
            // The ones in no drop-down of yours first, then your drop-downs
            val F = org.omarchy.music.FavFoldRules
            val folds = SettingFavs.folds()
            val loose = F.loose(folds, favs)
            if (loose.isNotEmpty()) FavLines(everything, loose)
            folds.forEach { f -> androidx.compose.runtime.key(f.name) { FavFold(ui, f, favs, everything) } }
            Row(Modifier.padding(top = 8.dp)) {
                Pill("New drop-down…") {
                    ui.askName = Triple("Name the drop-down", "") { n ->
                        val now = SettingFavs.folds()
                        val name = F.nameFor(now, n)
                        if (name == null) Music.toast(if (n.isBlank()) "Give it a name" else "A drop-down of yours has that name already")
                        else { SettingFavs.saveFolds(F.added(now, name)); ui.settingsOpen += "favfold:$name"
                            Music.toast("“$name” made: tap Choose… in it to pick its settings") }
                    }
                }
            }
        }
    }
}

/** A section of Settings: a row with its name and an arrow that folds it open or shut (all shut when Settings opens). */
@Composable
private fun Group(title: String, ui: Ui, content: @Composable () -> Unit) {
    // Favorite settings (and the search) go through every section, open or shut, for their lines
    if (LocalFavOnly.current) { androidx.compose.runtime.CompositionLocalProvider(LocalSettingWhere provides title) { content() }; return }
    val open = title in ui.settingsOpen
    val bg = if (C.apple && C.isLight) androidx.compose.ui.graphics.Color(0xFFF2F2F7) else C.card
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(R.card).background(bg).glassEdge(R.card)
        .clickable { if (open) ui.settingsOpen -= title else ui.settingsOpen += title }
        .padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = T.body.copy(fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), modifier = Modifier.weight(1f))
        Text(if (open) "▾" else "▸", style = T.sub)
    }
    if (open) Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(R.card).background(bg)
        .padding(horizontal = 14.dp, vertical = 4.dp)) { content() }
}

/** A fold inside a Settings group (Scanner › Your files…): opens and closes on its own. */
@Composable
internal fun SubGroup(title: String, ui: Ui, content: @Composable () -> Unit) {
    if (LocalFavOnly.current) {
        val where = LocalSettingWhere.current.let { if (it.isEmpty()) title else "$it › $title" }
        androidx.compose.runtime.CompositionLocalProvider(LocalSettingWhere provides where) { content() }; return
    }
    val key = "sub:$title"
    val open = key in ui.settingsOpen
    Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(R.card).background(C.accent.copy(alpha = 0.08f))
        .clickable { if (open) ui.settingsOpen -= key else ui.settingsOpen += key }
        .padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = T.body.copy(fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), modifier = Modifier.weight(1f))
        Text(if (open) "▾" else "▸", style = T.sub)
    }
    if (open) Column(Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 4.dp)) { content() }
}

/** A screen over everything, with ‹ and a name: Settings, the Equalizer. */
@Composable
fun FullScreen(title: String, close: () -> Unit, actions: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    PlatformBack { close() }
    Box(Modifier.fillMaxSize()) {
    if (C.glass) SimplisticBackdrop()   // Simplistic mode: the same background as the screens, in place of the one under it
    Column(Modifier.fillMaxSize().then(if (C.glass) Modifier else Modifier.background(C.bg)).then(C.gradient?.let { Modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(it)) } ?: Modifier)
        // Above the phone's own buttons too (Back, Home), so nothing at the bottom is under them
        .pointerInput(Unit) { detectTapGestures { } }.statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(Ico.BACK, onClick = close)
            Text(title, style = T.head.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), modifier = Modifier.weight(1f).padding(start = 4.dp))
            actions()
        }
        content()
    }
    }
}

/** What's new (WhatsNewRules): once after each update, a card naming what it brought, with the way to the Changelog. */
@Composable
private fun WhatsNewCard(ui: Ui) {
    val key = "whats_new_seen"
    val now = org.omarchy.music.appVersion
    var show by remember { mutableStateOf(org.omarchy.music.WhatsNewRules.show(org.omarchy.music.Prefs.text(key), now).also {
        if (!it) org.omarchy.music.Prefs.setText(key, now) }) }   // (a fresh install, or seen: noted for next time)
    if (!show) { TidalNotice(ui); return }   // (after it, never both at once)
    val heads = remember { org.omarchy.music.WhatsNewRules.headlines(CHANGELOG, now) }
    val more = remember { org.omarchy.music.WhatsNewRules.more(CHANGELOG, now, heads.size) }
    fun done() { org.omarchy.music.Prefs.setText(key, now); show = false }
    if (heads.isEmpty()) { done(); return }
    AlertDialog(onDismissRequest = { done() }, containerColor = C.light,
        title = { Text("Radon Player $now: what's new", style = T.title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            heads.forEach { Text("•  $it", style = T.body, modifier = Modifier.padding(vertical = 3.dp)) }
            if (more > 0) Text("…and %,d more".format(more), style = T.sub, modifier = Modifier.padding(top = 4.dp))
        } },
        confirmButton = { TextButton({ done(); ui.sheet = null; ui.changelog = true }) { Text("Read about them", color = C.accent) } },
        dismissButton = { TextButton({ done() }) { Text("Later", color = C.muted) } })
}

/** No notice over the app while it is being pictured (the PC's `show preset`, `show scene`). */
var tidalNoticeOff by mutableStateOf(false)
private var tidalNoticeShown = false   // once each time the app starts (the screen drawn again doesn't bring it back)

/** At start, not signed in to Tidal: streaming is YouTube's audio until you are, Tidal's for FLAC. Sign in, Not now, or
 *  Don't show again (for listening to your own files only). Not while this device is a remote (it plays nothing). */
@Composable
private fun TidalNotice(ui: Ui) {
    val never = "tidal_notice_never"
    var show by remember { mutableStateOf(!tidalNoticeShown && !org.omarchy.music.Prefs.on(never) &&
        !org.omarchy.music.Remote.active && runCatching { !Music.tidal.signedIn }.getOrDefault(false)) }
    if (!show || tidalNoticeOff) return
    fun done() { tidalNoticeShown = true; show = false }
    AlertDialog(onDismissRequest = { done() }, containerColor = C.light,
        title = { Text("Streaming without Tidal", style = T.title) },
        text = { Text("You're not signed in to Tidal, so songs you stream play in YouTube's quality (Opus at about 160 kbps). " +
            "Sign in to Tidal to stream in FLAC. Your own music files always play in their full quality.", style = T.body) },
        confirmButton = { TextButton({ done(); ui.sheet = "tidal-login" }) { Text("Sign in to Tidal", color = C.accent) } },
        dismissButton = { Row {
            TextButton({ done(); org.omarchy.music.Prefs.set(never, true) }) { Text("Don't show again", color = C.muted) }
            TextButton({ done() }) { Text("Not now", color = C.muted) }
        } })
}

/** (8.4.47) The ⓘ of Discord's "Show it as": what each way does, and why you'd want a game or on top. */
internal const val DISCORD_KINDS_INFO = "How your music shows on your Discord profile. Discord shows only one " +
    "activity at the top (in its own order: Competing, then Playing, then Listening), and the rest only to people who open " +
    "your profile. So when you play a game, a song shown as \"Listening to\" goes under it, where people who glance " +
    "at you don't see it.\n\n" +
    "Listening to: \"Listening to Radon Player\", the song with its cover, like Spotify. The best looking one, but a game " +
    "or a Go Live goes over it.\n\n" +
    "Like a game: \"Playing Radon Player\". Discord shows the newest game you start, so a game started after the music " +
    "takes its place, and the music shows again when it ends.\n\n" +
    "Always on top: \"Competing in Radon Player\". Discord puts this above everything, a game and Go Live too, so people " +
    "always see what you're listening to. For when you play games and still want your music to show.\n\n" +
    "Auto: Listening to while you're only listening, and Always on top as soon as you play a game, so you have the " +
    "Spotify look most of the time and the music still shows while you play. On the PC a game is one from Steam, Epic, Riot, " +
    "Xbox, GOG, EA, Ubisoft, Battle.net or Minecraft's folders; a game installed somewhere else isn't seen.\n\n" +
    "Each device keeps its own choice, even with sync: Listening to on the phone and Auto on the PC, for example."
internal const val DISCORD_KINDS_PHONE = "On this phone Auto is always Listening to: the phone doesn't look for games."
