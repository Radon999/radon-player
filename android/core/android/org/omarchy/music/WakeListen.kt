package org.omarchy.music

/** (8.4.33) The phone's side of hands-free ([WakeWord]): the microphone at 16 kHz, heard by the wake word model. Android
 *  lets it listen with another app in front only while DjMicService (its quiet notification) runs. */
object WakeListen {
    fun allowed(): Boolean = Music.ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED

    /** (blocking) The model's .tar.bz2 unpacked into home (nothing outside it). */
    fun unpack(zip: java.io.File, home: java.io.File) {
        org.apache.commons.compress.archivers.tar.TarArchiveInputStream(
            org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream(zip.inputStream().buffered(1 shl 16))).use { tar ->
            val root = home.canonicalPath + java.io.File.separator
            while (true) {
                val e = tar.nextEntry ?: break
                val f = java.io.File(home, e.name)
                if (!f.canonicalPath.startsWith(root)) continue
                if (e.isDirectory) { f.mkdirs(); continue }
                if (e.name.contains("test_wavs") || e.name.endsWith(".md")) continue
                f.parentFile?.mkdirs()
                f.outputStream().use { tar.copyTo(it) }
            }
        }
    }

    /** (blocking) Listen until stop(): heard(keyword) for each one spotted. While paused() the microphone is let go. */
    @android.annotation.SuppressLint("MissingPermission")
    fun run(dir: java.io.File, keywords: java.io.File, stop: () -> Boolean, paused: () -> Boolean, heard: (String) -> Unit) {
        fun p(n: String) = java.io.File(dir, n).path
        val config = com.k2fsa.sherpa.onnx.KeywordSpotterConfig(
            featConfig = com.k2fsa.sherpa.onnx.FeatureConfig(sampleRate = WakeRules.RATE, featureDim = 80),
            modelConfig = com.k2fsa.sherpa.onnx.OnlineModelConfig(
                transducer = com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig(encoder = p(WakeRules.ENCODER), decoder = p(WakeRules.DECODER), joiner = p(WakeRules.JOINER)),
                tokens = p(WakeRules.TOKENS), numThreads = 1, provider = "cpu"),
            keywordsFile = keywords.path, keywordsScore = WakeRules.SCORE, keywordsThreshold = WakeRules.THRESHOLD)
        val ks = com.k2fsa.sherpa.onnx.KeywordSpotter(null, config)
        var stream = ks.createStream("")
        val n = WakeRules.RATE / 10   // a tenth of a second at a time
        val buf = ShortArray(n)
        var rec: android.media.AudioRecord? = null
        val boost = WakeRules.Boost()   // (8.4.34) a far-away voice brought up
        val gate = WakeRules.Gate()     // (9.0) silence isn't given to the model: the battery kept
        fun close() { runCatching { rec?.stop() }; runCatching { rec?.release() }; rec = null; BtMic.wakeSession = 0 }
        try {
            while (!stop()) {
                if (paused()) { close(); Thread.sleep(200); continue }
                if (rec == null) {
                    val min = android.media.AudioRecord.getMinBufferSize(WakeRules.RATE, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT)
                    val r = android.media.AudioRecord(android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION, WakeRules.RATE,
                        android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, maxOf(min, n * 4))
                    if (r.state != android.media.AudioRecord.STATE_INITIALIZED) { runCatching { r.release() }; Thread.sleep(2000); continue }
                    r.startRecording()
                    rec = r; BtMic.wakeSession = r.audioSessionId
                    stream.release(); stream = ks.createStream("")   // fresh after a pause
                    gate.reset()
                }
                val k = rec!!.read(buf, 0, n)
                if (k <= 0) { close(); Thread.sleep(500); continue }   // (another app took the microphone: tried again)
                val now = FloatArray(k) { i -> buf[i] / 32768f }
                val hear = gate.take(now)
                if (hear.isEmpty()) continue   // silence: nothing for the model to do
                for (piece in hear) { boost.apply(piece); stream.acceptWaveform(piece, WakeRules.RATE) }
                while (ks.isReady(stream)) {
                    ks.decode(stream)
                    val word = ks.getResult(stream).keyword
                    if (word.isNotBlank()) { ks.reset(stream); heard(word) }
                }
            }
        } finally {
            close()
            runCatching { stream.release() }
            runCatching { ks.release() }
        }
    }
}
