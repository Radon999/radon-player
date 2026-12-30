package org.omarchy.music

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** The DJ's voice on the phone: ElevenLabs first when you've pasted your own API key (DjVoices; it spends your
 *  ElevenLabs credits), then the PC's natural voice, Kokoro (Kokoro-82M, Apache-2.0, the same "af_heart" voice), run
 *  on the phone by sherpa-onnx once you've fetched it (about 130 MB, once), else Android's text-to-speech with the most
 *  natural English voice installed. */
object Voice {
    /** Why the natural voice last failed ("" when it last worked). */
    var lastError by androidx.compose.runtime.mutableStateOf("")

    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    private val waiting = ArrayList<Pair<String, () -> Unit>>()
    private val done = HashMap<String, () -> Unit>()
    private val starts = HashMap<String, () -> Unit>()
    private var n = 0

    val canSpeak get() = true

    /** Bit-perfect with the app streaming straight to a USB DAC (UsbDirect, set up by the app): Android can't play
     *  through the DAC then, so the voice went nowhere (and the DJ never finished). While dacOn, every voice is made
     *  into samples and handed to dac (samples, rate, channels, still wanted) to be heard through the DAC. */
    @Volatile var dac: ((FloatArray, Int, Int, () -> Boolean) -> Boolean)? = null
    @Volatile var dacOn: () -> Boolean = { false }
    /** The rate the DAC is playing at now (0: not known). */
    @Volatile var dacRate: () -> Int = { 0 }
    /** How the line went to the DAC (UsbDirect.lastSpeak), for the note below. */
    @Volatile var dacReport: () -> String = { "" }
    /** (9.2.1) The phone's volume is back after the listening: the DAC's is set from it at once. */
    @Volatile var volumeBack: () -> Unit = {}
    /** The app has the phone's sounds muted to listen ([quietRecognizer]). */
    @Volatile var quieted = false
        private set
    /** The PC's bit-perfect output lent to the voice for a moment; never on the phone, where the voice goes to the DAC. */
    const val outputLent = false
    private var dacNotes = 0
    /** How loud the voice is (the DJ's Voice settings): 1 as it's made. */
    private fun gain() = VoiceVolume.clamp(Prefs.num(VoiceVolume.KEY, 1f))

    /** With bit-perfect on, the first few lines each leave a note in Settings › Details (Sound lately) saying how they
     *  went to the DAC, so a voice that isn't heard can be told apart (sent but not heard, or never sent and why). */
    private fun dacNote(how: String, sent: Boolean) {
        if (!Music.bitPerfect || dacNotes >= 4) return
        dacNotes++
        SoundLog.note("DJ voice with bit-perfect ($how): " + (if (sent) "through the DAC · ${dacReport()}" else
            "not through the DAC (${if (dacOn()) dacReport() else "the DAC isn't the app's now"}): Android's way"))
    }

