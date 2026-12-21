package org.omarchy.music

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** (8.4.32, the owner's) Which AI reads the lyrics: Claude (Anthropic) or Gemini (Google), each with your own key. Both
 *  get the same: the mood definitions, the 160 examples, Songs most like this one, the song's title, artist and lyrics. */
object AiServiceRules {
    const val PREF = "moods_ai_service"
    const val CLAUDE = "claude"
    const val GEMINI = "gemini"
    /** Your Gemini key (ends in _token: never in backups or sync, as the Anthropic key). */
    const val GEMINI_KEY = "gemini_token"
    /** The Gemini model chosen ("" the app picks one from your key's list). */
    const val GEMINI_MODEL = "moods_gemini_model"
    const val GEMINI_API = "https://generativelanguage.googleapis.com/v1beta/"
    const val GEMINI_KEYS_URL = "https://aistudio.google.com/apikey"
    const val GEMINI_PRICES_URL = "https://ai.google.dev/gemini-api/docs/pricing"

    fun of(v: String): String = if (v == GEMINI) GEMINI else CLAUDE
    fun name(service: String): String = if (of(service) == GEMINI) "Gemini (Google)" else "Claude (Anthropic)"
    fun account(service: String): String = if (of(service) == GEMINI) "your Google account" else "your Anthropic account"

    /** The models in Google's list ((id, what it can do)) that can read lyrics: Gemini text models only (not embedding,
     *  speech, pictures, live or robotics ones), the newest first, stable ones ahead of previews. */
    fun usable(models: List<Pair<String, List<String>>>): List<String> =
        models.filter { (id, can) -> id.startsWith("gemini-") && "generateContent" in can &&
            NOT_FOR_TEXT.none { it in id } }.map { it.first }.distinct()
            .sortedWith(compareBy<String> { preview(it) }.thenByDescending { version(it) }.thenBy { it })

    private val NOT_FOR_TEXT = listOf("embedding", "tts", "image", "live", "audio", "robotics", "computer-use", "native", "veo", "imagen", "aqa", "learnlm")
    private fun preview(id: String) = "preview" in id || "exp" in id
    private fun version(id: String) = Regex("gemini-(\\d+(?:\\.\\d+)?)").find(id)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

    /** The model the app picks when you haven't: the newest stable Flash-Lite (made for many small jobs, the cheapest),
     *  else the newest Flash, else the first. */
    fun pick(usable: List<String>): String? {
        val stable = usable.filter { !preview(it) }.ifEmpty { usable }
        return stable.firstOrNull { it.endsWith("flash-lite") } ?: stable.firstOrNull { it.endsWith("flash") } ?: stable.firstOrNull()
    }

    /** A Gemini request: the instructions (with the examples) apart from the song, an answer in JSON, thinking kept low. */
    fun body(system: String, ask: String, maxTokens: Int, thinking: Boolean = true): JsonObject = JsonObject(mapOf(
        "systemInstruction" to JsonObject(mapOf("parts" to JsonArray(listOf(JsonObject(mapOf("text" to JsonPrimitive(system))))))),
        "contents" to JsonArray(listOf(JsonObject(mapOf("role" to JsonPrimitive("user"),
            "parts" to JsonArray(listOf(JsonObject(mapOf("text" to JsonPrimitive(ask))))))))),
        "generationConfig" to JsonObject(buildMap {
            put("maxOutputTokens", JsonPrimitive(maxTokens))
            if (system.isNotEmpty()) put("responseMimeType", JsonPrimitive("application/json"))
            if (thinking) put("thinkingConfig", JsonObject(mapOf("thinkingLevel" to JsonPrimitive("LOW"))))
        })))

    /** Gemini's answer's text (its thinking left out), or why there's none. */
    fun answer(res: JsonElement?): Result<String> {
        res["promptFeedback"]["blockReason"].str?.let { return Result.failure(IllegalStateException("Gemini declined to read this song ($it)")) }
        val c = res["candidates"][0] ?: return Result.failure(IllegalStateException("no answer"))
        val text = c["content"]["parts"].list.filter { it["thought"].bool != true }.mapNotNull { it["text"].str }.joinToString("")
        val why = c["finishReason"].str
        if (text.isBlank()) return Result.failure(IllegalStateException(
            if (why != null && why != "STOP") "Gemini gave no answer ($why)" else "no answer"))
        return Result.success(text)
    }

    /** Whether Gemini's error means every song would fail the same way (the key, the account or its allowance): stop. */
    fun stops(code: Int, body: String): Boolean {
        val b = body.lowercase()
        return code == 401 || code == 403 || (code == 400 && ("api key" in b || "api_key" in b)) ||
            (code == 429 && ("quota" in b || "billing" in b))
    }

    /** Thinking set in a way this model doesn't take: sent again without it. */
    fun thinkingRefused(code: Int, body: String): Boolean = code == 400 && "thinking" in body.lowercase()

    fun why(code: Int, message: String): String = when {
        code == 400 && ("api key" in message.lowercase() || "api_key" in message.lowercase()) -> "Google says the key isn't valid (check it was copied whole)"
        code == 401 || code == 403 -> "the key isn't allowed to do this" + if (message.isNotEmpty()) " ($message)" else ""
        code == 429 && ("quota" in message.lowercase() || "billing" in message.lowercase()) ->
            "your Google allowance is used up for now (the free one has daily limits; billing on in Google AI Studio lifts them)"
        code == 429 -> "too many requests at once (it tries again later)"
        code == 404 -> "Google doesn't have that model (choose another under Gemini model)"
        else -> "Google answered $code" + if (message.isNotEmpty()) ": $message" else ""
    }

    const val INFO = "Which AI reads your lyrics: Claude (Anthropic) or Gemini (Google). Each needs its own key and is paid on its own account (Google's may have a free daily allowance). Both are told the same: your mood definitions, the 160 mood examples (16 for each mood), the songs most like the one being read, and the song's title, artist and lyrics. For each song read, those go to the company you choose, nothing else. Songs read already keep their reading; Read the words again reads them with the one chosen now. Which reads moods better can only be told by trying: both are new at this, and it differs from song to song."

    const val MODEL_INFO = "Which Gemini model reads your lyrics. The list is Google's own, fetched with your key (Change…), so it's always the models your key can use; the app starts with the newest Flash-Lite (made for many small jobs, the cheapest). Google's prices per model are on its prices page (Google's prices): the app can't show them, as Google changes them and doesn't give them to apps."
}
