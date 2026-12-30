package org.omarchy.music.ui

import androidx.compose.foundation.Image
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.omarchy.music.AuthImage
import org.omarchy.music.Music
import java.io.File

// The PC's side of what the shared screens ask of the platform (the phone has its own, the same names).

/** A picture to load small: drawn big, it's soft (a cheap blur). */
data class Sized(val model: Any, val px: Int)

private object Images {
    // The pictures kept ready, the least recently shown dropped first. Counted by what they weigh, not only by how
    // many (6.2.3): 300 big covers could be several hundred MB; now at most MAX_BYTES of them, and never over 300.
    private val cache = LinkedHashMap<Pair<Any, Int>, ImageBitmap>(64, 0.75f, true)
    private var held = 0L
    private const val MAX_BYTES = 128L * 1024 * 1024
    private fun weight(i: ImageBitmap) = i.width.toLong() * i.height * 4
    private fun keep(key: Pair<Any, Int>, img: ImageBitmap) {
        cache.put(key, img)?.let { held -= weight(it) }
        held += weight(img)
        val it = cache.entries.iterator()
        while ((held > MAX_BYTES || cache.size > 300) && cache.size > 1 && it.hasNext()) { val e = it.next(); if (e.key == key) continue; held -= weight(e.value); it.remove() }
    }
    // (a picture that couldn't be read isn't asked for again and again; forgotten now and then, so one that failed
    // while offline gets another go without restarting the app)
    private val failed = HashSet<Pair<Any, Int>>()

    /** A song's own cover is kept by its file's edition too (9.2.2, CoverStamp): one changed in the file is read again. */
    private fun named(model: Any): Any = if (model is FileArt) model to org.omarchy.music.CoverStamp.of(model.uri) else model
    fun cached(model: Any, px: Int): ImageBitmap? { val m = named(model); return synchronized(cache) { cache[m to px] } }
    fun anyCached(model: Any): ImageBitmap? { val m = named(model); return synchronized(cache) { SIZES.firstNotNullOfOrNull { cache[m to it] } } }
    private val SIZES = listOf(192, 400, 600)

    suspend fun load(model: Any?, px: Int): ImageBitmap? {
        model ?: return null
        if (model is Sized) return load(model.model, model.px)
        val m = named(model); val key = m to px
        synchronized(cache) { cache[key]?.let { return it }; if (key in failed) return null }
        // (a song's own cover, a bigger one of it here already: made from that, not read out of the file again)
        val bigger = if (model !is FileArt || px <= 0) null else synchronized(cache) { SIZES.firstNotNullOfOrNull { s -> if (s > px) cache[m to s] else null } }
        val img = withContext(Dispatchers.IO) { runCatching { bigger?.let { shrunk(it, px) } ?: picture(model, px) }.getOrNull() }
        synchronized(cache) { if (img != null) keep(key, img) else { if (failed.size > 2000) failed.clear(); failed += key } }
        return img
    }

    /** A picture decoded. A song's own cover (FileArt): the file's picture, its folder's cover.jpg, then the fallback,
     *  the first that decodes (a cover a tagger re-saved in a form that can't be read moves on to the next, not to nothing). */
    private fun picture(model: Any, px: Int): ImageBitmap? {
        if (model !is FileArt) return bytes(model)?.let { decodeAny(it, px) }
        val tries = sequenceOf<() -> ByteArray?>(
            { org.omarchy.music.embeddedPicture(Music.ctx, model.uri) },
            { org.omarchy.music.FolderCover.bytes(model.uri) },
        )
        return tries.firstNotNullOfOrNull { get -> runCatching { get()?.takeIf { it.isNotEmpty() }?.let { decodeAny(it, px) } }.getOrNull() }
            ?: model.fallback.takeIf { it.isNotEmpty() }?.let { f -> runCatching { bytes(f)?.let { decodeAny(it, px) } }.getOrNull() }
    }

    /** Skia's decoder, else Java's (it reads some JPEGs Skia won't), re-saved as a plain JPEG. */
    private fun decodeAny(b: ByteArray, px: Int): ImageBitmap? =
        runCatching { decode(b, px) }.getOrNull() ?: org.omarchy.music.toJpeg(b)?.let { runCatching { decode(it, px) }.getOrNull() }

    /** A song's address as a file: a path, or a file: address (Windows' too, backslashes and all). */
    private fun fileOf(uri: String): File = if (!uri.startsWith("file:")) File(uri)
        else runCatching { File(java.net.URI(uri)) }.getOrNull() ?: File(uri.removePrefix("file://").removePrefix("file:"))

