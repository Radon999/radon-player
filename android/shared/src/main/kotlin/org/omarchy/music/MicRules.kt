package org.omarchy.music

/** (9.1.10, the owner's: "the mic is connected to the car, even though the sound is connected to the headphones, making it
 *  impossible for me to use hands-free") Which microphone hears you after the beep and in voice search, with Ignore
 *  Bluetooth devices: never an ignored device's; your headphones' if they can be had, else the phone's (or PC's) own. Pure. */
object MicRules {
    /** Of the Bluetooth microphones there are ([named], null: no name), the one to use: the first of [playsOn] (your
     *  headphones as the music goes to them, best first), else the first that isn't an ignored device's; null: none. */
    fun <T> pick(there: List<T>, named: (T) -> String?, playsOn: List<String>, may: (String?) -> Boolean): T? {
        val ok = there.filter { may(named(it)) }
        return playsOn.firstNotNullOfOrNull { n -> ok.firstOrNull { named(it) == n } } ?: ok.firstOrNull()
    }

    /** Of the headsets connected, the one to ask Android for: only one the music could play on ([playsOn]), so a watch
     *  that also takes calls is never asked. */
    fun ask(connected: List<String>, playsOn: List<String>, may: (String?) -> Boolean): String? =
        playsOn.firstOrNull { it in connected && may(it) }

    /** (9.1.10, the owner's: no sound in the headphones nor the truck until Bluetooth was turned off and on) A Bluetooth
     *  call link (what a headset's or car's microphone is heard over) left open with nobody on it: the car takes it for a
     *  call and mutes the music, and Android holds back the music to headphones, whatever one pauses, plays or switches.
     *  open: a link is open; mineFor: how long the app has had one open to listen (ms; under 0: it hasn't); mode: the
     *  phone's (0 normal, 3 an app says it's on a voice call); mic: any app is recording; voice: any call's sound plays. */
    fun linkStuck(open: Boolean, mineFor: Long, mode: Int, mic: Boolean, voice: Boolean): Boolean =
        open && mineFor !in 0..LISTEN_MOST_MS && (mode == 0 || mode == 3) && !mic && !voice
    /** The longest the app listens (ten seconds to begin, a minute to speak), and the link's opening and closing. */
    const val LISTEN_MOST_MS = 90_000L

    /** The PC: of its microphones by name, the one to listen with instead of its default one; null: the default. Only while
     *  an ignored device has a microphone among them: the one of the output the music is on, else one that is no
     *  Bluetooth device's ([bluetooth]: those seen before). Windows names both "Headphones (Name)", "Headset (Name)". */
    fun pcPick(mics: List<String>, ignoring: Boolean, ignored: Collection<String>, bluetooth: Collection<String>, playsOn: String): String? {
        fun of(mic: String, out: String) = core(out).length >= 3 && mic.contains(core(out), ignoreCase = true)
        if (!ignoring || mics.none { m -> ignored.any { of(m, it) } }) return null
        val left = mics.filter { m -> ignored.none { of(m, it) } && !m.startsWith("Primary Sound", ignoreCase = true) }
        return left.firstOrNull { of(it, playsOn) } ?: left.firstOrNull { m -> bluetooth.none { of(m, it) } }
    }

    /** "Headphones (WF-1000XM6 Stereo)" as "WF-1000XM6": the device's own name. */
    internal fun core(name: String): String = (Regex("\\(([^()]+)\\)\\s*$").find(name)?.groupValues?.get(1) ?: name)
        .replace(Regex("\\s*(Stereo|Hands-Free( AG Audio)?)$", RegexOption.IGNORE_CASE), "").trim()
}
