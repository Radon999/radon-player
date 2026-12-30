package org.omarchy.music

import kotlinx.coroutines.launch

import java.io.File

// The PC's side of what the shared code asks of the platform (the phone has its own, the same names).

/** Where the app keeps its files on the PC: ~/.local/share/radon-player (and a cache beside it). */
class Ctx(val filesDir: File, val cacheDir: File) {
    companion object {
        val pc: Ctx by lazy {
            val home = File(System.getProperty("user.home"))
            // RADON_DATA: a folder of its own (a test build beside the installed app, which keeps its own untouched)
            val base = System.getenv("RADON_DATA")?.takeIf { it.isNotBlank() }?.let { File(it) } ?: System.getenv("APPDATA")?.let { File(it, "Radon Player") } ?: File(home, ".local/share/radon-player")
            Ctx(base.apply { mkdirs() }, File(base, "cache").apply { mkdirs() })
        }
    }
}

/** A file:// address as a path: a proper one (file:///C:/Music/x.flac), or one put together by hand ("file://" and a
 *  Windows path, backslashes and all, which isn't a valid address); anything else as it is. */
private fun pathOf(uri: String): String {
    if (!uri.startsWith("file:")) return uri
    runCatching { return File(java.net.URI(uri)).path }
    return uri.removePrefix("file://").let { if (Regex("""^/[A-Za-z]:[/\\]""").containsMatchIn(it)) it.substring(1) else it }
}

/** One name for a song file however it is addressed (a path, a file:// address; on Windows either slash and any case),
 *  to tell two addresses of the same file. On Windows "file://" + C:\…\x.mp3 was taken as it was and never matched the
 *  path (the playing song's file could be written to: SafeWriteInUseTest). */
fun fileKey(uri: String): String = runCatching {
    val p = File(pathOf(uri)).path
    if (File.separatorChar == '\\') p.replace('/', '\\').lowercase() else p
}.getOrDefault(uri)

fun Ctx.openIn(uri: String): java.io.InputStream? = File(pathOf(uri)).takeIf { it.isFile }?.inputStream()

fun Ctx.uriExists(uri: String): Boolean = File(pathOf(uri)).exists()
/** Whether an address is surely gone (its file isn't there). */
fun Ctx.uriMissing(uri: String): Boolean = !File(pathOf(uri)).exists()

/** (blocking) A file of yours into the Recycle Bin (deleted where there is none). False: it's still there. */
fun removeOwnFile(ctx: Ctx, uri: String): Boolean {
    val f = File(pathOf(uri))
    runCatching {
        if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.MOVE_TO_TRASH))
            java.awt.Desktop.getDesktop().moveToTrash(f)
        else f.delete()
    }
    return !f.exists()
}

fun Ctx.deleteUri(uri: String) { File(pathOf(uri)).delete() }

/** (8.4.27) The PC is never on mobile data (mood scans of streamed songs go ahead). */
@Suppress("UnusedReceiverParameter") fun Ctx.onMeteredNetwork(): Boolean = false

fun logWarn(what: String, e: Throwable? = null) { System.err.println("radon-player: $what${e?.let { ": $it" } ?: ""}") }

/** What the build put in (desktop/build.gradle.kts): the version and Tidal's app keys. */
private val buildInfo: java.util.Properties by lazy {
    java.util.Properties().apply { runCatching { Keys::class.java.getResourceAsStream("/radon-build.properties")?.use { load(it) } } }
}

/** The keys for Tidal: the ones the build put in (as the phone's), or RADON_TIDAL_ID / RADON_TIDAL_SECRET. */
object Keys {
    val tidalId: String get() = System.getenv("RADON_TIDAL_ID")?.takeIf { it.isNotBlank() } ?: buildInfo.getProperty("client_id", "")
    val tidalSecret: String get() = System.getenv("RADON_TIDAL_SECRET")?.takeIf { it.isNotBlank() } ?: buildInfo.getProperty("client_secret", "")
}

