package org.omarchy.music.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import org.omarchy.music.Music
import kotlinx.coroutines.launch

// The phone's side of what the shared screens ask of the platform (the PC has its own, the same names).

/** A picture: a file, a web address, or a song's own cover (FileArt); Coil loads it. */
@Composable
fun AsyncImage(model: Any?, contentDescription: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Fit,
               alpha: Float = 1f) =
    coil.compose.AsyncImage(model = model, contentDescription = contentDescription, modifier = modifier, contentScale = contentScale, alpha = alpha)

/** How big the playing song's cover is read. */
const val NOW_COVER_PX = 1200

/** (blocking-free) A picture as a bitmap at about px across, or null. */
suspend fun loadImage(model: Any?, px: Int): ImageBitmap? {
    model ?: return null
    val res = Music.ctx.imageLoader.execute(((model as? ImageRequest)?.newBuilder(Music.ctx) ?: ImageRequest.Builder(Music.ctx).data(model)).allowHardware(false).size(px)
        // (a big one is kept by whoever asked for it, SongLook: in this memory each one pushed out fifty small ones of the lists)
        .apply { if (px >= NOW_COVER_PX) memoryCachePolicy(coil.request.CachePolicy.READ_ONLY) }.build())
    return ((res as? SuccessResult)?.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.asImageBitmap()
}

/** (the background) The picture handed to the screen's own memory now, not at the moment it is first shown: a big cover took the
 *  screen a frame or two to take in as the song changed. */
fun readyToShow(img: ImageBitmap): ImageBitmap = runCatching {
    val b = img.asAndroidBitmap()
    if (b.config == android.graphics.Bitmap.Config.HARDWARE) img else b.copy(android.graphics.Bitmap.Config.HARDWARE, false)?.asImageBitmap()
}.getOrNull() ?: img

/** An image's pixels (ARGB), for the cover's colour. */
fun pixelsOf(img: ImageBitmap): Triple<IntArray, Int, Int> {
    val b = img.asAndroidBitmap().let { if (it.config == android.graphics.Bitmap.Config.HARDWARE) it.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else it }
    val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
    return Triple(px, b.width, b.height)
}

/** Picking a file (Android's picker): its content:// address, or null. */
class FilePick(val launch: (Array<String>) -> Unit)
@Composable
fun rememberOpenFile(onResult: (String?) -> Unit): FilePick {
    val l = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { onResult(it?.toString()) }
    return remember(l) { FilePick { l.launch(it) } }
}

/** Saving a file where you pick (Android's picker): its address, or null. */
class FileSave(val launch: (String) -> Unit)
@Composable
fun rememberSaveFile(mime: String, onResult: (String?) -> Unit): FileSave {
    val l = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { onResult(it?.toString()) }
    return remember(l) { FileSave { l.launch(it) } }
}

/** The permissions the screens ask for. */
object Perm {
    const val MIC = Manifest.permission.RECORD_AUDIO
    const val NOTIFY = "android.permission.POST_NOTIFICATIONS"
    const val NEARBY = org.omarchy.music.BtActive.CONNECT        // Nearby devices: both, one after the other (one question)
    const val NEARBY_SCAN = org.omarchy.music.BtActive.SCAN
}
/** Ignore Bluetooth devices could give your headphones the music back, with Nearby devices allowed (Android 14 on). */
fun nearbyToAllow() = org.omarchy.music.BtActive.there && !org.omarchy.music.BtActive.can
fun hasPermission(p: String) = ContextCompat.checkSelfPermission(Music.ctx, p) == PackageManager.PERMISSION_GRANTED
class PermissionAsk(val launch: (String) -> Unit)
@Composable
fun rememberPermission(onResult: (Boolean) -> Unit): PermissionAsk {
    val l = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onResult(it) }
    return remember(l) { PermissionAsk { l.launch(it) } }
}

