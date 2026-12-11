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
    SceneBook.gallery?.let { SceneGallery(it) }
    ui.taggerFor?.let { tracks -> TaggerSheet(ui, tracks) }
    ToolScreens(ui)
    if (ui.guide) GuideScreen(ui)
    if (ui.changelog) GuideScreen(ui, changelog = true)
    WhatsNewCard(ui)
    if (ui.jointArtists) JointArtistsScreen(ui)
    if (ui.similarArtists) SimilarArtistsScreen(ui)
    if (ui.duplicates) DuplicatesScreen(ui)
    if (ui.statHides) StatHidesScreen(ui)
    if (ui.transitionPairs) TransitionPairsScreen(ui)
    ui.collageFor?.let { kind -> CollageSheet(ui, kind) }
    ui.cardFor?.let { kind -> CardSheet(ui, kind) }
    DeleteDialog(ui)
    Music.importReport?.let { ImportReportDialog(it) }
    ui.coverFor?.let { albums -> CoverDialog(ui, albums) }
    ui.artistPictureFor?.let { name -> ArtistPictureDialog(ui, name) }
    ui.mergeArtist?.let { name -> MergeArtistDialog(ui, name) }
    ui.mySongFor?.let { t -> MySongDialog(ui, t) }
    ui.speedFor?.let { tracks -> if (tracks.isNotEmpty()) SpeedDialog(ui, tracks) else ui.speedFor = null }
    ui.volumeFor?.let { tracks -> if (tracks.isNotEmpty()) VolumeDialog(ui, tracks) else ui.volumeFor = null }
    ui.songEqFor?.let { tracks -> if (tracks.isNotEmpty()) SongEqDialog(ui, tracks) else ui.songEqFor = null }
    ui.upgradeFor?.let { tracks -> UpgradeDialog(ui, tracks) }
    if (ui.damagedOpen) DamagedDialog(ui)
    Music.upgradeKept?.let { kept -> UpgradeKeptDialog(kept) }
    Music.dupePrompt?.let { (new, dupes) -> DupeDownloadDialog(new, dupes) }
    Trasher()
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
    FullScreen("Settings", { ui.sheet = null }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            LaunchedEffect(Unit) { Updater.checkSoon() }
            val activity = currentActivity()   // the sheet's context wraps the activity's
            // Every section, as one piece: shown below as always, and gone through once more by Favorite settings (at the
            // top), which shows only the lines you starred
            val everything: @Composable () -> Unit = {
            Group("General", ui) {
            val v = Updater.latest
            if (v != null) Line("Update", when (Updater.state) {
                "" -> "A newer version, Radon Player $v, is out (you have ${Updater.version}). Tap Update to get it"
                "working" -> "Downloading Radon Player $v…"
                "confirm" -> "Radon Player $v is downloaded. Tap Install to put it in place of this version"
                else -> Updater.state
            }, false) {
                when (Updater.state) {
                    "working" -> Unit
                    "confirm" -> Pill("Install") { Updater.askAgain(activity) }
                    else -> Pill("Update") { Updater.install() }
                }
            } else Line("Version", if (Updater.checking) "${Updater.version} · checking for a newer version…"
                else Updater.checkError.ifEmpty { "You have ${Updater.version}, the latest version. Tap Check to look again for a newer one" }.let { if (it.startsWith("couldn't")) "${Updater.version} · $it" else it }, false) {
                if (!Updater.checking) Pill("Check", quiet = true) { Updater.check(quiet = false) }
            }
            // Follow artists by themselves: the artists of your songs and Radon Player playlists followed (New releases)
            Line("Follow artists by themselves", "On: the artists of the songs on this $DEVICE and of the playlists you keep in Radon Player " +
                "(not a streaming service's own) are followed as they come, so their new releases show. Off: no one new is followed " +
                "by themselves, and no one is unfollowed; turned on again, those added meanwhile are followed at once. Anyone you " +
                "unfollow stays unfollowed. See them all in Utilities › Followed artists", org.omarchy.music.Follows.autoOn()) {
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
            SubGroup("Size", ui) {
            // Size of everything: text and all the rest bigger or smaller together
            val sizeKept = org.omarchy.music.UiSizeRules.percent(org.omarchy.music.Prefs.text(org.omarchy.music.UiSizeRules.PREF)).toString()
            Line("Size of everything", "Makes the app's text and everything else bigger or smaller together, for a screen where it all comes out too small " +
                "or too big. 100% is the usual size" + (if (onPhone) ". The screen is drawn again when you change it" else ""), sizeKept != "100") {
                ChoicePill(org.omarchy.music.UiSizeRules.OPTIONS, sizeKept) { org.omarchy.music.Prefs.setText(org.omarchy.music.UiSizeRules.PREF, it); uiSizeChanged() }
            }
            // Size of Now playing: that screen alone (its cover, words and buttons) smaller or bigger; this $DEVICE's own
            val npKept = org.omarchy.music.NowSizeRules.percent(org.omarchy.music.Prefs.text(org.omarchy.music.NowSizeRules.PREF)).toString()
            // Off once the album cover's or the visualizer's slider (below) is moved: they size those parts themselves
            val npOn = org.omarchy.music.NowSizeRules.overallOn((npVisSize() * 100).roundToInt(), (npCoverSize() * 100).roundToInt())
            Line("Size of Now playing", if (npOn) "Makes the Now playing screen smaller or bigger as a whole: the cover, the song's name, the " +
                "buttons and the visualizer together, for a big screen where the cover takes more room than it needs. The rest of the app stays as Size " +
                "of everything has it. 100% is the usual size"
                else "Off: the album cover's or the visualizer's size is set below instead. Put both sliders back to 100% to use it again " +
                    "(it's kept at $npKept%)", npOn && npKept != "100") {
                if (npOn) ChoicePill(org.omarchy.music.NowSizeRules.OPTIONS, npKept) { org.omarchy.music.Prefs.setText(org.omarchy.music.NowSizeRules.PREF, it) }
                else Text("Off", style = T.sub.copy(color = C.muted))
            }
            NowPartSizes()
            }
            SubGroup("Support and clean-up", ui) {
            // Everything someone helping would ask for, in one go: the version, the device, how the app is set up and Problems
            val problems = org.omarchy.music.Crashes.last
            Line("Details for support", "One block of text to paste into a message when something is wrong: the version, this $DEVICE, how many " +
                "songs and playlists, the look and layout, sync, free space, and what Problems says. No sign-ins, folders or song names are in it. " +
                org.omarchy.music.SupportRules.holds(problems), false) {
                Pill("Copy", quiet = true) { copyText("Radon Player details", Music.supportReport()); Music.toast("Copied: paste it into your message") }
                // The problems noted so far taken out of it (they are Settings › Problems'), once they are fixed
                if (problems.isNotBlank()) Pill("Clear", quiet = true) {
                    ui.confirm = "Clear the problems noted so far? The details will hold only what goes wrong from now on" to { org.omarchy.music.Crashes.clear(); Music.toast("Cleared: the details hold no problems now") }
                }
            }
            // Leftovers only (SpaceCleanup): found first and shown with their sizes, cleared once you say so
            Line("Clear unimportant cache and data", "Frees the space taken by leftovers the app doesn't need: pieces of downloads " +
                "cut short, covers copied out of songs played before, an installed update, short-lived files. Your settings, " +
                "playlists, favorites, stats, equalizers and presets, lyrics, moods, sign-ins, backups, the DJ's voice and the " +
                "caches that make it fast (covers, artist photos, lyrics found online) all stay", false) {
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
            SlowFramesLine()
            }
            SubGroup("This $DEVICE", ui) {
            if (onPhone) NotificationsLine(activity)
            BatterySaverLine()
            if (org.omarchy.music.Startup.supported) StartupLine()
            // The PC: its desktop widgets and Make desktop shortcuts… (PlatformSheets; nothing on the phone)
            PcWidgetLines(ui) { name, state, ok, actions -> Line(name, state, ok, actions = actions) }
            }
            }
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
            OtherDeviceSongsLine(ui)
            CopyFromOtherLine()
            if (org.omarchy.music.RemoteHost.supported) PhoneRemoteLines()
            // ---- play on ----
            else Line("Play on", if (Remote.active) "Music plays on the desktop (${Remote.name}), and this phone is its remote" +
                if (!Remote.reachable) " · it can't be reached right now: check the PC and the app are on, on the same network" else ""
                else "Music plays here, on this $DEVICE. Once you've paired with the desktop app (below), switch this on to play " +
                    "on the PC instead, with this $DEVICE as its remote", Remote.active) {
                if (Remote.paired) Switch(Remote.on, { Remote.setOn(it) }, colors = swColors())
            }
            if (org.omarchy.music.RemoteHost.supported) Unit
            else if (!Remote.paired) PairDesktop()
            else Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Paired with ${Remote.host}", style = T.sub, modifier = Modifier.weight(1f))
                Pill("Forget", quiet = true) { Remote.forget() }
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
            Text("Radon Player works best with a Tidal subscription and your own song files. Tidal is the only way to stream " +
                "or download in FLAC (lossless) here, and with it everything plays and downloads in the best quality in one place.",
                style = T.body.copy(color = C.accent), modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
            Text("Signing in to Spotify, Apple Music, Deezer or YouTube Music is purely for bringing your data over: your " +
                "library, playlists, favorites and listening info. It doesn't bring their sound, which they lock to their own " +
                "apps: their songs play from Tidal when it's connected, and without Tidal from YouTube at lower quality (about " +
                "128 to 160 kbps, never FLAC), even if you pay for them.\n\n" +
                "Thinking of switching to Tidal? You can bring everything with you first, safely, without losing anything:\n" +
                "• Playlists: sign in to your old service below, open its library, and pick Import all into my playlists (or " +
                "$LONG_PRESS one playlist and pick Import to my playlists). They become your own playlists here and stay after " +
                "your old subscription ends; with Tidal they play in FLAC, and you can download a whole playlist in one go.\n" +
                "• Listening history: import your plays from Spotify, Apple Music, Deezer, YouTube Music or Tidal (under Last.fm & " +
                "your stats) so Most played, Artists and Wrapped keep counting from where you were.\n" +
                "• Songs from Spotify, Apple Music, Deezer or YouTube Music as files: DumpMedia, a paid app for your computer " +
                "(see Downloading from Spotify, Apple Music and others, in Your music), saves them as files you can put in your " +
                "music folders to play here as your own songs. A file can't sound better than what the service streams.\n" +
                "Stream and download quality are in Your music.",
                style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
            ImportNote("playlists")   // how the last playlist import went
            // ---- services ----
            for (key in listOf("ytm", "apple", "deezer")) {
                val src = Music.sources[key]
                if (src?.signedIn == true) Line(SOURCES[key]!!, "Signed in: your library and playlists from here are in the app, and their songs play from Tidal in " +
                    "FLAC where it has them (from YouTube where it hasn't, or without Tidal). With Tidal connected, Sync downloads every song in your favorites and playlists" +
                    if (key == "deezer") ". Deezer's own audio is locked to Deezer's apps, so the songs come from Tidal or YouTube" else "", true) {
                    SyncSwitch(key); Spacer(Modifier.width(6.dp)); Pill("Sign out", quiet = true) { Services.signOut(key) }
                } else Line(SOURCES[key]!!, "Sign in to bring over your library, favorites and playlists from this service " +
                    "(for your data only: its songs play from Tidal in FLAC where it has them, so connect Tidal too)", false) {
                    Pill("Sign in") { ui.sheet = "$key-login" }
                }
            }
            if (Music.tidal.connected) {
                Line("Tidal", "Connected. Songs play in FLAC (lossless), hi-res where Tidal has it, and fall back to " +
                    "lossy only where Tidal has no FLAC. Turn on Sync to download every song in your Tidal favorites and playlists", true) {
                    SyncSwitch("tidal"); Spacer(Modifier.width(6.dp)); Pill("Disconnect", quiet = true) { Music.tidalDisconnect() }
                }
            } else Line("Tidal", "Connect your Tidal account (it needs a paid Tidal subscription) and songs from every " +
                "service play in FLAC, hi-res where Tidal has it. Tidal's own favorites, playlists, search and radio show up too, and " +
                "downloads and Upgrade come from it", false) {
                Pill("Connect") { ui.sheet = "tidal-login" }
            }
            SpotifyLine(ui)
            SoundCloudLine(ui)
            }
            Group("Your music", ui) {
            // ---- your music ----
            SubGroup("Folders and queues", ui) {
            val n = Music.local.files.size
            // Your downloads are files in those folders too, but the app keeps them as downloads, apart from the files
            // it finds: so the folders hold more songs than "found" used to say (the folder chooser counts them all).
            // Said as it is: every song in My music, and how that divides.
            val dl = Music.savedVersion.let { Music.lib.items.size }
            Line("Folders", state = if (Music.local.scanning) "Reading your music folders for songs…" else "%,d song%s in My music: %,d file%s found in the folders below and %,d download%s. ".format(
                    n + dl, if (n + dl != 1) "s" else "", n, if (n != 1) "s" else "", dl, if (dl != 1) "s" else "") +
                "Add the folders where your music files are kept and the app reads them in; Remove only stops reading a folder, it deletes nothing", ok = n > 0) {
                FolderPicker()
            }
            Music.folders.forEach { f ->
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f, style = T.sub, modifier = Modifier.weight(1f))
                    Pill("Remove", quiet = true) { ui.confirm = "Stop reading “$f”? Its songs leave My music; the files stay where they are." to { Music.removeFolder(f) } }
                }
            }
            Line("Queues", "On: each folder, album, artist and playlist you play from gets its own queue, kept where " +
                "you left it, so you can go back to any of them later, rename them or reorder them. Off: there's one queue, and " +
                "playing something new replaces it",
                Music.multiQueue) { Switch(Music.multiQueue, { Music.setMultiQueue(it) }, colors = swColors()) }
            }
            SubGroup("Lyrics", ui) {
            Line("Lyrics", "Lyrics show on Now playing in place of the cover when you tap the lyrics button. Genius shows " +
                "the words as written, with Genius's notes on the marked lines. Synced shows lines timed to the music that light up as " +
                "they're sung; tap a line to jump to that point", false) {
                Chip("Genius", Music.lyricsMode == "genius") { Music.setLyricsMode("genius") }
                Spacer(Modifier.width(4.dp))
                Chip("Synced", Music.lyricsMode == "synced") { Music.setLyricsMode("synced") }
            }
            Line("Lyrics into files", if (!Music.lyricsToFiles) "Off: the lyrics the app finds are kept in the app only (they still work offline), and your " +
                "files are left as they are. Switch on to write them into the files too"
                else if (Music.canWriteOwnFiles()) "Once a song has finished playing, the lyrics found for it are written into its " +
                "file's tags (FLAC and MP3), so they go with the song to other players and devices"
                else "For now, lyrics go only into the songs the app downloaded. To write them into your own " +
                "music files too, the app needs All files access: tap Allow", Music.lyricsToFiles) {
                if (Music.lyricsToFiles && !Music.canWriteOwnFiles()) {
                    Pill("Allow", quiet = true) { openSystemSettings("allfiles") }
                    Spacer(Modifier.width(6.dp))
                }
                Switch(Music.lyricsToFiles, { Music.setLyricsToFiles(it) }, colors = swColors())
            }
            }
            SubGroup("Streaming and downloads", ui) {
            StreamQualityLine()
            DownloadQualityLine()
            VersionLine()
            OtherServicesLine()
            val space = remember(Music.downloadDir, Music.savedVersion) { runCatching { Music.downloadSpace() }.getOrDefault(-1L to 0L) }
            Line("Downloads", "Songs you download are saved to ${Music.downloadFolder()} with full tags, sorted " +
                "into Artist / Albums, EPs or Singles / Album folders. Change picks one of your music folders or a new folder in Music/" +
                if (onPhone) "" else ", or any other folder on this PC", true,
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
            Line("Copies", "What happens when you download a song you already have. Ask shows you the copies you have " +
                "and lets you choose each time; Keep both downloads it and keeps yours too; Replace downloads it and puts your old copy " +
                "away (your own files go to $TRASH)", false) {}
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("ask" to "Ask", "keep" to "Keep both", "replace" to "Replace").forEach { (k, l) ->
                    Chip(l, Music.dupeAction == k) { Music.chooseDupeAction(k) }
                }
            }
            if (Music.local.files.isNotEmpty() || Music.upgrading != null) Line("Upgrade", Music.upgrading
                ?: "Looks your songs up on Tidal and swaps them for its FLAC where Tidal's is " +
                "better: MP3s and other lossy files are replaced, and 16-bit ones only when Tidal has them in 24-bit hi-res. Playlists " +
                "and the queue keep working, and the old files go to $TRASH so you can get them back",
                Music.upgrading != null) {
                if (Music.upgrading != null) Pill("Stop", quiet = true) { Music.upgradeStop = true }
                else Pill("Upgrade…") { ui.upgradeFor = emptyList() }
            }
            }
            }
            Group("Scanner", ui) {
                Text("Scans that find and fix problems in your music. Run one when something looks wrong; nothing changes until you say so.",
                    style = T.sub, modifier = Modifier.padding(vertical = 8.dp))
                ProtectLines()
                SubGroup("Your files", ui) { ToolLines(ui) }
                SubGroup("Lyrics & moods", ui) {
                    LyricsMoodsLines(ui)
                    // Song credits: your songs' looked up in the background, for a name's other songs in a song's Credits
                    Line("Song credits", "Looks up who wrote, produced and played on each of your songs (from Tidal, Genius or " +
                        "MusicBrainz) in the background, a song every few seconds" + (if (onPhone) ", only while the phone is charging" else "") +
                        ". Then a name in a song's Options › Credits lists your other songs they worked on. Stop keeps what's found, and it carries on from there",
                        org.omarchy.music.Credits.progress != null, note = creditsScanSaid()) { CreditsScanButton() }
                }
                SubGroup("Last.fm & your stats", ui) {
            run {
                val undecided = remember(Music.artistPicks, org.omarchy.music.Stats.songs) { jointCreditsNow().count { it.third == null } }
                Line("Similar artists", "Finds artists that look like the same one written two ways (cavetown offline and " +
                    "Cavetown), which splits their plays in your stats. You choose to merge them, their songs' plays and all, or keep them apart", false) { Pill("Scan…", quiet = true) { ui.similarArtists = true } }
                Line("Duplicates in Most played", "Finds songs counted twice in your stats under different names (\"N.P.D\" and " +
                    "\"NPD\"), and versions of one song (acoustic, live, remix). You pick which to merge into one, their plays added " +
                    "together, and which to leave alone", false) { Pill("Scan…", quiet = true) { ui.duplicates = true } }
                run {
                    org.omarchy.music.StatHides.version
                    val n = org.omarchy.music.StatHides.all().size
                    Line("Hidden from stats", "Songs, albums and artists you hid from the stats lists (Most played and its times, Repeats, Skips, " +
                        "Unplayed and neglected): $LONG_PRESS one there and pick Hide from stats. They are only not shown: their plays still count. " +
                        org.omarchy.music.StatHideRules.count(n), n == 0) { Pill("Show…", quiet = true) { ui.statHides = true } }
                }
                Line("Joint artists", "A duet's plays go to its main artist (Quinn XCII & Jeremy Zucker counts for Quinn XCII), " +
                    "so your top artists aren't split up. " +
                    if (undecided > 0) "$undecided pairs aren't clear: pick whose plays each one's are" else "Choose… lets you change whose plays a pair's are",
                    undecided == 0) { Pill("Choose…", quiet = undecided == 0) { ui.jointArtists = true } }
                WholeArtistsLine()
            }
                }
                SubGroup("Never show", ui) {
            run {   // Never show, undone for every scan at once
                org.omarchy.music.ScanIgnore.version
                val hid = org.omarchy.music.ScanIgnore.total()
                Line("Reset Never show", if (hid == 0) "Nothing is hidden from the scans. What you mark Never show in a scan is kept " +
                    "here, so that scan leaves it alone for good" else "$hid thing${if (hid != 1) "s are" else " is"} hidden from the scans (Never show). " +
                    "Reset brings them all back, in every scan", false) {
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
            Text("Important: don't import an app's data if you used Last.fm with that app", style = T.body.copy(color = C.red,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
            Text("For instance, if you used Spotify with Last.fm scrobbling at the same time, only connect Last.fm: importing your " +
                "Spotify data too would count those plays twice.\n\n" +
                "Import the data of any app you didn't use Last.fm with, then add Last.fm on top. That won't duplicate anything: " +
                "Last.fm's scrobbles add on to whatever you import.\n\n" +
                "If you imported an app's data by mistake (Spotify's, say, when you used Last.fm with it), Reset plays at the bottom " +
                "of this section clears every imported play, so you can import again the right way alongside Last.fm.\n\n" +
                "Songs you play in this app are never counted twice: while Last.fm is connected, your stats use only Last.fm's " +
                "scrobbles. The app keeps its own count of your plays just as a fallback, used only when Last.fm isn't connected.",
                style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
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
            Line("Reset plays", "Clears every play you imported (from Spotify, Apple Music, Deezer, YouTube Music and Tidal), for " +
                "when an import doubled your plays because you used Last.fm with that app too. Your Last.fm scrobbles stay (they're " +
                "kept on Last.fm), and you can import again afterwards", false) {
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
            FavoriteSettings(ui, everything)
            everything()
        }
    }
}

/** Your favourite settings (Settings › Favorite settings): the names of the lines you starred, kept with the settings. */
object SettingFavs {
    const val PREF = "fav_settings"
    var version by mutableStateOf(0)
        private set
    fun of(): Set<String> = org.omarchy.music.SettingFavRules.read(org.omarchy.music.Prefs.text(PREF))
    /** The drop-downs you made in Favorite settings ([org.omarchy.music.FavFoldRules]). */
    fun folds(): List<org.omarchy.music.FavFoldRules.Fold> = org.omarchy.music.FavFoldRules.parse(org.omarchy.music.Prefs.text(org.omarchy.music.FavFoldRules.PREF))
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
        if (shown.isEmpty()) Text("Nothing in it yet: tap Choose… and tick the starred settings that go here", style = T.sub, modifier = Modifier.padding(vertical = 8.dp))
        else FavLines(everything, shown)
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
        if (favs.isEmpty()) Text("Nothing here yet. Tap the ☆ beside the name of any setting you use all the time (Auto mono, say): it shows here, at the " +
            "top of Settings, and stays in its own section too", style = T.sub, modifier = Modifier.padding(vertical = 10.dp))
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
            Text("Tap a ★ to take that setting out of here. To add one, tap the ☆ beside its name in its own section. " +
                "New drop-down… makes a drop-down of your own here: name it, then Choose… which of your starred settings go in it",
                style = T.sub, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
        }
    }
}

@Composable
private fun PairDesktop() {
    var addr by remember { mutableStateOf(Remote.found.firstOrNull()?.second ?: "") }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Text("To control the desktop app from here, switch on Phone remote in its Settings, then enter the code it shows.",
        style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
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
        Line("Spotify", if (sp.user.isNotEmpty()) "Connected as ${sp.user}: your liked songs, playlists and artists' albums are in the app, " +
            "playing from Tidal in FLAC" else "Connected: your liked songs, playlists and artists' albums are in the app, playing from Tidal in FLAC", true) {
            SyncSwitch("spotify"); Spacer(Modifier.width(6.dp)); Pill("Disconnect", quiet = true) { Services.spotifyDisconnect() }
        }
        return
    }
    var cid by remember { mutableStateOf(sp?.clientId ?: "") }
    Line("Spotify", "To connect, Spotify needs a free developer app of your own (the account that makes it needs " +
        "Premium). Tap Make an app, give it any name, tick Web API and add the redirect URI below, then paste its Client ID here " +
        "and tap Connect. You get your liked songs, playlists, search and artists' albums, playing from Tidal in FLAC. Redirect URI:", false) {}
    Text(org.omarchy.music.Spotify.REDIRECT, style = T.sub.copy(color = C.fg), modifier = Modifier.padding(bottom = 4.dp))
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
    Text("Mixing services: songs from Tidal, Spotify, Apple Music, Deezer and YouTube Music can all go together with your own " +
        "offline music in the same playlists and queues, since they all play through Tidal (or YouTube) and your files.\n\n" +
        "SoundCloud is different: it's a service of its own in the app. Its songs stream straight from SoundCloud (AAC, about " +
        "160 kbps, close to YouTube's quality), but SoundCloud's rules for apps like this one mean they can't be downloaded or " +
        "kept offline, and can't be mixed with other services or your own music: they play in a SoundCloud queue of their " +
        "own, and can't go in your playlists or favorites (like them on SoundCloud instead).",
        style = T.sub, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
    when {
        sc == null -> Line("SoundCloud", "Starting…", false) {}
        sc.signedIn -> Line("SoundCloud", "Connected" + (if (sc.user.isNotEmpty()) " as ${sc.user}" else "") + ": search, your likes " +
            "and playlists and artists are under SoundCloud (☰ › the service chips), streaming from SoundCloud", true) {
            Pill("Disconnect", quiet = true) { org.omarchy.music.SoundCloud.signOut() }
        }
        else -> {
            var cid by remember { mutableStateOf(sc.clientId) }
            var secret by remember { mutableStateOf("") }
            Line("SoundCloud", if (sc.ready) "Your SoundCloud app is set up: search works. Sign in to see your likes and playlists" else
                "SoundCloud needs a free app of your own: tap Make an app, sign in to SoundCloud, register an app with the " +
                "redirect URI below, then paste its Client ID and Client secret here and tap Connect. Redirect URI:", sc.ready) {}
            Text(org.omarchy.music.SoundCloud.REDIRECT, style = T.sub.copy(color = C.fg), modifier = Modifier.padding(bottom = 4.dp))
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
        Line("Last.fm", "Connected as ${LastFm.user}: every song you play is scrobbled (logged) to your Last.fm, even " +
            "offline ones, which send later. All your scrobbles from all time are the base of your stats and Wrapped", true) { Pill("Disconnect", quiet = true) { LastFm.disconnect() } }
        ActionRow("✦  Your ${org.omarchy.music.Wrapped.year()} Wrapped  ›") { ui.sheet = "wrapped" }
        return
    }
    var key by remember { mutableStateOf(LastFm.key) }
    var secret by remember { mutableStateOf(LastFm.secret) }
    Line("Last.fm", "Connect Last.fm and every song you play is scrobbled (logged) to your account, and all your " +
        "scrobbles from all time become the base of your stats and Wrapped. Last.fm needs a free API account of yours: tap Make an " +
        "API account, then paste its key and shared secret below and tap Connect. Without it, the plays counted in the app are used.", false) {}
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
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} Spotify plays added alongside your Last.fm scrobbles in your stats " +
        "and Wrapped. Importing the zip again only adds plays you didn't have yet, and (the extended history) which songs you skipped and which you heard out, for the Skips tab and Wrapped"
        else "Bring back years of Spotify listening: its plays are added alongside your Last.fm scrobbles in " +
            "your stats and Wrapped. The zip is the data download Spotify gives you: tap Get the zip, ask " +
            "for your data on Spotify's privacy page (the extended streaming history goes furthest back), then Import zip when it " +
            "comes. A play counts from 30 seconds, as Spotify counts streams; podcasts and videos are left out" +
            if (sp?.signedIn == true) ". As Spotify is connected, your latest plays also come in each time the app starts " +
                "(Spotify only keeps the last 50), and Sync fetches them now"
            else ". Connect Spotify under Accounts and your latest plays come in on their own too"
    // Repeats: every import is looked through for them too
    Text("Repeats come with an import too: after any import here, and when Last.fm is connected, the app looks through the plays by itself for a song played " +
        "again the moment it ended, and the Repeats tab, the DJ and Wrapped use what it finds. It works with Spotify, Deezer, YouTube Music, Tidal and Last.fm. " +
        "Apple Music only in part: see its note below. No service says a song was on Repeat one, so these are a good guess",
        style = T.sub, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp))
    Line("Spotify history", state, h.count > 0) {}
    ImportNote("spotify")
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
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} Apple Music plays added alongside your Last.fm scrobbles in " +
        "Most played, Artists and Wrapped. Importing again only adds plays you didn't have yet"
        else "Bring your Apple Music listening into Most played, Artists and Wrapped, added alongside your " +
            "Last.fm scrobbles (importing it again never adds a play twice). Tap Get the zip and ask Apple's privacy page for your data (Get a copy " +
            "of your data › Apple Media Services), then Import the zip when it comes. Or import a library exported from the Music " +
            "app on a computer (File › Library › Export Library…)"
    Line("Apple Music history", state, h.count > 0) {}
    Text("Repeats from Apple Music: only the plays in the zip's Play Activity file can show them, because that file says exactly when each play began. " +
        "The rest of what Apple gives (a song's plays counted per day, and a library exported from the Music app, which has only all-time counts) has no " +
        "exact times, so the app can't tell one play followed straight after another: no repeats can be found from those. " +
        (if (h.exactCount > 0) "${"%,d".format(h.exactCount)} plays with their own time are kept from your Play Activity file for Repeats"
         else if (h.count > 0) "None are kept from a Play Activity file yet: import the zip again and they are read for Repeats (your plays are not counted twice)"
         else ""),
        style = T.sub, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp))
    ImportNote("apple")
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
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} ${h.label} plays added alongside your Last.fm scrobbles in Most " +
        "played, Artists and Wrapped. Importing again only adds plays you didn't have yet" else howTo
    Line("${h.label} history", state, h.count > 0) {}
    ImportNote(h.label)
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
    val state = h.busy ?: if (h.count > 0) "${"%,d".format(h.count)} Deezer plays added alongside your Last.fm scrobbles in Most " +
        "played, Artists and Wrapped. Importing again only adds plays you didn't have yet"
        else "Bring your Deezer listening into Most played, Artists and Wrapped, added alongside your " +
            "Last.fm scrobbles (importing it again never adds a play twice). Tap Get the file and download your data from Deezer's privacy settings " +
            "(My account › Privacy settings › My personal data), then Import the .xlsx spreadsheet with your listening history"
    Line("Deezer history", state, h.count > 0) {}
    ImportNote("deezer")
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
    Line("This app's own play history", "What Radon Player counted itself: the plays it keeps as a fallback for when Last.fm isn't " +
        "connected (and Recently played), the songs you skipped or heard to the end, and its listening diary (where your music came from, " +
        "your devices, your playlists). Export writes them to one file; Import brings such a file in on another $DEVICE or another install " +
        "of the app, adding what this one hasn't got. Importing the same file twice adds nothing. Your Spotify, Apple Music and other " +
        "imported histories aren't in it: import those again where you want them", true) {}
    ImportNote("own")
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Export…", quiet = true) { save.launch("Radon Player play history ${java.time.LocalDate.now()}.json") }
        Pill("Import…") { pick.launch(arrayOf("*/*")) }
    }
}

/** How the last import of this kind went: it worked and what it added, or it failed and why (kept till the next). */
@Composable
private fun ImportNote(kind: String) {
    val (ok, at, text) = org.omarchy.music.ImportNotes.last(kind) ?: return
    val ago = org.omarchy.music.Sync.ago(at.toLong())
    Text((if (ok) "\u2713 Last import worked ($ago): " else "\u2717 Last import failed ($ago): ") + text,
        style = T.sub.copy(color = if (ok) C.green else C.red), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
}

/** Settings › Scanner, at the top: Prevent auto mood scans and Prevent album cover changes. */
@Composable
private fun ProtectLines() {
    val P = org.omarchy.music.Prefs
    var moods by remember { mutableStateOf(P.on(org.omarchy.music.Moods.PREVENT)) }
    Line("Prevent auto mood scans", "On: the moods stop being edited. Every mood already in your files stays exactly as " +
        "it is and still shows, but no song is scanned (a new song you add waits) and nothing more is written into any " +
        "file's moods, nor taken from your other device. Turn it off to scan again", moods) {
        Switch(moods, { moods = it; P.set(org.omarchy.music.Moods.PREVENT, it); org.omarchy.music.Moods.version++ }, colors = swColors())
    }
    var covers by remember { mutableStateOf(P.on(org.omarchy.music.CoverGuard.PREVENT)) }
    Line("Prevent album cover changes", "On: no sync, scan or auto tagger changes the cover inside a song's file, and none " +
        "is put in or taken off. Only a cover you pick yourself (the Tagger's Cover) changes it. A scan that could change " +
        "covers says so while this is on", covers) {
        Switch(covers, { covers = it; P.set(org.omarchy.music.CoverGuard.PREVENT, it) }, colors = swColors())
    }
}

/** Settings › Your music: the tools that fix your songs' files (on the phone, the app's own downloads). */
@Composable
private fun ToolLines(ui: Ui) {
    // Storage and damaged files: what takes the space, and the files that are empty, cut short or not music at all
    val fc = org.omarchy.music.FileCheck
    val res = fc.result
    Line("Storage and damaged files", "Looks at every song file once (its size and its first few bytes; nothing is played, changed or deleted) and says " +
        "what takes the space, by kind of file, artist and album, with the biggest songs. It also finds files that are damaged in a way that shows " +
        "without playing them: empty, not a music file, or far too small for the song's length (cut short in copying or downloading). A file that is " +
        "whole but has a fault somewhere inside is found by Full check: that reads every file from start to end and checks the sound itself (a FLAC's and an " +
        "Ogg's checksums, an MP3's frames one after another, a WAV's and an M4A's parts), so it takes a long time (it reads your whole library; you can " +
        "stop it). Damaged files can be downloaded again from here", false, note = fc.busy ?: res?.said ?: "") {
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
    Line("New playlists sync", "On: every playlist you make from now on is set to sync with your phone or PC (⇄ SYNCED) at each Sync now, never by itself: normal and smart playlists " +
        "(a smart playlist's rules go across with it), discovery playlists and Listen later. Off: a new playlist stays on this $DEVICE until you " +
        "switch it on. Either way each playlist has its own switch in Remote & sync › Playlists that sync, and every list of playlists " +
        "marks which sync and which are this device's only. Playlists you have already aren't changed by this switch", auto) {
        Switch(auto, { org.omarchy.music.Prefs.set(org.omarchy.music.SyncPlaylists.AUTO, it); Music.musicVersion++ }, colors = swColors())
    }
    // The file scans are on both: on the phone your own files are changed with All files access (Settings › Tagger),
    // through the same safe writes as everywhere (a copy, checked, one at a time). Files are only moved on the PC, and
    // Empty folders is the PC's (a phone has no Recycle Bin: a folder's leftovers would be gone for good).
    val ownNote = if (onPhone && !Music.canWriteOwnFiles()) ". Your own files need All files access (Settings › Tagger); without it, only the songs the app downloaded" else ""
    Line("Fix albums and artists", "Finds albums split up by featured artists (“Quinn XCII & Jeremy Zucker”), albums sitting " +
        "beside their own deluxe, extended or anniversary edition, and singles of songs that are on an album you have. They're " +
        "fixed in the files' tags so they group properly (song titles are never changed)" + (if (org.omarchy.music.FileTags.canMove) ", and the files can then be moved to the right folders if you like" else "") +
        ". You check each change before it's made" + ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "fixup" }
    }
    val n = org.omarchy.music.MusicTools.skip.size
    Line("Folders to leave alone", "Folders that no scan here ever touches or even looks in (Fix albums and artists, Soundtrack notes in names, " +
        "Empty folders, Live in song names): their songs are never retagged or moved, and no songs are moved into them. " +
        "Handy for unreleased songs, sessions and anything you've arranged by hand. " +
        if (n > 0) "$n folder${if (n != 1) "s" else ""} left alone now" else "None chosen yet", false) {
        Pill("Choose…", quiet = true) { ui.tool = "skip" }
    }
    if (org.omarchy.music.FileTags.canListFolders) Line("Empty folders", (if (onPhone) "On the phone there's no Recycle Bin: a folder you pick is deleted for good, with what's left in it. " else "") +
        "Finds folders in your music folders that have no songs left " +
        "in them, only pictures or lyrics files, often left behind after songs are moved. You see each one, its size and what's " +
        "in it, and pick which to delete", false) {
        Pill("Clean up…", quiet = true) { ui.tool = "empty" }
    }
    Line("Live in song names", "Finds songs named as live recordings (“Song (Live)”, “Song - Live at…”) that you'd rather " +
        "have under their plain name. It takes the live part off the name and keeps the rest, and you check each one first" + ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "live" }
    }
    Line("Soundtrack notes in names", "Finds songs whose names carry a note like “(From the Original Motion Picture …)”, " +
        "“[From “Barbie”]” or “- From the Netflix Series …” and takes it off, keeping the rest. You choose each one" + ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "movie" }
    }
    Line("Fix genre names", "Finds genres spelt more than one way (“Hip-Hop/Rap” and “Hip-Hop-Rap”, “R&B” and “R and B”) " +
        "and puts their songs under one name, written into the files' tags. You pick the name for each, or type your own" +
        ownNote, false) {
        Pill("Scan…", quiet = true) { ui.tool = "genres" }
    }
    Line("Songs without covers", "Finds the albums whose songs show no cover anywhere, so you can pick one for each " +
        "(searched for you, or a picture of your own)", false) {
        Pill("Scan…", quiet = true) { ui.tool = "nocover" }
    }
    Line("Save covers into folders", "Saves one picture of each album, EP and single in its folder, beside its songs " +
        "(cover.jpg; a folder holding several releases gets one for each), from a song's own cover, so a cover lost from the " +
        "files can always be put back. A release with a picture there already is left as it is" +
        (if (onPhone) ". On the phone it needs All files access" else ""), false) {
        Pill("Scan…", quiet = true) { ui.tool = "savecovers" }
    }
    Line("Covers from folders", "Puts the cover picture in each song's folder (its album's, EP's or single's) into every song " +
        "there that has no cover in its file, so they all have it again. Songs with a cover already are left as they are", false) {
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
    Line("Lyrics", "Finds every song's lyrics and writes them into its file (timed lines when there are some), so any player " +
        "shows them" + (if (onPhone) ". On the phone that's the songs the app downloaded; the others keep theirs in the app" else "") +
        ". Songs with lyrics in their file already are skipped; the ones with none found are listed after, to leave alone, " +
        "type in or search for, and apart from them the ones with words but no timing, which auto-sync can time by listening" +
        (c?.let { ". Lyrics in files: %,d · kept in the app: %,d · still to find: %,d".format(it.inFiles, it.inApp, it.toFind) } ?: ""),
        ls.progress != null || org.omarchy.music.LyricsAutoSync.progress != null) {
        Pill(if (ls.progress != null) "Finding…" else if (org.omarchy.music.LyricsAutoSync.progress != null) "Timing…" else "Show…", quiet = true) { ui.tool = "lyrics" }
    }
    Line("Lyrics files (.lrc)", "Saves a .lrc file beside each song that has lyrics in its file, with the same name " +
        "(timed lines when the song has them, else the words), so any player, and the folder wherever it's copied, has " +
        "them. Each scan goes through every song and replaces the .lrc files there with the lyrics in the songs' files, so " +
        "lyrics you've edited reach them" + (if (onPhone) ". On the phone it needs All files access" else ""), false) {
        Pill("Scan…", quiet = true) { ui.tool = "lrc" }
    }
    Line("Moods from lyrics", "Scan moods (the Moods tab) reads each song's words as well as hearing its sound: on this " +
        "$DEVICE, reading whole lines and sayings (\"wash my blues away\" is relief, not sadness), or by Claude with an Anthropic " +
        "key saved. Both always count for every mood: the words weigh more for Sad, Romantic and Dark, the sound more for " +
        "Energetic, Party, Chill and Focus. Only once a song's sound and words are both done are its moods written into its file",
        moods.reading != null) {
        if (moods.reading != null) Pill("Stop", quiet = true) { moods.stop() } else Pill("Scan moods", quiet = true) { moods.scan() }
    }
    // Starting again: the moods worked out afresh from what was heard (quick), or everything forgotten to scan again
    Line("Reset mood and lyrics scans", "Moods look wrong after a sync, or songs only have one mood? Reset moods works every " +
        "song's moods out again from what the scan already heard and read (nothing heard again), dropping moods a sync, a " +
        "backup or another app brought; the next Scan moods writes them into your files without hearing anything again. Reset sound scan has every song heard again (the lyrics readings kept). Clear my moods forgets the ones you picked. Remove all moods takes every mood out of every file and forgets all the scans found (the sound, the lyrics readings) so Scan moods " +
        "starts again from the very beginning, your picked moods included. Every reset only ever " +
        "changes the MOOD tags: artist, album, title and all other tags stay as they are. Each asks before it does anything", false) {}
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
                Ui.current?.confirm = ("Are you sure? This takes every mood off every song, for a completely fresh start: the MOOD " +
                    "tag and the words' reading (MOOD_LYRICS) are removed from all your files (only those two: the artist, album, " +
                    "title and every other tag stay exactly as they are), and everything the scans found and every mood you " +
                    "picked yourself is forgotten. Then run Scan moods on the Moods tab to give " +
                    "every song its moods again from its sound and words; that takes as long as the first time. Continue?") to {
                    moods.removeAll { changed, left, stuck ->
                        if (stuck == 0) Music.toast("All moods removed (%,d files changed%s): run Scan moods on the Moods tab"
                            .format(changed, if (left > 0) ", %,d this ${DEVICE} may not change or the playing song".format(left) else ""))
                        else Music.toast("Moods removed from %,d files, but %,d still have one (Settings › Problems says which and why)%s"
                            .format(changed, stuck, if (left > 0) "; %,d this ${DEVICE} may not change or the playing song".format(left) else "")) } }
            }
        }
    }
    var on by remember { mutableStateOf(org.omarchy.music.Moods.aiSwitch()) }
    var key by remember { mutableStateOf(org.omarchy.music.Prefs.text(org.omarchy.music.Moods.AI_KEY)) }
    Line("AI reading of lyrics (optional)", "With your own Anthropic API key, the words are read by Claude (claude-haiku-4-5) " +
        "instead of on this $DEVICE (on by itself once a key is saved): it scores every mood and reads what the singer means " +
        "(irony, a sad story told cheerfully, sayings), using the title and artist too. A song the AI has read is never read again. Each song's title, " +
        "artist and words are sent to Anthropic, and it costs a " +
        "little on your Anthropic account for each song (well under a cent). The key stays on this $DEVICE: it isn't in backups " +
        "or sync, and goes nowhere but Anthropic", on && key.isNotBlank()) {
        Switch(on, { on = it; org.omarchy.music.Prefs.set(org.omarchy.music.Moods.AI_ON, it) }, colors = swColors())
    }
    if (on) {
        // How to get a key, step by step (and where it goes)
        Text("How to get your key:\n" +
            "1. Tap Get a key below (or go to platform.claude.com) and sign up or log in. It's separate from a Claude.ai " +
            "subscription.\n" +
            "2. Go to Settings › Billing and add credits. The smallest amount ($5) is plenty: reading 3,000 songs costs " +
            "about $1–3, once.\n" +
            "3. Go to API keys and tap Create key. Name it \"Radon Player\".\n" +
            "4. Copy the key straight away (it starts with sk-ant-). It's only shown once.\n" +
            "Credits must be added first (step 2), or Anthropic refuses every request. \"Test the key\" below checks both.\n" +
            "5. Paste it in the box below and tap Save.\n" +
            "6. Tap Scan moods on the Moods tab: it reads each song's words with the AI as it hears its sound. Songs the AI " +
            "has read aren't read again.\n" +
            "Keep the key to yourself: anyone with it can spend your credits. To stop, clear the box and tap Save, or delete " +
            "the key at platform.claude.com.",
            style = T.sub, modifier = Modifier.padding(vertical = 4.dp))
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
        // The answer right here (a toast can hide behind this sheet)
        if (testing) Text("Testing the key with Anthropic…", style = T.sub)
        else if (tested.isNotEmpty()) Text(org.omarchy.music.Moods.hideKey(tested),
            style = T.sub.copy(color = if (tested.startsWith("✓")) C.accent else C.red))
        val status = org.omarchy.music.Moods.aiStatus
        if (status.isNotEmpty()) Text("Last AI problem: ${org.omarchy.music.Moods.hideKey(status)}", style = T.sub.copy(color = C.red))
    }
}

