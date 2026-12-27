package org.omarchy.music

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** (9.0.5, the owner's) The PC's note by the clock that a song that waited to be deleted is really gone, as a saved
 *  lyrics card's ([ClipSaveService]): said by the window, or from the tray. */
object SongNotes {
    /** (title, words) to say, the oldest first (taken by the window). */
    var toSay by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    /** What a note is of (the phone keeps a kind of notification for each; here they look the same). */
    const val DELETED = "deleted"
    const val EXAMPLES = "examples"
    @Suppress("UNUSED_PARAMETER")
    @Synchronized fun say(title: String, text: String, kind: String = DELETED) { toSay = toSay + (title to text) }
    @Synchronized fun take(): List<Pair<String, String>> = toSay.also { toSay = emptyList() }
}
