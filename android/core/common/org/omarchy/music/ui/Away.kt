package org.omarchy.music.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.omarchy.music.Music

/** (9.2.2, the owner's: "buttery smooth in every aspect") What a page shows that has to go through all your music (your albums, an
 *  artist's songs, the genres…), worked out away from the screen and kept: the page opens at once, with what it showed last, and
 *  what's new takes its place when it's ready. Each was gathered on the screen's own thread as the page opened, and again in the
 *  middle of every song, when its play was counted. (Main thread.) */
private object Away {
    val kept = object : LinkedHashMap<String, Pair<List<Any?>, Any>>(32, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Pair<List<Any?>, Any>>?) = size > 40
    }
    /** So little music that it's done before a frame is over. */
    fun little() = runCatching { Music.lib.items.size + Music.local.files.size < 500 }.getOrDefault(true)
}

/** name: what it is; keys: what it's made from (when one changes it's made again). Null: never made yet, and on its way. */
@Composable
fun <T : Any> rememberAway(name: String, keys: List<Any?>, make: () -> T): T? {
    var tick by remember { mutableStateOf(0) }
    tick
    val was = Away.kept[name]
    @Suppress("UNCHECKED_CAST")
    if (was != null && was.first == keys) return was.second as T
    if (Away.little()) return make().also { Away.kept[name] = keys to it }
    LaunchedEffect(name, keys) {
        val m = withContext(Dispatchers.Default) { runCatching(make).getOrNull() } ?: return@LaunchedEffect
        Away.kept[name] = keys to m; tick++
    }
    @Suppress("UNCHECKED_CAST")
    return was?.second as T?
}

/** Whether it's made from these already (not what was shown last while it's on its way). */
fun awayReady(name: String, keys: List<Any?>): Boolean = Away.kept[name]?.first == keys
