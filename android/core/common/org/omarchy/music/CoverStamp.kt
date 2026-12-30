package org.omarchy.music

import java.util.concurrent.ConcurrentHashMap

/** (9.2.2, the owner's: "completely smooth when switching songs, even if you skip really fast") Which edition of a song file's
 *  cover is the one of today, so a cover read once can be kept: a file's number goes up when the file is written (its tags, a
 *  cover, a cut) or found changed, and its pictures kept under the old number are never shown again. Until now the covers inside
 *  your files were not kept on the phone at all, and the ones read ahead for the next songs were thrown away at every song. */
object CoverStamp {
    private val at = ConcurrentHashMap<String, Int>()
    // A file goes by two names on the phone (its place on it, and Android's own address): the second, as covers are read from it
    private val also = ConcurrentHashMap<String, String>()

    fun of(uri: String): Int = at[uri] ?: 0

    /** (the background) A cover is read from this file: known by its other name too from now on. */
    fun reading(uri: String) {
        if (uri.startsWith("http") || !named.add(uri)) return
        runCatching { fileKey(uri) }.getOrNull()?.takeIf { it != uri }?.let { also[it] = uri }
    }
    private val named: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** The file (by any of its names) has been written, or was found changed. */
    fun changed(uri: String) {
        val names = LinkedHashSet<String>(); names += uri
        runCatching { fileKey(uri) }.getOrNull()?.let { names += it }
        for (n in names.toList()) also[n]?.let { names += it }
        for (n in names) at.merge(n, 1, Int::plus)
    }
}
