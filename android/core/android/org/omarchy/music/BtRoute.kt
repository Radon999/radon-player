package org.omarchy.music

import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import org.omarchy.music.BtIgnoreRules.AUTO

/** Ignore Bluetooth devices, the phone's side: when an ignored device (the car) is connected, the app's players are asked
 *  to play on the output the music was on before (ExoPlayer's preferred audio device), and let go again when it leaves
 *  or ignoring is turned off. Android decides in the end: many phones only keep one Bluetooth audio device playing at a
 *  time, and when the car takes over, the headphones drop out of the outputs. With no headphones to keep it on, the
 *  music plays from the phone's own speaker, as it would with the car not there, and headphones still connected behind
 *  the car are given the music back (BtActive; 5.3.26: it was left on the car, and an ignored car played the music).
 *  Android Auto (wired or wireless) isn't a Bluetooth output: it takes apps' sound for the car itself. When it's on and
 *  the car is ignored (its Bluetooth name, connected for calls or music, or "Android Auto" picked in the list), the
 *  music is kept on your headphones and the app's players ask not to be captured (ALLOW_CAPTURE_BY_NONE), which keeps
 *  Android Auto from taking it: the map, calls and the rest stay on the car's screen. Runs on the main thread (the
 *  outputs watcher, the switch). */
