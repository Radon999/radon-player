package org.omarchy.music

import java.io.File

/** Cut/Separate… (one song's options): the start or the end of the song's file taken off for good ([SongCut], the same on the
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

    /** No file of yours at all: it only streams. */
    fun isStream(t: Track): Boolean = !Music.lib.has(t.id) && !t.isFile

    /** Why a song you do have can't be cut here, in words. */
    fun whyNot(t: Track): String {
        val f = Music.lib.items[t.id]?.file ?: t.file ?: return CutQueueRules.KIND
        return if (Tags.editableAny(t) != null) CutQueueRules.KIND else runCatching { FileTags.whyNot(f) }.getOrDefault("").ifEmpty { CutQueueRules.KIND }
    }

    /** (blocking) How long the song is, to the hundredth where its file says ([SongCut.length]); else as the app has it. */
    fun lengthOf(t: Track): Double {
        val file = fileOf(t) ?: return t.duration
        val exact = runCatching { File(realOf(file)).takeIf { it.isFile && it.canRead() }?.let { SongCut.length(it, extOf(t, file)) } }.getOrNull()
        return exact?.takeIf { it > 0 } ?: t.duration
    }

    /** (blocking) How long the song's file really is, as its frames add up; null: no file of yours here, or a kind that
     *  can't be read that way. */
    fun exactLength(t: Track): Double? {
        val file = runCatching { Tags.editableAny(t) }.getOrNull() ?: t.file ?: return null
        return runCatching { File(realOf(file)).takeIf { it.isFile && it.canRead() }?.let { SongCut.length(it, extOf(t, file)) } }.getOrNull()?.takeIf { it > 0 }
    }

    /** Correct the length (one song's options): the file is read and, where the app shows another length, that is
     *  put right everywhere it is kept ([applied]); the phone is told to read the file again. Says what it found. */
    fun fixLength(t: Track) {
        Music.toast("Reading “${t.title}”…")
        Music.bg({ exactLength(t) }) { exact, _ ->
            if (CutLengthRules.wrong(t.duration, exact)) { applied(t, exact!!, 0.0); runCatching { (Tags.editableAny(t) ?: t.file)?.let { FileTags.readAgain(it) } } }
            Music.toast(CutLengthRules.fixText(t.title, t.duration, exact))
        }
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

    /** (blocking) Separate: one part of the song's file made a song of its own, in a new file beside it, with every tag
     *  of the first but its name; then the song's own file cut down to the other part. What lies between [firstEnds]
     *  and [secondStarts] is in neither. newIsSecond: the second part is the new song (else the first). Returns (how
     *  long the song itself is now, whether its cut waits for it to finish playing, the new file). Throws, in words,
     *  when it couldn't be done: your file is then as it was, and no new file is left. */
    fun separate(t: Track, firstEnds: Double, secondStarts: Double, newIsSecond: Boolean, name: String): Triple<Double, Boolean, String> {
        val file = fileOf(t) ?: error("this song's file can't be changed here")
        val ext = extOf(t, file)
        val real = File(realOf(file))
        val folder = real.parentFile?.takeIf { real.isFile && it.isDirectory } ?: error("the app can't tell which folder this song's file is in")
        val work = File(Music.ctx.filesDir, "separate-work").apply { mkdirs() }
        val src = File(work, "src-${System.nanoTime()}.$ext")
        val part = File(work, "part-${System.nanoTime()}.$ext")
        val named = File(work, "named-${System.nanoTime()}.$ext")
        var dest: File? = null
        try {
            (Music.ctx.openIn(file) ?: error("couldn't open the file")).use { i -> src.outputStream().use { o -> i.copyTo(o) } }
            if (!FileWhole.sound(src)) error("the file is already damaged, so it is left alone (it needs replacing)")
            val len = runCatching { SongCut.length(src, ext) }.getOrNull()?.takeIf { it > 0 } ?: t.duration
            val (a, b) = SeparateRules.bounds(firstEnds, secondStarts, len)
            val (from, to) = if (newIsSecond) b to len else 0.0 to a
            if (SongCut.can(ext)) {
                try { SongCut.cut(src, part, ext, from, to) } catch (e: SongCut.CantCut) {
                    if (!(AudioTools.CUTS_ANY && AudioTools.cutCopy(src, part, from, to))) throw e
                }
            } else if (!AudioTools.cutCopy(src, part, from, to)) error("ffmpeg couldn't cut this file")
            if (!part.isFile || part.length() <= 0 || !FileWhole.sound(part)) error("the new song couldn't be written")
            // Its name: the one tag that changes
            val ready = if (ext == "flac") {
                named.outputStream().buffered().use { Flac.retag(part, it, Tags.comments(mapOf("title" to name)), null, keepOther = true) }
                named
            } else { if (!FileTags.retitleFile(part, name)) error("this kind of file can't be given a new name here, so the two would share their plays"); part }
            if (!FileWhole.sound(ready)) error("naming the new song left it unreadable")
            val out = File(folder, SeparateRules.fileName(real.name, name, folder.list()?.toSet() ?: emptySet()))
            runCatching { ready.copyTo(out, overwrite = false) }.getOrElse {
                out.delete()
                error("the new song couldn't be saved in the song's folder" + if (platformName == "android") " (allow All files access: Settings › Tagger)" else " (${it.message?.take(60)})")
            }
            if (out.length() != ready.length()) { out.delete(); error("the new song wasn't saved whole") }
            dest = out
            // Now the song itself: down to the part that stays
            val (secs, waits) = if (newIsSecond) cut(t, 0.0, a) else cut(t, b, len)
            runCatching { FileTags.readAgain(out.path) }
            return Triple(secs, waits, out.path)
        } catch (e: Throwable) {
            dest?.delete()   // (the song couldn't be cut: no half-done pair is left)
            throw e
        } finally { src.delete(); part.delete(); named.delete() }
    }

    /** (blocking) Where the silence between two songs in one file is ([SeparateRules.gap]); null: none found, or the
     *  song couldn't be listened to. */
    fun gap(t: Track): Pair<Double, Double>? {
        val file = fileOf(t) ?: return null
        val pcm = runCatching { AudioTools.songPcm(file, 4000, 3 * 3600) { false } }.getOrNull() ?: return null
        return SeparateRules.gap(pcm.samples, pcm.rate)
    }

    /** A song's length as it is to be shown: the one it was cut to here while the device still gives its old one ([CutLengthRules]). */
    fun shownLength(id: String, stored: Double): Double {
        val m = cutLengths ?: runCatching { CutLengthRules.parse(Prefs.text(CutLengthRules.PREF)) }.getOrDefault(emptyMap()).also { cutLengths = it }
        return if (m.isEmpty()) stored else CutLengthRules.shown(stored, m[id])
    }
    @Volatile private var cutLengths: Map<String, Double>? = null

    /** After a cut (on the main thread): the song's new length wherever the app keeps it, and, with its start cut off,
     *  its timed lyrics moved as much sooner so they still light up as they are sung. */
    fun applied(t: Track, secs: Double, cutStart: Double) {
        runCatching { Prefs.setText(CutLengthRules.PREF, CutLengthRules.write(CutLengthRules.added(CutLengthRules.parse(Prefs.text(CutLengthRules.PREF)), t.id, secs))); cutLengths = null }
        runCatching { Music.plays.retime(t.id, secs) }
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