    private fun bytes(model: Any): ByteArray? = when (model) {
        is File -> model.takeIf { it.isFile }?.readBytes()
        is AuthImage -> fetch(model.url, model.auth)
        is String -> when {
            // From the web: kept on disk the first time (CoverCache), shown from there after, never downloaded again.
            model.startsWith("http://") || model.startsWith("https://") -> org.omarchy.music.CoverCache.bytes(model) { fetch(it, null) }
            else -> fileOf(model).takeIf { it.isFile }?.readBytes()
        }
        else -> null
    }

    private fun fetch(url: String, auth: String?): ByteArray? {
        val c = java.net.URI(url).toURL().openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 15000
        c.setRequestProperty("User-Agent", "RadonPlayer")
        auth?.let { c.setRequestProperty("Authorization", it) }
        return try { if (c.responseCode in 200..299) c.inputStream.use { it.readBytes() } else null } finally { c.disconnect() }
    }

    /** Decoded, and made about px across when it's much bigger (Skia reads JPEG, PNG and WebP). */
    private fun decode(b: ByteArray, px: Int): ImageBitmap? {
        // (what was read and the drawing board are handed back at once, 6.2.3: left for Java to notice, a big cover's
        // full-size pixels stayed in memory long after its small copy was made)
        org.jetbrains.skia.Image.makeFromEncoded(b).use { img ->
            val side = maxOf(img.width, img.height)
            if (px <= 0 || side <= px * 1.2) return img.toComposeImageBitmap()
            return made(img, px)
        }
    }

    /** A kept picture made smaller. */
    private fun shrunk(b: ImageBitmap, px: Int): ImageBitmap =
        org.jetbrains.skia.Image.makeFromBitmap(b.asSkiaBitmap()).use { made(it, px) }

    private fun made(img: org.jetbrains.skia.Image, px: Int): ImageBitmap {
        val k = px.toFloat() / maxOf(img.width, img.height)
        val w = (img.width * k).toInt().coerceAtLeast(1); val h = (img.height * k).toInt().coerceAtLeast(1)
        org.jetbrains.skia.Surface.makeRasterN32Premul(w, h).use { surface ->
            surface.canvas.drawImageRect(img, org.jetbrains.skia.Rect.makeWH(img.width.toFloat(), img.height.toFloat()),
                org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()), org.jetbrains.skia.SamplingMode.MITCHELL, null, true)   // smooth, not jagged
            return surface.makeImageSnapshot().use { it.toComposeImageBitmap() }
        }
    }
}

