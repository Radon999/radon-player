package org.omarchy.music

/** (8.4.23, the owner's: Songs here twice listed seven songs the PC had once, and removing the "copy" deleted the
 *  only file) One file, however its path is written: a download's saved path and the folder scan's could name the
 *  same file with other slashes or other capitals (Windows doesn't tell them apart), and were taken for two songs. */
object FileKeys {
    private val DRIVE = Regex("^[A-Za-z]:/")

    /** The file's path as one key: forward slashes, no slash at the end, and on a Windows drive ("C:/…") in small
     *  letters (Windows paths ignore capitals). Linux and Android paths keep theirs: there they name other files. */
    fun key(path: String): String {
        val p = path.replace('\\', '/').trimEnd('/')
        return if (DRIVE.containsMatchIn(p)) p.lowercase() else p
    }

    fun same(a: String?, b: String?): Boolean = !a.isNullOrEmpty() && !b.isNullOrEmpty() && key(a) == key(b)
}
