package org.omarchy.music

/** Whether a file of yours is really still on this device. A song found on a service is shown as your own copy of it
 *  when you have one ([YourCopies.localOf]); a copy deleted since your music was last read (in a file manager, or put
 *  in the trash) was still shown as yours ("FLAC 24") when it would in fact stream. Asked once a file, remembered for
 *  a short while (a row is drawn many times). Any doubt (it can't be asked) counts as still there. */
object FilesHere {
    private val seen = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Boolean>>()
    private const val KEEP_MS = 15_000L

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
