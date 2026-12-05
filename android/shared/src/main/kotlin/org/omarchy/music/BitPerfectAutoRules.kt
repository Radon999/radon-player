package org.omarchy.music

/** Bit-perfect by itself (Settings › Sound quality): on while the sound goes to a USB DAC, off when it goes anywhere
 *  else (Bluetooth headphones, the speaker), so it is never left on by accident. Pure. */
object BitPerfectAutoRules {
    /** What to set bit-perfect to as the sound moves, or null to leave it.
     *  auto: the switch; on: bit-perfect now; wasKey: the output before ("" when this is the first look since the app
     *  started); nowKey, nowKind: the output now ("usb" is a DAC or other USB sound device).
     *  To a DAC: on. Away from one, or from one output to another that isn't a DAC: off. The first look only ever
     *  turns it on (what was set by hand for a sound card that was there all along stays). */
    fun onMove(auto: Boolean, on: Boolean, wasKey: String, nowKey: String, nowKind: String): Boolean? = when {
        !auto -> null
        nowKind == "usb" -> if (on) null else true
        !on || wasKey.isEmpty() || wasKey == nowKey -> null
        else -> false
    }

    /** The switch has just been turned on: bit-perfect follows where the sound is going right now. */
    fun onSwitchedOn(on: Boolean, nowKind: String): Boolean? = (nowKind == "usb").takeIf { it != on }

    fun said(turnedOn: Boolean, label: String): String =
        if (turnedOn) "Bit-perfect is on: the sound goes to $label" else "Bit-perfect is off: the sound now goes to $label"
}
