package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** (8.4.40, the owner's) The PC's side of saving a lyrics card or clip in the background
 *  ([org.omarchy.music.ui.ClipSaves]): closing the window leaves the app in the tray, where the save goes on. The tray
 *  icon's text says how far it is ([line]); a tray note says when it's saved ([done]); Quit waits for it ([quitWhenDone]). */
object ClipSaveService {
    /** "Saving “…”: 45%", or null with none going. */
    var line by mutableStateOf<String?>(null)
        private set
    /** What to say in a tray note (taken by the window, then null). */
    var done by mutableStateOf<String?>(null)
    /** Quit was chosen while saving: the app quits once it's done. */
    @Volatile var quitWhenDone: (() -> Unit)? = null

    fun keep(title: String?, p: Float?, n: Int, done: String? = null) {
        if (done != null) this.done = done
        line = title?.let { "Saving “$it”" + (if (p != null) ": ${(p * 100).toInt()}%" else "…") + (if (n > 1) " (${n - 1} more after it)" else "") }
        if (title == null) quitWhenDone?.let { q -> quitWhenDone = null; q() }
    }
}
