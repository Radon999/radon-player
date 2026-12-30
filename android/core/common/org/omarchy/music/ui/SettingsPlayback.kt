package org.omarchy.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import org.omarchy.music.Music
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Settings: playback, stream and download quality, sound, Bluetooth and the car.

/** Time choice: Most played's Songs time, Albums time and Artists time in hours or in minutes. */
@Composable
internal fun TimeChoiceLine() {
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
internal fun StreamQualityLine() {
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
internal fun DownloadQualityLine() {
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

/** 2.0's playback switches: the lock screen player, carrying on across the PC and the phone, auto mono, smart shuffle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlaybackLines(ui: Ui) {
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
    // (9.2.4, the owner's) paused for however long, the player's notification stays and the headphones' Play still works
    val ready = P.on(P.KEEP_READY)
    if (onPhone) Line("Always show the player notification", "", ready) {
        Switch(ready, { P.set(P.KEEP_READY, it) }, colors = swColors())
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
internal fun SoundQuality(ui: Ui) {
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