/** Start with Windows (the PC): in the tray when you sign in, ready for the media keys and the phone. */
@Composable
private fun StartupLine() {
    var on by remember { mutableStateOf(org.omarchy.music.Startup.isOn()) }
    val sys = org.omarchy.music.Startup.system   // "Windows" or "Linux"
    Line("Start with $sys", if (on) "On: Radon Player starts quietly in the system tray each time you sign in to " +
        "$sys, so the media keys and the phone remote work straight away. Click its tray icon to open the window"
        else "Starts Radon Player in the system tray (by the clock) as soon as you sign in to $sys, " +
        "without opening its window, ready for your keyboard's media keys and the phone remote", on) {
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
    Line("Names that stay whole", "An artist written “A, B” is taken for two artists. That's wrong for a name with a comma or “&” of its own: " +
        "${W.BUILT_IN.take(3).joinToString("; ")} and a few more are known already" +
        (if (n > 0) ", and you added $n" else ". Add any the app splits wrongly"), true) {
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
        else "When something stutters: turn this on, do what feels laggy, turn it off and Copy. It notes every frame that took too long and the screen it was on. " +
            "It stops by itself after ten minutes (it costs a little battery while it runs)", FrameWatch.on) {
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
    Line("Battery saver", (if (onPhone) "The lyrics, mood and listening scans wait until the phone is plugged in. " +
            "It also comes on by itself while the phone's own battery saver is on" + (if (sys) " (as now)" else "")
        else "The lyrics, mood and listening scans wait until a laptop is plugged in (a desktop PC always is)"),
        on || sys) {
        Switch(on, { on = it; org.omarchy.music.Prefs.set(org.omarchy.music.BatterySaverRules.PREF, it) }, colors = swColors())
    }
}

/** Discord (the PC): what you play on your Discord profile. */
@Composable
private fun DiscordLine() {
    val d = org.omarchy.music.Discord
    Line(if (onPhone) "Show on Discord" else "Discord", when {
        !d.on && onPhone -> "Shows the song you're playing on your Discord profile, as Spotify does, with how many times you've played it, " +
            "wherever you are: no computer needed. It works through the Discord app on this phone and sends nothing anywhere else. " +
            "Set it up with the steps below, then turn this on"
        !d.on -> "Shows the song you're playing on your Discord profile, as Spotify does, with how many times you've played it, " +
            "and clears it when you pause. It works through the Discord app (or Vesktop) on this PC and sends nothing anywhere else"
        d.status == "on" -> "Showing what you play on your Discord profile; it clears while you're paused"
        onPhone && d.status.isEmpty() -> "On: it shows once a song is playing"
        d.status.isEmpty() || d.status == "Discord isn't open" -> "On, but Discord isn't open: open the Discord app (or Vesktop) on this PC and it shows up"
        else -> "On · ${d.status}"
    }, d.on && d.status == "on") {
        Switch(d.on, { d.setOn(it) }, colors = swColors())
    }
    if (onPhone) DiscordPhoneSteps()
    if (!d.on) return
    // How it shows: Discord puts the kinds in its own order (Competing, Streaming, Playing, then Listening), so only
    // Competing stays above a game or a Go Live
    Text("Show it as", style = T.sub, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.padding(vertical = 4.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("Always on top", d.kind == d.TOP) { d.setKind(d.TOP) }
        Chip("Like a game", d.kind == d.GAME) { d.setKind(d.GAME) }
        Chip("Listening to", d.kind == d.LISTEN) { d.setKind(d.LISTEN) }
    }
    Text(when (d.kind) {
        d.TOP -> "\"Competing in Radon Player\", the song and its plays under it: nothing shows over it on Discord, not a game, not Go Live"
        d.GAME -> "\"Playing Radon Player\": Discord shows one Playing at a time, the latest, so a game started after it takes its place"
        else -> "\"Listening to Radon Player\", as Spotify shows: a game you play shows over it"
    }, style = T.sub)
    if (d.fellBack && d.kind != d.LISTEN) Text("Your Discord didn't take this one, so it shows as \"Listening to\" instead. " +
        "Pick it again to try once more", style = T.sub.copy(color = C.accent))
    DiscordAppId()
}

/** Under Show on Discord on the phone: what you need and the steps, always there to read (before turning it on, and
 *  when it isn't showing). */
@Composable
private fun DiscordPhoneSteps() {
    val links = androidx.compose.ui.platform.LocalUriHandler.current
    var open by remember { mutableStateOf(!org.omarchy.music.Discord.on || org.omarchy.music.Discord.status.let { it.isNotEmpty() && it != "on" }) }
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("How to set it up", style = T.body, modifier = Modifier.weight(1f))
        Pill(if (open) "Hide" else "Show", quiet = true) { open = !open }
    }
    if (!open) return
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("You need the Discord app on this phone. Nothing else: no computer, no extra app, and Radon Player never asks for your Discord password.", style = T.sub)
        Text("1. Install Discord from the Play Store, or update it if you have it (it needs a 2026 version).", style = T.sub)
        Text("2. Open Discord and sign in.", style = T.sub)
        Text("3. In Discord: tap your picture (bottom right) › the cog › Activity Privacy, and turn on sharing your activity.", style = T.sub)
        Text("4. Back here, turn on Show on Discord and play a song. Your profile shows “Listening to Radon Player” with the song within a few seconds.", style = T.sub)
        Text("If it stops showing with the screen off: in the phone's Settings › Apps, let both Radon Player and Discord use the battery without restriction " +
            "(Battery › Unrestricted), so Android doesn't put them to sleep.", style = T.sub)
        Text("This uses a service inside the Discord app that Discord made for other apps but doesn't publish. If a Discord update changes it, " +
            "this stops showing until Radon Player is updated; nothing else is affected.", style = T.sub)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
            Pill("Get or update Discord", quiet = true) { runCatching { links.openUri("https://play.google.com/store/apps/details?id=com.discord") } }
        }
    }
}

