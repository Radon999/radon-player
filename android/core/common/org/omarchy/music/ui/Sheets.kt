package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.statusBarsPadding
import org.omarchy.music.Eq
import org.omarchy.music.LastFm
import org.omarchy.music.Music
import org.omarchy.music.Remote
import org.omarchy.music.Updater
import androidx.compose.runtime.LaunchedEffect
import org.omarchy.music.SOURCES
import org.omarchy.music.Services
import org.omarchy.music.Tidal
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
            val loginAt = remember { Services.spotifyLoginUrl() }   // once, as Tidal's above
            WebLogin(loginAt, { it.startsWith(org.omarchy.music.Spotify.REDIRECT) }) { url ->
                ui.settingsOpen += "Accounts"; ui.sheet = "accounts"; if (url != null) Services.spotifyFinish(url)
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

/** Your favourite settings (Settings › Favorite settings): the names of the lines you starred, kept with the settings. */
object SettingFavs {
    const val PREF = "fav_settings"
    var version by mutableStateOf(0)
        private set
    // ("Queues" is "Multiple queues" since 6.2.3: one starred under its old name stays starred)
    fun of(): Set<String> = org.omarchy.music.SettingFavRules.read(org.omarchy.music.Prefs.text(PREF)).mapTo(LinkedHashSet(), org.omarchy.music.SettingFavRules::nowCalled)
    /** The drop-downs you made in Favorite settings ([org.omarchy.music.FavFoldRules]). */
    fun folds(): List<org.omarchy.music.FavFoldRules.Fold> = org.omarchy.music.FavFoldRules.parse(org.omarchy.music.Prefs.text(org.omarchy.music.FavFoldRules.PREF))
        .map { f -> f.copy(items = f.items.map(org.omarchy.music.SettingFavRules::nowCalled).distinct()) }
    fun saveFolds(f: List<org.omarchy.music.FavFoldRules.Fold>) { org.omarchy.music.Prefs.setText(org.omarchy.music.FavFoldRules.PREF, org.omarchy.music.FavFoldRules.write(f)); version++ }
    fun toggle(name: String) {
        val now = of(); val on = name !in now
        org.omarchy.music.Prefs.setText(PREF, org.omarchy.music.SettingFavRules.write(org.omarchy.music.SettingFavRules.toggled(now, name)))
        // (unstarred: out of the drop-down of yours it was in, too)
        if (!on) org.omarchy.music.FavFoldRules.let { F -> val f = folds(); val g = F.without(f, name); if (g != f) org.omarchy.music.Prefs.setText(F.PREF, F.write(g)) }
        version++
        Music.toast(if (on) "“$name” is in Favorite settings, at the top of Settings (and stays here too)" else "“$name” taken out of Favorite settings")
    }
}

/** Inside Favorite settings: every section is gone through, and only the starred lines are drawn. */
private val LocalFavOnly = androidx.compose.runtime.staticCompositionLocalOf { false }
/** Inside Favorite settings: of the starred lines, only these are drawn (null: all of them). */
private val LocalFavFilter = androidx.compose.runtime.staticCompositionLocalOf<Set<String>?> { null }

/** Inside Settings' search: what is typed (null: not searching). Every section is gone through as for Favorite
 *  settings, and only the lines it finds are drawn ([org.omarchy.music.SettingSearchRules]). */
private val LocalSettingSearch = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }
/** The section a line is in ("General › Size"), for the search to look in and to show under what it finds. */
private val LocalSettingWhere = androidx.compose.runtime.compositionLocalOf { "" }

/** Whether a piece of Settings that isn't a plain Line stays out here: in Favorite settings unless starred, in the
 *  search unless found. */
@Composable
private fun leftOutHere(name: String): Boolean {
    if (!LocalFavOnly.current) return false
    val q = LocalSettingSearch.current
    return if (q != null) !org.omarchy.music.SettingSearchRules.matches(q, name, LocalSettingWhere.current) else name !in SettingFavs.of()
}

/** The search box at the top of Settings: type, and the settings found show at once. */
@Composable
private fun SettingsSearchField(text: String, set: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).clip(R.pill)
        .background(C.field), verticalAlignment = Alignment.CenterVertically) {
        Icon(Ico.SEARCH, C.muted, 18.dp, Modifier.padding(start = 16.dp))
        Box(Modifier.weight(1f).padding(start = 10.dp, top = 12.dp, bottom = 12.dp)) {
            if (text.isEmpty()) Text("Search Settings", style = T.body.copy(color = C.muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(text, set, singleLine = true, textStyle = T.body, cursorBrush = SolidColor(C.accent),
                modifier = Modifier.fillMaxWidth().typing())
        }
        if (text.isNotEmpty()) Box(Modifier.clip(R.pill).clickable { set("") }.padding(12.dp)) { Icon(Ico.CLOSE, C.muted, 16.dp) }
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

@Composable
private fun PairDesktop() {
    var addr by remember { mutableStateOf(Remote.found.firstOrNull()?.second ?: "") }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Remote.found.forEach { (name, a) ->
        Text("◉ $name  ($a)", style = T.body.copy(color = if (a == addr) C.accent else C.fg),
            modifier = Modifier.fillMaxWidth().clickable { addr = a }.padding(vertical = 6.dp))
    }
    Field(addr, "Desktop address, like 192.168.1.20") { addr = it }
    Field(code, "Pairing code") { code = it }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.End) {
        Pill(if (busy) "Pairing…" else "Pair") {
            if (addr.isBlank() || code.isBlank() || busy) return@Pill
            busy = true
            Remote.pair(addr, code) { err -> busy = false; Music.toast(if (err == null) "Paired with the PC. Switch Play on on to play there; Sync now syncs" else "Couldn't pair: ${err.message?.take(80)}") }
        }
    }
}

@Composable
private fun SpotifyLine(ui: Ui) {
    val sp = Music.sources["spotify"] as? org.omarchy.music.Spotify
    if (sp?.signedIn == true) {
        Line("Spotify", if (sp.user.isNotEmpty()) "Connected as ${sp.user}" else "Connected", true) {
            SyncSwitch("spotify"); Spacer(Modifier.width(6.dp)); Pill("Disconnect", quiet = true) { Services.spotifyDisconnect() }
        }
        return
    }
    var cid by remember { mutableStateOf(sp?.clientId ?: "") }
    Line("Spotify", "Not connected: it needs a free Spotify developer app of your own (the steps are behind ⓘ). Redirect URI:", false) {}
    Text("Redirect URI: " + org.omarchy.music.Spotify.REDIRECT, style = T.sub.copy(color = C.fg), modifier = Modifier.padding(bottom = 4.dp))
    Field(cid, "Client ID") { cid = it }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Make an app", quiet = true) { Services.open("https://developer.spotify.com/dashboard/create") }
        Pill("Connect") { if (Services.spotifySetClient(cid)) ui.sheet = "spotify-login" }
    }
}

/** SoundCloud: its own service here. Its songs stream from SoundCloud (AAC, about 160 kbps) and never mix with the others. */
@Composable
private fun SoundCloudLine(ui: Ui) {
    val sc = Music.sources[org.omarchy.music.SoundCloud.KEY] as? org.omarchy.music.SoundCloud
    when {
        sc == null -> Line("SoundCloud", "Starting…", false) {}
        sc.signedIn -> Line("SoundCloud", "Connected" + (if (sc.user.isNotEmpty()) " as ${sc.user}" else ""), true) {
            Pill("Disconnect", quiet = true) { org.omarchy.music.SoundCloud.signOut() }
        }
        else -> {
            var cid by remember { mutableStateOf(sc.clientId) }
            var secret by remember { mutableStateOf("") }
            Line("SoundCloud", if (sc.ready) "Your SoundCloud app is set up: search works. Sign in to see your likes and playlists" else
                "Not set up: it needs a SoundCloud app of your own, made with this redirect URI:", sc.ready, infoKey = "SoundCloud: setting it up") {}
            Text("Redirect URI: " + org.omarchy.music.SoundCloud.REDIRECT, style = T.sub.copy(color = C.fg), modifier = Modifier.padding(bottom = 4.dp))
            Field(cid, "Client ID") { cid = it }
            Field(secret, if (sc.ready) "Client secret (kept: type it only to change it)" else "Client secret", password = true) { secret = it }
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pill("Make an app", quiet = true) { org.omarchy.music.Services.open("https://soundcloud.com/you/apps") }
                Pill(if (sc.ready) "Sign in" else "Connect") {
                    if (secret.isBlank() && sc.ready && cid.trim() == sc.clientId) ui.sheet = "soundcloud-login"
                    else if (sc.setClient(cid, secret)) { Music.sourceReady(org.omarchy.music.SoundCloud.KEY, sc, null); ui.sheet = "soundcloud-login" }
                    else Music.toast("Paste both your app's Client ID and its Client secret")
                }
            }
        }
    }
}

@Composable
private fun LastFmLine(ui: Ui) {
    if (LastFm.connected) {
        Line("Last.fm", "Connected as ${LastFm.user}", true) { Pill("Disconnect", quiet = true) { LastFm.disconnect() } }
        ActionRow("✦  Your ${org.omarchy.music.Wrapped.year()} Wrapped  ›") { ui.sheet = "wrapped" }
        return
    }
    var key by remember { mutableStateOf(LastFm.key) }
    var secret by remember { mutableStateOf(LastFm.secret) }
    Line("Last.fm", "Not connected: paste your API account's key and shared secret below, then tap Connect", false) {}
    Field(key, "API key") { key = it }
    Field(secret, "Shared secret") { secret = it }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Make an API account", quiet = true) { Services.open("https://www.last.fm/api/account/create") }
        Pill("Connect") { LastFm.begin(key, secret) { ok -> if (ok) ui.sheet = "lastfm-login" } }
    }
}

/** Your Spotify plays for Wrapped: the zip from Spotify's privacy page, and your last plays
 *  through the connection, picked up when the app starts. */
@Composable
private fun SpotifyHistoryLine(ui: Ui) {
    val h = org.omarchy.music.SpotifyHistory
    val sp = Music.sources["spotify"] as? org.omarchy.music.Spotify
    var asking by remember { mutableStateOf(false) }
    val pick = rememberOpenFile { uri ->
        if (uri != null) Music.bg({ h.importFile(Music.ctx, uri) }) { n, err ->
            if (err != null) { org.omarchy.music.ImportNotes.failed("spotify", err)
                Music.toast("Import failed: ${org.omarchy.music.ImportNotes.why(err).take(300)}") }
            else ("Added ${"%,d".format(n ?: 0)} Spotify plays to your Wrapped" + (if (n == 0) " (you had them all)" else "") +
                (h.lastLearnt.takeIf { it > 0 }?.let { ", and how %,d plays ended (skipped, or heard out) to your skips".format(it) } ?: ""))
                .let { org.omarchy.music.ImportNotes.ok("spotify", it); Music.toast("Import worked: $it") }
        }
    }
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} Spotify plays imported" else "Nothing imported yet"
    // Repeats: every import is looked through for them too
    Line("Spotify history", state, h.count > 0, more = importSaid("spotify"), seen = importSeen("spotify")) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Get the zip", quiet = true) { Services.open("https://www.spotify.com/account/privacy/") }
        if (sp?.signedIn == true) Pill("Sync", quiet = true) {
            Music.bg({ h.sync() }) { n, err ->
                Music.toast(if (err != null) "Couldn't read your Spotify plays: ${err.message?.take(100)}"
                    else "${"%,d".format(n ?: 0)} new Spotify play${if (n == 1) "" else "s"}")
            }
        }
        if (h.count > 0) Pill("Clear", quiet = true) { asking = true }
        Pill("Import zip") { if (h.busy == null) pick.launch(arrayOf("*/*")) }
    }
    if (h.count > 0 && !LastFm.connected) ActionRow("✦  Your ${org.omarchy.music.Wrapped.year()} Wrapped  ›") { ui.sheet = "wrapped" }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, containerColor = C.light,
        title = { Text("Clear your Spotify history?", style = T.title) },
        text = { Text("Wrapped goes back to your Last.fm scrobbles. Plays from the zip come back if you import it again; " +
            "the last plays picked up from Spotify don't.", style = T.sub) },
        confirmButton = { TextButton({ asking = false; Music.bg({ h.clear() }) }) { Text("Clear", color = C.accent) } },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel", color = C.muted) } })
}

/** Your Apple Music plays for Most played, Artists and Wrapped: the zip from Apple's privacy page,
 *  or a library exported from the Music app on a computer. */
@Composable
private fun AppleHistoryLine() {
    val h = org.omarchy.music.AppleHistory
    var asking by remember { mutableStateOf(false) }
    val pick = rememberOpenFile { uri ->
        if (uri != null) Music.bg({ h.importFile(Music.ctx, uri) }) { n, err ->
            if (err != null) { org.omarchy.music.ImportNotes.failed("apple", err)
                Music.toast("Import failed: ${org.omarchy.music.ImportNotes.why(err).take(300)}") }
            else ("Added ${"%,d".format(n ?: 0)} Apple Music plays" + if (n == 0) " (you had them all)" else "").let { org.omarchy.music.ImportNotes.ok("apple", it); Music.toast("Import worked: $it") }
            if (err == null) org.omarchy.music.Stats.refresh(force = true)
        }
    }
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} Apple Music plays imported" else "Nothing imported yet"
    val exact = if (h.exactCount > 0) "${"%,d".format(h.exactCount)} plays with their own time are kept from your Play Activity file for Repeats"
        else if (h.count > 0) "None are kept from a Play Activity file yet: import the zip again and they are read for Repeats (your plays are not counted twice)"
        else ""
    Line("Apple Music history", state, h.count > 0, more = listOf(exact, importSaid("apple")).filter { it.isNotEmpty() }.joinToString("\n\n"), seen = importSeen("apple")) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Get the zip", quiet = true) { Services.open("https://privacy.apple.com/") }
        if (h.count > 0) Pill("Clear", quiet = true) { asking = true }
        Pill("Import") { if (h.busy == null) pick.launch(arrayOf("*/*")) }
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, containerColor = C.light,
        title = { Text("Clear your Apple Music history?", style = T.title) },
        text = { Text("Its plays leave Most played, Artists and Wrapped. They come back if you import it again.", style = T.sub) },
        confirmButton = { TextButton({ asking = false; Music.bg({ h.clear(); org.omarchy.music.Stats.refresh(force = true) }) }) { Text("Clear", color = C.accent) } },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel", color = C.muted) } })
}

/** Your Deezer plays for Most played, Artists and Wrapped: the .xlsx from Deezer's privacy settings (My personal data). */
/** An import of plays from a service's own data file (YouTube Music's, Tidal's): how to get it, Import, Clear. */
@Composable
private fun ImportLine(h: org.omarchy.music.PlaysImport, getAt: String, howTo: String, types: Array<String>) {
    var asking by remember { mutableStateOf(false) }
    val pick = rememberOpenFile { uri ->
        if (uri != null) Music.bg({ h.importFile(Music.ctx, uri) }) { n, err ->
            if (err != null) { org.omarchy.music.ImportNotes.failed(h.label, err)
                Music.toast("Import failed: ${org.omarchy.music.ImportNotes.why(err).take(300)}") }
            else ("Added ${"%,d".format(n ?: 0)} ${h.label} plays" + if (n == 0) " (you had them all)" else "").let { org.omarchy.music.ImportNotes.ok(h.label, it); Music.toast("Import worked: $it") }
            if (err == null) org.omarchy.music.Stats.refresh(force = true)
        }
    }
    // (howTo, the steps to get the file, is in the setting's ⓘ now: SettingInfo)
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} ${h.label} plays imported" else "Nothing imported yet"
    Line("${h.label} history", state, h.count > 0, infoKey = h.label + " history", more = importSaid(h.label), seen = importSeen(h.label)) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Get the file", quiet = true) { Services.open(getAt) }
        if (h.count > 0) Pill("Clear", quiet = true) { asking = true }
        Pill("Import") { if (h.busy == null) pick.launch(types) }
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, containerColor = C.light,
        title = { Text("Clear your ${h.label} history?", style = T.title) },
        text = { Text("Its plays leave Most played, Artists and Wrapped. They come back if you import it again.", style = T.sub) },
        confirmButton = { TextButton({ asking = false; Music.bg({ h.clear(); org.omarchy.music.Stats.refresh(force = true) }) }) { Text("Clear", color = C.accent) } },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel", color = C.muted) } })
}

@Composable
private fun DeezerHistoryLine() {
    val h = org.omarchy.music.DeezerHistory
    var asking by remember { mutableStateOf(false) }
    val pick = rememberOpenFile { uri ->
        if (uri != null) Music.bg({ h.importFile(Music.ctx, uri) }) { n, err ->
            if (err != null) { org.omarchy.music.ImportNotes.failed("deezer", err)
                Music.toast("Import failed: ${org.omarchy.music.ImportNotes.why(err).take(300)}") }
            else ("Added ${"%,d".format(n ?: 0)} Deezer plays" + if (n == 0) " (you had them all)" else "").let { org.omarchy.music.ImportNotes.ok("deezer", it); Music.toast("Import worked: $it") }
            if (err == null) org.omarchy.music.Stats.refresh(force = true)
        }
    }
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} Deezer plays imported" else "Nothing imported yet"
    Line("Deezer history", state, h.count > 0, more = importSaid("deezer"), seen = importSeen("deezer")) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Get the file", quiet = true) { Services.open("https://www.deezer.com/account/privacy") }
        if (h.count > 0) Pill("Clear", quiet = true) { asking = true }
        // Any file: phones label Deezer's spreadsheet in different ways (from Drive, Gmail, Files), and a type it
        // didn't list was greyed out, so tapping it did nothing; the file is checked once it's picked
        Pill("Import") { if (h.busy == null) pick.launch(arrayOf("*/*")) }
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, containerColor = C.light,
        title = { Text("Clear your Deezer history?", style = T.title) },
        text = { Text("Its plays leave Most played, Artists and Wrapped. They come back if you import it again.", style = T.sub) },
        confirmButton = { TextButton({ asking = false; Music.bg({ h.clear(); org.omarchy.music.Stats.refresh(force = true) }) }) { Text("Clear", color = C.accent) } },
        dismissButton = { TextButton({ asking = false }) { Text("Cancel", color = C.muted) } })
}

/** This app's own play history: out to a file, and in from one made on another device (PlayExport). */
@Composable
private fun OwnHistoryLine() {
    val save = rememberSaveFile("application/json") { uri ->
        if (uri != null) Music.bg({ org.omarchy.music.PlayExport.export(Music.ctx, uri) }) { n, err ->
            Music.toast(if (err != null) "Couldn't export: ${err.message?.take(120)}" else "Exported the plays of %,d songs, your skips and your listening diary".format(n ?: 0))
        }
    }
    val pick = rememberOpenFile { uri ->
        if (uri != null) Music.bg({ org.omarchy.music.PlayExport.import(Music.ctx, uri) }) { said, err ->
            if (err != null) { org.omarchy.music.ImportNotes.failed("own", err)
                Music.toast("Import failed: ${org.omarchy.music.ImportNotes.why(err).take(300)}") }
            else { org.omarchy.music.ImportNotes.ok("own", said ?: ""); Music.toast("Import worked: $said")
                org.omarchy.music.Stats.refresh(force = true); Music.musicVersion++ }
        }
    }
    Line("This app's own play history", "", true, more = importSaid("own"), seen = importSeen("own")) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Export…", quiet = true) { save.launch("Radon Player play history ${java.time.LocalDate.now()}.json") }
        Pill("Import…") { pick.launch(arrayOf("*/*")) }
    }
}


/** Settings › Scanner, at the top: Prevent album cover changes. ((8.4.22, the owner's) Prevent auto mood scans is gone:
 *  no mood scan ever starts by itself, and Scan moods only does new songs.) */
@Composable
private fun ProtectLines() {
    val P = org.omarchy.music.Prefs
    var covers by remember { mutableStateOf(P.on(org.omarchy.music.CoverGuard.PREVENT)) }
    Line("Prevent album cover changes", "", covers) {
        Switch(covers, { covers = it; P.set(org.omarchy.music.CoverGuard.PREVENT, it) }, colors = swColors())
    }
}

/** Settings › Your music: the tools that fix your songs' files (on the phone, the app's own downloads). */
@Composable
private fun ToolLines(ui: Ui) {
    // Storage and damaged files: what takes the space, and the files that are empty, cut short or not music at all
    val fc = org.omarchy.music.FileCheck
    val res = fc.result
    Line("Storage and damaged files", "", false, note = fc.busy ?: res?.said ?: "") {
        if (fc.busy == null) Pill(if (res == null) "Check…" else "Check again", quiet = true) { fc.run() }
        if (fc.busy == null) Pill("Full check…", quiet = true) { fc.run(full = true) }
        if (fc.busy != null) Pill("Stop", quiet = true) { fc.stop() }
        if (res != null && fc.busy == null) Pill("Copy", quiet = true) { copyText("Radon Player storage", fc.text()); Music.toast("Copied") }
    }
    val leftOut = remember(fc.leftOut) { fc.leftOutCount() }
    if (leftOut > 0) Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("%,d file%s you told the check to leave out".format(leftOut, if (leftOut != 1) "s are ones" else " is one"), style = T.sub, modifier = Modifier.weight(1f))
        Pill("Check them again", quiet = true) { fc.bringBack(); Music.toast("The next check looks at them again") }
    }
    if (res != null) Column(Modifier.padding(start = 8.dp, bottom = 8.dp)) {
        @Composable fun part(name: String, rows: List<Pair<String, Long>>) {
            Text(name, style = T.sub.copy(color = C.accent), modifier = Modifier.padding(top = 6.dp))
            val most = rows.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
            rows.take(8).forEach { (what, bytes) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(what, style = T.sub.copy(color = C.fg), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(Modifier.padding(horizontal = 8.dp).width(70.dp).height(5.dp).clip(R.small).background(C.fg.copy(alpha = 0.08f))) {
                        Box(Modifier.fillMaxWidth((bytes.toFloat() / most).coerceIn(0.02f, 1f)).height(5.dp).background(C.accent)) }
                    Text(org.omarchy.music.SupportRules.size(bytes), style = T.sub)
                }
            }
        }
        if (res.damaged.isNotEmpty()) {
            Text("Damaged files", style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 6.dp))
            res.damaged.take(25).forEach { (name, why) -> Text("$name: $why", style = T.sub.copy(color = C.fg)) }
            if (res.damaged.size > 25) Text("…and %,d more: Copy has them all".format(res.damaged.size - 25), style = T.sub)
            // What to do with them is chosen song by song (DamagedDialog): new copies of the ones you tick, or never
            // listed again. Nothing is got again without being ticked: a search for a song that was never released
            // can find another song of that name, and put it in your song's place.
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (Music.upgrading != null) Text(Music.upgrading ?: "", style = T.sub)
                else Pill("Choose what to do (%,d)…".format(res.damaged.size)) { ui.damagedOpen = true }
            }
        }
        part("By kind of file", res.summary.byKind); part("Artists taking the most", res.summary.artists)
        part("Albums taking the most", res.summary.albums); part("Biggest songs", res.summary.biggest)
    }
    // New playlists sync: on from the start (most people want every playlist on both devices)
    val auto = org.omarchy.music.Prefs.on(org.omarchy.music.SyncPlaylists.AUTO, true)
    Line("New playlists sync", "", auto) {
        Switch(auto, { org.omarchy.music.Prefs.set(org.omarchy.music.SyncPlaylists.AUTO, it); Music.musicVersion++ }, colors = swColors())
    }
    // (9.1, the owner's) a download by several artists: asked which one it goes under
    val one = org.omarchy.music.OneArtist.on
    Line("One main artist for downloads", "", one) {
        Switch(one, { org.omarchy.music.Prefs.set(org.omarchy.music.OneArtistRules.PREF, it); Music.musicVersion++ }, colors = swColors())
    }
    // The file scans are on both: on the phone your own files are changed with All files access (Settings › Tagger),
    // through the same safe writes as everywhere (a copy, checked, one at a time). Files are only moved on the PC, and
    // Empty folders is the PC's (a phone has no Recycle Bin: a folder's leftovers would be gone for good).
    val ownNote = if (onPhone && !Music.canWriteOwnFiles()) "Your own files need All files access (Settings › Tagger); without it, only the songs the app downloaded are changed" else ""
    Line("Fix albums and artists", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "fixup" }
    }
    val n = org.omarchy.music.MusicTools.skip.size
    Line("Folders to leave alone", if (n > 0) "$n folder${if (n != 1) "s" else ""} left alone now" else "None chosen yet", false) {
        Pill("Choose…", quiet = true) { ui.tool = "skip" }
    }
    if (org.omarchy.music.FileTags.canListFolders) Line("Empty folders", if (onPhone) "On the phone there's no Recycle Bin: a folder you pick is deleted for good, with what's left in it" else "", false) {
        Pill("Clean up…", quiet = true) { ui.tool = "empty" }
    }
    Line("Live in song names", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "live" }
    }
    Line("Soundtrack notes in names", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "movie" }
    }
    Line("Fix genre names", ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "genres" }
    }
    Line("Songs without covers", "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "nocover" }
    }
    Line("Save covers into folders", if (onPhone) "On the phone it needs All files access (Settings › Tagger)" else "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "savecovers" }
    }
    Line("Covers from folders", "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "applycovers" }
    }
}

/** Scanner › Lyrics & moods: the lyrics scanner (lyrics into the files, then the songs it found none for), reading
 *  moods from songs' words, and the optional AI reading with your own Anthropic key. */
