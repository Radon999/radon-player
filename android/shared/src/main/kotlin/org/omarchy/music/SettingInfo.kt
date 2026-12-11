package org.omarchy.music

/** What every setting does, in full: the text behind the ⓘ beside a setting's name (6.2). The Settings rows used to
 *  carry these explanations themselves, which made Settings long; now a row says only what the setting is doing right
 *  now, and the whole explanation is here, with all the room it needs. Keyed by the setting's name as its row shows it.
 *  [Info.text] is said on both the phone and the PC; [Info.phone] and [Info.pc] are added on that one only. Paragraphs
 *  are separated by an empty line. The parts are split only to keep the files a readable size. */
object SettingInfo {
    class Info(val text: String, val phone: String = "", val pc: String = "")

    val all: Map<String, Info> by lazy {
        SettingInfoPart1.all + SettingInfoPart2.all + SettingInfoPart3.all + SettingInfoPart4.all + SettingInfoPart5.all
    }
    internal val parts get() = listOf(SettingInfoPart1.all, SettingInfoPart2.all, SettingInfoPart3.all, SettingInfoPart4.all, SettingInfoPart5.all)

    fun of(name: String, onPhone: Boolean): String {
        val i = all[name] ?: return ""
        return listOf(i.text, if (onPhone) i.phone else i.pc).map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n\n")
    }
}
