package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import org.omarchy.music.Updater

/** Settings' Update row: a newer version is out; Update, then a bar with how far its download is (it goes on in the
 *  background: the phone's notification and the PC's tray icon say the same), then Install when it waits for you. */
@Composable
internal fun UpdateRow(v: String, activity: Any?) {
    val state = Updater.state
    Line("Update", when (state) {
        "" -> "Radon Player $v is out (you have ${Updater.version})"
        "working" -> "Downloading Radon Player $v: ${Updater.words}"
        "confirm" -> "Radon Player $v is downloaded: $TAP Install"
        "installing" -> "Installing Radon Player $v…"
        else -> state
    }, false) {
        when (state) {
            "working" -> Pill("Cancel", quiet = true) { Updater.cancel() }
            "installing" -> Unit
            "confirm" -> Pill("Install") { Updater.askAgain(activity) }
            else -> Pill("Update") { Updater.install() }
        }
    }
    if (LocalFavOnly.current || state.isEmpty()) return   // (Favorite settings and the search show the row alone)
    Column(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, bottom = 8.dp)) {
        Text(when (state) {
            "working" -> "Radon Player $v: ${Updater.words}  You can use other apps meanwhile."
            "confirm" -> "Radon Player $v is downloaded."
            "installing" -> "Installing Radon Player $v…"
            else -> state
        }, style = T.sub)
        if (state == "working") Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(6.dp).clip(R.pill).background(C.muted.copy(alpha = 0.25f))) {
            Updater.part?.let { p -> Box(Modifier.fillMaxWidth(p.coerceAtLeast(0.01f)).fillMaxHeight().background(C.accent)) }
        }
    }
}
