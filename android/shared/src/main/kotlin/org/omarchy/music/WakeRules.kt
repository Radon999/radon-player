package org.omarchy.music

/** (8.4.33, the owner's) Hands-free: the two wake words, "Hey DJ" and "Hey Radon", both always listened for (DJ tab ›
 *  Hands-free). A small model (about 18 MB, fetched once) runs on the device itself and only listens for these: nothing
 *  is sent anywhere. Once it hears one: a beep, and the command is heard as the DJ's answers are (VoiceCommands does it).
 *
 *  The phrases are written in the model's own word pieces (its bpe.model, worked out once with sentencepiece). Besides the
 *  plain spellings there are the ones the model actually hears for them in natural speech ("why raid on" for "hey
 *  Radon"): tested on clips of two natural voices, 7 of 8 wake phrases were heard and none of 12 look-alikes ("the
 *  radio is on today", "hey, did you see Jay?", "hey Ray, done?"). */
object WakeRules {
    const val URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/kws-models/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2"
    const val DIR = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01"
    const val SIZE = "about 18 MB"
    const val ENCODER = "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    const val DECODER = "decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    const val JOINER = "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"
    const val TOKENS = "tokens.txt"
    const val KEYWORDS_FILE = "radon-wake-words.txt"
    const val RATE = 16000
    /** How sure it must be (lower: hears more), and how much the phrases are favoured: the most sensitive of the settings
     *  tried, which still heard no look-alike, and heard 5 of 8 with noise 10 dB under the voice (the default: 3). */
    // (8.4.34, the owner's: "a little more sensitive") 0.08 / 2.5 before. Tried on the same spoken clips with loud noise
    // under them (5 dB): 5 of 8 heard, not 2; with no noise 7 of 8 either way; one false wake in 36 tries.
    // (8.4.34, the owner's, from the car: "I had to be very loud and move the phone to my face") 0.035 / 3.5, with the
    // voice brought up to a steady level first ([Boost]). Tried with the voice far away (quiet) and noise as loud as
    // the voice or close to it: 6 of 8 heard with the noise 5 dB under the voice (4 before), 3 of 8 with it as loud
    // (2 before); no false wake in two minutes of noise, one of the 12 look-alikes, as before.
    const val THRESHOLD = 0.035f
    const val SCORE = 3.5f
    /** Settings key (phone): answers heard through Bluetooth headphones' or a car's microphone (on at first). */
    const val HEADSET_MIC = "hands_free_headset_mic"
    /** Settings key: Hands-free on (off at first: the microphone stays on while it is). */
    const val PREF = "hands_free"
    /** After a wake word, none again for this long (the same "Hey DJ" heard twice, or the command's own words). */
    const val QUIET_MS = 3000L

    /** (8.4.34) A quiet, far-away voice brought up to a steady level before the model hears it, as a person turns
     *  their ear: each tenth of a second is made louder (up to [MAX_GAIN] times) towards [TARGET], rising fast to a loud
     *  sound and easing off slowly, so the words of one phrase keep the same level. One per microphone. */
    class Boost {
        private var gain = 1f
        private var level = 1e-4f
        /** f[0 until n], made louder in place. */
        fun apply(f: FloatArray, n: Int = f.size) {
            var sum = 0.0
            for (i in 0 until n) sum += f[i] * f[i]
            val rms = kotlin.math.sqrt(sum / maxOf(1, n)).toFloat() + 1e-6f
            level = maxOf(rms, level * 0.9f)
            val want = minOf(MAX_GAIN, TARGET / level)
            gain += (want - gain) * 0.3f
            for (i in 0 until n) f[i] = (f[i] * gain).coerceIn(-1f, 1f)
        }
    }
    const val TARGET = 0.1f
    const val MAX_GAIN = 20f

    /** (word pieces, the wake word they mean) */
    val PHRASES: List<Pair<String, String>> = listOf(
        "▁HE Y ▁ D ▁ J" to "hey dj",
        "▁HE Y ▁ D J" to "hey dj",
        "▁HE Y ▁DE E J A Y" to "hey dj",
        "▁HE Y ▁DE E ▁JA Y" to "hey dj",
        "▁WHY ▁ D ▁ J" to "hey dj",
        "▁WHY ▁DE E ▁JA Y" to "hey dj",
        "▁HE Y ▁RA D ON" to "hey radon",
        "▁HE Y ▁RA Y D ON" to "hey radon",
        "▁HE Y ▁RA ID ▁ON" to "hey radon",
        "▁HE Y ▁RE AD ▁ON" to "hey radon",
        "▁WHY ▁RA ID ▁ON" to "hey radon",
        "▁WHY ▁RE AD ▁ON" to "hey radon",
        "▁WHY ▁RA D ON" to "hey radon",
    )

    /** The keywords file the spotter reads: one phrase a line, with the wake word it means after @. */
    fun keywordsText(): String = PHRASES.joinToString("") { (p, w) -> "$p @${w.replace(' ', '_')}\n" }

    /** The wake word a spotted keyword means ("hey_dj": "hey dj"), or null. */
    fun wakeOf(keyword: String?): String? = keyword?.trim()?.lowercase()?.replace('_', ' ')?.takeIf { it in VoiceCommandRules.WAKE }
}
