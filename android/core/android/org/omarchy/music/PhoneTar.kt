package org.omarchy.music

import java.io.File
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream

/** An archive (.tar.bz2: the listening models, the DJ's voice) unpacked on the phone, as the PC's tar does there. */
object PhoneTar {
    /** (blocking) archive unpacked into to, and nothing outside it. leave: files in it that aren't needed, by name. */
    fun unpack(archive: File, to: File, leave: (String) -> Boolean = { false }) {
        TarArchiveInputStream(BZip2CompressorInputStream(archive.inputStream().buffered(1 shl 16))).use { tar ->
            val root = to.canonicalPath + File.separator
            while (true) {
                val e = tar.nextEntry ?: break
                val f = File(to, e.name)
                if (!f.canonicalPath.startsWith(root)) continue
                if (e.isDirectory) { f.mkdirs(); continue }
                if (leave(e.name)) continue
                f.parentFile?.mkdirs()
                f.outputStream().use { tar.copyTo(it) }
            }
        }
    }
}
