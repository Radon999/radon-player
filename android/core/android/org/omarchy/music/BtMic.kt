package org.omarchy.music

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/** (9.1.10, the owner's) Your headphones' microphone while the car you ignore is connected. Android lets apps have only
 *  one Bluetooth microphone: that of the device it would put a call on. With the car connected that is the car, even
 *  once the music has been handed back to the headphones ([BtActive] moves the music alone). Android's own way for an app
 *  to be heard through a headset of its choosing is startVoiceRecognition: that headset becomes the one for calls, and
 *  its microphone opens. The car stays connected, for Android Auto and its maps; calls go to the headphones from then on
 *  (the owner's fine with that) until the car connects again. Needs Nearby devices, as handing the music back does. */
@SuppressLint("MissingPermission")
object BtMic {
    private val h by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    @Volatile private var headset: BluetoothHeadset? = null
    @Volatile private var music: BluetoothA2dp? = null
    private var asked = false
    private const val MOST_MS = 4_000L
    private const val LINK_MS = 5_000L

    private fun allowed() = Build.VERSION.SDK_INT >= 31 && Music.ctx.checkSelfPermission(BtActive.CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Android's list of headsets, asked for ahead (it comes a moment later): BtRoute, each time it looks. */
    fun prepare() {
        if (asked || !allowed()) return
        runCatching {
            val a = Music.ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return
            asked = a.getProfileProxy(Music.ctx, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) { headset = proxy as? BluetoothHeadset }
                override fun onServiceDisconnected(profile: Int) { headset = null }   // (Bluetooth off: it comes back with it)
            }, BluetoothProfile.HEADSET)
            a.getProfileProxy(Music.ctx, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) { music = proxy as? BluetoothA2dp }
                override fun onServiceDisconnected(profile: Int) { music = null }
            }, BluetoothProfile.A2DP)
        }
    }

    private fun name(d: BluetoothDevice) = runCatching { d.name }.getOrNull()?.trim().orEmpty()
    /** Its own name and the one you gave it on the phone: Android's lists of outputs have either. */
    private fun names(d: BluetoothDevice) = listOfNotNull(name(d), runCatching { if (Build.VERSION.SDK_INT >= 30) d.alias else null }.getOrNull()?.trim()).filter { it.isNotEmpty() }.distinct()

    /** The headphones to ask for, null when there are none, or it can't be done. */
    fun other(): BluetoothDevice? {
        if (!IgnoreBt.on) return null
        if (!allowed()) { SoundLog.note("the headphones' microphone can't be asked for: Nearby devices isn't allowed"); return null }
        val all = runCatching { headset?.connectedDevices }.getOrNull().orEmpty()
        val i = MicRules.askOf(all.map(::names), BtRoute.headphones(), BtRoute::may)
        if (i < 0) SoundLog.note("no headphones with a microphone to ask for (for calls: ${all.joinToString { name(it) }.ifEmpty { "none" }})")
        return all.getOrNull(i)
    }

    /** Their microphone opened; done(false), with everything as it was, when it isn't within a few seconds. Main thread. */
    fun take(d: BluetoothDevice, done: (Boolean) -> Unit) {
        val am = Music.ctx.getSystemService(AudioManager::class.java)
        val hs = headset
        if (am == null || hs == null || Build.VERSION.SDK_INT < 31) { done(false); return }
        val n = name(d)
        fun ask() = runCatching { hs.startVoiceRecognition(d) }.onFailure { SoundLog.note("Android refused the headphones' microphone: ${it.javaClass.simpleName}") }.getOrDefault(false)
        fun wait() {
            val from = android.os.SystemClock.elapsedRealtime()
            var set = false
            h.post(object : Runnable {
                override fun run() {
                    if (!set) runCatching {
                        am.availableCommunicationDevices.firstOrNull { it.type in LINKS && it.productName?.toString()?.trim() in names(d) }?.let { set = am.setCommunicationDevice(it) }
                    }
                    val open = runCatching { hs.isAudioConnected(d) }.getOrDefault(false)
                    val took = android.os.SystemClock.elapsedRealtime() - from
                    when {
                        set && open -> { SoundLog.note("listening through $n's microphone, not the ignored device's (open in $took ms)"); h.postDelayed({ done(true) }, 300) }
                        took > MOST_MS -> { SoundLog.note("$n's microphone didn't open: the phone's instead"); give(d); done(false) }
                        else -> h.postDelayed(this, 150)
                    }
                }
            })
        }
        if (ask()) wait()
        // (one left open by a run that was closed is shut by the first asking: asked once more)
        else h.postDelayed({ if (ask()) wait() else { SoundLog.note("$n wouldn't open its microphone: the phone's instead"); done(false) } }, 800)
    }

    /** Given back: the headphones to their music. (The request first: left in place, Android would open it again.) */
    fun give(d: BluetoothDevice) {
        if (Build.VERSION.SDK_INT >= 31) runCatching { Music.ctx.getSystemService(AudioManager::class.java)?.clearCommunicationDevice() }
        runCatching { headset?.stopVoiceRecognition(d) }
    }

    /** (9.2.4, the owner's: "the microphone went to the car again") The device you ignore whose call link is open now, null: none,
     *  or it is a call's. The one asked for isn't always the one that opens: Android opens it on the device calls go to,
     *  which a car coming back into range takes over, and the phone's speech recognition may open one of its own. */
    fun wrong(): BluetoothDevice? {
        if (!IgnoreBt.on || !allowed()) return null
        val d = open() ?: return null
        val mode = runCatching { Music.ctx.getSystemService(AudioManager::class.java)!!.mode }.getOrDefault(-1)
        return d.takeIf { MicRules.wrongLink(names(d), mode, BtRoute::may) }
    }
    /** Whether any Bluetooth call link is open (false where it can't be told). */
    fun linked(): Boolean = allowed() && open() != null

    private var guard: Runnable? = null
    /** While the DJ listens: an ignored device's link that opens is closed at once, and the phone's own microphone hears the rest. */
    fun guard(on: Boolean) {
        guard?.let { h.removeCallbacks(it) }; guard = null
        if (!on || !IgnoreBt.on || !allowed()) return
        var shut = 0
        guard = object : Runnable {
            override fun run() {
                wrong()?.let { d ->
                    if (shut++ < 3) { SoundLog.note("${name(d)}'s microphone opened while listening, and you ignore it: closed, the phone's own instead"); give(d) }
                }
                h.postDelayed(this, 400)
            }
        }.also { h.postDelayed(it, 400) }
    }

    // ---- (9.2.4) whether the headphones really get the music: SoundBackRules ----
    private val told = HashSet<String>()   // those the phone has said "playing" for, in this run
    private var looks: Runnable? = null
    private var step = 0                   // what was tried by the looks going on
    /** The headphones the music is meant for now, as Android's music side has them; null: none, or not a matter of Bluetooth. */
    private fun meantFor(): BluetoothDevice? {
        if (!allowed() || runCatching { Music.usbDirect || Music.cast != null }.getOrDefault(false)) return null
        val out = BtRoute.routed ?: runCatching { Outputs.now(Music.ctx) }.getOrNull() ?: return null
        if (out.kind != "bluetooth") return null
        return runCatching { music?.connectedDevices }.getOrNull().orEmpty().firstOrNull { out.label.trim() in names(it) }
    }
    private fun sent(d: BluetoothDevice) = runCatching { music?.isA2dpPlaying(d) }.getOrNull() == true
    /** While the music is known to be on (just before listening): does this phone say so? Then its "no" counts later. */
    fun learn() { val d = meantFor() ?: return; if (Music.player?.isPlaying == true) { if (sent(d)) told += d.address else told -= d.address } }

    /** The music is on again (after listening, or your Play): a moment from now, is it sent to the headphones? If not, it is
     *  brought back, a step at a time. */
    fun heard(why: String) {
        if (looks != null && step > 0) return   // (being brought back now: its own pause and play comes by here too)
        looks?.let { h.removeCallbacks(it) }; looks = null; step = 0
        if (!allowed()) return
        val am = Music.ctx.getSystemService(AudioManager::class.java) ?: return
        var missed = 0
        looks = object : Runnable {
            override fun run() {
                val d = meantFor()
                val yes = d != null && sent(d)
                if (d != null && yes) told += d.address
                if (yes || d == null) missed = 0 else missed++
                val busy = am.mode != AudioManager.MODE_NORMAL || Voice.micSince > 0
                var after = SoundBackRules.EVERY_MS
                val go = when (SoundBackRules.next(d != null && Music.player?.isPlaying == true, d != null && d.address in told, yes, open() != null, busy, missed, step)) {
                    SoundBackRules.Do.DONE -> { if (step > 0 && yes) SoundLog.note("the music is heard on ${name(d!!)} again"); false }
                    SoundBackRules.Do.WAIT -> true
                    SoundBackRules.Do.ANEW -> {
                        SoundLog.note("$why: the music plays, but the phone isn't sending it to ${name(d!!)}: its sound started anew")
                        step = 1; missed = 0; BtRoute.again(); true
                    }
                    SoundBackRules.Do.LINK -> {
                        SoundLog.note("still nothing on ${name(d!!)}: its call link opened and closed, for Android to let the music through")
                        step = 2; missed = 0; after = LINK_MS   // (its pause and play are over by then)
                        if (open() == null) runCatching { headset?.startVoiceRecognition(d) }
                        h.postDelayed({ give(d); h.postDelayed({ Voice.musicKick() }, 1_200) }, 1_200)
                        true
                    }
                    SoundBackRules.Do.SAY -> {
                        SoundLog.note("the phone won't send the music to ${name(d!!)}")
                        Music.toast("The phone isn't sending the music to ${name(d)}: turn its Bluetooth off and on")
                        false
                    }
                }
                if (go) h.postDelayed(this, after) else { looks = null; step = 0 }
            }
        }.also { h.postDelayed(it, SoundBackRules.FIRST_MS) }
    }

    /** The wake words' own recording (its audio session; 0: not listening). */
    @Volatile var wakeSession = 0
    private var looking = false
    private fun open(): BluetoothDevice? = runCatching { headset?.let { hs -> hs.connectedDevices.firstOrNull { hs.isAudioConnected(it) } } }.getOrNull()
    private fun stuck(am: AudioManager): BluetoothDevice? {
        val d = open() ?: return null
        val mine = Voice.micSince.let { if (it > 0) android.os.SystemClock.elapsedRealtime() - it else -1 }
        // (someone heard over a Bluetooth link: not the wake words' own listening, which is always on, nor the phone's microphone)
        val mic = runCatching { am.activeRecordingConfigurations.any { c ->
            c.clientAudioSessionId != wakeSession && (c.audioDevice?.type ?: AudioDeviceInfo.TYPE_BLUETOOTH_SCO) in LINKS } }.getOrDefault(true)
        val voice = runCatching { am.activePlaybackConfigurations.any { it.audioAttributes.usage == android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION } }.getOrDefault(true)
        return d.takeIf { MicRules.linkStuck(true, mine, am.mode, mic, voice) }
    }

    /** (9.1.10, the owner's: silent in the headphones and in the truck until Bluetooth was turned off and on) A moment from
     *  now (a Play, or the microphone given back): a call link left open with nobody on it ([MicRules.linkStuck]) is
     *  closed, and the music started again. What the app asked for is taken back first; then the headset is asked to
     *  listen, at which Android closes a link left over (and which is taken back at once if it opens one). A link that
     *  stays open is another app's or the phone's own: said, with what does help. */
    fun unstick() {
        if (looking || !allowed()) return
        val am = Music.ctx.getSystemService(AudioManager::class.java) ?: return
        looking = true
        fun end() { looking = false }
        fun closed(n: String, how: String) { SoundLog.note("$n's call link was open with nobody on it: closed ($how)"); end(); Voice.musicKick() }
        h.postDelayed({
            if (stuck(am) == null) { end(); return@postDelayed }
            h.postDelayed({   // (twice, a moment apart: not one only just closing, or a call only just starting)
                val d = stuck(am) ?: run { end(); return@postDelayed }
                give(d)
                h.postDelayed({
                    if (open() == null) { closed(name(d), "the app's own"); return@postDelayed }
                    if (stuck(am) == null) { end(); return@postDelayed }
                    if (am.mode == AudioManager.MODE_NORMAL && runCatching { headset?.startVoiceRecognition(d) }.getOrNull() == true) give(d)
                    h.postDelayed({
                        if (open() == null) closed(name(d), "left over") else {
                            if (stuck(am) != null) {
                                SoundLog.note("${name(d)}'s call link is open with nobody on it, and won't close")
                                Music.toast("${name(d)} is stuck as if on a call, so the music can't be heard: turn the phone's Bluetooth off and on")
                            }
                            end()
                        }
                    }, 1_500)
                }, 1_000)
            }, 1_500)
        }, 1_500)
    }

    val LINKS = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)
}
