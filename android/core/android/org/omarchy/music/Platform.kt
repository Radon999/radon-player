package org.omarchy.music

import kotlinx.coroutines.launch

// The phone's side of what the shared code asks of the platform (the PC has its own, the same names).

/** Where the app keeps its files: the phone's app context. */
typealias Ctx = android.content.Context

/** A song's or picture's address read: a path, or a content:// address (Android's file picker, MediaStore). */
fun Ctx.openIn(uri: String): java.io.InputStream? =
    if (uri.startsWith("/")) java.io.File(uri).inputStream() else contentResolver.openInputStream(android.net.Uri.parse(uri))

/** Whether an address still opens: songs deleted by hand drop out. */
fun Ctx.uriExists(uri: String): Boolean = try {
    if (uri.startsWith("/")) java.io.File(uri).exists()
    else contentResolver.openFileDescriptor(android.net.Uri.parse(uri), "r")?.use { true } ?: false
} catch (_: Exception) {
    false
}

/** Whether an address is surely gone (its file isn't there): only that, never a moment's refusal (a permission, a
 *  busy provider), which made downloads drop out of the list though their files were still there. */
fun Ctx.uriMissing(uri: String): Boolean = try {
    if (uri.startsWith("/")) java.io.File(uri).let { f -> !f.exists() && f.parentFile?.canRead() == true }
    else contentResolver.openFileDescriptor(android.net.Uri.parse(uri), "r")?.use { false } ?: true
} catch (_: java.io.FileNotFoundException) {
    true
} catch (_: Exception) {
    false
}

/** (8.4.27) On mobile data (or another network that counts the data used): mood scans of streamed songs wait for Wi-Fi. */
fun Ctx.onMeteredNetwork(): Boolean = runCatching {
    (getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).isActiveNetworkMetered
}.getOrDefault(false)

/** A file deleted, by path or content:// address. */
fun Ctx.deleteUri(uri: String) {
    if (uri.startsWith("/")) java.io.File(uri).delete() else contentResolver.delete(android.net.Uri.parse(uri), null, null)
}

/** (blocking) A file of yours deleted for good, where Android lets the app do it by itself (All files access). False: it's
 *  still there, and Android has to ask you. */
fun removeOwnFile(ctx: Ctx, uri: String): Boolean {
    if (!canWriteOwnFiles(ctx)) return false
    if (uri.startsWith("/")) java.io.File(uri).delete() else ctx.contentResolver.delete(android.net.Uri.parse(uri), null, null)
    return ctx.uriMissing(uri)
}

fun logWarn(what: String, e: Throwable? = null) { android.util.Log.w("radon-player", what, e) }

/** The keys for Tidal, built in (BuildConfig, from tools/tidal-keys.sh). */
object Keys {
    val tidalId: String get() = BuildConfig.TIDAL_CLIENT_ID
    val tidalSecret: String get() = BuildConfig.TIDAL_CLIENT_SECRET
}

val appVersion: String get() = BuildConfig.VERSION_NAME

/** The app's lasting context (not an Activity's). */
fun appCtx(c: Ctx): Ctx = c.applicationContext

const val platformName = "android"
val deviceName: String get() = android.os.Build.MODEL
fun sdkAtLeast(n: Int) = android.os.Build.VERSION.SDK_INT >= n

/** How much room is left where music is kept (the phone's own storage), and how big it is, in bytes. (-1, 0): not known. */
fun diskSpace(folder: String): Pair<Long, Long> =
    runCatching { android.os.Environment.getExternalStorageDirectory().let { it.usableSpace to it.totalSpace } }.getOrDefault(-1L to 0L)

/** One name for a song file however it is addressed (its real path, or the phone's content:// address for it), to tell
 *  two addresses of the same file. */
fun fileKey(uri: String): String = runCatching { FileTags.pathOf(uri) }.getOrNull() ?: uri

/** Writing to an address: a path, or a content:// one (mode "wt": truncate). */
fun Ctx.openOut(uri: String, mode: String = "wt"): java.io.OutputStream? =
    if (uri.startsWith("/")) java.io.File(uri).outputStream() else contentResolver.openOutputStream(android.net.Uri.parse(uri), mode)

