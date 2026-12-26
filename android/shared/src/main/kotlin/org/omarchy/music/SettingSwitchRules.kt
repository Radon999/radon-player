package org.omarchy.music

/** (9.0, the owner's: "setting shortcuts as widgets… an Ignore Bluetooth devices switch right on my home screen") A
 *  setting that is a switch, as a widget: a tap turns it on or off, without opening the app. Pure. */
object SettingSwitchRules {
    /** Where a phone widget keeps which setting it is. */
    fun widgetKey(id: Int) = "phone_widget_switch_$id"
    /** What the widget says under the setting's name. */
    fun state(on: Boolean) = if (on) "On" else "Off"
    /** The PC's widget holds several: their keys, kept in one line. */
    fun parse(text: String): List<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    fun join(keys: List<String>): String = keys.distinct().joinToString(",")
    /** A setting picked or let go for the PC's widget. */
    fun toggled(keys: List<String>, key: String): List<String> = if (key in keys) keys - key else keys + key
}