    /** (blocking) A sound file (MP3, WAV) as float samples: (samples, rate, channels), or null. */
    private fun decode(path: String): Triple<FloatArray, Int, Int>? = runCatching {
        val ex = android.media.MediaExtractor(); ex.setDataSource(path)
        val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(android.media.MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            ?: run { ex.release(); return@runCatching null }
        ex.selectTrack(track)
        val fmt = ex.getTrackFormat(track)
        var rate = fmt.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
        var ch = fmt.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)
        val codec = android.media.MediaCodec.createDecoderByType(fmt.getString(android.media.MediaFormat.KEY_MIME)!!)
        codec.configure(fmt, null, null, 0); codec.start()
        val out = java.io.ByteArrayOutputStream()
        var float = false
        val info = android.media.MediaCodec.BufferInfo()
        var inDone = false; var outDone = false
        while (!outDone) {
            if (!inDone) {
                val i = codec.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val n = ex.readSampleData(codec.getInputBuffer(i)!!, 0)
                    if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                    else { codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                }
            }
            val o = codec.dequeueOutputBuffer(info, 10_000)
            if (o == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val f = codec.outputFormat
                rate = f.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE); ch = f.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)
                float = f.containsKey(android.media.MediaFormat.KEY_PCM_ENCODING) &&
                    f.getInteger(android.media.MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT
            } else if (o >= 0) {
                val b = codec.getOutputBuffer(o)!!
                val bytes = ByteArray(info.size); b.position(info.offset); b.get(bytes); out.write(bytes)
                codec.releaseOutputBuffer(o, false)
                if (info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
            }
        }
        codec.stop(); codec.release(); ex.release()
        val bb = java.nio.ByteBuffer.wrap(out.toByteArray()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        val samples = if (float) FloatArray(bb.remaining() / 4) { bb.float } else FloatArray(bb.remaining() / 2) { bb.short / 32768f }
        Triple(samples, rate, ch)
    }.getOrNull()

    /** (blocking) A voice file heard through the DAC; false when it couldn't be (then Android's way). */
    private fun dacFile(path: String, mine: Long): Boolean {
        val (s, rate, ch) = decode(path) ?: return false
        return dac?.invoke(VoiceVolume.apply(s, gain()), rate, ch) { turn == mine } == true
    }

    // ---- Pocket TTS (Kyutai's, CC BY 4.0), through sherpa-onnx (Apache-2.0): the voice the PC uses ----
    // (Before 3.3 it was Kokoro, in "dj-voice-kokoro": deleted once this one is in.)
    private const val MODEL_URL = DjVoices.POCKET_URL
    private const val MODEL_DIR = DjVoices.POCKET_DIR
    private val dir get() = java.io.File(Music.ctx.filesDir, "dj-voice-pocket")
    private val modelDir get() = java.io.File(dir, MODEL_DIR)
    private fun modelReady() = DjVoices.pocketReady(modelDir)
    private var naturalOk by androidx.compose.runtime.mutableStateOf(false)

    /** The natural voice isn't on the phone yet (it can be fetched). */
    val needsNatural get() = !naturalOk && !modelReady()
    val hasNatural get() = naturalOk || modelReady()
    const val naturalSize = DjVoices.POCKET_SIZE

    /** The phone: which voice the DJ uses once the natural one is here (on, the default: the natural one; off: the
     *  phone's own Google voice). */
    const val USE_NATURAL = "dj_use_natural"
    private var naturalOn by androidx.compose.runtime.mutableStateOf(Prefs.on(USE_NATURAL, true))
    val useNatural: Boolean get() = naturalOn
    fun setUseNatural(on: Boolean) { Prefs.set(USE_NATURAL, on); naturalOn = on }
    /** Can choose between the two (the natural voice is on the phone). */
    val canChoose get() = hasNatural

    /** Deletes the natural voice (its own folder only), back to the phone's voice. */
    fun removeNatural() {
        runCatching { kokoro?.release() }; kokoro = null
        dir.deleteRecursively(); naturalOk = false; like = null
    }

    /** (blocking) Fetch the natural voice (the PC's Kokoro voice, made smaller for phones) and unpack it. */
    fun getNatural(progress: (String) -> Unit) {
        dir.mkdirs()
        val zip = java.io.File(dir, "pocket.tar.bz2")
        val c = java.net.URL(MODEL_URL).openConnection() as java.net.HttpURLConnection
        c.instanceFollowRedirects = true; c.connectTimeout = 20_000; c.readTimeout = 60_000
        c.setRequestProperty("User-Agent", "RadonPlayer")
        if (c.responseCode !in 200..299) error("the download failed (${c.responseCode})")
        val total = c.contentLengthLong
        c.inputStream.use { ins -> zip.outputStream().use { out ->
            val buf = ByteArray(1 shl 16); var got = 0L; var shown = -1L
            while (true) {
                val k = ins.read(buf); if (k < 0) break
                out.write(buf, 0, k); got += k
                val pct = if (total > 0) got * 100 / total else got / 5_000_000
                if (pct != shown) { shown = pct; progress(if (total > 0) "Getting the voice… $pct%" else "Getting the voice… ${got / 1_000_000} MB") }
            }
        } }
        progress("Unpacking the voice… (a minute or two)")
        modelDir.deleteRecursively()
        try {
            org.apache.commons.compress.archivers.tar.TarArchiveInputStream(
                org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream(zip.inputStream().buffered(1 shl 16))).use { tar ->
                val root = dir.canonicalPath + java.io.File.separator
                while (true) {
                    val e = tar.nextEntry ?: break
                    val f = java.io.File(dir, e.name)
                    if (!f.canonicalPath.startsWith(root)) continue   // nothing outside the voice's own folder
                    if (e.isDirectory) { f.mkdirs(); continue }
                    f.parentFile?.mkdirs()
                    f.outputStream().use { tar.copyTo(it) }
                }
            }
        } finally { zip.delete() }
        if (!modelReady()) error("The voice didn't unpack")
        naturalOk = true
        // The voice from before (Kokoro, about 130 MB): the app's own folder of it, and nothing else
        runCatching { java.io.File(Music.ctx.filesDir, "dj-voice-kokoro").takeIf { it.isDirectory }?.deleteRecursively() }
    }

    @Volatile private var kokoro: com.k2fsa.sherpa.onnx.OfflineTts? = null
    @Volatile private var track: android.media.AudioTrack? = null

    /** The recording the voice is modelled on (its samples and their rate), read once. */
    @Volatile private var like: Pair<FloatArray, Int>? = null
    private fun voiceLike(): Pair<FloatArray, Int> = like
        ?: (wavSamples(java.io.File(modelDir, DjVoices.POCKET_VOICE).readBytes()) ?: error("The voice's recording couldn't be read")).also { like = it }

    private fun engine(): com.k2fsa.sherpa.onnx.OfflineTts {
        kokoro?.let { return it }
        fun p(name: String) = java.io.File(modelDir, name).path
        // Two threads: with four, a four-core processor made speech half as fast (docs/rebuild/TTS_ENGINES.md)
        val cfg = com.k2fsa.sherpa.onnx.OfflineTtsConfig(model = com.k2fsa.sherpa.onnx.OfflineTtsModelConfig(
            pocket = com.k2fsa.sherpa.onnx.OfflineTtsPocketModelConfig(lmFlow = p(DjVoices.POCKET_LM_FLOW), lmMain = p(DjVoices.POCKET_LM_MAIN),
                encoder = p(DjVoices.POCKET_ENCODER), decoder = p(DjVoices.POCKET_DECODER), textConditioner = p(DjVoices.POCKET_TEXT),
                vocabJson = p(DjVoices.POCKET_VOCAB), tokenScoresJson = p(DjVoices.POCKET_SCORES)),
            numThreads = 2, provider = "cpu"))
        return com.k2fsa.sherpa.onnx.OfflineTts(null, cfg).also { kokoro = it }
    }

    // ---- lines made ahead (the next set's, while this one plays), so the DJ talks straight away ----
    private val ahead = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<Any?>>()
    // Kokoro makes one line at a time, on a thread of its own: a line to be said now goes ahead of every line being
    // made ahead (the sets made ahead each have one), so the DJ never waits behind lines for later
    private class Job(val text: String, val now: Boolean, val seq: Long, val f: java.util.concurrent.CompletableFuture<Any?>)
    private val jobs = java.util.concurrent.PriorityBlockingQueue<Job>(16, compareBy<Job>({ if (it.now) 0 else 1 }, { it.seq }))
    private val jobSeq = java.util.concurrent.atomic.AtomicLong()
    private val maker by lazy {
        Thread {
            while (true) {
                val j = runCatching { jobs.take() }.getOrNull() ?: continue
                if (j.f.isDone) continue   // said already (or let go)
                j.f.complete(runCatching { makeNatural0(j.text) }.getOrNull())
            }
        }.apply { isDaemon = true; priority = Thread.NORM_PRIORITY; start() }
    }
    private fun queue(text: String, now: Boolean, f: java.util.concurrent.CompletableFuture<Any?>) {
        maker; jobs.add(Job(text, now, jobSeq.incrementAndGet(), f))
    }

    /** (blocking) Kokoro's sound for a line, said now (ahead of the lines being made ahead), or null. */
    private fun makeNatural(text: String): com.k2fsa.sherpa.onnx.GeneratedAudio? {
        val f = java.util.concurrent.CompletableFuture<Any?>()
        queue(text, true, f)
        return runCatching { f.get(90, java.util.concurrent.TimeUnit.SECONDS) }.getOrNull() as? com.k2fsa.sherpa.onnx.GeneratedAudio
    }

    private fun makeNatural0(text: String): com.k2fsa.sherpa.onnx.GeneratedAudio? {
        val plain = DjVoices.plain(text)
        if (plain.isEmpty()) return null
        val ref = voiceLike()
        return engine().generateWithConfig(plain, com.k2fsa.sherpa.onnx.GenerationConfig(referenceAudio = ref.first,
            referenceSampleRate = ref.second, numSteps = DjVoices.POCKET_STEPS))
    }

    /** Make a line the DJ is about to say (the next set's) now, in the background: when its turn comes it's said at
     *  once, with no wait for the voice. Only the natural voice and ElevenLabs take time to make; the phone's own voice
     *  is instant. The last eight are kept. */
    fun prepare(text: String) {
        if (text.isBlank() || ahead.containsKey(text)) return
        val elevenOn = DjVoices.elevenOn
        if (!elevenOn && !(hasNatural && useNatural)) return
        val f = java.util.concurrent.CompletableFuture<Any?>()
        if (ahead.size >= 8) ahead.keys.firstOrNull()?.let { ahead.remove(it) }
        ahead[text] = f
        if (!elevenOn) { queue(text, false, f); return }
        Thread {
            f.complete(runCatching { DjVoices.eleven(text, "mp3_44100_128") }.getOrNull())
        }.apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }.start()
    }