/** A content:// address's file name, as the picker or MediaStore says. */
fun Ctx.displayName(uri: String): String? = if (uri.startsWith("/")) java.io.File(uri).name else runCatching {
    contentResolver.query(android.net.Uri.parse(uri), arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
}.getOrNull()

fun Ctx.mimeOf(uri: String): String? = contentResolver.getType(android.net.Uri.parse(uri))

/** (type, size in bytes) of a song on the phone, as MediaStore says. */
fun Ctx.typeAndSize(uri: String): Pair<String, Long>? = contentResolver.query(android.net.Uri.parse(uri),
    arrayOf(android.provider.MediaStore.Audio.Media.MIME_TYPE, android.provider.MediaStore.Audio.Media.SIZE), null, null, null)?.use { c ->
    if (!c.moveToFirst()) null else (c.getString(0) ?: "") to c.getLong(1)
}

/** The folder (as "Music/Playlists") of a file picked in Android's picker, for paths relative to it; "" if unknown. */
fun Ctx.folderOf(uri: String): String {
    val u = android.net.Uri.parse(uri)
    val docId = runCatching { android.provider.DocumentsContract.getDocumentId(u) }.getOrNull() ?: ""
    return if (u.authority == "com.android.externalstorage.documents") docId.substringAfter(':').substringBeforeLast('/', "") else ""
}

/** A new song file in the phone's music (MediaStore: Music/…), written by write; its content:// address. */
fun Ctx.newMusicFile(name: String, where: String, write: (java.io.OutputStream) -> Unit): String {
    val cr = contentResolver
    val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name); put(android.provider.MediaStore.MediaColumns.MIME_TYPE, when (name.substringAfterLast('.').lowercase()) {
            "mp3" -> "audio/mpeg"; "m4a" -> "audio/mp4"; "webm" -> "audio/webm"; "opus", "ogg" -> "audio/ogg"; else -> "audio/flac" }); put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, where); put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = cr.insert(android.provider.MediaStore.Audio.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: error("couldn't make $name in Music/")
    try {
        cr.openOutputStream(uri)!!.buffered().use(write)
        cr.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    } catch (e: Exception) {
        cr.delete(uri, null, null)
        throw e
    }
    return uri.toString()
}

fun notificationsOn(ctx: Ctx): Boolean = androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()

/** Whether the app may write into your own files too (Android 11 and up: All files access). */
fun canWriteOwnFiles(ctx: Ctx) = !sdkAtLeast(30) || android.os.Environment.isExternalStorageManager()

/** The file the switches (Prefs) live in, for backups. */
fun prefsFile(ctx: Ctx, name: String) = java.io.File(ctx.applicationInfo.dataDir, "shared_prefs/$name.xml")

/** Close application (the ☰ menu): the music stopped, everything saved, the app's screens taken off the recents, its
 *  playback service stopped, then the app itself ended: nothing of it is left in the background. */
fun quitApp() {
    runCatching { if (!Music.paused) Music.togglePause() }
    runCatching { Music.saveStateNow() }
    val ctx = Music.ctx
    runCatching { (ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager).appTasks.forEach { it.finishAndRemoveTask() } }
    runCatching { ctx.stopService(android.content.Intent().setClassName(ctx, "org.omarchy.music.MusicService")) }
    // (a moment for the pause and the save to land, and the notification to go)
    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 700)
}

/** After a restore: the app's screens close. */
fun closeApp(activity: Any?) { (activity as? android.app.Activity)?.finishAffinity() }

