package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which lyrics get English under them, and the translator's answer read back line by line (made-up lines, not songs). */
class LyricTranslateRulesTest {
    private val japanese = listOf("[Verse 1]", "朝の光が窓に差す", "君の声を探してる", "Never give up", "空はまだ青い")
    private val chinese = listOf("我在雨中等你", "灯光照着小路", "明天会更好")
    private val spanish = listOf("Camino solo por la calle vacía", "La luna me mira desde el cielo", "Quiero volver a casa contigo",
        "Las estrellas cantan una canción", "Mañana será otro día para mí")
    private val english = listOf("I walk alone down the empty street", "The moon is looking at me tonight",
        "I want to go back home with you", "And the stars are singing all night long")

    @Test fun otherLanguagesNeedIt() {
        assertTrue(LyricTranslateRules.needs(japanese))
        assertTrue(LyricTranslateRules.needs(chinese))
        assertTrue(LyricTranslateRules.needs(spanish))
    }

    @Test fun englishDoesNot() {
        assertFalse(LyricTranslateRules.needs(english))
        assertFalse(LyricTranslateRules.needs(emptyList()))
    }

    @Test fun lyricsThatAlreadyHaveEnglishUnderThemAreLeft() {
        val done = listOf("朝の光が窓に差す", "The morning light is coming through the window",
            "君の声を探してる", "I am looking for your voice")
        assertFalse(LyricTranslateRules.needs(done))
    }

    @Test fun onlyTheLinesNotInEnglishAreSent() {
        assertEquals(listOf("朝の光が窓に差す", "君の声を探してる", "空はまだ青い"), LyricTranslateRules.toSend(japanese + "朝の光が窓に差す"))
    }

    @Test fun longLyricsGoInGroups() {
        val gs = LyricTranslateRules.groups(List(10) { "あ".repeat(100) }, 250)
        assertEquals(5, gs.size)
        assertTrue(gs.all { it.size == 2 })
    }

    @Test fun answerReadLineByLineWithHowItSounds() {
        val sent = listOf("我在雨中等你", "明天会更好")
        val answer = JSON.parseToJsonElement("""[[["I am waiting for you in the rain\n","我在雨中等你\n",null,null,3],
            ["Tomorrow will be better","明天会更好",null,null,3],[null,null,null,"Wǒ zài yǔ zhōng děng nǐ\nmíngtiān huì gèng hǎo"]],null,"zh-CN"]""")
        val back = LyricTranslateRules.read(answer, sent)!!
        assertEquals(listOf("I am waiting for you in the rain", "Tomorrow will be better"), back.english)
        assertEquals("míngtiān huì gèng hǎo", back.sound?.get(1))
        assertEquals("zh-CN", back.lang)
    }

    @Test fun howItSoundsDroppedWhenNotLineByLine() {
        val sent = listOf("朝の光", "君の声")
        val answer = JSON.parseToJsonElement("""[[["Morning light\n","朝の光\n"],["Your voice","君の声"],[null,null,null,"Asa no hikari kimi no koe"]],null,"ja"]""")
        val back = LyricTranslateRules.read(answer, sent)!!
        assertEquals(listOf("Morning light", "Your voice"), back.english)
        assertNull(back.sound)
    }

    @Test fun answerWithTheWrongNumberOfLinesIsNotUsed() {
        val answer = JSON.parseToJsonElement("""[[["Morning light and your voice","朝の光\n君の声"]],null,"ja"]""")
        assertNull(LyricTranslateRules.read(answer, listOf("朝の光", "君の声")))
    }

    @Test fun nothingShownWhenItAddsNothing() {
        assertNull(LyricTranslateRules.shown("Kimi no koe", "Kimi no koe"))   // romaji the translator couldn't read
        assertEquals("Your voice", LyricTranslateRules.shown("君の声", "Your voice"))
        assertNull(LyricTranslateRules.sound("Camino solo", "Camino solo", "I walk alone"))   // English letters: no sound line
        assertEquals("Kimi no koe", LyricTranslateRules.sound("君の声", "Kimi no koe", "Your voice"))
    }

    private val romaji = listOf("Asa no hikari ga mado ni sasu", "Kimi no koe wo sagashiteru", "Sora wa mada aoi",
        "Itsumo issho ni aruite yuku yo", "Kokoro no naka de never give up")

    @Test fun romajiNeedsIt() {
        assertTrue(LyricTranslateRules.needs(romaji))
        assertFalse(LyricTranslateRules.romaji(english.flatMap { it.lowercase().split(" ") }))
    }

    @Test fun romajiTurnedIntoHiragana() {
        assertEquals("あさ の ひかり が まど に さす", LyricTranslateRules.kana("Asa no hikari ga mado ni sasu"))
        assertEquals("そら は まだ あおい", LyricTranslateRules.kana("Sora wa mada aoi"))
        assertEquals("いっしょ", LyricTranslateRules.kanaWord("issho"))
        assertEquals("こんにちわ", LyricTranslateRules.kanaWord("konnichiwa"))
        assertEquals("しんじつ", LyricTranslateRules.kanaWord("shinjitsu"))
        assertEquals("まってるんだ", LyricTranslateRules.kanaWord("matterunda"))
        assertEquals("きょう", LyricTranslateRules.kanaWord("kyou"))
        assertNull(LyricTranslateRules.kanaWord("dreamer"))
    }

    @Test fun englishWordsInARomajiLineStay() {
        assertEquals("こころ の なか で never give up", LyricTranslateRules.kana("Kokoro no naka de never give up"))
        assertNull(LyricTranslateRules.kana("I walk alone down the empty street"))
    }
}