@Composable
private fun LyricsMoodsLines(ui: Ui) {
    val ls = org.omarchy.music.LyricsScan
    val moods = org.omarchy.music.Moods
    LaunchedEffect(ls.version) { ls.recount() }
    val c = ls.counts
    Line("Lyrics scanner", c?.let { "Lyrics in files: %,d · kept in the app: %,d · still to find: %,d".format(it.inFiles, it.inApp, it.toFind) } ?: "",
        ls.progress != null || org.omarchy.music.LyricsAutoSync.progress != null) {
        Pill(if (ls.progress != null) "Finding…" else if (org.omarchy.music.LyricsAutoSync.progress != null) "Timing…" else "Show…", quiet = true) { ui.tool = "lyrics" }
    }
    Line("Lyrics files (.lrc)", if (onPhone) "On the phone it needs All files access (Settings › Tagger)" else "", false) {
        Pill("Scan…", quiet = true) { ui.tool = "lrc" }
    }
    Line("Moods from lyrics", moods.reading?.let { (d, n) -> "Scanning: %,d of %,d".format(d, n) } ?: "", moods.reading != null) {
        if (moods.reading != null) Pill("Stop", quiet = true) { moods.stop() } else Pill("Scan moods", quiet = true) { moods.scan() }
    }
    // (8.4.27, the owner's) streamed songs in your library are heard from their stream: on the phone, on Wi-Fi only
    // unless this is on (the PC is never on mobile data, so it has no such switch)
    if (onPhone) {
        var mobile by remember { mutableStateOf(org.omarchy.music.Prefs.on(org.omarchy.music.StreamLibraryRules.MOBILE_DATA)) }
        Line("Scan streamed songs on mobile data", "", mobile) {
            Switch(mobile, { mobile = it; org.omarchy.music.Prefs.set(org.omarchy.music.StreamLibraryRules.MOBILE_DATA, it) }, colors = swColors())
        }
    }
    // Starting again: the moods worked out afresh from what was heard (quick), or everything forgotten to scan again
    Line("Reset mood and lyrics scans", "", false) {}
    // The buttons under it, not beside it (beside, they squeezed the words into a thin column)
    moods.removing?.let { (d, n) -> Text("Removing moods from your files… %,d of %,d".format(d, n), style = T.sub.copy(color = C.accent)) }
    run {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Reset moods", quiet = true) {
                Ui.current?.confirm = ("Are you sure? This works every song's moods out again from what the scans already heard and read. Moods " +
                    "from a sync, a backup or another app are dropped. Nothing is heard again; tap Scan moods on the Moods tab " +
                    "afterwards to write the new moods into your files. Continue?") to {
                    moods.resetAll(keepScans = true) { n -> Music.toast("Moods worked out again for %,d songs: Scan moods writes them into the files".format(n)) } }
            }
            Pill("Reset sound scan", quiet = true) {
                Ui.current?.confirm = ("Are you sure? This forgets what the sound scans heard for all your songs, so every song " +
                    "is heard again: run Scan moods on the Moods tab afterwards (it takes as long as the first time). The lyrics " +
                    "readings and moods you picked yourself stay. Continue?") to {
                    moods.reset(org.omarchy.music.Moods.RESET_SOUND) { n -> Music.toast("Sound scan reset for %,d songs: run Scan moods on the Moods tab".format(n)) } }
            }
            Pill("Clear my moods", quiet = true) {
                Ui.current?.confirm = ("Are you sure? This clears every mood you picked yourself in the Tagger, and what your " +
                    "fixes taught the scans, so those songs' moods are worked out from their sound and words like the rest. The " +
                    "next Scan moods rewrites only the MOOD tag of their files (nothing else in them changes). Continue?") to {
                    moods.clearPicked { n -> Music.toast("Your moods cleared from %,d songs".format(n)) } }
            }
            Pill("Remove all moods", quiet = true) {
                // (8.4.27, the owner's) which moods go: only what the scans found, that and the moods you chose, or every
                // mood, your mood examples too. Each asks once more before anything changes.
                val M = org.omarchy.music.Moods
                fun go(mode: Int, what: String) {
                    Ui.current?.confirm = ("Are you sure? $what The MOOD tag and the words' reading (MOOD_LYRICS) are taken out of " +
                        "those songs' files (only those two: the artist, album, title and every other tag stay exactly as they are). " +
                        "Then run Scan moods on the Moods tab to give them their moods again from their sound and words; that takes " +
                        "as long as the first time. Continue?") to {
                        moods.removeAll(mode) { changed, left, stuck ->
                            // (8.4.4) left: the playing song (and the next), taken out of its file as soon as it isn't playing;
                            // stuck: files this $DEVICE can't change now, their moods ignored and tried again at every start
                            val later = if (left > 0) "; the playing song's file follows as soon as it stops playing" else ""
                            if (stuck == 0) Music.toast("Moods removed (%,d files changed%s): run Scan moods on the Moods tab".format(changed, later))
                            else Music.toast(("Moods removed from %,d files. %,d this $DEVICE won't let the app change yet: their moods are ignored " +
                                "and taken out when it can (Settings › Problems says why)%s").format(changed, stuck, later)) } }
                }
                Ui.current?.choices = "Remove which moods? Even the ones you chose yourself?" to listOf(
                    "Only the ones the scan found (keep the moods I chose and my mood examples)" to {
                        go(M.REMOVE_SCANNED, "This forgets every mood the scans found. Moods you chose yourself (kept for good or until a rescan) and your mood examples stay, in the app and in their files.") },
                    "The scan's and the ones I chose (keep my mood examples; mine are backed up first)" to {
                        go(M.REMOVE_WITH_MINE, "This forgets every mood the scans found and every mood you chose yourself. Your mood examples stay, and their songs keep the moods you gave them. The moods you chose are backed up first: Restore removed moods (the Moods tab, and here) puts them back whenever you like.") },
                    "Every mood, my mood examples too (mine and the examples are backed up first)" to {
                        go(M.REMOVE_EVERYTHING, "This forgets every mood on every song: the scans', the ones you chose yourself, and all your mood examples (Mood is right / wrong), for a completely fresh scan. Your mood examples and the moods you chose are backed up first: Restore removed moods (the Moods tab, and here) puts them back whenever you like. The backup is kept until you restore it, or until you remove newer ones in its place.") })
            }
        }
    }
    RestoreRemovedExamples()   // (8.4.27) the mood examples Remove all moods › Every mood took away, kept to put back
    var on by remember { mutableStateOf(org.omarchy.music.Moods.aiSwitch()) }
    var key by remember { mutableStateOf(org.omarchy.music.Prefs.text(org.omarchy.music.Moods.AI_KEY)) }
    Line("AI reading of lyrics (optional)", if (on && key.isNotBlank()) "Lyrics are read by Claude, with your key" else if (on) "No key saved yet: lyrics are read on this $DEVICE" else "",
        on && key.isNotBlank(), alert = true) {
        Switch(on, { on = it; org.omarchy.music.Prefs.set(org.omarchy.music.Moods.AI_ON, it) }, colors = swColors())
    }
    if (on) {
        var testing by remember { mutableStateOf(false) }
        var tested by remember { mutableStateOf("") }
        Field(key, "Anthropic API key", password = true) { key = it }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Pill("Get a key", quiet = true) { Services.open("https://platform.claude.com/settings/keys") }
            Pill("Save") {
                org.omarchy.music.Prefs.setText(org.omarchy.music.Moods.AI_KEY, org.omarchy.music.Moods.cleanKey(key))
                // A key saved: the AI reading is on (the switch shows it); you can still turn it off.
                if (key.isNotBlank()) { org.omarchy.music.Prefs.set(org.omarchy.music.Moods.AI_ON, true); on = true }
                Music.toast(if (key.isBlank()) "Key taken off" else "Key saved: lyrics are read by the AI from now on")
            }
            // One tiny request (a fraction of a cent): says whether the key and the account's credits work
            Pill(if (testing) "Testing…" else "Test the key", quiet = true) {
                if (!testing) {
                    if (org.omarchy.music.Moods.cleanKey(key) != org.omarchy.music.Moods.cleanKey(org.omarchy.music.Prefs.text(org.omarchy.music.Moods.AI_KEY)))
                        org.omarchy.music.Prefs.setText(org.omarchy.music.Moods.AI_KEY, org.omarchy.music.Moods.cleanKey(key))  // tests the key in the box
                    testing = true; tested = ""
                    org.omarchy.music.Moods.testAi { why ->
                        testing = false
                        tested = if (why.isEmpty()) "✓ The key works: the AI reads the lyrics" else "✗ The key didn't work: $why"
                        Music.toast(tested)
                    }
                }
            }
        }
        // (8.4.28, the owner's) Which Claude reads the lyrics, with about what each costs, per song and for 4,000 songs
        var model by remember { mutableStateOf(org.omarchy.music.Moods.aiChoice()) }
        Line("AI model", model.label + ": " + model.name, true) {
            Pill("Change…", quiet = true) {
                Ui.current?.choices = "Which Claude reads your lyrics? (about what it costs your Anthropic account)" to
                    org.omarchy.music.AiModelRules.ALL.map { c ->
                        ((if (c.id == model.id) "✓ " else "") + org.omarchy.music.AiModelRules.line(c) + ": " + c.about) to {
                            org.omarchy.music.Prefs.setText(org.omarchy.music.AiModelRules.PREF, c.id); model = c
                            Music.toast("Lyrics are read by ${c.name} from now on")
                        }
                    }
            }
        }
        for (c in org.omarchy.music.AiModelRules.ALL)
            Text((if (c.id == model.id) "● " else "○ ") + org.omarchy.music.AiModelRules.line(c),
                style = if (c.id == model.id) T.sub.copy(color = C.accent) else T.sub)
        Text(org.omarchy.music.AiModelRules.NOTE, style = T.sub, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
        // (8.4.31, the owner's) the songs the AI read before, read again with the examples as they are now: you choose
        var counting by remember { mutableStateOf(false) }
        Line("Read the words again (review)", "Songs the AI read before: read again, nothing changes until you choose", true) {
            Pill(if (counting) "Counting…" else "Start…", quiet = true) {
                if (!counting && !org.omarchy.music.Moods.wordsBusy) { counting = true
                    Music.bg({ org.omarchy.music.Moods.rereadSongs().size }) { n, _ -> counting = false
                        val songs = n ?: 0
                        if (songs == 0) Music.toast("No songs to read again: none the AI read that aren't mood examples or set by you")
                        else Ui.current?.confirm = org.omarchy.music.WordsReviewRules.ask(songs, model.name,
                            org.omarchy.music.AiModelRules.cost(model, songs)) to { org.omarchy.music.Moods.rereadForReview() }
                    }
                }
            }
        }
        // The answer right here (a toast can hide behind this sheet)
        if (testing) Text("Testing the key with Anthropic…", style = T.sub)
        else if (tested.isNotEmpty()) Text(org.omarchy.music.Moods.hideKey(tested),
            style = T.sub.copy(color = if (tested.startsWith("✓")) C.accent else C.red))
        val status = org.omarchy.music.Moods.aiStatus
        if (status.isNotEmpty()) Text("Last AI problem: ${org.omarchy.music.Moods.hideKey(status)}", style = T.sub.copy(color = C.red))
    }
}

/** (8.4.48, the owner's) The PC's keyboard shortcuts, every one, in a list ([org.omarchy.music.KeyShortcuts]). */
@Composable
private fun KeyShortcutsLine() {
    var open by remember { mutableStateOf(false) }
    Line("Keyboard shortcuts", "", true) { Pill("Show all") { open = true } }
    if (open) AlertDialog(onDismissRequest = { open = false }, containerColor = C.light,
        title = { Text("Keyboard shortcuts", style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("The single keys work whenever you aren't typing in a box.", style = T.sub.copy(color = C.muted))
                for (g in org.omarchy.music.KeyShortcuts.groups) {
                    Text(g.name, style = T.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = C.accent),
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                    for (k in g.keys) Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                        Text(k.keys, style = T.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), modifier = Modifier.width(150.dp))
                        Text(k.does, style = T.body, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text("Close", color = C.accent) } })
}

/** Start with Windows (the PC): in the tray when you sign in, ready for the media keys and the phone. */
@Composable
private fun StartupLine() {
    var on by remember { mutableStateOf(org.omarchy.music.Startup.isOn()) }
    val sys = org.omarchy.music.Startup.system   // "Windows" or "Linux"
    Line("Start with $sys", "", on, infoKey = "Start with Windows or Linux") {
        Switch(on, { want -> if (org.omarchy.music.Startup.set(want)) on = org.omarchy.music.Startup.isOn()
            else Music.toast("Couldn't: only the installed app can start with $sys") }, colors = swColors())
    }
}

/** Names that stay whole: artists with a comma or "&" in their own name, never taken for two artists. */
@Composable
private fun WholeArtistsLine() {
    val W = org.omarchy.music.WholeArtists
    var yours by remember { mutableStateOf(org.omarchy.music.Prefs.text(W.PREF)) }
    var edit by remember { mutableStateOf<String?>(null) }
    val n = W.parse(yours).size
    Line("Names that stay whole", "${W.BUILT_IN.size} known already" + (if (n > 0) " · $n added by you" else " · none added by you"), true) {
        Pill("Edit…", quiet = true) { edit = yours }
    }
    edit?.let { text ->
        AlertDialog(onDismissRequest = { edit = null }, containerColor = C.light,
            title = { Text("Names that stay whole", style = T.head) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("One artist a line, written as on their songs. Known already: ${W.BUILT_IN.joinToString("; ")}", style = T.sub)
                Field(text, "Tyler, The Creator", multiLine = true) { edit = it }
            } },
            confirmButton = { TextButton({
                val now = W.parse(text).joinToString("\n")
                org.omarchy.music.Prefs.setText(W.PREF, now); yours = now; W.set(W.parse(now)); edit = null
                org.omarchy.music.Stats.refresh(force = true); Music.musicVersion++
                Music.toast("Saved: your artists and stats are counted again")
            }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ edit = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** Record slow frames: for lag you can feel but not show. Turn it on, do what stutters, turn it off, Copy. */
@Composable
private fun SlowFramesLine() {
    val R = org.omarchy.music.FrameLogRules
    val log = FrameWatch.log
    Line("Record slow frames", if (FrameWatch.on) "Recording: ${R.line(log)}. Do what feels laggy, then turn this off and Copy"
        else if (log.frames > 0) "Recorded: ${R.line(log)}"
        else "", FrameWatch.on) {
        if (!FrameWatch.on && log.frames > 0) {
            Pill("Copy", quiet = true) { copyText("Radon Player slow frames", R.report(log, org.omarchy.music.appVersion, DEVICE)); Music.toast("Copied the slow frames") }
            Pill("Clear", quiet = true) { FrameWatch.clear() }
        }
        Switch(FrameWatch.on, { FrameWatch.on = it }, colors = swColors())
    }
}

/** Battery saver: the scans that listen to or look up every song wait until the device is plugged in. Each device's own. */
@Composable
private fun BatterySaverLine() {
    var on by remember { mutableStateOf(org.omarchy.music.Prefs.on(org.omarchy.music.BatterySaverRules.PREF)) }
    val sys = remember { runCatching { org.omarchy.music.Power.systemSaver() }.getOrDefault(false) }
    Line("Battery saver", if (sys) "On now, by itself: the phone's own battery saver is on" else "", on || sys) {
        Switch(on, { on = it; org.omarchy.music.Prefs.set(org.omarchy.music.BatterySaverRules.PREF, it) }, colors = swColors())
    }
}

/** Discord (the PC): what you play on your Discord profile. */
@Composable
private fun DiscordLine() {
    val d = org.omarchy.music.Discord
    org.omarchy.music.DiscordWeb.version
    val straight = org.omarchy.music.DiscordWeb.ready
    val shownAs = if (!d.on) "" else (when (d.kind) {
        d.TOP -> "Shown as Always on top: \"Competing in Radon Player\", the song and its plays under it: nothing shows over it on Discord, not a game, not Go Live"
        d.GAME -> "Shown as Like a game: \"Playing Radon Player\": Discord shows one Playing at a time, the latest, so a game started after it takes its place"
        d.AUTO -> "Shown as Auto: \"Listening to\", as Spotify shows, and Always on top while you play a game, so the music shows over it" +
            (if (onPhone) ". The phone doesn't look for games, so here it's Listening to" else if (d.autoOnTop) ". A game is running: on top now" else "")
        else -> "Shown as Listening to: \"Listening to Radon Player\", as Spotify shows: a game you play shows over it"
    } + if (d.fellBack && d.kind != d.LISTEN) "\n\nYour Discord didn't take this one, so it shows as \"Listening to\" instead. Pick it again to try once more" else "")
    Line(if (onPhone) "Show on Discord" else "Discord", when {
        !d.on -> ""
        straight && d.status == "on" -> "Showing what you play on your Discord profile, with the Discord app closed too"
        straight && d.status.isEmpty() -> "On: it shows once a song is playing"
        d.status == "on" -> "Showing what you play on your Discord profile"
        onPhone && d.status.isEmpty() -> "On: it shows once a song is playing"
        d.status.isEmpty() || d.status == "Discord isn't open" -> "On, but Discord isn't open: open the Discord app (or Vesktop) on this PC and it shows up"
        else -> "On · ${d.status}"
    }, d.on && d.status == "on", infoKey = "Discord", more = shownAs) {
        Switch(d.on, { d.setOn(it) }, colors = swColors())
    }
    // (8.4.46, the owner's) Refresh: the song sent to Discord again, when it isn't showing what you play
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    val getIt = onPhone && !straight && (!d.on || d.status.let { it.isNotEmpty() && it != "on" })
    if (d.on || getIt) Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.End) {
        if (getIt) Pill("Get or update Discord", quiet = true) { runCatching { links.openUri("https://play.google.com/store/apps/details?id=com.discord") } }
        if (getIt && d.on) Spacer(Modifier.width(6.dp))
        if (d.on) Pill("Refresh") { d.refresh(); Music.toast("Sending the song to Discord again: it shows in a few seconds while a song plays") }
    }
    if (!d.on) return
    DiscordSignIn()
    // How it shows: Discord puts the kinds in its own order (Competing, Streaming, Playing, then Listening), so only
    // Competing stays above a game or a Go Live
    // (8.4.47, the owner's) an ⓘ that says what each way does, and why you'd want a game or on top
    var kindsInfo by remember { mutableStateOf(false) }
    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Show it as", style = T.sub)
        InfoDot(false, "Show it as") { kindsInfo = true }
    }
    if (kindsInfo) InfoDialog("Show it as", DISCORD_KINDS_INFO, if (onPhone) DISCORD_KINDS_PHONE else "") { kindsInfo = false }
    Row(Modifier.padding(vertical = 4.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("Always on top", d.kind == d.TOP) { d.setKind(d.TOP) }
        Chip("Like a game", d.kind == d.GAME) { d.setKind(d.GAME) }
        Chip("Listening to", d.kind == d.LISTEN) { d.setKind(d.LISTEN) }
        Chip("Auto", d.kind == d.AUTO) { d.setKind(d.AUTO) }
    }
    DiscordAppId()
}


/** The PC's Phone remote: the phone app plays music here, pairs with the code shown, finds the PC by itself. */
@Composable
private fun PhoneRemoteLines() {
    val h = org.omarchy.music.RemoteHost
    Line("Phone remote", if (h.running) "On: the pairing code is ${h.code}" else "", h.running,
        more = if (!h.running) "" else "If the phone doesn't list this PC, type one of the addresses shown under this setting into Desktop address on the phone. " +
            "No address there means this PC isn't on a network the phone can reach right now.") {
        Switch(h.running, { h.setOn(it) }, colors = swColors())
    }
    if (h.running) {
        Text(h.code, style = T.title.copy(fontSize = 28.sp, color = C.accent), modifier = Modifier.padding(bottom = 6.dp))
        // The address to type on the phone when it doesn't find this PC by itself (another network, Tailscale)
        val addrs = remember(h.running) { h.addresses() }
        if (addrs.isNotEmpty()) {
            for (a in addrs) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(a.ip, style = T.title.copy(color = C.accent), modifier = Modifier.width(170.dp))
                Text(org.omarchy.music.PairAddressRules.label(a), style = T.sub)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
    for ((tok, name) in h.phones) Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Paired: $name", style = T.sub, modifier = Modifier.weight(1f))
        Pill("Forget", quiet = true) { h.forget(tok) }
    }
}

/** Sync with phone/PC (Sync.kt): once paired, the two apps swap their data and merge it, both ways, in one tap. */
@Composable
private fun SyncLines(ui: Ui) {
    val s = org.omarchy.music.Sync
    val host = org.omarchy.music.RemoteHost
    val pc = host.supported
    val other = if (pc) "phone" else "PC"
    if (if (pc) !(host.running && host.phones.isNotEmpty()) else !Remote.paired) return
    val last = if (s.lastAt > 0) "Last synced ${s.ago(s.lastAt)}" + (if (s.lastWith.isNotEmpty()) " with ${s.lastWith}" else "") +
        ": " + s.lastText.removePrefix("Synced: ") + (if (s.lastFail.isNotEmpty()) "\n" + s.lastFail else "") +
        org.omarchy.music.Moods.lastOutcome.let { if (it.isEmpty()) "" else "\n" + it }   // (8.4.21) what became of the moods
        else if (s.lastFail.isNotEmpty()) "Not synced yet\n" + s.lastFail else "Not synced yet"
    val note = s.busy ?: if (pc && s.waiting) "Waiting for the phone: open Radon Player on it (on the same network) and it syncs " +
        "within 20 seconds" else last
    // Sync album covers: off, a sync skips the covers (quick once they already match); on for the sync you need them in
    var covers by remember { mutableStateOf(org.omarchy.music.TagMatch.covers) }
    Line("Sync album covers", "", covers) {
        Switch(covers, { covers = it; org.omarchy.music.Prefs.set(org.omarchy.music.CoverSyncRules.PREF_OFF, !it) }, colors = swColors())
    }
    Line("Sync with $other", "", false, note = note, infoKey = "Sync with phone or PC") {
        when {
            // (8.4.15, the owner's) a sync going now can be stopped, on either device
            s.busy != null -> Pill("Cancel", quiet = true) { s.cancel() }
            pc && s.waiting -> Pill("Cancel", quiet = true) { s.cancelAsk() }
            pc && s.previewWaiting -> Text("Waiting for the phone…", style = T.sub)
            else -> {
                // Preview: what a sync would change on each device, shown before anything is changed
                Pill("Preview", quiet = true) { if (pc) { s.askPreview(); Music.toast("Asking the phone: open Radon Player on it (on the same network)") } else s.previewNow() }
                Spacer(Modifier.width(6.dp))
                Pill("Sync now") { if (pc) s.ask() else s.now() }
            }
        }
    }
    s.preview?.let { p ->
        val R = org.omarchy.music.SyncPreviewRules
        AlertDialog(onDismissRequest = { s.preview = null }, containerColor = C.light,
            title = { Text(if (p.failed.isNotEmpty()) "Couldn't look" else R.title(p.here, p.there), style = T.head) },
            text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(p.failed.ifEmpty { R.body(p.here, p.there, "this $DEVICE", p.with) }, style = T.sub) } },
            confirmButton = { if (p.failed.isEmpty()) TextButton({ s.preview = null; if (pc) s.ask() else s.now() }) { Text("Sync now", color = C.accent) }
                else TextButton({ s.preview = null; if (pc) s.askPreview() else s.previewNow() }) { Text("Try again", color = C.accent) } },
            dismissButton = { TextButton({ s.preview = null }) { Text("Close", color = C.muted) } })
    }
    // What the last sync changed here, a line each: which playlists gained or lost songs, favorites, the rest
    val changes = s.lastChanges
    if (s.lastAt > 0) {
        var showChanges by remember { mutableStateOf(false) }
        Row(Modifier.padding(start = 8.dp, bottom = 4.dp)) {
            Pill(if (changes.isEmpty()) "The last sync changed nothing here" else if (showChanges) "Hide what changed" else "What the last sync changed here (%,d)".format(changes.size), quiet = true) {
                showChanges = !showChanges }
        }
        if (showChanges) Column(Modifier.padding(start = 8.dp, bottom = 8.dp)) { changes.forEach { Text("•  $it", style = T.sub.copy(color = C.fg)) } }
    }
    Line("Songs' own volumes and EQs", "", s.songsOn) {
        Switch(s.songsOn, { s.setSongsOn(it) }, colors = swColors())
    }
    TagMatchLine(other)
    MoodMatchLine(other)
    // (9.0.5, the owner's) on the device that takes the moods: the songs behind the counts that still differ, by name
    if (org.omarchy.music.MoodMatch.takes) org.omarchy.music.Moods.whyApartText().takeIf { it.isNotEmpty() }?.let { why ->
        Line("Why the moods differ", why.substringBefore('\n').removeSuffix(":") + (if ('\n' in why) " (ⓘ lists them)" else ""), ok = '\n' !in why, more = why.takeIf { '\n' in it } ?: "") {
            if ('\n' in why) Pill("Copy", quiet = true) { copyText("Moods that differ", why); Music.toast("Copied") }
        }
    }
    if (s.undoAt > 0) Line("Undo last sync", "The last sync was ${s.ago(s.undoAt)}", false) {
        Pill("Undo", quiet = true) { ui.confirm = "Put this $DEVICE's playlists, favorites and settings back as they were before the last sync?" to { s.undo() } }
    }
}

/** Folders sync leaves alone: their songs never take tags or covers from the other device, nor send theirs. */
@Composable
private fun SyncIgnoreLines() {
    val ig = org.omarchy.music.SyncIgnore
    var typed by remember { mutableStateOf("") }
    val pick = rememberFolderPick { path -> if (path != null) ig.add(path) }
    Line("Folders sync leaves alone", "", ig.all.isNotEmpty()) {
        if (pick != null) Pill("Choose\u2026", quiet = true) { pick() }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field(typed, "A folder, e.g. Unreleased") { typed = it } }
        Pill("Add") { if (typed.isNotBlank()) { ig.add(typed); typed = "" } }
    }
    ig.all.forEach { f ->
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(f, style = T.sub, modifier = Modifier.weight(1f))
            Pill("Remove", quiet = true) { ig.remove(f) }
        }
    }
}

/** Tags & covers match: the songs on both devices kept with the same tags and album art, the main device's. */
@Composable
private fun TagMatchLine(other: String) {
    val m = org.omarchy.music.TagMatch
    val P = org.omarchy.music.Prefs
    var asking by remember { mutableStateOf(false) }
    val on = P.on(m.ON)
    val mainName = if (m.main == "pc") "the PC" else "the phone"
    val receiver = if (m.main == "pc") "the phone" else "the PC"
    Line("Tags match", "", on,
        note = when {
            !on -> ""
            m.isMain -> "Main device: this $DEVICE. It sends, the $other takes"
            else -> "Main device: the $other. It sends, this $DEVICE takes"
        }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (on) Pill("Main: ${if (m.main == "pc") "PC" else "phone"}", quiet = true) { asking = true }
            Switch(on, { v -> if (v) asking = true else P.set(m.ON, false) }, colors = swColors())
        }
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, containerColor = C.light,
        title = { Text("Which device leads?", style = T.title) },
        text = { Text("At each sync the other device's copies of your songs are made the same as the main device's: their tags, lyrics, " +
            "moods and covers are replaced with its. Pick the one whose songs are right.", style = T.sub) },
        confirmButton = { TextButton({ asking = false; P.setText(m.MAIN, "pc"); P.set(m.ON, true); m.refreshSoon(); org.omarchy.music.Sync.soon() }) {
            Text("The PC", color = C.accent) } },
        dismissButton = { TextButton({ asking = false; P.setText(m.MAIN, "phone"); P.set(m.ON, true); m.refreshSoon(); org.omarchy.music.Sync.soon() }) {
            Text("The phone", color = C.accent) } })
}

/** Moods match: the moods of the songs on both devices made the same as the main device's, apart from Tags match. */
@Composable
private fun MoodMatchLine(other: String) {
    val m = org.omarchy.music.MoodMatch
    val P = org.omarchy.music.Prefs
    var asking by remember { mutableStateOf(false) }
    val on = P.on(m.ON)
    val mainName = if (m.main == "pc") "the PC" else "the phone"
    val receiver = if (m.main == "pc") "the phone" else "the PC"
    Line("Moods match", "", on,
        note = if (org.omarchy.music.TagMatch.on) "Tags match is on: the moods follow its main device, the ${if (m.main == "pc") "PC" else "phone"}"
            else org.omarchy.music.MoodMatchRules.note(on, m.main, m.here, DEVICE, other)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!org.omarchy.music.TagMatch.on) {
                if (on) Pill("Main: ${if (m.main == "pc") "PC" else "phone"}", quiet = true) { asking = true }
                Switch(on, { v -> if (v) asking = true else P.set(m.ON, false) }, colors = swColors())
            }
        }
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false }, containerColor = C.light,
        title = { Text("Whose moods are kept?", style = T.title) },
        text = { Text("The main device's moods are put on the other's copies of the same songs at each sync, and written into " +
            "their files. Pick the one whose moods are right (where you scan). The other device's moods are replaced, except the " +
            "ones you picked yourself.", style = T.sub) },
        confirmButton = { TextButton({ asking = false; P.setText(m.MAIN, "pc"); P.set(m.ON, true); org.omarchy.music.Sync.soon() }) {
            Text("The PC", color = C.accent) } },
        dismissButton = { TextButton({ asking = false; P.setText(m.MAIN, "phone"); P.set(m.ON, true); org.omarchy.music.Sync.soon() }) {
            Text("The phone", color = C.accent) } })
}

/** Time choice: Most played's Songs time, Albums time and Artists time in hours or in minutes. */
@Composable
private fun TimeChoiceLine() {
    val names = linkedMapOf("hours" to "Hours", "minutes" to "Minutes")
    Line("Time choice", "", false) {
        Box {
            var open by remember { mutableStateOf(false) }
            Pill("${names[TimeChoice.unit] ?: "Hours"} ▾", quiet = true) { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                names.forEach { (k, l) ->
                    androidx.compose.material3.DropdownMenuItem({ Text(l, style = T.body.copy(color = if (k == TimeChoice.unit) C.accent else C.fg)) },
                        { open = false; TimeChoice.choose(k) })
                }
            }
        }
    }
}

/** Stream quality: what songs play in when they aren't on this device (FLAC 24-bit, FLAC 16-bit or 320 kbps), for
 *  every service's songs, as they all stream from Tidal; YouTube's (without Tidal, or songs Tidal hasn't got) stay
 *  YouTube's best. */