/** Outputs coming and going (headphones, Bluetooth, USB): run changed. */
fun watchOutputs(ctx: Ctx, changed0: () -> Unit) {
    // Ignore Bluetooth devices looks first, so the EQ that follows sees where the music really plays
    val changed = {
        val was = runCatching { Music.outputNow.key }.getOrDefault("")
        runCatching { BtRoute.check() }; changed0()
        // The music is on another output now: said, so the sound is started again there (see MusicService)
        val now = runCatching { Music.outputNow.key }.getOrDefault("")
        if (was.isNotEmpty() && now != was) runCatching { Outputs.onMoved?.invoke() }
    }
    // Android Auto coming and going (wired or wireless): it says so with a broadcast, and its state is asked for
    Outputs.carProjecting = Outputs.projecting(ctx)
    runCatching { AutoHint.projecting(Outputs.carProjecting) }   // (8.4.24) Android Auto not listing the app: said
    runCatching { BtRoute.check() }
    androidx.core.content.ContextCompat.registerReceiver(ctx, object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: android.content.Intent) {
            val now = Outputs.projecting(ctx)
            if (now != Outputs.carProjecting) { Outputs.carProjecting = now; changed(); runCatching { AutoHint.projecting(now) } }
        }
    }, android.content.IntentFilter("androidx.car.app.connection.action.CAR_CONNECTION_UPDATED"),
        androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
    (ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager).registerAudioDeviceCallback(
        object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out android.media.AudioDeviceInfo>) { Outputs.carProjecting = Outputs.projecting(ctx); changed() }
            override fun onAudioDevicesRemoved(removed: Array<out android.media.AudioDeviceInfo>) { Outputs.carProjecting = Outputs.projecting(ctx); changed() }
        }, android.os.Handler(android.os.Looper.getMainLooper()))
    // The music moving between two outputs that both stay connected (headphones to the car, Ignore Bluetooth devices
    // turned off, Android switching by itself) adds and removes nothing, so Android says nothing: looked at every few
    // seconds while music plays, so the output's own EQ (its default preset) comes in at once, not at the next change
    // of devices, minutes later
    val h = android.os.Handler(android.os.Looper.getMainLooper())
    h.postDelayed(object : Runnable {
        override fun run() {
            val playing = runCatching { !Music.paused }.getOrDefault(false)
            if (playing) runCatching { if (Outputs.now(ctx).key != Music.outputNow.key) changed() }
            h.postDelayed(this, if (playing) 2500L else 15_000L)
        }
    }, 2500L)
}

private val HEADPHONE_TYPES = setOf(android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, android.media.AudioDeviceInfo.TYPE_BLE_HEADSET,
    android.media.AudioDeviceInfo.TYPE_USB_HEADSET, android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET, android.media.AudioDeviceInfo.TYPE_USB_DEVICE)

/** The headphones the sound goes to now (Bluetooth, USB, wired) by name, else "". */
fun headphonesName(ctx: Ctx): String {
    val am = ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
    val outs = am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).filter { it.type in HEADPHONE_TYPES }
    val d = outs.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET }
        ?: outs.firstOrNull()
    return d?.let { it.productName?.toString()?.takeIf { n -> n.isNotBlank() && n != deviceName } ?: if (
        it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET) "Wired headphones" else "" } ?: ""
}

fun xmlParser(): org.xmlpull.v1.XmlPullParser = android.util.Xml.newPullParser()

/** Picture bytes as a JPEG; null if they aren't a picture. */
fun toJpeg(b: ByteArray): ByteArray? {
    val bmp = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) ?: return null
    return java.io.ByteArrayOutputStream().also { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
}

/** Picture bytes as a JPEG of px across at most, with nothing in it but the picture; null if they aren't one. A big
 *  cover is never opened at its full size (it would take a hundred times the memory). */
fun smallJpeg(b: ByteArray, px: Int): ByteArray? = runCatching {
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, o)
    val side = maxOf(o.outWidth, o.outHeight)
    if (side <= 0) return null
    var step = 1
    while (side / (step * 2) >= px) step *= 2
    val bmp = android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = step }) ?: return null
    val k = minOf(1f, px.toFloat() / maxOf(bmp.width, bmp.height))
    val out = if (k >= 1f) bmp else android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt().coerceAtLeast(1), (bmp.height * k).toInt().coerceAtLeast(1), true)
    val bytes = java.io.ByteArrayOutputStream().also { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
    if (out !== bmp) out.recycle()
    bmp.recycle()
    bytes
}.getOrNull()

/** The folder a song of yours is in, as files (null when its real place isn't known): for the cover beside it. */
fun songFolder(uri: String): java.io.File? = FileTags.pathOf(uri)?.let { java.io.File(it).parentFile }

/** A song file's own cover, or null: Android's reader (FLAC, MP3, M4A), else the ID3 tag a WAV or a raw AAC (.aac) file
 *  carries, which it skips. */
fun embeddedPicture(ctx: Ctx, uri: String): ByteArray? {
    val r = android.media.MediaMetadataRetriever()
    val own = try { runCatching { r.setDataSource(ctx, android.net.Uri.parse(uri)); r.embeddedPicture }.getOrNull() } finally { r.release() }
    return own ?: runCatching { ctx.openIn(uri)?.buffered()?.use { EmbeddedArt.picture(it) } }.getOrNull()
        ?: runCatching { FileTags.pathOf(uri)?.let { MoreTags.picture(java.io.File(it)) } }.getOrNull()   // Opus
}