/** The PC's Phone remote: the phone app plays music here, pairs with the code shown, finds the PC by itself. */
@Composable
private fun PhoneRemoteLines() {
    val h = org.omarchy.music.RemoteHost
    Line("Phone remote", if (h.running) "On: in the phone app, go to Settings › Play on, pick this PC and enter the code " +
        "${h.code}. The phone can then play, queue and skip music here, set the volume, run the DJ and show what's playing. " +
        "Songs stored on the phone stream to this PC over your home network"
        else "Lets the Radon Player phone app control music on this PC from across the room: play, queue, " +
        "skip, the volume and the DJ. Switch on to get a pairing code; the phone finds this PC on your home network by itself", h.running) {
        Switch(h.running, { h.setOn(it) }, colors = swColors())
    }
    if (h.running) {
        Text(h.code, style = T.title.copy(fontSize = 28.sp, color = C.accent), modifier = Modifier.padding(bottom = 6.dp))
        // The address to type on the phone when it doesn't find this PC by itself (another network, Tailscale)
        val addrs = remember(h.running) { h.addresses() }
        if (addrs.isEmpty()) Text("This PC isn't on a network the phone can reach right now", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
        else {
            Text("If the phone doesn't list this PC, type its address under Desktop address on the phone:", style = T.sub)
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
        ": " + s.lastText.removePrefix("Synced: ") else "Not synced yet"
    val note = s.busy ?: if (pc && s.waiting) "Waiting for the phone: open Radon Player on it (on the same network) and it syncs " +
        "within 20 seconds" else last
    // Sync album covers: off, a sync skips the covers (quick once they already match); on for the sync you need them in
    var covers by remember { mutableStateOf(org.omarchy.music.TagMatch.covers) }
    Line("Sync album covers", if (covers) "On: a sync compares every album cover with the $other's and sends the ones that differ " +
            "(Tags & covers match, when that is on). It can take a while, even when they already match. Turn it off once they do"
        else "Off: a sync leaves album covers alone, so it's done much sooner. Turn it on for one sync when you've changed covers. " +
            "The switch of the device where you tap Sync now is the one that counts", covers) {
        Switch(covers, { covers = it; org.omarchy.music.Prefs.set(org.omarchy.music.CoverSyncRules.PREF_OFF, !it) }, colors = swColors())
    }
    Line("Sync with $other", "Syncs only when you tap Sync now (here or on the $other): never by itself. " +
        "The app's own stats go across so both show the same: plays, skips, songs heard out and " +
        "the listening diary (time listened, playlists, outputs, searches), each counted once however often you sync. Imports " +
        "and Last.fm aren't sent: import them on each device. Songs downloaded on one are downloaded on the other (each once), " +
        "and tag changes you make on one are made to the same songs on the other. " +
        "Synced playlists (⇄, chosen in Playlists that sync below) are kept exactly the same on both; other playlists stay on their device. It also swaps playlist folders, favorites, pins, moods, " +
        "Sound presets, headphone corrections and each Bluetooth, USB or car output's EQ, the lists of things you said never to " +
        "show again, sorts and tabs, the DJ's and your other settings with the $other's, both ways, keeping the newest change " +
        "of each. Your music folders, download folder, queue and the settings only this $DEVICE has stay as they are",
        false, note = note) {
        when {
            s.busy != null -> Unit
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
    Line("Songs' own volumes and EQs", "Syncs the volumes and Custom EQs you gave songs too. They're made for the headphones " +
        "you use with each device, so they stay on the device they were made on unless this is on, on both", s.songsOn) {
        Switch(s.songsOn, { s.setSongsOn(it) }, colors = swColors())
    }
    TagMatchLine(other)
    MoodMatchLine(other)
    if (s.undoAt > 0) Line("Undo last sync", "Puts this $DEVICE's data back as it was just before the sync ${s.ago(s.undoAt)} " +
        "(changes made here since go too). The $other keeps its own: undo there too if you want", false) {
        Pill("Undo", quiet = true) { ui.confirm = "Put this $DEVICE's playlists, favorites and settings back as they were before the last sync?" to { s.undo() } }
    }
}

/** Folders sync leaves alone: their songs never take tags or covers from the other device, nor send theirs. */
@Composable
private fun SyncIgnoreLines() {
    val ig = org.omarchy.music.SyncIgnore
    var typed by remember { mutableStateOf("") }
    val pick = rememberFolderPick { path -> if (path != null) ig.add(path) }
    Line("Folders sync leaves alone", "Put your unreleased music (and any songs only you have the right tags for) in a folder " +
        "listed here, so a sync never changes their tags or album art. Without it, a sync can take an unreleased song for " +
        "another song of the same name and give it that song's tags and cover. Add the folder's full path, or just its name " +
        "(such as Unreleased) to leave alone every folder of that name. This list is kept on this $DEVICE only: add the " +
        "folder on your other device too. A folder named Unreleased is always left alone on both, listed or not. Their " +
        "moods still sync", ig.all.isNotEmpty()) {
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
    Line("Tags match", "Makes the songs on both devices the same as the main device's: at each sync $receiver's copies are made to " +
        "say exactly what $mainName's say (title, artist, album, album artist, genre, year, track, the lyrics and their mood, and the cover), " +
        "and their moods follow $mainName's too. What differs is replaced and what $mainName's haven't got is taken off (never a title or an artist). " +
        "Tag edits and covers you pick by hand on either device still go to both. A song is matched by its ISRC, its title and artist, " +
        "or its file's name, when the lengths agree. Covers aren't changed while Prevent album cover changes is on. On the phone, songs are " +
        "changed with All files access (Settings › Tagger). The first sync after turning it on can take a while: one Sync carries on by itself, a few hundred covers at a time, until all have gone across", on,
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
    Line("Moods match", "Like Tags match, but only for the moods: at each sync $receiver's copies of your songs get the moods " +
        "$mainName's have, written into their files, with nothing scanned again. It has its own main device, so the tags can " +
        "follow one device and the moods the other. Moods you picked yourself for a song stay. Off: a sync leaves each device's " +
        "moods as they are. A song is matched by its title and artist, its length and its album. On the phone, moods go into " +
        "the files the app may change (all of yours with All files access)", on,
        note = if (org.omarchy.music.TagMatch.on) "Tags match is on: the moods follow its main device, the ${if (m.main == "pc") "PC" else "phone"}"
            else org.omarchy.music.MoodMatchRules.note(on, m.main, m.here, DEVICE, other, org.omarchy.music.Moods.prevented)) {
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
    Line("Time choice", "How Most played shows listening time (Songs time, Albums time and Artists time): in hours (and " +
        "minutes), or all in minutes", false) {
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
    val names = linkedMapOf("aac" to "320 kbps", "flac16" to "FLAC 16-bit", "flac24" to "FLAC 24-bit")
    Line("Stream quality", "What songs play in when they aren't on this $DEVICE, whichever service they're from (Spotify's, " +
        "Apple Music's, Deezer's and YouTube Music's songs all play from Tidal): FLAC 24-bit is hi-res where Tidal has it (else " +
        "16-bit), FLAC 16-bit is CD quality, 320 kbps is Tidal's AAC (as good as MP3 320, and uses the least data). It needs " +
        "Tidal: without it, and for songs Tidal hasn't got, songs stream from YouTube at its best (Opus 160 kbps, or AAC 256 kbps where YouTube offers it), " +
        "whatever is picked here" + (if (!Music.tidal.connected) ". Tidal isn't connected now, so songs stream from YouTube" else ""), true) {
        Box {
            var open by remember { mutableStateOf(false) }
            Pill("${names[Music.streamQuality] ?: "FLAC 24-bit"} ▾", quiet = true) { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                names.forEach { (k, l) ->
                    androidx.compose.material3.DropdownMenuItem({ Text(l, style = T.body.copy(color = if (k == Music.streamQuality) C.accent else C.fg)) },
                        { open = false; Music.chooseStreamQuality(k) })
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
    Line("Download quality", "Every song you download from now on comes in this quality, from Tidal: FLAC 24-bit is hi-res " +
        "where Tidal has it (else 16-bit), FLAC 16-bit is CD quality, " + (if (org.omarchy.music.CAN_MP3) "MP3 320 kbps is made from Tidal's FLAC. "
        else "and 320 kbps is Tidal's own (AAC, as good as MP3 320 and as small; the phone has no MP3 maker, the PC makes MP3s). ") +
        "Without a Tidal subscription, downloads come from YouTube instead, at YouTube's best (Opus 160 kbps, or AAC 256 kbps where YouTube offers it; YouTube has " +
        "no FLAC), whatever is picked here. Songs Tidal hasn't got come from YouTube too" +
        (if (!Music.tidal.connected) ". Tidal isn't connected now, so downloads come from YouTube" else ""), true) {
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

/** Clean or explicit: which version of a song downloads come as, where Tidal has both (a song with one version comes as
 *  it is). Songs you have already in the wrong version: Utilities › Queued clean/explicit changes. */
@Composable
private fun VersionLine() {
    var v by remember { mutableStateOf(org.omarchy.music.Prefs.text(org.omarchy.music.Prefs.DL_VERSION, "explicit").ifEmpty { "explicit" }) }
    Line("Clean or explicit", "Explicit: every song you download comes as its explicit version where Tidal has a clean " +
        "one too. Clean: the clean version where there's one (songs with only one version come as they are). A song you " +
        "already have in the wrong version: select it, pick Queue a clean/explicit change, and swap it in Utilities › Queued " +
        "clean/explicit changes", true) {
        Box {
            var open by remember { mutableStateOf(false) }
            Pill("${if (v == "clean") "Clean" else "Explicit"} ▾", quiet = true) { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                listOf("explicit" to "Explicit", "clean" to "Clean").forEach { (k, l) ->
                    androidx.compose.material3.DropdownMenuItem({ Text(l, style = T.body.copy(color = if (k == v) C.accent else C.fg)) },
                        { open = false; v = k; org.omarchy.music.Prefs.setText(org.omarchy.music.Prefs.DL_VERSION, k) })
                }
            }
        }
    }
}

/** For songs from Spotify, Apple Music and the rest, which can't be downloaded here: DumpMedia, a paid app that saves
 *  them as files, which then play here as your own songs (Folders). */
@Composable
private fun OtherServicesLine() {
    Line("Downloading from Spotify, Apple Music and others", "Their songs can't be downloaded here (only Tidal's and YouTube's " +
        "can). If downloads don't work for you, DumpMedia is an app for your computer that saves songs from Spotify, Apple " +
        "Music, Amazon Music and others as files, FLAC included. You need your subscription to that service (you most likely " +
        "have it already). DumpMedia itself is paid: monthly, or once for a lifetime licence, a small price for the convenience. " +
        "Put the files it makes in one of your music folders (Folders, above) and they play here as your own songs. A file " +
        "can't sound better than what the service streams", false) {}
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
    Line("Back up and restore", "Saves your playlists, favorites, plays, queues, settings, equalizer and imported histories " +
        "in one file, for moving to a new ${DEVICE} or after reinstalling. Your songs and sign-ins aren't included. A backup of " +
        "the phone's restores on the PC and the other way (this ${DEVICE}'s folders, sound output and the volumes and Custom EQs " +
        "you gave songs stay its own, and your songs there are matched to the same songs here). Restoring keeps what's already here alongside the backup, just in case", false) {}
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
    Line("Back up by itself", "Every day or every week the app saves a backup by itself (the same as Back up… makes) and keeps the newest five, so there is " +
        "always a recent one to go back to. They are kept in the app's own folder" + (if (onPhone) ", which goes when the app is uninstalled: use Save a copy to put the newest somewhere safe" else "") +
        ". It is made while the app is open", every != "off",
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
    Line("Notifications", if (on) "On: the player sits in your notifications and on the lock screen, with its " +
        "controls and shuffle and repeat buttons, so you can control music without opening the app"
        else "Off: the player isn't in your notifications or on the lock screen. Switch on and " +
        "Android asks you to allow them (only Android's own settings can turn them off again)", on) {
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
    if (onPhone) SubGroup("Lock screen and notification", ui) {
    val lock = P.on(P.LOCK_SCREEN)
    val allowed = org.omarchy.music.LockScreen.allowed(ctx)
    if (onPhone) Line("Lock screen player", when {
        lock && !allowed -> "Before this can work, Android needs you to allow the app full-screen notifications: tap Allow"
        lock -> "On: when the screen turns on while music plays, the full Now playing appears over the lock " +
            "screen, with the queue and lyrics. Tap ⌄ to go on to the normal lock screen"
        else -> "Shows the full Now playing, with the queue and lyrics, over the lock screen whenever the " +
            "screen turns on while music plays, so you can see and control it without unlocking"
    }, lock && allowed) {
        if (lock && !allowed) { Pill("Allow", quiet = true) { org.omarchy.music.LockScreen.askAllowed(ctx) }; Spacer(Modifier.width(6.dp)) }
        Switch(lock, { P.set(P.LOCK_SCREEN, it); if (it && !allowed) org.omarchy.music.LockScreen.askAllowed(ctx) }, colors = swColors())
    }
    // Keep playing: no other app taking the sound pauses the music (Android's way paused it, even for an app that then
    // played nothing, a car connecting nearby, say); a call is the only pause
    val keepOn = P.on(P.KEEP_PLAYING, true)
    if (onPhone) Line("Keep playing", if (keepOn) "On: no other app pauses the music. One that takes the sound for a moment " +
        "(voice typing, the assistant, a spoken direction) turns it down instead, and a call pauses it until the call is over. " +
        "Another app you start playing plays alongside it: pause the music yourself"
        else "Off: Android's way, as before: the music pauses whenever another app takes the sound, even an app that then plays nothing", keepOn) {
        Switch(keepOn, { P.set(P.KEEP_PLAYING, it) }, colors = swColors())
    }
    // Smoothest screen: only on a phone whose screen can show more than 60 pictures a second
    val hz = org.omarchy.music.ScreenRate.maxHz()
    val smooth = P.on(org.omarchy.music.ScreenRate.PREF)
    if (onPhone && hz > 60) Line("Smoothest screen ($hz Hz)", if (smooth) "On: the app asks the screen for its highest rate, $hz pictures a second, " +
        "so scrolling, the covers and the visualizer move more smoothly. It uses a little more battery, and Android can still hold it at 60 " +
        "(battery saver, or the phone's own motion setting on Standard)"
        else "Off: Android picks the rate, as always. Switch on to ask for $hz pictures a second while the app is on screen", smooth) {
        Switch(smooth, { P.set(org.omarchy.music.ScreenRate.PREF, it); org.omarchy.music.ScreenRate.apply(); Music.resumed++ }, colors = swColors())
    }
    val shuffleBtn = P.on(P.NOTIF_SHUFFLE, true)
    if (onPhone) Line("Shuffle button in the notification", if (shuffleBtn) "On: Shuffle is beside Repeat in the notification and on the lock " +
        "screen. Switch off to have a Download button there instead (Android has room for only two of the app's own buttons)"
        else "Off: while a streamed song you don't have is playing, a Download button is there instead of Shuffle, in the " +
        "notification and on the lock screen: it keeps the song without opening the app. For any other song Shuffle stays. " +
        Music.downloadNowNote().let { if (it.isEmpty()) "Now: Download is showing" else "Now: Shuffle is showing, because $it" }, shuffleBtn) {
        Switch(shuffleBtn, { P.set(P.NOTIF_SHUFFLE, it); Music.musicVersion++ }, colors = swColors())
    }
    }
    SubGroup("Bluetooth and outputs", ui) {
    if (onPhone) AutoMonoLines()
    MonoLine()
    IgnoreBtLines(ui)
    NewestBtLine()
    if (onPhone) CarFirstLine()
    if (onPhone) CarMarkLine()
    }
    SubGroup("Queue and shuffle", ui) {
    // How Shuffle picks: three ways (until 4.0.17 a Smart shuffle switch: on is Smart, off is Random)
    var shuffleWay by remember { mutableStateOf(org.omarchy.music.Neglected.mode()) }
    Line("Shuffle", "How Shuffle picks, everywhere it is used. Random: pure chance, every song as likely as the next. Smart: favors songs you love (ones you " +
        "play a lot) that you haven't heard in a while, so they come up more often. Unheard and neglected: only songs you haven't heard in a long time or at all, " +
        "the never played first, then the ones heard longest ago, loosely shuffled. A song you have heard is left out of every shuffle, of any list, until all the " +
        "others of that list have been heard too, then it goes round again, so a shuffled list can be shorter than the list it came from. It remembers across " +
        "queues and restarts, and goes by your stats (Last.fm, your imports) and the plays here; a song you skip isn't counted as heard",
        shuffleWay != org.omarchy.music.RestedRules.RANDOM) {
        ChoicePill(org.omarchy.music.RestedRules.MODES, shuffleWay) { shuffleWay = it; org.omarchy.music.Neglected.setMode(it) }
    }
    Line("Move, don't duplicate", "What Play next and Add to queue do with a song that's already waiting in the queue. " +
        "Off: it is put in again, so it plays where you put it and again where it was. On: it is moved to where you put " +
        "it, so it's in the queue once", P.on(P.QUEUE_MOVE)) {
        Switch(P.on(P.QUEUE_MOVE), { P.set(P.QUEUE_MOVE, it) }, colors = swColors())
    }
    // Transition pairs: a song that is always followed by another
    run {
        val n = org.omarchy.music.TransitionPairs.all().size
        Line("Transition pairs", "Two songs that run into each other so well that they belong together: pick a song, then the song that must follow it (songs of yours, or ones you stream). " +
            "Whenever the first plays, the second is put next in the queue, shuffled or not. Each pair has its own choice, asked as you add it: " +
            "No crossfade (the two run straight on, for songs that transition into each other) or keep crossfade (for two songs you just want to hear together " +
            "every time; recommended if they don't transition well). For songs you stream, crossfade needs Fetch the next song ahead on (below). " +
            org.omarchy.music.TransitionPairRules.count(n), n > 0) { Pill(if (n > 0) "Edit…" else "Add…", quiet = n > 0) { ui.transitionPairs = true } }
    }
    Line("Smart transitions", "Skips the crossfade (Equalizer › Song crossfade) between songs from the same album, so albums that flow from one " +
        "track into the next (live albums, mixes) stay seamless, while other songs still crossfade. It goes well with Transition pairs: " +
        "those are for two songs that flow but aren't side by side on one album", P.on(P.SMART_TRANSITIONS)) {
        Switch(P.on(P.SMART_TRANSITIONS), { Music.setOpt(P.SMART_TRANSITIONS, it) }, colors = swColors())
    }
    // Swipe a song (the phone): what a swipe to each side of a song's row does
    if (onPhone) {
        val right = SwipeActions.right(); val left = SwipeActions.left()
        Line("Swipe a song", "Drag a song's row to the right or the left and let go, and it does what you choose here: add it to the queue, play it next, " +
            "put it on Listen later, favorite it, or add it to a playlist. Both start on Nothing. A short drag does nothing, and scrolling isn't affected",
            right.isNotEmpty() || left.isNotEmpty()) {}
        listOf("Swipe right" to SwipeActions.RIGHT, "Swipe left" to SwipeActions.LEFT).forEach { (name, side) ->
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = T.body, modifier = Modifier.weight(1f))
                ChoicePill(SwipeActions.CHOICES, if (side == SwipeActions.RIGHT) right else left) { SwipeActions.set(side, it) }
            }
        }
    }
    var streamAhead by remember { mutableStateOf(org.omarchy.music.Prefs.on(org.omarchy.music.PlaybackCore.STREAM_AHEAD, true)) }
    Line("Fetch the next song ahead", "For songs you stream: while a song plays, the one after it in the queue is fetched whole, so it starts at once " +
        "with no wait and can't stall halfway. Nothing is kept: only the last few are in the app's cache. It uses the same data as playing the song " +
        "would, plus a song's worth when you skip one that was fetched; switch it off on a small data plan. Songs you have as files never need it. " +
        "It must be on for Song crossfade to work with songs you stream", streamAhead) {
        Switch(streamAhead, { streamAhead = it; org.omarchy.music.Prefs.set(org.omarchy.music.PlaybackCore.STREAM_AHEAD, it) }, colors = swColors())
    }
    Line("Continue where you left off", "Stop on the PC and open the phone, or the other way round, and the app offers to carry on " +
        "with the same song at the same spot. It needs the phone paired with the PC (Play on) and both on the same home network", P.on(P.CONTINUE)) {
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
    Line("Wake-up timer", "At the time you set, the app starts playing the playlist you choose (or a hundred of your songs, shuffled). It is a timer inside " +
        "the app, not the $DEVICE's alarm clock: it goes off only while Radon Player is running" + (if (onPhone) ", so leave the app open (on its stand, charging); " +
        "if the phone has closed the app overnight it won't go off. Don't rely on it for something you can't be late for" else ""), wakeOn,
        note = if (!wakeOn) "" else if (wakeAt == null) "Type a time like 7:30" else "Every day at ${org.omarchy.music.WakeUpRules.shown(wakeAt)}") {
        Switch(wakeOn, { wakeOn = it; PR.set(W.ON, it) }, colors = swColors())
    }
    if (wakeOn) Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(110.dp)) { Field(wakeTime, "7:30") { wakeTime = it.take(5); PR.setText(W.TIME, wakeTime) } }
        ChoicePill(listOf("" to "Your songs, shuffled") + Music.lists.all().filter { it.smart == null }.map { it.id to it.name }, wakeWhat) { wakeWhat = it; PR.setText(W.WHAT, it) }
    }
    // New releases looked for by the app itself, once a day
    var relAuto by remember { mutableStateOf(PR.on(org.omarchy.music.NewReleases.AUTO)) }
    Line("New releases by themselves", "On: once a day while the app is open it looks at what your artists put out in the last week (the artists of the songs you have as " +
        "files or downloads, and of the songs in your Radon Player playlists; a playlist that is only on a streaming service doesn't count). What is new goes under the " +
        "bell on the New releases screen, which shows how many there are; no notification is sent. Each release is listed once. The look takes a few minutes in the " +
        "background with a big library", relAuto) {
        Switch(relAuto, { relAuto = it; PR.set(org.omarchy.music.NewReleases.AUTO, it) }, colors = swColors())
    }
    }
}


/** Settings › Personalization (also the Now playing look pane): Look, Theme, the Now playing look's fallback, and Now
 *  playing's background and visualizer. */
@Composable
fun PersonalizationLines(ui: Ui) {
    // A preset put on: every line below starts again from the new choices
    androidx.compose.runtime.key(MyPresets.applied) { PersonalizationBody(ui) }
}

@Composable
private fun PersonalizationBody(ui: Ui) {
            SubGroup("Presets, look, theme and layout", ui) {
            TransferLine(ui, org.omarchy.music.PersonalSendRules.PRESETS)
            // Vibrancy: the app's own colours stronger, from as they are to as strong as they go
            run {
                val pct = org.omarchy.music.VibrancyRules.percent(Vibrancy.amount)
                Line("Vibrancy", "How strong the app's colours are: the look's background and accent, the scenes, the visualizers and the " +
                    "effects' own colours, on lyrics cards and clips too. 0% is the colours as they are made; 100% is as strong as they go. " +
                    "Album covers and pictures stay as they are, and so do white, grey and black", pct != 0) {}
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Slider(pct.toFloat(), { Vibrancy.set(Math.round(it / 5f) * 5f / 100f) }, valueRange = 0f..100f, steps = 19,
                        colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                        modifier = Modifier.weight(1f))
                    Text("$pct%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
                    if (pct != 0) Pill("0%", quiet = true) { Vibrancy.set(0f) }
                }
            }
            PresetShuffleLines()
            // Every theme and look of the app's screens in one place (the Visualizer's own looks stay on the Visualizer).
            Text("Look picks the colours, Theme how things are drawn (corners, type, spacing) and Layout where they are: any of " +
                "each goes with any other. The Now playing look takes the colours of the song's cover; every other look keeps its " +
                "own, and Now playing's song name, buttons, seek bar and lyrics are in the look's colour.", style = T.sub, modifier = Modifier.padding(top = 8.dp))
            PresetLines(ui)
            Line("Look", "How the app is coloured: Light, Dark, Now playing (every screen matches the cover of the song " +
                "that's playing, the way the Now playing screen is), or one of the others, from Midnight to Bubblegum",
                false, note = Looks.describe(Music.look)) {
                // Right-click (or hold) one: ★ Favourite (to the top), or Delete one you made
                ChoicePill(Favs.sorted(Favs.LOOKS, Looks.ALL), Music.look, group = { MenuGroups.look(it) }, swatch = { k -> Looks.swatch(k).let { it.first to SolidColor(it.second) } },
                    describe = { lookDesc(it) }, preview = { LookPages(it) }, kind = Favs.LOOKS, menu = { k, l -> Favs.menu(Favs.LOOKS, k, l) }) { Music.chooseLook(it) }
            }
            // The app's style, apart from its colours: kept with the other settings (so backups and Sync carry it too).
            val theme = org.omarchy.music.Prefs.text(Themes.PREF, Themes.STANDARD).takeIf { Themes.known(it) } ?: Themes.STANDARD
            Line("Theme", "How the app is drawn, whatever its colours: its corners, type, spacing, cards and lines",
                false, note = Themes.of(theme)?.desc.orEmpty()) {
                ChoicePill(Favs.sorted(Favs.THEMES, Themes.menu()), theme, group = { MenuGroups.theme(it) }, describe = { Themes.of(it)?.desc.orEmpty() }, preview = { ThemePages(it) },
                    kind = Favs.THEMES, menu = { k, l -> Favs.menu(Favs.THEMES, k, l) }) {
                    org.omarchy.music.Prefs.setText(Themes.PREF, it) }
            }
            // Where things are on the screen, apart from colours and drawing: any layout goes with any look and theme
            val lay = UiLayouts.current
            Line("Layout", "Where things are on the screen: how you get around (the ☰ menu, a bar along the bottom, a rail " +
                "down the side or tabs along the top), the mini player and how Now playing is arranged. Every layout has every " +
                "feature: what isn't on its bar is in the ☰ menu", false, note = lay.explain()) {
                fun of(k: String) = UiLayouts.all().firstOrNull { it.key == k }
                ChoicePill(Favs.sorted(Favs.LAYOUTS, UiLayouts.MENU), lay.key, group = { MenuGroups.layout(it) }, describe = { of(it)?.explain().orEmpty() },
                    preview = { k -> of(k)?.let { LayoutPages(it) } }, thumb = { k -> of(k)?.let { LayoutThumb(it) } },
                    later = true, kind = Favs.LAYOUTS, menu = { k, l -> Favs.menu(Favs.LAYOUTS, k, l) }) { UiLayouts.choose(it) }
            }
            }
            SubGroup("Scenes and effects", ui) { TransferLine(ui, org.omarchy.music.PersonalSendRules.SCENES); EffectsLines() }
            ColoursLines(ui)
            SubGroup("Now playing's visualizer", ui) { NowPlayingLookLines() }
            SubGroup("Wrapped, lyrics cards and clips", ui) { CardStyleLines() }
            SubGroup("Widgets", ui) { WidgetLines() }
            SubGroup("Menus", ui) { SongMenuLine(); MenuEntriesLines() }
            SubGroup("Creation tools and sharing", ui) { MakerLines(ui) }
}

/** Settings › Personalization › Menus: the song options menu made shorter. */
@Composable
private fun SongMenuLine() {
    // Song options menu: the options you never use left out of it
    run {
        val left = org.omarchy.music.MenuOptionsRules.parse(org.omarchy.music.Prefs.text(org.omarchy.music.MenuOptionsRules.PREF))
        Line("Song options menu", "The menu that opens for a song (⋯, a long press, a right-click) or for the songs you selected has a lot in it. " +
            "Untick the options you never use and it gets shorter, and move the ones you use most to the top with the arrows; nothing is taken away, a tick puts one back, and the menu says at its foot when " +
            "some are hidden. Play, Select… and the options of the place you are in (Remove from this playlist…) are always there",
            left.isNotEmpty(), note = org.omarchy.music.MenuOptionsRules.note(left, org.omarchy.music.MenuOptionsRules.order(org.omarchy.music.Prefs.text(org.omarchy.music.MenuOptionsRules.ORDER)))) {
            Pill("Choose…") { Ui.current?.menuEdit = true }
        }
    }
}

/** Settings › Personalization › Effects: the looks' own effects, or any of them with any look or theme. */
/** Transfer: this group of Personalization copied whole from the phone or the PC to the other, with nothing else synced
 *  (PersonalSend). You pick which one is the main one: the other's are replaced by its. */
@Composable
private fun TransferLine(ui: Ui, group: String) {
    val R = org.omarchy.music.PersonalSendRules
    val send = org.omarchy.music.PersonalSend
    val scenes = group == R.SCENES
    Line(if (scenes) "Transfer scenes and effects" else "Transfer presets, looks, themes and layouts",
        (if (scenes) "Your own scenes and the ready-made ones you edited, the ones out of the rotation, your favourite scenes, the cover colours you corrected, " +
            "and your favourite and hidden effects"
        else "Your own presets, looks, themes and layouts, the ready-made presets as you edited them, your saved look colours, and each menu's favourites and hidden choices") +
            ": copied from the phone or the PC to the other, without syncing anything else. The one you pick is the main one: the other's are replaced by its " +
            "(what only the other had of these is gone)" + (if (scenes) ", except the cover colours you corrected: those of both devices are put together, so none is lost " +
            "(a song corrected on both keeps the main one's)" else "") + ". What each device is wearing now (its look, theme, layout and effects) stays as it is.",
        true, note = send.busy ?: "") {
        if (send.busy != null && !onPhone) Pill("Cancel", quiet = true) { send.cancel() }
        else Pill("Transfer…") {
            fun go(main: String) {
                val from = if (main == "phone") "the phone" else "the PC"; val to = if (main == "phone") "the PC" else "the phone"
                ui.confirm = "Copy the ${R.name(group)} from $from to $to? The ones on $to are replaced by $from's; nothing else is synced." to { send.start(group, main) }
            }
            ui.choices = "Which one is the main one (the one to copy from)?" to listOf("The phone" to { go("phone") }, "The PC" to { go("pc") })
        }
    }
}

@Composable
private fun EffectsLines() {
    // Scenes from the cover: with the Now playing look, each song's cover picks the effects and the two visualizers too
    val scenes = CoverScene.on()
    val sc = CoverScene.now
    Line("Scenes from the cover", "With the Now playing look: each song's cover picks a whole scene to go with its colours, the effects behind " +
        "everything and Now playing's two visualizers, all in the cover's colour, so the app changes with every song. There are 85 scenes, five for " +
        "each colour, and one of the five is picked by chance each time: red may be Embers, Volcano, Theatre, Fire dance or Red planet, blue Rain, " +
        "Thunderstorm, City night, Denim or Arcade, and so on round twelve colours, with five each as well for covers that are black-and-white, grey, " +
        "misty, very dark or very pale. The effects and visualizers you picked yourself are kept " +
        "and come back when this is off. The preset Follows the cover turns it on with the Now playing look",
        scenes, note = if (!scenes) "" else if (Music.look != Looks.NOW_PLAYING) "Waiting for the Now playing look: put it on under Look" else if (sc == null) "Play a song with a cover to see one" else "Now: ${sc.name}") {
        Switch(scenes, { CoverScene.set(it); MyPresets.applied++ }, colors = swColors())
    }
    // Sub-colours: the scene's backdrop through the cover's sub-colours, or its main colour alone
    val subs = CoverScene.subsOn()
    Line("Sub-colours in scenes", "With Scenes from the cover: the cover's main colour (the one there is most of) picks the scene, and the backdrop " +
        "behind everything runs from it, at the top and most of the way down, into the cover's sub-colours (the next colours there are most of). " +
        "Off: the backdrop is the main colour alone, so the main colour decides the whole scene. The sub-colours are still read and kept, the ones " +
        "you gave a song in Scene colour correction too, and come back when this is on again",
        subs, note = if (!subs) "Main colour only" else "") {
        Switch(subs, { CoverScene.setSubs(it) }, colors = swColors())
    }
    // Preview: every scene to look at, and what may come up (⋯ on one: out of the rotation, edit, favourite). Custom: one of your own
    if (!LocalFavOnly.current || "Scenes from the cover" in SettingFavs.of()) {
        val rows = SceneBook.rows()
        val section = remember(rows) { rows.associate { it.key to it.section } }
        val colour = remember(rows) { rows.associate { it.key to it.colour } }
        val nowKey = sc?.let { s -> rows.firstOrNull { r -> !r.key.startsWith("fav:") && org.omarchy.music.SceneBookRules.sceneOf(r.key, SceneBook.mine())?.first == s }?.key }.orEmpty()
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ChoicePill(rows.map { it.key to it.label }, nowKey, title = "Preview", group = { section[it] ?: org.omarchy.music.SceneBookRules.DEFAULT }, subgroup = { colour[it].orEmpty() },
                describe = { SceneBook.describe(it) }, preview = { ScenePreviewOf(it) }, menu = { k, _ -> SceneBook.menu(k) }, editor = { k, done -> SceneEditInline(k, done) }, starGroup = false,
                several = listOf<Pair<String, (List<String>) -> Unit>>("★ Favourite" to { SceneBook.favMany(it, true) }, "☆ Unfavourite" to { SceneBook.favMany(it, false) },
                    "Take out of the rotation" to { SceneBook.outMany(it, true) }, "Put back in the rotation" to { SceneBook.outMany(it, false) })) { k ->
                // (a tap shows its picture; with Scenes from the cover on and a song playing, it is put on the whole app too, until the next album)
                org.omarchy.music.SceneBookRules.sceneOf(k, SceneBook.mine())?.first?.let { CoverScene.tryOn(it) }
            }
            ChoicePill(SceneBook.colourOptions, "", title = "Custom", swatch = { SceneBook.colourSwatch(it) }) { k ->
                k.toIntOrNull()?.let { SceneBook.choosing = it }   // (then: which of that colour's scenes to start from)
            }
        }
        Text("Preview lists every scene, each section folded by colour (open Default scenes, then Red, to see red covers' scenes): tap one to see it (on the phone ⋯ beside it, on the PC a right-click, takes it out of the rotation, " +
            "edits it or makes it a favourite). Custom makes a scene of your own for a colour you pick: it lists that colour's scenes, yours too, to pick the one yours starts from. The ready-made scenes always stay in the list: " +
            "editing one makes a copy of yours that comes up in its place.", style = T.sub, modifier = Modifier.padding(bottom = 6.dp))
    }
    var own by remember { mutableStateOf(LookFx.ownOn()) }
    var picked by remember { mutableStateOf(LookFx.picked()) }
    Line("Look's own effects", "On: each look keeps its own effects (the galaxy looks' stars, a look of yours with its " +
        "effects). Off: no look's own effects; the ones you pick below go with any look or theme instead", own) {
        Switch(own, { own = it; LookFx.setOwn(it) }, colors = swColors())
    }
    if (!own) Line("Effects", "Drawn over the background, behind everything else, with the ready-made looks, any theme " +
        "and layout (a look you made keeps its own effects). Pick as many as you like; point at one (on the PC) to see it", false) {
        ChoicePill(Favs.sorted(Favs.EFFECTS, LookFx.MENU), "", group = { MenuGroups.effect(it) }, describe = { LookFx.describe(it) }, preview = { FxPages(it, with = picked) }, chosen = LookFx.keys(picked),
            kind = Favs.EFFECTS, menu = { k, l -> Favs.menu(Favs.EFFECTS, k, l) }) {
            LookFx.toggle(it); picked = LookFx.picked(); fxTick++
        }
    }
}

/** Bumped when the effects picked change, for Colours to list them again. */
private var fxTick by mutableStateOf(0)

/** Settings › Personalization › Colours: every colour you can change, in one place, without making anything again: each
 *  visualizer in use (Now playing's, its bottom one with Dual, the Visualizer tab's), every visualizer at once, and each
 *  effect you have on. A visualizer's colour here goes over the one it was made with, which stays its default (As it
 *  comes puts that back). */
@Composable
private fun ColoursLines(ui: Ui) = SubGroup("Colours", ui) {
    fxTick; MyPresets.applied
    if (CoverScene.now != null) Text("Scenes from the cover is on: the effects and visualizers take the cover's colour. The colours you set here " +
        "come back when it's off", style = T.sub.copy(color = C.accent), modifier = Modifier.padding(vertical = 6.dp))
    var all by remember { mutableStateOf(org.omarchy.music.Prefs.text(Vis.COLOR)) }
    val accent = C.accent
    Line("Every visualizer", "The colour every visualizer is drawn in, unless it was made with one of its own or you set one for it below " +
        "(the Visualizer tab's colour)", false) {
        // Each colour shown first on the visualizer in use (tap once to see it, again to pick it), as the other menus
        val shown = Vis.nowStyle().takeIf { it != "slim" && it != "off" } ?: Vis.style()
        ChoicePill(Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), all.ifEmpty { Vis.color() }, group = { MenuGroups.visColour(it) }, swatch = { visSwatch(it, accent) },
            preview = { VisColourPages(shown, it) },
            kind = Favs.VIS_COLOURS, menu = { k, l -> Favs.menu(Favs.VIS_COLOURS, k, l) }) { org.omarchy.music.Prefs.setText(Vis.COLOR, it); all = it }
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
    if (LookFx.ownOn()) Text("Effects: each look's own effects keep the look's colours. Switch Look's own effects off (above) to pick " +
        "effects of your own and colour each one here", style = T.sub, modifier = Modifier.padding(vertical = 6.dp))
    else if (LookFx.keys(picked).any { it != "stars" }) FxColors(picked) { p ->
        org.omarchy.music.Prefs.setText(LookFx.PICK, p.joinToString(";")); fxTick++; org.omarchy.music.Music.applyLook()
    }
    else Text("Effects: none on. Pick some under Effects (above) and each gets its own colour here", style = T.sub, modifier = Modifier.padding(vertical = 6.dp))
}

/** One visualizer's colour in Colours: As it comes (the colour it was made with, else every visualizer's), or any colour. */
@Composable
private fun VisColourLine(title: String, key: String, made: String) {
    var set by remember(key) { mutableStateOf(Vis.colorSet(key)) }
    val accent = C.accent
    val comes = "As it comes (" + (VIS_COLORS.firstOrNull { it.first == made }?.second ?: "every visualizer's colour") + ")"
    Line(title, "Its own colour, without making it again or changing it. As it comes is the colour it was made with" +
        (if (made.isEmpty()) ", here every visualizer's" else ""), false) {
        // Each colour shown first on this visualizer (tap once to see it, again to pick it); As it comes in its own colour
        val style = key.substringBefore('#')
        ChoicePill(listOf("" to comes) + Favs.sorted(Favs.VIS_COLOURS, VIS_COLORS), set, swatch = { k -> if (k.isEmpty()) null else visSwatch(k, accent) },
            preview = { k -> val c = k.ifEmpty { made.ifEmpty { Vis.color() } }
                if (Around.isAround(style)) AroundPreview(style, c) else VisColourPages(style, c) }, favKind = Favs.VIS_COLOURS) {
            Vis.setColorFor(key, it); set = it }
    }
}

/** A look's description for its menu (the Now playing look's own, and yours). */
private fun lookDesc(k: String): String = Looks.describe(k).ifEmpty {
    if (k == Looks.NOW_PLAYING) "Every screen takes the colours of the cover of the song that's playing" else "" }

/** Settings › Look for Now playing: its background, and the visualizer behind it. */
/** Settings › General, under Size of Now playing: two sliders, Now playing's visualizer size and the album cover's size,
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
    Line("Now playing visualizer size", "The visualizers on Now playing alone, smaller or bigger: over the cover, round it and " +
        "along the bottom (full screen ones still fill the screen). 100% is the usual size", vis != 100) {}
    slider(vis, R.VIS_MIN, R.VIS_MAX, R.VIS_PREF)
    Line("Album cover size", "The album cover on Now playing alone, smaller: 100% fills the room it has (as it always did)",
        cover != 100) {}
    slider(cover, R.COVER_MIN, R.COVER_MAX, R.COVER_PREF)
}

/** Settings › Personalization › Widgets: the Visualizer widget's visualizer and colour, and every widget in the app's
 *  look (the phone's home screen widgets and the PC's desktop ones alike). See [WidgetLook]. */
@Composable
private fun WidgetLines() {
    var vis by remember { mutableStateOf(org.omarchy.music.Prefs.text(WidgetLook.VIS)) }
    var colour by remember { mutableStateOf(org.omarchy.music.Prefs.text(WidgetLook.VIS_COLOR)) }
    var look by remember { mutableStateOf(WidgetLook.copyLook()) }
    val widgets = if (onPhone) "home screen widgets" else "desktop widgets"
    Line("Widgets in the app's look", "On: every one of your $widgets wears the app's look: the preset's when one is on, " +
        "else the look you picked (its background, writing and accent; the Now playing look in the cover's colours). Only " +
        "the look: no effects or moving backgrounds. Off: the colour of the cover playing, as always. Your phone and PC share " +
        "this", look, note = if (look) WidgetLook.copying() else "") {
        Switch(look, { look = it; org.omarchy.music.Prefs.set(WidgetLook.LOOK, it) }, colors = swColors())
    }
    if (onPhone) return   // (the Visualizer widget is the PC's: the phone has none)
    Line("Visualizer widget", "What the Visualizer widget shows. Same as Now playing (the first choice) follows Now playing's " +
        "visualizer, and its Dual bottom one, whenever you change it there; Now playing's Off shows the Visualizer tab's. " +
        "Or pick one for the widget alone", false) {
        val group: (String) -> String = { k -> if (k == org.omarchy.music.WidgetVisRules.TAB) "Basics" else MenuGroups.vis(k) }
        ChoicePill(WidgetLook.VIS_CHOICES.take(2) + Favs.sorted(Favs.VIS, WidgetLook.VIS_CHOICES.drop(2)), vis, group = group, preview = { k -> if (k.isNotEmpty() && k != org.omarchy.music.WidgetVisRules.TAB) VisPages(k) }, favKind = Favs.VIS) {
            vis = it; org.omarchy.music.Prefs.setText(WidgetLook.VIS, it)
        }
    }
    Line("Visualizer widget's colour", "Same as the app draws it, or a colour for the widget alone", false) {
        val accent = C.accent
        ChoicePill(WidgetLook.COLOR_CHOICES.take(1) + Favs.sorted(Favs.VIS_COLOURS, WidgetLook.COLOR_CHOICES.drop(1)), colour, group = { k -> if (k.isEmpty()) "Basics" else MenuGroups.visColour(k) },
            swatch = { k -> if (k.isEmpty()) null else visSwatch(k, accent) },
            preview = { k -> if (k.isNotEmpty()) VisColourPages(vis.takeIf { it.isNotEmpty() && it != org.omarchy.music.WidgetVisRules.TAB } ?: Vis.nowStyle(), k) }, favKind = Favs.VIS_COLOURS) {
            colour = it; org.omarchy.music.Prefs.setText(WidgetLook.VIS_COLOR, it)
        }
    }
}

@Composable
private fun NowPlayingLookLines() {
    // Dual: a style in the middle and one along the bottom at once. With it on,
    // its two pickers take the place of Now playing visualizer's one
    var dual by remember { mutableStateOf(Vis.nowDual()) }
    var around by remember { mutableStateOf(Around.style()) }
    // Around the cover: thirty visualizers made to go round the cover, never over it; on, no middle one is drawn
    // (With Dual on, In the middle offers these too, so the switch is only here without it)
    if (!dual) Line("Around the cover", "On: a visualizer goes round the album cover on Now playing, from its edge outward, never over " +
        "it, and follows the cover's shape and size from the layout (square, rounded, a circle like a record). It takes the " +
        "middle's place: the middle visualizers aren't drawn while it's on; the one along the bottom still is", around.isNotEmpty()) {
        Switch(around.isNotEmpty(), { on -> val k = if (on) AROUND_STYLES.first().first else ""; Around.set(k); around = k }, colors = swColors())
    }
    if (!dual && around.isNotEmpty()) Line("Round the cover", "Which one goes round the cover: the thirty, and yours made from them " +
        "(Make your own, with Around the cover on). Its colour is in Colours", false) {
        AroundPicker(around) { around = it }
    }
    if (!dual) Line("Now playing visualizer", "What moves with the music on Now playing: the slim bars, nothing, or any of the " +
        "Visualizer's styles. Round ones (Circle, Ring, Particles, Pulse, Starfield, Sunburst, Galaxy, Flower, Vinyl, XY scope, Kaleidoscope, Tunnel) play in the middle of the cover, bright, the rest along the bottom. It takes the " +
        "colour picked in the Visualizer (Look's colour is the cover's here). (Now playing's visualizer button opens the Visualizer tab)", false) {
        var now by remember { mutableStateOf(Vis.nowStyle()) }
        ChoicePill(Favs.sorted(Favs.VIS, NP_VIS_STYLES), now, group = { MenuGroups.vis(it) }, preview = { VisPages(it) },
            kind = Favs.VIS, menu = { k, l -> if (k == "slim" || k == "off") emptyList() else Favs.menu(Favs.VIS, k, l) }) { org.omarchy.music.Prefs.setText(Vis.NOW, it); now = it }
    }
    Line("Dual visualizer", "Two at once on Now playing: one in the middle (over the cover) and another along the bottom, " +
        "each picked below in place of Now playing visualizer" + (if (around.isNotEmpty()) ". With Around the cover on, only the bottom one is drawn" else ""), dual) {
        Switch(dual, { dual = it; Vis.setNowDual(it) }, colors = swColors())
    }
    // Dual's middle: one over the cover, or one that goes round it and never over it (Around the cover's, yours too)
    if (dual) Line("In the middle", "Dual's style in the middle of Now playing: over the cover, or (under Around the cover) round " +
        "it, never over it, in the cover's shape", false) {
        var mid by remember { mutableStateOf(around.ifEmpty { Vis.nowStyle() }) }
        ChoicePill(Favs.sorted(Favs.VIS, Vis.MIDDLE_STYLES + AROUND_ALL), mid, group = { if (Around.isAround(it)) "Around the cover" else MenuGroups.vis(it) },
            preview = { k -> if (Around.isAround(k)) AroundPreview(k) else VisPages(k) },
            menu = { k, l -> if (k.startsWith("myvis-")) Favs.menu(Favs.VIS, k, l) else emptyList() }, favKind = Favs.VIS) { k ->
            if (Around.isAround(k)) { Around.set(k); around = k }
            else { org.omarchy.music.Prefs.setText(Vis.NOW, k); Around.set(""); around = "" }
            mid = k
        }
    }
    if (dual) Line("Along the bottom", "Dual's style along the bottom of Now playing", false) {
        var bottom by remember { mutableStateOf(Vis.nowBottom()) }
        ChoicePill(Favs.sorted(Favs.VIS, Vis.BOTTOM_STYLES), bottom, group = { MenuGroups.vis(it) }, preview = { NowVisPreview(it) }, favKind = Favs.VIS) { org.omarchy.music.Prefs.setText(Vis.NOW_BOTTOM, it); bottom = it }
    }
    // How strongly it shows (was on Now playing's visualizer button, which opens the Visualizer tab now): 10% … 100%
    run {
        val pct = Math.round(Vis.nowStrength() * 100)
        Line("Visualizer strength", "How strongly Now playing's visualizer shows, from faint to full. 50% is the usual", pct != 50) {}
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Slider(pct.toFloat(), { org.omarchy.music.Prefs.setNum(Vis.NOW_STRENGTH, Math.round(it / 5f) * 5f / 100f) }, valueRange = 10f..100f, steps = 17,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("$pct%", style = T.time, modifier = Modifier.width(52.dp).padding(start = 8.dp))
            if (pct != 50) Pill("50%", quiet = true) { org.omarchy.music.Prefs.setNum(Vis.NOW_STRENGTH, 0.5f) }
        }
    }
}

/** Settings › Personalization › Wrapped, lyrics cards and clips: their styles, and what cards carry. */
@Composable
private fun CardStyleLines() {
    // Wrapped's look and the lyrics card's style, here too (they stay in Wrapped and the Lyrics card), so a preset keeps them
    Line("Wrapped style", "How Wrapped's slides look (the same as Style in Wrapped): the ready-made ones, Your look, and yours", false) {
        ChoicePill(Favs.sorted(Favs.WRAPPED, WS.STYLES), Music.wrappedStyle, group = { MenuGroups.wrapped(it) }, kind = Favs.WRAPPED, menu = { k, l -> Favs.menu(Favs.WRAPPED, k, l) },
            preview = { k -> WrapPages(k) }) { Music.chooseWrappedStyle(it) }
    }
    Line("Lyrics card style", "How lyrics cards look (the same as Style in the Lyrics card box): Your look, Now playing, 60 " +
        "ready-made styles and yours", false) {
        var card by remember { mutableStateOf(LyricsCards.picked()) }
        ChoicePill(Favs.sorted(Favs.CARDS, LyricsCards.menu()), card, group = { MenuGroups.card(it) }, describe = { LyricsCards.describe(it) },
            preview = { k -> PresetCard(k) },
            kind = Favs.CARDS, menu = { k, l -> Favs.menu(Favs.CARDS, k, l) }) { LyricsCards.pick(it); card = it }
    }
    // Song clips (a song's Options › Share a clip with sound; the Lyrics card's With the song's sound)
    val CR = org.omarchy.music.ClipRules; val P = org.omarchy.music.Prefs
    Line("Song clip style", "How a song clip's card looks (Share a clip with sound, in a song's Options: a short video of the cover, the song and a " +
        "seek bar, with the song playing). Every lyrics card style is here: Your look, Now playing, the 60 ready-made ones and the ones you make " +
        "under Make your own › New lyrics card", false) {
        var clip by remember { mutableStateOf(P.text(CR.STYLE)) }
        ChoicePill(listOf("" to "Same as the lyrics card") + Favs.sorted(Favs.CARDS, LyricsCards.menu()), clip, group = { if (it.isEmpty()) "" else MenuGroups.card(it) },
            describe = { if (it.isEmpty()) "Whatever style the lyrics card has" else LyricsCards.describe(it) }, favKind = Favs.CARDS) { P.setText(CR.STYLE, it); clip = it }
    }
    Line("Song clip length", "How long a clip is when its box opens. There, Starts and Ends set it to anything from 3 seconds to a minute", false) {
        var len by remember { mutableStateOf(SongClips.length()) }
        ChoicePill(CR.LENGTHS.map { it.toString() to "$it seconds" }, len.toString()) { len = it.toInt(); P.setNum(CR.LENGTH, len.toFloat()) }
    }
    var cardSound by remember { mutableStateOf(P.on(CR.CARD_SOUND)) }
    Line("Lyrics cards with sound", "On: a lyrics card is shared as a short video with the song playing, from the first line you tick to where the " +
        "last one stops (no seek bar on it). A song nobody has timed lyrics for still gets its sound: you set where it starts and ends. " +
        "The Lyrics card box has the same switch", cardSound) {
        Switch(cardSound, { cardSound = it; P.set(CR.CARD_SOUND, it) }, colors = swColors())
    }
    var cardPlays by remember { mutableStateOf(P.on(CR.CARD_PLAYS, true)) }
    Line("Plays on cards", "On: lyrics cards, picture cards and song clips say how often you have played the song, beside the artist " +
        "(“Saint Motel · 132 plays”). Off: only the artist", cardPlays) {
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
    Line("Mono", checked + (if (auto) "Auto mono has mono on now, whatever this switch says. "
        else if (on) "On: both sides of the music play in each ear. " else "Off: the music plays in stereo. ") +
        "Mixes the left and right sides into both ears, for when you have one earbud in, or a song puts something on one side only. " +
        "It is the same switch as the headphones button on Now playing" + (if (onPhone) ", and works by hand without Auto mono" else "") +
        ". While it is on, bit-perfect is set aside", on || auto) {
        Switch(on, { Music.setOpt(P.MONO, it) }, colors = swColors())
    }
}

/** Auto mono (the phone's: it goes by the Bluetooth earbuds connected to it). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutoMonoLines() {
    val P = org.omarchy.music.Prefs
    val auto = P.on(P.AUTO_MONO)
    val picked = P.text(P.AUTO_MONO_DEVICE)
    // The app's own mono (its sound processing), not Android's Mono audio: said, as Android's switch stays off and that
    // looked like it hadn't worked
    val own = ". This is the app's own mono: Android's Mono audio setting (in Accessibility) isn't changed and still " +
        "shows off, but the music does play in mono. Mono comes before bit-perfect: while mono is on, bit-perfect is set aside (it would pass the two sides on unmixed)"
    Line("Auto mono", when {
        !auto -> "Turns mono on by itself (both sides of the music in each ear, for when you only have one " +
            "earbud in) while the music plays on the Bluetooth earbuds you pick, and off again when they disconnect or the music moves to another output (the car, say, with both connected). Now playing's Mono " +
            "button still works by hand$own"
        picked.isEmpty() -> "Connect your Bluetooth earbuds, then pick them below so mono turns on whenever they're connected$own"
        org.omarchy.music.AutoMono.active -> "The music is playing on $picked, so mono is on$own"
        else -> "Mono turns on whenever the music plays on $picked, and off again when it disconnects or the music moves to " +
            "another output (the car, with both connected)$own"
    }, auto) {
        Switch(auto, { Music.setOpt(P.AUTO_MONO, it) }, colors = swColors())
    }
    if (auto) {
        val now = remember(auto, org.omarchy.music.AutoMono.active) { org.omarchy.music.AutoMono.connected() }
        androidx.compose.foundation.layout.FlowRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (now + listOf(picked)).filter { it.isNotEmpty() }.distinct().forEach { name ->
                Chip(name, name == picked) { P.setText(P.AUTO_MONO_DEVICE, name); org.omarchy.music.AutoMono.check() }
            }
            if (now.isEmpty() && picked.isEmpty()) Text("No Bluetooth earbuds connected right now", style = T.sub)
        }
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
        !on -> "When a Bluetooth device you pick (your car) connects, the music stays where it was (your headphones) instead " +
            "of going to it. The device still connects for everything else" + if (onPhone) " (calls, Android Auto's maps)" else ""
        picked.isEmpty() -> "Pick the devices to ignore below"
        ign.here.isNotEmpty() && ign.keptOn.isNotEmpty() -> "${ign.here} is connected: the music is kept on ${ign.keptOn}"
        ign.here.isNotEmpty() && ign.why.isNotEmpty() -> "${ign.here} is connected and has the music: ${ign.why}"
        else -> "On: the music stays where it is when ${picked.joinToString(", ")} connect" + if (picked.size == 1) "s" else ""
    }, on && picked.isNotEmpty()) {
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
        if (names.isEmpty()) Text("No Bluetooth devices seen yet: connect one (your car) once and it shows up here to pick", style = T.sub)
    }
    // Android still connects an ignored device for music and moves the sound to it and back: a stutter each time. Said
    // plainly, with the one way never to have it: switching the device's Media audio off yourself.
    if (onPhone) {
        val device = ign.here.split(", ").firstOrNull { it in picked } ?: picked.firstOrNull() ?: "the device"
        Text("Each time an ignored device connects or drops (driving or walking in and out of its range, over and over), " +
            "Android moves the sound to it and back, so the music can stutter for a moment. It always carries on by itself " +
            "straight away. Switching this off gives the car the music: the app pauses and plays once a few seconds after the " +
            "car is connected, so the car's sound starts. If the car still plays nothing, pause and play, and the sound comes back.",
            style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
        Text("No stutter at all? In Android's Bluetooth settings tap ⚙ beside $device and turn off Media audio (on Samsung: " +
            "Audio), leaving Calls on. It then never plays music, headphones or not." +
            if (ign.here.isNotEmpty()) " ${ign.here} is connected for music right now." else "",
            style = T.sub.copy(color = if (ign.here.isNotEmpty()) C.accent else C.muted), modifier = Modifier.padding(bottom = 6.dp))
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
            Text("With your headphones connected, a car can still be put in front of them by the phone and play the music. " +
                "Allow Nearby devices and the app asks Android to play on your headphones again each time (it sees which " +
                "Bluetooth devices are connected, nothing else, and doesn't look for new ones).",
                style = T.sub.copy(color = C.accent), modifier = Modifier.padding(bottom = 6.dp))
            Pill("Allow Nearby devices") { if (hasPermission(Perm.NEARBY)) ask.launch(Perm.NEARBY_SCAN) else askBoth.launch(Perm.NEARBY) }
            Spacer(Modifier.height(8.dp))
        }
    }
    Text(if (onPhone) "Phones decide how Bluetooth works, so this may not work on every phone. Many play to only one Bluetooth " +
        "device at a time and put the car in front of your headphones: the app then asks Android to play on your headphones " +
        "again (Android 14 on, with Nearby devices allowed), which can take a few seconds. With no headphones connected, the " +
        "music plays from the phone's own speaker, as it would with the ignored device not there. With Android Auto (wired or wireless) and the car " +
        "(or Android Auto) picked here, the map, calls and the rest stay on the car's screen while the music and the DJ play on " +
        "your headphones"
        else "The PC decides its default output; the app looks every few seconds, so the device may have the sound for a moment " +
        "first. The music goes back to the output it was on, as long as that's still there",
        style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
}

/** Is this a car? (the phone, while a Bluetooth output plays): off for every device until you turn it on, and
 *  remembered for each. A car has the car's EQ and counts for Car always wins. */
@Composable
private fun CarMarkLine() {
    val out = Music.outputNow
    if (!out.key.startsWith("bt:")) return
    val name = out.key.removePrefix("bt:")
    var car by remember(name, out.kind) { mutableStateOf(org.omarchy.music.IgnoreBt.isCar(name)) }
    Line("Is “$name” a car?", if (car) "Yes: it uses the car's EQ and counts as your car. Turn this off if it's headphones or a speaker"
        else "No: it's treated as headphones or a speaker. Turn this on if it's your car, so it gets the car's EQ", car) {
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
        !on -> "Whenever your car is connected (its Bluetooth or Android Auto), it has the music and its EQ, even with " +
            "headphones connected too"
        cars.isNotEmpty() -> "On: ${cars.joinToString(", ")} has the music whenever it's connected"
        else -> "On: Android Auto has the music whenever it's connected. For a car's own Bluetooth, turn on Is this a car? below while it plays"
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
        !on -> "With two Bluetooth devices connected (an earbud left on the seat and the car), the one that connected last " +
            "has the music, and its EQ" + if (onPhone) " (Android Auto counts as one)" else ""
        ign.newestNow.isNotEmpty() -> "${ign.newestNow} connected last, so it has the music" +
            if (ign.newestWhy.isNotEmpty()) " (not ${ign.newestWhy})" else ""
        else -> "On: when two are connected, the last to connect has the music. Ignored devices never do"
    }, on) {
        Switch(on, { ign.setNewest(it) }, colors = swColors())
    }
    Text(if (onPhone) "Apps can't disconnect a Bluetooth device, so the other one stays connected (for calls), but the music " +
        "and the DJ only play on the newest. If two connected while the app was closed, it can't tell which came last until " +
        "one reconnects. Samsung's Dual audio (Bluetooth › Advanced) plays to both at once: keep it off for this. Ignore " +
        "Bluetooth devices comes first: an ignored device never gets the music, even when it's the newest"
        else "Windows can't be told to disconnect a device, so the other one stays connected, but the music plays on the " +
        "newest. Ignore Bluetooth devices comes first: an ignored device never gets the music, even when it's the newest",
        style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
}

/** The Equalizer's crossfeed, crossfade (and its length) and smart transitions: each off until you turn it on. */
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
    row("Song crossfade", "Each song fades out as the next fades in, with no gap, over the length you set (1 to 12 " +
        "seconds)" + (if (Music.bitPerfect) ". It can't while bit-perfect is on" else "") +
        ". For songs you stream, Fetch the next song ahead must be on (Settings › Playback): crossfade needs a streamed song fetched whole, and that " +
        "setting is what fetches it. With it off, streamed songs don't crossfade. The first streamed song you start is fetched while it plays, which uses its data twice", P.CROSSFADE)
    if (P.on(P.CROSSFADE)) {
        val secs = P.num(P.CROSSFADE_SECS, 6f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Length", style = T.sub, modifier = Modifier.width(60.dp))
            Slider(secs, { P.setNum(P.CROSSFADE_SECS, it.roundToInt().toFloat()) }, valueRange = 1f..12f, steps = 10,
                colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f))
            Text("${secs.roundToInt()} s", style = T.time, modifier = Modifier.width(44.dp))
        }
    }
    // (Smart transitions: in Settings › Playback › Queue and shuffle since 6.1, beside Transition pairs)
    if (P.on(P.CROSSFADE)) Text("Songs of one album can be kept from crossfading (Smart transitions), and so can your Transition pairs (each pair's own choice): both are in Settings › Playback › Queue and shuffle.", style = T.sub)
}

/** Bit-perfect to a USB DAC, and ReplayGain. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundQuality(ui: Ui) {
    Line("Reset sound to defaults", "The playing output's equalizer back to flat, and crossfeed, mono, Detail, loudness compensation, " +
        "balance and tilt back to off. Your saved presets and other outputs' EQs are kept", false) {
        Pill("Reset…", quiet = true) { ui.confirm = org.omarchy.music.SoundReset.ASK to { org.omarchy.music.SoundReset.now() } }
    }
    val P = org.omarchy.music.Prefs
    SubGroup("Bit-perfect and your DAC", ui) {
    Line("Bit-perfect", Music.dacNote.ifEmpty {
        if (onPhone) "Sends each song to your USB DAC (an external sound card) exactly as it is, at its own " +
            "sample rate, for the purest sound. Nothing changes it: no EQ, no song volume, no speed. On phones whose Android " +
            "mixes all sound first (most Samsungs), the app takes the DAC over and streams to it itself (allow it once when asked): " +
            "other apps aren't heard through the DAC meanwhile. The DAC is held at its full level and the volume buttons turn the sound down in the app, so it is bit-perfect at full volume"
        else "Sends each song to your sound card or DAC exactly as it is, at its own sample rate, for the " +
            "purest sound. It uses exclusive mode, so no other sound on the PC is heard while it plays, and nothing changes the " +
            "music: no EQ, no song volume, no speed. It turns itself off when you close the window, quit or unplug a sound device, so other apps are heard again" },
        Music.bitPerfect) {
        Switch(Music.bitPerfect, { Music.chooseBitPerfect(it) }, colors = swColors())
    }
    Line("Bit-perfect by itself", "Turns bit-perfect on when the sound goes to a USB DAC and off when it goes anywhere else (Bluetooth headphones, the " +
        (if (onPhone) "phone's" else "PC's") + " speakers), so it's never left on by accident. Off: you switch bit-perfect yourself, above" +
        (if (onPhone) "" else ". (On the PC a DAC is any USB sound device; bit-perfect to the built-in sound card is switched by hand)"), P.on(P.BP_AUTO)) {
        Switch(P.on(P.BP_AUTO), { v ->
            P.set(P.BP_AUTO, v)
            if (v) org.omarchy.music.BitPerfectAutoRules.onSwitchedOn(Music.bitPerfect, Music.outputNow.kind)?.let { Music.chooseBitPerfect(it) }
        }, colors = swColors())
    }
    DacEqRow()
    }
    SubGroup("Clean sound", ui) {
    Line("Clip guard", "When a song's volume or the EQ would push the loudest moments (peaks) past the " +
        "maximum level, a limiter gently holds them down instead of letting them crackle. It only ever touches a peak that would " +
        "clip", P.on(P.CLIP_GUARD)) {
        Switch(P.on(P.CLIP_GUARD), { Music.setOpt(P.CLIP_GUARD, it) }, colors = swColors())
    }
    Line("Smooth distortion on loud songs", if (onPhone) "Some songs are mastered so loud that their peaks are cut off, " +
        "which can sound grainy. This rebuilds those peaks and leaves 3 dB of room so nothing clips. Everything plays a little " +
        "quieter while it's on (turn the volume up a notch). Off in bit-perfect"
        else "Some songs are mastered so loud that their peaks are cut off, which can sound grainy, and the EQ or a song's " +
        "volume makes it worse. This leaves 3 dB of room so nothing clips on top, and a limiter gently holds any peak that's left. " +
        "Everything plays a little quieter while it's on (turn the volume up a notch). Off in bit-perfect", P.on(P.SMOOTH_PEAKS)) {
        Switch(P.on(P.SMOOTH_PEAKS), { Music.setOpt(P.SMOOTH_PEAKS, it) }, colors = swColors())
    }
    Line("Dither", "When 16-bit (CD quality) music goes through the EQ, it's rounded off with a whisper of shaped " +
        "noise, so quiet fades stay smooth instead of grainy. Hi-res music is always dithered as it comes down to 16-bit (only bit-perfect to a USB DAC keeps every bit)", P.on(P.DITHER)) {
        Switch(P.on(P.DITHER), { Music.setOpt(P.DITHER, it) }, colors = swColors())
    }
    Line("High-quality resampling", if (onPhone) "When a CD-quality song's sample rate isn't the phone's own (44.1 kHz music on a " +
        "48 kHz phone), the app converts it with a long, sharp filter instead of Android's quicker one: cleaner highs. Songs already at the " +
        "phone's rate, and bit-perfect, are left untouched, so it's only used where it helps. From the next song"
        else "When a song's sample rate doesn't match your sound card's (44.1 kHz " +
        "music on a 48 kHz card), it's converted with a longer, sharper filter. You get cleaner highs for a little more work from the PC", P.on(P.HQ_RESAMPLE)) {
        Switch(P.on(P.HQ_RESAMPLE), { Music.setOpt(P.HQ_RESAMPLE, it) }, colors = swColors())
    }
    // The phone only: the phone maker's FLAC decoder (Samsung's c2.sec.flac.decoder on the owner's) was seen dropping
    // a block or two of a song now and then (a jump of a fifth to two fifths of a second). Android's own may not.
    if (onPhone) Line("Android's own FLAC decoder", "Your phone has its maker's FLAC decoder and Android's own. The maker's " +
        "is used at first; on some phones it drops a fraction of a second of a song now and then (a skip you can hear, " +
        "noted in Settings › Problems as a fault of the sound output). Turn this on to have FLACs decoded by Android's own. " +
        "From the next song. If songs sound wrong with it on, turn it off again", P.on(P.PLAIN_FLAC)) {
        Switch(P.on(P.PLAIN_FLAC), { Music.setOpt(P.PLAIN_FLAC, it) }, colors = swColors())
    }
    }
    SubGroup("Fuller sound", ui) {
    Line("Loudness compensation", "At low volume our ears lose bass and treble first, so music sounds thin. This lifts them " +
        "back by as much as the volume is turned down, and does nothing at full volume", P.on(P.LOUDNESS)) {
        Switch(P.on(P.LOUDNESS), { Music.setOpt(P.LOUDNESS, it) }, colors = swColors())
    }
    Line("Detail", "Brings forward background sounds, bass lines and small details: the stereo gets a touch wider, " +
        "presence and air (the upper mids and highs) lift a little, and the level drops to match so nothing clips", P.on(P.DETAIL)) {
        Switch(P.on(P.DETAIL), { Music.setOpt(P.DETAIL, it) }, colors = swColors())
    }
    }
}

@Composable
private fun FolderPicker() {
    var open by remember { mutableStateOf(false) }
    val pickFolder = rememberFolderPick { path -> if (path != null) Music.setFolders(Music.folders + path) }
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

/** A section of Settings: a row with its name and an arrow that folds it open or shut (all shut when Settings opens). */
@Composable
private fun Group(title: String, ui: Ui, content: @Composable () -> Unit) {
    if (LocalFavOnly.current) { content(); return }   // Favorite settings goes through every section, open or shut, for its starred lines
    val open = title in ui.settingsOpen
    val bg = if (C.apple && C.isLight) androidx.compose.ui.graphics.Color(0xFFF2F2F7) else C.light
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(R.card).background(bg)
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
    if (LocalFavOnly.current) { content(); return }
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
private fun Line(name: String, state: String, ok: Boolean, note: String = "", infoKey: String = name, actions: @Composable () -> Unit) {
    // The ☆ beside its name puts it in Favorite settings (the first section); there, only the starred ones are drawn
    SettingFavs.version
    val fav = name in SettingFavs.of()
    val favOnly = LocalFavOnly.current
    if (favOnly && (!fav || LocalFavFilter.current?.let { name !in it } == true)) return
    // The ⓘ beside the ☆ opens what the setting does, in full (SettingInfo): the row itself only says what it is doing
    // now. A setting with nothing written there yet shows its row's own text.
    var asked by remember(name) { mutableStateOf(false) }
    Row((if (favOnly) Modifier.layoutId("favline") else Modifier).fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = T.body.copy(fontSize = 16.sp), modifier = Modifier.weight(1f, fill = false))
                Text(if (fav) "★" else "☆", style = T.body.copy(fontSize = 16.sp, color = if (fav) C.accent else C.muted.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(start = 4.dp).clip(R.pill).clickable { SettingFavs.toggle(name) }.padding(horizontal = 8.dp, vertical = 2.dp))
                Box(Modifier.padding(start = 6.dp).clip(R.pill).clickable { asked = true }.padding(horizontal = 6.dp, vertical = 2.dp)
                    .semantics { contentDescription = "About $name" }) {
                    Box(Modifier.size(18.dp).border(1.2.dp, C.muted.copy(alpha = 0.8f), androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                        Text("i", style = T.sub.copy(fontSize = 12.sp, color = C.muted, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                    }
                }
            }
            if (note.isNotEmpty()) Text(note, style = T.sub.copy(color = C.fg), modifier = Modifier.padding(top = 2.dp))
            if (state.isNotEmpty()) Text(state, style = T.sub.copy(color = if (ok) C.accent else C.muted), modifier = Modifier.padding(top = 2.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) { actions() }
    }
    if (asked) {
        val about = org.omarchy.music.SettingInfo.of(infoKey, onPhone)
        AlertDialog(onDismissRequest = { asked = false }, containerColor = C.light,
            title = { Text(name, style = T.head) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (about.isNotEmpty()) Text(about, style = T.body)
                    val now = listOf(note, state).filter { it.isNotEmpty() }.joinToString("\n")
                    if (now.isNotEmpty()) {
                        if (about.isNotEmpty()) Text("Right now", style = T.sub.copy(color = C.muted), modifier = Modifier.padding(top = 14.dp))
                        Text(now, style = if (about.isEmpty()) T.body else T.sub.copy(color = if (ok) C.accent else C.fg), modifier = Modifier.padding(top = 2.dp))
                    }
                }
            },
            confirmButton = { TextButton({ asked = false }) { Text("Close", color = C.accent) } })
    }
}

/** A screen over everything, with ‹ and a name: Settings, the Equalizer. */
@Composable
fun FullScreen(title: String, close: () -> Unit, actions: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    PlatformBack { close() }
    Column(Modifier.fillMaxSize().background(C.bg).then(C.gradient?.let { Modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(it)) } ?: Modifier)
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

/** The DAC's own EQ (the presets set up in FiiO Control, kept in the DAC): on or off, and which preset, switched from
 *  here; shown while a DAC the app can switch is plugged in (a FiiO KA17). */
@Composable
private fun DacEqRow() {
    val D = org.omarchy.music.DacPeq
    LaunchedEffect(Unit) { D.refresh() }
    val dac = D.dac ?: return
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(R.card).background(C.light).border(1.dp, C.line, R.card)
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
            if (Music.bitPerfect) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(R.card).background(C.light)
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
                Row(Modifier.fillMaxWidth().clip(R.card).background(C.light).border(1.dp, C.line, R.card).clickable { outs = true }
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
            Column(Modifier.padding(top = 10.dp).clip(R.card).background(C.light.copy(alpha = if (C.isLight) 1f else 0.6f)).padding(vertical = 6.dp)) {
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
            Text("Between songs, and on headphones", style = T.section, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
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
    Line("Dual volume", if (dual) "On: a song with its own volume (Volume… in its menu) plays at that volume with the Boost on " +
        "top, as every other song has the Boost" else "Off: a song with its own volume (Volume… in its menu) plays at just that " +
        "volume, without the Boost; every other song keeps the Boost" + if (ownNow && b > 0) ". The song playing has its own volume, so the Boost is left out now" else "",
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

@Composable
private fun PlaylistPicker(ui: Ui, tracks: List<org.omarchy.music.Track>) {
    val then = ui.pickPlaylistThen
    val close = { ui.pickPlaylistFor = null; ui.pickPlaylistThen = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (tracks.size == 1) "Add “${tracks[0].title}” to…" else "Add ${tracks.size} songs to…", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            LazyColumn {
                item {
                    Text("＋  New playlist", style = T.body.copy(color = C.accent), modifier = Modifier.fillMaxWidth().clickable {
                        close()
                        ui.askName = Triple("New playlist", "") { n -> Music.addToPlaylist(Music.newPlaylist(n), tracks); then?.invoke() }
                    }.padding(vertical = 10.dp))
                }
                // Not the ones the app fills itself (discovery pairs, artist playlists, weekly mixes, smart playlists, Listen later): AddToRules
                val lists = Music.lists.all().filter { pl ->
                    org.omarchy.music.AddToRules.offered(pl.name, pl.discovery != null, pl.tracks.map { it.artist }, smart = pl.smart != null) }
                items(lists.size) { i ->
                    val pl = lists[i]
                    Text("${pl.shown}  ·  ${pl.tracks.size}", style = T.body, modifier = Modifier.fillMaxWidth().clickable {
                        close(); Music.addToPlaylist(pl.id, tracks); then?.invoke()
                    }.padding(vertical = 10.dp))
                }
            }
        },
        confirmButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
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
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(R.pill).background(C.bg), verticalAlignment = Alignment.CenterVertically) {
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
                    "The old files go to $TRASH" + (if (onPhone) " (it asks you first)" else "") + ", so you can get them back. The new ones go to " +
                    Music.downloadFolder() + ". It takes a while: you can keep listening, and Stop it in Settings.",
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
 *  Android asks too and you say yes there. */
@Composable
private fun DeleteDialog(ui: Ui) {
    var phone by remember { mutableStateOf<List<org.omarchy.music.Track>>(emptyList()) }
    val ask = rememberFileRemoval(trash = !onPhone) { ok ->   // the PC's go to the Recycle Bin, as the Python app's
        if (ok) Music.phoneFilesDeleted(phone)
        phone = emptyList()
    }
    val tracks = ui.deleteFor ?: return
    val downloads = tracks.filter { Music.lib.has(it.id) }
    val files = tracks.filter { Music.phoneFile(it) != null }
    val n = downloads.size + files.size
    val close = { ui.deleteFor = null }
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (n == 1) "Delete “${(downloads + files)[0].title}”?" else "Delete $n songs?", style = T.title,
            maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Text(listOfNotNull(
                if (downloads.isNotEmpty()) "${if (n == 1) "Its" else "${downloads.size}"} downloaded FLAC${if (downloads.size > 1) "s" else ""} will be deleted for good (you can download them again)." else null,
                if (files.isNotEmpty()) "${if (n == 1) "Its file" else "${files.size} files"} on the $DEVICE will be deleted" + if (onPhone) ": Android asks you once more." else " (into the Recycle Bin)." else null,
                (tracks.size - n).takeIf { it > 0 }?.let { left ->
                    if (left == 1) "1 of the songs you picked has no file here: it stays." else "$left of the songs you picked have no file here: they stay."
                },
            ).joinToString("\n\n"), style = T.body)
        },
        confirmButton = {
            TextButton({
                close(); ui.afterOption()
                Music.deleteDownloads(downloads)
                val playing = Music.current()?.id
                val todo = files.filter { it.id != playing }
                if (todo.size < files.size) Music.toast("The playing song is left as it is: skip it first")
                if (todo.isNotEmpty() && canRemoveFiles) {
                    phone = todo
                    ask(todo.mapNotNull { Music.phoneFile(it) })
                }
            }, enabled = n > 0) { Text("Delete", color = C.red) }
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
            TextButton({ close(); Music.editTags(songs, typed.toMap()); ui.afterOption() }, enabled = have != null) {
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

/** Settings › Remote & sync: the songs your other device has that this one hasn't (counted at the last Sync), and the
 *  way to the checklist of them. */
@Composable
private fun OtherDeviceSongsLine(ui: Ui) {
    val dev = org.omarchy.music.LibraryMatch.from
    val lacking by androidx.compose.runtime.produceState<List<org.omarchy.music.Track>?>(null, Music.musicVersion, Music.savedVersion, org.omarchy.music.LibraryMatch.at) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { org.omarchy.music.LibraryMatch.missing() }.getOrNull() }
    }
    val count = lacking?.size
    Line("Other device's songs", when {
        dev.isEmpty() -> "Keeps your phone's and your PC's music the same. At each Sync the two tell each other every song they have (the list only: files cross only when you ask); " +
            "the ones the other has that this $DEVICE hasn't are listed for you to tick and copy across (the file itself, never from streaming), or leave out. Sync once to start (both need this version)"
        count == null -> "Counting what $dev has that this $DEVICE hasn't…"
        else -> org.omarchy.music.LibraryMatchRules.heading(count, dev) + ", as of the last Sync. Review them to tick the ones to copy here; nothing comes by itself"
    }, ok = dev.isNotEmpty() && count == 0) {
        if (dev.isNotEmpty()) Pill(if ((count ?: 0) > 0) "Review %,d…".format(count) else "Review…", quiet = (count ?: 0) == 0) {
            ui.sheet = null
            goTo(ui, "music", "theirs")
        }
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
    if (LocalFavOnly.current && "Copy the file from your other device" !in SettingFavs.of()) return
    Line("Copy the file from your other device", "Other device's songs come as the very file on ${copy.other}, copied across: never " +
        "downloaded from Tidal or YouTube. " + org.omarchy.music.SongTransferRules.NEEDS +
        if (org.omarchy.music.RemoteHost.supported) ". Your phone sends the songs you ask for the next time it checks in" else "", ok = true) {}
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
    Line("Playlists that sync", "Switch on the playlists to keep the same on your phone and PC; the rest stay on the $DEVICE they are on. " +
        "Nothing is sent when you flip a switch: tap Sync now (above) and they go across, both ways (or turn on Auto playlist sync, above). " +
        "A synced playlist's songs come together: what you add or take out on one is on the other. Two synced playlists of the same name " +
        "(one made on each) become one with the songs of both; so do the two Listen laters, and the two discovery playlists for an artist " +
        "(a song heard to the end on either is heard). A smart playlist's rules go across, and each " +
        "$DEVICE fills it from its own music. New playlists start switched on (Your files › New playlists sync). Both devices need this version",
        ok = n > 0, note = org.omarchy.music.SyncPlaylists.said(n)) {
        Pill(if (open) "Hide" else "Choose…", quiet = open) { open = !open }
    }
    // Said in full view, switches open or not: "synced" must not be taken for "sent as I go"
    val byItself = org.omarchy.music.Prefs.on(org.omarchy.music.SyncPlaylists.AUTO_SYNC)
    Text(org.omarchy.music.SyncPlaylists.notice(byItself) + (if (byItself) "" else ". Until the first Sync after a playlist is switched on, nothing of it has crossed at all"),
        style = T.sub.copy(color = C.accent), modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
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
    Line("Auto playlist sync", "On: your synced playlists (⇄) and your favorites sync by themselves, so you needn't remember Sync now. It happens the moment the phone's app " +
        "finds the PC's (both open, on the same network), and again within about 20 seconds whenever you add or take out a song on either while both " +
        "are open. Only the synced playlists and your favorites go: plays, settings and the rest still wait for Sync now. It can't happen while one of the apps is " +
        "closed or the two aren't on the same network; they catch up when they next meet. The switch counts on either device. Both need this version",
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
    Line("Send a playlist to the $other", "Copies one playlist to the $other, once: not a sync, so the two go their own ways afterwards. " +
        "The $other adds the songs it can play (the ones that stream, and its own copy of each of your files). A song that is only a file on this $DEVICE, " +
        "with no copy on the $other, is left out and named, so you know what is missing. Listen later goes onto the $other's Listen later, a discovery " +
        "playlist into its discovery playlist for that artist, and a playlist of a name the $other has gets only the songs it hasn't: nothing there is taken out. " +
        "How long it takes: from the phone to the PC it is there at once. From the PC to the phone it can take a little while, up to about 20 seconds, " +
        "and only while Radon Player is open on the phone, on the same network (the PC can't call the phone, so it waits for the phone to ask)" +
        (if (ps.canSend) "" else ". Pair the two first"), false, note = ps.last) {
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

/** Settings › Personalization, at the top: Personalization Preset Shuffle, a different favourite preset every 5, 10, 15 or 30 minutes. */
@Composable
private fun PresetShuffleLines() {
    // Presets by time of day: one for the morning, the day, the evening and the night
    var byTime by remember(MyPresets.applied) { mutableStateOf(MyPresets.todOn()) }   // (turned off by Preset Shuffle: shown so)
    val applied = MyPresets.applied
    Line("Presets by time of day", "On: a Personalization preset of your choosing is put on by itself when each part of the day begins (and when the " +
        "app opens in it): a bright one for the morning, a dark one for the night. A part you leave on “No change” keeps whatever is on. If you change " +
        "things by hand, they stay until the next part of the day begins", byTime) {
        Switch(byTime, { byTime = it; MyPresets.setTod(it) }, colors = swColors())
    }
    if (byTime) org.omarchy.music.TimeOfDayRules.PARTS.forEach { (part, _, _) ->
        var picked by remember(part, applied) { mutableStateOf(MyPresets.todPreset(part)) }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(org.omarchy.music.TimeOfDayRules.label(part), style = T.body, modifier = Modifier.weight(1f))
            ChoicePill(listOf("" to "No change") + Favs.sorted(Favs.PRESETS, MyPresets.all().map { it.key to MyPresets.label(it) }), picked, group = { MenuGroups.preset(it) },
                preview = { k -> if (k.isNotEmpty()) PresetPreview(k) }, favKind = Favs.PRESETS) { picked = it; MyPresets.setTodPreset(part, it) }
        }
    }
    var on by remember(MyPresets.applied) { mutableStateOf(MyPresets.shuffleOn()) }
    var every by remember { mutableStateOf(MyPresets.shuffleMinutes()) }
    val favs = MyPresets.shufflePool().size
    Line("Personalization Preset Shuffle", "On: puts on a different Personalization preset every few minutes. It only " +
        "shuffles your favourite presets (★: in Personalization presets below, hold one or tap its \u22EF, then Favourite)", on,
        note = when { !on -> ""; favs == 0 -> "No favourite presets yet: favourite some below and it starts going through them"
            favs == 1 -> "Only one favourite preset: favourite more below to shuffle between them"
            else -> "Shuffling your $favs favourite presets every $every minutes" }) {
        Switch(on, { on = it; MyPresets.setShuffle(it) }, colors = swColors())
    }
    if (on) Line("Change every", "How often Personalization Preset Shuffle puts on the next favourite preset", false) {
        ChoicePill(MyPresets.SHUFFLE_TIMES.map { it.toString() to "$it minutes" }, every.toString()) {
            every = it.toInt(); MyPresets.setShuffleMinutes(every) }
    }
    // What the shuffle leaves alone: each kind of choice a preset holds (each dropdown of this tab) can be left out,
    // so it stays as you set it while the rest changes (shuffle the visualizers, keep your look)
    if (on) {
        var skip by remember { mutableStateOf(MyPresets.shuffleSkip()) }
        Line("Leave out of the shuffle", "Tap a kind to leave it out: it stays as you set it while the shuffle changes the others. " +
            "Tap it again to let the shuffle change it. Picking a preset yourself still puts on all of it",
            skip.isNotEmpty(), note = org.omarchy.music.PresetShuffleRules.note(skip)) {}
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            org.omarchy.music.PresetShuffleRules.PARTS.forEach { (k, label) ->
                Chip(if (k in skip) "✕ $label" else label, k in skip) { MyPresets.toggleShuffleSkip(k); skip = MyPresets.shuffleSkip() }
            }
        }
    }
    // Presets and your visualizers: a preset (picked, shuffled, by the time of day, or a scene from the cover) leaves
    // Now playing's middle one, its bottom one, or both as you set them
    val VR = org.omarchy.music.PresetVisRules
    var keepM by remember { mutableStateOf(org.omarchy.music.Prefs.on(VR.KEEP_MIDDLE)) }
    var keepB by remember { mutableStateOf(org.omarchy.music.Prefs.on(VR.KEEP_BOTTOM)) }
    Line("Presets leave my middle visualizer", "On: a preset no longer changes the visualizer in the middle of Now playing (round the cover): " +
        "it stays as you set it, or stays off if you have none. This goes for presets you pick, the shuffle, presets by time of day and Follows the cover. " +
        "With the next switch on as well, presets bring only their looks", keepM,
        note = if (keepM && keepB) "Presets change no visualizer: just the look, theme, effects and the rest" else "") {
        Switch(keepM, { keepM = it; org.omarchy.music.Prefs.set(VR.KEEP_MIDDLE, it); MyPresets.applied++ }, colors = swColors())
    }
    Line("Presets leave my bottom visualizer", "On: a preset no longer changes the visualizer along the bottom of Now playing. With only this one " +
        "on, you get a preset's middle visualizer over your own bottom one; with only the one above on, a preset's bottom one and no middle one but yours", keepB) {
        Switch(keepB, { keepB = it; org.omarchy.music.Prefs.set(VR.KEEP_BOTTOM, it); MyPresets.applied++ }, colors = swColors())
    }
}

/** Settings › Personalization: the presets menu and Save. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PresetLines(ui: Ui) {
    val presets = MyPresets.all()
    val editing = MyPresets.editing?.let { MyPresets.of(it) }
    Line("Personalization presets", "Everything on this tab at once (look, theme, layout, effects and their colours, Now " +
        "playing's visualizer and Dual, Wrapped's style and the lyrics card's style) saved under a name: pick one to put all of it back. Tap one to see " +
        "its pictures (Now playing, Wrapped and its lyrics card: swipe through them), tap it again to put it on. Hold one or tap its \u22EF " +
        "(right-click on the PC) to edit, favourite or delete it", false,
        note = if (presets.isEmpty()) "None yet: set the tab up the way you like it, then Save" else "") {
        if (presets.isNotEmpty()) {
            // The one that matches what's picked now, if one does
            val current = MyPresets.current(presets)?.key.orEmpty()
            val opts = Favs.sorted(Favs.PRESETS, presets.map { it.key to MyPresets.label(it) })
            ChoicePill(if (current.isEmpty()) listOf("" to "Pick one") + opts else opts, current, group = { MenuGroups.preset(it) },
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
                                ui.confirm = "Save what's on now over “${p.name}”? Its look, theme, layout, effects, visualizers, Wrapped and lyrics card styles become what you have on now; its name stays." to {
                                    MyPresets.save(p.name, p.key); MyPresets.applied++; Music.toast("Saved your edits to “${p.name}”") }
                            })
                    }
                }
            }
        }
    }
    if (editing != null) Text("Editing “${editing.name}”: change anything on this tab, then Save changes", style = T.sub,
        modifier = Modifier.padding(bottom = 8.dp))
    // What a preset saved now would hold (and so what putting it on later changes)
    Text("Saved now, a preset holds: " + runCatching { MyPresets.holds(MyPresets.now("")) }.getOrDefault(""),
        style = T.sub, modifier = Modifier.padding(bottom = 8.dp))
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
    Line("Menu entries", "Take the screens you never use out of the ☰ menu, so it is shorter. A hidden one isn't gone: it can still be a button on your " +
        "layout's bar, and switching it back on here returns it. Now playing always stays", hidden.isNotEmpty(),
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
    Line("Concert dates", "Puts a Concerts section on every artist's page: their coming shows from Ticketmaster's listings, each with a link to tickets. " +
        "Ticketmaster asks for a key, which is free: make an account at developer.ticketmaster.com, copy the Consumer Key of the app it makes for you, " +
        "and paste it here yourself. Add your city to see only shows there; leave it empty for all of them. Only shows Ticketmaster sells are listed",
        key.isNotBlank(), note = if (key.isBlank()) "No key yet: artist pages have no Concerts section" else "On: open an artist's page and its Concerts section") {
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
    Line("Setlists", "Fills the Setlists section of every artist's page: the songs they played at their recent shows, from setlist.fm, and " +
        "what they've been playing on this tour. Open one to play it or make it a playlist, with your own files first. setlist.fm asks for a key, " +
        "which is free: make an account at setlist.fm, open its API page (Get a key), ask for a key for personal use, and paste it here yourself",
        key.isNotBlank(), note = if (key.isBlank()) "No key yet: the Setlists section says how to get one" else "On: open an artist's page and its Setlists section") {
        Pill("Get a key…", quiet = true) { runCatching { links.openUri("https://www.setlist.fm/settings/api") } }
    }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp)) {
        Field(key, "setlist.fm API key", password = true) { key = it.trim(); P.setText(K.KEY, key) }
    }
}
