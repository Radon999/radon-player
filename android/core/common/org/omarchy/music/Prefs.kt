package org.omarchy.music

import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.mutableStateOf

/** 2.0's switches (crossfade, crossfeed, the lock screen player…), each kept on its own; all off until you
 *  turn them on (but the ones in ON_AT_FIRST: the sound ones, and Smart transitions). Read in Compose, a change shows straight away. */
object Prefs {
    private var store: PrefsStore? = null
    private var signIns: PrefsStore? = null
    // (9.2.2) Each switch redraws what reads it, and only that. They were one map to Compose, so any of them written (what the DJ
    // played last, a search's words, a slider being dragged) had every row, every effect and every visualizer worked out again.
    private val values = Values()
    private class Values {
        private val at = java.util.concurrent.ConcurrentHashMap<String, Any>()
        // (a fixed set of marks made at the start, a key's by its hash: one made later could be unknown to a drawing under way)
        private val policy = object : SnapshotMutationPolicy<Int> {
            override fun equivalent(a: Int, b: Int) = false
            override fun merge(previous: Int, current: Int, applied: Int) = applied
        }
        private val marks = Array(1024) { mutableStateOf(0, policy) }
        private val any = mutableStateOf(0, policy)
        private fun mark(k: String) = marks[(k.hashCode() xor (k.hashCode() ushr 12)) and 1023]
        private val turn = java.util.concurrent.atomic.AtomicInteger()
        private fun changed(k: String) { val n = turn.incrementAndGet(); mark(k).value = n; any.value = n }
        operator fun get(k: String): Any? { mark(k).value; return at[k] }
        operator fun set(k: String, v: Any) { if (at.put(k, v) != v) changed(k) }
        fun remove(k: String) { if (at.remove(k) != null) changed(k) }
        fun putAll(m: Map<String, Any>) { for ((k, v) in m) set(k, v) }
        fun toMap(): Map<String, Any> { any.value; return HashMap(at) }
    }

    fun init(ctx: Ctx) {
        if (store != null) return
        val main = PrefsStore(ctx, "radon-2"); val own = PrefsStore(ctx, SignInFiles.PREFS)
        values.putAll(open(main, own))
        store = main; signIns = own
        // (Loudness compensation starts off. Until 5.3 a line here switched it on for anyone who had settings but had never
        // set it, to keep it for those who'd had it from the start: it also caught every new install at its second
        // start. Everyone who had it from the start has had it written down long since.)
    }

    /** (9.1.11, the owner's: "make sure that the API key for AI does not get saved in backups") The AI key and the
     *  pages' sign-ins are in a file of their own, which Android's own backup leaves out (backup_rules.xml): in with the
     *  switches, they went along with them. The ones there from before are moved: written in their own file first, only
     *  then taken out of the other. All of both, back. */
    internal fun open(main: PrefsStore, own: PrefsStore): Map<String, Any> {
        val all = main.load(); val mine = own.load()
        for ((k, v) in all) if (BackupMerge.isSignIn(k)) {
            if (k in mine || own.putNow(k, v)) main.remove(k)
        }
        return all + mine
    }
    private fun put(key: String, v: Any) { (if (BackupMerge.isSignIn(key)) signIns else store)?.put(key, v) }

    /** Switches on from the start (until you turn them off), so a new install sounds its best without a look at
     *  Settings: Clip guard, Smooth distortion on loud songs, Dither, HQ resampling, Detail. (Loudness compensation
     *  starts off.) */
    private val ON_AT_FIRST get() = setOf(CLIP_GUARD, SMOOTH_PEAKS, DITHER, HQ_RESAMPLE, DETAIL, BP_AUTO, SMART_TRANSITIONS)   // (Smart transitions: 6.2.1)

    fun on(key: String, default: Boolean = false): Boolean = values[key] as? Boolean ?: (default || key in ON_AT_FIRST)
    fun set(key: String, on: Boolean) { values[key] = on; put(key, on) }
    fun num(key: String, default: Float): Float = (values[key] as? Float) ?: default
    fun setNum(key: String, v: Float) { values[key] = v; put(key, v) }
    fun text(key: String, default: String = ""): String = values[key] as? String ?: default
    fun setText(key: String, v: String) { values[key] = v; put(key, v) }
    /** As if it had never been set: back to how it starts. */
    fun unset(key: String) { values.remove(key); (if (BackupMerge.isSignIn(key)) signIns else store)?.remove(key) }
    fun all(): Map<String, Any> = values.toMap()
    fun restore(m: Map<String, Any?>) {
        for ((k, v) in m) when (v) {
            is Boolean -> { values[k] = v; put(k, v) }
            is Number -> { values[k] = v.toFloat(); put(k, v.toFloat()) }
            is String -> { values[k] = v; put(k, v) }
        }
    }

