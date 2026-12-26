package org.omarchy.music

/** (8.4.33, the owner's) Hands-free: the wake word "Hey DJ, listen" (8.4.35; "Hey DJ" before), always listened for (DJ tab ›
 *  Hands-free). A small model (about 18 MB, fetched once) runs on the device itself and only listens for these: nothing
 *  is sent anywhere. Once it hears one: a beep, and the command is heard as the DJ's answers are (VoiceCommands does it).
 *
 *  The phrases are written in the model's own word pieces (its bpe.model, worked out once with sentencepiece). Besides the
 *  plain spellings there are the ones the model actually hears for them in natural speech ("why raid on" for "hey
 *  Radon", dropped in 8.4.36: the owner had it wake by itself once): tested on clips of two natural voices, 7 of 8 wake phrases were heard and none of 12 look-alikes ("the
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
    // (8.4.35, the owner's: "make it as sensitive as possible… even in loud noise", and "Hey DJ" became "Hey DJ,
    // listen", since a song of theirs says "hey DJ") the most sensitive tried: 0.005 / 6.0 (0.035 / 3.5 before). On 36
    // spoken wake phrases (two voices, three speeds) and 60 look-alikes: clean, 34 heard; the voice quiet with noise 5 dB
    // under it, 28 heard (23 before); noise as loud as the voice, 13 (10). False wakes: 5 of the 60 look-alikes at the
    // noisiest, none in three minutes of noise alone, and a plain "Hey DJ" never.
    const val THRESHOLD = 0.005f
    const val SCORE = 6.0f
    /** Settings key (phone): answers heard through Bluetooth headphones' or a car's microphone (on at first). */
    const val HEADSET_MIC = "hands_free_headset_mic"
    /** Settings key: Hands-free on (off at first: the microphone stays on while it is). */
    const val PREF = "hands_free"
    /** (8.4.57, the owner's: "deactivate wake word listening… to save battery") Hands-free by the buttons only: the
     *  microphone isn't listened to for "Hey DJ, listen" (that hearing runs all the time and is what costs battery);
     *  pause then Next (in the app too), and Next then Previous on headphones or in the car, still make the DJ listen. */
    const val BUTTONS_ONLY = "hands_free_buttons_only"
    /** Whether the microphone is listened to for the wake words: Hands-free on, and not by the buttons only. */
    fun listens(handsFree: Boolean, buttonsOnly: Boolean): Boolean = handsFree && !buttonsOnly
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

    /** (8.4.57, the owner's: "it only listens if it hears noise, and if it's silent, it does not listen") Hearing the
     *  wake words takes steady work from the device, all day. While the microphone hears next to nothing (under [QUIET],
     *  about a quiet room), its sound isn't given to the model at all. The last second is always kept ([PRE] tenths of
     *  a second), and when a sound comes it goes to the model first, so "Hey" isn't lost and the wake words are heard the
     *  first time they're said. After the last sound the model keeps hearing for three more seconds ([HANG]). With music
     *  or talk in the room the microphone always hears something, and everything is heard as before. One per microphone. */
    class Gate {
        private val pre = ArrayDeque<FloatArray>()
        private var open = 0
        /** Whether the model is hearing now (for a test). */
        val hearing get() = open > 0
        /** A tenth of a second from the microphone ([chunk], as it came: before [Boost]): the pieces for the model to
         *  hear now, oldest first (the kept second and this one when a sound has just come; this one while hearing;
         *  none in silence). The pieces are the caller's to change. */
        fun take(chunk: FloatArray): List<FloatArray> {
            var sum = 0.0
            for (x in chunk) sum += x * x
            val loud = kotlin.math.sqrt(sum / maxOf(1, chunk.size)) >= QUIET
            if (loud) {
                val was = open
                open = HANG
                if (was > 0) return listOf(chunk)
                val out = pre.toList() + listOf(chunk)
                pre.clear()
                return out
            }
            if (open > 0) { open--; return listOf(chunk) }
            pre.addLast(chunk)
            while (pre.size > PRE) pre.removeFirst()
            return emptyList()
        }
        /** The microphone was let go: what was kept is from before. */
        fun reset() { pre.clear(); open = 0 }
    }
    /** Quieter than this (the sound's level over a tenth of a second, 1: full) is silence: about -50 dB, a quiet room. */
    const val QUIET = 0.003
    const val PRE = 10
    const val HANG = 30

    /** (word pieces, the wake word they mean) */
    val PHRASES: List<Pair<String, String>> = listOf(
        "▁HE Y ▁ D ▁ J ▁LI S T EN" to "hey dj listen",
        "▁HE Y ▁ D J ▁LI S T EN" to "hey dj listen",
        "▁HE Y ▁DE E J A Y ▁LI S T EN" to "hey dj listen",
        "▁HE Y ▁DE E ▁JA Y ▁LI S T EN" to "hey dj listen",
        "▁WHY ▁ D ▁ J ▁LI S T EN" to "hey dj listen",
        "▁WHY ▁DE E ▁JA Y ▁LI S T EN" to "hey dj listen",
        "▁HE Y ▁ D ▁ J ▁LI S S EN" to "hey dj listen",
    )

    /** The keywords file the spotter reads: one phrase a line, with the wake word it means after @. */
    fun keywordsText(): String = PHRASES.joinToString("") { (p, w) -> "$p @${w.replace(' ', '_')}\n" }

    /** The wake word a spotted keyword means ("hey_dj": "hey dj"), or null. */
    fun wakeOf(keyword: String?): String? = keyword?.trim()?.lowercase()?.replace('_', ' ')?.takeIf { it in VoiceCommandRules.WAKE }
}
