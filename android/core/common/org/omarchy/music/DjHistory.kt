package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer

/** (9.2.5, the owner's) DJ History: the DJ's sets that have played, over every run of it ([DjSetRules]), kept in
 *  dj-history.json between runs and in a backup. [DjDirector] says what began; the queue shows it under Queue History. */
object DjHistory {
    private val file get() = File(Music.ctx.filesDir, "dj-history.json")
    private val FORM = ListSerializer(DjSetRules.Played.serializer())
    private var read = false
    private var saving: Job? = null

    /** Every set that began, the oldest first (the one that's on is the last). */
    var all by mutableStateOf<List<DjSetRules.Played>>(emptyList())
        private set
    /** Open in the queue, each until it's tapped again or the app closes. */
    var shown by mutableStateOf(false)
    var comingShown by mutableStateOf(false)
    /** (9.2.6) The sets opened to their songs, by their key. */
    var open by mutableStateOf<Set<String>>(emptySet())
    fun flip(key: String) { open = if (key in open) open - key else open + key }

    /** A song of a set tapped: played, where it is in the queue, or after the song that's on when it isn't in it. */
    fun play(t: Track) = QueueHistory.goBack(QueueHistoryRules.Played(t.copy(dj = 0), 0, PlaybackCore.index))

    /** (the app starting) What was kept, read in the background; a set that began meanwhile comes after it. */
    fun load() {
        Music.bg({ readText(file)?.let { JSON.decodeFromString(FORM, it) } ?: emptyList() }) { was, err ->
            if (err != null) Crashes.note("The DJ's history couldn't be read: ${err.message?.take(120)}")
            all = all.fold(was.orEmpty(), DjSetRules::plus)
            read = true
        }
    }

    fun began(n: Int, set: Dj.Info, songs: List<Track>) {
        val now = DjSetRules.plus(all, DjSetRules.Played(set.kind, Dj.kindName(set.kind) ?: "", set.detail, set.line, set.fact, System.currentTimeMillis() / 1000, n, songs))
        if (now !== all) { all = now; save() }
    }

    /** Written a few seconds after the last change. */
    private fun save() {
        if (saving != null) return
        saving = Music.scope.launch {
            delay(4000)
            saving = null
            if (!read || Music.restoring) { if (!read) save(); return@launch }
            val now = all
            Music.bg({ synchronized(FORM) { writeAtomic(file, JSON.encodeToString(FORM, now)) } })
        }
    }
}
