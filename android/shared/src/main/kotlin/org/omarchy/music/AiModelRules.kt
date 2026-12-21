package org.omarchy.music

/** (8.4.28, the owner's) Which Claude model reads the lyrics (Settings › AI reading of lyrics › AI model): Cheapest,
 *  Balanced or Best, each with about what it costs on your Anthropic account, per song and for a library of 4,000
 *  songs (worked out in December 2026 from Anthropic's prices and what the app sends per song: the words, about 700
 *  tokens, and the mood rules with the examples, read from Anthropic's cache after the first song). A song is read
 *  once, so it's paid for once. */
object AiModelRules {
    const val PREF = "moods_ai_model"
    data class Choice(val id: String, val label: String, val model: String, val name: String,
                      val perSong: String, val per4000: String, val about: String,
                      /** (8.4.31) about what a song costs, in cents (for the estimate before reading songs again) */
                      val cents: Double = 0.0)

    val ALL: List<Choice> = listOf(
        Choice("cheapest", "Cheapest", "claude-haiku-5-5", "Claude Haiku 5.5", "under 0.05¢", "about \$1.50",
            "fast and nearly free; good on plain lyrics, more likely to take words at face value", 0.0375),
        Choice("balanced", "Balanced", "claude-sonnet-5-5", "Claude Sonnet 5.5", "about 0.65¢", "about \$26",
            "much better at reading between the lines, at half the Best's price", 0.65),
        Choice("best", "Best", "claude-opus-5-5", "Claude Opus 5.5", "about 1.3¢", "about \$52",
            "the best at what lyrics mean: sad words on a song about getting past them, love songs that never say love, irony", 1.3),
    )
    val DEFAULT: Choice get() = ALL[0]

    /** (8.4.31) About what reading this many songs costs with c: "about $2.40", "under 1¢". */
    fun cost(c: Choice, songs: Int): String {
        val cents = c.cents * songs
        return when {
            cents < 1 -> "under 1¢"
            cents < 100 -> "about %d¢".format(Math.round(cents))
            else -> "about \$%.2f".format(cents / 100)
        }
    }

    fun of(id: String): Choice = ALL.firstOrNull { it.id == id } ?: DEFAULT

    /** "Best: Claude Opus 5.5 · about 1.3¢ a song · about $52 for 4,000 songs" */
    fun line(c: Choice): String = "${c.label}: ${c.name} · ${c.perSong} a song · ${c.per4000} for 4,000 songs"

    /** Whether Anthropic can hand a declined reading on to another model by itself (its newest Opus and Sonnet). */
    fun fallbacks(c: Choice): Boolean = c.model == "claude-opus-5-5" || c.model == "claude-sonnet-5-5"

    const val NOTE = "Costs are about what each model charges your Anthropic account (December 2026 prices): long lyrics cost " +
        "a little more, songs with no words nothing. Every song is read once and never again, so a library is paid for " +
        "once; after that only the songs you add. Changing the model doesn't read again the songs read already."
}