val appVersion: String get() = System.getProperty("radon.version") ?: buildInfo.getProperty("version")?.takeIf { it.isNotBlank() } ?: "next"

fun appCtx(c: Ctx): Ctx = c

const val platformName = "pc"
val deviceName: String get() = runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrDefault("PC")
fun sdkAtLeast(n: Int) = true

/** How much room is left on the disk downloads go to, and how big it is, in bytes. folder: the download folder (one
 *  that isn't a full path is in your home folder). (-1, 0): not known. */
fun diskSpace(folder: String): Pair<Long, Long> = runCatching {
    var f: File? = File(folder).takeIf { it.isAbsolute } ?: File(System.getProperty("user.home"))
    while (f != null && !f.exists()) f = f.parentFile
    (f ?: File(System.getProperty("user.home"))).let { it.usableSpace to it.totalSpace }
}.getOrDefault(-1L to 0L)

fun Ctx.openOut(uri: String, mode: String = "wt"): java.io.OutputStream? =
    File(pathOf(uri)).apply { parentFile?.mkdirs() }.outputStream()

fun Ctx.displayName(uri: String): String? = File(pathOf(uri)).name

fun Ctx.mimeOf(uri: String): String? = when (File(pathOf(uri)).extension.lowercase()) {
    "flac" -> "audio/flac"; "mp3" -> "audio/mpeg"; "m4a", "aac", "alac" -> "audio/mp4"; "ogg", "opus" -> "audio/ogg"
    "wav" -> "audio/wav"; "aiff", "aif" -> "audio/aiff"; else -> null
}

fun Ctx.typeAndSize(uri: String): Pair<String, Long>? = File(pathOf(uri)).takeIf { it.isFile }?.let { (mimeOf(uri) ?: "") to it.length() }

/** A file's folder, for the paths a playlist names relative to it. */
fun Ctx.folderOf(uri: String): String = File(pathOf(uri)).parent ?: ""

/** Where downloads go on the PC: your Music folder (RADON_MUSIC's first folder if set). */
val musicRoot: File get() = System.getenv("RADON_MUSIC")?.split(';')?.firstOrNull { it.isNotBlank() }?.let(::File)
    ?: File(System.getProperty("user.home"), "Music")

/** A new song file under your Music folder (where: "Music/Radon Player/…"), written by write; its path. */
fun Ctx.newMusicFile(name: String, where: String, write: (java.io.OutputStream) -> Unit): String {
    // A folder of yours anywhere (C:\\Songs, a music folder you added), else one under your Music folder
    val dir = (File(where).takeIf { it.isAbsolute } ?: File(musicRoot, where.removePrefix("Music/"))).apply { mkdirs() }
    val f = File(dir, name)
    val tmp = File(dir, "$name.part")
    try {
        tmp.outputStream().buffered().use(write)
        if (!tmp.renameTo(f)) { tmp.copyTo(f, overwrite = true); tmp.delete() }
    } catch (e: Exception) {
        tmp.delete(); throw e
    }
    return f.path
}

fun notificationsOn(ctx: Ctx) = true
fun canWriteOwnFiles(ctx: Ctx) = true
fun prefsFile(ctx: Ctx, name: String) = File(ctx.filesDir, "$name.json")
/** Close application (the ☰ menu): everything saved, then the app gone, its tray icon too. */
fun quitApp() { runCatching { Music.saveStateNow() }; Instance.window.quit() }

/** Close the app for good (after a backup is restored: it starts again from the restored files). */
fun closeApp(activity: Any?) {
    Thread({ Thread.sleep(800); kotlin.system.exitProcess(0) }, "close").apply { isDaemon = false }.start()
}

