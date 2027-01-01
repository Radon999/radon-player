package org.omarchy.music.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.omarchy.music.Music
import org.omarchy.music.PlayingRules
import org.omarchy.music.Remote
import org.omarchy.music.Track

/** What plays as the screens show it, for the lists with a Play and a seek bar for each song (Check these, Mood is right,
 *  the queued edits, the Tagger…): this device's own player, or the PC's while the phone is its remote. They followed only
 *  the phone's own player, so with Play on on, no row knew its song was the one playing and none had its seek bar. */
internal object PlayingHere {
    fun isOn(t: Track): Boolean {
        val n = Music.shownTrack() ?: return false
        return n.id == t.id || PlayingRules.same(n, t, fileOf(n), fileOf(t), Remote.active)
    }
    private fun fileOf(t: Track): String = t.file?.takeIf { it.isNotEmpty() } ?: runCatching { Music.lib.items[t.id]?.file }.getOrNull().orEmpty()
    val paused: Boolean get() = if (Remote.active) Remote.status.paused else Music.paused
    val at: Double get() = if (Remote.active) Remote.status.position else Music.position
    val length: Double get() = if (Remote.active) Remote.status.duration else Music.duration
}

/** Whether t is the song playing. (Its row is drawn again when that changes, not at every word from the PC.) */
@Composable
internal fun playsNow(t: Track): Boolean {
    val on by remember(t) { derivedStateOf { PlayingHere.isOn(t) } }
    return on
}

/** Whether what plays is paused. */
@Composable
internal fun pausedNow(): Boolean {
    val p by remember { derivedStateOf { PlayingHere.paused } }
    return p
}
