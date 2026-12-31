package org.omarchy.music

import java.io.File
import java.net.URI

/** Lyrics and our own named tags (MOOD_LYRICS) for the files the app's own writers don't do (M4A, Ogg…), through
 *  the tag library: an M4A's ©lyr and iTunes "----" items, an Ogg's comments. (FLAC, MP3 and WAV: [LyricsTags.writeTags].) */
object ExtraTags {
    fun hasLyrics(ctx: Ctx, uri: String) = TagLibrary.hasLyrics(File(if (uri.startsWith("file:")) URI(uri).path else uri))

    /** Lyrics (null: leave them) and named tags ("" takes one off) into the file; true if it wrote. */
    fun write(ctx: Ctx, uri: String, lyrics: String?, named: Map<String, String>): Boolean = runCatching {
        val real = File(if (uri.startsWith("file:")) URI(uri).path else uri)
        // On a checked copy, then put over the file (SafeWrite): one writer at a time, never half a file
        SafeWrite.edit(ctx, real.path, real.extension.lowercase(), unchanged = { !it }) { f -> TagLibrary.into(f, lyrics, named) }
    }.getOrDefault(false)
}