/** A picture: a file, a web address, or a song's own cover (FileArt). */
@Composable
fun AsyncImage(model: Any?, contentDescription: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit,
               alpha: Float = 1f) {
    // As big as it is drawn: a list's small cover was read at 600 across like Now playing's, a dozen times the memory
    // and a slower scroll. Its size on the screen is known after the first layout (none of its own: 600, as before).
    var side by remember { mutableStateOf(-1) }
    val px = (model as? Sized)?.px ?: when { side < 0 -> 0; side == 0 -> 600; side <= 128 -> 192; side <= 300 -> 400; else -> 600 }
    val inner = (model as? Sized)?.model ?: model
    // (before its size is known: whichever size of it is already here, so a row scrolled back never blinks)
    var img by remember(inner) { mutableStateOf(inner?.let { m -> if (px > 0) Images.cached(m, px) else Images.anyCached(m) }) }
    LaunchedEffect(inner, px) { if (px > 0) Images.load(inner, px)?.let { img = it } }
    val i = img
    @Suppress("NAME_SHADOWING") val modifier = modifier.onSizeChanged { s -> val m = maxOf(s.width, s.height); if (side != m) side = m }
    // High filtering, as the phone's pictures: a small cover drawn big (Now playing's blurred backdrop) is smooth, not blocky
    if (i != null) Image(i, contentDescription, modifier, contentScale = contentScale, alpha = alpha,
        filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
    else Box(modifier)
}

/** How big the playing song's cover is read. */
const val NOW_COVER_PX = 600

suspend fun loadImage(model: Any?, px: Int): ImageBitmap? = Images.load(model, px)

/** (the phone hands a big cover to the screen's memory ahead of time; the PC's window takes one in within a frame) */
fun readyToShow(img: ImageBitmap): ImageBitmap = img

fun pixelsOf(img: ImageBitmap): Triple<IntArray, Int, Int> {
    val px = IntArray(img.width * img.height)
    img.readPixels(px)
    return Triple(px, img.width, img.height)
}

/** Picking a file (the PC's file dialog): its path, or null. */
class FilePick(val launch: (Array<String>) -> Unit)
@Composable
fun rememberOpenFile(onResult: (String?) -> Unit): FilePick = remember {
    FilePick { mimes -> Dialogs.open(mimes) { onResult(it) } }
}

class FileSave(val launch: (String) -> Unit)
@Composable
fun rememberSaveFile(mime: String, onResult: (String?) -> Unit): FileSave = remember {
    FileSave { name -> Dialogs.save(name) { onResult(it) } }
}

private object Dialogs {
    private fun ext(mimes: Array<String>): List<String> = mimes.flatMap {
        when {
            it.contains("json") -> listOf("json"); it.contains("zip") -> listOf("zip")
            it.contains("mpegurl") || it.contains("m3u") -> listOf("m3u", "m3u8")
            it.startsWith("text/csv") -> listOf("csv"); it.startsWith("image") -> listOf("jpg", "jpeg", "png", "webp")
            it.startsWith("audio") -> listOf("flac", "mp3", "m4a", "ogg", "opus", "wav")
            else -> emptyList()
        }
    }

    fun open(mimes: Array<String>, done: (String?) -> Unit) = java.awt.EventQueue.invokeLater {
        val d = java.awt.FileDialog(null as java.awt.Frame?, "Open", java.awt.FileDialog.LOAD)
        val exts = ext(mimes)
        if (exts.isNotEmpty() && "*/*" !in mimes) d.setFilenameFilter { _, n -> exts.any { n.lowercase().endsWith(".$it") } }
        d.isVisible = true
        val f = d.file?.let { File(d.directory, it).path }
        org.omarchy.music.Music.scope.launchMain { done(f) }
    }

    fun save(name: String, done: (String?) -> Unit) = java.awt.EventQueue.invokeLater {
        val d = java.awt.FileDialog(null as java.awt.Frame?, "Save", java.awt.FileDialog.SAVE)
        d.file = name
        d.isVisible = true
        val f = d.file?.let { File(d.directory, it).path }
        org.omarchy.music.Music.scope.launchMain { done(f) }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchMain(run: () -> Unit) {
    launch(Dispatchers.Main) { run() }
}

/** The permissions the screens ask for: nothing to ask on the PC. */
object Perm {
    const val MIC = "mic"
    const val NOTIFY = "notify"
    const val NEARBY = "nearby"
    const val NEARBY_SCAN = "nearby_scan"
}
fun nearbyToAllow() = false
fun hasPermission(p: String) = true
/** The phone asks for what it needs as it starts; the PC needs no one's leave for any of it. */
@Composable
fun StartupPermissions() {}
class PermissionAsk(val launch: (String) -> Unit)
@Composable
fun rememberPermission(onResult: (Boolean) -> Unit): PermissionAsk = remember { PermissionAsk { onResult(true) } }

/** Back: Esc on the PC (the window passes it here). */
@Composable
fun PlatformBack(enabled: Boolean = true, onBack: () -> Unit) {
    val cb = androidx.compose.runtime.rememberUpdatedState(onBack)
    androidx.compose.runtime.DisposableEffect(enabled) {
        val h: () -> Unit = { cb.value() }
        if (enabled) Back.stack.add(h)
        onDispose { Back.stack.remove(h) }
    }
}

/** What Esc closes: the newest open thing's back. */
object Back {
    val stack = ArrayList<() -> Unit>()
    /** Esc pressed: true if something closed. */
    fun press(): Boolean { val h = stack.lastOrNull() ?: return false; h(); return true }
}

fun copyText(label: String, text: String) {
    runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null) }
}

/** Songs to another app: on the PC, their folder opens with them in it. */
fun shareFiles(uris: List<String>, title: String) {
    val f = uris.firstOrNull()?.let { File(if (it.startsWith("file:")) java.net.URI(it).path else it) } ?: return
    runCatching {
        if (System.getProperty("os.name").lowercase().contains("win")) ProcessBuilder("explorer.exe", "/select,", f.path).start()
        else org.omarchy.music.Opening.path(f.parentFile)
    }
}

fun openSystemSettings(kind: String) {}

/** (8.4.3) Settings › Permissions: the PC asks for none (every feature works without them). */
fun appPermissions(): List<AppPerm> = emptyList()

@Composable
fun currentActivity(): Any? = null

fun shouldExplain(activity: Any?, p: String) = false

@Composable
fun SystemBars(light: Boolean) {}

/** How round the main window's two bottom corners are now, in points (its top ones are its title bar's): Windows 11 rounds
 *  a window that doesn't fill the screen, and so does the app its see-through one. Set by the window (Main). */
object WindowEdge {
    var bottom by mutableStateOf(0f)
    val rounds = System.getProperty("os.name").orEmpty().contains("Windows 11")
}
/** (the phone gives its screen's round corners here) The window's, in pixels: see [WindowEdge]. */
@Composable
fun screenCorners(): FloatArray? {
    val b = WindowEdge.bottom
    if (b <= 0f) return null
    // (the window's corners don't grow with Size of everything)
    val px = b * androidx.compose.ui.platform.LocalDensity.current.density / org.omarchy.music.UiSizeRules.factor(org.omarchy.music.Prefs.text(org.omarchy.music.UiSizeRules.PREF))
    return remember(px) { floatArrayOf(0f, 0f, px, px) }
}

/** The PC's windows the screens can open: the mini player (a small window, always on top). */
object PcWindows {
    var mini by mutableStateOf(false)
}
fun enterMiniPlayer(activity: Any?) { PcWindows.mini = true }
fun updateMiniPlayer(activity: Any?) {}
val hasMiniPlayer = true

/** The volume you hear: the app's own on the PC (0 to 1). */
object SysVolume {
    fun get(): Float = org.omarchy.music.MpvEngine.level
    fun set(v: Float) { org.omarchy.music.MpvEngine.setLevel(v) }
}

/** The music's spectrum: the song decoded again by ffmpeg in step with the player (PcSpectrum), while this shows. */
@Composable
fun rememberSpectrum(on: Boolean, failed: (String) -> Unit = {}): FloatArray? {
    if (!on) return null
    androidx.compose.runtime.DisposableEffect(Unit) {
        org.omarchy.music.PcSpectrum.use()
        onDispose { org.omarchy.music.PcSpectrum.done() }
    }
    return org.omarchy.music.PcSpectrum.levels
}
const val SPECTRUM_ASK = "The visualizer reads the music this app plays."

/** A file's facts for the Tagger: size, format, length, bitrate, quality. */
fun fileFacts(u: String): List<Pair<String, String>> {
    val out = ArrayList<Pair<String, String>>()
    val f = File(if (u.startsWith("file:")) java.net.URI(u).path else u)
    if (f.isFile) out += "Size" to "%.1f MB".format(f.length() / 1e6)
    runCatching {
        val h = org.jaudiotagger.audio.AudioFileIO.read(f).audioHeader
        out += "Format" to (h.format ?: f.extension).uppercase().substringBefore(' ')
        val sec = h.trackLength
        out += "Length" to "%d:%02d".format(sec / 60, sec % 60)
        h.bitRateAsNumber.takeIf { it > 0 }?.let { out += "Bitrate" to "$it kbps" }
        val bits = h.bitsPerSample; val rate = h.sampleRateAsNumber
        if (bits > 0 && rate > 0) out += "Quality" to "$bits-bit/${"%.1f".format(rate / 1000.0).removeSuffix(".0")} kHz"
    }
    // (Opus and AAC files, which the tag library can't read)
    if (out.none { it.first == "Length" } && f.isFile) org.omarchy.music.SongCut.length(f, f.extension.lowercase())?.let { l ->
        val sec = l.toInt()
        out += "Format" to f.extension.uppercase(); out += "Length" to "%d:%02d".format(sec / 60, sec % 60)
        if (sec > 0) out += "Bitrate" to "${(f.length() * 8 / 1000 / l).toInt()} kbps"
    }
    return out
}

/** Where pictures are saved on the PC: your Downloads folder (Windows' own, even when it's been moved), in Radon Player. */
private val picturesDir: File get() {
    val home = System.getProperty("user.home")
    val dl = runCatching {   // Windows keeps a moved Downloads folder's place in the registry
        val p = ProcessBuilder("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\User Shell Folders",
            "/v", "{374DE290-123F-4565-9164-39C4925E467B}").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText(); p.waitFor()
        Regex("REG_(?:EXPAND_)?SZ\\s+(.+)").find(out)?.groupValues?.get(1)?.trim()
            ?.replace("%USERPROFILE%", home, ignoreCase = true)?.let { File(it) }?.takeIf { it.isDirectory }
    }.getOrNull() ?: File(home, "Downloads")
    return File(dl, "Radon Player").apply { mkdirs() }
}

/** A name not taken yet in the folder: name.png, else name (2).png… */
private fun pictureFile(name: String): File {
    val base = name.replace(Regex("[\\\\/:*?\"<>|]"), "").replace(Regex("[^\\x20-\\x7E]"), "-").trim().ifEmpty { "Radon Player" }
    val dir = picturesDir
    var f = File(dir, "$base.png"); var n = 2
    while (f.exists()) { f = File(dir, "$base ($n).png"); n++ }
    return f
}

/** The last picture saved (for the toast and to show it in its folder). */
@Volatile var lastSavedPicture: File? = null

/** A picture saved to the PC: Downloads › Radon Player, as name.png (shown in its folder). */
fun savePicture(img: ImageBitmap, name: String): Boolean = runCatching {
    val f = pictureFile(name)
    // Skia's PNG first (it reads every picture the app draws), Java's if that fails
    val png = runCatching { org.jetbrains.skia.Image.makeFromBitmap(img.asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes }.getOrNull()
    if (png != null && png.isNotEmpty()) f.writeBytes(png) else javax.imageio.ImageIO.write(img.toAwtImage(), "png", f)
    if (!f.isFile || f.length() == 0L) return@runCatching false
    lastSavedPicture = f
    runCatching { ProcessBuilder("explorer.exe", "/select,", f.absolutePath).start() }   // shows it, picked, in its folder
    true
}.getOrDefault(false)

/** What a saved picture's toast says. */
fun savedPictureNote(): String = lastSavedPicture?.let { "Saved to Downloads › Radon Player › ${it.name}" } ?: "Saved to Downloads › Radon Player"

/** A picture to another app, the PC's way (as the Python app's Copy): on the clipboard, to paste anywhere, and saved
 *  to Pictures too. */
fun sharePicture(img: ImageBitmap, name: String, pkg: String? = null): Boolean {
    val saved = savePicture(img, name)
    val copied = runCatching {
        val awt = img.toAwtImage()
        val sel = object : java.awt.datatransfer.Transferable {
            override fun getTransferDataFlavors() = arrayOf(java.awt.datatransfer.DataFlavor.imageFlavor)
            override fun isDataFlavorSupported(f: java.awt.datatransfer.DataFlavor) = f == java.awt.datatransfer.DataFlavor.imageFlavor
            override fun getTransferData(f: java.awt.datatransfer.DataFlavor): Any = awt
        }
        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, null)
    }.isSuccess
    if (copied) Music.toast("Copied: paste it anywhere" + if (saved) " (and saved to Downloads › Radon Player)" else "")
    return copied || saved
}

/** What the share button of a picture says here. */
const val SHARE_PICTURE = "Copy"
/** What the save button of a picture says here. */
const val SAVE_PICTURE = "Save to PC"

fun appInstalled(pkg: String) = false

/** The fonts for drawing text into a picture (Painter). */
fun fontResolver(): androidx.compose.ui.text.font.FontFamily.Resolver = androidx.compose.ui.text.font.createFontFamilyResolver()

/** (blocking) A picture file's bytes as an image, or null. */
fun decodeImage(b: ByteArray): ImageBitmap? = runCatching { org.jetbrains.skia.Image.makeFromEncoded(b).toComposeImageBitmap() }.getOrNull()

/** A dialog over the whole window (Wrapped). */
fun fullScreenDialog() = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)

