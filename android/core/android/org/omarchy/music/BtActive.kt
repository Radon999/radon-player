package org.omarchy.music

import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.media.RouteDiscoveryPreference
import android.os.Build

/** Handing the music back to your headphones (Ignore Bluetooth devices, the phone). Most phones play to one Bluetooth
 *  device at a time: when the car connects, Android makes it the one that plays, and the earbuds, still connected, are
 *  no longer among the outputs an app can ask for (the owner's truck played with the earbuds in, 5.3.25). Android's own
 *  output switcher can give them the music back, and so can an app through the same door (MediaRouter2's system
 *  routes), on Android 14 on and with Nearby devices allowed (BLUETOOTH_CONNECT and BLUETOOTH_SCAN: with them the app
 *  sees every connected Bluetooth device, and may move the music between them). Main thread. */
object BtActive {
    const val CONNECT = "android.permission.BLUETOOTH_CONNECT"
    const val SCAN = "android.permission.BLUETOOTH_SCAN"
    private const val TYPE_A2DP = 8          // MediaRoute2Info.TYPE_BLUETOOTH_A2DP
    private const val TYPE_HEARING_AID = 23
    private const val TYPE_BLE = 26          // MediaRoute2Info.TYPE_BLE_HEADSET

    private var router: MediaRouter2? = null
    private val asks = HandBackAsks()
    private val h by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }

    private fun has(p: String) = androidx.core.content.ContextCompat.checkSelfPermission(Music.ctx, p) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

    /** Android 14 on: the phone has this door at all. */
    val there: Boolean get() = Build.VERSION.SDK_INT >= 34
    /** It can be done: Android 14 on, and Nearby devices allowed. */
    val can: Boolean get() = there && has(CONNECT) && has(SCAN)

    private fun start(): MediaRouter2? {
        if (Build.VERSION.SDK_INT < 34 || !can) return null
        router?.let { return it }
        return runCatching {
            val r = MediaRouter2.getInstance(Music.ctx)
            if (Build.VERSION.SDK_INT >= 34) r.registerRouteCallback(Music.ctx.mainExecutor, object : MediaRouter2.RouteCallback() {
                // A device came or went as Android's routes have it (the earbuds seen at last): look again
                override fun onRoutesUpdated(routes: List<MediaRoute2Info>) { h.removeCallbacks(again); h.postDelayed(again, 300) }
            }, RouteDiscoveryPreference.Builder(listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO), false).build())
            router = r
            r
        }.getOrNull()
    }
    private val again = Runnable { runCatching { BtRoute.check() } }

    /** A route's device by its own name, as the outputs and your ignored devices have it ([BtIgnoreRules.ownName]). */
    @android.annotation.SuppressLint("MissingPermission")
    private fun own(r: MediaRoute2Info): String = BtIgnoreRules.ownName(r.name.toString(), runCatching {
        Music.ctx.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
            .map { it.name.orEmpty().trim() to it.alias.orEmpty().trim() }
    }.getOrDefault(emptyList()))

    /** The connected Bluetooth devices that aren't ignored, as Android's routes name them (the earbuds the car pushed
     *  aside among them). Empty when there are none, or it can't be told. */
    private fun others(ignored: Set<String>): List<MediaRoute2Info> {
        val r = start() ?: return emptyList()
        if (Build.VERSION.SDK_INT < 34) return emptyList()
        return runCatching { r.routes.filter { it.isSystemRoute && it.type in setOf(TYPE_A2DP, TYPE_BLE, TYPE_HEARING_AID) &&
            own(it) !in ignored } }.getOrDefault(emptyList())
    }

    /** Android's routes are known (they come a moment after the first look): only then is "no headphones" true. Looking
     *  starts them coming, so BtRoute asks this each time it looks. */
    val known: Boolean get() {
        val r = start() ?: return false
        return Build.VERSION.SDK_INT >= 34 && runCatching { r.routes.any { it.isSystemRoute } }.getOrDefault(false)
    }

    fun otherNames(ignored: Set<String>): List<String> = others(ignored).map(::own)

    /** Ask Android to play on your headphones ([prefer]: the ones the music was on, when they're there) and not on the
     *  ignored device that has it. The name asked for; null when there are none, it can't be done, or it has been asked
     *  enough for now ([HandBackAsks]: it looks again by itself later). The outputs change when Android has done it, and BtRoute looks again. */
    fun handBack(prefer: String?, ignored: Set<String>): String? {
        val r = start() ?: return null
        if (Build.VERSION.SDK_INT < 34) return null
        val list = others(ignored)
        val to = list.firstOrNull { own(it) == prefer } ?: list.firstOrNull() ?: return null
        val name = own(to)
        val now = android.os.SystemClock.elapsedRealtime()
        when (val wait = asks.next(now)) {
            HandBackAsks.ASK -> {}
            HandBackAsks.BUSY -> return name   // asked a moment ago: Android is at it
            HandBackAsks.ENOUGH -> { SoundLog.note("Android won't play on $name: not asked again until you press Play"); return null }
            else -> { h.removeCallbacks(again); h.postDelayed(again, wait); return null }
        }
        SoundLog.note("asked Android to play on $name, not on the device you ignore")
        runCatching { r.transferTo(to) }.onFailure { SoundLog.note("Android refused: ${it.javaClass.simpleName}") }
        h.postDelayed(again, HandBackAsks.EVERY_MS + 200)   // still on the ignored device then: asked again, or given up
        return name
    }

    // ---- (9.2.5) Car always wins: the car asked for, when the headphones were made the one that plays ----
    private val carAsks = HandBackAsks()

    /** The Bluetooth devices connected for music, playing or pushed aside, by their own names. */
    fun connected(): List<String> = otherNames(emptySet())

    /** Ask Android to play on [name] (your car). True while it's asked or about to be; false: it can't be, or was asked enough. */
    fun bring(name: String): Boolean {
        val r = start() ?: return false
        if (Build.VERSION.SDK_INT < 34) return false
        val to = others(emptySet()).firstOrNull { own(it) == name } ?: return false
        when (val wait = carAsks.next(android.os.SystemClock.elapsedRealtime())) {
            HandBackAsks.ASK -> {}
            HandBackAsks.BUSY -> return true
            HandBackAsks.ENOUGH -> { SoundLog.note("Android won't play on $name: not asked again until you press Play"); return false }
            else -> { lookIn(wait); return false }
        }
        SoundLog.note("asked Android to play on $name (Car always wins)")
        runCatching { r.transferTo(to) }.onFailure { SoundLog.note("Android refused: ${it.javaClass.simpleName}") }
        lookIn(HandBackAsks.EVERY_MS + 200)
        return true
    }
    /** BtRoute looks again in ms. */
    fun lookIn(ms: Long) { h.removeCallbacks(again); h.postDelayed(again, ms) }
    /** The car has the music, or you pressed Play. */
    fun carGoOn() = carAsks.goOn()
    fun carFresh() = carAsks.fresh(android.os.SystemClock.elapsedRealtime())

    /** The headphones have the music, or a device came or went: asking may go on. */
    fun goOn() = asks.goOn()
    /** You pressed Play: they're asked for again at once. */
    fun fresh() = asks.fresh(android.os.SystemClock.elapsedRealtime())
}