    // The keys.
    const val CROSSFADE = "crossfade"            // song crossfade
    const val CROSSFADE_SECS = "crossfade_secs"  // its length
    const val GAPLESS = "gapless"                // (8.4.13) gapless: the next song starts as this one ends
    const val SMART_TRANSITIONS = "smart_transitions"
    const val CROSSFEED = "crossfeed"
    const val MONO = "mono"                      // Now playing's Mono: both sides in each ear
    const val AUTO_MONO = "auto_mono"            // Mono on its own while the chosen earbuds are connected
    const val CLIP_GUARD = "clip_guard"          // a peak limiter instead of hard clipping
    const val DITHER = "dither"                  // TPDF dither when cut to 16-bit
    const val SMOOTH_PEAKS = "smooth_peaks"      // Smooth distortion on loud songs: clipped peaks rebuilt, 3 dB of room
    const val BALANCE = "balance"                // -1 … 1 (a number)
    const val CROSSFEED_K = "crossfeed_k"        // crossfeed's strength (a number: 0.2, 0.3, 0.45)
    const val DETAIL = "detail"                  // Detail: background sounds brought forward
    const val TILT = "tilt"                      // dB: > 0 brighter, < 0 warmer (a number)
    const val RG_TARGET = "rg_target"            // ReplayGain's levelling target, LUFS (a number: -23, -18, -16, -14)
    const val LOUDNESS = "loudness_comp"         // loudness compensation at low volume
    const val BP_AUTO = "bit_perfect_auto"       // bit-perfect turns itself on with a USB DAC and off without one (BitPerfectAutoRules)
    const val BP_TONES = "bp_tones"              // bit-perfect: the equalizer's Bass and Treble still heard (then not bit-perfect)
    const val PLAIN_FLAC = "plain_flac_decoder"   // the phone: Android's own FLAC decoder, not the phone maker's (off at first)
    const val HQ_RESAMPLE = "hq_resample"        // the PC: a longer, sharper resampling filter when the rate has to change
    const val AUTO_MONO_DEVICE = "auto_mono_device"   // which earbuds (their Bluetooth name)
    const val CONTINUE = "continue_across"       // continue where you left off, across the PC and the phone
    const val SMART_SHUFFLE = "smart_shuffle"
    const val QUEUE_MOVE = "queue_move"          // Play next / Add to queue: a song already waiting is moved up, not put in twice
    const val LOUDNESS_CHECK = "loudness_check"
    const val LOCK_SCREEN = "lock_screen_player"
    /** The phone: Keep playing, no other app taking the sound pauses the music, only a call (KeepPlayingRules). On at first. */
    const val KEEP_PLAYING = "keep_playing"
    /** The phone: Always show the player notification, paused for however long (KeepReadyRules). Off at first. */
    const val KEEP_READY = "keep_player_ready"
    /** Pause on these devices: the outputs the music pauses for (PauseOnRules.join); this device's own, never synced. */
    const val PAUSE_ON = "pause_on_devices"
    /** On (as it always was): Shuffle beside Repeat in the notification and on the lock screen; off: Download in its place. */
    const val NOTIF_SHUFFLE = "notif_shuffle_button"
    const val NOTIF_HINTED = "notif_hinted"
    const val DL_QUALITY = "dl_quality"          // downloads: "flac24" (hi-res where Tidal has it), "flac16", "mp3" (320 kbps)
    const val DL_VERSION = "dl_version"          // downloads: "explicit" (the explicit version where there are two) or "clean"
    const val IGNORE_BT = "ignore_bt"            // Ignore Bluetooth devices: the music stays where it was when one connects
    const val IGNORE_BT_DEVICES = "ignore_bt_devices"   // which ones (their names, one per line)
    const val IGNORE_BT_SEEN = "ignore_bt_seen"  // Bluetooth outputs seen before, to pick from (names, one per line)
    // Left from Ignore Bluetooth devices: no stutter at all (Shizuku, taken out in 5.0.1): read once by BtLeftOff (the
    // phone), which says what to switch back on, then forgotten
    const val IGNORE_BT_SHIZUKU = "ignore_bt_shizuku"
    const val IGNORE_BT_MEDIA_OFF = "ignore_bt_media_off"   // the truck's connections it switched off ("name" or "name|profile")
    const val IGNORE_BT_AUTO = "ignore_bt_auto"
    const val IGNORE_BT_AUTO_STOPPED = "ignore_bt_auto_stopped"   // Android Auto stopped by it
    const val NEWEST_BT = "newest_bt"            // Newest Bluetooth device wins: the last one to connect has the music
    const val CAR_FIRST = "car_first"            // Car always wins (the phone): the car has the music whenever it's connected
    const val CAR_YES = "car_marked_yes"         // Bluetooth outputs you said are a car (names, one per line)
    const val CAR_NO = "car_marked_no"           // …and ones you said are not
}