/** A folder of your music as a full path ("Music/Rock" → your home's Music/Rock). */
fun fullFolderPath(rel: String) = File(rel).takeIf { it.isAbsolute }?.path ?: File(System.getProperty("user.home"), rel).path
const val canOpenFolders = true
fun openFolder(path: String) { org.omarchy.music.Opening.path(File(path)) }
fun sharable(file: String) = !file.startsWith("http")

/** Cast…: the Chromecasts, Google speakers and TVs on the network; tap one to play there, or "This PC" to come back.
 *  Songs go from this PC over the network (the EQ stays on the PC's own sound). */
@Composable
fun CastPicker(ui: Ui) {
    var devices by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(org.omarchy.music.Chromecast.known()) }
    var busy by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { org.omarchy.music.Chromecast.discover { l -> Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { devices = l } } }
    val casting = Music.cast != null
    androidx.compose.material3.AlertDialog(onDismissRequest = { ui.castPick = false }, containerColor = C.light,
        title = { Text("Play on", style = T.head) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(busy?.let { "Connecting to $it…" } ?: if (devices.isEmpty()) "Looking for Chromecasts, Google speakers and TVs on your network…"
                    else "Your songs play from this PC over the network; the equalizer stays on the PC's own sound.", style = T.sub)
                androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.fillMaxWidth().clickable {
                    val c = Music.cast; Music.castStopped(); runCatching { c?.release() }; ui.castPick = false
                }.padding(vertical = 10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Icon(Ico.HEADPHONES, if (!casting) C.accent else C.fg, 22.dp)
                    androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.width(12.dp))
                    Text("This PC", style = T.title)
                }
                devices.forEach { d ->
                    val on = casting && Music.castName == d.name
                    androidx.compose.foundation.layout.Row(androidx.compose.ui.Modifier.fillMaxWidth().clickable {
                        if (busy != null || on) return@clickable
                        busy = d.name
                        Music.bg({ org.omarchy.music.Chromecast.connect(d) }) { eng, err ->
                            busy = null
                            if (eng == null) { Music.toast("Couldn't connect to ${d.name}: ${err?.message?.take(80)}"); return@bg }
                            val old = Music.cast
                            Music.castHost = d.host
                            Music.castStarted(eng, d.name)
                            runCatching { old?.release() }
                            ui.castPick = false
                        }
                    }.padding(vertical = 10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Icon(Ico.CAST, if (on) C.accent else C.fg, 22.dp)
                        androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.width(12.dp))
                        Text(d.name, style = T.title, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ ui.castPick = false }) { Text("Close", style = T.body) } })
}

