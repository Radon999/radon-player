package org.omarchy.music

/** (9.0, the owner's: "you would be able to select any setting that was a switch as a widget") The settings that are a
 *  plain switch, each with how it is read and how it is turned (the very thing its switch in Settings does, so what
 *  follows from it happens too: the Bluetooth rule applied, the sound changed). Left out: the ones that can't be turned
 *  without a question from Android or a sign-in (notifications, the lock screen player, the microphone's, starting with
 *  the computer), and the ones that only belong to one screen's making (a preset's, a card's). */
object SettingSwitches {
    class Item(val key: String, val name: String, val group: String, val phone: Boolean = true, val pc: Boolean = true,
               val get: () -> Boolean, val set: (Boolean) -> Unit)

    private fun pref(key: String, name: String, group: String, default: Boolean = false, phone: Boolean = true, pc: Boolean = true,
                     after: () -> Unit = {}) =
        Item(key, name, group, phone, pc, { Prefs.on(key, default) }, { Prefs.set(key, it); after() })
    private fun sound(key: String, name: String, phone: Boolean = true, pc: Boolean = true) =
        Item(key, name, "Sound", phone, pc, { Prefs.on(key) }, { Music.setOpt(key, it) })

    private val ALL: List<Item> by lazy { listOf(
        Item(Prefs.IGNORE_BT, "Ignore Bluetooth devices", "Bluetooth", get = { IgnoreBt.on }, set = { IgnoreBt.setOn(it) }),
        Item(Prefs.CAR_FIRST, "Car always wins", "Bluetooth", get = { IgnoreBt.carFirst }, set = { IgnoreBt.setCarFirst(it) }),
        Item(Prefs.NEWEST_BT, "Newest Bluetooth device wins", "Bluetooth", get = { IgnoreBt.newestOn }, set = { IgnoreBt.setNewest(it) }),
        sound(Prefs.MONO, "Mono"),
        sound(Prefs.AUTO_MONO, "Auto mono"),
        Item("eq", "Equalizer", "Sound", get = { Music.eq.on }, set = { Music.setEqOn(it) }),
        Item("bit_perfect", "Bit-perfect", "Sound", get = { Music.bitPerfect }, set = { Music.chooseBitPerfect(it) }),
        sound(Prefs.CLIP_GUARD, "Clip guard"),
        sound(Prefs.SMOOTH_PEAKS, "Smooth distortion on loud songs"),
        sound(Prefs.DITHER, "Dither"),
        sound(Prefs.HQ_RESAMPLE, "High-quality resampling"),
        sound(Prefs.LOUDNESS, "Loudness compensation"),
        sound(Prefs.DETAIL, "Detail"),
        Item(Prefs.SMART_TRANSITIONS, "Smart transitions", "Playback", get = { Prefs.on(Prefs.SMART_TRANSITIONS) }, set = { Music.setOpt(Prefs.SMART_TRANSITIONS, it) }),
        pref(PlaybackCore.STREAM_AHEAD, "Fetch the next song ahead", "Playback", default = true),
        pref(Prefs.QUEUE_MOVE, "Move, don't duplicate", "Playback"),
        pref(Prefs.CONTINUE, "Continue where you left off", "Playback"),
        pref(Prefs.KEEP_PLAYING, "Keep playing", "Playback", default = true, pc = false),
        Item("multi_queue", "Multiple queues", "Playback", get = { Music.multiQueue }, set = { Music.setMultiQueue(it) }),
        pref(Prefs.NOTIF_SHUFFLE, "Shuffle button in the notification", "Playback", pc = false, after = { Music.musicVersion++ }),
        Item(WakeRules.BUTTONS_ONLY, "Wake word listening", "DJ", get = { !WakeWord.buttonsOnly }, set = { WakeWord.chooseButtonsOnly(!it) }),
        Item("dj_voice", "The DJ's voice", "DJ", get = { Music.djVoice }, set = { Music.chooseDjVoice(it) }),
        Item("discord", "Show on Discord", "Other", get = { Discord.on }, set = { Discord.setOn(it) }),
        Item(DiscordCoverRules.PREF, DiscordCoverRules.NAME, "Other", get = { DiscordCovers.on }, set = { DiscordCovers.set(it) }),
        pref(BatterySaverRules.PREF, "Battery saver", "Other"),
        pref(SyncPlaylists.AUTO_SYNC, "Auto playlist sync", "Other", after = { Music.musicVersion++ }),
        Item("lyrics_translate", "Translate other languages (lyrics)", "Other", get = { Music.lyricsTranslate }, set = { Music.setTranslateLyrics(it) }),
        pref(StreamLibraryRules.MOBILE_DATA, "Scan streamed songs on mobile data", "Other"),
    ) }

    /** The ones this device has, in Settings' order. */
    fun all(): List<Item> = ALL.filter { if (platformName == "android") it.phone else it.pc }
    fun of(key: String): Item? = all().firstOrNull { it.key == key }
    /** Turned the other way; what it is now (null: no such setting here). */
    fun toggle(key: String): Boolean? {
        val it = of(key) ?: return null
        val to = !runCatching { it.get() }.getOrDefault(false)
        runCatching { it.set(to) }.onFailure { e -> Crashes.note("A setting's widget couldn't turn ${it.name}: $e") }
        return runCatching { it.get() }.getOrDefault(to)
    }
}