/** Android's back gesture (Esc on the PC). */
@Composable
fun PlatformBack(enabled: Boolean = true, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

fun copyText(label: String, text: String) {
    val cm = Music.ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

/** Songs to another app (Android's share sheet). */
fun shareFiles(uris: List<String>, title: String) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND_MULTIPLE).setType("audio/*")
        .putParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM, ArrayList(uris.map { android.net.Uri.parse(it) }))
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    Music.ctx.startActivity(android.content.Intent.createChooser(send, title).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** A page of the phone's settings for the app: "app", "notifications" or "allfiles". */
fun openSystemSettings(kind: String) {
    val c = Music.ctx
    val i = when (kind) {
        "notifications" -> android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, c.packageName)
        "allfiles" -> android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            android.net.Uri.parse("package:" + c.packageName))
        // Android's Bluetooth devices (Ignore Bluetooth devices: a device's Media audio switched off there)
        "bluetooth" -> android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)
        // (8.4.3) Settings › Permissions
        "fullscreen" -> if (android.os.Build.VERSION.SDK_INT >= 34) android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
            android.net.Uri.parse("package:" + c.packageName)) else android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${c.packageName}"))
        "install" -> android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + c.packageName))
        else -> android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${c.packageName}"))
    }
    runCatching { c.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** The activity the screens are in (for a restart, the notification permission's rationale), or null. */
@Composable
fun currentActivity(): Any? {
    var c: android.content.Context? = LocalContext.current
    while (c !is android.app.Activity && c is android.content.ContextWrapper) c = c.baseContext
    return c as? android.app.Activity
}

/** Whether Android would explain a permission again (not "don't ask again"). */
fun shouldExplain(activity: Any?, p: String) = (activity as? android.app.Activity)?.shouldShowRequestPermissionRationale(p) == true

/** Dark icons on the system bars over a light look. */
@Composable
fun SystemBars(light: Boolean) {
    val view = LocalView.current
    SideEffect {
        (view.context as? android.app.Activity)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }
}

/** The mini player (picture in picture). */
fun enterMiniPlayer(activity: Any?) { (activity as? org.omarchy.music.MainActivity)?.enterMini() }
fun updateMiniPlayer(activity: Any?) { (activity as? org.omarchy.music.MainActivity)?.updateMini() }
val hasMiniPlayer = true

/** The volume you hear: the phone's media volume (0 to 1). */
object SysVolume {
    private val am get() = Music.ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    private val max get() = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    fun get(): Float = am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) / max.toFloat()
    fun set(v: Float) = am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, (v * max).toInt().coerceIn(0, max), 0)
}

/** The music's spectrum, Spectrum.BANDS levels filled in as it plays (Android's visualizer on the player's own sound,
 *  which needs the microphone permission: nothing is recorded); null when it can't be had. Every screen showing a
 *  visualizer shares one Android visualizer ([SpectrumHub]): two of them on the same sound got in each other's way (one
 *  closing could silence the other, so Make your own visualizer froze over Now playing). */
@Composable
fun rememberSpectrum(on: Boolean, failed: (String) -> Unit = {}): FloatArray? {
    if (on && org.omarchy.music.Remote.active) return rememberPcSpectrum()   // the PC's remote: the PC's sound
    if (!on || !hasPermission(Perm.MIC)) return null
    DisposableEffect(Unit) {
        SpectrumHub.acquire(failed)
        onDispose { SpectrumHub.release() }
    }
    return SpectrumHub.target
}

/** The one Android visualizer, open while any screen shows a visualizer and the app is on the screen. It follows the
 *  player's sound (a new session when the player changes) and is opened again by itself when it goes quiet while music
 *  plays. Off the screen nothing is drawn, so it lets go (Android's visualizer reads the sound many times a second)
 *  and is opened again the moment the app is back. */
object SpectrumHub {
    val target = FloatArray(org.omarchy.music.Spectrum.BANDS)
    private var users = 0
    private var vis: android.media.audiofx.Visualizer? = null
    private var session = 0
    @Volatile private var heard = 0L
    private var watch: kotlinx.coroutines.Job? = null
    private var tap: kotlinx.coroutines.Job? = null
    private var following: kotlinx.coroutines.Job? = null
    private var onFail: (String) -> Unit = {}

    private fun sessionNow() = ((Music.player as? org.omarchy.music.ExoEngine)?.p as? androidx.media3.exoplayer.ExoPlayer)?.audioSessionId ?: 0