/** A right-click: the menu, as a long press is on the phone. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun androidx.compose.ui.Modifier.rightClick(run: () -> Unit): androidx.compose.ui.Modifier =
    // (seen before what it is on, and taken: a right-click on a row that also takes clicks only opens its menu, where
    // it could also play the row's song, 6.0)
    this.onPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Press, androidx.compose.ui.input.pointer.PointerEventPass.Initial) { e ->
        if (e.buttons.isSecondaryPressed) { e.changes.forEach { it.consume() }; run() }
    }

/** Picking a folder anywhere on the PC (a folder of music to add): its path, or null. */
@Composable
fun rememberFolderPick(done: (String?) -> Unit): (() -> Unit)? {
    val cb = androidx.compose.runtime.rememberUpdatedState(done)
    return remember {
        {
            java.awt.EventQueue.invokeLater {
                val c = javax.swing.JFileChooser(System.getProperty("user.home")).apply {
                    fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY; dialogTitle = "A folder of your music"
                }
                val f = if (c.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) c.selectedFile.path else null
                Music.scope.launch(Dispatchers.Main) { cb.value(f) }
            }
        }
    }
}

/** Voice typing (Windows' dictation): what you said, as text. Null off Windows. */
@Composable
fun rememberVoiceInput(onText: (String) -> Unit): (() -> Unit)? {
    val cb = androidx.compose.runtime.rememberUpdatedState(onText)
    if (!org.omarchy.music.Voice.canSpeak) return null
    return remember {
        {
            Music.toast("Listening… say it now")
            Music.bg({ org.omarchy.music.Voice.listen() }) { text, err ->
                when {
                    err != null -> Music.toast("Couldn't listen: ${err.message?.take(100)}")
                    text.isNullOrBlank() -> Music.toast("Didn't catch that")
                    else -> cb.value(text)
                }
            }
        }
    }
}

