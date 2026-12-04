package org.omarchy.music

import java.io.File

/** Cut… (one song's options): the start or the end of the song's file taken off for good ([SongCut], the same on the
 *  phone and the PC, for every kind of file but WMA; the PC cuts that, and any file SongCut can't follow, with ffmpeg). The cut is made on a copy,
 *  checked, and put over your file ([SafeWrite]); a song that is playing gets it once it has finished. */
object SongCutter {
    private fun realOf(file: String): String = runCatching { FileTags.pathOf(file) }.getOrNull() ?: file

    /** The kind of file it is ("flac", "mp3"…). */
    fun extOf(t: Track, file: String): String =
        Music.lib.items[t.id]?.takeIf { it.file == file }?.format?.lowercase()?.takeIf { it.isNotEmpty() }
            ?: realOf(file).substringAfterLast('.', "").lowercase()

    /** The song's file, when it is one that can be cut here: a file the app may change (a download, or a file of your
     *  own, on the phone with All files access), of a kind this device cuts. null: a stream, or one it can't. */
    fun fileOf(t: Track): String? = runCatching {
        Tags.editableAny(t)?.takeIf { f -> extOf(t, f).let { SongCut.can(it) || (AudioTools.CUTS_ANY && it.isNotEmpty()) } }
    }.getOrNull()

    /** (blocking) How long the song is, to the hundredth where its file says ([SongCut.length]); else as the app has it. */
    fun lengthOf(t: Track): Double {
        val file = fileOf(t) ?: return t.duration
        val exact = runCatching { File(realOf(file)).takeIf { it.isFile && it.canRead() }?.let { SongCut.length(it, extOf(t, file)) } }.getOrNull()
        return exact?.takeIf { it > 0 } ?: t.duration
    }

    /** (blocking) Where the silence at the song's two ends stops and starts ([CutRules.silence]); null when the song
     *  couldn't be listened to. */
    fun silence(t: Track): Pair<Double, Double>? {
        val file = fileOf(t) ?: return null
        val pcm = runCatching { AudioTools.songPcm(file, 4000, 3 * 3600) { false } }.getOrNull() ?: return null
        return CutRules.silence(pcm.samples, pcm.rate)
    }

    /** (blocking) The song's file cut to what lies between [from] and [to] seconds. Returns (how long it is now,
     *  whether the cut waits for the song to finish playing). Throws, in words, when it couldn't be done: your file is
     *  then as it was. */
    fun cut(t: Track, from: Double, to: Double): Pair<Double, Boolean> {
        val file = fileOf(t) ?: error("this song's file can't be changed here")
        val ext = extOf(t, file)
        val download = Music.lib.items.values.any { it.file == file }
        val key = if (download || !file.startsWith("content:")) file else realOf(file)   // (your own file on the phone: by where it really is)
        val waits = Music.inUse(file) || Music.inUse(key)
        runCatching { TagMatch.touched(file) }
        val secs = SafeWrite.edit(Music.ctx, key, ext, shorter = true) { copy ->
            val made = File(copy.parentFile, "cut-" + copy.name)
            try {
                val s = if (SongCut.can(ext)) try { SongCut.cut(copy, made, ext, from, to) } catch (e: SongCut.CantCut) {
                        // (a file built in a way SongCut doesn't follow, an M4A with chapters say: the PC has ffmpeg for it)
                        if (AudioTools.CUTS_ANY && AudioTools.cutCopy(copy, made, from, to)) to - from else throw e
                    } else { if (!AudioTools.cutCopy(copy, made, from, to)) error("ffmpeg couldn't cut this file"); to - from }
                if (!made.isFile || made.length() <= 0) error("nothing was written")
                made.copyTo(copy, overwrite = true)
                s
            } finally { made.delete() }
        }
        if (!waits) FileTags.readAgain(file)
        return secs to waits
    }

    /** After a cut (on the main thread): the song's new length wherever the app keeps it, and, with its start cut off,
     *  its timed lyrics moved as much sooner so they still light up as they are sung. */
    fun applied(t: Track, secs: Double, cutStart: Double) {
        runCatching {
            if (Music.lib.items[t.id] != null) Music.lib.update(t.id) { it.copy(duration = secs) }
            Music.lists.retitle(setOf(t.id)) { it.copy(duration = secs) }
            Music.queue = Music.queue.map { if (it.id == t.id) it.copy(duration = secs) else it }
            if (Music.local.files.any { it.id == t.id }) Music.local.files = Music.local.files.map { if (it.id == t.id) it.copy(duration = secs) else it }
            Music.savedVersion++; Music.musicVersion++
        }
        if (cutStart >= 0.1) Music.bg({
            val (text, mark) = LyricsQueue.textOf(t)
            if (LyricEditRules.timed(text)) (mark + CutRules.shiftLyrics(text, cutStart)).joinToString("\n") else null
        }) { body, _ -> if (body != null) runCatching { LyricsScan.edit(t.copy(duration = secs), body) } }
    }
}
