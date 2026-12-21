package org.omarchy.music

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiServiceRulesTest {
    private val r = AiServiceRules

    @Test fun onlyModelsThatReadText() {
        val list = listOf("gemini-2.5-flash" to listOf("generateContent"), "gemini-3.5-flash-lite" to listOf("generateContent", "countTokens"),
            "gemini-3.8-flash" to listOf("generateContent"), "gemini-embedding-001" to listOf("embedContent"),
            "gemini-3.5-flash-preview-tts" to listOf("generateContent"), "gemini-4-pro-preview" to listOf("generateContent"),
            "text-bison" to listOf("generateContent"))
        val u = r.usable(list)
        assertEquals(listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-4-pro-preview"), u)
        assertEquals("gemini-3.5-flash-lite", r.pick(u))
        assertEquals("gemini-3.8-flash", r.pick(listOf("gemini-3.8-flash", "gemini-2.5-pro")))
        assertEquals(null, r.pick(emptyList()))
    }

    @Test fun theAnswerWithoutItsThinking() {
        val ok = Json.parseToJsonElement("""{"candidates":[{"content":{"parts":[{"text":"thinking...","thought":true},{"text":"{\"mood\":\"Happy\"}"}]},"finishReason":"STOP"}]}""")
        assertEquals("{\"mood\":\"Happy\"}", r.answer(ok).getOrThrow())
        val blocked = Json.parseToJsonElement("""{"promptFeedback":{"blockReason":"SAFETY"}}""")
        assertTrue(r.answer(blocked).exceptionOrNull()!!.message!!.contains("declined"))
        val empty = Json.parseToJsonElement("""{"candidates":[{"finishReason":"RECITATION"}]}""")
        assertTrue(r.answer(empty).exceptionOrNull()!!.message!!.contains("RECITATION"))
    }

    @Test fun whenToStop() {
        assertTrue(r.stops(400, """{"error":{"message":"API key not valid. Please pass a valid API key."}}"""))
        assertTrue(r.stops(429, """{"error":{"message":"You exceeded your current quota"}}"""))
        assertTrue(!r.stops(429, """{"error":{"message":"Resource exhausted, try later"}}"""))
        assertTrue(!r.stops(500, ""))
        assertTrue(r.thinkingRefused(400, "thinking_level is not supported for this model"))
    }

    @Test fun theRequest() {
        val b = r.body("rules", "Song: x", 4000).toString()
        assertTrue("\"systemInstruction\"" in b && "\"thinkingLevel\":\"LOW\"" in b && "application/json" in b)
        assertTrue("thinkingConfig" !in r.body("rules", "x", 4000, thinking = false).toString())
        assertEquals("claude", r.of("")); assertEquals("gemini", r.of("gemini"))
    }

    @Test fun theKeyStaysOnTheDevice() = assertTrue(BackupMerge.isSignIn(AiServiceRules.GEMINI_KEY))
}
