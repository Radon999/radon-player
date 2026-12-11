package org.omarchy.music

/** Settings › Playback › Songs excluded from Auto mono ([AutoMonoSkipRules]): the list as it is kept (a switch, so it
 *  syncs and is in backups with the rest), and whether the song playing is on it. */
object AutoMonoSkip {
    private val R = AutoMonoSkipRules
    @Volatile private var made: Pair<String, List<AutoMonoSkipRules.Song>>? = null

    fun all(): List<AutoMonoSkipRules.Song> {
        val text = Prefs.text(R.PREF)
        made?.takeIf { it.first == text }?.let { return it.second }
        return R.parse(text).also { made = text to it }
    }

    fun has(t: Track?): Boolean = t != null && all().let { it.isNotEmpty() && R.has(it, t.title, t.artist) }

    fun add(t: Track) { Prefs.setText(R.PREF, R.write(R.added(all(), AutoMonoSkipRules.Song(t.title, t.artist)))); runCatching { AutoMono.check() } }
    fun remove(s: AutoMonoSkipRules.Song) { Prefs.setText(R.PREF, R.write(R.removed(all(), s))); runCatching { AutoMono.check() } }
}
