package org.omarchy.music

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** (The owner's, 30 Dec 2026) The new mood scan: what's measured of a whole song, kept small, and the moods given from it. */
class MoodModelTest {
    /** A made-up song: a few notes with a hit every beat, [rate] samples a second in [ch] channels. */
    private fun song(rate: Int, ch: Int, secs: Int, beat: Double, loud: Double): FloatArray {
        val n = rate * secs; val out = FloatArray(n * ch); val r = java.util.Random(7); var noise = 0.0
        for (i in 0 until n) {
            val t = i / rate.toDouble(); val into = t % beat
            noise = 0.7 * noise + 0.3 * (r.nextDouble() * 2 - 1)
            val v = loud * (0.25 * sin(2 * PI * 220 * t) + 0.2 * sin(2 * PI * (if ((t / 2).toInt() % 2 == 0) 330.0 else 392.0) * t) +
                0.5 * Math.exp(-into * 25) * sin(2 * PI * 70 * t))
            for (c in 0 until ch) out[i * ch + c] = v.toFloat()
        }
        return out
    }
    private fun hear(rate: Int, ch: Int, secs: Int = 30, beat: Double = 0.5, loud: Double = 0.8): SoundFeatures {
        val x = song(rate, ch, secs, beat, loud); val h = SongHearing(rate, ch); val part = 4096 * ch; var at = 0
        while (at < x.size) { val n = minOf(part, x.size - at); h.feed(x.copyOfRange(at, at + n), n); at += n }
        return h.result()!!
    }

    @Test fun thePhoneAndThePcHearTheSame() {
        val pc = hear(22050, 2); val phone = hear(44100, 2); val other = hear(48000, 2)
        assertEquals(186, pc.ear.length)
        val a = EarCode.read(pc.ear)!!
        assertEquals(SongEar.NAMES.size, a.size)
        for (f in listOf(phone, other)) {
            assertEquals(pc.loud, f.loud, 0.2); assertEquals(pc.bpm, f.bpm, 1.0); assertEquals(pc.bright, f.bright, 60.0)
            val b = EarCode.read(f.ear)!!
            val near = a.indices.count { abs(a[it] - b[it]) <= 0.05 * maxOf(1.0, abs(a[it])) }
            assertTrue("$near of ${a.size} alike", near >= a.size * 9 / 10)
        }
    }

    @Test fun theNumbersAreKeptAsTheyWereReadAgain() {
        val f = hear(22050, 2); val back = EarCode.read(f.ear)!!
        assertEquals(f.ear, EarCode.write(back))   // written again: the same letters
        assertNull(EarCode.read("")); assertNull(EarCode.read(EarCode.TOO_SHORT)); assertNull(EarCode.read("not numbers"))
        // too short to have them: heard all the same, and not heard again for them
        assertEquals(EarCode.TOO_SHORT, hear(22050, 2, secs = 6).ear)
    }

    private val sadWords = LyricsReading(mood = "Sad", confidence = 0.95, by = "ai", valence = -0.8, energy = 0.2, scores = mapOf("Sad" to 0.95, "Romantic" to 0.2))

    @Test fun theModelIsThereAndReadsEveryMood() {
        assertTrue(MoodModel.ready)
        val x = MoodModel.inputs(hear(22050, 2), sadWords, "Indie", mapOf("indie" to 100), 200.0)!!
        val p = MoodModel.likely(x)
        assertEquals(MoodRules.ALL.toSet() + MoodRules.AXIS.map { "$it no words" }, p.keys)
        assertTrue(p.values.all { it in 0.0..1.0 })
        assertEquals(emptyMap<String, Double>(), MoodModel.likely(FloatArray(3)))
        assertNull(MoodModel.inputs(SoundFeatures(), sadWords, "", emptyMap(), 200.0))   // not heard by the new scan
    }

    @Test fun everySongIsOneOfCalmGroovyAndEnergeticAndHasOneFeeling() {
        val reads = listOf(sadWords, LyricsReading(mood = "Happy", confidence = 0.9, by = "ai", valence = 0.9, energy = 0.8, scores = mapOf("Happy" to 0.9)),
            LyricsReading(mood = "Happy", confidence = 0.9, by = "ai", scores = mapOf("Happy" to 0.7, "Sad" to 0.7, "Dreamy" to 0.8, "Focus" to 0.8, "Romantic" to 0.9)),
            LyricsReading(mood = "Friendship", confidence = 0.9, by = "ai", scores = mapOf("Friendship" to 0.9, "Romantic" to 0.6), themes = listOf("friends")),
            LyricsReading(instrumental = true, confidence = 1.0, by = "words"), LyricsReading(mood = "Sad", confidence = 0.6, by = "words", scores = mapOf("Sad" to 0.6)), null)
        for (f in listOf(hear(22050, 2), hear(22050, 2, beat = 1.2, loud = 0.1), hear(22050, 2, beat = 0.3, loud = 1.2))) for (w in reads) {
            val j = MoodModel.judge(f, "Pop", emptyMap(), mapOf("pop" to 1.0), w, seconds = 200.0); val m = j.moods.map { it.first }
            assertTrue(j.byModel)
            assertEquals("$m", 1, m.count { it in MoodRules.AXIS })
            assertTrue("$m", m.count { it in setOf("Happy", "Bittersweet", "Sad") } <= 1)
            assertTrue("$m", m.size <= MoodRules.MOST && m.toSet().size == m.size)
            assertFalse("$m", "Romantic" in m && "Friendship" in m)
            assertFalse("$m", "Sad" in m && "Energetic" in m)
            assertEquals(j.moods.map { it.second }.sortedDescending(), j.moods.map { it.second })
            assertTrue(j.confidence in 0.0..1.0 && j.moods.all { it.second in 0.0..1.0 })
        }
        assertTrue("Sad" in MoodModel.judge(hear(22050, 2, beat = 1.2, loud = 0.1), "", emptyMap(), emptyMap(), sadWords).moods.map { it.first })
    }

    @Test fun theOlderRulesGoOnWhereTheModelCantSay() {
        val f = hear(22050, 2)
        val old = f.copy(ear = "")
        assertEquals(MoodRules.judge(old, "Pop", words = sadWords), MoodModel.judge(old, "Pop", emptyMap(), emptyMap(), sadWords))
        assertEquals(MoodRules.judge(f, "Pop", words = sadWords, soundtrack = true), MoodModel.judge(f, "Pop", emptyMap(), emptyMap(), sadWords, soundtrack = true))
        assertFalse(MoodModel.judge(f.copy(ear = EarCode.TOO_SHORT), "Pop", emptyMap(), emptyMap(), sadWords).byModel)
    }

    @Test fun whyItHasAMoodAndWhatTheScanWillDo() {
        assertEquals(listOf("Calm: 82% likely, by its whole sound, its words and its artist, learnt from over a thousand songs marked by hand"),
            MoodWhyRules.lines(listOf("Calm"), mapOf("Calm" to mapOf(MoodModel.LEARNT to 0.82))))
        assertEquals("3 new songs to hear, 40 songs to hear once more for the new scan, 2 songs' words to read", MoodRules.scanPlanText(43, 2, 43, 40))
        assertEquals("1 song to hear once more for the new scan", MoodRules.scanPlanText(1, 0, 1, 1))
    }
}