/** Outputs coming and going: the PC looks again every few seconds (Windows has no simple event for it here). */
fun watchOutputs(ctx: Ctx, changed: () -> Unit) {
    // The PC says nothing when the default output changes: look every few seconds (as the Python app does)
    Thread({
        var was = Outputs.system(ctx).key
        // Ignore Bluetooth devices looks first, so the EQ that follows sees where the music really plays
        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { runCatching { BtRoute.check() } }
        while (true) {
            // (every 3 seconds while music plays; every 12 while it doesn't, 6.2.3: each look starts a Windows or Linux
            // tool, and with nothing playing there is no sound to follow to a new output in a hurry)
            Thread.sleep(if (runCatching { Music.paused }.getOrDefault(true)) 12_000 else 3000)
            val k = runCatching { Outputs.refresh().key }.getOrDefault(was)
            if (k != was) { was = k; Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { runCatching { BtRoute.check() }; changed() } }
        }
    }, "outputs").apply { isDaemon = true }.start()
}
fun headphonesName(ctx: Ctx): String = Outputs.now(ctx).takeIf { it.kind != "speaker" }?.label?.substringBefore(" (") ?: ""

fun xmlParser(): org.xmlpull.v1.XmlPullParser = org.kxml2.io.KXmlParser()   // directly: the factory looks for it by a service file a packaged app may not find

fun toJpeg(b: ByteArray): ByteArray? {
    val img = runCatching { javax.imageio.ImageIO.read(b.inputStream()) }.getOrNull() ?: return null
    val rgb = java.awt.image.BufferedImage(img.width, img.height, java.awt.image.BufferedImage.TYPE_INT_RGB)
    rgb.createGraphics().apply { drawImage(img, 0, 0, null); dispose() }
    return java.io.ByteArrayOutputStream().also { javax.imageio.ImageIO.write(rgb, "jpg", it) }.toByteArray()
}

/** Picture bytes as a JPEG of px across at most, with nothing in it but the picture; null if they aren't one. */
fun smallJpeg(b: ByteArray, px: Int): ByteArray? {
    fun small(from: ByteArray) = org.jetbrains.skia.Image.makeFromEncoded(from).use { img ->
        val k = minOf(1f, px.toFloat() / maxOf(img.width, img.height))
        val w = (img.width * k).toInt().coerceAtLeast(1); val h = (img.height * k).toInt().coerceAtLeast(1)
        org.jetbrains.skia.Surface.makeRasterN32Premul(w, h).use { s ->
            s.canvas.drawImageRect(img, org.jetbrains.skia.Rect.makeWH(img.width.toFloat(), img.height.toFloat()),
                org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()), org.jetbrains.skia.SamplingMode.MITCHELL, null, true)
            s.makeImageSnapshot().use { it.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 88)?.bytes }
        }
    }
    return runCatching { small(b) }.getOrNull() ?: toJpeg(b)?.let { runCatching { small(it) }.getOrNull() }   // (some JPEGs only Java reads)
}

/** The folder a song of yours is in, as files: for the cover beside it. */
fun songFolder(uri: String): File? = (if (!uri.startsWith("file:")) File(uri)
    else runCatching { File(java.net.URI(uri)) }.getOrNull() ?: File(uri.removePrefix("file://").removePrefix("file:"))).parentFile

fun embeddedPicture(ctx: Ctx, uri: String): ByteArray? = runCatching {
    File(pathOf(uri)).let { if (MoreTags.has(it)) return MoreTags.picture(it) }   // (Opus, AAC: the tag library can't read them)
    org.jaudiotagger.audio.AudioFileIO.read(File(pathOf(uri))).tag?.firstArtwork?.binaryData?.takeIf { it.isNotEmpty() }
}.getOrNull() ?: runCatching {   // our own reader: WAV and AIFF ID3 chunks, M4A covr atoms, raw AAC (.aac) ID3 tags, FLAC pictures
    File(pathOf(uri)).takeIf { it.extension.lowercase() in setOf("wav", "aac", "m4a", "mp4", "aiff", "aif", "mp3", "flac") }?.inputStream()?.buffered()?.use { EmbeddedArt.picture(it) }
}.getOrNull()

