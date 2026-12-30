package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

/** (9.2.4) Queue History, above Your queues: the songs that have played in each of your queues ([QueueHistoryRules]), kept in
 *  queue-history.json between runs, and in a backup beside the queues. [PlaybackCore] says what began. */
object QueueHistory {
    private val file get() = File(Music.ctx.filesDir, "queue-history.json")
    private val FORM = MapSerializer(String.serializer(), ListSerializer(QueueHistoryRules.Played.serializer()))
    private var all by mutableStateOf<Map<String, List<QueueHistoryRules.Played>>>(emptyMap())
    private var read = false
    private var saving: Job? = null

    /** Shown in Now playing's queue: until it's tapped again, or the app closes. */
    var shown by mutableStateOf(false)

    /** What played before the song that's on, in the queue that's on, the oldest first. */
    val before: List<QueueHistoryRules.Played> get() = QueueHistoryRules.before(all[PlaybackCore.queueId].orEmpty(), Music.current()?.id)

    /** (the app starting) What was kept, read in the background. A song that began meanwhile comes after it. */
    fun load() {
        Music.bg({ readText(file)?.let { JSON.decodeFromString(FORM, it) } ?: emptyMap() }) { was, err ->
            if (err != null) Crashes.note("The queues' history couldn't be read: ${err.message?.take(120)}")
            val since = all
            all = (was.orEmpty().keys + since.keys).associateWith { k -> since[k].orEmpty().fold(was.orEmpty()[k].orEmpty(), QueueHistoryRules::plus) }
            read = true
        }
    }

    fun began(t: Track, index: Int) = put(PlaybackCore.queueId) { QueueHistoryRules.plus(it, QueueHistoryRules.Played(t, System.currentTimeMillis() / 1000, index)) }

    /** Another list is played in the queue that's on. */
    fun startedWith(queue: List<Track>) = put(PlaybackCore.queueId) { l -> if (QueueHistoryRules.stays(l, queue.map { it.id })) l else emptyList() }

    /** The queue without an id was given one (it was put aside for another). */
    fun named(id: String) {
        val l = all[""] ?: return
        if (id.isNotEmpty()) { all = all - "" + (id to l); save() }
    }

    private fun put(id: String, change: (List<QueueHistoryRules.Played>) -> List<QueueHistoryRules.Played>) {
        val was = all[id].orEmpty(); val now = change(was)
        if (now !== was) { all = all + (id to now); save() }
    }

    /** Back to a song of the history: the queue goes on from its place in it. One that's no longer in the queue is put after
     *  the song that's on, and played. */
    fun goBack(p: QueueHistoryRules.Played) {
        val i = QueueUndoRules.indexIn(Music.queue.map { it.id }, p.index, p.track.id)
        if (i != null) Music.playIndex(i) else PlaybackCore.playAgain(p.track)
    }

    /** Written a few seconds after the last change. */
    private fun save() {
        if (saving != null) return
        saving = Music.scope.launch {
            delay(4000)
            saving = null
            if (!read || Music.restoring) { if (!read) save(); return@launch }
            all = QueueHistoryRules.kept(all, Music.queues.map { it.id }.toSet() + PlaybackCore.queueId)
            val now = all
            Music.bg({ synchronized(FORM) { writeAtomic(file, JSON.encodeToString(FORM, now)) } })
        }
    }
}