@Composable
private fun StreamQualityLine() {
    QualityPick("Stream quality on Wi-Fi", if (!Music.tidal.connected) "Tidal isn't connected: songs stream from YouTube" else "", Music.streamQuality) { Music.chooseStreamQuality(it) }
    // (9.0, the owner's) one for mobile data, picked by you: the same as Wi-Fi's until you pick another
    QualityPick("Stream quality on mobile data",
        if (org.omarchy.music.platformName == "pc") "For a phone: this computer always uses the Wi-Fi one" else "Pick a smaller one to save mobile data; nothing is changed for you",
        org.omarchy.music.StreamQualityRules.mobile(Music.streamQualityMobile, Music.streamQuality)) { Music.chooseStreamQualityMobile(it) }
}
@Composable
private fun QualityPick(title: String, sub: String, now: String, pick: (String) -> Unit) {
    val names = org.omarchy.music.StreamQualityRules.NAMES
    Line(title, sub, true) {
        Box {
            var open by remember { mutableStateOf(false) }
            Pill("${names[now] ?: "FLAC 24-bit"} ▾", quiet = true) { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                names.forEach { (k, l) ->
                    androidx.compose.material3.DropdownMenuItem({ Text(l, style = T.body.copy(color = if (k == now) C.accent else C.fg)) },
                        { open = false; pick(k) })
                }
            }
        }
    }
}

/** Download quality: MP3 320 kbps, FLAC 16-bit or FLAC 24-bit, for every download from then on. They come from Tidal
 *  (it needs a Tidal subscription); a song Tidal hasn't got, or every song without Tidal, comes from YouTube instead, at
 *  YouTube's best (it has no FLAC). */
@Composable
private fun DownloadQualityLine() {
    val names = linkedMapOf("mp3" to (if (org.omarchy.music.CAN_MP3) "MP3 320 kbps" else "320 kbps (AAC)"), "flac16" to "FLAC 16-bit", "flac24" to "FLAC 24-bit")
    Line("Download quality", if (!Music.tidal.connected) "Tidal isn't connected: downloads come from YouTube" else "", true) {
        Box {
            var open by remember { mutableStateOf(false) }
            Pill("${names[Music.downloadQuality] ?: "FLAC 24-bit"} ▾", quiet = true) { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                names.forEach { (k, l) ->
                    androidx.compose.material3.DropdownMenuItem({ Text(l, style = T.body.copy(color = if (k == Music.downloadQuality) C.accent else C.fg)) },
                        { open = false; Music.chooseDownloadQuality(k) })
                }
            }
        }
    }
}

/** For songs from Spotify, Apple Music and the rest, which can't be downloaded here: DumpMedia, a paid app that saves
 *  them as files, which then play here as your own songs (Folders). */
@Composable
private fun OtherServicesLine() {
    Line("Downloading from Spotify, Apple Music and others", "", false) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.End) {
        Pill("Open DumpMedia's website", quiet = true) { Services.open("https://www.dumpmedia.com/") }
    }
}

/** What a backup holds, as Back up… tells it before making one (Backup.kt's list, in plain words). */
private val BACKUP_KEEPS = listOf(
    "Playlists, their folders and pictures, and your favorites",
    "Plays and skips counted here, repeats and the listening diary",
    "Imported histories: Spotify, Apple Music, Deezer, YouTube, Tidal",
    "Every merge and \"Not the same\" from Duplicates, artist merges, separated songs, and what you hid from the stats",
    "Moods and mood lists, pins, saved queues, artists you follow",
    "Lyrics you typed in or timed, and the pictures and covers you picked",
    "Settings, looks, layouts, visualizers, equalizer and presets",
    "Each song's speed; each song's volume and Custom EQ (put back only on the same kind of device)",
)
private val BACKUP_LEAVES = listOf(
    "Your songs themselves: copy your music folder separately",
    "Sign-ins (Last.fm, Spotify, Tidal, Apple Music): sign in again after restoring",
    "This ${DEVICE}'s own folders, sound output and text size",
    "Plays not yet sent to Last.fm (they stay in the app's own count)",
    "What the app finds again by itself: covers, artists' pictures, lyrics found online, credits",
)