    /** How it stands, in words (the checks on an Android system read it: ci/phone-size.sh). */
    fun state(): String = "users=$users open=${vis != null} on=${vis?.runCatching { enabled }?.getOrNull()} session=$session player=${sessionNow()} " +
        "heard=${System.currentTimeMillis() - heard}ms tap=${tap?.isActive} watch=${watch?.isActive} shown=${org.omarchy.music.AppVisible.on} opened=$opened failed=$fails $lastFail"
    private var opened = 0; private var fails = 0; private var lastFail = ""

    private var leaving: kotlinx.coroutines.Job? = null

    fun acquire(failed: (String) -> Unit) {
        onFail = failed
        users++
        leaving?.cancel(); leaving = null
        if (users > 1) return
        // The app leaving the screen and coming back: let go, and taken up again (while a screen still wants it)
        if (following == null) following = Music.scope.launch {
            org.omarchy.music.AppVisible.flow.collect { shown -> if (!shown) stop() else if (users > 0) start() }
        }
        if (org.omarchy.music.AppVisible.on) start()
        // (30 Dec 2026, the owner's: Size of everything changed, and the visualizers stood still until the app was force
        // stopped) Android remakes the screen in one go for that: the old one is stopped, the new one is drawn, and only
        // then does the app count as on the screen again. Asked for in that moment it was "not on the screen" here, and the
        // follower above never heard of it: it is only told of what lasts. So it is waited for.
        else Music.scope.launch { org.omarchy.music.AppVisible.awaitShown(); if (users > 0 && org.omarchy.music.AppVisible.on) start() }
    }

    fun release() {
        users = (users - 1).coerceAtLeast(0)
        if (users > 0) return
        // (9.2.2: a moment later: one scene going and the next coming, or a screen left for another, closed Android's visualizer
        // and opened it again, and the bars stood still for it)
        leaving?.cancel()
        leaving = Music.scope.launch { kotlinx.coroutines.delay(3000); if (users == 0) stop() }
    }

    private fun start() {
        if (tap != null) return
        open()
        // Bit-perfect straight to a USB DAC: Android's visualizer hears nothing, so the bars come from the app's own
        // output (AudioTap), about 30 times a second. Until that output has music it's only looked at every 0.1 s.
        tap = Music.scope.launch {
            var wasTap = false
            while (true) {
                kotlinx.coroutines.delay(if (wasTap) 33 else 100)
                if (!org.omarchy.music.AudioTap.active) { if (wasTap) { wasTap = false; target.fill(0f) }; continue }
                wasTap = true
                if (vis != null) close()
                val f = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { org.omarchy.music.AudioTap.fft() } ?: continue
                org.omarchy.music.Spectrum.bands(f, org.omarchy.music.AudioTap.rate).copyInto(target)
                heard = System.currentTimeMillis()
            }
        }
        watch = Music.scope.launch {
            while (true) {
                kotlinx.coroutines.delay(700)
                if (org.omarchy.music.AudioTap.active) continue
                val s = sessionNow()
                val playing = !Music.paused && Music.player?.isPlaying == true
                // A new sound (another player), none yet, or quiet for 3 seconds while music plays: opened again
                if (s != session || vis == null || (playing && System.currentTimeMillis() - heard > 3000)) open()
            }
        }
    }

    private fun stop() {
        watch?.cancel(); watch = null
        tap?.cancel(); tap = null
        close()
        target.fill(0f)
    }

    private fun close() {
        vis?.runCatching { enabled = false; release() }
        vis = null
    }

