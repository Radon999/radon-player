package org.omarchy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp
import org.omarchy.music.LastFm
import org.omarchy.music.Music
import org.omarchy.music.Remote
import org.omarchy.music.Services
import kotlinx.coroutines.launch

// Settings: signing in to services, imported plays, Discord, the other device (remote, sync, matching).

@Composable
internal fun PairDesktop() {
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
internal fun SpotifyLine(ui: Ui) {
    val sp = Music.sources["spotify"] as? org.omarchy.music.Spotify
    if (sp?.signedIn == true) {
        Line("Spotify", if (sp.user.isNotEmpty()) "Connected as ${sp.user}" else "Connected", true) {
            SyncSwitch("spotify"); Spacer(Modifier.width(6.dp)); Pill("Disconnect", quiet = true) { org.omarchy.music.SpotifyLogin.disconnect() }
        }
        return
    }
    var cid by remember { mutableStateOf(sp?.clientId ?: "") }
    Line("Spotify", "Not connected: it needs a free Spotify developer app of your own (the steps are behind ⓘ). Redirect URI:", false) {}
    Text("Redirect URI: " + org.omarchy.music.Spotify.REDIRECT, style = T.sub.copy(color = C.fg), modifier = Modifier.padding(bottom = 4.dp))
    Field(cid, "Client ID") { cid = it }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
        Pill("Make an app", quiet = true) { Services.open("https://developer.spotify.com/dashboard/create") }
        Pill("Connect") { if (org.omarchy.music.SpotifyLogin.setClient(cid)) ui.sheet = "spotify-login" }
    }
}

/** SoundCloud: its own service here. Its songs stream from SoundCloud (AAC, about 160 kbps) and never mix with the others. */
@Composable
internal fun SoundCloudLine(ui: Ui) {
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
internal fun LastFmLine(ui: Ui) {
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
internal fun SpotifyHistoryLine(ui: Ui) {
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
internal fun AppleHistoryLine() {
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
    if (asking) ClearHistory("Apple Music", { asking = false }) { h.clear() }
}

/** Clear an imported history? [clear] takes its plays away (in the background), and the stats are added up again. */
@Composable
private fun ClearHistory(label: String, close: () -> Unit, clear: () -> Unit) {
    AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Clear your $label history?", style = T.title) },
        text = { Text("Its plays leave Most played, Artists and Wrapped. They come back if you import it again.", style = T.sub) },
        confirmButton = { TextButton({ close(); Music.bg({ clear(); org.omarchy.music.Stats.refresh(force = true) }) }) { Text("Clear", color = C.accent) } },
        dismissButton = { TextButton(close) { Text("Cancel", color = C.muted) } })
}

/** An import of plays from a service's own data file (YouTube Music's, Tidal's): how to get it, Import, Clear. */
@Composable
internal fun ImportLine(h: org.omarchy.music.PlaysImport, getAt: String, howTo: String, types: Array<String>) {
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
    if (asking) ClearHistory("${h.label}", { asking = false }) { h.clear() }
}

/** Your Deezer plays for Most played, Artists and Wrapped: the .xlsx from Deezer's privacy settings (My personal data). */
@Composable
internal fun DeezerHistoryLine() {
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
    if (asking) ClearHistory("Deezer", { asking = false }) { h.clear() }
}

/** This app's own play history: out to a file, and in from one made on another device (PlayExport). */
@Composable
internal fun OwnHistoryLine() {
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

/** Discord (the PC): what you play on your Discord profile. */
@Composable
internal fun DiscordLine() {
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
internal fun PhoneRemoteLines() {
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
internal fun SyncLines(ui: Ui) {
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
internal fun SyncIgnoreLines() {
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

/** For songs from Spotify, Apple Music and the rest, which can't be downloaded here: DumpMedia, a paid app that saves
 *  them as files, which then play here as your own songs (Folders). */
@Composable
internal fun OtherServicesLine() {
    Line("Downloading from Spotify, Apple Music and others", "", false) {}
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.End) {
        Pill("Open DumpMedia's website", quiet = true) { Services.open("https://www.dumpmedia.com/") }
    }
}

/** (8.4.25, the owner's) Settings › Remote & sync › Synced downloads: what the last Sync or Compare songs brought over
 *  (each device's downloads, which the other downloads from the streaming service), from where to where, and when; the
 *  songs themselves in the ⓘ. Each new Sync puts it back to what that one did (0 when nothing came). */
@Composable
internal fun SyncedDownloadsLine() {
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
internal fun OtherDeviceSongsLine(ui: Ui) {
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
internal fun CopyFromOtherLine() {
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
internal fun SyncedPlaylistsLines() {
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
internal fun AutoPlaylistSyncLine() {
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
internal fun SendPlaylistLines() {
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

/** Settings › Remote & sync, at the end: Concert dates. A Ticketmaster key of your own (and, if you like, your city). */
@Composable
internal fun ConcertLines() {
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
internal fun SetlistLines() {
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
