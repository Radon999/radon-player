package org.omarchy.music

/** (8.4.28, the owner's) Which Claude model reads the lyrics (Settings › AI reading of lyrics › AI model): Cheapest,
 *  Balanced or Best, each with about what it costs on your Anthropic account, per song and for a library of 4,000
 *  songs (worked out in December 2026 from Anthropic's prices and what the app sends per song: the words, about 700
 *  tokens, and the mood rules with the examples, read from Anthropic's cache after the first song). A song is read
 *  once, so it's paid for once. */
object AiModelRules {
    const val PREF = "moods_ai_model"
    data class Choice(val id: String, val label: String, val model: String, val name: String,
                      val perSong: String, val per4000: String, val about: String)

    val ALL: List<Choice> = listOf(
        Choice("cheapest", "Cheapest", "claude-haiku-5-5", "Claude Haiku 5.5", "under 0.05¢", "about \$1",
            "fast and nearly free; good on plain lyrics, more likely to take words at face value"),
        Choice("balanced", "Balanced", "claude-sonnet-5-5", "Claude Sonnet 5.5", "about 0.6¢", "about \$25",
            "much better at reading between the lines, at half the Best's price"),
        Choice("best", "Best", "claude-opus-5-5", "Claude Opus 5.5", "about 1.2¢", "about \$45",
            "the best at what lyrics mean: sad words on a song about getting past them, love songs that never say love, irony"),
    )
    val DEFAULT: Choice get() = ALL[0]

    fun of(id: String): Choice = ALL.firstOrNull { it.id == id } ?: DEFAULT

    /** "Best: Claude Opus 5.5 · about 1.2¢ a song · about $45 for 4,000 songs" */
    fun line(c: Choice): String = "${c.label}: ${c.name} · ${c.perSong} a song · ${c.per4000} for 4,000 songs"

    /** Whether Anthropic can hand a declined reading on to another model by itself (its newest Opus and Sonnet). */
    fun fallbacks(c: Choice): Boolean = c.model == "claude-opus-5-5" || c.model == "claude-sonnet-5-5"

    const val NOTE = "Costs are about what each model charges your Anthropic account (December 2026 prices): long lyrics cost " +
        "a little more, songs with no words nothing. Every song is read once and never again, so a library is paid for " +
        "once; after that only the songs you add. Changing the model doesn't read again the songs read already."
}