    private fun open() {
        close()
        if (org.omarchy.music.AudioTap.active) return   // the app's own output has it (see start)
        session = sessionNow()
        heard = System.currentTimeMillis()
        if (session == 0) return   // no player's sound yet: tried again in a moment
        var made: android.media.audiofx.Visualizer? = null
        vis = runCatching {
            android.media.audiofx.Visualizer(session).also { made = it }.apply {
                captureSize = android.media.audiofx.Visualizer.getCaptureSizeRange()[1].coerceAtMost(1024)
                setDataCaptureListener(object : android.media.audiofx.Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: android.media.audiofx.Visualizer, wave: ByteArray, rate: Int) {}
                    override fun onFftDataCapture(v: android.media.audiofx.Visualizer, fft: ByteArray, rate: Int) {
                        org.omarchy.music.Spectrum.bands(fft, rate / 1000).copyInto(target)   // rate comes in millihertz
                        if (fft.any { it.toInt() != 0 }) heard = System.currentTimeMillis()
                    }
                }, android.media.audiofx.Visualizer.getMaxCaptureRate(), false, true)
                enabled = true
            }
        }.onFailure { made?.runCatching { release() }   // (one that couldn't be set up isn't left open: the next one would find it in its way)
            fails++; lastFail = it.toString(); onFail(it.message ?: "Android's visualizer isn't available") }.getOrNull()
        if (vis != null) opened++
    }
}
/** The PC's sound's levels while this phone is its remote: asked of the PC about 20 times a second, while the app is on
 *  the screen (off it nothing is drawn: asked again the moment it's back). */
@Composable
private fun rememberPcSpectrum(): FloatArray {
    val target = remember { FloatArray(org.omarchy.music.Spectrum.BANDS) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        var misses = 0
        while (true) {
            org.omarchy.music.AppVisible.awaitShown()
            val got = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { org.omarchy.music.Remote.levels() }
            if (got != null) { misses = 0; got.copyInto(target, endIndex = minOf(got.size, target.size)) }
            else { misses++; target.fill(0f) }
            kotlinx.coroutines.delay(if (misses > 3) 2000L else 45L)   // the PC away (or too old): asked less often
        }
    }
    return target
}

/** What the spectrum needs and why, when it isn't allowed yet. */
const val SPECTRUM_ASK = "Android's visualizer reads the music this app plays, and for that it asks for the microphone permission. " +
    "The microphone itself is never used."

/** A file's facts for the Tagger: size, format, length, bitrate, quality. */
fun fileFacts(u: String): List<Pair<String, String>> {
    val ctx = Music.ctx
    val out = ArrayList<Pair<String, String>>()
    runCatching {
        ctx.contentResolver.query(android.net.Uri.parse(u), arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) out += "Size" to "%.1f MB".format(c.getLong(0) / 1e6)
        }
    }
    runCatching {
        val r = android.media.MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, android.net.Uri.parse(u))
            r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { out += "Format" to it.substringAfter('/').uppercase() }
            r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                out += "Length" to "%d:%02d".format(it / 60000, it / 1000 % 60)
            }
            r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { out += "Bitrate" to "${it / 1000} kbps" }
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                val bits = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                val rate = r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toDoubleOrNull()
                if (bits != null && rate != null) out += "Quality" to "$bits-bit/${"%.1f".format(rate / 1000).removeSuffix(".0")} kHz"
            }
        } finally { r.release() }
    }
    return out
}

/** A picture saved to the phone: Pictures › Radon Player, as name.png (in the Gallery and Photos). */
fun savePicture(img: ImageBitmap, name: String): Boolean = runCatching {
    val cr = Music.ctx.contentResolver
    val file = name.replace(Regex("[\\\\/:*?\"<>|]"), "").trim().ifEmpty { "Radon Player" } + ".png"
    val bmp = plainBitmap(img)
    if (android.os.Build.VERSION.SDK_INT >= 29) {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, file)
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/Radon Player")
            put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = cr.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val ok = cr.openOutputStream(uri)?.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } ?: false
        if (!ok) { cr.delete(uri, null, null); return false }
        cr.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } else {
        @Suppress("DEPRECATION")
        val dir = java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES), "Radon Player").apply { mkdirs() }
        val f = java.io.File(dir, file)
        f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        android.media.MediaScannerConnection.scanFile(Music.ctx, arrayOf(f.path), arrayOf("image/png"), null)
    }
    true
}.getOrDefault(false)

/** What a saved picture's toast says. */
fun savedPictureNote(): String = "Saved to your Gallery (Pictures › Radon Player)"

