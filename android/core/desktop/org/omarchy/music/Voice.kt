package org.omarchy.music

import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** The DJ's voice and voice typing on the PC (Windows and Linux). The DJ speaks with, in order:
 *  1. ElevenLabs, when it's on (DjVoices; it's off),
 *  2. Pocket TTS (Kyutai's, CC BY 4.0), a natural voice that runs on the PC inside the app, through sherpa-onnx's
 *     library: downloaded once when you ask for it (DjVoices.POCKET_URL), the same voice as on the phone,
 *  3. Windows' own speech (System.Speech, through PowerShell), on Windows.
 *  Each falls back to the next when it can't. Lines are made ahead ([prepare]) so the DJ talks the moment a set begins.
 *  Dictation for the search bars is Windows' own.
 *  (Before 3.3 the natural voice was Kokoro, run by a separate program started for every line, on Windows only.) */
object Voice {
    private val windows = System.getProperty("os.name").lowercase().contains("win")

    /** (9.2.1) Bit-perfect's hold on the output lifted for the voice: the music is turned down under it, as without. */
    val outputLent get() = MpvEngine.lent

    /** Bumped by every say and hush: a voice still going from an older turn stops and says nothing more. */
    @Volatile private var turn = 0L
    @Volatile private var proc: Process? = null
    @Volatile private var line: javax.sound.sampled.SourceDataLine? = null
    @Volatile private var onDone: (() -> Unit)? = null

    private val dir get() = java.io.File(Music.ctx.filesDir, "dj-voice-pocket")
    private val modelDir get() = java.io.File(dir, DjVoices.POCKET_DIR)

    /** The natural voice is on this PC. */
    val hasNatural get() = DjVoices.pocketReady(modelDir)
    /** The natural voice isn't on this PC yet (it can be fetched). */
    val needsNatural get() = !hasNatural
    val canSpeak get() = hasNatural || windows || DjVoices.elevenOn

    /** The PC always uses the natural voice once it's here (the choice is the phone's). */
    val useNatural get() = true
    fun setUseNatural(on: Boolean) {}
    val canChoose get() = false
    fun removeNatural() {}

    /** About how much the natural voice downloads. */
    const val naturalSize = DjVoices.POCKET_SIZE

    // ---- the voices before this one: removed once Pocket TTS is in, only the app's own folders ----
    private val piperDir get() = java.io.File(Music.ctx.filesDir, "dj-voice")

    /** Deletes the Piper program and Ryan voice the app downloaded before (its own "dj-voice" folder: piper/, the
     *  en_US-ryan-high model, a leftover piper.zip), and the folder when that leaves it empty. Nothing else. */
    private fun removePiper() = runCatching {
        val d = piperDir
        if (!d.isDirectory) return@runCatching
        java.io.File(d, "piper").takeIf { it.isDirectory }?.deleteRecursively()
        for (n in listOf("en_US-ryan-high.onnx", "en_US-ryan-high.onnx.json", "piper.zip")) {
            java.io.File(d, n).delete(); java.io.File(d, "$n.part").delete()
        }
        if (d.list()?.isEmpty() == true) d.delete()
    }

    /** Deletes Kokoro (3.0 to 3.2's natural voice: its program and its model, about 400 MB), the app's own
     *  "dj-voice-kokoro" folder and nothing else. */
    private fun removeKokoro() = runCatching {
        java.io.File(Music.ctx.filesDir, "dj-voice-kokoro").takeIf { it.isDirectory }?.deleteRecursively()
    }

    private fun fetch(url: String, to: java.io.File, label: String, progress: (String) -> Unit) {
        val c = java.net.URI(url).toURL().openConnection() as java.net.HttpURLConnection
        c.instanceFollowRedirects = true
        c.connectTimeout = 20_000; c.readTimeout = 60_000
        c.setRequestProperty("User-Agent", "RadonPlayer")
        if (c.responseCode !in 200..299) error("$label: the download failed (${c.responseCode})")
        val total = c.contentLengthLong
        val part = java.io.File(to.path + ".part")
        c.inputStream.use { ins -> part.outputStream().use { out ->
            val buf = ByteArray(1 shl 16); var done = 0L; var shown = -1L
            while (true) {
                val n = ins.read(buf); if (n < 0) break
                out.write(buf, 0, n); done += n
                val pct = if (total > 0) done * 100 / total else -1
                val mb = done / 5_000_000   // without a size: every 5 MB
                val step = if (pct >= 0) pct else mb
                if (step != shown) { shown = step; progress(if (pct >= 0) "$label… $pct%" else "$label… ${done / 1_000_000} MB") }
            }
        } }
        to.delete(); if (!part.renameTo(to)) error("$label: couldn't save it")
    }

    /** Unpacks a .tar.bz2 into to, with the PC's own tar (in Windows 10 and 11, and every Linux). */
    private fun untar(archive: java.io.File, to: java.io.File) {
        to.mkdirs()
        val tar = System.getenv("SystemRoot")?.let { java.io.File(it, "System32\\tar.exe") }?.takeIf { it.isFile }?.path ?: "tar"
        val p = ProcessBuilder(tar, "-xf", archive.path, "-C", to.path).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) error("Couldn't unpack it: ${out.trim().take(120)}")
    }

    /** (blocking) Fetch the natural voice (Pocket TTS). progress: what it's doing. Then the voices from before
     *  (Kokoro, Piper) are deleted. */
    fun getNatural(progress: (String) -> Unit) {
        dir.mkdirs()
        if (!hasNatural) {
            val zip = java.io.File(dir, "pocket.tar.bz2")
            fetch(DjVoices.POCKET_URL, zip, "Getting the voice", progress)
            progress("Unpacking the voice…")
            modelDir.deleteRecursively()
            try { untar(zip, dir) } finally { zip.delete() }
        }
        if (!hasNatural) error("The voice didn't install")
        removePiper(); removeKokoro()
    }

    // ---- Pocket TTS, inside the app ----
    private val engineLock = Any()
    private var tts: com.k2fsa.sherpa.onnx.OfflineTts? = null
    private var ttsFrom: String? = null
    private var like: Pair<FloatArray, Int>? = null   // the recording the voice is modelled on (samples, rate)

    /** (blocking; one line at a time) text as sound, 24 kHz samples and their rate, made by the voice in from (its
     *  model's folder); null for no text or once go says to stop. The voice is loaded the first time and kept. */
    fun synth(text: String, from: java.io.File = modelDir, go: () -> Boolean = { true }): Pair<FloatArray, Int>? {
        val plain = DjVoices.plain(text)
        if (plain.isEmpty()) return null
        synchronized(engineLock) {
            if (!go()) return null
            if (tts == null || ttsFrom != from.path) {
                runCatching { tts?.release() }
                fun p(name: String) = java.io.File(from, name).path
                val pocket = com.k2fsa.sherpa.onnx.OfflineTtsPocketModelConfig.builder()
                    .setLmMain(p(DjVoices.POCKET_LM_MAIN)).setLmFlow(p(DjVoices.POCKET_LM_FLOW))
                    .setEncoder(p(DjVoices.POCKET_ENCODER)).setDecoder(p(DjVoices.POCKET_DECODER))
                    .setTextConditioner(p(DjVoices.POCKET_TEXT))
                    .setVocabJson(p(DjVoices.POCKET_VOCAB)).setTokenScoresJson(p(DjVoices.POCKET_SCORES)).build()
                // Two threads: on a four-core processor it made speech twice as fast as with four (docs/rebuild/TTS_ENGINES.md)
                val model = com.k2fsa.sherpa.onnx.OfflineTtsModelConfig.builder().setPocket(pocket).setNumThreads(2).build()
                tts = com.k2fsa.sherpa.onnx.OfflineTts(com.k2fsa.sherpa.onnx.OfflineTtsConfig.builder().setModel(model).build())
                ttsFrom = from.path
                like = wavSamples(java.io.File(from, DjVoices.POCKET_VOICE).readBytes()) ?: error("The voice's recording couldn't be read")
            }
            val ref = like ?: error("The voice has no recording to go by")
            val how = com.k2fsa.sherpa.onnx.GenerationConfig()
            how.setReferenceAudio(ref.first); how.setReferenceSampleRate(ref.second); how.setNumSteps(DjVoices.POCKET_STEPS)
            val audio = tts!!.generateWithConfigAndCallback(plain, how, com.k2fsa.sherpa.onnx.OfflineTtsCallback { if (go()) 1 else 0 })
            val samples = audio.samples
            if (!go()) return null
            if (samples == null || samples.isEmpty()) error("it made no sound")
            return samples to audio.sampleRate
        }
    }

    /** The rate the voice is made ready at: what PCs play at. */
    private const val OUT_RATE = 48000

    /** (blocking) text as sound ready to be heard next to the music ([DjVoiceProcessor]: at 48 kHz, rumble out, warmth
     *  and presence in, peaks held), or null as [synth]. */
    private fun ready(text: String, go: () -> Boolean = { true }): Pair<FloatArray, Int>? =
        synth(text, go = go)?.let { (samples, rate) -> DjVoiceProcessor.process(samples, rate, OUT_RATE) to OUT_RATE }

    // ---- lines made ahead (the next set's, while this one plays), so the DJ talks straight away ----
    private val ahead = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<Pair<FloatArray, Int>?>>()
    private val maker by lazy { java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "dj-voice").apply { isDaemon = true } } }

    /** Make a line the DJ is about to say now, in the background: when its turn comes it's said at once. The last
     *  eight are kept. (A line said now doesn't wait behind these: only for the one being made.) */
    fun prepare(text: String) {
        if (text.isBlank() || !hasNatural || DjVoices.elevenOn || ahead.containsKey(text)) return
        if (ahead.size >= 8) ahead.keys.firstOrNull()?.let { ahead.remove(it) }
        val f = java.util.concurrent.CompletableFuture<Pair<FloatArray, Int>?>()
        ahead[text] = f
        maker.execute { f.complete(if (f.isDone) null else runCatching { ready(text) }.getOrNull()) }
    }

    // ---- saying it ----

    private fun main(f: () -> Unit) { Music.scope.launch(kotlinx.coroutines.Dispatchers.Main) { f() } }

    /** How loud the voice is (the DJ's Voice settings): 1 as it's made. */
    private fun gain() = VoiceVolume.clamp(Prefs.num(VoiceVolume.KEY, 1f))

    private fun finish(mine: Long) {
        if (turn != mine) return
        onDone?.let { d -> onDone = null; main(d) }
    }

    /** Plays 16-bit mono PCM at rate; false if stopped (hush) or it couldn't. */
    private fun playPcm(pcm: ByteArray, rate: Float, mine: Long): Boolean {
        val fmt = javax.sound.sampled.AudioFormat(rate, 16, 1, true, false)
        val l = javax.sound.sampled.AudioSystem.getSourceDataLine(fmt)
        l.open(fmt); line = l
        VoiceVolume.apply16(pcm, gain())
        try {
            l.start()
            var i = 0
            while (i < pcm.size && turn == mine) {
                val n = minOf(8192, pcm.size - i)
                l.write(pcm, i, n); i += n
            }
            if (turn == mine) l.drain()
            return turn == mine
        } finally { runCatching { l.stop(); l.close() }; line = null }
    }

    /** (blocking) text said by ElevenLabs; false if it couldn't. */
    private fun sayEleven(text: String, mine: Long, onStart: () -> Unit): Boolean = runCatching {
        val pcm = DjVoices.eleven(text, "pcm_24000")
        if (turn != mine) return@runCatching true   // hushed while it came: said nothing, and that's fine
        MpvEngine.lend { main(onStart); playPcm(pcm, 24000f, mine) }
        true
    }.getOrElse { e ->
        // Not the key, only what went wrong, and only once in a while (a toast for each line would be a lot)
        if (now() - elevenToldAt > 600) { elevenToldAt = now(); val why = e.message?.take(80); main { Music.toast("ElevenLabs voice: $why. Using the voice on this PC.") } }
        false
    }
    @Volatile private var elevenToldAt = 0.0

    /** The natural voice didn't speak: say so once per run, so it isn't silently Windows' voice (or silence). */
    @Volatile private var toldFail = false
    /** Why the natural voice last failed ("" when it last worked): shown in the DJ's Voice settings, so it can be read. */
    var lastError by androidx.compose.runtime.mutableStateOf("")
    private fun naturalFailed(why: String) {
        val last = why.lines().map { it.trim() }.lastOrNull { it.isNotEmpty() }.orEmpty().take(300)
        lastError = last.ifEmpty { "it stopped without saying why" }
        if (toldFail) return
        toldFail = true
        Music.toast("The natural voice couldn't speak" + (if (windows) ", so Windows' voice is used" else "") + if (last.isNotEmpty()) ": $last" else "")
    }

    /** (blocking) text said by Pocket TTS: the line made ahead if there is one, else made now. onStart runs when the
     *  sound begins (not when the line starts being made: the music is only turned down once there's a voice to
     *  hear). False if it couldn't; true if it was said or hushed. */
    private fun sayNatural(text: String, mine: Long, onStart: () -> Unit): Boolean = runCatching {
        val made = ahead.remove(text)?.let { f -> runCatching { f.get(60, java.util.concurrent.TimeUnit.SECONDS) }.getOrNull() }
            ?: ready(text, go = { turn == mine })
        if (turn != mine) return@runCatching true
        val (samples, rate) = made ?: error("it made no sound")
        lastError = ""
        MpvEngine.lend { main(onStart); playPcm(pcm16(samples), rate.toFloat(), mine) }
        true
    }.getOrElse { e ->
        if (turn == mine) naturalFailed("${e.javaClass.simpleName}: ${e.message ?: ""}")
        turn != mine
    }

    private fun ps(script: String): Process {
        val enc = java.util.Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))
        return ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-EncodedCommand", enc).redirectErrorStream(true).start()
    }

    /** (blocking) text said by Windows' own voice. */
    private fun saySapi(text: String, mine: Long) {
        if (!windows || turn != mine) return
        val said = text.replace("'", "''")
        val p = runCatching {
            ps("Add-Type -AssemblyName System.Speech; \$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                // The best English voice installed: a newer female one (Aria, Jenny…) first, then any female voice
                "\$v = \$s.GetInstalledVoices() | ? { \$_.Enabled -and \$_.VoiceInfo.Culture.Name -like 'en*' } | " +
                "Sort-Object { if (\$_.VoiceInfo.Name -match 'Aria|Jenny|Natural') { 0 } elseif (\$_.VoiceInfo.Gender -eq 'Female') { 1 } else { 2 } } | Select-Object -First 1; " +
                "if (\$v) { \$s.SelectVoice(\$v.VoiceInfo.Name) }; \$s.Rate = 1; \$s.Volume = ${Math.round(minOf(1f, gain()) * 100)}; \$s.Speak('$said')")
        }.getOrNull() ?: return
        proc = p
        runCatching { p.inputStream.readBytes(); p.waitFor() }
        if (proc === p) proc = null
    }

    /** Say text out loud; onStart when its sound begins, done once it's said (or couldn't be, or was hushed). */
    fun say(text: String, onStart: () -> Unit = {}, done: () -> Unit = {}) {
        if (!canSpeak) { done(); return }
        hush()
        val mine = ++turn
        onDone = done
        Thread {
            if (hasNatural) { removePiper(); removeKokoro() }   // the voices from before, if they're still there
            val said = (DjVoices.elevenOn && sayEleven(text, mine, onStart)) ||
                (turn == mine && hasNatural && sayNatural(text, mine, onStart))
            if (!said && turn == mine && windows) MpvEngine.lend { main(onStart); saySapi(text, mine) }
            finish(mine)
        }.apply { isDaemon = true }.start()
    }

    /** Stop talking now. */
    fun hush() {
        turn++
        val p = proc; proc = null
        runCatching { p?.destroyForcibly() }
        runCatching { line?.stop(); line?.flush() }
        onDone?.let { d -> onDone = null; main(d) }
    }

    /** (blocking) What you say into the microphone, as text (Windows' dictation); null if nothing was heard. */
    fun listen(): String? {
        if (!windows) return null
        val p = ps("[Console]::OutputEncoding = [Text.Encoding]::UTF8; try { Add-Type -AssemblyName System.Speech; " +
            "\$r = New-Object System.Speech.Recognition.SpeechRecognitionEngine; \$r.SetInputToDefaultAudioDevice(); " +
            "\$r.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar)); " +
            "\$r.InitialSilenceTimeout = [TimeSpan]::FromSeconds(10); \$r.BabbleTimeout = [TimeSpan]::FromSeconds(60); \$r.EndSilenceTimeout = [TimeSpan]::FromSeconds(1.2); \$r.EndSilenceTimeoutAmbiguous = [TimeSpan]::FromSeconds(1.5); " +
            "\$res = \$r.Recognize([TimeSpan]::FromSeconds(70)); if (\$res) { 'TEXT:' + \$res.Text } } catch { 'ERR:' + \$_.Exception.Message }")
        val out = p.inputStream.bufferedReader(Charsets.UTF_8).readText().also { p.waitFor() }.lines()
        out.firstOrNull { it.startsWith("ERR:") }?.let { error(it.removePrefix("ERR:").trim().ifEmpty { "Windows speech recognition isn't set up" }) }
        return out.firstOrNull { it.startsWith("TEXT:") }?.removePrefix("TEXT:")?.trim()?.ifEmpty { null }
    }

    // ---- (8.4, the owner's) answering the DJ hands-free ----
    /** After the DJ asks a question: a beep, then a few seconds of listening for an answer, without bringing the app
     *  to the front. Windows: its own speech recognition; Linux: the listening model auto-sync uses, once it's been
     *  fetched (Settings › Lyrics), else nothing. done(null): nothing heard. Called on a background thread. */
    fun answer(done: (String?) -> Unit) {
        // (8.4.33) hands-free's microphone let go while this listens
        WakeWord.hold(true)
        answerNow { t -> WakeWord.hold(false); done(t) }
    }
    private fun answerNow(done: (String?) -> Unit) {
        Thread({
            val text = runCatching {
                beep()
                // (8.4.36, the owner's: on the PC "it hears me saying hey dj listen loud and clear but anytime i try to
                // give it a command… it says sorry i didn't catch that") Windows' dictation started a program after the
                // beep (a second or two, so your first words were lost) and hears poorly untrained: the listening model
                // (the one Lyrics auto-sync uses) hears it instead, from the moment the beep ends, as on Linux. Windows'
                // dictation only until the model is here.
                if (LyricHearing.ready(Music.ctx)) hearOffline().also { PlaybackCore.step("the PC heard (listening model): " + (it?.let { "\"${it.take(80)}\"" } ?: "nothing")) }
                else if (windows) listen().also { PlaybackCore.step("the PC heard (Windows' dictation, the listening model not here yet): " + (it?.let { "\"${it.take(80)}\"" } ?: "nothing")) }
                else null
            }.getOrNull()
            done(text?.takeIf { it.isNotBlank() })
        }, "dj-answer").apply { isDaemon = true }.start()
    }

    /** (8.4) The PC needs nothing kept running to hear an answer; on Linux it fetches the listening model if it's missing. */
    fun keepListening(on: Boolean) { if (on) prepareListening() }

    @Volatile private var fetching = false
    /** (8.4, the owner's) The listening model (the one Lyrics auto-sync uses, about 100 MB) fetched by itself in the
     *  background if it isn't here, so answering the DJ by voice works without setting up auto-sync first. (8.4.36)
     *  Windows too: its own dictation heard commands poorly. */
    fun prepareListening() {
        if (fetching || LyricHearing.ready(Music.ctx)) return
        fetching = true
        Thread({
            try { SpeechHear.get({ false }) { } } catch (e: Throwable) { Crashes.caught(e) } finally { fetching = false }
        }, "listening-model").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }

    /** (8.4.36) After the beep, tenths of a second to begin talking before it's taken that nothing was said. */
    const val WAIT_TENTHS = 100

    /** A short beep (880 Hz, a fifth of a second): the DJ is listening. */
    fun beep() {
        runCatching { MpvEngine.lend {
            val rate = 44100f
            val n = (rate * 0.25).toInt()   // (8.4.34, the owner's) louder and a little longer
            val pcm = ByteArray(n * 2)
            for (k in 0 until n) {
                val fade = minOf(1.0, minOf(k, n - k) / (rate * 0.01))   // no click at either end
                val v = (Math.sin(2 * Math.PI * 880 * k / rate) * 0.7 * fade * Short.MAX_VALUE).toInt()
                pcm[2 * k] = (v and 0xff).toByte(); pcm[2 * k + 1] = (v shr 8).toByte()
            }
            val fmt = javax.sound.sampled.AudioFormat(rate, 16, 1, true, false)
            val line = javax.sound.sampled.AudioSystem.getSourceDataLine(fmt)
            line.open(fmt); line.start(); line.write(pcm, 0, pcm.size); line.drain(); line.close()
        } }
    }

    /** (8.4.36, the owner's: "I want to make sure I always get a response on any command… some sort of confirmation
     *  sound") Two rising notes: done, for when the DJ's voice can't say so. */
    fun confirm() {
        Thread({
            runCatching { MpvEngine.lend {
                val rate = 44100f
                val pcm = java.io.ByteArrayOutputStream()
                for (f in listOf(660.0, 990.0)) {
                    val n = (rate * 0.14).toInt()
                    for (k in 0 until n) {
                        val fade = minOf(1.0, minOf(k, n - k) / (rate * 0.01))
                        val v = (Math.sin(2 * Math.PI * f * k / rate) * 0.6 * fade * Short.MAX_VALUE).toInt()
                        pcm.write(v and 0xff); pcm.write(v shr 8)
                    }
                }
                val b = pcm.toByteArray()
                val fmt = javax.sound.sampled.AudioFormat(rate, 16, 1, true, false)
                val line = javax.sound.sampled.AudioSystem.getSourceDataLine(fmt)
                line.open(fmt); line.start(); line.write(b, 0, b.size); line.drain(); line.close()
            } }
        }, "confirm").apply { isDaemon = true }.start()
    }

    /** (blocking) Linux: what's said into the microphone, heard by the listening model, as words; null without it.
     *  (8.4.36, the owner's) Up to 10 seconds to begin talking; once you have, as long as you go on (up to a minute), done
     *  1.2 seconds after you stop. */
    private fun hearOffline(): String? {
        if (!LyricHearing.ready(Music.ctx)) return null
        val rate = LyricHearing.RATE.toFloat()
        val fmt = javax.sound.sampled.AudioFormat(rate, 16, 1, true, false)
        val line = PcMic.line(fmt)
        val chunk = ByteArray((rate / 10).toInt() * 2)   // a tenth of a second
        val all = java.io.ByteArrayOutputStream()
        try {
            line.open(fmt); line.start()
            var floor = -1.0; var spoke = false; var quiet = 0; var n = 0
            while (true) {
                var got = 0
                while (got < chunk.size) { val r = line.read(chunk, got, chunk.size - got); if (r <= 0) break; got += r }
                if (got <= 0) break
                all.write(chunk, 0, got); n++
                var sum = 0.0
                for (k in 0 until got / 2) { val v = ((chunk[2 * k + 1].toInt() shl 8) or (chunk[2 * k].toInt() and 0xff)).toShort() / 32768.0; sum += v * v }
                val rms = Math.sqrt(sum / (got / 2).coerceAtLeast(1))
                // the room's own noise, from the first moments; talking is well above it
                if (n <= 3) { floor = if (floor < 0) rms else minOf(floor, rms); continue }
                val loud = rms > maxOf(floor * 3.0, 0.006)
                if (loud) { spoke = true; quiet = 0 } else quiet++
                if (!spoke && n >= Voice.WAIT_TENTHS) break
                if (spoke && quiet >= 12) break
                if (n >= 600) break
            }
        } finally { runCatching { line.stop(); line.close() } }
        val bytes = all.toByteArray()
        val samples = FloatArray(bytes.size / 2) { k -> ((bytes[2 * k + 1].toInt() shl 8) or (bytes[2 * k].toInt() and 0xff)).toShort() / 32768f }
        // (8.4.36) a quiet microphone brought up (its loudest to about half, at most 20 times)
        val peak = samples.maxOfOrNull { kotlin.math.abs(it) } ?: 0f
        if (peak > 0.001f) { val g = (0.5f / peak).coerceIn(1f, 20f); for (k in samples.indices) samples[k] *= g }
        val words = SpeechHear.hear(samples).first.joinToString("").replace("\u2581", " ").trim().lowercase()
        return words.ifEmpty { null }
    }
}
