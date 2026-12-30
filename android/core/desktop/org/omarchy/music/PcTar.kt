package org.omarchy.music

/** An archive (.tar.bz2) unpacked with the PC's own tar (Windows has had one since Windows 10). */
object PcTar {
    /** (blocking) Throws, with what tar said, if it couldn't. */
    fun unpack(archive: java.io.File, to: java.io.File) {
        to.mkdirs()
        val tar = System.getenv("SystemRoot")?.let { java.io.File(it, "System32\\tar.exe") }?.takeIf { it.isFile }?.path ?: "tar"
        val p = ProcessBuilder(tar, "-xf", archive.path, "-C", to.path).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) error("couldn't unpack it: ${out.trim().take(120)}")
    }
}