/** Send the picture to pkg (Instagram, Facebook), or to the app you pick in Android's share sheet. */
fun sharePicture(img: ImageBitmap, name: String, pkg: String? = null): Boolean = runCatching {
    val ctx = Music.ctx
    val dir = java.io.File(ctx.cacheDir, "shared").apply { mkdirs(); listFiles()?.forEach { it.delete() } }   // only the latest one is kept
    val file = java.io.File(dir, name.replace(Regex("[\\\\/:*?\"<>|]"), "") + ".png")
    file.outputStream().use { plainBitmap(img).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("image/png").putExtra(android.content.Intent.EXTRA_STREAM, uri)
        .putExtra(android.content.Intent.EXTRA_TEXT, org.omarchy.music.ShareLink.WORDS)   // the website, to tap (where the app takes words)
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(name, uri)
    ctx.startActivity((if (pkg != null) send.setPackage(pkg) else android.content.Intent.createChooser(send, "Share"))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}.getOrDefault(false)

private fun plainBitmap(img: ImageBitmap): android.graphics.Bitmap = img.asAndroidBitmap().let {
    if (it.config == android.graphics.Bitmap.Config.HARDWARE) it.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else it
}

/** Whether an app is on the phone (Instagram, for its story button). */
/** What the share button of a picture says here. */
const val SHARE_PICTURE = "Share…"
/** What the save button of a picture says here. */
const val SAVE_PICTURE = "Save to phone"

fun appInstalled(pkg: String) = runCatching { Music.ctx.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

/** The fonts for drawing text into a picture (Painter). */
fun fontResolver(): androidx.compose.ui.text.font.FontFamily.Resolver = androidx.compose.ui.text.font.createFontFamilyResolver(Music.ctx)

/** (blocking) A picture file's bytes as an image, or null. */
fun decodeImage(b: ByteArray): ImageBitmap? = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()

/** A dialog over the whole screen, under the system bars too (Wrapped). */
fun fullScreenDialog() = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

/** A folder of your music as a full path ("Music/Rock" → /storage/emulated/0/Music/Rock). */
fun fullFolderPath(rel: String) = if (rel.startsWith("/")) rel else "/storage/emulated/0/$rel"
/** Android has no file manager to open at a folder for sure. */
const val canOpenFolders = false
fun openFolder(path: String) {}
/** Whether a song file can go to another app (one of the phone's own, not a stream). */
fun sharable(file: String) = file.startsWith("content://")

/** A right-click: none on the phone (a long press is the menu). */
fun androidx.compose.ui.Modifier.rightClick(run: () -> Unit): androidx.compose.ui.Modifier = this

/** Picking a folder anywhere: the phone picks among the music it has (Choose), so none here. */
@Composable
fun rememberFolderPick(done: (String?) -> Unit): (() -> Unit)? = null

/** Voice typing (the phone's speech recognizer, Google's dialog): what you said, as text. */
@Composable
fun rememberVoiceInput(onText: (String) -> Unit): (() -> Unit)? {
    val cb = androidx.compose.runtime.rememberUpdatedState(onText)
    // (8.4.33, the owner's: "anything that uses the mic, including voice searches… my headphones' mic as well")
    // Bluetooth headphones with a microphone: theirs is used while you speak (the music paused meanwhile, as the
    // headphones switch to the call link for it), then back as it was.
    val after = remember { arrayOfNulls<() -> Unit>(1) }
    val l = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        after[0]?.invoke(); after[0] = null
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { cb.value(it) }
    }
    return remember(l) {
        {
            val i = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Say it")
            val launch = { runCatching { l.launch(i) }.onFailure { after[0]?.invoke(); after[0] = null; Music.toast("This phone has no speech recognition (Google's app gives it)") } }
            var wasPlaying = false
            org.omarchy.music.Voice.headsetMic(taking = {
                val p = Music.player
                wasPlaying = p != null && (p.isPlaying || p.playWhenReady)
                if (wasPlaying) p?.pause()
            }) { mic ->
                if (mic != null) after[0] = { mic.undo(); if (wasPlaying) org.omarchy.music.Voice.whenBack { Music.player?.play(); org.omarchy.music.Voice.musicKick() } }
                launch()
            }
        }
    }
}

/** The phone's screen's own round corners (top left, top right, bottom right, bottom left, in pixels), as Android knows them
 *  (12 on), for what is drawn along its edge; null when it has none, or the app's window isn't in the screen's corners. */
@Composable
fun screenCorners(): FloatArray? {
    if (android.os.Build.VERSION.SDK_INT < 31) return null
    val act = currentActivity() as? android.app.Activity ?: return null
    val conf = androidx.compose.ui.platform.LocalConfiguration.current   // (turned on its side: read again)
    fun read(): FloatArray? = act.window?.decorView?.rootWindowInsets?.let { wi ->
        FloatArray(4) { i -> (wi.getRoundedCorner(when (i) { 0 -> android.view.RoundedCorner.POSITION_TOP_LEFT; 1 -> android.view.RoundedCorner.POSITION_TOP_RIGHT
            2 -> android.view.RoundedCorner.POSITION_BOTTOM_RIGHT; else -> android.view.RoundedCorner.POSITION_BOTTOM_LEFT })?.radius ?: 0).toFloat() } }
    var c by remember { androidx.compose.runtime.mutableStateOf(read()) }
    // (the window is told of them a moment after it opens, or turns)
    androidx.compose.runtime.LaunchedEffect(act, conf) {
        repeat(12) { val n = read(); if (n != null && !n.contentEquals(c)) c = n; kotlinx.coroutines.delay(80) }
    }
    return c?.takeIf { it.any { r -> r > 0f } }
}

/** How tall the phone's own buttons (Back, Home, Recents, or the gesture bar) are at the bottom of the screen, so what
 *  can be tapped stays above them. Read from the activity's window: in a dialog drawn edge to edge the insets can come
 *  through as nothing. */
@Composable
fun navBarBottom(): androidx.compose.ui.unit.Dp {
    val d = androidx.compose.ui.platform.LocalDensity.current
    val act = currentActivity() as? android.app.Activity
    val px = act?.window?.decorView?.rootWindowInsets?.let { wi ->
        if (android.os.Build.VERSION.SDK_INT >= 30) wi.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom
        else @Suppress("DEPRECATION") wi.systemWindowInsetBottom
    } ?: 0
    return with(d) { px.toDp() }
}

/** (blocking) A song clip ([org.omarchy.music.ClipRules]) made with the phone's own coders: the card as a video with the
 *  song's sound from startSecs for secs, kept where sharing reads it from. Throws, with why in words. */
fun makeClip(card: ImageBitmap, bar: org.omarchy.music.ClipRules.Bar?, source: String, startSecs: Double, secs: Double, name: String, frames: ClipFrames? = null): java.io.File {
    val dir = java.io.File(Music.ctx.cacheDir, "shared").apply { mkdirs(); listFiles()?.forEach { it.delete() } }   // only the latest one is kept
    val out = java.io.File(dir, "$name.mp4")
    if (frames != null) org.omarchy.music.ClipMaker.makeMoving(frames.w, frames.h, frames.fps, frames.bits, { plainBitmap(frames.frame(it)) }, source, startSecs, secs, out)
    else org.omarchy.music.ClipMaker.make(plainBitmap(card), bar, source, startSecs, secs, out)
    return out
}

/** (blocking) What a clip's song sounds like at each of its pictures ([org.omarchy.music.Spectrum.levels]): for the card's visualizer. */
fun clipLevels(source: String, startSecs: Double, secs: Double, fps: Int): List<FloatArray>? = org.omarchy.music.ClipMaker.levels(source, startSecs, secs, fps)

/** A clip saved to the phone: Movies › Radon Player (in the Gallery and Photos). */
@Volatile private var clipSavedFrom: Pair<String, Long>? = null
fun saveClip(f: java.io.File): Boolean = runCatching {
    // (8.3) the same clip saved already while its box is open: not saved a second time
    val same = f.absolutePath to f.lastModified()
    if (clipSavedFrom == same) return true
    val cr = Music.ctx.contentResolver
    if (android.os.Build.VERSION.SDK_INT >= 29) {
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Video.Media.DISPLAY_NAME, f.name)
            put(android.provider.MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(android.provider.MediaStore.Video.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_MOVIES + "/Radon Player")
            put(android.provider.MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = cr.insert(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val ok = cr.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) }; true } ?: false
        if (!ok) { cr.delete(uri, null, null); return false }
        cr.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
    } else {
        @Suppress("DEPRECATION")
        val dir = java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES), "Radon Player").apply { mkdirs() }
        val to = java.io.File(dir, f.name)
        f.copyTo(to, overwrite = true)
        android.media.MediaScannerConnection.scanFile(Music.ctx, arrayOf(to.path), arrayOf("video/mp4"), null)
    }
    clipSavedFrom = same
    true
}.getOrDefault(false)