object BtRoute {
    private val BT = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER)
    private val WIRED = setOf(AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES)

    private val players = java.util.WeakHashMap<ExoPlayer, Boolean>()   // each with whether it handles audio focus
    private val noFocus = java.util.Collections.newSetFromMap(java.util.WeakHashMap<ExoPlayer, Boolean>())
    private var device: AudioDeviceInfo? = null   // where the music's kept now (null: where Android puts it)
    /** Keeping the sound from Android Auto now (its players ask not to be captured). */
    @Volatile var hidden = false
        private set
    private var previous: String? = null          // the output before the ignored device came (see key)
    private var arrived: Map<String, Long> = emptyMap()   // when each connected device came (Newest Bluetooth device wins)
    private val gone = HashMap<String, Pair<Long, Long>>()   // devices that just went: (when they came, when they went)
    private const val BLIP_MS = 90_000L                        // back within this long: the same connection
    /** A Bluetooth name that's plainly a car's (as Outputs names them). */

    /** Where the music's kept now, as Outputs names it (for the EQ): null while it isn't. */
    @Volatile var routed: Outputs.Out? = null
        private set

    /** When the devices last stirred around an ignored one (elapsed ms; see BtIgnoreRules.stirs): a Pause from outside
     *  the app close to it is the car's or the earbuds' doing, and Android's "unplugged" pause then waits longer for
     *  the headphones to come back. 0: never. */
    @Volatile var stirAt = 0L
        private set
    /** Told each time the devices stir (MusicService: a Pause from outside just before is undone). Main thread. */
    var onStir: (() -> Unit)? = null
    private var lastAll = emptySet<String>()
    private var lastIgnored = emptySet<String>()
    fun stirred(within: Long = BtIgnoreRules.STIR_MS): Boolean =
        stirAt > 0 && android.os.SystemClock.elapsedRealtime() - stirAt < within

    // Letting go of a device that's still connected (the music "where Android puts it", or no longer kept from Android
    // Auto) waits HOLD_MS for a second look: Android Auto starting asks for that and, a moment later, for the opposite,
    // and every change moves the sound, a gap each time (seen on the owner's phone: three changes in one second).
    private const val HOLD_MS = 2_500L
    private val h by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    private var holding = false     // a let-go waiting for its second look
    private var asked = false       // this look asked to let go (see check)
    private var releaseNow = false  // the second look: let go for real
    private val secondLook = Runnable { holding = false; releaseNow = true; try { check() } finally { releaseNow = false } }

    // Ignore Bluetooth devices switched off gives the car the music while it plays, and the truck stayed silent until
    // you paused and played: a car's stereo starts its Bluetooth sound when it sees the music start. So the first time
    // the car is here after the switch went off (it may connect a moment later), the app
    // pauses and plays once for it, once the car has settled. Only then: a car connecting another time is left alone.
    private const val NUDGE_WINDOW_MS = 120_000L
    private const val NUDGE_AFTER_MS = 3_000L
    private var wasOn: Boolean? = null
    private var offAt = 0L          // when the switch went off (elapsed ms), until the car has had its nudge
    private var carWasHere = false
    // The same for a car that connects while music is already playing, whatever the switch (5.3.7): the music moved to
    // the truck, the song went on with its bar moving, and the truck stayed silent until a pause and play. The stereo
    // was waiting to see the music start. So each time a car you don't ignore arrives (its Bluetooth, and Android Auto
    // when it starts a few seconds after) while music plays, that pause and play is done for it once it has settled.
    // (5.3.5 started the sound again in place for this; the car never saw a pause and a play, so it changed nothing.)
    private var looked = false
    private var carPlayWas = false
    private var autoWas = false
    /** A pause and play for the car is on its way (the sound isn't started again in place as well: see MusicService). */
    @Volatile var nudgePending = false
        private set
    private val nudge = Runnable {
        offAt = 0L
        nudgePending = false
        val playing = players.keys.filter { runCatching { it.isPlaying }.getOrDefault(false) }
        if (playing.isEmpty()) return@Runnable
        if (runCatching { Music.djTalking || Music.usbDirect || Music.cast != null }.getOrDefault(false)) return@Runnable
        SoundLog.note("the car has the music: paused and played once, for its sound to start")
        playing.forEach { runCatching { it.pause() } }
        h.postDelayed({ if (!runCatching { PauseOn.holdsBack() }.getOrDefault(false)) playing.forEach { runCatching { it.play() } } }, 400)
    }

    /** One of the app's players (the main one, crossfade's second): it plays where the music's kept too. */
    fun attach(p: ExoPlayer) {
        players[p] = p !in noFocus
        (device ?: afterCall)?.let { d -> runCatching { p.setPreferredAudioDevice(d) } }
        if (hidden) attrs(p, true)
    }

    fun detach(p: ExoPlayer) { players -= p }

    /** A player that doesn't handle audio focus (crossfade's second): say so before it's attached. */
    fun withoutFocus(p: ExoPlayer) { noFocus += p }

    /** Whether the player handles audio focus itself (Android's way) or not (Keep playing holds the sound for it):
     *  set again now, with whether its sound is kept from Android Auto as it is. */
    fun handlesFocus(p: ExoPlayer, on: Boolean) {
        if (on) noFocus -= p else noFocus += p
        if (p in players) players[p] = on
        attrs(p, hidden)
    }

    private fun attrs(p: ExoPlayer, hide: Boolean) = runCatching {
        p.setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setAllowedCapturePolicy(if (hide) C.ALLOW_CAPTURE_BY_NONE else C.ALLOW_CAPTURE_BY_ALL).build(), players[p] ?: (p !in noFocus))
    }

    /** The DJ's voice: kept off Android Auto and on your headphones too, while the music is. */
    fun voice(b: android.media.AudioAttributes.Builder): android.media.AudioAttributes.Builder {
        if (hidden && android.os.Build.VERSION.SDK_INT >= 29) runCatching { b.setAllowedCapturePolicy(android.media.AudioAttributes.ALLOW_CAPTURE_BY_NONE) }
        return b
    }
    fun voiceDevice(): AudioDeviceInfo? = device?.takeIf { hidden || it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }

    /** Android's "headphones unplugged" is about a device that isn't the one the music is held on (the car leaving while
     *  the music plays on your earbuds): Android sends it for whatever it plays media on itself, and the music paused
     *  for a second with nothing unplugged. True when the music is held on a device still connected that isn't where
     *  Android sends media now (the one going). Android 13 on (it can't be told before). */
    fun heldThroughNoisy(): Boolean {
        val d = device ?: return false
        if (android.os.Build.VERSION.SDK_INT < 33) return false
        val am = Music.ctx.getSystemService(AudioManager::class.java) ?: return false
        val here = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.id == d.id } }.getOrDefault(false)
        if (!here) return false
        val media = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val going = runCatching { am.getAudioDevicesForAttributes(media) }.getOrNull()?.firstOrNull() ?: return false
        return going.id != d.id
    }

    private fun name(d: AudioDeviceInfo) = d.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() && it != android.os.Build.MODEL }

    /** An output's name for the rules: a Bluetooth device's own name (as picked in Settings), else "usb:…" or "wired". */
    private fun key(d: AudioDeviceInfo): String? = when (d.type) {
        in BT -> name(d)
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> "usb:" + (name(d) ?: "USB")
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "headset"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "wired"
        else -> null
    }

    /** The output as Outputs.now names it (its key and label are the EQ's, so the name exactly as Android gives it). */
    private fun out(d: AudioDeviceInfo): Outputs.Out {
        val n = d.productName?.toString()?.takeIf { it.isNotBlank() && it != android.os.Build.MODEL }
        return when (d.type) {
            in BT -> (n ?: "Bluetooth").let { Outputs.Out("bt:$it", it, "bluetooth") }
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> (n ?: "USB").let { Outputs.Out("usb:$it", "$it (USB)", "usb") }
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> Outputs.Out("headset", "Headset (jack, with mic)", "wired")
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Outputs.Out("speaker", "the phone's speaker", "speaker")
            else -> Outputs.Out("wired", "Headphones (jack)", "wired")
        }
    }

    /** Look at the outputs again: remember the Bluetooth ones, keep the music off an ignored one if there's somewhere to.
     *  A let-go still waiting for its second look and not asked for again is dropped. */
    fun check() {
        asked = false
        val was = runCatching { Outputs.meant(Music.ctx).key }.getOrDefault("")
        look()
        if (holding && !asked) { holding = false; h.removeCallbacks(secondLook) }
        // (9.1.10) Moved by a look of its own (the switch, Android's answer, the second look), not by a device coming or
        // going (watchOutputs says that one): the sound is started again there too
        if (was.isNotEmpty() && runCatching { Outputs.meant(Music.ctx).key }.getOrDefault(was) != was) runCatching { Outputs.onMoved?.invoke() }
        runCatching { PauseOn.look() }
        runCatching { BtLeftOff.check() }
    }

    /** Bit-perfect is taking the USB DAC from Android, or handing it back: Android's list isn't to go by for a moment. */
    fun settling(): Boolean = runCatching { usbMoving?.invoke() ?: false }.getOrDefault(false)
    /** Set by MusicService (bit-perfect's USB side is the app's own). */
    var usbMoving: (() -> Boolean)? = null

    /** (9.1.10, the owner's) Play was pressed: with an ignored device about, that's what one does when there's no sound. So
     *  the outputs are looked at again, your headphones asked for afresh if they were pushed aside, and, with the devices
     *  having stirred lately, the sound output is made anew (a pause and play alone keeps the old one). */
    fun played() {
        BtMic.unstick()   // (whatever the switch: a call link left open mutes the car and the headphones alike)
        // (9.2.5) Car always wins: the car asked for again at once, if the headphones have it
        if (!IgnoreBt.on) { if (IgnoreBt.carFirst) h.post { BtActive.carFresh(); check() }; return }
        BtMic.heard("after your Play")
        h.post {
            BtActive.fresh()
            val said = Music.toastAt
            check()
            if (stirred(PLAY_ANEW_MS)) runCatching { Outputs.onMoved?.invoke() }
            if (routed?.kind == "speaker" && Music.toastAt == said) IgnoreBt.onSpeaker(BtActive.otherNames(IgnoreBt.ignored().toSet()).firstOrNull().orEmpty())
        }
    }
    private const val PLAY_ANEW_MS = 300_000L

    /** (9.2.4) The outputs looked at afresh (your headphones asked for if they were pushed aside), the players asked onto the
     *  one the music is kept on once more, and the sound started again there: after listening over Bluetooth, which can
     *  leave them all as Android had them for the call link. */
    fun again() {
        BtActive.fresh()
        check()
        (device ?: afterCall)?.let { d -> players.keys.toList().forEach { p -> runCatching { p.setPreferredAudioDevice(d) } } }
        runCatching { Outputs.onMoved?.invoke() }
    }

    /** (9.1.10) Whether a Bluetooth device may be used: it isn't one you ignore (the car, with Android Auto the one ignored). */
    fun may(name: String?): Boolean = BtIgnoreRules.mayPlayOn(name, true, IgnoreBt.on, IgnoreBt.ignored().toSet()) { IgnoreBt.likelyCar(it) }

    /** (9.1.10) Your headphones by name, best first: the ones the music is kept on, then any it could play on (the ones the
     *  car pushed aside too). None while it's kept on wired ones: Android listens through those, or the phone, by itself. */
    fun headphones(): List<String> {
        val on = routed
        if (on != null && on.kind != "bluetooth" && on.kind != "speaker") return emptyList()
        val am = Music.ctx.getSystemService(AudioManager::class.java)
        val outs = runCatching { am!!.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.type in BT }.mapNotNull { name(it) } }.getOrDefault(emptyList())
        return (listOfNotNull(on?.takeIf { it.kind == "bluetooth" }?.label?.trim()) + outs + BtActive.otherNames(IgnoreBt.ignored().toSet())).distinct().filter { may(it) }
    }

    private fun look() {
        BtMic.prepare()
        val am = Music.ctx.getSystemService(AudioManager::class.java) ?: return
        val outs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }.getOrDefault(emptyList())
            .filter { (it.type in BT || it.type in WIRED) && key(it) != null }
            // Earbuds can be listed twice under one name (their classic connection and their low-energy one): the classic
            // one first, as that is the one music plays on; asking for the other can leave the music playing into nothing
            .sortedBy { if (it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) 0 else 1 }
        val bt = outs.filter { it.type in BT }.mapNotNull { key(it) }.distinct()
        // Bluetooth devices connected for calls only (a car on Android Auto often is): there to pick, and to know the car's here
        val calls = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }.getOrDefault(emptyList())
            .filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }.mapNotNull { name(it) }.distinct()
        val auto = Outputs.carProjecting
        IgnoreBt.saw(bt + calls + (if (auto) listOf(AUTO) else emptyList()))
        val ignored = IgnoreBt.ignored().toSet()
        val isCar = { n: String -> IgnoreBt.likelyCar(n) }   // (whole words, and what you marked: "audi" was found in Audio-Technica here too)
        // Android Auto on with the car ignored: its Bluetooth still connected or not (wireless Android Auto outlives it by
        // most of a minute, and the music went to it then: silent in the earbuds until it ended, the owner's long cut)
        val carIgnored = BtIgnoreRules.autoIgnored(auto, IgnoreBt.on, ignored, bt + calls, isCar)
        // The car is among the ignored devices (Android Auto picked, or a name that's the car's), connected or not. Then
        // the music is kept from Android Auto (ALLOW_CAPTURE_BY_NONE) for as long as headphones have it, not only while
        // Android Auto is on: each change of that makes the player build its sound output again (a gap), and at the edge
        // of the truck's range Android Auto comes and goes again and again (the owner's cutting in and out).
        val carAhead = IgnoreBt.on && (AUTO in ignored || ignored.any(isCar))
        // The switch just went off: the car, here now or within NUDGE_WINDOW_MS, gets a pause and play (see nudge)
        val nowEl = android.os.SystemClock.elapsedRealtime()
        if (wasOn == true && !IgnoreBt.on) offAt = nowEl
        if (IgnoreBt.on) offAt = 0L
        wasOn = IgnoreBt.on
        val carHere = auto || bt.any { it in ignored || isCar(it) }
        if (offAt > 0 && nowEl - offAt < NUDGE_WINDOW_MS && carHere && (offAt == nowEl || !carWasHere)) {
            h.removeCallbacks(nudge); nudgePending = true; h.postDelayed(nudge, NUDGE_AFTER_MS)
        }
        carWasHere = carHere
        // A car the music goes to (not one you ignore) just arrived, or Android Auto just started on it: its pause and
        // play, three seconds after the last of those (the first look after the app starts only notes what is there)
        val carPlays = BtIgnoreRules.carPlays(auto, carIgnored, IgnoreBt.on, ignored, bt, isCar)
        if (looked && BtIgnoreRules.carArrived(carPlays, carPlayWas, auto, autoWas)) {
            h.removeCallbacks(nudge); nudgePending = true; h.postDelayed(nudge, NUDGE_AFTER_MS)
        }
        if (!carPlays && offAt == 0L && nudgePending) { h.removeCallbacks(nudge); nudgePending = false }   // it left again first
        carPlayWas = carPlays; autoWas = auto; looked = true
        // The devices stirring around an ignored one (see stirAt)
        val ignoredHere = if (IgnoreBt.on) ((bt + calls).filter { it in ignored } + (if (carIgnored) listOf(AUTO) else emptyList())).toSet()
            else emptySet()
        val all = (bt + calls + (if (auto) listOf(AUTO) else emptyList())).toSet()
        // In Sound lately (and so in a hiccup's "just before" in Problems): every device coming and going, to put beside
        // a gap in the sound
        if (all != lastAll) SoundLog.note("connected: " + ((all - lastAll).map { "+$it" } + (lastAll - all).map { "-$it" }).joinToString(" "))
        if (BtIgnoreRules.stirs(lastAll, all, lastIgnored, ignoredHere)) {
            stirAt = android.os.SystemClock.elapsedRealtime()
            onStir?.let { runCatching { it() } }
        }
        if (ignoredHere != lastIgnored) BtActive.goOn()
        lastAll = all; lastIgnored = ignoredHere
        // Newest Bluetooth device wins: of the ones connected (Android Auto too), the last to come has the music. An
        // ignored one never does (Ignore Bluetooth devices first); with fewer than two left, the usual rules decide.
        val nowMs = System.currentTimeMillis()
        val present = bt + (if (auto) listOf(AUTO) else emptyList())
        // A device that drops out for a moment and comes back (an earbud taken out, a car reconnecting) keeps when it
        // first came: before, its blip made it the newest, and the music went back to it a couple of seconds later.
        for ((k, at) in arrived) if (k !in present) gone[k] = at to nowMs
        gone.entries.removeAll { nowMs - it.value.second > BLIP_MS }
        val before = arrived + present.filter { it !in arrived }.mapNotNull { k -> gone[k]?.let { k to it.first } }
        arrived = BtIgnoreRules.arrivals(before, present, nowMs)
        // Android Auto is the car: it starts a few seconds after the car's own Bluetooth connects. That car (a Bluetooth
        // output that came within a minute of it) stands for both, so Android Auto starting never counts as a newer
        // device (it used to hand the music back to the earbud); the car keeps it, on its Bluetooth.
        val carBt = if (auto) arrived[AUTO]?.let { a -> bt.filter { isCar(it) && kotlin.math.abs((arrived[it] ?: 0L) - a) < 60_000 }
            .maxByOrNull { arrived[it] ?: 0L } } else null
        val compete = if (carBt != null) bt else present
        // Car always wins: the car (its Bluetooth, else Android Auto) has the music whenever it's here, headphones or not
        if (IgnoreBt.carFirst) {
            val known = IgnoreBt.carNames().toSet()
            val ign = if (IgnoreBt.on) ignored else emptySet()
            val car = outs.firstOrNull { it.type in BT && key(it) !in ign &&
                key(it) in known }   // the ones you said are your car
            val coming = if (car != null) { BtActive.carGoOn(); false } else bringCar(am, known, ign, bt, auto && !carIgnored)
            if (car != null || (auto && !carIgnored)) {
                use(car)          // the car's Bluetooth; with only Android Auto, where Android puts it (the car)
                hide(false)
                val name = car?.let { key(it) } ?: AUTO
                IgnoreBt.newest(name, compete.filter { it != name && it !in ign && it != AUTO }.joinToString(", "))
                IgnoreBt.report("", routed?.label ?: name, "")
                return
            }
            if (coming) { use(null); hide(false); return }   // (it's among the outputs in a moment, and this looks again)
        }
        if (IgnoreBt.newestOn) {
            val ign = (if (IgnoreBt.on) ignored else emptySet()) + (if (carIgnored) setOf(AUTO) else emptySet())
            val pick = BtIgnoreRules.newest(compete, arrived, ign)
            val d = pick?.takeIf { it != AUTO }?.let { k -> outs.firstOrNull { it.type in BT && key(it) == k } }
            if (pick == AUTO || d != null) {
                use(d)          // Android Auto: where Android puts it (the car); else the newest device
                hide(d != null && pick != carBt && (auto || carAhead))   // headphones newer than Android Auto: kept from it (not the car itself)
                IgnoreBt.newest(pick!!, compete.filter { it != pick && it !in ign }.joinToString(", "))
                val here = if (IgnoreBt.on) ((bt + calls).filter { it in ignored } + (if (carIgnored) listOf(AUTO) else emptyList())).distinct().joinToString(", ") else ""
                IgnoreBt.report(here, routed?.label ?: if (pick == AUTO) AUTO else "", "")
                return
            }
        }
        IgnoreBt.newest("", "")
        if (carIgnored) { keepFromAuto(outs, ignored, bt + calls); return }
        // (kept from Android Auto or not: after the output is picked, below)
        val ignoring = IgnoreBt.on && !auto
        // Where Android plays by itself when nothing's ignored: a Bluetooth device first, then USB or wired (as Outputs.now)
        val natural = (outs.firstOrNull { it.type in BT && key(it) !in ignored } ?: outs.firstOrNull { it.type in WIRED })?.let { key(it) }
        val target = BtIgnoreRules.keepOn(ignoring, ignored, bt, previous, outs.mapNotNull { key(it) })
        previous = BtIgnoreRules.previousAfter(ignoring, ignored, bt, natural, previous)
        // Held on the output it's on before an ignored device even comes (not only once it's here): Android then has
        // nothing to move when the car connects, so there's no split second of the sound going to it and back
        val ahead = if (target == null && ignoring && ignored.isNotEmpty() && bt.none { it in ignored }) natural else null
        val kept = (target ?: ahead)?.let { t -> outs.firstOrNull { key(it) == t } }
        // Nothing among the outputs to keep it on while an ignored device has it. Other headphones that are there; else
        // your headphones may still be connected with the car pushed in front of them (most phones play to one Bluetooth
        // device at a time): Android is asked to play on them (BtActive), and this looks again when it has. With none
        // connected at all, the phone's own speaker, where it would play with the ignored device not there. Where the
        // app can't tell which (before Android 14, or Nearby devices not allowed) it's left as it is, and said.
        var why = ""
        var d = kept
        if (ignoring) BtActive.known   // (its routes start coming before a car does)
        if (d == null && ignoring && bt.any { it in ignored }) {
            d = outs.firstOrNull { key(it) !in ignored }
            if (d == null) {
                val (to, say) = pushedAside(am, ignored, false)
                d = to; why = say
            }
        }
        use(d)
        hide(carAhead && d != null)
        val here = if (IgnoreBt.on) bt.filter { it in ignored }.joinToString(", ") else ""
        IgnoreBt.report(here, routed?.label ?: "", when {
            here.isEmpty() || d != null -> ""   // (on the speaker: IgnoreBt.report says why)
            auto -> "Android Auto is connected, and its sound can't be moved"
            else -> why
        })
    }

    /** (9.2.5, the owner's: after voice typing the music stayed on the headphones on the dashboard) Your car is connected, but
     *  the phone plays on the headphones: Android is asked for the car. Not while a call link is open (someone is being heard
     *  through the headphones: voice typing, a call); right after it. With Android Auto on ([auto]), only when the music
     *  really goes to headphones. True: it's on its way. */
    private fun bringCar(am: AudioManager, cars: Set<String>, ignored: Set<String>, bt: List<String>, auto: Boolean): Boolean {
        val name = BtIgnoreRules.carToBring(cars, ignored, bt, BtActive.connected()) ?: return false
        if (auto && !onHeadphones(am)) return false
        if (BtMic.linked() || Voice.micSince > 0 || am.mode == AudioManager.MODE_RINGTONE || am.mode == AudioManager.MODE_IN_CALL) {
            SoundLog.note("$name is pushed aside while something listens: asked for once that's over")
            BtActive.lookIn(2_500)
            return true
        }
        return BtActive.bring(name)
    }

    /** Whether the music goes to Bluetooth headphones now: as the sound output says, else where Android sends media (Android 13
     *  on; false when it can't be told). */
    private fun onHeadphones(am: AudioManager): Boolean {
        Outputs.onHeadphones()?.let { return it }
        if (android.os.Build.VERSION.SDK_INT < 33) return false
        val media = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build()
        val d = runCatching { am.getAudioDevicesForAttributes(media) }.getOrNull()?.firstOrNull() ?: return false
        return d.type in BT && key(d)?.let { !IgnoreBt.isCar(it) } ?: true
    }

    /** Android Auto is on and the car is ignored: the music on your headphones (Bluetooth ones not ignored, else wired)
     *  and kept from Android Auto. With none connected, the phone's own speaker. */
    private fun keepFromAuto(outs: List<AudioDeviceInfo>, ignored: Set<String>, here: List<String>) {
        val am = Music.ctx.getSystemService(AudioManager::class.java)
        var d = outs.firstOrNull { it.type in BT && key(it) !in ignored } ?: outs.firstOrNull { it.type in WIRED }
        var why = ""
        // (9.1.10, the owner's) The car's Bluetooth pushes the headphones aside with Android Auto too: they're asked for
        // first. It went straight to the phone's speaker, turned right down: the music played on with no sound anywhere.
        if (d == null && am != null) pushedAside(am, ignored, true).let { (to, say) -> d = to; why = say }
        use(d)
        hide(d != null || why.isNotEmpty())   // (while Android is being asked, kept from Android Auto as well)
        val car = (here.filter { it in ignored } + listOf(AUTO)).first()
        IgnoreBt.report(car, routed?.label ?: "", if (d != null) "" else why.ifEmpty { "your headphones aren't connected" })
    }

    /** The headphones aren't among the outputs with an ignored device here: asked for, when they're connected behind it.
     *  Where the music goes meanwhile (null: where Android puts it), and why, to say in Settings. */
    private fun pushedAside(am: AudioManager, ignored: Set<String>, auto: Boolean): Pair<AudioDeviceInfo?, String> {
        val asked = BtActive.handBack(previous, ignored)
        val others = if (asked == null) BtActive.otherNames(ignored) else emptyList()
        return when (BtIgnoreRules.pushedAside(asked != null, others.isNotEmpty(), BtActive.known, auto)) {
            // (on the speaker already: there until they have it, not to and fro)
            BtIgnoreRules.Aside.WAIT -> device?.takeIf { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } to "Android is being asked to play on $asked"
            BtIgnoreRules.Aside.SPEAKER -> speaker(am) to ""
            BtIgnoreRules.Aside.LEAVE -> null to when {
                others.isNotEmpty() -> "the phone keeps giving it the music, not ${others.first()}"
                BtActive.can -> ""   // its routes are still coming: it looks again when they have
                BtActive.there -> "allow Nearby devices below, and the app can give your headphones the music back"
                else -> "your headphones aren't connected (or the phone let them go when it connected)"
            }
        }
    }

    /** The phone's own speaker, to play on while a device you ignore is the only other place (not while bit-perfect has
     *  a USB DAC, which Android doesn't list). */
    private fun speaker(am: AudioManager): AudioDeviceInfo? =
        if (runCatching { Music.usbDirect }.getOrDefault(false)) null
        else runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } }.getOrNull()

    private fun hide(on: Boolean) {
        if (on == hidden) return
        if (!on && held()) return   // no longer kept from Android Auto: after the second look (see HOLD_MS)
        hidden = on
        players.keys.toList().forEach { attrs(it, on) }
    }

    private fun use(d: AudioDeviceInfo?) {
        if (d?.id == device?.id) return   // the same one (or none, as before)
        if (d == null && held()) return  // let go of a device still connected: after the second look (see HOLD_MS)
        device = d
        routed = d?.let { out(it) }
        if (d != null && d.type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) BtActive.goOn()
        SoundLog.note(if (d == null) "music left where Android puts it" else "music kept on ${routed?.label} (type ${d.type})")
        players.keys.toList().forEach { p -> runCatching { p.setPreferredAudioDevice(d) } }
    }

    /** A let-go of the device the music is kept on, while it's still connected: waits for the second look (true), or
     *  is that look (false: go ahead). */
    private fun held(): Boolean {
        val d = device ?: return false
        if (releaseNow) return false
        val am = Music.ctx.getSystemService(AudioManager::class.java) ?: return false
        if (runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).none { it.id == d.id } }.getOrDefault(true)) return false
        asked = true
        if (!holding) { holding = true; h.postDelayed(secondLook, HOLD_MS) }
        return true
    }

    // ---- (8.4.20, the owner's: after a Discord call in the car the music played on, its bar moving, with no sound) ----
    // A voice app that hung up can leave the phone set for a call (Slack, Discord): Android then sends the music the
    // call's way (the car's hands-free side, closed), and nothing is heard though it plays. While an app claims a call
    // with no call sound going (KeepPlaying), the music is asked onto the car's (or headphones') music side; and when
    // the music comes back after a call, or the claim is seen, the car gets one pause and play (as when it connects), so
    // its stereo turns back to the music.
    private var afterCall: AudioDeviceInfo? = null

    /** An app claims a call that isn't going (on), or the phone is back to normal (off). */
    fun callLeftOver(on: Boolean) {
        if (!on) {
            if (afterCall == null) return
            afterCall = null
            if (device == null) players.keys.toList().forEach { p -> runCatching { p.setPreferredAudioDevice(null) } }
            SoundLog.note("the phone isn't set for a call any more: the music goes where Android puts it again")
            return
        }
        if (device != null || afterCall != null) return   // (kept on a chosen output already: Ignore Bluetooth devices)
        val music = musicSide() ?: return
        afterCall = music
        players.keys.toList().forEach { p -> runCatching { p.setPreferredAudioDevice(music) } }
        SoundLog.note("an app left the phone set for a call: the music is asked onto ${out(music).label}'s music side")
    }

    /** The Bluetooth output music plays on (not a call's), if one is connected and not ignored. */
    private fun musicSide(): AudioDeviceInfo? {
        val am = Music.ctx.getSystemService(AudioManager::class.java) ?: return null
        val ignored = runCatching { if (IgnoreBt.on) IgnoreBt.ignored().toSet() else emptySet() }.getOrDefault(emptySet())
        val outs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }.getOrDefault(emptyList())
            .filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
        return outs.getOrNull(BtIgnoreRules.musicSide(outs.map { key(it) }, ignored, IgnoreBt.carFirst, Outputs.carProjecting && !hidden) { IgnoreBt.likelyCar(it) })
    }

    /** The car (or headphones) given one pause and play a moment from now, for its sound to start again: only with a
     *  Bluetooth music output connected and music playing. */
    fun nudgeSoon(why: String) {
        if (nudgePending || musicSide() == null) return
        nudgePending = true
        SoundLog.note(why)
        h.postDelayed(nudge, 1_500)
    }
}