/** Size of everything changed: nothing to do on the PC (its window follows the setting by itself, [UiSized]). */
fun uiSizeChanged() {}

/** The phone's buttons at the bottom of the screen: none on the PC. */
@Composable
fun navBarBottom(): androidx.compose.ui.unit.Dp = 0.dp

/** (blocking) A song clip ([org.omarchy.music.ClipRules]) made by ffmpeg: the card as a video with the song's sound from
 *  startSecs for secs, in the PC's temporary folder. Throws, with why in words. */
fun makeClip(card: ImageBitmap, bar: org.omarchy.music.ClipRules.Bar?, source: String, startSecs: Double, secs: Double, name: String, frames: ClipFrames? = null): File {
    val R = org.omarchy.music.ClipRules
    if (frames != null) return makeMovingClip(frames, source, startSecs, secs, name)
    val dir = File(System.getProperty("java.io.tmpdir"), "radon-player-clip").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
    val png = File(dir, "card.png")
    val bytes = runCatching { org.jetbrains.skia.Image.makeFromBitmap(card.asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes }.getOrNull()
    if (bytes != null && bytes.isNotEmpty()) png.writeBytes(bytes) else javax.imageio.ImageIO.write(card.toAwtImage(), "png", png)
    val out = File(dir, "$name.mp4")
    val w = R.WIDTH; val h = R.height(card.width, card.height)
    val audio = if (source.startsWith("file:")) java.net.URI(source).path else source
    var why = ""
    for (codec in R.CODECS) {
        out.delete()
        val args = R.ffmpegArgs(org.omarchy.music.Bins.ffmpeg, png.path, audio, out.path, startSecs, secs, bar?.scaled(card.width, w), w, h, codec)
        val said = runCatching {
            val p = ProcessBuilder(args).redirectErrorStream(true).start()
            val text = p.inputStream.bufferedReader().readText()
            if (!p.waitFor(maxOf(180L, (secs * 3).toLong()), java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); "it took too long" } else text
        }.getOrElse { "ffmpeg couldn't be started (${it.message})" }
        if (out.isFile && out.length() > 1000) return out
        why = said.lines().lastOrNull { it.isNotBlank() }?.take(160) ?: why
    }
    error("ffmpeg couldn't make the video" + if (why.isNotEmpty()) ": $why" else "")
}

/** (blocking) What a clip's song sounds like at each of its pictures ([org.omarchy.music.Spectrum.levels]): for the card's visualizer. */
fun clipLevels(source: String, startSecs: Double, secs: Double, fps: Int): List<FloatArray>? {
    val rate = 44100; val audio = if (source.startsWith("file:")) java.net.URI(source).path else source
    val p = ProcessBuilder(org.omarchy.music.Bins.ffmpeg, "-v", "error", "-nostdin", "-ss", startSecs.toString(), "-i", audio, "-t", secs.toString(), "-vn", "-ac", "1", "-ar", rate.toString(), "-f", "s16le", "-")
        .redirectError(ProcessBuilder.Redirect.DISCARD).start()
    val bytes = try { p.inputStream.readBytes() } finally { p.destroy() }
    val n = bytes.size / 2; if (n < rate / 10) return null
    return org.omarchy.music.Spectrum.levels(n, rate, fps, secs) { i -> ((bytes[2 * i].toInt() and 0xFF) or (bytes[2 * i + 1].toInt() shl 8)) / 32768f }
}

/** (blocking) A clip whose pictures are drawn one by one (the card's effects moving): each is handed to ffmpeg as it is
 *  drawn, with the song's sound. Throws, with why in words. */
private fun makeMovingClip(frames: ClipFrames, source: String, startSecs: Double, secs: Double, name: String): File {
    val R = org.omarchy.music.ClipRules
    val dir = File(System.getProperty("java.io.tmpdir"), "radon-player-clip").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
    val out = File(dir, "$name.mp4"); val log = File(dir, "ffmpeg.log")
    val audio = if (source.startsWith("file:")) java.net.URI(source).path else source
    val info = org.jetbrains.skia.ImageInfo(frames.w, frames.h, org.jetbrains.skia.ColorType.BGRA_8888, org.jetbrains.skia.ColorAlphaType.PREMUL)
    val n = (secs * frames.fps).toInt().coerceAtLeast(1)
    var why = ""
    for (codec in R.CODECS) {
        out.delete(); log.delete()
        val said = runCatching {
            val p = ProcessBuilder(R.ffmpegMovingArgs(org.omarchy.music.Bins.ffmpeg, audio, out.path, startSecs, secs, frames.w, frames.h, codec, frames.fps))
                .redirectErrorStream(true).redirectOutput(log).start()
            // (ffmpeg stopping early, a coder it doesn't have, shows as its input closing: what it said is in its log)
            runCatching { java.io.BufferedOutputStream(p.outputStream, 1 shl 20).use { o ->
                for (i in 0 until n) o.write(frames.frame(i).asSkiaBitmap().readPixels(info, frames.w * 4, 0, 0) ?: error("a picture couldn't be read"))
            } }
            if (!p.waitFor(maxOf(180L, (secs * 3).toLong()), java.util.concurrent.TimeUnit.SECONDS)) { p.destroyForcibly(); "it took too long" }
            else runCatching { log.readText() }.getOrDefault("")
        }.getOrElse { "ffmpeg couldn't be started (${it.message})" }
        if (out.isFile && out.length() > 1000) return out
        why = said.lines().lastOrNull { it.isNotBlank() }?.take(160) ?: why
    }
    error("ffmpeg couldn't make the video" + if (why.isNotEmpty()) ": $why" else "")
}

/** A clip saved to the PC: Downloads › Radon Player (shown in its folder). */
fun saveClip(f: File): Boolean = runCatching {
    // (8.3) the same clip saved already (Save, then Share, or twice): the copy there is the one, shown again
    val same = f.absolutePath to f.lastModified()
    lastSavedClip?.takeIf { savedFrom == same && it.isFile }?.let { had ->
        runCatching { ProcessBuilder("explorer.exe", "/select,", had.absolutePath).start() }
        return true
    }
    val dir = picturesDir
    val base = f.nameWithoutExtension
    var to = File(dir, "$base.mp4"); var n = 2
    while (to.exists()) { to = File(dir, "$base ($n).mp4"); n++ }
    f.copyTo(to)
    lastSavedClip = to
    savedFrom = same
    runCatching { ProcessBuilder("explorer.exe", "/select,", to.absolutePath).start() }
    true
}.getOrDefault(false)

@Volatile var lastSavedClip: File? = null
@Volatile private var savedFrom: Pair<String, Long>? = null
fun savedClipNote(): String = lastSavedClip?.let { "Saved to Downloads › Radon Player › ${it.name}" } ?: "Saved to Downloads › Radon Player"

/** A clip to another app, the PC's way: saved to Downloads › Radon Player and put on the clipboard as a file, to paste
 *  into a message or a folder. */
fun shareClip(f: File, name: String, pkg: String? = null): Boolean {
    val saved = saveClip(f)
    val file = lastSavedClip?.takeIf { saved } ?: f
    val copied = runCatching {
        val sel = object : java.awt.datatransfer.Transferable {
            override fun getTransferDataFlavors() = arrayOf(java.awt.datatransfer.DataFlavor.javaFileListFlavor)
            override fun isDataFlavorSupported(fl: java.awt.datatransfer.DataFlavor) = fl == java.awt.datatransfer.DataFlavor.javaFileListFlavor
            override fun getTransferData(fl: java.awt.datatransfer.DataFlavor): Any = listOf(file)
        }
        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, null)
    }.isSuccess
    if (copied) Music.toast("Copied: paste it into a message" + if (saved) " (and saved to Downloads › Radon Player)" else "")
    return copied || saved
}