fun savedClipNote(): String = "Saved to your Gallery (Movies › Radon Player)"

/** Size of everything changed: the phone's screen is made again at the new size (MainActivity says how). */
var remakeScreen: (() -> Unit)? = null
fun uiSizeChanged() { remakeScreen?.invoke() }

/** Send the clip to pkg (Instagram, Facebook), or to the app you pick in Android's share sheet. */
fun shareClip(f: java.io.File, name: String, pkg: String? = null): Boolean = runCatching {
    val ctx = Music.ctx
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("video/mp4").putExtra(android.content.Intent.EXTRA_STREAM, uri)
        .putExtra(android.content.Intent.EXTRA_TEXT, org.omarchy.music.ShareLink.WORDS)   // the website, to tap (where the app takes words)
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(name, uri)
    ctx.startActivity((if (pkg != null) send.setPackage(pkg) else android.content.Intent.createChooser(send, "Share"))
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}.getOrDefault(false)

/** (blocking) Lyrics, Cards, and Clips: what is in Pictures › Radon Player and Movies › Radon Player, newest first.
 *  Android shows the app what it saved itself; with All files access (Settings) also what an earlier install saved. */
fun savedShares(): List<SavedShare> {
    val cr = Music.ctx.contentResolver
    val out = ArrayList<SavedShare>()
    fun look(base: android.net.Uri, dir: String, video: Boolean) = runCatching {
        val where = if (android.os.Build.VERSION.SDK_INT >= 29) "relative_path LIKE ?" else "_data LIKE ?"
        val arg = if (android.os.Build.VERSION.SDK_INT >= 29) "$dir/Radon Player/%" else "%/$dir/Radon Player/%"
        cr.query(base, arrayOf("_id", "_display_name", "date_added"), where, arrayOf(arg), null)?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                out.add(SavedShare(name, android.content.ContentUris.withAppendedId(base, c.getLong(0)).toString(), video, c.getLong(2) * 1000L))
            }
        }
    }
    look(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, android.os.Environment.DIRECTORY_PICTURES, false)
    look(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, android.os.Environment.DIRECTORY_MOVIES, true)
    return out.sortedByDescending { it.at }
}