/** Back up… / Restore…: the app's own files (playlists, favorites, plays, settings, imports) in a zip of your choosing. */
@Composable
private fun BackupLines(activity: Any?) {
    val ctx = Music.ctx
    var asking by remember { mutableStateOf<String?>(null) }
    var telling by remember { mutableStateOf(false) }
    val save = rememberSaveFile("application/zip") { uri ->
        if (uri != null) Music.bg({ org.omarchy.music.Backup.make(ctx, uri) }) { n, err ->
            Music.toast(if (err != null) "Couldn't back up: ${err.message?.take(100)}" else "Backed up ($n files)")
        }
    }
    val open = rememberOpenFile { uri -> asking = uri }
    Line("Back up and restore", "", false) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Restore…", quiet = true) { open.launch(arrayOf("application/zip", "application/octet-stream")) }
        Pill("Back up…") { telling = true }
    }
    // What a backup holds and what it leaves out, told before it is made
    if (telling) AlertDialog(onDismissRequest = { telling = false }, containerColor = C.light,
        title = { Text("What this backup keeps", style = T.title) },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Kept", style = T.body, color = C.accent)
            BACKUP_KEEPS.forEach { Text("•  $it", style = T.sub) }
            Text("Not kept", style = T.body, color = C.accent, modifier = Modifier.padding(top = 6.dp))
            BACKUP_LEAVES.forEach { Text("•  $it", style = T.sub) }
        } },
        confirmButton = { TextButton({ telling = false; save.launch("Radon Player backup ${java.time.LocalDate.now()}.zip") }) { Text("Back up", color = C.accent) } },
        dismissButton = { TextButton({ telling = false }) { Text("Cancel", color = C.muted) } })
    // Back up by itself: every day or week, into the app's own folder, the newest five kept
    val B = org.omarchy.music.Backup
    var every by remember { mutableStateOf(B.autoEvery()) }
    val newest = remember(every, B.autoAt) { B.newestAuto(ctx) }
    val copy = rememberSaveFile("application/zip") { uri ->
        if (uri != null) Music.bg({ B.saveNewest(ctx, uri) }) { _, err -> Music.toast(if (err != null) "Couldn't save it: ${err.message?.take(100)}" else "Saved a copy of the newest backup") }
    }
    Line("Back up by itself", "", every != "off",
        note = if (newest != null) "Newest: ${newest.name.removePrefix("Radon Player backup ").removeSuffix(".zip")}" else if (every != "off") "The first one is made within a minute" else "") {
        if (newest != null) Pill("Save a copy…", quiet = true) { copy.launch(newest.name) }
        ChoicePill(org.omarchy.music.BackupScheduleRules.CHOICES, every) { every = it; B.setAuto(it) }
    }
    asking?.let { uri ->
        AlertDialog(onDismissRequest = { asking = null }, containerColor = C.light,
            title = { Text("Restore this backup?", style = T.title) },
            text = { Text("Your playlists, favorites, plays, settings and imported histories become the backup's (what's here now is kept " +
                "beside them, in case). The app closes after: open it again.", style = T.sub) },
            confirmButton = { TextButton({
                asking = null
                Music.restoring = true
                Music.bg({ org.omarchy.music.Backup.restore(ctx, uri) }) { names, err ->
                    if (err != null) { Music.restoring = false; Music.toast("Couldn't restore: ${err.message?.take(120)}") }
                    else { Music.toast("Restored ${names?.size ?: 0} files: open the app again"); Music.scope.launch {
                        kotlinx.coroutines.delay(1500); org.omarchy.music.Backup.close(activity) } }
                }
            }) { Text("Restore", color = C.red) } },
            dismissButton = { TextButton({ asking = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** Notifications: the player in the notification shade needs them. On: Android's question (or its settings page,
 *  once it won't ask again); off: its settings page (only Android can turn them off). */
@Composable
private fun NotificationsLine(activity: Any?) {
    Music.resumed
    val on = Music.notificationsOn()
    val ask = rememberPermission { ok ->
        Music.resumed++
        if (!ok) openSystemSettings("notifications")
    }
    Line("Notifications", if (on) "" else "The player isn't in your notifications or on the lock screen", on) {
        Switch(on, { want ->
            if (want && org.omarchy.music.sdkAtLeast(33) && activity != null &&
                (shouldExplain(activity, Perm.NOTIFY) || !org.omarchy.music.Prefs.on("notif_asked"))) {
                org.omarchy.music.Prefs.set("notif_asked", true)
                ask.launch(Perm.NOTIFY)
            } else openSystemSettings("notifications")
        }, colors = swColors())
    }
}

/** 2.0's playback switches: the lock screen player, carrying on across the PC and the phone, auto mono, smart shuffle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybackLines(ui: Ui) {
    val ctx = Music.ctx
    val P = org.omarchy.music.Prefs
    Music.resumed
    // (straight in Playback, above its drop-downs, since 7.0: it is about playing, not the lock screen)
    // Keep playing: no other app taking the sound pauses the music (Android's way paused it, even for an app that then
    // played nothing, a car connecting nearby, say); a call is the only pause
    val keepOn = P.on(P.KEEP_PLAYING, true)
    if (onPhone) Line("Keep playing", "", keepOn) {
        Switch(keepOn, { P.set(P.KEEP_PLAYING, it) }, colors = swColors())
    }
    PauseOnLines()
    if (onPhone) SubGroup("Lock screen and notification", ui) {
    val lock = P.on(P.LOCK_SCREEN)
    val allowed = org.omarchy.music.LockScreen.allowed(ctx)
    if (onPhone) Line("Lock screen player", when {
        lock && !allowed -> "Before this can work, Android needs you to allow the app full-screen notifications: tap Allow"
        else -> ""
    }, lock && allowed) {
        if (lock && !allowed) { Pill("Allow", quiet = true) { org.omarchy.music.LockScreen.askAllowed(ctx) }; Spacer(Modifier.width(6.dp)) }
        Switch(lock, { P.set(P.LOCK_SCREEN, it); if (it && !allowed) org.omarchy.music.LockScreen.askAllowed(ctx) }, colors = swColors())
    }
    val shuffleBtn = P.on(P.NOTIF_SHUFFLE, true)
    if (onPhone) Line("Shuffle button in the notification", if (shuffleBtn) ""
        else Music.downloadNowNote().let { if (it.isEmpty()) "Now: Download is showing" else "Now: Shuffle is showing, because $it" }, shuffleBtn) {
        Switch(shuffleBtn, { P.set(P.NOTIF_SHUFFLE, it); Music.musicVersion++ }, colors = swColors())
    }
    }
    SubGroup("Bluetooth and outputs", ui) {
    if (onPhone) AutoMonoLines()
    MonoLine()
    AutoMonoSkipLine(ui)
    IgnoreBtLines(ui)
    NewestBtLine()
    if (onPhone) CarFirstLine()
    if (onPhone) CarMarkLine()
    // (8.4.24, the owner's) Android Auto only lists the app with its Unknown sources setting on: the steps, in the ⓘ
    if (onPhone) Line("Android Auto setup", "", false) {}
    }
    // (8.4.13, the owner's) Between songs: Normal, Gapless or Crossfade (crossfade was in the Equalizer, hard to find),
    // with crossfade's length, Smart transitions and Transition pairs beside it
    SubGroup("Between songs", ui) {
    var way by remember { mutableStateOf(org.omarchy.music.BetweenSongs.mode(P.on(P.CROSSFADE), P.on(P.GAPLESS))) }
    Line("Between songs", when {
        way != org.omarchy.music.BetweenSongs.NORMAL && Music.bitPerfect -> "Not while bit-perfect is on: the music goes out untouched"
        else -> ""
    }, way != org.omarchy.music.BetweenSongs.NORMAL) {
        ChoicePill(org.omarchy.music.BetweenSongs.MODES, way) {
            way = it
            val (cross, gapless) = org.omarchy.music.BetweenSongs.switches(it)
            Music.setOpt(P.CROSSFADE, cross); Music.setOpt(P.GAPLESS, gapless)
        }
    }
    if (org.omarchy.music.BetweenSongs.fades(way)) {
        var secs by remember { mutableStateOf(P.num(P.CROSSFADE_SECS, 6f)) }
        Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Crossfade length", style = T.sub, modifier = Modifier.width(110.dp))
            Slider(secs, { secs = it.roundToInt().toFloat(); P.setNum(P.CROSSFADE_SECS, secs) }, valueRange = 1f..12f, steps = 10,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("${secs.roundToInt()} s", style = T.time, modifier = Modifier.width(44.dp))
        }
    }
    // Transition pairs: a song that is always followed by another
    run {
        val n = org.omarchy.music.TransitionPairs.all().size
        Line("Transition pairs", org.omarchy.music.TransitionPairRules.count(n), n > 0) { Pill(if (n > 0) "Edit…" else "Add…", quiet = n > 0) { ui.transitionPairs = true } }
    }
    Line("Smart transitions", "", P.on(P.SMART_TRANSITIONS)) {
        Switch(P.on(P.SMART_TRANSITIONS), { Music.setOpt(P.SMART_TRANSITIONS, it) }, colors = swColors())
    }
    }
    SubGroup("Queue and shuffle", ui) {
    Line("Multiple queues", "", Music.multiQueue) { Switch(Music.multiQueue, { Music.setMultiQueue(it) }, colors = swColors()) }
    // How Shuffle picks: three ways (until 4.0.17 a Smart shuffle switch: on is Smart, off is Random)
    var shuffleWay by remember { mutableStateOf(org.omarchy.music.Neglected.mode()) }
    Line("Shuffle", "",
        shuffleWay != org.omarchy.music.RestedRules.RANDOM) {
        ChoicePill(org.omarchy.music.RestedRules.MODES, shuffleWay) { shuffleWay = it; org.omarchy.music.Neglected.setMode(it) }
    }
    Line("Move, don't duplicate", "", P.on(P.QUEUE_MOVE)) {
        Switch(P.on(P.QUEUE_MOVE), { P.set(P.QUEUE_MOVE, it) }, colors = swColors())
    }
    // Swipe a song (the phone): what a swipe to each side of a song's row does
    if (onPhone) {
        val right = SwipeActions.right(); val left = SwipeActions.left()
        Line("Swipe a song", "",
            right.isNotEmpty() || left.isNotEmpty()) {}
        listOf("Swipe right" to SwipeActions.RIGHT, "Swipe left" to SwipeActions.LEFT).forEach { (name, side) ->
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = T.body, modifier = Modifier.weight(1f))
                ChoicePill(SwipeActions.CHOICES, if (side == SwipeActions.RIGHT) right else left) { SwipeActions.set(side, it) }
            }
        }
    }
    var streamAhead by remember { mutableStateOf(org.omarchy.music.Prefs.on(org.omarchy.music.PlaybackCore.STREAM_AHEAD, true)) }
    Line("Fetch the next song ahead", "", streamAhead) {
        Switch(streamAhead, { streamAhead = it; org.omarchy.music.Prefs.set(org.omarchy.music.PlaybackCore.STREAM_AHEAD, it) }, colors = swColors())
    }
    Line("Continue where you left off", "", P.on(P.CONTINUE)) {
        Switch(P.on(P.CONTINUE), { P.set(P.CONTINUE, it) }, colors = swColors())
    }
    }
    SubGroup("Timers and automatic", ui) {
    // Wake-up timer: at a time you set, a playlist starts playing (while the app is running)
    val W = org.omarchy.music.WakeUp; val PR = org.omarchy.music.Prefs
    var wakeOn by remember { mutableStateOf(PR.on(W.ON)) }
    var wakeTime by remember { mutableStateOf(PR.text(W.TIME)) }
    var wakeWhat by remember { mutableStateOf(PR.text(W.WHAT)) }
    val wakeAt = org.omarchy.music.WakeUpRules.minutes(wakeTime)
    Line("Wake-up timer", "", wakeOn,
        note = if (!wakeOn) "" else if (wakeAt == null) "Type a time like 7:30" else "Every day at ${org.omarchy.music.WakeUpRules.shown(wakeAt)}") {
        Switch(wakeOn, { wakeOn = it; PR.set(W.ON, it) }, colors = swColors())
    }
    if (wakeOn) Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(110.dp)) { Field(wakeTime, "7:30") { wakeTime = it.take(5); PR.setText(W.TIME, wakeTime) } }
        ChoicePill(listOf("" to "Your songs, shuffled") + Music.lists.all().filter { it.smart == null }.map { it.id to it.name }, wakeWhat) { wakeWhat = it; PR.setText(W.WHAT, it) }
    }
    // ((9.0, the owner's) "New releases by themselves" is gone: New releases only looks when you press Refresh…)
    }
}


/** Settings › Personalization (also the Now playing look pane): Look, Theme, the Now playing look's fallback, and Now
 *  playing's background and visualizer. */
@Composable
fun PersonalizationLines(ui: Ui) {
    // A preset put on: every line below starts again from the new choices
    androidx.compose.runtime.key(MyPresets.applied) { PersonalizationBody(ui) }
}

/** 8.3: above Personalization's drop-downs, while a preset, a scene or an energy scene is the one on screen (picked,
 *  from the shuffle, or come with the album's cover): a button straight to its editor. Nothing with none on. */
@Composable
private fun CustomizeCurrentLine(ui: Ui) {
    val R = org.omarchy.music.SceneBookRules
    val scene = CoverScene.now
    var label = ""; var open: (() -> Unit)? = null
    if (scene != null && Music.look == Looks.NOW_PLAYING) {
        val mine = SceneBook.mine()
        val m = mine.firstOrNull { it.scene == scene } ?: R.editOf(scene.name, mine)
        if (m != null) { label = org.omarchy.music.CustomizeRules.label(scene.name, scene = true, energy = R.isEnergy(m.slot)); open = { SceneBook.editing = m } }
    } else if (scene == null && !CoverScene.on() && !CoverScene.glassOn()) {
        val p = MyPresets.current()
        if (p != null) {
            label = org.omarchy.music.CustomizeRules.label(p.name, scene = false, energy = false)
            open = if (p.mine) ({ MyPresets.editing = p.key; Music.toast("Change anything on the tab, then Save changes") })
                else if (MyPresets.raw(p.key) != null) ({ ui.presetEdit = listOf(p.key) }) else null
        }
    }
    val go = open ?: return
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, bottom = 6.dp)) { Pill(label) { go() } }
}

@Composable
private fun PersonalizationBody(ui: Ui) {
            CustomizeCurrentLine(ui)
            SubGroup("Simplistic mode", ui) { SimplisticLines() }
            SubGroup("Presets, look, theme, layout and effects", ui) {
            TransferLine(ui)
            // Every theme and look of the app's screens in one place (the Visualizer's own looks stay on the Visualizer).
            PresetLines(ui)
            Line("Look", "",
                false, note = (if (Simplistic.on) "Simplistic mode is on, so the look picked here is kept and shows once that is turned off.\n\n" else "") + Looks.describe(Music.look) + if (CoverScene.on()) "\n\nScenes from the cover is on (Scenes, below). Picking another look turns it off." else "") {
                // Right-click (or hold) one: ★ Favourite (to the top), or Delete one you made
                ChoicePill(Favs.sorted(Favs.LOOKS, Looks.ALL), Music.look, group = { MenuGroups.look(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, swatch = { k -> SeenLooks.swatch(k).let { it.first to SolidColor(it.second) } },
                    describe = { lookDesc(it) }, preview = { LookPages(it) }, kind = Favs.LOOKS, menu = { k, l -> Favs.menu(Favs.LOOKS, k, l) }) { pickLook(ui, it) }
            }
            // (the Simple look's window: what you answered as you picked it, to change here)
            if (Simplistic.look && !Simplistic.on) SeeThroughLines(mode = false)
            // The app's style, apart from its colours: kept with the other settings (so backups and Sync carry it too).
            val theme = org.omarchy.music.Prefs.text(Themes.PREF, Themes.STANDARD).takeIf { Themes.known(it) } ?: Themes.STANDARD
            Line("Theme", "",
                false, note = Themes.of(theme)?.desc.orEmpty()) {
                ChoicePill(Favs.sorted(Favs.THEMES, Themes.menu()), theme, group = { MenuGroups.theme(it) }, always = listOf(MenuGroups.YOURS), twice = true, describe = { Themes.of(it)?.desc.orEmpty() }, preview = { ThemePages(it) },
                    kind = Favs.THEMES, menu = { k, l -> Favs.menu(Favs.THEMES, k, l) }) {
                    org.omarchy.music.Prefs.setText(Themes.PREF, it) }
            }
            // Where things are on the screen, apart from colours and drawing: any layout goes with any look and theme
            val lay = UiLayouts.current
            Line("Layout", "", false, note = lay.explain()) {
                fun of(k: String) = UiLayouts.all().firstOrNull { it.key == k }
                ChoicePill(Favs.sorted(Favs.LAYOUTS, UiLayouts.MENU), lay.key, group = { MenuGroups.layout(it) }, always = listOf(MenuGroups.YOURS), twice = true, describe = { of(it)?.explain().orEmpty() },
                    preview = { k -> of(k)?.let { LayoutPages(it) } }, thumb = { k -> of(k)?.let { LayoutThumb(it) } },
                    later = true, kind = Favs.LAYOUTS, menu = { k, l -> Favs.menu(Favs.LAYOUTS, k, l) }) { UiLayouts.choose(it) }
            }
            // (29 Dec 2026, the owner's: effects go with any look, so they are here and not with the scenes)
            EffectsLines()
            // (30 Dec 2026, the owner's: these are saved with a preset, so they are here; how cards and clips are made stays below)
            ShareStyleLines()
            }
            // (30 Dec 2026, the owner's: from General, and part of a preset)
            SubGroup("Size", ui) { SizeLines() }
            // (8.2) Presets by time of day and the shuffle, moved here, with your playlists of presets and scenes
            SubGroup("Shuffle and custom playlists", ui) { ShufflePlaylistLines(ui) }
            SubGroup("Scenes", ui) { ScenesLines() }
            ColoursLines(ui)
            SubGroup("Now playing's visualizer", ui) { NowPlayingLookLines() }
            SubGroup("Lyrics cards and clips settings", ui) { CardLines() }
            SubGroup("Widgets", ui) { WidgetLines() }
            SubGroup("Menus", ui) { SongMenuLine(); MenuEntriesLines() }
            SubGroup("Creation tools and sharing", ui) { MakerLines(ui) }
}

/** Settings › Personalization › Menus: the song options menu made shorter. */
@Composable
private fun SongMenuLine() {
    // Song options menu: the options you never use left out of it
    run {
        val left = org.omarchy.music.SongMenu.hidden()
        Line("Song options menu", "",
            left.isNotEmpty(), note = org.omarchy.music.MenuOptionsRules.note(left, org.omarchy.music.MenuOptionsRules.order(org.omarchy.music.Prefs.text(org.omarchy.music.MenuOptionsRules.ORDER)))) {
            Pill("Choose…") { Ui.current?.menuEdit = true }
        }
    }
}

/** Personalization transfer: all of Personalization copied from the phone or the PC to the other, with nothing else
 *  synced (PersonalSend). You pick which one is the main one: the other's is replaced by its, and can be undone there. */
@Composable
private fun TransferLine(ui: Ui) {
    val send = org.omarchy.music.PersonalSend
    Line("Personalization transfer", "", true, note = send.busy ?: "") {
        if (send.busy != null && !onPhone) Pill("Cancel", quiet = true) { send.cancel() }
        else Pill("Transfer…") {
            fun go(main: String) { ui.confirm = org.omarchy.music.PersonalSendRules.confirm(main) to { send.start(main) } }
            ui.choices = "Which one is the main one (the one to copy from)?" to listOf("The phone" to { go("phone") }, "The PC" to { go("pc") })
        }
    }
    if (send.canUndo) Row(Modifier.padding(start = 8.dp, bottom = 6.dp)) { Pill("Undo the last transfer", quiet = true) {
        ui.confirm = "Put this $DEVICE's Personalization back as it was before the last transfer? What you changed in it since then goes." to { send.undo() } } }
}

/** Settings › Personalization › Scenes. */
@Composable
private fun ScenesLines() {
    // Scenes from the cover: with the Now playing look, each song's cover picks the effects and the two visualizers too
    // (8.2.1) while Personalization shuffle runs, this stays as you set it and does nothing: it is back when the shuffle is off
    MyPresets.applied
    val shuffling = MyPresets.shuffleOn()
    val scenes = if (shuffling) MyPresets.scenesWanted() else CoverScene.on()
    val sc = CoverScene.now
    Line("Scenes from the cover", "",
        scenes, note = if (shuffling) (if (scenes) "On, but waiting: Personalization shuffle is on and decides what is shown. This comes back when the shuffle is turned off." else "Personalization shuffle is on and decides what is shown.")
            else if (!scenes) "" else if (sc == null) "Play a song with a cover to see one" else "Now: ${sc.name}") {
        Switch(scenes, { if (!MyPresets.wantScenes(it)) CoverScene.set(it); MyPresets.applied++ }, colors = swColors())
    }
    // 8.0, the scene type: scenes by the cover's colour, or by how lively the song is (energy scenes)
    val energy = CoverScene.energyOn()
    Line("Change scene type", "", false, note = if (energy) "Energy scenes: picked by how lively the song is (now: energy ${CoverScene.stepNow()}), drawn in the cover's colours" else "Colour scenes: picked by the cover's colour") {
        ChoicePill(org.omarchy.music.EnergySceneRules.TYPES, if (energy) org.omarchy.music.EnergySceneRules.ENERGY else org.omarchy.music.EnergySceneRules.COLOUR) { CoverScene.setType(it) }
    }
    // Sub-colours: the scene's backdrop through the cover's sub-colours, or its main colour alone
    val subs = CoverScene.subsOn()
    Line("Sub-colours in scenes", "",
        subs, note = if (!subs) "Main colour only" else "") {
        Switch(subs, { CoverScene.setSubs(it) }, colors = swColors())
    }
    // Preview: every scene to look at, and what may come up (⋯ on one: out of the rotation, edit, favourite). Custom: one of your own
    if (!leftOutHere("Scenes from the cover")) {
        val rows = SceneBook.rows()
        val section = remember(rows) { rows.associate { it.key to it.section } }
        val colour = remember(rows) { rows.associate { it.key to it.colour } }
        val nowKey = sc?.let { s -> rows.firstOrNull { r -> !r.key.startsWith("fav:") && org.omarchy.music.SceneBookRules.sceneOf(r.key, SceneBook.mine())?.first == s }?.key }.orEmpty()
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ChoicePill(rows.map { it.key to it.label }, nowKey, title = "Preview", group = { section[it] ?: org.omarchy.music.SceneBookRules.DEFAULT }, subgroup = { colour[it].orEmpty() },
                describe = { SceneBook.describe(it) }, preview = { ScenePreviewOf(it) }, menu = { k, _ -> SceneBook.menu(k) }, editor = { k, done -> SceneEditInline(k, done) }, starGroup = false,
                // (8.2) Not favourites after Favourites (the ones out of the rotation aren't in it), and Custom scenes and Copied from other sources always there
                favSection = org.omarchy.music.SceneBookRules.FAVS, notFavSkip = setOf(org.omarchy.music.SceneBookRules.FAVS, org.omarchy.music.SceneBookRules.OFF),
                always = listOf(org.omarchy.music.SceneBookRules.CUSTOM, org.omarchy.music.SceneBookRules.COPIED),
                several = listOf<Pair<String, (List<String>) -> Unit>>("★ Favourite" to { SceneBook.favMany(it, true) }, "☆ Unfavourite" to { SceneBook.favMany(it, false) },
                    "Take out of the rotation" to { SceneBook.outMany(it, true) }, "Put back in the rotation" to { SceneBook.outMany(it, false) },
                    "Add to a playlist…" to { keys: List<String> -> LookLists.ask(keys.map { org.omarchy.music.LookListRules.scene(it) }.distinct()) })) { k ->
                // (a tap shows its picture; with Scenes from the cover on and a song playing, it is put on the whole app too, until the next album)
                // (8.2.1: a ready-made one you edited: your edited one is what goes on; its row's picture still shows the original)
                org.omarchy.music.SceneBookRules.sceneUsed(k, SceneBook.mine())?.first?.let { CoverScene.tryOn(it) }
            }
            ChoicePill(SceneBook.slotOptions(energy), "", title = "Custom", swatch = { SceneBook.colourSwatch(it) }) { k ->
                k.toIntOrNull()?.let { SceneBook.choosing = it }   // (then: which of that colour's scenes to start from)
            }
        }
    }
}

/** Settings › Personalization › Presets, look, theme, layout and effects: the looks' own effects, or any of them with any look or theme. */
@Composable
private fun EffectsLines() {
    var own by remember { mutableStateOf(LookFx.ownOn()) }
    var picked by remember { mutableStateOf(LookFx.picked()) }
    Line("Look's own effects", "", own) {
        Switch(own, { CoverScene.letGo(); own = it; LookFx.setOwn(it) }, colors = swColors())
    }
    if (!own) Line("Effects", if (picked.isEmpty()) "None picked" else "${picked.size} picked", false) {
        ChoicePill(Favs.sorted(Favs.EFFECTS, LookFx.MENU), "", group = { MenuGroups.effect(it) }, describe = { LookFx.describe(it) }, preview = { FxPages(it, with = picked) }, chosen = LookFx.keys(picked),
            kind = Favs.EFFECTS, menu = { k, l -> Favs.menu(Favs.EFFECTS, k, l) }) {
            CoverScene.letGo(); LookFx.toggle(it); picked = LookFx.picked(); fxTick++
        }
    }
}

/** Bumped when the effects picked change, for Colours to list them again. */
private var fxTick by mutableStateOf(0)

/** Settings › Personalization › Colours: Vibrancy, and every colour you can change, in one place, without making anything again: each
 *  visualizer in use (Now playing's, its bottom one with Dual, the Visualizer tab's), every visualizer at once, and each
 *  effect you have on. A visualizer's colour here goes over the one it was made with, which stays its default (As it
 *  comes puts that back). */
@Composable
private fun ColoursLines(ui: Ui) = SubGroup("Colours", ui) {
    fxTick; MyPresets.applied
    InfoRow("How these colours work", listOf(
        if (CoverScene.now != null) "Scenes from the cover is on: the effects and visualizers take the cover's colour. Setting a colour here turns it off." else "",
        "Each visualizer in use has its own colour here, and Every visualizer sets them all at once. A visualizer's colour here goes over the one it was made with; As it comes puts that back.",
        if (LookFx.ownOn()) "Effects: each look's own effects keep the look's colours. Switch Look's own effects off (in Presets, look, theme, layout and effects) to pick effects of your own and colour each one here."
        else "Effects: the effects you have on each get their own colour here. Default is the colour an effect comes in (white for many, black for the vignette). Look's colour is the one the visualizers use; with the Simple look and Now playing it is the album cover's, and changes with each song. With none on, pick some under Effects (in Presets, look, theme, layout and effects) first.").filter { it.isNotEmpty() }.joinToString("\n\n"))
    // Vibrancy: the app's own colours stronger, from as they are to as strong as they go
    run {
        val pct = org.omarchy.music.VibrancyRules.percent(Vibrancy.amount)
        Line("Vibrancy", "", pct != 0) {}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(pct.toFloat(), { Vibrancy.set(Math.round(it / 5f) * 5f / 100f) }, valueRange = 0f..100f, steps = 19,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("$pct%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            if (pct != 0) Pill("0%", quiet = true) { Vibrancy.set(0f) }
        }
    }
    var all by remember { mutableStateOf(org.omarchy.music.Prefs.text(Vis.COLOR)) }
    val accent = C.accent
    Line("Every visualizer", "", false) {
        // Each colour shown first on the visualizer in use (tap once to see it, again to pick it), as the other menus
        val shown = Vis.onNow().middle.takeIf { it != "slim" && it != "off" } ?: Vis.style()
        ChoicePill(Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), all.ifEmpty { Vis.color() }, group = { MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { visSwatch(it, accent) },
            preview = { if (Around.isAround(shown)) AroundPreview(shown, it) else VisColourPages(shown, it) },
            kind = Favs.VIS_COLOURS, menu = { k, l -> Favs.menu(Favs.VIS_COLOURS, k, l) }) { CoverScene.letGo(); org.omarchy.music.Prefs.setText(Vis.COLOR, it); all = it }
    }
    // Each visualizer in use, once (one may be in two places)
    fun name(k: String) = NP_VIS_STYLES.firstOrNull { it.first == k }?.second ?: k
    val rows = LinkedHashMap<String, Pair<String, String>>()   // its key -> (where it is, the colour it was made with)
    val now = Vis.nowStyle()
    if (now != "slim" && now != "off" && !(Around.on() && now in Vis.CENTRED && !Vis.dual(now))) {
        val mine = MyVis.style(now)
        if (Vis.dual(now)) {
            rows[now] = "Now playing's middle visualizer: ${name(now)}" to mine?.color.orEmpty()
            rows["$now#bottom"] = "Now playing's bottom visualizer: ${name(now)}" to (mine?.color2?.ifEmpty { mine.color }).orEmpty()
        } else rows[now] = "Now playing's visualizer: ${name(now)}" to mine?.color.orEmpty()
    }
    if (Vis.nowDual() && !Vis.dual(now)) Vis.nowBottom().takeIf { it != "slim" && it != "off" && it !in rows }?.let { b ->
        rows[b] = "Now playing's bottom visualizer: ${name(b)}" to MyVis.style(b)?.color.orEmpty() }
    Vis.style().takeIf { it !in rows }?.let { v -> rows[v] = "The Visualizer tab: ${name(v)}" to MyVis.style(v)?.color.orEmpty() }
    Around.style().takeIf { it.isNotEmpty() }?.let { a -> rows[a] = "Around the cover: ${Around.name(a)}" to "" }
    for ((key, r) in rows) androidx.compose.runtime.key(key) { VisColourLine(r.first, key, r.second) }
    // The effects you have on, each its own colour
    val picked = LookFx.picked()
    if (LookFx.ownOn()) Unit
    else if (LookFx.keys(picked).any { it != "stars" }) FxColors(picked) { p ->
        CoverScene.letGo(); org.omarchy.music.Prefs.setText(LookFx.PICK, p.joinToString(";")); fxTick++; org.omarchy.music.Music.applyLook()
    }
}

/** One visualizer's colour in Colours: As it comes (the colour it was made with, else every visualizer's), or any colour. */
@Composable
private fun VisColourLine(title: String, key: String, made: String) {
    var set by remember(key) { mutableStateOf(Vis.colorSet(key)) }
    val accent = C.accent
    val comes = "As it comes (" + (VIS_COLORS.firstOrNull { it.first == made }?.second ?: "every visualizer's colour") + ")"
    Line(title, "", false, infoKey = "A visualizer's own colour") {
        // Each colour shown first on this visualizer (tap once to see it, again to pick it); As it comes in its own colour
        val style = key.substringBefore('#')
        ChoicePill(listOf("" to comes) + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), set, group = { if (it.isEmpty()) "Basics" else MenuGroups.visColour(it) }, subgroup = { MenuGroups.visColourFold(it) }, swatch = { k -> if (k.isEmpty()) null else visSwatch(k, accent) },
            preview = { k -> val c = k.ifEmpty { made.ifEmpty { Vis.color() } }
                if (Around.isAround(style)) AroundPreview(style, c) else VisColourPages(style, c) }, kind = Favs.VIS_COLOURS) {
            CoverScene.letGo(); Vis.setColorFor(key, it); set = it }
    }
}

/** (9.1.12, the owner's: "it will ask you if you want it to be the see-through window or if you want it to be solid, for PC
 *  specifically") A look picked in the menu: the Simplistic one asks which window first, where it can be see-through
 *  (Windows and macOS). Cancel leaves the look you had. */
internal fun pickLook(ui: Ui, k: String) {
    if (k != Looks.SIMPLISTIC || !Simplistic.canSeeThrough) { Music.chooseLook(k); return }
    ui.choices = "Simple: which window?" to listOf(
        "See-through window (your desktop shows faintly behind the app)" to { Simplistic.choose(see = true) },
        "Solid window (only the blurred cover behind the app)" to { Simplistic.choose(see = false) })
}

/** A look's description for its menu (the Now playing look's own, and yours). */
private fun lookDesc(k: String): String = Looks.describe(k).ifEmpty {
    if (k == Looks.NOW_PLAYING) "Every screen takes the colours of the cover of the song that's playing" else "" }

/** Settings › Look for Now playing: its background, and the visualizer behind it. */
/** Settings › Personalization › Size: how big things are on this device (each keeps its own; a preset of yours holds them
 *  for the phone and for the PC apart). */
@Composable
private fun SizeLines() {
    MyPresets.applied
    // Size of everything: text and all the rest bigger or smaller together
    val sizeKept = org.omarchy.music.UiSizeRules.percent(org.omarchy.music.Prefs.text(org.omarchy.music.UiSizeRules.PREF)).toString()
    Line("Size of everything", "", sizeKept != "100") {
        ChoicePill(org.omarchy.music.UiSizeRules.OPTIONS, sizeKept) { org.omarchy.music.Prefs.setText(org.omarchy.music.UiSizeRules.PREF, it); uiSizeChanged() }
    }
    // Size of Now playing: that screen alone (its cover, words and buttons) smaller or bigger; this $DEVICE's own
    val npKept = org.omarchy.music.NowSizeRules.percent(org.omarchy.music.Prefs.text(org.omarchy.music.NowSizeRules.PREF)).toString()
    // Off once the album cover's or the visualizer's slider (below) is moved: they size those parts themselves
    val npOn = org.omarchy.music.NowSizeRules.overallOn((npVisSize() * 100).roundToInt(), (npCoverSize() * 100).roundToInt())
    Line("Size of Now playing", if (npOn) ""
        else "Off: the album cover's or the visualizer's size is set below instead (kept at $npKept%)", npOn && npKept != "100") {
        if (npOn) ChoicePill(org.omarchy.music.NowSizeRules.OPTIONS, npKept) { org.omarchy.music.Prefs.setText(org.omarchy.music.NowSizeRules.PREF, it) }
        else Text("Off", style = T.sub.copy(color = C.muted))
    }
    NowPartSizes()
}

/** Settings › Personalization › Size, under Size of Now playing: two sliders, Now playing's visualizer size and the album cover's size,
 *  each on its own (on top of Size of Now playing); this device's own, like the other sizes. */
@Composable
private fun NowPartSizes() {
    val R = org.omarchy.music.NowSizeRules
    val P = org.omarchy.music.Prefs
    val vis = R.visPercent(P.num(R.VIS_PREF, 100f))
    val cover = R.coverPercent(P.num(R.COVER_PREF, 100f))
    @Composable
    fun slider(value: Int, min: Int, max: Int, pref: String) = Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Slider(value.toFloat(), { P.setNum(pref, (Math.round(it / R.STEP) * R.STEP).toFloat()) }, valueRange = min.toFloat()..max.toFloat(),
            steps = (max - min) / R.STEP - 1,
            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
            modifier = Modifier.weight(1f))
        Text("$value%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
        if (value != 100) Pill("100%", quiet = true) { P.setNum(pref, 100f) }
    }
    Line("Now playing visualizer size", "", vis != 100) {}
    slider(vis, R.VIS_MIN, R.VIS_MAX, R.VIS_PREF)
    Line("Album cover size", "", cover != 100) {}
    slider(cover, R.COVER_MIN, R.COVER_MAX, R.COVER_PREF)
}

/** Settings › Personalization › Widgets: the Visualizer widget's visualizer and colour, and every widget in the app's
 *  look (the phone's home screen widgets and the PC's desktop ones alike). See [WidgetLook]. */
@Composable
private fun WidgetLines() {
    var vis by remember { mutableStateOf(org.omarchy.music.Prefs.text(WidgetLook.VIS)) }
    var colour by remember { mutableStateOf(org.omarchy.music.Prefs.text(WidgetLook.VIS_COLOR)) }
    var look by remember { mutableStateOf(WidgetLook.copyLook()) }
    // (what it does is behind its ⓘ; the row says which look is being copied)
    Line("Widgets in the app's look", "", look, note = if (look) WidgetLook.copying() else "") {
        Switch(look, { look = it; org.omarchy.music.Prefs.set(WidgetLook.LOOK, it) }, colors = swColors())
    }
    if (onPhone) return   // (the Visualizer widget is the PC's: the phone has none)
    Line("Visualizer widget", "", false) {
        val group: (String) -> String = { k -> if (k == org.omarchy.music.WidgetVisRules.TAB) "Basics" else MenuGroups.vis(k) }
        ChoicePill(WidgetLook.VIS_CHOICES.take(2) + Favs.sorted(Favs.VIS, WidgetLook.VIS_CHOICES.drop(2)), vis, group = group, preview = { k -> if (k.isNotEmpty() && k != org.omarchy.music.WidgetVisRules.TAB) VisPages(k) }, favKind = Favs.VIS) {
            vis = it; org.omarchy.music.Prefs.setText(WidgetLook.VIS, it)
        }
    }
    Line("Visualizer widget's colour", "", false) {
        val accent = C.accent
        ChoicePill(WidgetLook.COLOR_CHOICES.take(1) + Favs.sorted(Favs.VIS_COLOURS, WidgetLook.COLOR_CHOICES.drop(1)), colour, group = { k -> if (k.isEmpty()) "Basics" else MenuGroups.visColour(k) }, subgroup = { MenuGroups.visColourFold(it) },
            swatch = { k -> if (k.isEmpty()) null else visSwatch(k, accent) },
            preview = { k -> if (k.isNotEmpty()) VisColourPages(vis.takeIf { it.isNotEmpty() && it != org.omarchy.music.WidgetVisRules.TAB } ?: WidgetLook.pick().main, k) }, favKind = Favs.VIS_COLOURS) {
            colour = it; org.omarchy.music.Prefs.setText(WidgetLook.VIS_COLOR, it)
        }
    }
}

/** One of Now playing's visualizers picked: Scenes from the cover, which brings its own, is turned off first (then the
 *  whole page is drawn anew, as the other rows here showed the scene's). [style]: the one picked (null: Dual's switch). */
private fun pickNowVis(style: String?, put: () -> Unit) {
    val let = if (style != null) CoverScene.letGoFor(style) else CoverScene.letGoFor("ring") || CoverScene.letGoFor("slim")
    put(); if (let) MyPresets.applied++
}

@Composable
private fun NowPlayingLookLines() {
    // Dual: a style in the middle and one along the bottom at once. With it on,
    // its two pickers take the place of Now playing visualizer's one
    var dual by remember { mutableStateOf(Vis.nowDual()) }
    var around by remember { mutableStateOf(Around.style()) }
    // Around the cover: thirty visualizers made to go round the cover, never over it; on, no middle one is drawn
    // (With Dual on, In the middle offers these too, so the switch is only here without it)
    if (!dual) Line("Around the cover", "", around.isNotEmpty()) {
        Switch(around.isNotEmpty(), { on -> val k = if (on) AROUND_STYLES.first().first else ""; pickNowVis("ring") { Around.set(k); around = k } }, colors = swColors())
    }
    if (!dual && around.isNotEmpty()) Line("Round the cover", "", false) {
        AroundPicker(around) { pickNowVis("ring") { around = it } }
    }
    if (!dual) Line("Now playing visualizer", "", false) {
        var now by remember { mutableStateOf(Vis.nowStyle()) }
        ChoicePill(Favs.sorted(Favs.VIS, NP_VIS_STYLES), now, group = { MenuGroups.vis(it) }, preview = { VisPages(it) },
            kind = Favs.VIS) { pickNowVis(it) { org.omarchy.music.Prefs.setText(Vis.NOW, it); now = it } }
    }
    Line("Dual visualizer", if (around.isNotEmpty()) "With Around the cover on, only the bottom one is drawn" else "", dual) {
        Switch(dual, { pickNowVis(null) { dual = it; Vis.setNowDual(it) } }, colors = swColors())
    }
    // Dual's middle: one over the cover, or one that goes round it and never over it (Around the cover's, yours too)
    if (dual) Line("In the middle", "", false) {
        var mid by remember { mutableStateOf(around.ifEmpty { Vis.nowStyle() }) }
        ChoicePill(Favs.sorted(Favs.VIS, Vis.MIDDLE_STYLES + AROUND_ALL), mid, group = { if (Around.isAround(it)) "Around the cover" else MenuGroups.vis(it) },
            preview = { k -> if (Around.isAround(k)) AroundPreview(k) else VisPages(k) },
            favKind = Favs.VIS) { k ->
            pickNowVis("ring") {
                if (Around.isAround(k)) { Around.set(k); around = k }
                else { org.omarchy.music.Prefs.setText(Vis.NOW, k); Around.set(""); around = "" }
                mid = k
            }
        }
    }
    if (dual) Line("Along the bottom", "", false) {
        var bottom by remember { mutableStateOf(Vis.nowBottom()) }
        ChoicePill(Favs.sorted(Favs.VIS, Vis.BOTTOM_STYLES), bottom, group = { MenuGroups.vis(it) }, preview = { NowVisPreview(it) }, favKind = Favs.VIS) { pickNowVis("slim") { org.omarchy.music.Prefs.setText(Vis.NOW_BOTTOM, it); bottom = it } }
    }
    // How strongly it shows (was on Now playing's visualizer button, which opens the Visualizer tab now): 10% … 100%
    run {
        val pct = Math.round(Vis.nowStrength() * 100)
        Line("Visualizer strength", "", pct != 50) {}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(pct.toFloat(), { org.omarchy.music.Prefs.setNum(Vis.NOW_STRENGTH, Math.round(it / 5f) * 5f / 100f) }, valueRange = 10f..100f, steps = 17,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("$pct%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            if (pct != 50) Pill("50%", quiet = true) { org.omarchy.music.Prefs.setNum(Vis.NOW_STRENGTH, 0.5f) }
        }
    }
    // (30 Dec 2026, the owner's: with the visualizers they are about)
    PresetVisKeepLines()
}

/** Settings › Personalization › Simplistic mode (9.1): its switch, and on the PC the see-through window. */
@Composable
private fun SimplisticLines() {
    Line("Turn on Simplistic mode", "", Simplistic.on, note = if (Simplistic.on) "On: your look, effects, scenes and visualizers are kept and come back when you turn it off" else "") {
        Switch(Simplistic.on, { Simplistic.set(it) }, colors = swColors())
    }
    SeeThroughLines(mode = true)
}

/** The PC's see-through window (Windows and macOS), for the mode or for the Simple look: its switch, and how much. */
@Composable
private fun SeeThroughLines(mode: Boolean) {
    if (!Simplistic.canSeeThrough) return
    val see = Simplistic.sees(mode)
    Line("See-through window", "", see) { Switch(see, { Simplistic.setSees(mode, it) }, colors = swColors()) }
    if (see) {
        val R = org.omarchy.music.SimplisticRules
        var at by remember { mutableStateOf(Simplistic.seeAmount) }
        Line("How see-through", "", false) {}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(at, { at = Math.round(it / 5f) * 5f; Simplistic.setSeeAmount(at) }, valueRange = R.SEE_LEAST..R.SEE_MOST, steps = 14,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("${at.toInt()}%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            if (at != R.SEE_FIRST) Pill("${R.SEE_FIRST.toInt()}%", quiet = true) { at = R.SEE_FIRST; Simplistic.setSeeAmount(at) }
        }
    }
}

/** Settings › Personalization › Presets, look, theme, layout and effects: the styles of what you share, which a preset keeps. */
@Composable
private fun ShareStyleLines() {
    // Wrapped's look and the lyrics card's style, here too (they stay in Wrapped and the Lyrics card), so a preset keeps them
    Line("Wrapped style", "", false) {
        ChoicePill(Favs.sorted(Favs.WRAPPED, WS.STYLES), Music.wrappedStyle, group = { MenuGroups.wrapped(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, kind = Favs.WRAPPED, menu = { k, l -> Favs.menu(Favs.WRAPPED, k, l) },
            preview = { k -> WrapPages(k) }) { Music.chooseWrappedStyle(it) }
    }
    Line("Lyrics card style", "", false) {
        var card by remember { mutableStateOf(LyricsCards.picked()) }
        ChoicePill(Favs.sorted(Favs.CARDS, LyricsCards.menu()), card, group = { MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS), twice = true, describe = { LyricsCards.describe(it) },
            preview = { k -> PresetCard(k) },
            kind = Favs.CARDS, menu = { k, l -> Favs.menu(Favs.CARDS, k, l) }) { LyricsCards.pick(it); card = it }
    }
    // Song clips (a song's Options › Share a clip with sound; the Lyrics card's With the song's sound)
    val CR = org.omarchy.music.ClipRules; val P = org.omarchy.music.Prefs
    Line("Song clip style", "", false) {
        var clip by remember { mutableStateOf(P.text(CR.STYLE)) }
        ChoicePill(listOf("" to "Same as the lyrics card") + Favs.sorted(Favs.CARDS, LyricsCards.menu()), clip, group = { if (it.isEmpty()) "Basics" else MenuGroups.card(it) }, subgroup = { MenuGroups.cardFold(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS),
            describe = { if (it.isEmpty()) "Whatever style the lyrics card has" else LyricsCards.describe(it) }, twice = true, preview = { k -> PresetCard(k.ifEmpty { LyricsCards.picked() }) }, favKind = Favs.CARDS) { P.setText(CR.STYLE, it); clip = it }
    }
}

/** Settings › Personalization › Lyrics cards and clips settings: how long a clip is, and what cards carry. */
@Composable
private fun CardLines() {
    val CR = org.omarchy.music.ClipRules; val P = org.omarchy.music.Prefs
    Line("Song clip length", "", false) {
        var len by remember { mutableStateOf(SongClips.length()) }
        ChoicePill(CR.LENGTHS.map { it.toString() to CR.lengthName(it) }, len.toString()) { len = it.toInt(); P.setNum(CR.LENGTH, len.toFloat()) }
    }
    var cardSound by remember { mutableStateOf(P.on(CR.CARD_SOUND)) }
    Line("Lyrics cards with sound", "", cardSound) {
        Switch(cardSound, { cardSound = it; P.set(CR.CARD_SOUND, it) }, colors = swColors())
    }
    var cardPlays by remember { mutableStateOf(P.on(CR.CARD_PLAYS, true)) }
    Line("Plays on cards", "", cardPlays) {
        Switch(cardPlays, { cardPlays = it; P.set(CR.CARD_PLAYS, it) }, colors = swColors())
    }
}

/** Mono by hand, as a switch (Now playing's headphones button is the same one): for turning it on or off without Auto mono. */
@Composable
private fun MonoLine() {
    val P = org.omarchy.music.Prefs
    val auto = onPhone && org.omarchy.music.AutoMono.active
    val on = P.on(P.MONO)
    // The phone measures whether the two sides are really being mixed, and says so here (looked at each second)
    val state by produceState(org.omarchy.music.MonoRules.State.OFF, on, auto) {
        while (true) { value = Music.eqProcessor.monoState(on || auto); kotlinx.coroutines.delay(1000) }
    }
    val checked = if (onPhone) org.omarchy.music.MonoRules.said(state, Music.monoWhyNot()) else ""
    Line("Mono", checked + (if (auto) "Auto mono has mono on now, whatever this switch says" else ""), on || auto) {
        Switch(on, { Music.setOpt(P.MONO, it) }, colors = swColors())
    }
}

/** Songs excluded from Auto mono: the few songs that lose something in mono play in stereo, every other song still
 *  mixed. The list goes across with Sync and is in backups; Auto mono itself is the phone's, so that is where it acts. */
@Composable
private fun AutoMonoSkipLine(ui: Ui) {
    val n = org.omarchy.music.AutoMonoSkip.all().size
    Line("Songs excluded from Auto mono", org.omarchy.music.AutoMonoSkipRules.count(n), n > 0) {
        Pill(if (n > 0) "Edit…" else "Add…", quiet = true) { ui.autoMonoSkip = true }
    }
}

/** Auto mono (the phone's: it goes by the Bluetooth earbuds connected to it). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoMonoLines() {
    val P = org.omarchy.music.Prefs
    val auto = P.on(P.AUTO_MONO)
    val picked = P.text(P.AUTO_MONO_DEVICE)
    Line("Auto mono", when {
        !auto -> ""
        picked.isEmpty() -> "Connect your Bluetooth earbuds, then pick them below (none shows while no Bluetooth earbuds are connected)"
        org.omarchy.music.AutoMono.skipping -> "Mono is off for this song: it is excluded from Auto mono"
        org.omarchy.music.AutoMono.active -> "The music is playing on $picked, so mono is on"
        else -> "Mono is off until the music plays on $picked"
    }, auto) {
        Switch(auto, { Music.setOpt(P.AUTO_MONO, it) }, colors = swColors())
    }
    if (auto) {
        val now = remember(auto, org.omarchy.music.AutoMono.active) { org.omarchy.music.AutoMono.connected() }
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (now + listOf(picked)).filter { it.isNotEmpty() }.distinct().forEach { name ->
                Chip(name, name == picked) { P.setText(P.AUTO_MONO_DEVICE, name); org.omarchy.music.AutoMono.check() }
            }
        }
    }
}

/** Pause on these devices (beside Keep playing): tap the ones the music pauses for as the sound moves to them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PauseOnLines() {
    val on = org.omarchy.music.PauseOn
    val picked = on.picked()
    val choices = on.choices()
    Line("Pause on these devices", org.omarchy.music.PauseOnRules.said(choices.filter { it.first in picked }.map { (k, n) ->
        if (k == org.omarchy.music.PauseOnRules.SPEAKER) n.replaceFirstChar { it.lowercase() } else n }), picked.isNotEmpty()) {}
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        choices.forEach { (key, name) -> Chip(name, key in picked) { on.pick(key, key !in picked) } }
    }
}

/** Ignore Bluetooth devices: the switch (also Now playing's Bluetooth-with-an-X button), and the devices seen before to
 *  pick from (tap one to ignore it or not, × to take it off the list). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IgnoreBtLines(ui: Ui) {
    val ign = org.omarchy.music.IgnoreBt
    val on = ign.on
    val picked = ign.ignored()
    val names = (ign.seen() + picked).distinct()
    Line("Ignore Bluetooth devices", when {
        !on -> ""
        picked.isEmpty() -> "Pick the devices to ignore below"
        ign.here.isNotEmpty() && ign.keptOn.isNotEmpty() -> "${ign.here} is connected: the music is kept on ${ign.keptOn}"
        ign.here.isNotEmpty() && ign.why.isNotEmpty() -> "${ign.here} is connected and has the music: ${ign.why}"
        else -> "Ignoring ${picked.joinToString(", ")}"
    }, on && picked.isNotEmpty(), more = listOf(
        if (names.isEmpty()) "No Bluetooth devices seen yet: connect one (your car) once and it shows up under this setting to pick" else "",
        if (onPhone && ign.here.isNotEmpty()) "${ign.here} is connected for music right now. To stop it getting the music at all, turn off its Media audio in Bluetooth settings (the steps are above)." else "",
        if (onPhone && on && nearbyToAllow()) "With your headphones connected, a car can still be put in front of them by the phone and play the music. " +
            "Allow Nearby devices and the app asks Android to play on your headphones again each time (it sees which Bluetooth devices are connected, nothing else, and doesn't look for new ones)." else "")
        .filter { it.isNotEmpty() }.joinToString("\n\n")) {
        Switch(on, { ign.setOn(it) }, colors = swColors())
    }
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        names.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Chip(name, name in picked) { ign.pick(name, name !in picked) }
                Text("×", style = T.sub, modifier = Modifier.clip(R.pill)
                    .clickable { ui.confirm = "Take “$name” off the list of Bluetooth devices?" to { ign.forget(name) } }
                    .padding(horizontal = 6.dp, vertical = 4.dp))
            }
        }
    }
    // Android still connects an ignored device for music and moves the sound to it and back: a stutter each time. Said
    // plainly, with the one way never to have it: switching the device's Media audio off yourself.
    if (onPhone) {
        val device = ign.here.split(", ").firstOrNull { it in picked } ?: picked.firstOrNull() ?: "the device"
        Pill("Open Bluetooth settings", quiet = true) { openSystemSettings("bluetooth") }
        Spacer(Modifier.height(8.dp))
        // Headphones still connected behind the car: the app can have Android play on them again, with Nearby devices allowed
        var asked by remember { mutableStateOf(0) }
        val activity = currentActivity()
        val ask = rememberPermission { ok ->
            asked++
            if (ok) ign.apply() else if (!shouldExplain(activity, Perm.NEARBY)) openSystemSettings("app")
        }
        val askBoth = rememberPermission { ok -> if (ok && !hasPermission(Perm.NEARBY_SCAN)) ask.launch(Perm.NEARBY_SCAN) else { asked++; if (ok) ign.apply() else if (!shouldExplain(activity, Perm.NEARBY)) openSystemSettings("app") } }
        if (on && asked >= 0 && nearbyToAllow()) {
            Pill("Allow Nearby devices") { if (hasPermission(Perm.NEARBY)) ask.launch(Perm.NEARBY_SCAN) else askBoth.launch(Perm.NEARBY) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Is this a car? (the phone, while a Bluetooth output plays): off for every device until you turn it on, and
 *  remembered for each. A car has the car's EQ and counts for Car always wins. */
@Composable
private fun CarMarkLine() {
    val out = Music.outputNow
    if (!out.key.startsWith("bt:")) return
    val name = out.key.removePrefix("bt:")
    var car by remember(name, out.kind) { mutableStateOf(org.omarchy.music.IgnoreBt.isCar(name)) }
    Line("Is “$name” a car?", if (car) "Yes: it uses the car's EQ" else "No: treated as headphones or a speaker", car,
        infoKey = "Is this a car?") {
        Switch(car, { car = it; org.omarchy.music.IgnoreBt.markCar(name, it) }, colors = swColors())
    }
}

/** Car always wins (the phone): a failsafe beside Newest Bluetooth device wins. */
@Composable
private fun CarFirstLine() {
    val ign = org.omarchy.music.IgnoreBt
    val on = ign.carFirst
    val cars = ign.carNames()
    Line("Car always wins", when {
        !on -> ""
        cars.isNotEmpty() -> "${cars.joinToString(", ")} has the music whenever it's connected"
        else -> "Android Auto only so far: for a car's own Bluetooth, turn on Is this a car? below while it plays"
    }, on) {
        Switch(on, { ign.setCarFirst(it) }, colors = swColors())
    }
}

/** Newest Bluetooth device wins: beside Ignore Bluetooth devices, which it works with (an ignored one never wins). */
@Composable
private fun NewestBtLine() {
    val ign = org.omarchy.music.IgnoreBt
    val on = ign.newestOn
    Line("Newest Bluetooth device wins", when {
        !on -> ""
        ign.newestNow.isNotEmpty() -> "${ign.newestNow} connected last, so it has the music" +
            if (ign.newestWhy.isNotEmpty()) " (not ${ign.newestWhy})" else ""
        else -> ""
    }, on) {
        Switch(on, { ign.setNewest(it) }, colors = swColors())
    }
}

/** The Equalizer's crossfeed (off until you turn it on). Crossfade and gapless are in Settings › Playback › Between songs
 *  since 8.4.13 (the owner couldn't find crossfade here); a line says so. */
@Composable
fun TransitionSwitches() {
    val P = org.omarchy.music.Prefs
    @Composable
    fun row(name: String, about: String, key: String) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(name, style = T.body)
                Text(about, style = T.sub)
            }
            Switch(P.on(key), { Music.setOpt(key, it) }, colors = swColors())
        }
    }
    row("Headphone crossfeed", "Feeds a little of each side into the other ear, the way you'd hear speakers across a " +
        "room. It's easier on the ears with old records that put instruments hard left or right. Choose Light, Medium or Strong", P.CROSSFEED)
    if (P.on(P.CROSSFEED)) Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val k = P.num(P.CROSSFEED_K, 0.3f)
        listOf(0.2f to "Light", 0.3f to "Medium", 0.45f to "Strong").forEach { (v, l) ->
            Chip(l, kotlin.math.abs(k - v) < 0.01f) { Music.setSoundNum(P.CROSSFEED_K, v) }
        }
    }
    Text("Crossfade and gapless (what happens between songs) are in Settings › Playback › Between songs.", style = T.sub,
        modifier = Modifier.padding(vertical = 6.dp))
}

/** Bit-perfect to a USB DAC, and ReplayGain. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundQuality(ui: Ui) {
    Line("Reset sound to defaults", "", false) {
        Pill("Reset…", quiet = true) { ui.confirm = org.omarchy.music.SoundReset.ASK to { org.omarchy.music.SoundReset.now() } }
    }
    val P = org.omarchy.music.Prefs
    SubGroup("Bit-perfect and your DAC", ui) {
    Line("Bit-perfect", Music.dacNote, Music.bitPerfect) {
        Switch(Music.bitPerfect, { Music.chooseBitPerfect(it) }, colors = swColors())
    }
    Line("Bit-perfect by itself", "", P.on(P.BP_AUTO)) {
        Switch(P.on(P.BP_AUTO), { v ->
            P.set(P.BP_AUTO, v)
            if (v) org.omarchy.music.BitPerfectAutoRules.onSwitchedOn(Music.bitPerfect, Music.outputNow.kind)?.let { Music.chooseBitPerfect(it) }
        }, colors = swColors())
    }
    DacEqRow()
    }
    SubGroup("Clean sound", ui) {
    Line("Clip guard", "", P.on(P.CLIP_GUARD)) {
        Switch(P.on(P.CLIP_GUARD), { Music.setOpt(P.CLIP_GUARD, it) }, colors = swColors())
    }
    Line("Smooth distortion on loud songs", "", P.on(P.SMOOTH_PEAKS)) {
        Switch(P.on(P.SMOOTH_PEAKS), { Music.setOpt(P.SMOOTH_PEAKS, it) }, colors = swColors())
    }
    Line("Dither", "", P.on(P.DITHER)) {
        Switch(P.on(P.DITHER), { Music.setOpt(P.DITHER, it) }, colors = swColors())
    }
    Line("High-quality resampling", "", P.on(P.HQ_RESAMPLE)) {
        Switch(P.on(P.HQ_RESAMPLE), { Music.setOpt(P.HQ_RESAMPLE, it) }, colors = swColors())
    }
    // The phone only: the phone maker's FLAC decoder (Samsung's c2.sec.flac.decoder on the owner's) was seen dropping
    // a block or two of a song now and then (a jump of a fifth to two fifths of a second). Android's own may not.
    if (onPhone) Line("Android's own FLAC decoder", "", P.on(P.PLAIN_FLAC)) {
        Switch(P.on(P.PLAIN_FLAC), { Music.setOpt(P.PLAIN_FLAC, it) }, colors = swColors())
    }
    }
    SubGroup("Fuller sound", ui) {
    Line("Loudness compensation", "", P.on(P.LOUDNESS)) {
        Switch(P.on(P.LOUDNESS), { Music.setOpt(P.LOUDNESS, it) }, colors = swColors())
    }
    Line("Detail", "", P.on(P.DETAIL)) {
        Switch(P.on(P.DETAIL), { Music.setOpt(P.DETAIL, it) }, colors = swColors())
    }
    }
}

@Composable
private fun FolderPicker() {
    var open by remember { mutableStateOf(false) }
    val pickFolder = rememberFolderPick { path -> if (path != null) {
        // (8.2) one you already have (or one inside it) is said, not added again
        if (org.omarchy.music.MusicFolderRules.has(Music.folders, path)) Music.toast("That folder is already chosen: its songs are in My music")
        else Music.setFolders(Music.folders + path) } }
    if (pickFolder != null) Pill("Add a folder…", quiet = true) { pickFolder() }
    Spacer(Modifier.width(6.dp))
    // Read the folders again now (new files, ones moved or retagged elsewhere). It also happens by itself when the
    // app opens, when you change the folders, and when downloads finish.
    Pill("Refresh", quiet = true) { if (Music.local.scanning) Music.toast("Already reading your music folders…") else { Music.toast("Reading your music folders again…"); Music.rescan(say = true) } }
    Spacer(Modifier.width(6.dp))
    Pill("Choose") { open = true }
    if (open) FolderBrowser { open = false }
}

@Composable
private fun SyncSwitch(key: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Sync ", style = T.sub)
        Switch(Music.syncSources[key] == true, { Music.setSyncSource(key, it) }, colors = swColors())
    }
}

@Composable
internal fun swColors() = SwitchDefaults.colors(checkedThumbColor = C.darker, checkedTrackColor = C.accent,
    uncheckedThumbColor = C.muted, uncheckedTrackColor = C.dark, uncheckedBorderColor = C.line)

/** General › This phone › Smoothest screen: only on a phone whose screen can show more than 60 pictures a second. */
@Composable
private fun SmoothScreenLine() {
    val hz = org.omarchy.music.ScreenRate.maxHz()
    val smooth = org.omarchy.music.Prefs.on(org.omarchy.music.ScreenRate.PREF)
    if (onPhone && hz > 60) Line("Smoothest screen ($hz Hz)", "", smooth, infoKey = "Smoothest screen") {
        Switch(smooth, { org.omarchy.music.Prefs.set(org.omarchy.music.ScreenRate.PREF, it); org.omarchy.music.ScreenRate.apply(); Music.resumed++ }, colors = swColors())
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
private fun SubGroup(title: String, ui: Ui, content: @Composable () -> Unit) {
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

/** A row of Settings: its name and what it is (or what it's doing) on the left, its switch or buttons on the right. */
@Composable
private fun Line(name: String, state: String, ok: Boolean, note: String = "", infoKey: String = name, more: String = "",
                 alert: Boolean = false, seen: String = "", actions: @Composable () -> Unit) {
    // The ☆ beside its name puts it in Favorite settings (the first section); there, only the starred ones are drawn
    SettingFavs.version
    val fav = name in SettingFavs.of()
    val favOnly = LocalFavOnly.current
    // (searching: only what is found, starred or not, with its section under its name)
    val query = LocalSettingSearch.current
    val where = LocalSettingWhere.current
    if (favOnly && query != null) {
        val about = remember(infoKey) { org.omarchy.music.SettingInfo.of(infoKey, onPhone) }
        if (!org.omarchy.music.SettingSearchRules.matches(query, name, where, about)) return
    } else if (favOnly && (!fav || LocalFavFilter.current?.let { name !in it } == true)) return
    // The ⓘ beside the ☆ holds everything there is to read (6.2.2): what the setting does, in full (SettingInfo), and
    // what it is doing right now (note, state, more). The row itself is its name and its controls, nothing under it.
    // alert: a red "!" in place of the ⓘ, for what must be read. seen: red until this text has been opened once
    // (an import's result), and red again when the text is a new one.
    var asked by remember(name) { mutableStateOf(false) }
    val seenKey = "info_seen_$name"
    val unseen = seen.isNotEmpty() && org.omarchy.music.Prefs.text(seenKey) != seen.hashCode().toString()
    // (8.4.13, the owner's) Its name and its buttons side by side; when the buttons need more than about half the width
    // (Other device's songs: Comparing…, Review…, Songs here twice…) they go on a line of their own under the name, which
    // before was squeezed to one letter a line
    NameThenActions((if (favOnly) Modifier.layoutId("favline") else Modifier).fillMaxWidth().padding(vertical = 3.dp), {
        Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f, fill = false)) {
                Text(name, style = T.body.copy(fontSize = 16.sp))
                if (query != null && where.isNotEmpty()) Text(where, style = T.sub.copy(color = C.muted, fontSize = 12.sp))
            }
            Text(if (fav) "★" else "☆", style = T.body.copy(fontSize = 16.sp, color = if (fav) C.accent else C.muted.copy(alpha = 0.6f)),
                modifier = Modifier.padding(start = 4.dp).clip(R.pill).clickable { SettingFavs.toggle(name) }.padding(horizontal = 8.dp, vertical = 2.dp))
            InfoDot(alert || unseen, name) {
                asked = true
                if (unseen) org.omarchy.music.Prefs.setText(seenKey, seen.hashCode().toString())
            }
        }
    }) {
        // (switches without the 48 dp of room Material gives each: rows sit close together now their text is behind ⓘ)
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 36.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
        }
    }
    if (asked) {
        val about = org.omarchy.music.SettingInfo.of(infoKey, onPhone)
        val now = listOf(note, state).filter { it.isNotEmpty() }.joinToString("\n\n")
        InfoDialog(name, about, now, ok, more) { asked = false }
    }
}

/** A setting's row: [name] on the left, [actions] on the right, both centred on one line; when the actions would take
 *  more than [ACTIONS_SHARE] of the width, they go under the name instead, at the right, so the name always has room. */
@Composable
private fun NameThenActions(modifier: Modifier, name: @Composable () -> Unit, actions: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = { Box { name() }; Box { actions() } }, modifier = modifier) { ms, c ->
        val w = if (c.hasBoundedWidth) c.maxWidth else c.minWidth.coerceAtLeast(1)
        // how wide the actions would be, given all the room (some can't say: then measured as they are)
        val want = try { ms[1].maxIntrinsicWidth(c.maxHeight) } catch (_: Exception) { -1 }
        val stack = want > w * ACTIONS_SHARE
        val loose = androidx.compose.ui.unit.Constraints(maxWidth = w)
        val a = ms[1].measure(if (stack || want < 0) loose else androidx.compose.ui.unit.Constraints(maxWidth = minOf(want, w)))
        val stacked = stack || a.width > w * ACTIONS_SHARE
        val n = ms[0].measure(androidx.compose.ui.unit.Constraints(maxWidth = if (stacked) w else (w - a.width).coerceAtLeast(0)))
        if (stacked) layout(w, n.height + a.height) { n.place(0, 0); a.place(w - a.width, n.height) }
        else {
            val h = maxOf(n.height, a.height)
            layout(w, h) { n.place(0, (h - n.height) / 2); a.place(w - a.width, (h - a.height) / 2) }
        }
    }
}
private const val ACTIONS_SHARE = 0.55f

/** The ⓘ of a setting (or the red "!" of one that must be read): a small circle to tap. */
@Composable
internal fun InfoDot(alert: Boolean, name: String, onClick: () -> Unit) {
    val col = if (alert) C.red else C.muted
    Box(Modifier.padding(start = 6.dp).clip(R.pill).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp)
        .semantics { contentDescription = (if (alert) "Important: about " else "About ") + name }) {
        Box(Modifier.size(if (alert) 20.dp else 18.dp).border(if (alert) 1.6.dp else 1.2.dp, col.copy(alpha = if (alert) 1f else 0.8f), androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center) {
            Text(if (alert) "!" else "i", style = T.sub.copy(fontSize = if (alert) 13.sp else 12.sp, color = col, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
        }
    }
}

/** What an ⓘ opens: what the setting does, then what it is doing right now; it scrolls when it is long. */
@Composable
internal fun InfoDialog(name: String, about: String, now: String, ok: Boolean = false, more: String = "", close: () -> Unit) {
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(name, style = T.head) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (about.isNotEmpty()) Text(about, style = T.body)
                if (now.isNotEmpty()) {
                    if (about.isNotEmpty()) Text("Right now", style = T.sub.copy(color = C.muted), modifier = Modifier.padding(top = 14.dp))
                    Text(now, style = if (about.isEmpty()) T.body else T.sub.copy(color = if (ok) C.accent else C.fg), modifier = Modifier.padding(top = 2.dp))
                }
                // (what else there is to say about now, under it in the plain colour: the folders chosen)
                if (more.isNotEmpty()) {
                    if (now.isEmpty() && about.isNotEmpty()) Text("Right now", style = T.sub.copy(color = C.muted), modifier = Modifier.padding(top = 14.dp))
                    Text(more, style = if (about.isEmpty()) T.body else T.sub.copy(color = C.fg), modifier = Modifier.padding(top = if (now.isEmpty()) 2.dp else 10.dp))
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Close", color = C.accent) } })
}

/** A line that is only something to read (no setting, so no ☆): its name and an ⓘ that opens the text. In Settings no
 *  text sits on the page itself. alert and seen: as a setting's. */
@Composable
internal fun InfoRow(name: String, text: String, alert: Boolean = false, seen: String = "") {
    if (LocalFavOnly.current || text.isEmpty()) return
    var asked by remember(name) { mutableStateOf(false) }
    val seenKey = "info_seen_$name"
    val unseen = seen.isNotEmpty() && org.omarchy.music.Prefs.text(seenKey) != seen.hashCode().toString()
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = T.body.copy(fontSize = 16.sp, color = if (alert || unseen) C.red else C.fg), modifier = Modifier.weight(1f, fill = false))
        InfoDot(alert || unseen, name) {
            asked = true
            if (unseen) org.omarchy.music.Prefs.setText(seenKey, seen.hashCode().toString())
        }
    }
    if (asked) InfoDialog(name, text, "") { asked = false }
}

/** How the last import of this kind went, in words (empty: none yet), and what tells one result from the next. */
private fun importSaid(kind: String): String {
    val (ok, at, text) = org.omarchy.music.ImportNotes.last(kind) ?: return ""
    val ago = org.omarchy.music.Sync.ago(at.toLong())
    return (if (ok) "\u2713 Last import worked ($ago): " else "\u2717 Last import failed ($ago): ") + text
}
private fun importSeen(kind: String): String = org.omarchy.music.ImportNotes.last(kind)?.let { "${it.first}|${it.second}|${it.third}" }.orEmpty()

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

/** The DAC's own EQ (the presets set up in FiiO Control, kept in the DAC): on or off, and which preset, switched from
 *  here; shown while a DAC the app can switch is plugged in (a FiiO KA17). */
@Composable
private fun DacEqRow() {
    val D = org.omarchy.music.DacPeq
    LaunchedEffect(Unit) { D.refresh() }
    val dac = D.dac ?: return
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(R.card).background(C.card).border(1.dp, C.line, R.card)
        .padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text("$dac's own EQ", style = T.body)
                Text(when {
                    !D.allowed -> "Allow the app to use the DAC, and its EQ presets (set up in FiiO Control) can be switched here"
                    D.busy -> "Switching…"
                    D.preset == null -> "Its PEQ presets, from FiiO Control: turn it off for speakers, say"
                    D.preset == D.OFF -> "Off: the DAC plays without its EQ"
                    else -> "On: ${D.name(D.preset)}"
                }, style = T.sub)
            }
            if (!D.allowed) Pill("Allow") { D.ask() }
            else Switch(D.preset != null && D.preset != D.OFF, { D.turn(it) }, enabled = !D.busy, colors = swColors())
        }
        if (D.allowed) Box(Modifier.padding(top = 6.dp)) {
            var open by remember { mutableStateOf(false) }
            Chip("Preset: ${D.name(D.preset)} ▾", false) { if (!D.busy) open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                (listOf(D.OFF to "Off (no EQ)") + D.PRESETS).forEach { (id, n) ->
                    androidx.compose.material3.DropdownMenuItem({ Text(if (id == D.preset) "$n ✓" else n, style = T.body) }, { open = false; D.choose(id) })
                }
            }
        }
        if (D.note.isNotEmpty()) Text(D.note, style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 4.dp))
    }
}

