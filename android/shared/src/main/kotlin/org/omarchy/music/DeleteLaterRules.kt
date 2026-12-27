package org.omarchy.music

/** (9.0.5, the owner's) The song playing, deleted: its file can't go while it plays, so it is remembered and goes as soon
 *  as another song is on, without asking for it again. Kept over a restart. */
object DeleteLaterRules {
    /** The songs waiting, a line each. This device's own ("sync_" stays here). */
    const val PREF = "sync_delete_later"

    /** A song to delete once it isn't playing; everywhere: out of the playlists, favorites and library too, as you said. */
    @kotlinx.serialization.Serializable
    data class Item(val track: Track, val everywhere: Boolean = false)

    fun parse(text: String): List<Item> = text.lineSequence().filter { it.isNotBlank() }
        .mapNotNull { runCatching { JSON.decodeFromString(Item.serializer(), it) }.getOrNull() }.toList()
    fun write(items: List<Item>): String = items.joinToString("\n") { JSON.encodeToString(Item.serializer(), it) }

    /** Asked again for a song waiting already: the newest answer counts. */
    fun add(items: List<Item>, item: Item): List<Item> = items.filter { it.track.id != item.track.id } + item
    fun without(items: List<Item>, ids: Set<String>): List<Item> = items.filter { it.track.id !in ids }

    /** The ones that can go now: every one but the song playing. */
    fun ready(items: List<Item>, playing: String?): List<Item> = items.filter { it.track.id != playing }

    fun said(title: String): String = "“$title” is playing: it's deleted as soon as you switch songs"
}