/** (blocking) Lyrics, Cards, and Clips: what is in Downloads › Radon Player, newest first. */
fun savedShares(): List<SavedShare> = runCatching {
    val R = org.omarchy.music.SavedShareRules
    picturesDir.listFiles().orEmpty().filter { it.isFile && it.length() > 0 && (R.isPicture(it.name) || R.isVideo(it.name)) }
        .map { SavedShare(it.name, it.absolutePath, R.isVideo(it.name), it.lastModified()) }.sortedByDescending { it.at }
}.getOrDefault(emptyList())

/** (blocking) A saved card or clip as a small picture, about px tall (a clip: one of its frames, taken by ffmpeg), or null. */
fun savedSharePicture(s: SavedShare, px: Int): ImageBitmap? = runCatching {
    val f = File(s.ref)
    val bytes = if (!s.video) f.readBytes() else {
        val dir = File(System.getProperty("java.io.tmpdir"), "radon-saved-frames").apply { mkdirs() }
        val png = File(dir, (f.name + f.lastModified()).hashCode().toString() + ".png")
        if (!png.isFile || png.length() == 0L) {
            val p = ProcessBuilder(org.omarchy.music.Bins.ffmpeg, "-y", "-v", "error", "-ss", "0.5", "-i", f.path, "-frames:v", "1", png.path)
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            if (!p.waitFor(20, java.util.concurrent.TimeUnit.SECONDS)) p.destroyForcibly()
        }
        png.readBytes()
    }
    org.jetbrains.skia.Image.makeFromEncoded(bytes).use { img ->
        if (img.height <= px * 1.5) return@runCatching img.toComposeImageBitmap()
        val h = px.coerceAtLeast(1); val w = (img.width.toLong() * h / img.height).toInt().coerceAtLeast(1)
        org.jetbrains.skia.Surface.makeRasterN32Premul(w, h).use { surface ->
            surface.canvas.drawImageRect(img, org.jetbrains.skia.Rect.makeWH(img.width.toFloat(), img.height.toFloat()),
                org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()), org.jetbrains.skia.SamplingMode.MITCHELL, null, true)
            surface.makeImageSnapshot().use { it.toComposeImageBitmap() }
        }
    }
}.getOrNull()

