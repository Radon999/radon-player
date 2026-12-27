package org.omarchy.music

/** Whether a file of yours is really still on this device. A song found on a service is shown as your own copy of it
 *  when you have one ([YourCopies.localOf]); a copy deleted since your music was last read (in a file manager, or put
 *  in the trash) was still shown as yours ("FLAC 24") when it would in fact stream. Asked once a file, remembered for
 *  a short while (a row is drawn many times). Any doubt (it can't be asked) counts as still there. */
object FilesHere {
    private val seen = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Boolean>>()
    private const val KEEP_MS = 15_000L

    private val windows by lazy { System.getProperty("os.name").orEmpty().startsWith("Windows") }

    /** Whether a song's file is one this device could have: a download here, or a file at one of its own addresses. (9.0.5)
     *  Not the other device's file, in a playlist synced from there, of a song this one has no copy of: it plays as a stream. */
    fun here(t: Track): Boolean = Music.lib.has(t.id) || t.isFile &&
        (t.file?.let { MusicFolderRules.thisDevices(it, platformName == "android", windows) } ?: true)

    fun gone(uri: String?): Boolean {
        if (uri.isNullOrEmpty()) return false
        val now = System.currentTimeMillis()
        seen[uri]?.takeIf { now - it.first < KEEP_MS }?.let { return it.second }
        if (seen.size > 2000) seen.clear()
        val gone = runCatching { Music.ctx.uriMissing(uri) }.getOrDefault(false)   // (surely gone: never a moment's refusal)
        seen[uri] = now to gone
        return gone
    }
}
