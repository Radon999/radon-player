package org.omarchy.music

/** Lyrics and our own named tags (MOOD_LYRICS) for the files the app's own writers don't do (M4A, Ogg, Opus…), as on the
 *  PC (9.0.5: the phone left every one of them alone): a file of yours with All files access, or a download. */
object ExtraTags {
    fun hasLyrics(ctx: Ctx, uri: String) = FileTags.fileOf(uri)?.let { TagLibrary.hasLyrics(it) } ?: false

    /** Lyrics (null: leave them) and named tags ("" takes one off) into the file; true if it wrote. */
    fun write(ctx: Ctx, uri: String, lyrics: String?, named: Map<String, String>): Boolean = runCatching {
        val real = FileTags.fileOf(uri) ?: return@runCatching false
        FileTags.ready()
        SafeWrite.edit(ctx, real.path, real.extension.lowercase(), unchanged = { !it }) { f -> TagLibrary.into(f, lyrics, named) }
            .also { if (it) FileTags.readAgain(uri) }
    }.getOrDefault(false)
}