/** The equalizer: each output (the speaker, headphones, your car, earbuds, USB) has its own, used as soon
 *  as the sound goes there; 3, 5, 10, 15 or 31 bands; a correction for your headphones; bass and treble. */
@Composable
private fun EqSheet(ui: Ui) {
    val eq = Music.eq
    var tones by remember { mutableStateOf(false) }
    var outs by remember { mutableStateOf(false) }
    // Compact: the bands fill the screen, every one in view at once; the rest is one row.
    var compact by remember { mutableStateOf(false) }
    val screenH = screenHeightDp()
    FullScreen("Equalizer", { ui.sheet = null }, actions = {
        Chip("Compact", compact) { compact = !compact }
        Spacer(Modifier.width(6.dp))
        Switch(eq.on, { Music.setEqOn(it) }, colors = swColors())
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
          DacEqRow()
          if (compact) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    var counts by remember { mutableStateOf(false) }
                    Chip("${eq.count} bands ▾", true) { counts = true }
                    androidx.compose.material3.DropdownMenu(counts, { counts = false }, containerColor = C.light) {
                        org.omarchy.music.Eq.COUNTS.forEach { n ->
                            androidx.compose.material3.DropdownMenuItem({ Text("$n bands", style = T.body) }, { counts = false; Music.setEqCount(n) })
                        }
                    }
                }
                Box {
                    var presets by remember { mutableStateOf(false) }
                    Chip("${Eq.presets(eq)[eq.preset]?.first ?: "Custom"} ▾", false) { presets = true }
                    androidx.compose.material3.DropdownMenu(presets, { presets = false }, containerColor = C.light) {
                        Eq.presets(eq).forEach { (k, v) ->
                            androidx.compose.material3.DropdownMenuItem({ Text(v.first, style = T.body) }, { presets = false; Music.setEqPreset(k) })
                        }
                    }
                }
                Box {
                    var phones by remember { mutableStateOf(false) }
                    Chip("${Eq.headphones(eq)[eq.headphones]?.first ?: "None"} ▾", false) { phones = true }
                    androidx.compose.material3.DropdownMenu(phones, { phones = false }, containerColor = C.light) {
                        Eq.headphones(eq).forEach { (k, v) ->
                            androidx.compose.material3.DropdownMenuItem({ Text(v.first, style = T.body) }, { phones = false; Music.setEqHeadphones(k) })
                        }
                    }
                }
            }
            OutputPresets(ui, eq)
            val freqs = Eq.bandsFor(eq.count)
            val rowH = ((screenH - 150) / freqs.size).coerceIn(18, 48).dp
            freqs.forEachIndexed { i, hz ->
                val g = eq.bands.getOrElse(i) { 0.0 }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(rowH)) {
                    Text(Eq.label(hz), style = T.time, modifier = Modifier.width(40.dp))
                    Slider(g.toFloat(), { Music.setEqBand(i, it.toDouble()) }, valueRange = -12f..12f,
                        colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                        modifier = Modifier.weight(1f))
                    Text(Eq.fmtDb(g), style = T.time, modifier = Modifier.width(40.dp).clickable { Music.setEqBand(i, 0.0) })
                }
            }
          } else {
            if (Music.bitPerfect) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(R.card).background(C.card)
                .border(1.dp, C.red, R.card).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (Music.bpTones) "Bit-perfect is on: only Bass and Treble (under Bass and treble) are heard, the rest of the " +
                    "equalizer and each song's volume are bypassed. With both at 0 dB the DAC gets the music untouched."
                    else "Bit-perfect is on, so the equalizer and each song's volume are bypassed and your DAC gets " +
                    "the music untouched. Switch bit-perfect off to hear the settings here.", style = T.sub, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Pill("Turn off", quiet = true) { Music.chooseBitPerfect(false) }
            }
            if (Music.bitPerfect) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Bass and Treble with bit-perfect", style = T.body)
                    Text("Just the two tone controls, on the samples as they go to the DAC (not bit-perfect while either isn't 0 dB)", style = T.sub)
                }
                androidx.compose.material3.Switch(Music.bpTones, { Music.chooseBpTones(it) },
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = C.accent))
            }
            // The output these settings are for.
            val key = eq.output.ifEmpty { Music.outputNow.key }
            val label = eq.outputs[key]?.label?.ifEmpty { null } ?: if (key == Music.outputNow.key) Music.outputNow.label else Music.outLabel(key)
            Box {
                Row(Modifier.fillMaxWidth().clip(R.card).background(C.card).border(1.dp, C.line, R.card).clickable { outs = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(outIcon(org.omarchy.music.Outputs.kindOf(key)), C.accent, 22.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(label, style = T.title.copy(color = C.accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (!eq.perOutput) "One equalizer for every output: these settings are used wherever the sound goes"
                            else if (key == Music.outputNow.key) "Playing through this now: changes are heard straight away"
                            else "Not playing through this now: these settings switch in when the sound goes here", style = T.sub)
                    }
                    Icon(Ico.DOWN, C.muted, 16.dp)
                }
                androidx.compose.material3.DropdownMenu(outs, { outs = false }, containerColor = C.light) {
                    val known = (eq.outputs.keys + Music.outputNow.key + "speaker" + (if (onPhone) listOf(Music.CAR) else emptyList())).distinct()
                    known.forEach { k ->
                        val l = eq.outputs[k]?.label?.ifEmpty { null } ?: if (k == Music.outputNow.key) Music.outputNow.label
                            else Music.outLabel(k)
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(outIcon(org.omarchy.music.Outputs.kindOf(k)), if (k == key) C.accent else C.muted, 20.dp) },
                            text = { Text(l + if (k == Music.outputNow.key) "  · now" else "", style = T.body.copy(color = if (k == key) C.accent else C.fg)) },
                            onClick = { outs = false; Music.editEqOutput(k) },
                            trailingIcon = if (k != key && k != Music.outputNow.key && k != "speaker" && k != Music.CAR) ({
                                IconButton(Ico.CLOSE, C.muted, 14.dp, 6.dp, desc = "Forget") { Music.forgetEqOutput(k) }
                            }) else null)
                    }
                }
            }
            OutputPresets(ui, eq)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("A separate equalizer for each output (speaker, headphones, earbuds, car…), switched in by itself when the sound goes there", style = T.sub, modifier = Modifier.weight(1f))
                Switch(eq.perOutput, { Music.setEqPerOutput(it) }, colors = swColors())
            }
            // How many bands, and bass & treble.
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    var counts by remember { mutableStateOf(false) }
                    Row(Modifier.clip(R.pill).border(1.dp, C.accent.copy(alpha = 0.5f), R.pill).clickable { counts = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ico.EQ, C.accent, 18.dp)
                        Text("  ${eq.count} bands", style = T.tab.copy(color = C.accent))
                    }
                    androidx.compose.material3.DropdownMenu(counts, { counts = false }, containerColor = C.light) {
                        org.omarchy.music.Eq.COUNTS.forEach { n ->
                            androidx.compose.material3.DropdownMenuItem({ Text("$n bands", style = T.body.copy(color = if (n == eq.count) C.accent else C.fg)) },
                                { counts = false; Music.setEqCount(n) })
                        }
                    }
                }
                Chip("Bass and treble", tones) { tones = !tones }
            }
            if (tones) listOf("bass" to "Bass", "treble" to "Treble").forEach { (k, l) ->
                val g = if (k == "bass") eq.bass else eq.treble
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Text(l, style = T.sub, modifier = Modifier.width(60.dp))
                    Slider(g.toFloat(), { Music.setEqTone(k, it.toDouble()) }, valueRange = -12f..12f,
                        colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                        modifier = Modifier.weight(1f))
                    Text(Eq.fmtDb(g), style = T.time, modifier = Modifier.width(44.dp).clickable { Music.setEqTone(k, 0.0) })
                }
            }
            BoostFader(eq)
            Text("Sound", style = T.section, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            ChipRow(Eq.presets(eq).map { (k, v) -> k to v.first }, eq.preset) { Music.setEqPreset(it) }
            PresetTools(ui, eq)
            // The bands: one line each (31 fit this way), the frequency, the slider, the gain.
            val freqs = Eq.bandsFor(eq.count)
            Column(Modifier.padding(top = 10.dp).clip(R.card).background(C.cardAt(if (C.isLight) 1f else 0.6f)).padding(vertical = 6.dp)) {
                freqs.forEachIndexed { i, hz ->
                    val g = eq.bands.getOrElse(i) { 0.0 }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp).height(if (eq.count > 15) 34.dp else 42.dp)) {
                        Text(Eq.label(hz), style = T.time, modifier = Modifier.width(44.dp))
                        Slider(g.toFloat(), { Music.setEqBand(i, it.toDouble()) }, valueRange = -12f..12f,
                            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                            modifier = Modifier.weight(1f))
                        Text(Eq.fmtDb(g), style = T.time, modifier = Modifier.width(44.dp).clickable { Music.setEqBand(i, 0.0) })
                    }
                }
            }
            Text("Headphones correction", style = T.section, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            ChipRow(Eq.headphones(eq).map { (k, v) -> k to v.first }, eq.headphones) { Music.setEqHeadphones(it) }
            AutoEqFinder()
            Text("On headphones, and between songs", style = T.section, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            TransitionSwitches()
            // Settings › Sound quality's switches too, so every sound option is here as well (Now playing's speaker opens this)
            Text("Sound quality", style = T.section, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            SoundQuality(ui)
            Text(if (eq.on) "Pre-gain ${Eq.fmtDb(Eq.preamp(Eq.filters(eq)))} dB: the level is lowered this much by itself, so the EQ's boosts don't clip."
                else "The equalizer is off, so the music plays untouched. Switch it on at the top to hear your settings.",
                style = T.sub, modifier = Modifier.padding(top = 8.dp))
          }
        }
    }
}

