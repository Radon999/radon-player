package org.omarchy.music

import android.annotation.SuppressLint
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
    private var asked = false
    private const val MOST_MS = 4_000L

    private fun allowed() = Build.VERSION.SDK_INT >= 31 && Music.ctx.checkSelfPermission(BtActive.CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Android's list of headsets, asked for ahead (it comes a moment later): BtRoute, each time it looks while ignoring. */
    fun prepare() {
        if (asked || !allowed()) return
        runCatching {
            val a = Music.ctx.getSystemService(BluetoothManager::class.java)?.adapter ?: return
            asked = a.getProfileProxy(Music.ctx, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) { headset = proxy as? BluetoothHeadset }
                override fun onServiceDisconnected(profile: Int) { headset = null }   // (Bluetooth off: it comes back with it)
            }, BluetoothProfile.HEADSET)
        }
    }

    private fun name(d: BluetoothDevice) = runCatching { d.name }.getOrNull()?.trim().orEmpty()

    /** The headphones to ask for, null when there are none, or it can't be done. */
    fun other(): BluetoothDevice? {
        if (!IgnoreBt.on) return null
        if (!allowed()) { SoundLog.note("the headphones' microphone can't be asked for: Nearby devices isn't allowed"); return null }
        val all = runCatching { headset?.connectedDevices }.getOrNull().orEmpty()
        val n = MicRules.ask(all.map(::name), BtRoute.headphones(), BtRoute::may) ?: return null
        return all.first { name(it) == n }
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
                        am.availableCommunicationDevices.firstOrNull { it.type in LINKS && it.productName?.toString()?.trim() == n }?.let { set = am.setCommunicationDevice(it) }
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

    val LINKS = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)
}
