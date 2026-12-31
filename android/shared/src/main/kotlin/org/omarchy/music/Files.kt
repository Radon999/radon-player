package org.omarchy.music

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

fun writeAtomic(file: File, text: String) {
    file.parentFile?.mkdirs()
    val tmp = File(file.path + ".tmp")
    tmp.writeText(text)
    // Windows won't rename over a file that's there (renameTo just fails, and nothing was ever saved): replace it
    try {
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: Exception) {
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

fun readText(file: File): String? = try { file.readText() } catch (_: Exception) { null }