/** Desktops on this network with the remote on (they announce _omarchy-music._tcp): found(name, address). Looked for
 *  while the app is on the screen (they're only shown there, when pairing); away from it the looking stops, as it keeps
 *  Wi-Fi busy, and starts again the moment the app is back. Those found stay found. */
fun discoverDesktops(ctx: Ctx, found: (String, String) -> Unit) {
    val nsd = ctx.getSystemService(android.net.nsd.NsdManager::class.java) ?: return
    var looking: android.net.nsd.NsdManager.DiscoveryListener? = null
    fun start() {
        if (looking != null) return
        val l = object : android.net.nsd.NsdManager.DiscoveryListener {
            override fun onServiceFound(info: android.net.nsd.NsdServiceInfo) {
                @Suppress("DEPRECATION")
                nsd.resolveService(info, object : android.net.nsd.NsdManager.ResolveListener {
                    override fun onResolveFailed(i: android.net.nsd.NsdServiceInfo, code: Int) {}
                    override fun onServiceResolved(i: android.net.nsd.NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        found(i.serviceName, "${i.host.hostAddress}:${i.port}")
                    }
                })
            }
            override fun onServiceLost(info: android.net.nsd.NsdServiceInfo) {}
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, code: Int) {}
            override fun onStopDiscoveryFailed(type: String, code: Int) {}
        }
        looking = l
        runCatching { nsd.discoverServices("_omarchy-music._tcp", android.net.nsd.NsdManager.PROTOCOL_DNS_SD, l) }
    }
    fun stop() {
        val l = looking ?: return
        looking = null
        runCatching { nsd.stopServiceDiscovery(l) }   // (one that never started says so: nothing to stop)
    }
    Music.scope.launch { AppVisible.flow.collect { shown -> if (shown) start() else stop() } }
}

/** A picture that needs a login header: what the picture loader (Coil) takes. */
fun imageWithAuth(ctx: Ctx, url: String, auth: String): Any =
    coil.request.ImageRequest.Builder(ctx).data(url).addHeader("Authorization", auth).build()

/** The switches' storage: Android's shared preferences. */
class PrefsStore(ctx: Ctx, name: String) {
    private val sp = ctx.getSharedPreferences(name, android.content.Context.MODE_PRIVATE)
    fun load(): Map<String, Any> = sp.all.filterValues { it != null }.mapValues { it.value!! }
    private fun edit(key: String, v: Any) = sp.edit().apply {
        when (v) { is Boolean -> putBoolean(key, v); is Float -> putFloat(key, v); is String -> putString(key, v) }
    }
    fun put(key: String, v: Any) { edit(key, v).apply() }
    /** Written before this returns: whether it was. */
    fun putNow(key: String, v: Any): Boolean = edit(key, v).commit()
    fun remove(key: String) { sp.edit().remove(key).apply() }
}

/** The bits of a PCM encoding (media3's C.ENCODING_PCM_…). */
fun pcmBits(e: Int) = when (e) {
    androidx.media3.common.C.ENCODING_PCM_16BIT -> 16
    androidx.media3.common.C.ENCODING_PCM_24BIT -> 24
    androidx.media3.common.C.ENCODING_PCM_32BIT, androidx.media3.common.C.ENCODING_PCM_FLOAT -> 32
    else -> 0
}

/** The PC's phone-remote server: the phone is the remote, not the one played. */
object RemoteHost {
    val supported = false
    val running = false
    val code = ""
    val phones = emptyMap<String, String>()
    fun setOn(on: Boolean) {}
    fun forget(token: String) {}
    fun addresses(): List<PairAddressRules.Address> = emptyList()
}

/** Starting with the computer is the PC's. */
/** Drawing the window without the graphics card: a Linux PC's setting (see the PC's side); nothing on the phone. */
object SoftwareDrawing {
    val supported = false
    fun isOn() = false
    fun set(on: Boolean) = false
}

object Startup {
    val supported = false
    val system = ""
    fun isOn() = false
    fun set(on: Boolean) = false
}

/** MP3 320 kbps downloads: the phone has no MP3 encoder, so it saves Tidal's own 320 kbps (AAC, in .m4a) instead. */
const val CAN_MP3 = false
fun flacToMp3(flac: java.io.File, mp3: java.io.File): Boolean = false
