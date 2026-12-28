package org.omarchy.music

/** The song options menu as you made it (Settings › Personalization › Song options menu, [MenuOptionsRules]). */
object SongMenu {
    private val R = MenuOptionsRules
    fun hidden(): Set<String> = R.hidden(Prefs.text(R.PREF), Prefs.text(R.OLD))
    fun hide(ids: Set<String>) = Prefs.setText(R.PREF, R.keep(ids))
    /** Whether it is in an order of your own. */
    val ordered: Boolean get() = Prefs.text(R.ORDER).isNotBlank()
}