    /** (blocking) A line made ahead: waits for it if it's still being made. Null when it wasn't (or failed). */
    private fun madeAhead(text: String): Any? = ahead.remove(text)?.let { f ->
        if (!f.isDone && !DjVoices.elevenOn) queue(text, true, f)   // still waiting its turn: made next
        runCatching { f.get(90, java.util.concurrent.TimeUnit.SECONDS) }.getOrNull()
    }

    /** Run on the main thread, waited for (at most a second): the music turned down just as the voice begins. */
    private fun began(cb: () -> Unit) {
        val l = java.util.concurrent.CountDownLatch(1)
        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { runCatching(cb); l.countDown() }
        runCatching { l.await(1, java.util.concurrent.TimeUnit.SECONDS) }
    }
    @Volatile private var onStart: () -> Unit = {}

    /** (blocking) text said by Kokoro; false if it couldn't (or was hushed). */
    private fun sayNatural(text: String, mine: Long): Boolean = runCatching {
        val audio = (madeAhead(text) as? com.k2fsa.sherpa.onnx.GeneratedAudio) ?: makeNatural(text) ?: return@runCatching false
        if (turn != mine) return@runCatching true
        if (audio.samples.isEmpty()) error("it made no sound")
        // Made ready to be heard next to the music (DjVoiceProcessor), at the rate it'll be heard at: the DAC's when
        // it goes through the DAC (so nothing there has to change its rate), else the phone's own
        val rate = (if (dacOn()) dacRate() else android.media.AudioTrack.getNativeOutputSampleRate(android.media.AudioManager.STREAM_MUSIC))
            .takeIf { it in 8000..768000 } ?: 48000
        val samples = VoiceVolume.apply(DjVoiceProcessor.process(audio.samples, audio.sampleRate, rate), gain())
        began(onStart)
        if (turn != mine) return@runCatching true
        if (dacOn() && dac?.invoke(samples, rate, 1) { turn == mine } == true) { dacNote("natural voice", true); lastError = ""; return@runCatching true }
        dacNote("natural voice", false)
        val t = android.media.AudioTrack.Builder()
            .setAudioAttributes(BtRoute.voice(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)).build())
            .setAudioFormat(android.media.AudioFormat.Builder().setEncoding(android.media.AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(rate).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(android.media.AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(android.media.AudioTrack.getMinBufferSize(rate, android.media.AudioFormat.CHANNEL_OUT_MONO,
                android.media.AudioFormat.ENCODING_PCM_FLOAT), rate * 4 / 4)).build()
        BtRoute.voiceDevice()?.let { runCatching { t.setPreferredDevice(it) } }
        track = t
        try {
            t.play()
            var i = 0
            while (i < samples.size && turn == mine) {
                val k = minOf(4096, samples.size - i)
                t.write(samples, i, k, android.media.AudioTrack.WRITE_BLOCKING); i += k
            }
            // What's still in its buffer, then done
            if (turn == mine) Thread.sleep(((android.media.AudioTrack.getMinBufferSize(rate, android.media.AudioFormat.CHANNEL_OUT_MONO,
                android.media.AudioFormat.ENCODING_PCM_FLOAT) / 4) * 1000L / rate).coerceIn(50, 600))
        } finally { runCatching { t.stop(); t.release() }; if (track === t) track = null }
        lastError = ""
        true
    }.getOrElse { e ->
        lastError = "${e.javaClass.simpleName}: ${e.message ?: ""}".take(300)
        false
    }

    // ---- ElevenLabs ----
    @Volatile private var turn = 0L
    @Volatile private var player: android.media.MediaPlayer? = null
    @Volatile private var elevenToldAt = 0.0

    /** (on a background thread) text said by ElevenLabs; else (it couldn't) by the phone's own voice. */
    private fun sayEleven(text: String, mine: Long, onDone: () -> Unit) {
        Thread {
            val mp3 = runCatching { (madeAhead(text) as? ByteArray) ?: DjVoices.eleven(text, "mp3_44100_128") }.onFailure { e ->
                if (now() - elevenToldAt > 600) { elevenToldAt = now(); Music.toast("ElevenLabs voice: ${e.message?.take(80)}. Using the phone's voice.") }
            }.getOrNull()
            // Through the DAC (bit-perfect straight to it): decoded here and heard there
            if (mp3 != null && turn == mine && dacOn()) {
                val f = java.io.File(Music.ctx.cacheDir, "dj-line-dac.mp3")
                val ok = runCatching { f.writeBytes(mp3); began(onStart); turn == mine && dacFile(f.path, mine) }.getOrDefault(false)
                dacNote("ElevenLabs", ok)
                if (ok) { Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { onDone() }; return@Thread }
            } else if (mp3 != null) dacNote("ElevenLabs", false)
            Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
                if (turn != mine) { onDone(); return@launch }   // hushed (or another line began) while it came: nothing to say
                if (mp3 == null) { sayTts(text, onDone); return@launch }
                val ok = runCatching {
                    val f = java.io.File(Music.ctx.cacheDir, "dj-line.mp3")
                    f.writeBytes(mp3)
                    val mp = android.media.MediaPlayer()
                    mp.setAudioAttributes(BtRoute.voice(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)).build())
                    BtRoute.voiceDevice()?.let { runCatching { mp.setPreferredDevice(it) } }
                    mp.setDataSource(f.path)
                    var finished = false
                    var louder: android.media.audiofx.LoudnessEnhancer? = null
                    val end = { if (!finished) { finished = true; runCatching { louder?.release() }; runCatching { mp.release() }; if (player === mp) player = null; onDone() } }
                    mp.setOnCompletionListener { end() }
                    mp.setOnErrorListener { _, _, _ -> end(); true }
                    mp.prepare()
                    // Its level: quieter by the player's own volume; louder (past 100%) by a loudness enhancer on it
                    val g = gain()
                    mp.setVolume(minOf(1f, g), minOf(1f, g))
                    if (g > 1f) louder = runCatching { android.media.audiofx.LoudnessEnhancer(mp.audioSessionId).apply {
                        setTargetGain(Math.round(2000 * kotlin.math.log10(g.toDouble())).toInt()); enabled = true } }.getOrNull()
                    player = mp
                    elevenEnd = end
                    runCatching(onStart)
                    mp.start()
                }.isSuccess
                if (!ok) sayTts(text, onDone)
            }
        }.apply { isDaemon = true }.start()
    }
    @Volatile private var elevenEnd: (() -> Unit)? = null

    private fun start() {
        if (tts != null) return
        tts = TextToSpeech(Music.ctx) { status ->
            ready = status == TextToSpeech.SUCCESS
            val t = tts ?: return@TextToSpeech
            if (ready) {
                runCatching {
                    // The most natural English voice: Google's neural ("network") voices sound like a person, so they come
                    // first when there's internet (a female one before others: it sounds most like a person); else the best one on the phone.
                    val online = runCatching {
                        val cm = Music.ctx.getSystemService(android.net.ConnectivityManager::class.java)
                        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                    }.getOrDefault(false)
                    val female = listOf("sfg", "tpc", "iob", "iog", "tpf", "female")
                    val best = t.voices?.filter { it.locale.language == "en" && "notInstalled" !in (it.features ?: emptySet()) &&
                            (online || !it.isNetworkConnectionRequired) }
                        ?.sortedWith(compareByDescending<android.speech.tts.Voice> { it.quality >= android.speech.tts.Voice.QUALITY_HIGH }
                            .thenByDescending { it.isNetworkConnectionRequired }   // the neural ones
                            .thenByDescending { v -> female.any { it in v.name.lowercase() } }
                            .thenByDescending { it.locale.country == "US" }
                            .thenByDescending { it.quality })
                        ?.firstOrNull()
                    if (best != null) t.voice = best else t.language = Locale.US
                }
                t.setSpeechRate(1.0f); t.setPitch(0.97f)
            }
            val w = synchronized(waiting) { waiting.toList().also { waiting.clear() } }
            if (ready) w.forEach { (s, d) -> sayTts(s, d) } else w.forEach { it.second() }
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {
                val cb = synchronized(starts) { starts.remove(id ?: "") } ?: return
                began(cb)
            }
            override fun onDone(id: String?) { finish(id) }
            @Deprecated("old API") override fun onError(id: String?) { finish(id) }
            override fun onError(id: String?, code: Int) { finish(id) }
            override fun onStop(id: String?, interrupted: Boolean) { finish(id) }
        })
    }

    private fun finish(id: String?) {
        val d = synchronized(done) { done.remove(id ?: "") } ?: return
        Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { d() }
    }

    /** Say text out loud; onDone once it's said (or couldn't be). */
    fun say(text: String, onStart: () -> Unit = {}, onDone: () -> Unit = {}) {
        val mine = ++turn
        this.onStart = onStart
        player?.let { mp -> runCatching { mp.stop() }; elevenEnd?.let { e -> elevenEnd = null; e() } }   // one line at a time
        runCatching { track?.pause(); track?.flush() }
        if (DjVoices.elevenOn) { sayEleven(text, mine, onDone); return }
        if (hasNatural && useNatural) {   // the PC's voice, here too; the phone's own if it can't
            Thread {
                val said = sayNatural(text, mine)
                Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) {
                    if (turn != mine) { onDone(); return@launch }
                    if (said) onDone() else sayTts(text, onDone)
                }
            }.apply { isDaemon = true }.start()
            return
        }
        sayTts(text, onDone)
    }

    /** text said by the phone's own text-to-speech. */
    private fun sayTts(text: String, onDone: () -> Unit) {
        start()
        if (!ready) { synchronized(waiting) { waiting += text to onDone }; return }
        if (tts == null) { onDone(); return }
        val id = "dj${n++}"
        if (!dacOn()) dacNote("phone's voice", false)
        if (dacOn()) {   // through the DAC: the line made into a file, then heard there
            val mine = turn
            val f = java.io.File(Music.ctx.cacheDir, "dj-line-tts.wav")
            synchronized(done) { done[id] = {
                Thread {
                    if (turn == mine && f.isFile) began(onStart)
                    val ok = turn == mine && f.isFile && runCatching { dacFile(f.path, mine) }.getOrDefault(false)
                    dacNote("phone's voice", ok)
                    Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { onDone() }
                }.apply { isDaemon = true }.start()
            } }
            if (tts?.synthesizeToFile(text, android.os.Bundle(), f, id) != TextToSpeech.SUCCESS) finish(id)
            return
        }
        synchronized(done) { done[id] = onDone }
        val st = onStart
        synchronized(starts) { starts[id] = st }
        val p = android.os.Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, android.media.AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, minOf(1f, gain()))   // as loud as Android's voice goes at most
        }
        if (tts?.speak(text, TextToSpeech.QUEUE_FLUSH, p, id) != TextToSpeech.SUCCESS) finish(id)
    }

    /** Stop talking now. */
    // ---- (8.4, the owner's) answering the DJ hands-free ----
    /** After the DJ asks a question: a beep, then a few seconds of listening for an answer, with the phone's own speech
     *  recognition, without bringing the app to the front (you might be driving with the map up). done(null): nothing
     *  heard, no microphone permission, no speech recognition, or Android kept the microphone from an app in the
     *  background. Called on the main thread. */
    fun answer(done: (String?) -> Unit) {
        // (8.4.33) hands-free's microphone let go while this listens
        WakeWord.hold(true)
        // (8.4.33, the owner's: "it's important that the hands-free works with headphones") Bluetooth headphones (or a
        // car) with a microphone: the answer is heard through theirs, not the phone's, which may be in a pocket or across
        // the room. Android lends an app a Bluetooth microphone only over the call link, so the headphones switch to it
        // while the DJ listens (the music is paused then) and back after.
        // (9.1.10) …and with Ignore Bluetooth devices, never through the ignored one's ([headsetMic])
        headsetMic { mic ->
          callLink = mic?.link == true
          answerNow { t ->
            WakeWord.hold(false)
            callLink = false
            if (mic == null) done(t)
            // (8.4.36, the owner's, in the car: "sometimes… the AI doesn't respond… or it takes a while… then finally says
            // something") the reply waited until the car was back from the call link to music: said while it was still
            // switching, it was lost, or came seconds late
            else { mic.undo(); whenBack { musicKick { done(t) } } }
          }
        }
    }

    /** When the app last began to take a Bluetooth microphone (elapsed ms), until it's given back; 0: it has none. */
    @Volatile var micSince = 0L
        private set

    /** A Bluetooth microphone taken for listening: link, whether it's open (else it was tried, and the phone's is used); undo:
     *  given back. */
    class Mic(val link: Boolean, val undo: () -> Unit)

    /** (9.1.10, the owner's: "the mic is connected to the car, even though the sound is connected to the headphones") The
     *  microphone to listen with, then ready(it), on the main thread: your Bluetooth headphones' or the car's, never an
     *  ignored device's; when Android has only the ignored car's to give, the headphones' is asked for by name ([BtMic]).
     *  Null: the phone's own. taking: called first when a Bluetooth one is being switched to (the music is to pause). */
    fun headsetMic(taking: () -> Unit = {}, ready0: (Mic?) -> Unit) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        // (9.1.10) while one is had: not taken for a call link left open; given back, looked at whether it really closed
        val ready = { m: Mic? ->
            if (m == null) micSince = 0L
            ready0(m?.let { Mic(it.link) { it.undo(); micSince = 0L; BtMic.unstick() } })
        }
        main.post {
            micSince = android.os.SystemClock.elapsedRealtime()
            if (!Prefs.on(WakeRules.HEADSET_MIC, true)) { ready(null); return@post }
            val undo = headsetMicOn()
            if (undo != null) { taking(); main.postDelayed({ ready(Mic(true, undo)) }, SCO_MS); return@post }
            val other = runCatching { BtMic.other() }.getOrNull()
            if (other == null) { if (IgnoreBt.on) SoundLog.note("listening through the phone's microphone"); ready(null); return@post }
            taking()
            BtMic.take(other) { open ->
                if (open) ready(Mic(true) { BtMic.give(other) })
                else whenBack { ready(Mic(false) {}) }
            }
        }
    }

    /** How long Bluetooth headphones (or a car) take to go back from the call link to music. */
    const val BACK_MS = 1000L

    /** then(), on the main thread, once Android has left the call link (the headphones or the car back to music), and
     *  a moment more for them to settle; at most a few seconds. */
    fun whenBack(then: () -> Unit) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val am = Music.ctx.getSystemService(android.media.AudioManager::class.java)
        val started = System.currentTimeMillis()
        fun back(): Boolean = am == null || runCatching {
            val call = if (android.os.Build.VERSION.SDK_INT >= 31) am.communicationDevice?.let {
                it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET } == true
                else @Suppress("DEPRECATION") am.isBluetoothScoOn
            !call && am.mode == android.media.AudioManager.MODE_NORMAL
        }.getOrDefault(true)
        val check = object : Runnable {
            override fun run() {
                val waited = System.currentTimeMillis() - started
                if (back() || waited > 5000) {
                    SoundLog.note("back from the call link in ${waited} ms" + if (waited > 5000) " (not sure: gone on)" else "")
                    main.postDelayed(then, BACK_MS)
                } else main.postDelayed(this, 150)
            }
        }
        main.postDelayed(check, 300)
    }

    /** (8.4.34, the owner's: "when the music would come back, it would come back with no sound… I would have to pause
     *  and play… once one of the Hey Radon or Hey DJ chats is done, it will then pause and play the music") After the
     *  headphones' or car's microphone (the call link): once the music is on again, it's paused and played, as you
     *  would, so it's heard again if the headphones or the car came back silent. */
    fun musicKick(then: () -> Unit = {}) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        // (8.4.36, the owner's, in the car: "it wouldn't confirm that it added them. It would just end the call and then
        // play the song") The kick came 1.5 s after you'd spoken, just as the DJ's answer was being made: its pause cut
        // the answer off before a word was heard. Now the kick comes first, at once, and then (then) the answer.
        val p = Music.player
        if (p == null || (!p.isPlaying && !p.playWhenReady) || Music.djTalking) { then(); return }
        SoundLog.note("after the headphones' microphone: music paused and played, so it's heard")
        p.pause()
        main.postDelayed({ Music.player?.play(); main.postDelayed({ then() }, 400) }, 250)
    }

    /** How long Bluetooth headphones take to switch to their microphone. */
    const val SCO_MS = 1300L

    /** Bluetooth headphones or a car with a microphone, connected: their microphone used for listening. Returns how to
     *  switch back, or null (none connected, or Android wouldn't). */
    private fun headsetMicOn(): (() -> Unit)? = runCatching {
        // (8.4.34) DJ tab › Hands-free: "Answer through the headphones' or car's microphone" off: the phone's, no call link
        if (!Prefs.on(WakeRules.HEADSET_MIC, true)) return@runCatching null
        val am = Music.ctx.getSystemService(android.media.AudioManager::class.java) ?: return@runCatching null
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val d = MicRules.pick(am.availableCommunicationDevices.filter { it.type in BtMic.LINKS }, { it.productName?.toString()?.trim() },
                BtRoute.headphones(), BtRoute::may) ?: return@runCatching null
            if (!am.setCommunicationDevice(d)) { SoundLog.note("couldn't listen through ${d.productName}'s microphone: the phone's instead"); return@runCatching null }
            SoundLog.note("listening through ${d.productName}'s microphone")
            val undo: () -> Unit = { runCatching { am.clearCommunicationDevice() } }
            undo
        } else {
            val bt = am.getDevices(android.media.AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
                ?: return@runCatching null
            if (!BtRoute.may(bt.productName?.toString()?.trim())) return@runCatching null
            if (!am.isBluetoothScoAvailableOffCall) return@runCatching null
            @Suppress("DEPRECATION") am.startBluetoothSco()
            @Suppress("DEPRECATION") am.isBluetoothScoOn = true
            SoundLog.note("listening through ${bt.productName}'s microphone")
            val undo: () -> Unit = { runCatching { @Suppress("DEPRECATION") am.isBluetoothScoOn = false; @Suppress("DEPRECATION") am.stopBluetoothSco() } }
            undo
        }
    }.onFailure { Crashes.caught(it) }.getOrNull()

    /** (8.4.36, the owner's: "I want it to give me a full… 10 seconds before it assumes that nothing was said. If I
     *  start talking within the… seconds, it then gives me as much time as it needs until it stops hearing me… Once it
     *  hears my command, it will automatically do things… It won't wait until the full 10 seconds runs out") After the
     *  beep: up to WAIT_MS for you to begin (Android's speech recognition gives up after a second or two of quiet, so it's
     *  started again until then); once you've begun, no limit but SAY_MOST_MS, and it's done as soon as you stop. */
    private fun answerNow(done: (String?) -> Unit) {
        val ctx = Music.ctx
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        val allowed = ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!allowed || !runCatching { android.speech.SpeechRecognizer.isRecognitionAvailable(ctx) }.getOrDefault(false)) { main.post { done(null) }; return }
        main.post { Listening(main, done).begin() }
    }

    private class Listening(val main: android.os.Handler, val done: (String?) -> Unit) {
        var finished = false
        var speaking = false
        var began = 0L
        var spokeAt = 0L
        var partial = ""
        var r: android.speech.SpeechRecognizer? = null
        var startedAt = 0L
        var starts = 0
        val intent: android.content.Intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // (8.4.36) done once you've stopped talking for a moment, not held to a minimum length
            .putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            .putExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)

        fun begin() {
            Voice.beep {   // once it has been heard
                began = System.currentTimeMillis()
                listen()
                main.postDelayed({ deadline() }, Voice.WAIT_MS)
            }
        }
        fun end(t: String?) {
            if (finished) return
            finished = true
            runCatching { r?.destroy() }; r = null
            Voice.quietRecognizer(false)
            done(t?.takeIf { it.isNotBlank() })
        }
        fun listen() {
            if (finished) return
            runCatching { r?.destroy() }
            // (9.0.2, the owner's: "it just starts beeping like a maniac") Android's speech recognition makes its own
            // sound each time it starts, and it is started again whenever it gives up on a silence: those sounds are
            // kept quiet while the DJ listens (ours, the beep before and the one after, are still heard)
            Voice.quietRecognizer(true)
            startedAt = System.currentTimeMillis(); starts++
            val rec = runCatching { android.speech.SpeechRecognizer.createSpeechRecognizer(Music.ctx) }.getOrNull() ?: return end(null)
            r = rec
            rec.setRecognitionListener(object : android.speech.RecognitionListener {
                override fun onResults(b: android.os.Bundle?) {
                    val t = b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!t.isNullOrBlank()) end(t) else again()
                }
                override fun onError(error: Int) {
                    // no permission, or the recognizer can't be had: trying again won't help
                    if (error == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) end(null) else again()
                }
                override fun onReadyForSpeech(p: android.os.Bundle?) {}
                override fun onBeginningOfSpeech() { speaking = true; spokeAt = System.currentTimeMillis() }
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(b: android.os.Bundle?) {
                    val t = b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!t.isNullOrBlank()) { partial = t; speaking = true; spokeAt = System.currentTimeMillis() }
                }
                override fun onEvent(t: Int, b: android.os.Bundle?) {}
            })
            runCatching { rec.startListening(intent) }.onFailure { again() }
        }
        /** Stopped with no words: what was half-heard if anything (it's done), else again while there's still time. */
        fun again() {
            if (finished) return
            if (partial.isNotBlank()) return end(partial)
            speaking = false
            // (9.0.2) one that gave up straight away (the microphone busy, no network) is not started again at once:
            // it was started over and over, several times a second, each with its sound
            val now = System.currentTimeMillis()
            val wait = VoiceRetryRules.waitMs(now - startedAt, starts)
            if (now + wait - began < Voice.WAIT_MS - 500) main.postDelayed({ listen() }, wait)
            else main.postDelayed({ end(null) }, maxOf(0L, began + Voice.WAIT_MS - now))
        }
        /** WAIT_MS gone: nothing said, it's over; you're talking: as long as you need (up to SAY_MOST_MS). */
        fun deadline() {
            if (finished) return
            val now = System.currentTimeMillis()
            if (speaking && now - began < Voice.SAY_MOST_MS) main.postDelayed({ deadline() }, 500)
            else end(partial.ifBlank { null })
        }
    }

    /** (8.4) Keep the microphone ready for answers while another app is in front (on: the DJ playing with Answer by
     *  voice on; best called while the app is on screen, as Android only allows it then). */
    fun keepListening(on: Boolean) = DjMicService.keep(on)
    /** The phone hears answers with its own speech recognition: nothing to fetch. */
    fun prepareListening() {}

    /** (8.4.36, the owner's) After the beep, this long to begin talking before it's taken that nothing was said. */
    const val WAIT_MS = 10_000L
    /** Once you've begun, at most this long (it's done as soon as you stop). */
    const val SAY_MOST_MS = 60_000L

    /** The headphones' or car's microphone in use (they're on the call link). */
    @Volatile private var callLink = false

    /** (9.0.2) The sounds Android's own speech recognition makes when it starts and stops, off while the DJ listens and
     *  back as they were after. Only what wasn't muted already is muted, and it is noted (a setting), so that if the app
     *  is closed meanwhile the sounds come back when it next opens ([unquiet], at the start). The music is paused while
     *  the DJ listens. Not on the call link (a headset's microphone): its sounds go another way. */
    private val QUIET_STREAMS = listOf(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.STREAM_NOTIFICATION, android.media.AudioManager.STREAM_SYSTEM)
    private const val QUIETED = "voice_quieted_streams"
    @Synchronized fun quietRecognizer(on: Boolean) {
        val am = Music.ctx.getSystemService(android.media.AudioManager::class.java) ?: return
        val held = Prefs.text(QUIETED).split(",").mapNotNull { it.toIntOrNull() }
        if (on) {
            if (held.isNotEmpty() || callLink) return
            val mine = QUIET_STREAMS.filter { s -> runCatching { !am.isStreamMute(s) }.getOrDefault(false) }
            quieted = true
            Prefs.setText(QUIETED, mine.joinToString(","))
            for (s in mine) runCatching { am.adjustStreamVolume(s, android.media.AudioManager.ADJUST_MUTE, 0) }
        } else {
            quieted = false
            if (held.isEmpty()) return
            for (s in held) runCatching { am.adjustStreamVolume(s, android.media.AudioManager.ADJUST_UNMUTE, 0) }
            Prefs.setText(QUIETED, "")
            volumeBack()
        }
    }
    /** At the start of the app: sounds left quiet by a listening that never ended are back. */
    fun unquiet() = runCatching { quietRecognizer(false) }

    /** A short beep: the DJ is listening. then: on the main thread, once it has been heard. */
    fun beep(then: () -> Unit = {}) {
        if (!callLink && dacTone(BeepRules.LISTENING, then) { androidBeep(); after(300, then) }) return
        androidBeep()
        after(300, then)
    }
    private fun after(ms: Long, f: () -> Unit) { android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(f, ms) }

    /** (9.2.1, the owner's: "I didn't hear the beep… on the speaker") With bit-perfect the app has the USB DAC to itself
     *  and Android's tones can't be heard there: the beep goes to it the way the DJ's voice does. False: the app hasn't
     *  the DAC. then: once it was heard; otherwise: it couldn't be, so Android's way. One of the two always comes, within
     *  four seconds. */
    private fun dacTone(notes: List<Pair<Int, Int>>, then: () -> Unit, otherwise: () -> Unit): Boolean {
        val send = dac ?: return false
        if (!runCatching { dacOn() }.getOrDefault(false)) return false
        val told = java.util.concurrent.atomic.AtomicBoolean()
        val since = System.currentTimeMillis()
        Thread({
            val rate = dacRate().takeIf { it in 8000..768000 } ?: 48000
            val ok = runCatching { send(BeepRules.samples(notes, rate, BeepRules.LEAD_MS), rate, 1) { System.currentTimeMillis() - since < 3500 } }
                .onFailure { Crashes.caught(it) }.getOrDefault(false)
            dacNote("beep", ok)
            if (told.compareAndSet(false, true)) after(0, if (ok) then else otherwise)
        }, "dac-beep").apply { isDaemon = true }.start()
        after(4000) { if (told.compareAndSet(false, true)) then() }
        return true
    }

    private fun androidBeep() {
        if (!callLink && tone(BeepRules.LISTENING)) return
        runCatching {
            // (8.4.35, the owner's: "the beep is not playing in the car") with the car's or headphones' microphone in
            // use, they're on the call link and the music's sound isn't heard there: the beep goes out as the call's
            // sound then
            val stream = if (callLink) android.media.AudioManager.STREAM_VOICE_CALL else android.media.AudioManager.STREAM_MUSIC
            // (8.4.34, the owner's: "a little bit louder") full volume (80 before), a little longer
            val g = android.media.ToneGenerator(stream, android.media.ToneGenerator.MAX_VOLUME)
            g.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 250)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { g.release() } }, 500)
        }
    }

    /** (8.4.36, the owner's: "I want to make sure I always get a response on any command… some sort of confirmation
     *  sound") A two-note "done", for when the DJ's voice can't say so. */
    fun confirm() {
        if (!dacTone(BeepRules.DONE, {}) { androidConfirm() }) androidConfirm()
    }
    private fun androidConfirm() {
        if (tone(BeepRules.DONE)) return
        runCatching {
            val g = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, android.media.ToneGenerator.MAX_VOLUME)
            g.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 300)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { g.release() } }, 600)
        }
    }

    /** (9.1.10) A beep on the output the music is kept on (Ignore Bluetooth devices), as the DJ's voice is: Android's own
     *  tones can't be sent there, and went to the car. notes: (how high, how many ms). False: the music isn't kept
     *  anywhere (or it couldn't be made), so Android's tone is right. */
    private fun tone(notes: List<Pair<Int, Int>>): Boolean {
        val to = BtRoute.voiceDevice() ?: return false
        return runCatching {
            val rate = 48_000
            val pcm = BeepRules.samples(notes, rate).let { s -> ShortArray(s.size) { (s[it] * 32767).toInt().toShort() } }
            val t = android.media.AudioTrack.Builder()
                .setAudioAttributes(BtRoute.voice(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)).build())
                .setAudioFormat(android.media.AudioFormat.Builder().setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(android.media.AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
            t.setPreferredDevice(to)
            t.write(pcm, 0, pcm.size)
            t.play()
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { t.release() } }, notes.sumOf { it.second } + 1000L)
            true
        }.getOrDefault(false)
    }

    fun hush() {
        turn++
        runCatching { track?.pause(); track?.flush() }
        player?.let { mp -> runCatching { mp.stop() }; elevenEnd?.let { e -> elevenEnd = null; e() } }
        runCatching { tts?.stop() }
        val all = synchronized(done) { done.values.toList().also { done.clear() } }
        all.forEach { Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { it() } }
    }
}
