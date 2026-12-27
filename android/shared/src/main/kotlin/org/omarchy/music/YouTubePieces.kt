package org.omarchy.music

/** Reading an answer to one piece of a file ("Content-Range: bytes 0-1048575/3433514"). */
object YouTubePieces {
    /** The whole file's size, or -1 when it isn't said. */
    fun total(contentRange: String?): Long = contentRange?.substringAfterLast('/', "")?.trim()?.toLongOrNull() ?: -1

    /** Whether what went wrong is YouTube sending a web page ("are you a robot?") instead of its answer. */
    fun turnedAway(message: String?): Boolean = message.orEmpty().contains("Got HTML document", ignoreCase = true)
}