/** (blocking) A saved card or clip as a small picture, about px tall (a clip: one of its frames), or null. */
fun savedSharePicture(s: SavedShare, px: Int): ImageBitmap? = runCatching {
    val cr = Music.ctx.contentResolver
    val uri = android.net.Uri.parse(s.ref)
    if (android.os.Build.VERSION.SDK_INT >= 29) return@runCatching cr.loadThumbnail(uri, android.util.Size(px * 9 / 16, px), null).asImageBitmap()
    if (s.video) {
        val r = android.media.MediaMetadataRetriever()
        try { r.setDataSource(Music.ctx, uri); r.getFrameAtTime(500_000L)?.asImageBitmap() } finally { r.release() }
    } else {
        val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = (1920 / px.coerceAtLeast(1)).coerceAtLeast(1) }
        cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }?.asImageBitmap()
    }
}.getOrNull()

/** A saved card or clip to another app (Android's share sheet). */
fun shareSaved(s: SavedShare): Boolean = runCatching {
    val uri = android.net.Uri.parse(s.ref)
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType(if (s.video) "video/mp4" else "image/png")
        .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(s.name, uri)
    Music.ctx.startActivity(android.content.Intent.createChooser(send, "Share").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}.getOrDefault(false)

/** A saved card or clip opened in the phone's own viewer (Gallery, Photos). */
fun openSaved(s: SavedShare): Boolean = runCatching {
    Music.ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW)
        .setDataAndType(android.net.Uri.parse(s.ref), if (s.video) "video/mp4" else "image/png")
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}.getOrDefault(false)

