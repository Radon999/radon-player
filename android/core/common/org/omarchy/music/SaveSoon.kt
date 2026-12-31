package org.omarchy.music

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What changes often is written a few seconds after its first change, all of it at once (Queue History, DJ History). Not
 *  before it has been read ([read]), nor while a backup is being put back. The main thread's. */
class SaveSoon(private val read: () -> Boolean, private val write: () -> Unit) {
    private var waiting: Job? = null

    operator fun invoke() {
        if (waiting != null) return
        waiting = Music.scope.launch {
            delay(4000)
            waiting = null
            if (!read() || Music.restoring) { if (!read()) invoke(); return@launch }
            write()
        }
    }
}