/** Boost: a fader from normal (the bottom) to 12 dB louder, on everything, for this output. A line marks how far it
 *  goes cleanly (the EQ's own pre-cut back, and a little the limiter does unheard); above it the limiter squashes peaks. */
@Composable
private fun BoostFader(eq: org.omarchy.music.EqSettings) {
    val clean = Eq.boostClean(eq)
    val b = eq.boost
    val over = b > clean
    val red = MONO_RED
    Text("Boost", style = T.section, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        val h = 170.dp
        val inset = 10.dp   // the thumb's room at each end
        Box(Modifier.width(56.dp).height(h)) {
            Slider(b.toFloat(), { Music.setEqBoost(it.toDouble()) }, valueRange = 0f..Eq.BOOST_MAX.toFloat(),
                colors = SliderDefaults.colors(thumbColor = if (over) red else C.accent, activeTrackColor = if (over) red else C.accent,
                    inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.align(Alignment.Center).requiredWidth(h).graphicsLayer { rotationZ = -90f })
            // the clean line, across the fader
            val y = inset + (h - inset * 2) * (1f - (clean / Eq.BOOST_MAX).toFloat())
            Box(Modifier.offset(y = y - 1.dp).fillMaxWidth().height(2.dp).background(red.copy(alpha = 0.8f)))
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(if (b == 0.0) "Off: normal volume" else "+${"%.1f".format(b).removeSuffix(".0")} dB louder",
                style = T.title.copy(color = if (over) red else C.fg))
            Text(when {
                b == 0.0 -> "Makes everything you play louder, up to 12 dB, for quiet headphones, and only on this " +
                    "output. It stays clean up to the red line (+${"%.1f".format(clean).removeSuffix(".0")} dB here); past it, a " +
                    "limiter squashes the peaks so they don't distort"
                over -> "Past the red line: a limiter is squashing the loudest peaks so they don't distort. Fine " +
                    "for noisy places; for the best sound stay at or under +${"%.1f".format(clean).removeSuffix(".0")} dB"
                else -> "Clean: you're under the red line (+${"%.1f".format(clean).removeSuffix(".0")} dB here, " +
                    "and higher when the EQ turns things down), so nothing is squashed"
            }, style = T.sub)
            if (b > 0) Pill("Off", quiet = true) { Music.setEqBoost(0.0) }
        }
    }
    // Dual volume: the Boost and a song's own volume (Volume…) together, or the song's own alone
    var dual by remember { mutableStateOf(Music.dualVolume()) }
    val ownNow = Music.current()?.let { Music.gainNow(it) != 0.0 } == true
    Line("Dual volume", if (!dual && ownNow && b > 0) "The song playing has its own volume, so the Boost is left out now" else "",
        dual) {
        Switch(dual, { dual = it; Music.setDualVolume(it) }, colors = swColors())
    }
}

private fun outIcon(kind: String) = when (kind) {
    "speaker" -> Ico.VIS; "wired" -> Ico.HEADPHONES; "usb" -> Ico.DOWNLOAD; "car" -> Ico.CAR; else -> Ico.BLUETOOTH
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(items: List<Pair<String, String>>, on: String, pick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (k, l) -> Chip(l, k == on) { pick(k) } }
    }
}

/** Add to a playlist…: a tick for each playlist the songs are to go into, then Add. */
@Composable
internal fun PlaylistPicker(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val then = ui.pickPlaylistThen
    val close = { ui.pickPlaylistFor = null; ui.pickPlaylistThen = null }
    // (9.1.7, the owner's) ticks: the songs go into every playlist ticked, at once
    val ticked = remember(tracks) { androidx.compose.runtime.mutableStateListOf<String>() }
    fun add(ids: List<String>) { close(); Music.addToPlaylists(ids, tracks); then?.invoke() }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Add “${tracks[0].title}” to…" else "Add ${tracks.size} songs to…", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn {
                item {
                    // (named, it's made and gets the songs at once, with the ones ticked; Cancel there comes back to the ticks)
                    Text(if (ticked.isEmpty()) "＋  New playlist" else "＋  New playlist, and the ones ticked", style = T.body.copy(color = C.accent), modifier = Modifier.fillMaxWidth().clickable {
                        ui.askName = Triple("New playlist", "") { n -> add(ticked.toList() + Music.newPlaylist(n)) }
                    }.padding(vertical = 10.dp))
                }
                // Not the ones the app fills itself (discovery pairs, artist playlists, weekly mixes, smart playlists, Listen later): AddToRules
                val lists = Music.lists.all().filter { pl ->
                    org.omarchy.music.AddToRules.offered(pl.name, pl.discovery != null, pl.tracks.map { it.artist }, smart = pl.smart != null) }
                items(lists.size) { i ->
                    val pl = lists[i]
                    val on = pl.id in ticked
                    fun flip() { if (on) ticked.remove(pl.id) else ticked.add(pl.id) }
                    Row(Modifier.fillMaxWidth().clickable { flip() }, verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(on, { flip() },
                            colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted, checkmarkColor = C.light))
                        Text("${pl.shown}  ·  ${pl.tracks.size}", style = T.body, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton({ add(ticked.toList()) }, enabled = ticked.isNotEmpty()) {
            Text(if (ticked.size > 1) "Add to ${ticked.size} playlists" else "Add", color = if (ticked.isEmpty()) C.muted else C.accent) } },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Long-press on a playlist: which folder to put it in (or a new one). */
@Composable
private fun FolderPicker(ui: Ui, item: org.omarchy.music.FolderItem) {
    AlertDialog(onDismissRequest = { ui.folderFor = null }, containerColor = C.light,
        title = { Text("Put “${item.title}” in a folder", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn {
                item {
                    Text("＋  New folder", style = T.body.copy(color = C.accent), modifier = Modifier.fillMaxWidth().clickable {
                        ui.folderFor = null
                        ui.askName = Triple("New folder", "") { n -> Music.newFolder(n, item) }
                    }.padding(vertical = 10.dp))
                }
                val folders = Music.playlistFolders.all()
                items(folders.size) { i ->
                    val f = folders[i]
                    Text("${f.name}  ·  ${f.playlists.size}", style = T.body, modifier = Modifier.fillMaxWidth().clickable {
                        ui.folderFor = null; Music.addToFolder(f.id, item)
                    }.padding(vertical = 10.dp))
                }
            }
        },
        confirmButton = { TextButton({ ui.folderFor = null }) { Text("Cancel", color = C.muted) } })
}

/** Your own Sound presets: Save as preset… (the bands as they are now), Save over the one of yours the bands were
 *  changed from, Rename and Delete for one of yours that's picked, Import (a GraphicEQ or parametric file), Export
 *  (the Sound as a GraphicEQ file). */
@Composable
private fun PresetTools(ui: Ui, eq: org.omarchy.music.EqSettings) {
    var naming by remember { mutableStateOf<String?>(null) }
    val importer = rememberOpenFile { uri -> if (uri != null) Music.importPresetFile(uri) }
    val exporter = rememberSaveFile("text/plain") { uri -> if (uri != null) Music.exportPreset(uri) }
    val label = org.omarchy.music.Eq.presets(eq)[eq.preset]?.first ?: "Sound"
    // The preset of yours these bands were changed from (pick one of yours, move the bands): Save over puts them in it
    val from = eq.myPresets[eq.soundFrom]?.takeIf { eq.preset == "custom" }
    Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (from != null) Pill("Save over “${from.name}”") { Music.overwritePreset() }
        Pill("Save as Sound preset…", quiet = true) { naming = if (eq.preset == "custom" || eq.preset.startsWith("my:")) "" else "$label (mine)" }
        if (eq.preset.startsWith("my:")) Pill("Rename “$label”", quiet = true) {
            ui.askName = Triple("Rename your preset", label) { n -> Music.renamePreset(eq.preset, n) } }
        Pill("Import", quiet = true) { importer.launch(arrayOf("text/*", "application/octet-stream")) }
        Pill("Export", quiet = true) { exporter.launch("${label.replace(Regex("[^\\w .()-]"), "")} GraphicEQ.txt") }
        if (eq.preset.startsWith("my:")) Pill("Delete “$label”", quiet = true) { ui.confirm = "Delete your preset “$label”?" to { Music.deletePreset(eq.preset) } }
    }
    if (eq.preset.startsWith("my:")) Text("To change “$label”, move the bands, then Save over “$label”.", style = T.sub, modifier = Modifier.padding(top = 4.dp))
    naming?.let { start ->
        var name by remember { mutableStateOf(start) }
        AlertDialog(onDismissRequest = { naming = null }, containerColor = C.light,
            title = { Text("Save as a Sound preset", style = T.title) },
            text = { Column {
                Text("The bands as they are now, kept among your Sound presets (in your backups too).", style = T.sub)
                Spacer(Modifier.height(8.dp))
                Field(name, "Its name") { name = it }
            } },
            confirmButton = { TextButton({ naming = null; Music.savePreset(name) }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ naming = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** The presets of the output being set (picked at the top of the Equalizer): a drop-down under its name with each one
 *  (tap: use it; ✎ edit its name and whether it's the default, or put it on to change its sound; ★ its default,
 *  switched in each time the sound goes to it; × delete), Save over (the one these settings were put on from, once
 *  they're changed) and Save as preset… (a name, and whether it's the default). Each one keeps the output's whole EQ.
 *  Synced and in your backups. */
@Composable
private fun OutputPresets(ui: Ui, eq: org.omarchy.music.EqSettings) {
    if (!eq.perOutput) return
    val key = eq.output.ifEmpty { Music.outputNow.key }
    val label = eq.outputs[key]?.label?.ifEmpty { null } ?: if (key == Music.outputNow.key) Music.outputNow.label else Music.outLabel(key)
    val list = Music.eqPresetsFor(key)
    val default = eq.outputDefaults[key]
    // The preset these settings are now, if they're one of them unchanged
    val now = list.firstOrNull { it.second.eq.sameAs(eq.toOutput("")) }
    var open by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    // The preset these settings were put on from (or last saved as), now changed: Save over puts them in it
    val from = if (now == null) eq.outputFrom[key]?.let { k -> list.firstOrNull { it.first == k } } else null
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Chip("$label: ${now?.second?.name ?: if (list.isEmpty()) "no presets yet" else "presets"} ▾", now != null) { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                if (list.isEmpty()) androidx.compose.material3.DropdownMenuItem(
                    { Text("No presets for $label yet: set it as you like it, then Save as preset…", style = T.sub) }, {}, enabled = false)
                list.forEach { (k, p) ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(p.name + if (k == default) "  · default" else "", style = T.body.copy(color = if (k == now?.first) C.accent else C.fg)) },
                        onClick = { open = false; Music.useOutputPreset(k) },
                        trailingIcon = { Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (k == default) "★" else "☆", style = T.title.copy(color = if (k == default) C.accent else C.muted),
                                modifier = Modifier.clip(R.pill).clickable { Music.setOutputDefault(key, if (k == default) null else k) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp))
                            Text("✎", style = T.title.copy(color = C.muted), modifier = Modifier.clip(R.pill)
                                .clickable { open = false; editing = k }.padding(horizontal = 8.dp, vertical = 4.dp))
                            Text("×", style = T.title.copy(color = C.muted), modifier = Modifier.clip(R.pill)
                                .clickable { open = false; ui.confirm = "Delete the preset “${p.name}” of $label?" to { Music.deleteOutputPreset(k) } }
                                .padding(horizontal = 8.dp, vertical = 4.dp))
                        } })
                }
            }
        }
        if (from != null) Pill("Save over “${from.second.name}”") { Music.overwriteOutputPreset(from.first) }
        Pill("Save as preset…", quiet = true) { naming = now?.second?.name ?: "" }
    }
    if (default != null) Text("${list.firstOrNull { it.first == default }?.second?.name ?: "Its default"} is switched in each time the sound goes to $label (★ in the list to change it)",
        style = T.sub, modifier = Modifier.padding(top = 4.dp))
    naming?.let { start ->
        var name by remember { mutableStateOf(start) }
        var asDefault by remember { mutableStateOf(default == null) }
        AlertDialog(onDismissRequest = { naming = null }, containerColor = C.light,
            title = { Text("Save as a preset of $label", style = T.title) },
            text = { Column {
                Text("$label's equalizer as it is now (Sound, bands, correction, bass and treble, Boost), kept in its list. " +
                    (if (org.omarchy.music.SyncRules.portableOutput(key)) "Synced to your other device and in your backups."
                    else "In your backups (this $DEVICE's own output, so it isn't synced)."), style = T.sub)
                Spacer(Modifier.height(8.dp))
                Field(name, "Its name") { name = it }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Default: switched in each time the sound goes to $label", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(asDefault, { asDefault = it }, colors = swColors())
                }
            } },
            confirmButton = { TextButton({ if (name.isNotBlank()) { naming = null; Music.saveOutputPreset(name, asDefault) } }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ naming = null }) { Text("Cancel", color = C.muted) } })
    }
    editing?.let { k ->
        val p = list.firstOrNull { it.first == k }?.second ?: run { editing = null; return@let }
        var name by remember(k) { mutableStateOf(p.name) }
        var asDefault by remember(k) { mutableStateOf(default == k) }
        AlertDialog(onDismissRequest = { editing = null }, containerColor = C.light,
            title = { Text("Edit “${p.name}”", style = T.title) },
            text = { Column {
                Field(name, "Its name") { name = it }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Default: switched in each time the sound goes to $label", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(asDefault, { asDefault = it }, colors = swColors())
                }
                Text("To change its sound: put it on, set the equalizer as you like it, then tap Save over “${p.name}”.",
                    style = T.sub, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 6.dp)) {
                    Pill("Put it on to change its sound", quiet = true) {
                        Music.editOutputPreset(k, name, asDefault); Music.useOutputPreset(k); editing = null }
                }
            } },
            confirmButton = { TextButton({ if (name.isNotBlank()) { editing = null; Music.editOutputPreset(k, name, asDefault) } }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ editing = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** Auto EQ: find any headphones in AutoEq's results as you type, or Detect the ones connected;
 *  their correction is added to Headphones and used (and comes back whenever they connect). */
@Composable
private fun AutoEqFinder() {
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<org.omarchy.music.AutoEq.Entry>>(emptyList()) }
    var note by remember { mutableStateOf("") }
    val api = Music.apiKeys["autoeq_api"].orEmpty()
    LaunchedEffect(q) {
        if (q.trim().length < 2) { found = emptyList(); note = ""; return@LaunchedEffect }
        kotlinx.coroutines.delay(300)
        Music.bg({ if (api.isNotEmpty()) org.omarchy.music.AutoEq.apiSearch(api, q) else org.omarchy.music.AutoEq.search(org.omarchy.music.AutoEq.index(Music.ctx), q) }) { r, err ->
            found = r ?: emptyList()
            note = if (err != null) "AutoEq couldn't be reached: ${err.message?.take(80)}" else if (found.isEmpty()) "Nothing in AutoEq by that name" else ""
        }
    }
    val importer = rememberOpenFile { uri -> if (uri != null) Music.importEqFile(uri) }
    val exporter = rememberSaveFile("text/plain") { uri -> if (uri != null) Music.exportCorrection(uri) }
    Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Collect: every source AutoEq has for the headphones connected (or the ones typed), all added to compare
        Pill("Collect all sources", quiet = true) {
            val dev = q.trim().ifEmpty { org.omarchy.music.AutoEq.output(Music.ctx) }
            if (dev.isEmpty()) { note = "Connect your headphones, or type their name, then Collect"; return@Pill }
            note = "Collecting every correction for $dev…"
            Music.collectCorrections(dev) { n -> note = if (n == 0) "AutoEq has nothing for $dev" else ""; if (n > 0) q = "" }
        }
        Pill("Export", quiet = true) {
            val name = org.omarchy.music.Eq.headphones(Music.eq)[Music.eq.headphones]?.first ?: "Correction"
            exporter.launch("${name.replace(Regex("[^\\w .()-]"), "")} ParametricEQ.txt")
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Box(Modifier.weight(1f)) { Field(q, "Auto EQ: find your headphones") { q = it } }
        Spacer(Modifier.width(6.dp))
        Pill("Import", quiet = true) { importer.launch(arrayOf("text/*", "application/octet-stream")) }
        Spacer(Modifier.width(6.dp))
        Pill("Detect", quiet = true) {
            val dev = org.omarchy.music.AutoEq.output(Music.ctx)
            if (dev.isEmpty()) { note = "No headphones connected"; return@Pill }
            note = "Looking…"
            Music.bg({ org.omarchy.music.AutoEq.matchDevice(listOf(dev), org.omarchy.music.AutoEq.index(Music.ctx)) }) { m, err ->
                found = listOfNotNull(m)
                note = when {
                    err != null -> "AutoEq couldn't be reached: ${err.message?.take(80)}"
                    m != null -> "$dev is connected: AutoEq has"
                    else -> "$dev is connected: AutoEq has nothing by that name. Look yours up."
                }
            }
        }
    }
    if (note.isNotEmpty()) Text(note, style = T.sub, modifier = Modifier.padding(top = 4.dp))
    found.take(8).forEach { e ->
        Text("${e.name} · ${e.source}", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable {
                note = "Getting ${e.name}…"
                Music.bg({ org.omarchy.music.AutoEq.profile(e, api) }) { f, err ->
                    if (f != null) { found = emptyList(); note = ""; q = ""; Music.addAutoEq(e, f) }
                    else note = "Couldn't get it: ${err?.message?.take(80)}"
                }
            }.padding(vertical = 8.dp))
    }
}

/** Cover…: covers of the first album left to pick from (Google's, Genius's, Wikipedia's), or a
 *  picture of yours; then the next album. Unreleased songs often have none: skip, or pick a file. */
@Composable
private fun CoverDialog(ui: Ui, albums: List<List<org.omarchy.music.Track>>) {
    val songs = albums[0]
    val t = songs[0]
    var choices by remember(songs) { mutableStateOf<List<org.omarchy.music.Pictures.Choice>?>(null) }
    var busy by remember(songs) { mutableStateOf(false) }
    var wholeAlbum by remember(songs) { mutableStateOf(true) }
    var allPicked by remember(albums.size) { mutableStateOf(true) }   // several albums: one cover for every song picked
    val several = albums.size > 1
    val start = "${t.artist.split(",")[0].trim()} - ${t.album.ifEmpty { t.title }}"
    var query by remember(songs) { mutableStateOf(start) }
    var asked by remember(songs) { mutableStateOf(start) }
    val next = { ui.coverFor = albums.drop(1).ifEmpty { null } }
    val use = { src: String ->
        busy = true
        if (several && allPicked) Music.setCover(albums.flatten(), src, true) { ui.coverFor = null }
        else Music.setCover(songs, src, wholeAlbum) { next() }
    }
    val pick = rememberOpenFile { uri -> if (uri != null) use(uri) }
    // Pictures of the artist too: an unreleased song with no cover anywhere can wear one of them
    val lead = t.artist.split(",")[0].split(Regex(" & | x | feat\\.? | ft\\.? ", RegexOption.IGNORE_CASE))[0].trim()
    var artistPics by remember(songs) { mutableStateOf<List<org.omarchy.music.Pictures.Choice>?>(null) }
    LaunchedEffect(songs) {
        if (lead.isEmpty()) { artistPics = emptyList(); return@LaunchedEffect }
        Music.bg({ org.omarchy.music.Pictures.artistChoices(lead) }) { c, _ -> artistPics = c ?: emptyList() }
    }
    LaunchedEffect(songs, asked) {
        choices = null
        val (a, al) = if (" - " in asked) asked.substringBefore(" - ").trim() to asked.substringAfter(" - ").trim() else "" to asked.trim()
        Music.bg({ org.omarchy.music.Pictures.coverChoices(a, al) }) { c, _ -> choices = c ?: emptyList() }
    }
    AlertDialog(onDismissRequest = { ui.coverFor = null }, containerColor = C.light,
        title = { Text("Cover of “${t.album.ifEmpty { t.title }}”" + if (albums.size > 1) " · ${albums.size} left" else "", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            val c = choices
            Column {
                // Search by hand: "Artist - Album", or anything.
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(R.pill).background(if (C.glass) C.field else C.bg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ico.SEARCH, C.muted, 18.dp, Modifier.padding(start = 12.dp))
                    androidx.compose.foundation.text.BasicTextField(query, { query = it }, singleLine = true, textStyle = T.body,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(C.accent),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { asked = query }),
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 11.dp).typing())
                    if (query.isNotEmpty()) IconButton(Ico.CLOSE, C.muted, 14.dp, 8.dp) { query = "" }
                    MicButton { said -> query = said; asked = said }
                    IconButton(Ico.SEARCH, C.accent, 18.dp, 8.dp) { asked = query }
                }
                Text(when {
                    busy -> "Putting it on the songs…"
                    c == null -> "Looking on Google, Genius and Wikipedia…"
                    c.isEmpty() -> "No cover found: unreleased songs often have none. Use a picture of $lead below, pick a picture of yours, or skip it."
                    else -> "${t.artist}${if (t.album.isNotEmpty()) " · goes on every song of the album" else ""}"
                }, style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
                val pics = artistPics
                if (!busy && (!c.isNullOrEmpty() || !pics.isNullOrEmpty() || lead.isNotEmpty())) LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    fun grid(list: List<org.omarchy.music.Pictures.Choice>) = items((list.size + 2) / 3) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                            for (ch in list.drop(row * 3).take(3)) Column(Modifier.clickable { use(ch.url) }) {
                                ArtImage(ch.thumb, 84.dp)
                                Text(ch.from, style = T.time)
                            }
                        }
                    }
                    if (!c.isNullOrEmpty()) grid(c)
                    if (lead.isNotEmpty()) {
                        item { Text("PICTURES OF ${lead.uppercase()}", style = T.time, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)) }
                        if (pics == null) item { Text("Looking for pictures of $lead…", style = T.sub) }
                        else if (pics.isEmpty()) item { Text("No pictures of $lead found", style = T.sub) }
                        else grid(pics)
                    }
                }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (several) Row(Modifier.clickable { allPicked = !allPicked }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(allPicked, { allPicked = it },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent))
                    Text("Use this cover for all ${albums.sumOf { it.size }} songs picked, not one album at a time", style = T.sub)
                }
                if (t.album.isNotEmpty() && !(several && allPicked)) Row(Modifier.clickable { wholeAlbum = !wholeAlbum }, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(wholeAlbum, { wholeAlbum = it },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = C.accent))
                    Text("Apply the cover to all the songs on this album", style = T.sub)
                }
                Row {
                    TextButton(next, enabled = !busy) { Text(if (albums.size > 1) "Skip" else "Cancel", color = C.muted) }
                    TextButton({ pick.launch(arrayOf("image/*")) }, enabled = !busy) { Text(if (onPhone) "From gallery…" else "From a file…", color = C.accent) }
                }
            }
        })
}

