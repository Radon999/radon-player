package org.omarchy.music

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Back up and restore (Settings): what's yours that can't be got back from elsewhere, in one zip. Not your songs,
 *  nor logins (those you have, and sign in again). A backup of the phone's restores on the PC and the other way:
 *  then this device's folders, audio output and own switches stay as they are, and songs that were files on the
 *  other device play from the same song of yours here (else the service's). */
object Backup {
    private val FILES: List<String> = listOf("state.json", "queue-history.json", "dj-history.json", "playlists.json", "playlist-folders.json", "favorites.json", "plays.json", "skips.json", "taste.json",
        "song-speeds.json", "song-volume.json", "song-volume-outputs.json", "song-eq.json", "spotify-history.json", "apple-history.json", "deezer-history.json", "youtube-history.json", "tidal-history.json", "new-releases.json",
        // (left out until 5.3: after a reinstall and a restore, Wrapped's listening diary, your mood lists and the Repeats were empty)
        "listen-log.jsonl", "mood-lists.json", "repeats.json",
        // (5.3.34) what you hid from the stats, the rest of the Apple import (each play's time, how plays ended), the songs
        // you told the damage check and Other device's songs to leave out, and where Smart shuffle's rounds are
        "stat-hides.json", "apple-plays-exact.json", "apple-skips.json", "damaged-left-out.json", "other-library-left-out.json", "rested-shuffle.json",
        // tag changes still waiting for your other device (TagSync), and the ones taken from it already
        "tag-changes.json", "tag-changes-applied.json",
        // (8.4.25) Synced downloads: what the last Sync or Compare songs brought over
        "sync-downloads-last.json",
        // (8.4.27) the moods of the streamed songs in your library (Add to My Library itself is a switch: in switches.json)
        StreamLibraryRules.MOODS_FILE,
        // (8.4.31) songs whose words the AI read again, waiting for you to choose their moods (paid for)
        WordsReviewRules.FILE,
        // (9.1.9) what Last.fm said of the artists (their tags, the artists like them), so the DJ has it offline at once
        LastFmKept.FILE, "similar-artists.json")
    /** Everything that goes across in a Sync is in a backup too (the owner's rule): checked by BackupHoldsTest. */
    internal val HELD: List<String> get() = FILES + "switches.json" + MOODS
    // The device's own half of a sync: put back only onto the kind of device it was made on
    private val SAME_DEVICE = setOf("tag-changes.json", "tag-changes-applied.json")
    /** The pictures you gave your playlists: each file of this folder, under its name. */
    private const val COVERS = "playlist-covers"
    private const val LYRICS = "lyrics-kept"       // lyrics kept in the app: the ones you typed in or timed for a song with no file to hold them
    private const val PICKED = "my-pictures"       // the artists' pictures and covers you picked (Pictures.picked): .json, and its files under it
    /** Kept to the kind of device they were made on: the volumes and EQs you gave songs fit the headphones you use with
     *  it, so a phone's go only to a phone and a PC's only to a PC. */
    private val OWN_DEVICE = setOf("song-volume.json", "song-volume-outputs.json", "song-eq.json")
    private const val PREFS = "radon-2"   // 2.0's switches (Prefs)
    private const val MOODS = "moods-backup.json"   // songs' moods (Moods.backup)

    /** (blocking) Into the zip at uri. How many files went in. */
    fun make(ctx: Ctx, uri: String): Int = write(ctx, ctx.openOut(uri, "w")!!)

    // ---- Back up by itself (BackupScheduleRules) ----
    const val AUTO = "backup_auto"          // "off", "daily" or "weekly"
    private const val AUTO_AT = "backup_auto_at"
    fun autoEvery(): String = Prefs.text(AUTO, "off").ifEmpty { "off" }
    fun setAuto(every: String) { Prefs.setText(AUTO, every) }
    val autoAt: Long get() = Prefs.text(AUTO_AT).toLongOrNull() ?: 0L
    private fun autoDir(ctx: Ctx) = File(ctx.filesDir, "auto-backups")
    /** The newest backup the app made by itself, or null. */
    fun newestAuto(ctx: Ctx): File? = autoDir(ctx).listFiles()?.filter { it.name.endsWith(".zip") }?.maxByOrNull { it.name }
    @Volatile private var autoBusy = false
    /** Called every so often while the app is open: a backup made when one is due, the old ones beyond the newest five deleted. */
    fun tick() {
        val now = System.currentTimeMillis() / 1000
        if (autoBusy || !BackupScheduleRules.due(autoEvery(), autoAt, now)) return
        autoBusy = true
        val ctx = Music.ctx
        Music.bg({
            val dir = autoDir(ctx).apply { mkdirs() }
            val f = File(dir, BackupScheduleRules.name(java.time.LocalDate.now().toString()))
            val tmp = File(dir, f.name + ".part")
            write(ctx, tmp.outputStream())
            if (f.exists()) f.delete()
            if (!tmp.renameTo(f)) error("couldn't keep it")
            BackupScheduleRules.old(dir.list()?.toList().orEmpty()).forEach { File(dir, it).delete() }
        }) { _, err ->
            autoBusy = false
            Prefs.setText(AUTO_AT, now.toString())   // (a failure is noted and tried again at the next one due, not every half minute)
            if (err != null) runCatching { Crashes.caught(err, "Back up by itself") }
        }
    }
    /** (blocking) The newest backup made by itself, copied to where you chose. */
    fun saveNewest(ctx: Ctx, uri: String) { val f = newestAuto(ctx) ?: error("there is none yet"); ctx.openOut(uri, "w")!!.use { os -> f.inputStream().use { it.copyTo(os) } } }

    private fun write(ctx: Ctx, out: java.io.OutputStream): Int {
        Music.saveStateNow()
        var n = 0
        out.use { os ->
            ZipOutputStream(os).use { z ->
                z.putNextEntry(ZipEntry("radon-backup.json"))
                // song_settings_from: where the songs' volumes and Custom EQs in here were made (they restore only there)
                z.write("""{"app":"radon-player","platform":"$platformName","song_settings_from":"$platformName","made":${System.currentTimeMillis() / 1000}}""".toByteArray())
                z.closeEntry()
                runCatching { Music.plays.flush() }   // (9.0: the plays are written on a thread of their own)
                for (name in FILES) {
                    val f = File(ctx.filesDir, name)
                    if (!f.isFile) continue
                    z.putNextEntry(ZipEntry(name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry(); n++
                }
                File(ctx.filesDir, COVERS).listFiles()?.filter { it.isFile }?.forEach { f ->
                    runCatching { z.putNextEntry(ZipEntry("$COVERS/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
                }
                File(ctx.filesDir, LYRICS).listFiles()?.filter { it.isFile && it.name.endsWith(".json") }?.forEach { f ->
                    runCatching { z.putNextEntry(ZipEntry("$LYRICS/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
                }
                runCatching { Pictures.picked() }.getOrNull()?.let { (text, files) ->
                    z.putNextEntry(ZipEntry("$PICKED.json")); z.write(text.toByteArray()); z.closeEntry()
                    files.forEach { (name, f) -> runCatching { z.putNextEntry(ZipEntry("$PICKED/$name")); f.inputStream().use { it.copyTo(z) }; z.closeEntry() } }
                }
                z.putNextEntry(ZipEntry("switches.json")); z.write(BackupMerge.switchesToSave(Prefs.all()).toByteArray()); z.closeEntry()
                // Moods: by song (title, artist, length), not by file, so they come back on any device without a scan
                runCatching { Moods.backup() }.getOrNull()?.let { z.putNextEntry(ZipEntry(MOODS)); z.write(it.toByteArray()); z.closeEntry() }
            }
        }
        return n
    }

    /** (blocking) Put a backup back: each file in its place, the one there kept as .before-restore. The names restored. */
    fun restore(ctx: Ctx, uri: String): List<String> {
        val got = HashMap<String, ByteArray>()
        ctx.openIn(uri)!!.use { ins ->
            ZipInputStream(ins).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    if (e.name == "radon-backup.json" || e.name in FILES || e.name == "switches.xml" || e.name == "switches.json" || e.name == MOODS) got[e.name] = z.readBytes()
                    // a playlist's picture: a plain file name, nothing that leads out of its folder
                    else if (e.name.startsWith("$COVERS/") && BackupMerge.plainName(e.name.removePrefix("$COVERS/"))) got[e.name] = z.readBytes()
                    else if (e.name == "$PICKED.json") got[e.name] = z.readBytes()
                    else if (listOf(LYRICS, PICKED).any { d -> e.name.startsWith("$d/") && BackupMerge.plainName(e.name.removePrefix("$d/")) }) got[e.name] = z.readBytes()
                }
            }
        }
        val info = got["radon-backup.json"]?.decodeToString() ?: throw IllegalArgumentException("that isn't a Radon Player backup")
        val cross = "\"$platformName\"" !in info   // made on the other device (the phone, or the PC)
        // The songs' volumes and Custom EQs come back only onto the kind of device they were made on
        val songsFrom = Regex("\"song_settings_from\":\"(\\w+)\"").find(info)?.groupValues?.get(1)
            ?: Regex("\"platform\":\"(\\w+)\"").find(info)?.groupValues?.get(1)
        val songsHere = songsFrom == platformName
        val done = ArrayList<String>()
        runCatching { Music.plays.flush() }
        for (name in FILES) {
            if (name in OWN_DEVICE && !songsHere) continue   // songs' volumes and EQs are the phone's or the PC's own
            if (name in SAME_DEVICE && cross) continue
            var data = got[name]?.decodeToString() ?: continue
            val f = File(ctx.filesDir, name)
            if (cross && name == "state.json") data = BackupMerge.mergeState(data, readText(f))
            // The listening diary: the backup's stretches beside the ones here, each once (not in their place)
            if (name == "listen-log.jsonl" && f.isFile) data = runCatching { SyncMerge.mergeDiary(readText(f).orEmpty(), data) }.getOrDefault(data)
            if (f.exists()) f.copyTo(File(ctx.filesDir, "$name.before-restore"), overwrite = true)
            writeAtomic(f, data)
            done += name
        }
        val switches = got["switches.json"]
        if (switches != null) {
            // Your own looks, layouts and visualizers made here stay, beside the backup's
            val made = org.omarchy.music.ui.MadeSync.snapshot()
            Prefs.restore(BackupMerge.switchesToRestore(switches.decodeToString(), cross))
            org.omarchy.music.ui.MadeSync.afterRestore(made)
        }
        else if (!cross) got["switches.xml"]?.let { prefsFile(ctx, PREFS).apply { parentFile?.mkdirs() }.writeBytes(it) }   // an older backup
        got.filterKeys { it.startsWith("$COVERS/") }.forEach { (name, bytes) ->
            runCatching { File(ctx.filesDir, COVERS).apply { mkdirs() }.let { File(it, name.removePrefix("$COVERS/")).writeBytes(bytes) } }
        }
        // Lyrics kept in the app: the backup's put beside the ones here (one for the same song replaces it)
        got.filterKeys { it.startsWith("$LYRICS/") && it.endsWith(".json") }.forEach { (name, bytes) ->
            runCatching { File(ctx.filesDir, LYRICS).apply { mkdirs() }.let { File(it, name.removePrefix("$LYRICS/")).writeBytes(bytes) } }
        }
        got["$PICKED.json"]?.let { text ->
            runCatching { Pictures.takePicked(ctx, text.decodeToString(), got.filterKeys { it.startsWith("$PICKED/") }.mapKeys { it.key.removePrefix("$PICKED/") }) }
                .onSuccess { if (it > 0) done += "$PICKED.json" }
        }
        // The next sync is as a first one. What this device and the other last agreed on is from after this backup: gone by
        // that, everything both gained since looked deleted here, and was taken off the other device as well.
        runCatching { ctx.filesDir.listFiles { f -> f.name.startsWith("sync-base-") }?.forEach { it.delete() } }
        Prefs.set("sync_fresh", true)
        if (cross) Prefs.set("adopt_files", true)   // the other device's song files: this one's copies found once it has read its folders
        // Moods: given to the matching songs here once the app has read your music again (see Moods.auto)
        got[MOODS]?.let { Moods.restoreLater(it.decodeToString()); done += MOODS }
        return done
    }

    /** After a restore: the app closes (its music service too), to start afresh with the backup when you open it. */
    fun close(activity: Any?) {
        closeApp(activity)
        Runtime.getRuntime().exit(0)
    }
}
