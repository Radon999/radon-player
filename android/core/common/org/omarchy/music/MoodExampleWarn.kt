package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.omarchy.music.MoodExampleWarnRules as R

/** (9.1.6, the owner's) The warning that more than 50 songs aren't a mood example yet ([MoodExampleWarnRules]): looks
 *  when your songs or your examples have changed, and says it as a notification (the PC: a note by the clock). */
object MoodExampleWarn {
    private var turned by mutableIntStateOf(0)

    val on: Boolean get() { turned; return Prefs.on(R.PREF) }

    fun set(want: Boolean) {
        Prefs.set(R.PREF, want)
        Prefs.setText(R.DAY, "")
        turned++
        if (want) Music.bg({ check() })
    }

    /** Your songs that aren't a mood example yet: what My music lists with Show › Not a mood example yet. */
    fun songs(): List<Track> = (Music.mySongs() + StreamLibrary.songs()).filter { !MoodExamples.marked(Music.localOf(it)) }

    /** (off the screen's thread) Counts them, and warns if it's time to. True when it did. */
    @Synchronized fun check(today: String = LocalDate.now().toString()): Boolean {
        if (!Prefs.on(R.PREF) || Music.local.scanning) return false   // (your folders being read: not all your songs are there yet)
        if (Music.mySongs().isEmpty()) return false
        val n = songs().size
        val last = Prefs.text(R.DAY)
        val warn = R.due(true, n, last, today)
        val day = R.dayAfter(n, last, warn, today)
        if (day != last) Prefs.setText(R.DAY, day)
        if (warn) R.note(n).let { (title, text) -> SongNotes.say(title, text, SongNotes.EXAMPLES) }
        return warn
    }

    /** Started once, by [Music.init]. Nothing is counted while it's off, nor while nothing has changed; and a change is
     *  left to settle (songs coming one after another are one warning), ten looks at most. */
    suspend fun watch() {
        delay(20_000)
        var before: Any? = null; var checked: Any? = null; var waits = 0
        while (true) {
            if (Prefs.on(R.PREF)) runCatching {
                val now = listOf(Music.songsVersion, Music.savedVersion, MoodExamples.version, LocalDate.now().toString())
                if (now != checked && !Music.local.scanning) {
                    if (now == before || ++waits >= 10) { withContext(Dispatchers.Default) { check() }; checked = now; waits = 0 }
                }
                before = now
            }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; logWarn("the mood example warning", it) }
            AppVisible.nap(60_000, 5 * 60_000)
        }
    }
}