/** A saved card or clip copied, to paste into a message (a picture as a picture, a clip as its file). */
fun shareSaved(s: SavedShare): Boolean = runCatching {
    val f = File(s.ref)
    val picture = if (s.video) null else javax.imageio.ImageIO.read(f)
    val flavor = if (picture != null) java.awt.datatransfer.DataFlavor.imageFlavor else java.awt.datatransfer.DataFlavor.javaFileListFlavor
    val sel = object : java.awt.datatransfer.Transferable {
        override fun getTransferDataFlavors() = arrayOf(flavor)
        override fun isDataFlavorSupported(fl: java.awt.datatransfer.DataFlavor) = fl == flavor
        override fun getTransferData(fl: java.awt.datatransfer.DataFlavor): Any = picture ?: listOf(f)
    }
    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, null)
    Music.toast("Copied: paste it into a message")
    true
}.getOrDefault(false)

/** A saved card or clip opened in the PC's own viewer. */
fun openSaved(s: SavedShare): Boolean = org.omarchy.music.Opening.path(File(s.ref))

const val SAVED_SHOW_IN_FOLDER = true
/** Its folder, with it picked. */
fun showSaved(s: SavedShare) = shareFiles(listOf(s.ref), "")
/** Where they are kept, in words. */
const val SAVED_PLACE = "Downloads › Radon Player"

/** A font the app brings (BundledFonts), from its files in the app's resources: (path, whether it is the bold). */
fun broughtFont(files: List<Pair<String, Boolean>>): androidx.compose.ui.text.font.FontFamily =
    androidx.compose.ui.text.font.FontFamily(files.map { (path, bold) ->
        val data = Music::class.java.getResourceAsStream("/$path")!!.use { it.readBytes() }
        androidx.compose.ui.text.platform.Font(path, data, if (bold) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) })
