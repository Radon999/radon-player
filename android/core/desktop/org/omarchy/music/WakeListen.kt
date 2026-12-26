package org.omarchy.music

/** (8.4.33) The PC's side of hands-free ([WakeWord]): the default microphone at 16 kHz (Java's sound), heard by the
 *  wake word model. */
object WakeListen {
    private val format = javax.sound.sampled.AudioFormat(WakeRules.RATE.toFloat(), 16, 1, true, false)

    /** A microphone is there (the PC asks for no permission). */
    fun allowed(): Boolean = runCatching { javax.sound.sampled.AudioSystem.isLineSupported(javax.sound.sampled.DataLine.Info(javax.sound.sampled.TargetDataLine::class.java, format)) }.getOrDefault(false)

    /** (blocking) The model's .tar.bz2 unpacked into home, with the PC's own tar (as the listening model is). */
    fun unpack(zip: java.io.File, home: java.io.File) {
        val tar = System.getenv("SystemRoot")?.let { java.io.File(it, "System32\\tar.exe") }?.takeIf { it.isFile }?.path ?: "tar"
        val p = ProcessBuilder(tar, "-xf", zip.path, "-C", home.path).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) error("couldn't unpack it: ${out.trim().take(120)}")
    }

    /** (blocking) Listen until stop(): heard(keyword) for each one spotted. While paused() the microphone is let go. */
    fun run(dir: java.io.File, keywords: java.io.File, stop: () -> Boolean, paused: () -> Boolean, heard: (String) -> Unit) {
        fun p(n: String) = java.io.File(dir, n).path
        val tr = com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig.builder().setEncoder(p(WakeRules.ENCODER))
            .setDecoder(p(WakeRules.DECODER)).setJoiner(p(WakeRules.JOINER)).build()
        val model = com.k2fsa.sherpa.onnx.OnlineModelConfig.builder().setTransducer(tr).setTokens(p(WakeRules.TOKENS))
            .setNumThreads(1).setProvider("cpu").build()
        val feat = com.k2fsa.sherpa.onnx.FeatureConfig.builder().setSampleRate(WakeRules.RATE).setFeatureDim(80).build()
        val ks = com.k2fsa.sherpa.onnx.KeywordSpotter(com.k2fsa.sherpa.onnx.KeywordSpotterConfig.builder()
            .setFeatureConfig(feat).setOnlineModelConfig(model).setKeywordsFile(keywords.path)
            .setKeywordsScore(WakeRules.SCORE).setKeywordsThreshold(WakeRules.THRESHOLD).build())
        var stream = ks.createStream()
        val n = WakeRules.RATE / 10
        val bytes = ByteArray(n * 2)
        var line: javax.sound.sampled.TargetDataLine? = null
        val boost = WakeRules.Boost()   // (8.4.34) a far-away voice brought up
        val gate = WakeRules.Gate()
        fun close() { runCatching { line?.stop() }; runCatching { line?.close() }; line = null }
        try {
            while (!stop()) {
                if (paused()) { close(); Thread.sleep(200); continue }
                if (line == null) {
                    val l = runCatching { javax.sound.sampled.AudioSystem.getTargetDataLine(format).apply { open(format, n * 8); start() } }.getOrNull()
                    if (l == null) { Thread.sleep(3000); continue }
                    line = l
                    stream.release(); stream = ks.createStream()
                    gate.reset()
                }
                val k = line!!.read(bytes, 0, bytes.size)
                if (k <= 0) { close(); Thread.sleep(500); continue }
                val m = k / 2
                val f = FloatArray(m) { i -> ((bytes[2 * i].toInt() and 0xff) or (bytes[2 * i + 1].toInt() shl 8)).toShort() / 32768f }
                val hear = gate.take(f)   // (8.4.57) silence isn't given to the model
                if (hear.isEmpty()) continue
                for (piece in hear) { boost.apply(piece); stream.acceptWaveform(piece, WakeRules.RATE) }
                while (ks.isReady(stream)) {
                    ks.decode(stream)
                    val word = ks.getResult(stream).keyword
                    if (!word.isNullOrBlank()) { ks.reset(stream); heard(word) }
                }
            }
        } finally {
            close()
            runCatching { stream.release() }
            runCatching { ks.release() }
        }
    }
}