/** Change picture…: pictures of the artist to pick from (Google's, Genius's, Wikipedia's), or one of yours. */
@Composable
private fun ArtistPictureDialog(ui: Ui, name: String) {
    var choices by remember(name) { mutableStateOf<List<org.omarchy.music.Pictures.Choice>?>(null) }
    val close = { ui.artistPictureFor = null }
    val use = { src: String -> close(); Music.setArtistPicture(name, src) }
    val pick = rememberOpenFile { uri -> if (uri != null) use(uri) }
    LaunchedEffect(name) { Music.bg({ org.omarchy.music.Pictures.artistChoices(name) }) { c, _ -> choices = c ?: emptyList() } }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("A picture of $name", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            val c = choices
            Column {
                Text(when {
                    c == null -> "Looking on Google, Genius and Wikipedia…"
                    c.isEmpty() -> "Nothing found. Pick a picture of yours."
                    else -> "Kept for their tile and their page"
                }, style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
                if (!c.isNullOrEmpty()) LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items((c.size + 2) / 3) { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                            for (ch in c.drop(row * 3).take(3)) Column(Modifier.clickable { use(ch.url) }) {
                                ArtImage(ch.thumb, 84.dp)
                                Text(ch.from, style = T.time)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ pick.launch(arrayOf("image/*")) }) { Text("Pick a picture…", color = C.accent) } },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Change bio… (9.0.5): whose bio the artist's page shows. Every one Genius and Wikipedia have for a name, the name being
 *  yours to change (Forrest is Forrest Frank there); or none, or the one found by itself again. */
@Composable
private fun ArtistBioDialog(ui: Ui, name: String) {
    var typed by remember(name) { mutableStateOf(name) }
    var asked by remember(name) { mutableStateOf(name) }
    var found by remember(name) { mutableStateOf<List<org.omarchy.music.Pictures.Bio>?>(null) }
    val close = { ui.artistBioFor = null }
    val now = remember(name) { org.omarchy.music.Prefs.text(org.omarchy.music.ArtistBioRules.key(name)) }
    val use = { pick: String? -> close(); org.omarchy.music.ArtistLookups.pickBio(name, pick) }
    LaunchedEffect(typed) { kotlinx.coroutines.delay(700); if (typed.isNotBlank()) asked = typed.trim() }
    LaunchedEffect(asked) { found = null; val q = asked
        Music.bg({ org.omarchy.music.Pictures.bioChoices(q) }) { c, _ -> if (asked == q) found = c ?: emptyList() } }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Whose bio is $name's?", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text("Not here? Search the name they go by now", style = T.sub, modifier = Modifier.padding(bottom = 4.dp))
                Row(Modifier.fillMaxWidth().clip(R.pill).background(if (C.glass) C.field else C.bg), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ico.SEARCH, C.muted, 18.dp, Modifier.padding(start = 12.dp))
                    BasicTextField(typed, { typed = it }, singleLine = true, textStyle = T.body, cursorBrush = SolidColor(C.accent),
                        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 11.dp).typing())
                    if (typed.isNotEmpty()) IconButton(Ico.CLOSE, C.muted, 14.dp, 8.dp) { typed = "" }
                }
                val c = found
                LazyColumn(Modifier.padding(top = 8.dp).heightIn(max = 380.dp)) {
                    if (c == null) item { Text("Looking on Genius and Wikipedia…", style = T.sub, modifier = Modifier.padding(vertical = 8.dp)) }
                    else if (c.isEmpty()) item { Text("Nobody with a bio was found for “$asked”", style = T.sub, modifier = Modifier.padding(vertical = 8.dp)) }
                    items(c.orEmpty().size) { i ->
                        val b = c!![i]
                        Column(Modifier.fillMaxWidth().clickable { use(b.pick) }.padding(vertical = 8.dp)) {
                            Text((if (b.pick == now) "✓  " else "") + b.name + " · " + b.from, style = T.body.copy(color = C.accent))
                            Text(b.text, style = T.sub, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    item { Text((if (now == org.omarchy.music.ArtistBioRules.NONE) "✓  " else "") + "No bio", style = T.body,
                        modifier = Modifier.fillMaxWidth().clickable { use(org.omarchy.music.ArtistBioRules.NONE) }.padding(vertical = 10.dp)) }
                    if (now.isNotEmpty()) item { Text("Find it by itself again", style = T.body,
                        modifier = Modifier.fillMaxWidth().clickable { use(null) }.padding(vertical = 10.dp)) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Speed…: how fast the songs play, from half to twice their speed. */
@Composable
private fun SpeedDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val start = remember(tracks) { Music.speeds.get(tracks[0]) }
    var speed by remember(tracks) { mutableStateOf(start.speed.toFloat()) }
    var pitch by remember(tracks) { mutableStateOf(start.pitch) }
    val close = { ui.speedFor = null }
    val done = { s: Double -> close(); Music.setSpeed(tracks, s, pitch); ui.afterOption() }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Speed of “${tracks[0].title}”" else "Speed of ${tracks.size} songs", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(org.omarchy.music.fmtSpeed(Math.round(speed * 20) / 20.0), style = T.title.copy(color = C.accent))
                Slider(speed, { speed = Math.round(it * 20) / 20f }, valueRange = 0.5f..2f, steps = 29,
                    colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pitch moves with it (a sped-up edit)", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(pitch, { pitch = it }, colors = swColors())
                }
            }
        },
        confirmButton = { TextButton({ done(Math.round(speed * 20) / 20.0) }) { Text("Save", color = C.accent) } },
        dismissButton = {
            Row {
                TextButton({ done(1.0) }) { Text("Normal", color = C.fg) }
                TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Volume…: a song's own volume (quiet unreleased songs), from -12 to +12 dB, kept for it: on the output it's playing
 *  through now (headphones a song is quiet on, so it doesn't blast in the car), or on every output. */
@Composable
private fun VolumeDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val here = Music.outputNow.key
    val first = tracks[0]
    // Where this change goes: this output (its own change, if it has one, or none yet) or every output
    var scope by remember(tracks) { mutableStateOf<String?>(if (Music.gains.saved(first, here) == null && Music.gains.saved(first, null) != null) null else here) }
    var db by remember(tracks, scope) { mutableStateOf((Music.gains.saved(first, scope) ?: 0.0).toFloat()) }
    val close = { ui.volumeFor = null }
    val done = { v: Double -> close(); Music.setGain(tracks, v, scope); ui.afterOption() }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Volume of “${first.title}”" else "Volume of ${tracks.size} songs", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("On ${Music.outputNow.label}", scope == here) { scope = here }
                    Chip("On every output", scope == null) { scope = null }
                }
                Text("%+.1f dB".format(db), style = T.title.copy(color = C.accent))
                Slider(db, { db = Math.round(it * 2) / 2f }, valueRange = -12f..12f, steps = 47,
                    colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                Text((if (scope == null) "Plays this much louder (or quieter) everywhere, unless an output has its own change for it. "
                    else "Plays this much louder (or quieter) only while the sound goes to ${Music.outputNow.label}: the car or the speaker keep " +
                        "their own. ") + "+6 dB is about twice as loud; very loud songs may distort above 0.", style = T.sub)
                if (tracks.size == 1) {   // what else this song has
                    val others = Music.gains.outputsOf(first).filterKeys { it != scope } +
                        (if (scope != null) Music.gains.saved(first, null)?.let { mapOf("" to it) } ?: emptyMap() else emptyMap())
                    if (others.isNotEmpty()) Text("Also: " + others.entries.joinToString(" · ") { (k, v) ->
                        (if (k.isEmpty()) "every output" else Music.eq.outputs[k]?.label?.ifEmpty { null } ?: Music.outLabel(k)) +
                            " %+.1f dB".format(v) }, style = T.sub, modifier = Modifier.padding(top = 6.dp))
                }
            }
        },
        confirmButton = { TextButton({ done(Math.round(db * 2) / 2.0) }) { Text("Save", color = C.accent) } },
        dismissButton = {
            Row {
                TextButton({ done(0.0) }) { Text("Normal", color = C.fg) }
                TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Custom EQ…: a song's own EQ on the output playing now (its Headphones correction, Sound and Boost), used instead of
 *  that output's EQ whenever this song plays there; everywhere else, and every other song, keeps the usual one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongEqDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val E = org.omarchy.music.Eq
    val first = tracks[0]
    val had = Music.songEqs.get(first, Music.outputNow.key)
    val base = had ?: Music.eq.toOutput(Music.outputNow.label)
    var hp by remember(tracks) { mutableStateOf(base.headphones) }
    var preset by remember(tracks) { mutableStateOf(base.preset) }
    val count = base.count
    var bands by remember(tracks) { mutableStateOf(base.bands.takeIf { it.size == count } ?: List(count) { 0.0 }) }
    var boost by remember(tracks) { mutableStateOf(base.boost) }
    val close = { ui.songEqFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Custom EQ for “${first.title}”" else "Custom EQ for ${tracks.size} songs", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("On ${Music.outputNow.label} only: whenever ${if (tracks.size == 1) "this song plays" else "these songs play"} there, " +
                    "this EQ is used instead of the usual one (C EQ lights up red in Now playing). Everywhere else, and every other " +
                    "song, keeps the usual EQ. Bass and treble, dither and the other sound settings stay as they are.", style = T.sub)
                Text("Boost: " + if (boost == 0.0) "off" else "+%.1f dB".format(boost), style = T.title.copy(color = C.accent),
                    modifier = Modifier.padding(top = 10.dp))
                Slider(boost.toFloat(), { boost = Math.round(it * 2) / 2.0 }, valueRange = 0f..E.BOOST_MAX.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                Text("Sound", style = T.time, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    E.presets(Music.eq).forEach { (k, v) ->
                        Chip(v.first, preset == k) { preset = k; E.presetOf(Music.eq, k, count)?.let { bands = it } }
                    }
                }
                E.bandsFor(count).forEachIndexed { i, hz ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(E.label(hz), style = T.time, modifier = Modifier.width(40.dp))
                        Slider(bands[i].toFloat(), { v -> bands = bands.toMutableList().also { it[i] = E.clamp(v.toDouble()) }; preset = "custom" },
                            valueRange = -12f..12f, modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)))
                        Text(E.fmtDb(bands[i]), style = T.time, modifier = Modifier.width(36.dp))
                    }
                }
                Text("Headphones correction", style = T.time, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    E.headphones(Music.eq).forEach { (k, v) -> Chip(v.first, hp == k) { hp = k } }
                }
            }
        },
        confirmButton = { TextButton({
            close()
            Music.setSongEq(tracks, base.copy(on = true, headphones = hp, preset = preset, bands = bands, custom = bands, count = count, boost = boost))
            ui.afterOption()
        }) { Text("Save", color = C.accent) } },
        dismissButton = {
            Row {
                if (tracks.any { Music.songEqs.get(it, Music.outputNow.key) != null })
                    TextButton({ ui.confirm = "Remove the volume you set for ${if (tracks.size == 1) "this song" else "these songs"}?" to { close(); Music.setSongEq(tracks, null); ui.afterOption() } }) { Text("Remove", color = C.red) }
                TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Upgrade…: these songs (none: every song of yours) for Tidal's FLAC where it's better. */
@Composable
private fun UpgradeDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val all = tracks.isEmpty()
    val n = if (all) Music.local.files.size else tracks.size
    var every by remember { mutableStateOf(false) }
    val close = { ui.upgradeFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (!all && n == 1) "Upgrade “${tracks[0].title}”?" else if (all) "Upgrade your $n songs?" else "Upgrade these $n songs?",
            style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text((if (n == 1) "The song is" else "Each song is") + " looked up on Tidal. Where Tidal has it better, the FLAC is downloaded and " +
                    "takes the old file's place: in your playlists and the queue.\n\n" +
                    "• MP3, AAC and other lossy files: replaced with FLAC\n" +
                    "• 16-bit FLAC/WAV: replaced only when Tidal has it in 24-bit\n" +
                    "• 24-bit files, and songs Tidal doesn't have: left as they are (you're asked about the ones kept as good already, at the end)\n\n" +
                    "The old files go to $TRASH" + (if (onPhone) " (it asks you first)" else "") + ", so you can get them back. The new ones go into the music folder " +
                    "the old file was in (" + Music.downloadFolder() + " if it was in none), always as FLAC whatever Download quality is set to. It takes a while: you can keep listening, and Stop it in Settings.",
                    style = T.body)
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Replace every song Tidal has, even ones yours is as good as or better than", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(every, { every = it }, colors = swColors())
                }
            }
        },
        confirmButton = { TextButton({ close(); Music.upgradeSongs(if (all) null else tracks, every); ui.afterOption() }) { Text("Upgrade", color = C.accent) } },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Storage and damaged files: every damaged song, to tick. The ticked ones are got again (new copies put in their
 *  places) or never listed again. None is ticked to start with: a song that was never released can't be got again,
 *  and a search for it can bring another song of that name. */
@Composable
private fun DamagedDialog(ui: Ui) {
    val fc = org.omarchy.music.FileCheck
    val res = fc.result
    val close = { ui.damagedOpen = false }
    if (res == null || res.damaged.isEmpty()) { androidx.compose.runtime.LaunchedEffect(Unit) { close() }; return }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val rows = res.tracks.indices.map { res.tracks[it] to res.damaged[it] }
    val spots = res.spots
    val chosen = rows.map { it.first }.filter { it.id in picked }
    val up = org.omarchy.music.Upgrades
    val again = chosen.filter { up.canGetAgain(it) }
    val unseen = again.filter { it.id !in up.plans }           // ticked, and not looked up yet
    val ready = again.filter { up.plans[it.id] != null }       // ticked, and what it'd be replaced with is shown
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("%,d damaged file%s".format(rows.size, if (rows.size != 1) "s" else ""), style = T.title) },
        text = {
            Column {
                Text("Listen plays a song from a few seconds before where its damage was found, so you can hear it for yourself; a song damaged in several places has one for each (A, B, C…). Tick songs, then choose. Show replacements looks each ticked song up and shows, under it, the very song it would be replaced with " +
                    "(its album, length and quality, and in red what is different from yours); nothing is downloaded yet. Download new copies then gets those, " +
                    "and puts each in the damaged file's place (a file of yours goes to $TRASH only after its new copy is here and you say yes). Never show again keeps " +
                    "the ticked files as they are and leaves them out of every later check: for a song that was never released, which can't be got again.",
                    style = T.sub)
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("Tick all", quiet = true) { picked = rows.map { it.first.id }.toSet() }
                    Pill("Untick all", quiet = true) { picked = emptySet() }
                    // Only these files looked at again: one you replaced yourself, or that has its new copy, leaves the list
                    if (fc.busy == null) Pill("Check these again", quiet = true) { fc.again() } else Text(fc.busy ?: "", style = T.sub)
                    Text("%,d ticked".format(chosen.size), style = T.sub)
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(rows.size) { i ->
                        val (t, d) = rows[i]
                        val on = t.id in picked
                        Row(Modifier.fillMaxWidth().clickable { picked = if (on) picked - t.id else picked + t.id }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(on, { picked = if (it) picked + t.id else picked - t.id })
                            Column(Modifier.weight(1f)) {
                                Text(t.title + " – " + t.artist, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(d.first.substringBefore("  (") + ": " + d.second, style = T.sub, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                // Damaged in several places: one to listen to each (A, B, C…), each from a few seconds before it
                                val places = spots.getOrElse(i) { emptyList() }
                                if (places.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Listen:", style = T.sub)
                                    places.forEachIndexed { k, s ->
                                        Pill((if (k < 26) ('A' + k).toString() else (k + 1).toString()) + " · " + org.omarchy.music.fmtTime(s), quiet = true) {
                                            val from = fc.listen(t, s)
                                            Music.toast(if (from > 0) "Playing from ${org.omarchy.music.fmtTime(from)}: the damage is a few seconds on" else "Playing it from the start")
                                        }
                                    }
                                }
                                // What it would be replaced with, once looked up (Show replacements)
                                if (t.id in up.plans) up.plans[t.id].let { p ->
                                    if (p == null) Text("→ Not found to download again: it is left as it is", style = T.sub.copy(color = C.red))
                                    else {
                                        Text("→ " + p.track.title + " – " + p.track.artist + " · " + p.info, style = T.sub.copy(color = C.accent), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (p.differs.isNotEmpty()) Text("Different from yours: " + p.differs.joinToString(", "), style = T.sub.copy(color = C.red))
                                    }
                                }
                            }
                            // Hear it for yourself: played from a few seconds before where the damage was found
                            val at = spots.getOrElse(i) { emptyList() }
                            if (at.size <= 1) Pill("Listen", quiet = true) {
                                val from = fc.listen(t, at.firstOrNull())
                                Music.toast(if (from > 0) "Playing from ${org.omarchy.music.fmtTime(from)}: the damage is a few seconds on" else "Playing it from the start")
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                    if (chosen.isNotEmpty()) Pill("Never show again (%,d)".format(chosen.size), quiet = true) {
                        fc.leaveOut(chosen); picked = emptySet()
                        Music.toast("%,d left as %s, and out of later checks".format(chosen.size, if (chosen.size != 1) "they are" else "it is"))
                    }
                    if (up.planning != null) Text(up.planning ?: "", style = T.sub)
                    else if (unseen.isNotEmpty()) Pill("Show replacements (%,d)".format(unseen.size)) { up.plan(unseen) }
                    else if (ready.isNotEmpty() && Music.upgrading == null) Pill("Download new copies (%,d)…".format(ready.size)) {
                        val odd = ready.count { up.plans[it.id]?.differs?.isNotEmpty() == true }
                        ui.confirm = ("Download %,d damaged song%s again and put the new cop%s in place of the damaged file%s? ".format(
                            ready.size, if (ready.size != 1) "s" else "", if (ready.size != 1) "ies" else "y", if (ready.size != 1) "s" else "") +
                            (if (odd > 0) "%,d of them %s different from yours in some way (in red in the list): untick any you don't want. ".format(odd, if (odd != 1) "are" else "is") else "") +
                            "Only the songs you ticked, each replaced with the song shown under it. Your playlists, favorites and plays stay with each song. " +
                            "A damaged file is only removed after its new copy is here: one the app downloaded is replaced straight away, one of your own files goes to the bin when you say yes.") to
                            { close(); up.damaged(ready, ready.mapNotNull { t -> up.plans[t.id]?.let { t.id to it.match } }.toMap()) }
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Close", color = C.muted) } })
}

/** After Upgrade: the songs it left because yours are as good or better. Replace them anyway? */
@Composable
private fun UpgradeKeptDialog(kept: List<Pair<org.omarchy.music.Track, String>>) {
    val close = { Music.upgradeKept = null }
    val n = kept.size
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("$n song${if (n != 1) "s" else ""} kept as ${if (n != 1) "they are" else "it is"}", style = T.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(if (n != 1) "Yours are as good as Tidal's or better, so they weren't replaced:" else "Yours is as good as Tidal's or better, so it wasn't replaced:",
                    style = T.body)
                kept.take(8).forEach { (t, why) -> Text("• ${t.title} — ${t.artist}\n   $why", style = T.sub, modifier = Modifier.padding(top = 4.dp)) }
                if (n > 8) Text("…and ${n - 8} more", style = T.sub)
                Text("Replace them with Tidal's anyway? The new copies may be lower quality than yours (yours go to $TRASH).",
                    style = T.body, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton({ close(); Music.upgradeSongs(kept.map { it.first }, force = true) }) { Text("Replace anyway", color = C.red) } },
        dismissButton = { TextButton(close) { Text("Keep mine", color = C.muted) } })
}

/** Before downloading songs you may have: which ones, what you have of them, and for each one its own answer (6.0.2):
 *  keep both, replace yours, or leave it out. The chips at the top answer for all of them at once. */
@Composable
private fun DupeDownloadDialog(new: List<org.omarchy.music.Track>, dupes: List<Pair<org.omarchy.music.Track, List<org.omarchy.music.Track>>>) {
    val R = org.omarchy.music.DupeChoiceRules
    val n = dupes.size
    val choices = remember(dupes) { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val ids = remember(dupes) { dupes.map { it.first.id }.toSet() }
    val asked = remember(new) { new.map { it.id } }
    AlertDialog(onDismissRequest = { Music.answerDupes("cancel") }, containerColor = C.light,
        title = { Text(if (n == 1) "You may have this song already" else "You may have $n of these songs already", style = T.title) },
        text = {
            Column {
                Text("These look like the same song (the name, artist or album match closely). Pick for each: Keep both downloads it and keeps yours; " +
                    "Replace mine downloads it and puts your old copy in $TRASH; Leave out doesn't download it." +
                    (if (new.size > n) " The ${new.size - n} you haven't got ${if (new.size - n == 1) "is" else "are"} downloaded either way." else ""),
                    style = T.sub)
                if (n > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("All:", style = T.sub)
                    R.ALL.forEach { (k, l) -> Chip(l, ids.all { R.of(choices, it) == k }) { ids.forEach { choices[it] = k } } }
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(max = 340.dp)) {
                    items(dupes.size, key = { dupes[it].first.id }) { i ->
                        val (t, copies) = dupes[i]
                        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("“${t.title}” — ${t.artist}" + (if (t.album.isNotEmpty()) " (${t.album})" else ""), style = T.body)
                            copies.take(3).forEach { c ->
                                Text("you have: ${c.title} — ${c.artist}" + (if (c.album.isNotEmpty()) " (${c.album})" else "") +
                                    "\n   " + listOf(Music.copyInfo(c), org.omarchy.music.fmtTime(c.duration), Music.whereIs(c)).filter { it.isNotEmpty() }.joinToString(" · "),
                                    style = T.sub)
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                R.ALL.forEach { (k, l) -> Chip(l, R.of(choices, t.id) == k) { choices[t.id] = k } }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ Music.answerDupesEach(choices.toMap()) }) { Text(R.said(asked, ids, choices), color = C.accent) } },
        dismissButton = { TextButton({ Music.answerDupes("cancel") }) { Text("Cancel", color = C.muted) } })
}

/** Songs by several artists being downloaded (Settings › Your files › One main artist for downloads): which one each goes
 *  under. One answer for all the songs credited the same way; a tap answers. */
@Composable
private fun OneArtistDialog() {
    val O = org.omarchy.music.OneArtist
    val groups = org.omarchy.music.OneArtistRules.grouped(O.asks) { it.credit }
    // (only its buttons close it: a stray tap beside it would leave every song as it is)
    AlertDialog(onDismissRequest = {}, containerColor = C.light,
        title = { Text("Which artist?", style = T.title) },
        text = {
            Column {
                Text((if (O.asks.size == 1) "This song is" else "These songs are") + " by several artists. Tap the one to put " + (if (O.asks.size == 1) "it" else "them") +
                    " under: their name alone goes into the artist and the album artist. The download goes on meanwhile.", style = T.sub)
                androidx.compose.foundation.lazy.LazyColumn(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(max = 360.dp)) {
                    items(groups.size, key = { groups[it].first }) { i ->
                        val (credit, songs) = groups[i]
                        Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                            Text(songs.take(3).joinToString(", ") { "“${it.song.title}”" } + (if (songs.size > 3) " and ${songs.size - 3} more" else ""), style = T.body)
                            Text(credit, style = T.sub)
                            org.omarchy.music.OneArtistRules.names(credit).forEach { name ->
                                Row(Modifier.padding(top = 5.dp)) { Pill(name) { O.answer(credit, name) } }
                            }
                            Row(Modifier.padding(top = 5.dp)) { Pill("Leave as it is", quiet = true) { O.answer(credit, "") } }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton({ groups.forEach { O.answer(it.first, "") } }) { Text(if (groups.size > 1) "Leave them all as they are" else "Cancel", color = C.muted) } })
}

/** Your files Android is asked to put in its trash (Upgrade, Replace, Duplicates): it asks you, then they go. */
@Composable
private fun Trasher() {
    var asked by remember { mutableStateOf<Music.TrashJob?>(null) }
    val ask = rememberFileRemoval(trash = true) { ok ->
        val job = asked
        asked = null
        if (job != null) Music.trashed(job, ok)
    }
    val job = Music.trashJob
    LaunchedEffect(job) {
        if (job == null || asked != null) return@LaunchedEffect
        val uris = job.tracks.mapNotNull { Music.phoneFile(it) }
        if (uris.isEmpty() || !canRemoveFiles) Music.trashed(job, false)
        else { asked = job; ask(uris) }
    }
}

/** A file of yours deleted while it played, where Android has to ask first: asked once another song is on and the app is
 *  on the screen ([org.omarchy.music.DeletingSongs.later]). */
@Composable
private fun LaterDeleter() {
    var asked by remember { mutableStateOf<List<org.omarchy.music.DeleteLaterRules.Item>>(emptyList()) }
    val ask = rememberFileRemoval(trash = false) { ok ->
        val job = asked
        asked = emptyList()
        if (job.isNotEmpty()) org.omarchy.music.DeletingSongs.answered(job, ok)
    }
    val job = org.omarchy.music.DeletingSongs.toAsk
    LaunchedEffect(job) {
        if (job.isEmpty() || asked.isNotEmpty() || !canRemoveFiles) return@LaunchedEffect
        org.omarchy.music.AppVisible.awaitShown()
        val uris = job.mapNotNull { Music.phoneFile(it.track) }
        if (uris.isNotEmpty()) { asked = job; ask(uris) }
    }
}

/** Export: a playlist as an .m3u8 file, where you pick. */
@Composable
private fun Exporter(ui: Ui) {
    var pending by remember { mutableStateOf<List<org.omarchy.music.Track>?>(null) }
    val save = rememberSaveFile("audio/x-mpegurl") { uri ->
        val t = pending
        pending = null
        if (uri != null && t != null) Music.exportM3u8(uri, t)
    }
    val job = ui.exportFor
    LaunchedEffect(job) {
        if (job == null) return@LaunchedEffect
        ui.exportFor = null
        pending = job.second
        save.launch(org.omarchy.music.pathPart(job.first, "Playlist") + ".m3u8")
    }
}

/** Delete: are you sure? Downloads go at once; the phone's own songs (other apps' files) only once
 *  Android asks too and you say yes there. (9.0.3, the owner's) It asks whether the songs leave your playlists,
 *  favorites and library too; if not, only the files go and the songs stream in the same places. */
@Composable
private fun DeleteDialog(ui: Ui) {
    var phone by remember { mutableStateOf<List<org.omarchy.music.Track>>(emptyList()) }
    var everywhere by remember { mutableStateOf(false) }
    val ask = rememberFileRemoval(trash = !onPhone) { ok ->   // the PC's go to the Recycle Bin, as the Python app's
        // (the PC: when one of them couldn't go, the ones that did are still said to be gone)
        Music.phoneFilesDeleted(if (ok) phone else if (onPhone) emptyList() else phone.filter { t -> t.file?.let { !java.io.File(it).exists() } == true }, everywhere)
        if (!ok && !onPhone) Music.toast("Some files couldn't be deleted: they're still there")
        phone = emptyList()
    }
    val tracks = ui.deleteFor ?: return
    val downloads = tracks.filter { Music.lib.has(it.id) }
    val files = tracks.filter { Music.phoneFile(it) != null }
    val n = downloads.size + files.size
    val playingNow = Music.current()?.id
    val close = { ui.deleteFor = null }
    // A few files: looked for on your streaming service now, so you know before you delete them
    var found by remember(tracks) { mutableStateOf("") }
    LaunchedEffect(tracks) {
        if (files.isEmpty() || files.size > 25) return@LaunchedEffect
        found = if (files.size == 1) "Looking for it to stream…" else "Looking for them to stream…"
        val seen = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { files.map { it.title to org.omarchy.music.StreamInstead.find(it) } }
        found = org.omarchy.music.StreamInsteadRules.foundText(files.size, seen.count { it.second?.track != null },
            seen.filter { it.second != null && it.second?.track == null }.map { it.first }, seen.firstNotNullOfOrNull { it.second?.from?.ifEmpty { null } } ?: "")
    }
    fun delete(all: Boolean) {
        close(); ui.afterOption()
        everywhere = all
        Music.deleteDownloads(downloads, all)
        val playing = Music.current()?.id
        val todo = files.filter { it.id != playing }
        files.firstOrNull { it.id == playing }?.let { org.omarchy.music.DeletingSongs.later(it, all) }   // once another song is on
        if (todo.isNotEmpty() && canRemoveFiles) {
            phone = todo
            ask(todo.mapNotNull { Music.phoneFile(it) })
        }
    }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (n == 1) "Delete “${(downloads + files)[0].title}”?" else "Delete $n songs?", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Text(listOfNotNull(
                if (downloads.isNotEmpty()) "${if (n == 1) "Its" else "${downloads.size}"} downloaded file${if (downloads.size > 1) "s" else ""} will be deleted for good (you can download ${if (downloads.size > 1) "them" else "it"} again)." else null,
                if (files.isNotEmpty()) "${if (n == 1) "Its file" else "${files.size} files"} on the $DEVICE will be deleted" + if (!onPhone) " (into the Recycle Bin)." else if (Music.canWriteOwnFiles() && files.all { it.id == playingNow }) "." else ": Android asks you once more." else null,
                if (playingNow != null && (downloads + files).any { it.id == playingNow }) (if (n == 1) "It's playing now, so it goes" else "The one playing now goes") + " as soon as you switch songs." else null,
                (tracks.size - n).takeIf { it > 0 }?.let { left ->
                    if (left == 1) "1 of the songs you picked has no file here: it stays." else "$left of the songs you picked have no file here: they stay."
                },
                if (n > 0) org.omarchy.music.StreamInsteadRules.question(n) else null,
                found.ifEmpty { null },
            ).joinToString("\n\n"), style = T.body)
        },
        confirmButton = {
            TextButton({ delete(true) }, enabled = n > 0) { Text("Yes, remove from all", color = C.red) }
            TextButton({ delete(false) }, enabled = n > 0) { Text(if (n == 1) "No, stream it instead" else "No, stream them instead", color = C.accent) }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** (9.0.5, the owner's) Other device's songs › Delete from the other device: are you sure, and whether they leave your
 *  playlists, favorites and library too (as Delete permanently… asks). */
@Composable
private fun DeleteThereDialog(ui: Ui) {
    val tracks = ui.deleteThereFor ?: return
    val R = org.omarchy.music.SongDeleteRules
    val other = org.omarchy.music.SongCopy.other
    val close = { ui.deleteThereFor = null }
    fun delete(everywhere: Boolean) { close(); ui.stopSelecting(); org.omarchy.music.SongDeletes.ask(tracks, everywhere) }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(R.question(tracks.size, tracks.firstOrNull()?.title.orEmpty(), other), style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = { Text(R.warning(tracks.size, other), style = T.body) },
        confirmButton = {
            TextButton({ delete(true) }) { Text("Yes, remove from all", color = C.red) }
            TextButton({ delete(false) }) { Text(if (tracks.size == 1) "No, stream it instead" else "No, stream them instead", color = C.accent) }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** Edit tags…: the downloaded FLACs' tags. With several songs, a field they disagree on is left
 *  as it is in each unless you type in it. */
@Composable
private fun TagsDialog(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val songs = remember(tracks) { tracks.filter { org.omarchy.music.Tags.editableAny(it) != null } }
    var have by remember { mutableStateOf<Map<String, String?>?>(null) }
    val typed = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    LaunchedEffect(songs) {
        Music.bg({ org.omarchy.music.Tags.read(Music.ctx, songs.mapNotNull { org.omarchy.music.Tags.editableAny(it) }) }) { h, _ -> have = h ?: emptyMap() }
    }
    val close = { ui.editTagsFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (songs.size == 1) "Edit tags" else "Edit tags · ${songs.size} songs", style = T.title) },
        text = {
            val h = have
            if (h == null) Text("Reading the tags…", style = T.sub)
            else LazyColumn {
                if (songs.size < tracks.size) item {
                    Text("Only songs downloaded here can be edited: ${tracks.size - songs.size} of them are left out.", style = T.sub,
                        modifier = Modifier.padding(bottom = 6.dp))
                }
                items(org.omarchy.music.Tags.FIELDS.size) { i ->
                    val (k, label) = org.omarchy.music.Tags.FIELDS[i]
                    Text(label, style = T.sub, modifier = Modifier.padding(top = 4.dp))
                    Field(typed[k] ?: h[k] ?: "", if (h.containsKey(k) && h[k] == null) "Several (left as they are)" else "") { typed[k] = it }
                }
            }
        },
        confirmButton = {
            TextButton({ close(); Music.editTags(songs, org.omarchy.music.TagEdits.withAlbumArtist(songs, typed.toMap(), have.orEmpty())); ui.afterOption() }, enabled = have != null) {
                Text("Save", color = C.accent)
            }
        },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

@Composable
private fun NameDialog(title: String, start: String, dismiss: () -> Unit, done: (String) -> Unit) {
    var name by remember { mutableStateOf(start) }
    AlertDialog(onDismissRequest = dismiss, containerColor = C.light, title = { Text(title, style = T.title) },
        text = { Field(name, "Name") { name = it } },
        confirmButton = { TextButton({ if (name.isNotBlank()) done(name.trim()) }) { Text("OK", color = C.accent) } },
        dismissButton = { TextButton(dismiss) { Text("Cancel", color = C.muted) } })
}

/** (8.4.25, the owner's) Settings › Remote & sync › Synced downloads: what the last Sync or Compare songs brought over
 *  (each device's downloads, which the other downloads from the streaming service), from where to where, and when; the
 *  songs themselves in the ⓘ. Each new Sync puts it back to what that one did (0 when nothing came). */
@Composable
private fun SyncedDownloadsLine() {
    val v = org.omarchy.music.DownloadSync.version
    val l = remember(v) { runCatching { org.omarchy.music.DownloadSync.last() }.getOrNull() }
    val here = "this $DEVICE"
    val text = org.omarchy.music.DownloadSyncRules.line(l?.came ?: 0, l?.from.orEmpty(),
        l?.at?.takeIf { it > 0 }?.let { org.omarchy.music.Sync.ago(it) } ?: "", l?.went ?: -1, here)
    val more = listOfNotNull(
        l?.titles?.takeIf { it.isNotEmpty() }?.let { "Came to $here from ${l.from}:\n" + it.joinToString("\n") { t -> "•  $t" } },
        l?.wentTitles?.takeIf { it.isNotEmpty() }?.let { "Went from $here to ${l.from}:\n" + it.joinToString("\n") { t -> "•  $t" } }
    ).joinToString("\n\n")
    Line("Synced downloads", text, ok = true, more = more) {}
}

/** Settings › Remote & sync: the songs your other device has that this one hasn't (counted at the last Sync), and the
 *  way to the checklist of them. */
@Composable
private fun OtherDeviceSongsLine(ui: Ui) {
    val dev = org.omarchy.music.LibraryMatch.from
    val lacking by androidx.compose.runtime.produceState<List<org.omarchy.music.Track>?>(null, Music.musicVersion, Music.savedVersion, org.omarchy.music.LibraryMatch.at) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { org.omarchy.music.LibraryMatch.missing() }.getOrNull() }
    }
    // (8.2.1) why the two song counts can differ with nothing missing: said in the ⓘ, with each device's numbers
    val tallied by androidx.compose.runtime.produceState("" to "", Music.musicVersion, Music.savedVersion, org.omarchy.music.LibraryMatch.at) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { org.omarchy.music.LibraryMatch.tally() }.getOrDefault("" to "") }
    }
    val tally = tallied.second
    val count = lacking?.size
    Line("Other device's songs", when {
        dev.isEmpty() -> "Sync once, or tap Compare songs, to start"
        count == null -> "Counting what $dev has that this $DEVICE hasn't…"
        else -> org.omarchy.music.LibraryMatchRules.heading(count, dev) + ", as of the last Sync or Compare songs" +
            org.omarchy.music.LibraryMatch.at.let { a -> if (a > 0) " (" + org.omarchy.music.Sync.ago(a) + ")" else "" } +
            (if (tallied.first.isNotEmpty()) ". " + tallied.first else "")
    }, ok = dev.isNotEmpty() && count == 0, more = tally) {
        // (8.2) Compare songs: the two lists of songs alone, without a whole Sync
        val s = org.omarchy.music.Sync
        Pill(if (s.busy != null || s.songsWaiting) "Comparing…" else "Compare songs", quiet = true) {
            if (s.busy != null || s.songsWaiting) Music.toast("Already at it…")
            else if (onPhone) s.songsNow()
            else { s.askSongs(); Music.toast("Asking the phone for its songs: open Radon Player on it (on the same network)") }
        }
        Spacer(Modifier.width(6.dp))
        if (dev.isNotEmpty()) Pill(if ((count ?: 0) > 0) "Review %,d…".format(count) else "Review…", quiet = (count ?: 0) == 0) {
            ui.sheet = null
            goTo(ui, "music", "theirs")
        }
        // (8.4.3, the owner's) this device's second copies, each to play (with a seek bar) and keep or remove
        Spacer(Modifier.width(6.dp))
        Pill("Songs here twice…", quiet = true) { ui.sheet = null; goTo(ui, "music", "twice") }
        // (8.4.25, the owner's) the songs you left out, to see and bring back
        if (org.omarchy.music.LibraryMatch.leftOutCount > 0) { Spacer(Modifier.width(6.dp)); LeftOutButton() }
    }
    // The first few of them, right here (Review… has them all, to tick and copy)
    val some = lacking.orEmpty()
    if (dev.isNotEmpty() && some.isNotEmpty()) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        some.take(8).forEach { t -> Text("${t.title} · ${t.artist}", style = T.sub, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
        if (some.size > 8) Text("…and %,d more: tap Review".format(some.size - 8), style = T.sub.copy(color = C.accent))
    }
}

/** Settings › Remote & sync › Copy the file from your other device: Other device's songs are always copied, each one's
 *  own file from the other device (never downloaded from streaming); what it takes, and how a copy is going. */
@Composable
private fun CopyFromOtherLine() {
    val copy = org.omarchy.music.SongCopy
    // (in Favorite settings only when starred)
    if (leftOutHere("Copy the file from your other device")) return
    Line("Copy the file from your other device", "", ok = true) {}
    if (copy.busy) Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(copy.note, style = T.sub.copy(color = C.accent), modifier = Modifier.weight(1f, fill = false))
        Pill("Stop", quiet = true) { copy.cancel() }
    }
}

/** Settings › Remote & sync › Playlists that sync: every playlist with a switch. The ones switched on are kept the same
 *  on the phone and the PC by Sync; the rest stay each device's own. Listen later and the discovery playlists are here
 *  too (a discovery playlist with its discovered one, as the pair they are). */
@Composable
private fun SyncedPlaylistsLines() {
    val v = Music.musicVersion
    var open by remember { mutableStateOf(false) }
    val later = remember(v) { org.omarchy.music.ListenLater.playlist() }
    val plain = remember(v) { Music.lists.all().filter { it.discovery == null && it.id != later?.id }.sortedBy { it.name.lowercase() } }
    val pairs = remember(v) { Music.discoveryLists() }
    val n = plain.count { it.synced == true } + (if (later?.synced == true) 1 else 0) + pairs.count { it.second?.synced == true || it.third?.synced == true }
    val byItself = org.omarchy.music.Prefs.on(org.omarchy.music.SyncPlaylists.AUTO_SYNC)
    Line("Playlists that sync", "",
        ok = n > 0, note = org.omarchy.music.SyncPlaylists.said(n),
        more = org.omarchy.music.SyncPlaylists.notice(byItself) + (if (byItself) "" else ". Until the first Sync after a playlist is switched on, nothing of it has crossed at all")) {
        Pill(if (open) "Hide" else "Choose…", quiet = open) { open = !open }
    }
    if (!open) return
    fun songs(k: Int) = "%,d song%s".format(k, if (k != 1) "s" else "")
    Row(Modifier.padding(start = 8.dp, bottom = 4.dp)) { Pill("Switch them all on", quiet = true) { org.omarchy.music.YourPlaylists.syncAll() } }
    SyncedRow("Listen later", if (later == null) "nothing on it yet" else songs(later.tracks.size), later?.synced == true) { org.omarchy.music.ListenLater.setSynced(it) }
    plain.forEach { p ->
        SyncedRow(p.name, if (p.smart != null) "smart playlist" else songs(p.tracks.size), p.synced == true) { Music.setPlaylistSynced(p.id, it) }
    }
    pairs.forEach { (artist, disc, done) ->
        val id = (disc ?: done)?.id
        if (id != null) SyncedRow("$artist: discovery", songs(disc?.tracks?.size ?: 0) + " to hear, " + songs(done?.tracks?.size ?: 0) + " discovered",
            disc?.synced == true || done?.synced == true) { Music.setPlaylistSynced(id, it) }
    }
    if (plain.isEmpty() && pairs.isEmpty()) Text("You have no other playlists yet", style = T.sub, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
}

/** Settings › Remote & sync › Auto playlist sync: the synced playlists sync by themselves when the two apps meet. */
@Composable
private fun AutoPlaylistSyncLine() {
    val s = org.omarchy.music.Sync
    val on = org.omarchy.music.Prefs.on(org.omarchy.music.SyncPlaylists.AUTO_SYNC)
    val v = Music.musicVersion
    Line("Auto playlist sync", "",
        on, note = if (s.autoAt > 0) "Playlists and favorites last synced by themselves ${s.ago(s.autoAt)}" else "") {
        Switch(on, { org.omarchy.music.Prefs.set(org.omarchy.music.SyncPlaylists.AUTO_SYNC, it); Music.musicVersion++; if (it) s.soon() }, colors = swColors())
    }
}

/** Settings › Remote & sync › Send a playlist: a copy of one playlist made on the other device, once. Not a sync. */
@Composable
private fun SendPlaylistLines() {
    val ps = org.omarchy.music.PlaylistSend
    val other = if (onPhone) "PC" else "phone"
    val v = Music.musicVersion
    var open by remember { mutableStateOf(false) }
    var showMissing by remember { mutableStateOf(false) }
    Line("Send a playlist to the $other", if (ps.canSend) "" else "Pair the two first", false, note = ps.last,
        infoKey = "Send a playlist to your other device") {
        if (ps.canSend) Pill(if (open) "Hide" else "Choose…", quiet = open) { open = !open }
    }
    val missing = ps.lastMissing
    if (missing.isNotEmpty()) {
        Row(Modifier.padding(start = 8.dp, bottom = 4.dp)) {
            Pill(if (showMissing) "Hide the songs left out" else "Show the %,d left out".format(missing.lines().size), quiet = true) { showMissing = !showMissing }
        }
        if (showMissing) Text(missing, style = T.sub, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
    }
    if (!open || !ps.canSend) return
    val later = remember(v) { org.omarchy.music.ListenLater.playlist() }
    val all = remember(v) { Music.lists.all().filter { it.smart == null } }
    fun songs(k: Int) = "%,d song%s".format(k, if (k != 1) "s" else "")
    (listOfNotNull(later) + all.filter { it.discovery == null && it.id != later?.id }.sortedBy { it.name.lowercase() } + all.filter { it.discovery != null }).forEach { p ->
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(p.name, style = T.body, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(songs(p.tracks.size), style = T.sub)
            }
            Pill("Send", quiet = true) { ps.send(p) }
        }
    }
}

@Composable
private fun SyncedRow(name: String, sub: String, on: Boolean, set: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(name, style = T.body, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, style = T.sub)
        }
        Switch(on, set, colors = swColors())
    }

/** Settings › Personalization › Shuffle and custom playlists (8.2): Presets by time of day, Personalization shuffle (presets,
 *  scenes, energy scenes or all of them; your favourites or your playlists; every few minutes or every song) and your
 *  playlists of presets and scenes. */
@Composable
private fun ShufflePlaylistLines(ui: Ui) {
    val L = org.omarchy.music.LookListRules
    LookLists.version
    // By time of day: a preset, a scene or a playlist for the morning, the day, the evening and the night
    var byTime by remember(MyPresets.applied) { mutableStateOf(MyPresets.todOn()) }   // (turned off by the shuffle: shown so)
    val applied = MyPresets.applied
    val TD = org.omarchy.music.TimeOfDayRules
    val partNow = TD.part(java.time.LocalDateTime.now().hour)
    val listNow = MyPresets.todList()
    Line("Presets, scenes and playlists by time of day", "", byTime,
        note = if (!byTime) "" else if (listNow != null) "Now (${TD.label(partNow).substringBefore(" (").lowercase()}): going through your playlist “${listNow.name}”, a new one ${L.everyWords(LookLists.every())}" else "") {
        Switch(byTime, { byTime = it; MyPresets.setTod(it) }, colors = swColors())
    }
    if (byTime) {
        // (8.2) each part of the day: a preset, a scene, an energy scene, or one of your playlists to go through
        val lists0 = LookLists.all()
        val scenes = remember(SceneBook.version, applied) { SceneBook.rowsOf(false) }
        val energies = remember(SceneBook.version, applied) { SceneBook.rowsOf(true) }
        val sceneGroup = remember(scenes, energies) { scenes.associate { TD.scene(it.key) to ("Scenes" to it.colour) } + energies.associate { TD.scene(it.key) to ("Energy scenes" to it.colour) } }
        val options = listOf("" to "No change") + lists0.map { TD.list(it.id) to it.name + "   " + it.items.size } +
            Favs.sorted(Favs.PRESETS, MyPresets.all().map { it.key to MyPresets.label(it) }) +
            scenes.map { TD.scene(it.key) to it.label } + energies.map { TD.scene(it.key) to it.label }
        TD.PARTS.forEach { (part, _, _) ->
            var picked by remember(part, applied) { mutableStateOf(MyPresets.todPreset(part)) }
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(TD.label(part), style = T.body, modifier = Modifier.weight(1f))
                ChoicePill(options, picked,
                    group = { k -> when (TD.kind(k)) { TD.LIST_KIND -> "Custom playlists"; TD.SCENE_KIND -> sceneGroup[k]?.first ?: "Scenes"; "" -> "No change"; else -> MenuGroups.preset(k) } },
                    subgroup = { k -> if (TD.kind(k) == TD.SCENE_KIND) sceneGroup[k]?.second.orEmpty() else "" },
                    always = listOf("Custom playlists"), notFavSkip = setOf("No change", "Custom playlists", "Scenes", "Energy scenes"),
                    preview = { k -> when (TD.kind(k)) { TD.PRESET_KIND -> PresetPreview(k); TD.SCENE_KIND -> ScenePreviewOf(TD.keyOf(k)); else -> Unit } },
                    editor = { k, done -> SceneEditInline(TD.keyOf(k), done) }, favKind = Favs.PRESETS) { picked = it; MyPresets.setTodPreset(part, it) }
            }
        }
    }
    var on by remember(MyPresets.applied) { mutableStateOf(MyPresets.shuffleOn()) }
    val kind = LookLists.kind(); val every = LookLists.every(); val from = LookLists.from(); val lists = LookLists.all()
    Line("Personalization shuffle", "", on, note = if (!on) "" else LookLists.note()) {
        Switch(on, { on = it; MyPresets.setShuffle(it) }, colors = swColors())
    }
    // What it goes through, how often, and from where (shown with it off too, to set it up before it starts)
    Line("What it shuffles", "", false) {
        ChoicePill(L.KINDS, kind) { LookLists.setKind(it) }
    }
    Line("Change every", "", false) {
        ChoicePill(L.EVERYS, every) { LookLists.setEvery(it) }
    }
    Line("Shuffle from", "", false, note = if (from.isEmpty()) "Your favourites (★) of the kind picked above" else "Your playlist${if (from.size != 1) "s" else ""}: " + from.joinToString(", ") { it.name }) {
        ChoicePill(listOf("" to "Favourites (★)") + lists.map { it.id to it.name + "   " + it.items.size }, "", chosen = if (from.isEmpty()) setOf("") else from.map { it.id }.toSet()) { k ->
            val now = from.map { it.id }
            LookLists.setFrom(if (k.isEmpty()) emptyList() else if (k in now) now - k else now + k)
        }
    }
    // What the shuffle leaves alone: each kind of choice a preset holds (each dropdown of this tab) can be left out,
    // so it stays as you set it while the rest changes (shuffle the visualizers, keep your look)
    if (on) {
        var skip by remember { mutableStateOf(MyPresets.shuffleSkip()) }
        Line("Leave out of the shuffle", "",
            skip.isNotEmpty(), note = org.omarchy.music.PresetShuffleRules.note(skip)) {}
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            org.omarchy.music.PresetShuffleRules.PARTS.forEach { (k, label) ->
                Chip(if (k in skip) "✕ $label" else label, k in skip) { MyPresets.toggleShuffleSkip(k); skip = MyPresets.shuffleSkip() }
            }
        }
    }
    // Your playlists of presets and scenes: made here, filled from the presets menu and the scenes' Preview
    Line("Custom playlists", "", lists.isNotEmpty(),
        note = if (lists.isEmpty()) "None yet. Make one, then right-click a preset or a scene (on the phone: its ⋯) and choose Add to a playlist…" else "") {
        Pill("New…") { ui.askName = Triple("Name the playlist", "My playlist ${lists.size + 1}") { n: String -> LookLists.create(n)?.let { Music.toast("“${it.name}” made: add presets and scenes to it from their menus (Add to a playlist…)") }; Unit } }
    }
    var openList by remember { mutableStateOf<String?>(null) }
    lists.forEach { p -> androidx.compose.runtime.key(p.id) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text((if (openList == p.id) "▾  " else "▸  ") + p.name + "   " + p.items.size, style = T.body, maxLines = 2,
                modifier = Modifier.weight(1f).clip(R.card).clickable { openList = if (openList == p.id) null else p.id }.padding(vertical = 10.dp, horizontal = 4.dp))
            Pill("Rename", quiet = true) { ui.askName = Triple("Rename the playlist", p.name) { n: String -> LookLists.rename(p.id, n) } }
            Pill("Delete", quiet = true) { ui.confirm = "Delete the playlist “${p.name}”? The presets and scenes in it stay where they are; only the playlist goes." to { LookLists.delete(p.id) } }
        }
        if (openList == p.id) {
            if (p.items.isEmpty()) Text("Nothing in it yet. In Personalization presets or in the scenes' Preview, right-click one (on the phone: its ⋯) and choose Add to a playlist…, or Select several and add them together.",
                style = T.sub, modifier = Modifier.padding(start = 28.dp, end = 8.dp, bottom = 6.dp))
            p.items.forEach { item -> androidx.compose.runtime.key(item) {
                Row(Modifier.fillMaxWidth().padding(start = 28.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(LookLists.label(item), style = T.body, maxLines = 2, modifier = Modifier.weight(1f))
                    Pill("Put on", quiet = true) { if (!LookLists.putOn(item)) Music.toast("It is gone: take it out of the playlist with ✕") }
                    Pill("✕", quiet = true) { LookLists.remove(p.id, item) }
                }
            } }
        }
    } }
    // (a scene kept on from here: said, with the way back)
    CoverScene.pinVersion
    if (CoverScene.pinRgb() != null) Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("A scene is on as its preview shows it (“${CoverScene.now?.name.orEmpty()}”): its own colour, not the cover's. Scenes from the cover is off while it is.", style = T.sub, modifier = Modifier.weight(1f))
        Pill("Let it go", quiet = true) { CoverScene.unpin(); Music.applyLook(); MyPresets.applied++ }
    }
}

/** Settings › Personalization › Now playing's visualizer: what presets leave as you set it. */
@Composable
private fun PresetVisKeepLines() {
    // Presets and your visualizers: a preset (picked, shuffled, by the time of day, or a scene from the cover) leaves
    // Now playing's middle one, its bottom one, or both as you set them
    val VR = org.omarchy.music.PresetVisRules
    var keepM by remember { mutableStateOf(org.omarchy.music.Prefs.on(VR.KEEP_MIDDLE)) }
    var keepB by remember { mutableStateOf(org.omarchy.music.Prefs.on(VR.KEEP_BOTTOM)) }
    Line("Presets leave my middle visualizer", "", keepM,
        note = if (keepM && keepB) "Presets change no visualizer: just the look, theme, effects and the rest" else "") {
        Switch(keepM, { keepM = it; org.omarchy.music.Prefs.set(VR.KEEP_MIDDLE, it); MyPresets.applied++ }, colors = swColors())
    }
    Line("Presets leave my bottom visualizer", "", keepB) {
        Switch(keepB, { keepB = it; org.omarchy.music.Prefs.set(VR.KEEP_BOTTOM, it); MyPresets.applied++ }, colors = swColors())
    }
}

/** Settings › Personalization: the presets menu and Save. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetLines(ui: Ui) {
    val presets = MyPresets.all()
    val editing = MyPresets.editing?.let { MyPresets.of(it) }
    Line("Personalization presets", "", false,
        note = if (presets.isEmpty()) "None yet: set the tab up the way you like it, then Save" else "") {
        if (presets.isNotEmpty()) {
            // The one that matches what's picked now, if one does
            val current = MyPresets.current(presets)?.key.orEmpty()
            val opts = Favs.sorted(Favs.PRESETS, presets.map { it.key to MyPresets.label(it) })
            ChoicePill(if (current.isEmpty()) listOf("" to "Pick one") + opts else opts, current, group = { MenuGroups.preset(it) },
                always = listOf(MenuGroups.SCENE_PRESETS, MenuGroups.COPIED, MenuGroups.YOURS),
                several = listOf<Pair<String, (List<String>) -> Unit>>("Add to a playlist…" to { keys: List<String> -> LookLists.ask(keys.filter { it.isNotEmpty() }.map { org.omarchy.music.LookListRules.preset(it) }) }),
                describe = { MyPresets.describe(it) }, twice = true, preview = { k -> if (k.isNotEmpty()) PresetPreview(k) },
                kind = Favs.PRESETS, menu = { k, l -> if (k.isEmpty()) emptyList() else Favs.menu(Favs.PRESETS, k, l) }) { if (it.isNotEmpty()) MyPresets.apply(it) }
        }
    }
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (editing != null) {
            Pill("Save changes to “${editing.name}”") {
                ui.askName = Triple("Name this preset", editing.name) { n: String ->
                    MyPresets.save(n, editing.key); MyPresets.editing = null; Music.toast("Saved “${n.trim()}”") }
            }
            Pill("Save as new") {
                ui.askName = Triple("Name this preset", editing.name + " 2") { n: String ->
                    MyPresets.save(n); MyPresets.editing = null; Music.toast("Saved “${n.trim()}”") }
            }
            Pill("Cancel", quiet = true) { MyPresets.editing = null }
        } else {
            Pill("Save as a preset") {
                ui.askName = Triple("Name this preset", "My preset ${MyPresets.mine().size + 1}") { n: String ->
                    MyPresets.save(n); Music.toast("Saved “${n.trim()}”: it's in Personalization presets") }
            }
            // Save edits to one of yours: what's on now saved over it, its name kept, without opening it with Edit first
            // (which put it back on as it was). The one put on last comes first.
            val mineNow = MyPresets.mine()
            if (mineNow.isNotEmpty()) Box {
                var open by remember { mutableStateOf(false) }
                Pill("Save edits to…", quiet = true) { open = true }
                androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                    val last = MyPresets.lastApplied
                    mineNow.sortedBy { if (it.key == last) 0 else 1 }.forEach { p ->
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(p.name + if (p.key == last) " (put on last)" else "", style = T.body) },
                            onClick = {
                                open = false
                                ui.confirm = "Save what's on now over “${p.name}”? Its look, theme, layout, effects, visualizers, all their colours, Vibrancy, and Wrapped, lyrics card and clip styles become what you have on now; its name stays." to {
                                    MyPresets.save(p.name, p.key); MyPresets.applied++; Music.toast("Saved your edits to “${p.name}”") }
                            })
                    }
                }
            }
        }
    }
    InfoRow("What a preset holds", (if (editing != null) "Editing “${editing.name}”: change anything on this tab, then Save changes.\n\n" else "") +
        "Saved now, a preset holds: " + runCatching { MyPresets.holds(MyPresets.now("")) }.getOrDefault(""))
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

/** Settings › Personalization › Menu entries: each entry of the ☰ menu with a switch; off, it isn't in the menu. */
@Composable
private fun MenuEntriesLines() {
    var open by remember { mutableStateOf(false) }
    val hidden = MenuHidden.all()
    val all = remember(Music.source, Music.browseLocal) { menuEntryList() }
    Line("Menu entries", "", hidden.isNotEmpty(),
        note = if (hidden.isEmpty()) "All %,d shown".format(all.size) else "%,d hidden".format(all.count { it[1] in hidden })) {
        Pill(if (open) "Hide" else "Choose…", quiet = open) { open = !open }
    }
    if (!open) return
    var section = ""
    all.forEach { (sec, key, label, can) ->
        if (sec != section) { section = sec; Text(sec.uppercase(), style = T.section, modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 2.dp)) }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = T.body, modifier = Modifier.weight(1f))
            Switch(key !in hidden, { MenuHidden.toggle(key) }, enabled = can.isNotEmpty(), colors = swColors())
        }
    }
}

/** Settings › Remote & sync, at the end: Concert dates. A Ticketmaster key of your own (and, if you like, your city). */
@Composable
private fun ConcertLines() {
    val P = org.omarchy.music.Prefs; val K = org.omarchy.music.Concerts
    var key by remember { mutableStateOf(K.key()) }
    var city by remember { mutableStateOf(K.city()) }
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    Line("Concert dates", "",
        key.isNotBlank(), note = if (key.isBlank()) "No key yet" else "Key entered: artist pages have a Concerts section") {
        Pill("Get a key…", quiet = true) { runCatching { links.openUri("https://developer.ticketmaster.com/products-and-docs/apis/getting-started/") } }
    }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1.4f)) { Field(key, "Ticketmaster key", password = true) { key = it.trim(); P.setText(K.KEY, key) } }
        Box(Modifier.weight(1f)) { Field(city, "City (optional)") { city = it; P.setText(K.CITY, it.trim()) } }
    }
}

/** Settings › Remote & sync, after Concert dates: Setlists. A setlist.fm key of your own. */
@Composable
private fun SetlistLines() {
    val P = org.omarchy.music.Prefs; val K = org.omarchy.music.Setlists
    var key by remember { mutableStateOf(K.key()) }
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    Line("Setlists", "",
        key.isNotBlank(), note = if (key.isBlank()) "No key yet" else "Key entered: artist pages have a Setlists section") {
        Pill("Get a key…", quiet = true) { runCatching { links.openUri("https://www.setlist.fm/settings/api") } }
    }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp)) {
        Field(key, "setlist.fm API key", password = true) { key = it.trim(); P.setText(K.KEY, key) }
    }
}

/** (8.4.3, the owner's) Settings › Permissions: each permission a feature of the app needs, whether it's allowed, and
 *  Allow… to the phone's page for it. Looked at again on coming back from the phone's settings. */
@Composable
private fun PermissionLines() {
    val resumed = Music.resumed
    val list = remember(resumed) { runCatching { appPermissions() }.getOrDefault(emptyList()) }
    if (list.isEmpty()) {
        Line("Permissions", "The PC needs no permissions: every feature works without them", true) {}
        return
    }
    val off = list.count { !it.has }
    Text(if (off == 0) "Every permission the app's features need is allowed." else
        "%d of %d not allowed: the features they're for can't work until they are.".format(off, list.size),
        style = T.sub.copy(color = if (off == 0) C.accent else C.red), modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp))
    // (the ⓘ: every feature that needs it, so it's plain why it's asked for)
    for (p in list) Line(p.name, (if (p.has) "Allowed" else "Not allowed") + " · " + p.forWhat, p.has, alert = !p.has,
        more = if (p.features.isEmpty()) "" else "What needs it:\n" + p.features.joinToString("\n") { "•  $it" }) {
        // (8.4.5, the owner's) Plain on each one whether it's allowed: ✓ Allowed (a tap still opens its page) or Allow…
        Pill(if (p.has) "✓ Allowed" else "Allow…", quiet = p.has) { openSystemSettings(p.open) }
    }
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