/** The PC is the one desktops are found from: nothing to look for here. */
fun discoverDesktops(ctx: Ctx, found: (String, String) -> Unit) {}

/** A picture that needs a login header: fetched as bytes on the PC. */
fun imageWithAuth(ctx: Ctx, url: String, auth: String): Any = AuthImage(url, auth)

/** A picture that needs a header to fetch (the phone-as-remote's covers). */
data class AuthImage(val url: String, val auth: String)

/** The switches' storage on the PC: a small JSON file. */
class PrefsStore(ctx: Ctx, name: String) {
    private val file = File(ctx.filesDir, "$name.json")
    private val values = java.util.concurrent.ConcurrentHashMap<String, Any>()

    fun load(): Map<String, Any> = synchronized(LOCK) {
        for (s in WAITING.toList()) if (s.file == file) s.flush()
        val o = runCatching { JSON.parseToJsonElement(file.readText()) as kotlinx.serialization.json.JsonObject }.getOrNull() ?: return@synchronized emptyMap()
        for ((k, v) in o) {
            val p = v as? kotlinx.serialization.json.JsonPrimitive ?: continue
            values[k] = when {
                p.isString -> p.content
                p.content == "true" || p.content == "false" -> p.content == "true"
                else -> p.content.toFloatOrNull() ?: continue
            }
        }
        values.toMap()
    }

    /** One at a time: two threads saving a switch at the same moment wrote the same temporary file, and one of them
     *  failed (or the file was left half written). The file always has the newest of every value. */
    fun put(key: String, v: Any) { values[key] = v; soon() }
    // (9.2.2) Written a moment later on a thread of its own, once for all that changed meanwhile: a slider being dragged wrote the
    // whole file at each step, on the thread that draws the window. As the app closes, what waits is written first.
    private fun soon() { if (WAITING.add(this)) WRITER.schedule({ flush() }, 120, java.util.concurrent.TimeUnit.MILLISECONDS) }
    private fun flush() = synchronized(LOCK) { if (WAITING.remove(this)) runCatching { write() }; Unit }
    private companion object {
        val LOCK = Any()
        val WAITING: MutableSet<PrefsStore> = java.util.concurrent.ConcurrentHashMap.newKeySet()
        val WRITER = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "switches").apply { isDaemon = true } }
        init { runCatching { Runtime.getRuntime().addShutdownHook(Thread { WAITING.toList().forEach { it.flush() } }) } }
    }
    /** Whether it was written. */
    fun putNow(key: String, v: Any): Boolean = runCatching { synchronized(LOCK) { values[key] = v; write() } }.isSuccess
    fun remove(key: String) { synchronized(LOCK) { if (values.remove(key) != null) write() } }
    private fun write() {
        val o = kotlinx.serialization.json.JsonObject(values.mapValues { (_, x) ->
            when (x) { is Boolean -> kotlinx.serialization.json.JsonPrimitive(x); is Number -> kotlinx.serialization.json.JsonPrimitive(x)
                else -> kotlinx.serialization.json.JsonPrimitive(x.toString()) }
        })
        writeAtomic(file, o.toString())
    }
}

/** MP3 320 kbps downloads: the PC makes them from Tidal's FLAC with ffmpeg (tags and cover carried over). */
const val CAN_MP3 = true
fun flacToMp3(flac: File, mp3: File): Boolean = runCatching {
    val p = ProcessBuilder(Bins.ffmpeg, "-v", "error", "-nostdin", "-y", "-i", flac.path, "-map", "0:a", "-map", "0:v?",
        "-c:a", "libmp3lame", "-b:a", "320k", "-c:v", "copy", "-disposition:v", "attached_pic", "-id3v2_version", "3",
        "-map_metadata", "0", mp3.path).redirectErrorStream(true).start()
    p.inputStream.readBytes()
    p.waitFor(10, java.util.concurrent.TimeUnit.MINUTES) && p.exitValue() == 0 && mp3.length() > 0
}.getOrDefault(false)