/** (the phone has no folder window to show it in: Open shows it in the Gallery) */
const val SAVED_SHOW_IN_FOLDER = false
fun showSaved(s: SavedShare) {}
/** Where they are kept, in words. */
const val SAVED_PLACE = "your Gallery (Pictures › Radon Player and Movies › Radon Player)"

/** A font the app brings (BundledFonts), from its files in the app's assets: (path, whether it is the bold). */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
fun broughtFont(files: List<Pair<String, Boolean>>): androidx.compose.ui.text.font.FontFamily {
    val assets = Music.ctx.assets
    for ((path, _) in files) assets.open(path).close()   // (a file that isn't there: said now, not as a crash when text is drawn)
    return androidx.compose.ui.text.font.FontFamily(files.map { (path, bold) ->
        androidx.compose.ui.text.font.Font(path, assets, if (bold) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal) })
}

/** (8.4.3, the owner's) Settings › Permissions: every permission a feature of the app needs, whether it's allowed, and
 *  where to allow it. Android's own questions are put as the app starts; these are the same, to see at any time. */
fun appPermissions(): List<AppPerm> {
    val c = Music.ctx
    val sdk = android.os.Build.VERSION.SDK_INT
    val audio = if (sdk >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return buildList {
        add(AppPerm("Music and audio", "To see the songs on this phone", hasPermission(audio), "app", listOf(
            "My music, Albums, EPs, Singles, Artists, Genres and Folders: finding the songs in your music folders",
            "Playing your own files, and your copy of a song first wherever it turns up (playlists, radios, the DJ)",
            "Choose folders, Duplicates and Songs here twice",
            "Scan moods and Find lyrics: hearing and reading your songs",
            "Other device's songs: telling the PC which songs this phone has"), listOf(audio)))
        add(AppPerm("All files access", "To change your own songs' files, not only the app's downloads", Music.canWriteOwnFiles(), "allfiles", listOf(
            "The Tagger: a song's title, artist, album, genre, year and cover, written into your own files",
            "Moods in the files: Scan moods and Write moods into the files put them in, Remove all moods takes them out " +
                "(without it, only the app's downloads can be changed, and moods in your other files stay in them)",
            "Find lyrics and the lyrics editor: lyrics saved into your own files",
            "Covers in a song's folder (cover.jpg): shown, and put into the files",
            "Cut/Separate and Correct the length, on your own files",
            "The tidying tools: genres spelt more than one way, and the other fix-ups",
            "Queued edits (moods, lyrics, cuts): saved into your own files")))
        add(AppPerm("Microphone", "Nothing is ever recorded or kept", hasPermission(Perm.MIC), "app", listOf(
            "The visualizers (the Visualizer tab, behind Now playing and around the cover): Android lets an app see the " +
                "music it is playing only with this permission",
            "Speaking a search",
            "Answering the DJ out loud, for a few seconds after a beep, even with another app in front (a map, say)"), listOf(Perm.MIC)))
        if (sdk >= 33) add(AppPerm("Notifications", "The player outside the app", hasPermission(Perm.NOTIFY), "notifications", listOf(
            "The player in your notifications, with its buttons",
            "The player on the lock screen and in Android's media controls"), listOf(Perm.NOTIFY)))
        if (org.omarchy.music.BtActive.there) add(AppPerm("Nearby devices", "Only which Bluetooth devices are connected; never where you are",
            org.omarchy.music.BtActive.can, "app", listOf(
            "Ignore Bluetooth devices (Settings): when your car (or another device you picked) takes the sound, the music " +
                "goes back to your headphones",
            "Hands-free and speaking a search with that switch on: your headphones' microphone, not the car's"), listOf(Perm.NEARBY, Perm.NEARBY_SCAN)))
        if (sdk >= 34) add(AppPerm("Full-screen notifications", "Only for the lock screen player",
            runCatching { c.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent() }.getOrDefault(false), "fullscreen", listOf(
            "The lock screen player: Now playing over the lock screen when the screen turns on (its switch in Settings)")))
        if (sdk >= 26) add(AppPerm("Install unknown apps", "Only for the app's own updates",
            runCatching { c.packageManager.canRequestPackageInstalls() }.getOrDefault(false), "install", listOf(
            "Updates: installing a new version of Radon Player from inside the app (Settings › General › Update), without a browser")))
    }
}
