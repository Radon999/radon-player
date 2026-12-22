package org.omarchy.music

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** (8.4.27, the owner's) The moods you gave songs yourself (Tagger) that Remove all moods took away, kept to put back,
 *  like the mood examples it removes. By song (name and lead artist) so they find the song again wherever its file is,
 *  with the place it was in as a fallback. picked: kept for good; soft: yours until a rescan (8.4.3 to 8.4.36; put back as kept for good since 8.4.37). */
object MineBackupRules {
    const val PREF = "moods_mine_removed"
    @Serializable data class Mine(val song: String = "", val path: String = "", val picked: String = "", val soft: String = "")

    private val json = Json { ignoreUnknownKeys = true }
    private val ser = ListSerializer(Mine.serializer())

    fun parse(text: String): List<Mine> =
        if (text.isBlank()) emptyList() else runCatching { json.decodeFromString(ser, text) }.getOrDefault(emptyList())
            .filter { (it.song.isNotEmpty() || it.path.isNotEmpty()) && (it.picked.isNotEmpty() || it.soft.isNotEmpty()) }

    /** The backup to keep: these, or (none taken away this time) the one already kept, so an empty removal never wipes it. */
    fun keep(old: String, removed: List<Mine>): String {
        val good = removed.filter { (it.song.isNotEmpty() || it.path.isNotEmpty()) && (it.picked.isNotEmpty() || it.soft.isNotEmpty()) }
        return if (good.isEmpty()) old else json.encodeToString(ser, good.distinctBy { it.song.ifEmpty { it.path } })
    }
}
