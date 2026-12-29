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
