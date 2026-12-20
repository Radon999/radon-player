package org.omarchy.music

import java.util.Locale
import kotlin.math.exp

/** What a song's words say about its mood: its mood ("" when the words don't say clearly), a second one, how sure
 *  (0–1), how glad or gloomy (valence, -1…1) and how calm or charged (energy, 0…1) the words are, a few themes
 *  (heartbreak, night, money…), and who read them ("words": the reader on this device, "ai": the AI reading).
 *  scores: how much the words say each mood (0–1, every mood; a mood left out is 0), version: which reader made it
 *  (a word reading older than [LyricsMood.VERSION] is read again), meaning: the AI's one line about what the singer
 *  means ("" none). instrumental: no words to read (the sound alone decides). Kept in the file's MOOD_LYRICS tag as
 *  one line, see [tag]. */
data class LyricsReading(val mood: String = "", val second: String = "", val confidence: Double = 0.0,
                         val valence: Double = 0.0, val energy: Double = 0.5, val themes: List<String> = emptyList(),
                         val by: String = "words", val instrumental: Boolean = false,
                         val scores: Map<String, Double> = emptyMap(), val version: Int = LyricsMood.VERSION,
                         val meaning: String = "") {

    /** Read by an older word reader: worth reading again. */
    val outdated: Boolean get() = by == "words" && !instrumental && version < LyricsMood.VERSION
    /** (8.4.3) Read by the AI before it had the owner's definitions of the moods (and before Groovy): read again, by the
     *  AI, when it's on. */
    val aiOutdated: Boolean get() = by == "ai" && !instrumental && version < LyricsMood.AI_VERSION

    /** Which of two readings of the same song to keep: the AI's, then the current reader's, then an old one's. */
    val rank: Int get() = when { by == "ai" -> 3; instrumental || version >= LyricsMood.VERSION -> 2; else -> 1 }

    /** The MOOD_LYRICS tag's text: "Sad;0.82;second=Dark;valence=-0.60;energy=0.30;themes=heartbreak,night;by=words;v=2;
     *  scores=Sad:0.82,Dark:0.40,Calm:0.20". An instrumental: "Instrumental;1.00;by=words". Words that say no mood
     *  clearly: "None;0.10;…". The parts after the first two are name=value, so an older app reads the start and skips
     *  the rest. */
    fun tag(): String {
        if (instrumental) return "Instrumental;1.00;by=$by"
        val parts = arrayListOf(mood.ifEmpty { "None" }, fmt(confidence))
        if (second.isNotEmpty()) parts += "second=$second"
        parts += "valence=" + fmt(valence)
        parts += "energy=" + fmt(energy)
        if (themes.isNotEmpty()) parts += "themes=" + themes.joinToString(",")
        parts += "by=$by"
        if (version > 1) parts += "v=$version"
        val s = MoodRules.ALL.mapNotNull { m -> scores[m]?.takeIf { it >= MIN_SCORE }?.let { "$m:" + fmt(it) } }
        if (s.isNotEmpty()) parts += "scores=" + s.joinToString(",")
        if (meaning.isNotBlank()) parts += "meaning=" + cleanMeaning(meaning)
        return parts.joinToString(";")
    }

    /** The points the words give the moods, for [MoodRules.judge]: every mood by its score (the surer the reading, the
     *  more they count); an older reading without scores: its mood by how sure, its second a bit less. */
    fun points(): Map<String, Double> {
        if (instrumental || confidence <= 0) return emptyMap()
        if (scores.isNotEmpty()) {
            val k = 0.6 + 0.4 * confidence.coerceIn(0.0, 1.0)
            val out = MoodRules.fold(scores).filter { it.key in MoodRules.ALL && it.value >= 0.1 }.mapValues { it.value.coerceIn(0.0, 1.0) * k }
            return withFriendship(out)
        }
        if (mood !in MoodRules.ALL) return emptyMap()
        val out = linkedMapOf(mood to confidence)
        if (second in MoodRules.ALL && second != mood) out[second] = 0.6 * confidence
        return out
    }

    /** (8.4.25) A reading made before Friendship was a mood has no score for it, only its themes (the word reader's
     *  "friends", the AI's "friendship", "loyalty", "brotherhood"…): those give it, so songs already read get Friendship
     *  without reading their words again (a theme on top counts more than one further down). */
    private fun withFriendship(p: Map<String, Double>): Map<String, Double> {
        if (MoodRules.FRIENDSHIP in scores) return p
        val at = themes.indexOfFirst { friendTheme(it) }
        if (at < 0) return p
        val v = (if (at == 0) 0.6 else 0.45) * (0.6 + 0.4 * confidence.coerceIn(0.0, 1.0))
        return p + (MoodRules.FRIENDSHIP to maxOf(v, p[MoodRules.FRIENDSHIP] ?: 0.0))
    }

    companion object {
        /** (8.4.25) A theme about friendship (the word reader's or the AI's own words for it). */
        fun friendTheme(t: String): Boolean {
            val x = t.lowercase().replace("girlfriend", "").replace("boyfriend", "").replace("friends with benefits", "")
            return listOf("friend", "brotherhood", "sisterhood", "loyalty", "camaraderie", "companionship", "solidarity",
                "sibling", "brother", "sister", "standing by", "having someone's back").any { it in x }
        }

        /** Scores under this are left out of the tag (and of readings): they say nothing. */
        const val MIN_SCORE = 0.05

        private fun fmt(v: Double) = String.format(Locale.ROOT, "%.2f", v)
        private fun round(v: Double) = Math.round(v * 100) / 100.0

        /** A meaning as the tag can hold it: one line, no ";" (the tag's separator), not too long. */
        fun cleanMeaning(s: String): String = s.replace(Regex("[;\\r\\n\\t]+"), ",").replace(Regex("\\s+"), " ").trim().take(140)

        /** A reading from every mood's score (the AI's answer, or the word reader's): its mood is the top one when it says
         *  enough (0.3), its second the next when that's close (0.6 of it). confidence: as given, else from how high the
         *  top score is. */
        fun fromScores(raw: Map<String, Double>, valence: Double, energy: Double, themes: List<String>, by: String,
                       confidence: Double? = null, meaning: String = "", version: Int = LyricsMood.VERSION): LyricsReading {
            val scores = MoodRules.fold(raw).filterKeys { it in MoodRules.ALL }.mapValues { round(it.value.coerceIn(0.0, 1.0)) }.filterValues { it >= MIN_SCORE }
            val ranked = scores.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { MoodRules.ALL.indexOf(it.key) })
            val top = ranked.getOrNull(0)?.takeIf { it.value >= 0.3 }
            val second = ranked.getOrNull(1)?.takeIf { top != null && it.value >= 0.3 && it.value >= 0.6 * top.value }
            val sure = (confidence ?: (0.3 + 0.6 * (top?.value ?: 0.0))).coerceIn(0.0, 1.0)
            return LyricsReading(top?.key.orEmpty(), second?.key.orEmpty(), round(sure), round(valence.coerceIn(-1.0, 1.0)),
                round(energy.coerceIn(0.0, 1.0)), themes, by, scores = scores, version = version, meaning = cleanMeaning(meaning))
        }

        /** A MOOD_LYRICS tag read back (see [tag]); null if it isn't one. A tag without "v=" is the first reader's (version 1). */
        fun parse(text: String?): LyricsReading? {
            val parts = text?.trim()?.split(';')?.map { it.trim() }?.takeIf { it.size >= 2 } ?: return null
            val first = parts[0]
            val sure = parts[1].toDoubleOrNull() ?: return null
            val kv = parts.drop(2).filter { '=' in it }.associate { it.substringBefore('=').trim().lowercase() to it.substringAfter('=').trim() }
            val by = kv["by"].orEmpty().ifEmpty { "words" }
            if (first.equals("Instrumental", true)) return LyricsReading(by = by, instrumental = true, confidence = 1.0)
            // (8.4: a reading written when Party and Hype were moods reads them as Energetic)
            fun ours(x: String?) = x?.let { MoodRules.canon(it) }?.let { c -> MoodRules.ALL.firstOrNull { it.equals(c, true) } }
            val mood = ours(first) ?: if (first.equals("None", true)) "" else return null
            val rawScores = kv["scores"].orEmpty().split(',').mapNotNull { p ->
                ours(p.substringBefore(':').trim()) ?: return@mapNotNull null
                val v = p.substringAfter(':', "").trim().toDoubleOrNull() ?: return@mapNotNull null
                p.substringBefore(':').trim() to v.coerceIn(0.0, 1.0)
            }.toMap()
            val valence = kv["valence"]?.toDoubleOrNull()?.coerceIn(-1.0, 1.0) ?: 0.0
            val themes = kv["themes"].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val old = LyricsOld.isOld(rawScores)
            val scores = (if (old) LyricsOld.translate(rawScores, valence, themes) else MoodRules.fold(rawScores)).filterKeys { it in MoodRules.ALL }
            fun said(x: String?): String = if (old) LyricsOld.moodOf(x, valence) else ours(x).orEmpty()
            val main = if (old && first.isNotEmpty() && !first.equals("None", true)) said(first) else mood
            return LyricsReading(main, said(kv["second"]).takeIf { it != main }.orEmpty(), sure.coerceIn(0.0, 1.0),
                valence, kv["energy"]?.toDoubleOrNull()?.coerceIn(0.0, 1.0) ?: 0.5,
                themes, by, scores = scores, version = kv["v"]?.toIntOrNull() ?: 1, meaning = kv["meaning"].orEmpty())
        }
    }
}

/** Reads a song's mood from its words, on the device, with nothing sent anywhere. It reads lines and phrases, not only
 *  single words:
 *  - phrases first (our own list, below): "wash my blues away" is relief, not sadness; "can't stop smiling" is glad;
 *    "break my heart" is sad. A phrase's words aren't counted again one by one.
 *  - then single words (our own word lists): "not", "never", "don't"… turn the next few words around (within the same
 *    part of the line), "so", "really"… make the next one count more. "Blue" and "blues" lean sad only when nothing
 *    glad is said around them.
 *  - a line sung again (a chorus) counts more than a line sung once, but not in full each time; a line after "but now"
 *    or with "anymore" counts more, a line about "used to" less (it's the past).
 *  - a mood said across many lines counts more than one line full of it (each line can only give so much).
 *  - a song telling someone else's story (he, she, they) is read a bit less surely than one about "I" and "you".
 *  Every mood gets a score (0–1), and the words' valence and energy follow from them. */
object LyricsMood {
    /** The reader's version, kept in the tag: readings by an older one are read again. */
    const val VERSION = 3   // 3 (8.4.1): fewer everyday phrases count as Focus
    /** (8.4.3) The AI reading's version: 4, with the owner's definitions of every mood and their examples. 5 (8.4.4):
     *  Focus only for songs made to fire you up, with the owner's songs that are and aren't. */
    const val AI_VERSION = 5

    /** Where each mood sits: (valence -1…1, energy 0…1), for the words' valence and energy. */
    private val PLACE = mapOf(
        "Happy" to (0.8 to 0.65), "Energetic" to (0.3 to 0.9), "Party" to (0.6 to 0.9), "Hype" to (0.3 to 0.95),
        "Chill" to (0.4 to 0.25), "Calm" to (0.35 to 0.1), "Dreamy" to (0.3 to 0.3), "Focus" to (0.5 to 0.8), "Bittersweet" to (0.0 to 0.4),
        "Romantic" to (0.6 to 0.4), "Friendship" to (0.6 to 0.5), "Sad" to (-0.8 to 0.3), "Dark" to (-0.6 to 0.55), "Intense" to (-0.5 to 0.95))

    private val GLAD = setOf("Happy", "Party", "Chill", "Calm", "Romantic", "Friendship", "Energetic")
    private val GLOOMY = setOf("Sad", "Dark", "Intense")

    /** Our own word lists: word to how much it leans to the mood (1: plainly; less: a hint). Whole words, lower case,
     *  without apostrophes ("dont"); a plural or -ing/-ed form finds its word too. */
    private fun lex(vararg words: Pair<String, Double>) = words.toList()
    private val MOODS: Map<String, List<Pair<String, Double>>> = mapOf(
        "Happy" to lex("happy" to 1.0, "happiness" to 1.0, "smile" to 1.0, "laugh" to 0.9, "laughter" to 0.9, "sunshine" to 1.0,
            "sunny" to 0.8, "joy" to 1.0, "joyful" to 1.0, "glad" to 0.8, "bright" to 0.5, "wonderful" to 0.8, "shine" to 0.5,
            "lucky" to 0.7, "blessed" to 0.6, "fun" to 0.7, "cheer" to 0.8, "grin" to 0.8, "delight" to 0.9, "hope" to 0.5,
            "hopeful" to 0.7, "alright" to 0.4, "good" to 0.3, "great" to 0.4, "beautiful" to 0.4, "paradise" to 0.7, "free" to 0.5,
            "celebrate" to 0.6, "golden" to 0.4, "yay" to 0.8, "sing" to 0.4, "sweet" to 0.3, "summer" to 0.5, "best" to 0.3,
            "thankful" to 0.8, "grateful" to 0.8, "proud" to 0.5, "rainbow" to 0.7, "playful" to 0.8, "carefree" to 1.0,
            "escape" to 0.4, "relief" to 0.7, "freedom" to 0.6, "vacation" to 0.8, "holiday" to 0.6, "sunlight" to 0.6,
            "laughing" to 0.9, "fine" to 0.2),
        "Energetic" to lex("run" to 0.6, "fast" to 0.8, "faster" to 0.9, "speed" to 0.8, "alive" to 0.7, "jump" to 0.8,
            "rush" to 0.7, "race" to 0.7, "adrenaline" to 1.0, "electric" to 0.8, "energy" to 1.0, "unstoppable" to 1.0,
            "rise" to 0.5, "ignite" to 0.9, "thunder" to 0.6, "louder" to 0.8, "loud" to 0.5, "charge" to 0.6, "rocket" to 0.7,
            "drive" to 0.5, "engine" to 0.6, "power" to 0.7, "go" to 0.15, "move" to 0.5, "wild" to 0.5, "fire" to 0.4,
            "higher" to 0.4, "sprint" to 0.9, "pump" to 0.7, "spark" to 0.6, "lightning" to 0.8, "awake" to 0.5),
        "Party" to lex("party" to 1.0, "dance" to 1.0, "club" to 1.0, "dancefloor" to 1.0, "drink" to 0.7, "shot" to 0.5,
            "tequila" to 0.9, "vodka" to 0.8, "champagne" to 0.7, "bottle" to 0.5, "celebrate" to 0.6, "weekend" to 0.7,
            "tonight" to 0.35, "dj" to 1.0, "groove" to 0.8, "disco" to 0.9, "bounce" to 0.7, "shake" to 0.6, "lit" to 0.6,
            "turnt" to 0.9, "crowd" to 0.5, "friday" to 0.6, "saturday" to 0.6, "beat" to 0.4, "floor" to 0.3, "drunk" to 0.6,
            "cheers" to 0.7, "wasted" to 0.4, "music" to 0.3, "speakers" to 0.6, "bass" to 0.5),
        "Hype" to lex("boss" to 0.9, "money" to 0.8, "cash" to 0.8, "racks" to 0.9, "stacks" to 0.7, "grind" to 0.7,
            "hustle" to 0.9, "flex" to 1.0, "drip" to 0.9, "diamonds" to 0.6, "chain" to 0.4, "king" to 0.5, "goat" to 0.6,
            "winning" to 0.8, "win" to 0.6, "champion" to 0.9, "legend" to 0.6, "savage" to 0.9, "gang" to 0.7, "squad" to 0.7,
            "rich" to 0.8, "bling" to 0.9, "ballin" to 0.9, "hype" to 1.0, "crown" to 0.6, "gold" to 0.4, "whip" to 0.4,
            "lambo" to 0.9, "rolex" to 0.9, "hater" to 0.6, "top" to 0.3, "built" to 0.3, "unstoppable" to 0.5, "bag" to 0.4),
        "Chill" to lex("chill" to 1.0, "relax" to 1.0, "easy" to 0.6, "slow" to 0.5, "vibe" to 0.8, "lazy" to 0.8, "breeze" to 0.8,
            "beach" to 0.7, "sunday" to 0.6, "sip" to 0.6, "cruise" to 0.7, "mellow" to 0.9, "wave" to 0.4, "unwind" to 1.0,
            "coffee" to 0.5, "smoke" to 0.4, "laid" to 0.5, "hammock" to 1.0, "sunset" to 0.6, "porch" to 0.6, "afternoon" to 0.5,
            "cool" to 0.4, "slowly" to 0.4, "kick" to 0.2, "smooth" to 0.6, "drift" to 0.3, "lounge" to 0.8, "sand" to 0.6,
            "shore" to 0.6, "tide" to 0.5, "island" to 0.7, "tropical" to 0.8, "coast" to 0.5, "boat" to 0.4, "palm" to 0.6),
        "Calm" to lex("calm" to 1.0, "quiet" to 0.9, "peace" to 1.0, "peaceful" to 1.0, "still" to 0.4, "silence" to 0.7,
            "silent" to 0.6, "gentle" to 0.8, "soft" to 0.7, "softly" to 0.8, "rest" to 0.7, "sleep" to 0.8, "lullaby" to 1.0,
            "hush" to 0.9, "breathe" to 0.6, "whisper" to 0.5, "serene" to 1.0, "safe" to 0.5, "home" to 0.3, "warm" to 0.4,
            "snow" to 0.4, "morning" to 0.3, "river" to 0.4, "ocean" to 0.4, "meadow" to 0.8, "candle" to 0.5, "patience" to 0.5,
            "heal" to 0.6, "healing" to 0.7, "slumber" to 0.9, "tranquil" to 1.0),
        "Dreamy" to lex("dream" to 1.0, "star" to 0.6, "sky" to 0.6, "moon" to 0.7, "moonlight" to 0.9, "cloud" to 0.7,
            "galaxy" to 0.9, "space" to 0.5, "heaven" to 0.4, "float" to 0.8, "drift" to 0.8, "haze" to 0.8, "hazy" to 0.9,
            "glow" to 0.6, "fantasy" to 0.9, "magic" to 0.7, "wonder" to 0.5, "angel" to 0.4, "universe" to 0.7, "stardust" to 1.0,
            "kaleidoscope" to 1.0, "neon" to 0.4, "wings" to 0.5, "fly" to 0.4, "comet" to 0.8, "planet" to 0.6, "orbit" to 0.8,
            "daydream" to 1.0, "mist" to 0.7, "ethereal" to 1.0, "shimmer" to 0.8, "sparkle" to 0.6, "cosmic" to 0.9),
        // (8.4) Focus, the owner's: inspirational workout music, words that push you to work hard and keep moving
        "Focus" to lex("believer" to 1.0, "believe" to 0.5, "stronger" to 0.9, "strong" to 0.5, "strength" to 0.8, "rise" to 0.7,
            "rising" to 0.7, "champion" to 1.0, "champions" to 1.0, "unstoppable" to 1.0, "warrior" to 0.9, "warriors" to 0.9,
            "conquer" to 1.0, "victory" to 1.0, "glory" to 0.8, "legend" to 0.7, "legends" to 0.7, "hero" to 0.6, "fearless" to 0.9,
            "determined" to 0.9, "discipline" to 0.9, "goal" to 0.7, "goals" to 0.7, "grind" to 0.8, "hustle" to 0.8, "sweat" to 0.7,
            "climb" to 0.7, "climbing" to 0.7, "mountain" to 0.4, "summit" to 0.8, "survive" to 0.5, "survivor" to 0.8, "fight" to 0.5,
            "fighter" to 0.9, "push" to 0.5, "pushing" to 0.6, "power" to 0.5, "powerful" to 0.6, "roar" to 0.9, "comeback" to 0.9,
            "triumph" to 1.0, "win" to 0.5, "winner" to 0.8, "winning" to 0.6, "focus" to 0.6, "progress" to 0.6, "limit" to 0.4,
            "limits" to 0.5, "thunder" to 0.4, "courage" to 0.8, "brave" to 0.6, "pain" to 0.15,
            // (8.4, the owner's: many more words of the kind)
            "believing" to 0.6, "overcome" to 1.0, "overcame" to 1.0, "overcoming" to 1.0, "persevere" to 1.0, "perseverance" to 1.0,
            "resilient" to 1.0, "resilience" to 1.0, "relentless" to 0.9, "undefeated" to 1.0, "invincible" to 1.0, "unbreakable" to 1.0,
            "unshakeable" to 1.0, "unstoppable" to 1.0, "limitless" to 0.9, "bulletproof" to 0.8, "prevail" to 1.0, "persist" to 0.8,
            "endure" to 0.7, "conquered" to 1.0, "conquering" to 1.0, "dominate" to 0.8, "greatness" to 1.0, "destiny" to 0.6,
            "ambition" to 0.9, "ambitious" to 0.9, "driven" to 0.7, "determination" to 1.0, "dedication" to 0.9, "dedicated" to 0.7,
            "sacrifice" to 0.5, "grit" to 1.0, "grinding" to 0.8, "hustling" to 0.8, "hungry" to 0.4, "marathon" to 0.6,
            "risen" to 0.8, "rises" to 0.7, "higher" to 0.4, "fighting" to 0.5, "fought" to 0.4, "fighters" to 0.9, "battle" to 0.4,
            "champ" to 0.9, "victorious" to 1.0, "triumphant" to 1.0, "winners" to 0.8, "trophy" to 0.8, "medal" to 0.8, "gold" to 0.2,
            "titan" to 0.8, "titans" to 0.8, "lion" to 0.4, "tiger" to 0.4, "beast" to 0.4, "phoenix" to 0.8, "ashes" to 0.3,
            "ignite" to 0.7, "unleash" to 0.8, "breakthrough" to 1.0, "achieve" to 0.9, "achievement" to 0.8, "succeed" to 0.9,
            "success" to 0.7, "motivation" to 1.0, "motivated" to 1.0, "inspire" to 0.8, "inspired" to 0.7, "empowered" to 1.0,
            "mindset" to 0.8, "stamina" to 1.0, "strongest" to 0.9, "tougher" to 0.9, "tough" to 0.5, "bold" to 0.5, "conviction" to 0.6,
            "willpower" to 1.0, "hustler" to 0.7, "underdog" to 1.0, "comeback" to 0.9, "rematch" to 0.8, "round" to 0.2,
            "focused" to 0.8, "focusing" to 0.7, "concentrate" to 0.5, "momentum" to 0.8, "unbeaten" to 1.0, "fearlessly" to 0.9,
            // (8.4, the owner's: as many as there are) workout and pushing-on words
            "workout" to 0.9, "gym" to 0.8, "reps" to 0.9, "lift" to 0.4, "lifting" to 0.5, "sprint" to 0.8, "sprinting" to 0.8,
            "training" to 0.7, "train" to 0.3, "athlete" to 0.9, "arena" to 0.6, "stadium" to 0.5, "contender" to 1.0, "competitor" to 0.8,
            "compete" to 0.7, "competition" to 0.6, "challenger" to 0.9, "challenge" to 0.5, "opponent" to 0.6, "rival" to 0.5,
            "knockout" to 0.8, "heavyweight" to 0.8, "punch" to 0.4, "ring" to 0.1, "crown" to 0.5, "throne" to 0.5, "king" to 0.2,
            "kingdom" to 0.3, "empire" to 0.5, "conquest" to 1.0, "crusade" to 0.6, "army" to 0.4, "soldier" to 0.5, "soldiers" to 0.5,
            "battlefield" to 0.5, "warpath" to 0.7, "frontline" to 0.6, "armor" to 0.6, "shield" to 0.4, "sword" to 0.4, "steel" to 0.5,
            "iron" to 0.4, "fierce" to 0.8, "ferocious" to 0.8, "savage" to 0.5, "wild" to 0.2, "fearless" to 0.9, "dauntless" to 1.0,
            "gritty" to 0.7, "tenacious" to 1.0, "steadfast" to 0.9, "hardened" to 0.6, "battle-tested" to 0.9, "seasoned" to 0.4,
            "hungrier" to 0.8, "starving" to 0.3, "fuel" to 0.6, "fueled" to 0.7, "adrenaline" to 1.0, "heartbeat" to 0.3, "pulse" to 0.3,
            "burn" to 0.3, "burning" to 0.3, "blaze" to 0.5, "blazing" to 0.5, "flame" to 0.3, "flames" to 0.3, "spark" to 0.4,
            "lightning" to 0.5, "storm" to 0.3, "hurricane" to 0.5, "avalanche" to 0.6, "earthquake" to 0.5, "rocket" to 0.5,
            "skyrocket" to 0.8, "launch" to 0.4, "soar" to 0.7, "soaring" to 0.7, "ascend" to 0.8, "ascending" to 0.8, "elevate" to 0.8,
            "elevated" to 0.7, "upward" to 0.6, "uphill" to 0.6, "peak" to 0.6, "pinnacle" to 0.9, "zenith" to 0.8, "apex" to 0.9,
            "summit" to 0.8, "everest" to 0.8, "milestone" to 0.8, "accomplish" to 0.9, "accomplished" to 0.8, "earned" to 0.7,
            "earn" to 0.6, "deserve" to 0.4, "worthy" to 0.6, "proven" to 0.7, "prove" to 0.6, "doubters" to 1.0, "haters" to 0.6,
            "doubt" to 0.2, "doubted" to 0.8, "underestimate" to 1.0, "underestimated" to 1.0, "counted out" to 1.0,
            "rebuild" to 0.7, "reborn" to 0.8, "renewed" to 0.6, "awaken" to 0.7, "awakened" to 0.7, "unchained" to 0.8, "unleashed" to 0.9,
            "free" to 0.1, "fearlessness" to 0.9, "boldly" to 0.7, "brave" to 0.6, "bravery" to 0.8, "valor" to 0.9, "honor" to 0.5,
            "heroes" to 0.6, "heroic" to 0.8, "legendary" to 0.9, "immortal" to 0.8, "immortals" to 0.8, "eternal" to 0.3, "infinite" to 0.3,
            "potential" to 0.8, "purpose" to 0.6, "mission" to 0.6, "vision" to 0.4, "dreamer" to 0.3, "chase" to 0.5, "chasing" to 0.5,
            "pursuit" to 0.8, "pursue" to 0.7, "strive" to 1.0, "striving" to 1.0, "aspire" to 0.8, "hustlin" to 0.8, "grindin" to 0.8,
            "pushin" to 0.6, "fightin" to 0.5, "runnin" to 0.3, "climbin" to 0.7, "risin" to 0.7, "winnin" to 0.6, "ballin" to 0.4,
            "go-getter" to 1.0, "self-made" to 0.9, "boss" to 0.3, "hard-working" to 0.9, "hardworking" to 0.9, "work ethic" to 1.0,
            "sweat" to 0.7, "sweating" to 0.6, "blood" to 0.2, "tears" to 0.05, "scars" to 0.4, "bruises" to 0.4, "wounds" to 0.3,
            "survived" to 0.7, "surviving" to 0.6, "still standing" to 1.0, "unbroken" to 1.0, "undeniable" to 0.9, "unmatched" to 0.8,
            "unrivaled" to 0.9, "untouchable" to 0.8, "elite" to 0.7, "greatest" to 0.6, "goat" to 0.6, "mvp" to 0.9, "number one" to 0.6,
            // (8.4, the owner's: other forms of these words, and words that mean the same)
            "believes" to 0.5, "believed" to 0.5, "strengthen" to 0.8, "strengthened" to 0.8, "empower" to 0.9,
            "empowering" to 1.0, "empowerment" to 1.0, "triumphs" to 1.0, "triumphed" to 1.0, "conquers" to 1.0,
            "conqueror" to 1.0, "conquerors" to 1.0, "overcomes" to 1.0, "perseveres" to 1.0, "persevering" to 1.0,
            "persisting" to 0.8, "persistence" to 0.9, "persistent" to 0.8, "prevailed" to 1.0, "prevailing" to 1.0,
            "prevails" to 1.0, "succeeded" to 0.9, "succeeding" to 0.9, "successful" to 0.7, "achieved" to 0.9,
            "achieving" to 0.9, "achiever" to 0.9, "accomplishment" to 0.8, "victories" to 1.0, "championship" to 0.9,
            "championships" to 0.9, "strives" to 1.0, "strived" to 1.0, "striven" to 1.0, "aspiring" to 0.7,
            "motivate" to 1.0, "motivating" to 1.0, "motivational" to 1.0, "inspiring" to 0.8, "inspiration" to 0.8,
            "encourage" to 0.6, "encouraged" to 0.6, "toughest" to 0.9, "bravest" to 0.8, "fiercest" to 0.9,
            "boldest" to 0.7, "hustles" to 0.8, "grinds" to 0.8, "grinder" to 0.8, "fighter's" to 0.9, "dominating" to 0.8,
            "dominated" to 0.7, "domination" to 0.8, "ascended" to 0.8, "ascension" to 0.8, "elevating" to 0.8,
            "soared" to 0.7, "climbed" to 0.7, "rebuilding" to 0.7, "awakening" to 0.6, "unleashing" to 0.8,
            "ignited" to 0.7, "igniting" to 0.7, "fueling" to 0.7, "fuelled" to 0.7, "endurance" to 1.0, "enduring" to 0.7,
            "tenacity" to 1.0, "fortitude" to 1.0, "resolve" to 0.8, "resolute" to 0.9, "unyielding" to 1.0,
            "indomitable" to 1.0, "undaunted" to 1.0, "unflinching" to 1.0, "unwavering" to 1.0, "unbending" to 0.9,
            "unbowed" to 1.0, "unconquered" to 1.0, "defiant" to 0.8, "defiance" to 0.8, "headstrong" to 0.6,
            "gutsy" to 0.8, "guts" to 0.5, "heart of a lion" to 1.0, "lionheart" to 1.0, "invincibility" to 1.0,
            "ironclad" to 0.8, "rock solid" to 0.7, "diehard" to 0.7, "die-hard" to 0.7, "never-say-die" to 1.0,
            "onward" to 0.8, "onwards" to 0.8, "forward" to 0.4, "forwards" to 0.4, "advance" to 0.6, "advancing" to 0.7,
            "charge" to 0.4, "charging" to 0.5, "rally" to 0.7, "rallying" to 0.7, "breakout" to 0.7,
            "breakthroughs" to 1.0, "progressing" to 0.7, "evolve" to 0.5, "evolving" to 0.5, "growth" to 0.3,
            "level up" to 1.0, "leveling up" to 1.0, "levelled up" to 1.0, "leveled up" to 1.0, "upgrade" to 0.5,
            "excel" to 0.8, "excellence" to 0.8, "outlast" to 1.0, "outwork" to 1.0, "outrun" to 0.8, "outshine" to 0.8,
            "surpass" to 0.9, "exceed" to 0.8, "transcend" to 0.7, "attain" to 0.7, "unmatchable" to 0.9,
            "unbeatable" to 1.0, "undisputed" to 0.9, "reigning" to 0.7, "glorious" to 0.8, "podium" to 0.8,
            "title" to 0.3, "titles" to 0.4, "conquering hero" to 1.0, "gladiator" to 0.9, "gladiators" to 0.9,
            "spartan" to 0.8, "spartans" to 0.8, "samurai" to 0.6, "viking" to 0.5, "vikings" to 0.5, "battle cry" to 1.0,
            "war cry" to 1.0, "fitness" to 0.9, "cardio" to 0.9, "squat" to 0.8, "squats" to 0.8, "deadlift" to 0.9,
            "bench press" to 0.9, "pushups" to 0.9, "push-ups" to 0.9, "pull-ups" to 0.9, "pullups" to 0.9, "laps" to 0.6,
            "miles" to 0.3, "runner" to 0.6, "sprinter" to 0.8, "lifter" to 0.8, "athletes" to 0.9, "athletic" to 0.8,
            "pumped" to 0.8, "amped" to 0.7, "fired up" to 1.0, "psyched" to 0.7, "beast mode" to 1.0, "game time" to 0.9,
            "game face" to 1.0, "gameday" to 0.8, "game day" to 0.8, "no excuses" to 1.0, "no pain no gain" to 1.0,
            "hungry for more" to 1.0, "drive" to 0.3, "hunger" to 0.4),
        "Romantic" to lex("love" to 1.0, "lover" to 1.0, "kiss" to 1.0, "baby" to 0.5, "babe" to 0.6, "darling" to 0.9,
            "darlin" to 0.9, "honey" to 0.7, "heart" to 0.5, "hold" to 0.5, "touch" to 0.7, "together" to 0.7, "forever" to 0.5,
            "yours" to 0.5, "eyes" to 0.4, "lips" to 0.8, "embrace" to 0.9, "romance" to 1.0, "valentine" to 1.0, "marry" to 0.9,
            "wedding" to 0.8, "sweetheart" to 1.0, "desire" to 0.7, "skin" to 0.5, "bed" to 0.4, "crush" to 0.7, "adore" to 1.0,
            "cherish" to 1.0, "beloved" to 1.0, "soulmate" to 1.0, "girlfriend" to 0.8, "boyfriend" to 0.8, "hug" to 0.8, "cuddle" to 1.0, "dear" to 0.5, "mine" to 0.3,
            "close" to 0.3, "body" to 0.4, "flower" to 0.4, "roses" to 0.6, "candlelight" to 0.9),
        // (8.4.25, the owner's) Friendship: friends, a brother or sister, the people who stand by you
        "Friendship" to lex("friend" to 1.0, "friends" to 1.0, "friendship" to 1.0, "buddy" to 0.8, "buddies" to 0.8, "pal" to 0.6,
            "pals" to 0.6, "brother" to 0.8, "brothers" to 0.8, "bro" to 0.7, "sister" to 0.6, "sisters" to 0.6, "homie" to 0.8,
            "homies" to 0.8, "comrade" to 0.8, "comrades" to 0.8, "companion" to 0.6, "crew" to 0.4, "loyal" to 0.6, "loyalty" to 0.7,
            "brotherhood" to 1.0, "sisterhood" to 1.0, "sibling" to 0.7, "siblings" to 0.7, "bestie" to 1.0, "besties" to 1.0),
        "Sad" to lex("sad" to 1.0, "sadness" to 1.0, "cry" to 1.0, "tears" to 1.0, "tear" to 0.5, "alone" to 0.9, "lonely" to 1.0,
            "loneliness" to 1.0, "hurt" to 0.8, "pain" to 0.8, "broken" to 1.0, "heartbreak" to 1.0, "heartache" to 1.0,
            "heartbroken" to 1.0, "goodbye" to 0.9, "gone" to 0.6, "lost" to 0.6, "lose" to 0.5, "miss" to 0.7, "sorry" to 0.6,
            "regret" to 0.8, "empty" to 0.8, "cold" to 0.35, "rain" to 0.4, "grey" to 0.5, "gray" to 0.5,
            "sorrow" to 1.0, "grief" to 1.0, "mourn" to 1.0, "funeral" to 1.0, "dying" to 0.6, "apart" to 0.7, "leaving" to 0.6,
            "fade" to 0.6, "memories" to 0.6, "memory" to 0.5, "scars" to 0.6, "wound" to 0.6, "numb" to 0.7, "drown" to 0.6,
            "hollow" to 0.8, "ache" to 0.8, "weep" to 1.0, "tired" to 0.5, "sigh" to 0.6, "farewell" to 0.8, "lonesome" to 1.0,
            "depressed" to 1.0, "misery" to 1.0, "blame" to 0.4, "ended" to 0.5, "falling" to 0.25, "used" to 0.15, "wish" to 0.3,
            "longing" to 0.8, "yearn" to 0.8, "without" to 0.2, "worries" to 0.4, "troubles" to 0.5, "trouble" to 0.3, "worry" to 0.4),
        "Dark" to lex("dark" to 1.0, "darkness" to 1.0, "shadow" to 0.8, "night" to 0.3, "devil" to 1.0, "demon" to 1.0, "hell" to 0.9,
            "evil" to 1.0, "blood" to 0.7, "death" to 0.9, "grave" to 0.9, "sin" to 0.7, "poison" to 0.8, "monster" to 0.9,
            "nightmare" to 1.0, "haunt" to 1.0, "ghost" to 0.6, "curse" to 0.9, "black" to 0.4, "venom" to 0.9, "wicked" to 0.9,
            "knife" to 0.7, "bury" to 0.8, "coffin" to 1.0, "abyss" to 1.0, "void" to 0.8, "doom" to 1.0, "sinister" to 1.0,
            "fear" to 0.7, "afraid" to 0.6, "midnight" to 0.4, "cage" to 0.6, "prison" to 0.6, "bones" to 0.7, "skull" to 0.8,
            "prey" to 0.7, "villain" to 0.8, "toxic" to 0.6, "paranoid" to 0.8, "crime" to 0.5, "dead" to 0.6, "corpse" to 1.0,
            "creep" to 0.6, "shadows" to 0.9, "lies" to 0.4, "secret" to 0.3, "chains" to 0.4, "wolf" to 0.5),
        "Intense" to lex("rage" to 1.0, "fight" to 1.0, "war" to 0.8, "scream" to 0.8, "kill" to 0.7, "destroy" to 1.0, "burn" to 0.6,
            "hate" to 1.0, "hatred" to 1.0, "anger" to 1.0, "angry" to 1.0, "mad" to 0.6, "fury" to 1.0, "furious" to 1.0,
            "break" to 0.5, "smash" to 0.9, "crash" to 0.7, "explode" to 0.9, "riot" to 1.0, "violence" to 1.0, "violent" to 1.0,
            "enemy" to 0.8, "revenge" to 1.0, "attack" to 0.9, "battle" to 0.8, "storm" to 0.5, "chaos" to 0.9, "insane" to 0.7,
            "bullet" to 0.8, "gun" to 0.5, "punch" to 0.9, "beast" to 0.6, "fist" to 0.8, "bleed" to 0.5, "blood" to 0.4,
            "rebel" to 0.7, "warrior" to 0.7, "shout" to 0.6, "pressure" to 0.5, "unleash" to 0.9, "wrath" to 1.0),
    )

    /** Word to (mood, weight), built from the lists. */
    private val WORD: Map<String, List<Pair<String, Double>>> = HashMap<String, MutableList<Pair<String, Double>>>().also { m ->
        for ((mood, ws) in MOODS) for ((w, v) in ws) if (v > 0) m.getOrPut(w) { ArrayList() } += mood to v
    }

    /** Words that turn the next few words around. */
    private val NOT = setOf("not", "no", "never", "dont", "cant", "wont", "aint", "isnt", "wasnt", "didnt", "couldnt", "wouldnt",
        "shouldnt", "doesnt", "arent", "werent", "nobody", "nothing", "nowhere", "neither", "nor", "cannot", "hardly",
        "barely", "havent", "hasnt", "nah", "nope", "stop", "quit")

    /** Words that make the next word count more. */
    private val MORE = setOf("so", "very", "really", "too", "totally", "completely", "truly", "deeply", "extremely", "super",
        "absolutely", "utterly", "such", "always", "endlessly")

    /** "Blue" and "blues": sad only when the line says nothing glad (see [read]). */
    private val BLUE = setOf("blue", "blues")

    /** Who's singing about whom: "I" and "you" (the singer's own feelings) or he, she and they (a story). */
    private val FIRST = setOf("i", "im", "ive", "ill", "id", "me", "my", "mine", "myself", "we", "us", "our", "you", "your", "youre", "yours")
    private val THIRD = setOf("he", "she", "they", "him", "her", "his", "them", "their", "hes", "shes", "theyre", "theyd", "hed", "shed")

    /** Themes: a few words each; a theme counts when its words come up at least twice. */
    private val THEMES: Map<String, Set<String>> = mapOf(
        "heartbreak" to setOf("heartbreak", "heartache", "heartbroken", "broken", "goodbye", "apart", "tears", "ex", "leaving", "lie"),
        "love" to setOf("love", "lover", "kiss", "darling", "baby", "babe", "heart", "romance", "together", "forever"),
        "party" to setOf("party", "dance", "club", "drink", "tequila", "weekend", "dj", "shot", "drunk", "dancefloor"),
        "night" to setOf("night", "midnight", "moon", "moonlight", "stars", "star", "dark", "tonight", "streetlights"),
        "money" to setOf("money", "cash", "rich", "racks", "bands", "stacks", "paid", "bag", "dollar", "dollars"),
        "freedom" to setOf("free", "freedom", "escape", "fly", "away", "road", "highway", "wings", "open"),
        "home" to setOf("home", "mama", "mom", "mother", "father", "dad", "family", "hometown", "house"),
        "loss" to setOf("death", "dead", "funeral", "grave", "gone", "miss", "heaven", "lost", "mourn"),
        "faith" to setOf("god", "lord", "pray", "prayer", "faith", "jesus", "church", "soul", "amen", "heaven"),
        "summer" to setOf("summer", "sun", "sunshine", "beach", "july", "ocean", "waves", "sand", "shore", "tide"),
        "friends" to setOf("friends", "friend", "homies", "crew", "squad", "gang", "brother", "brothers"),
        "rebellion" to setOf("fight", "riot", "rules", "rebel", "war", "revolution", "system", "against"),
        "loneliness" to setOf("alone", "lonely", "loneliness", "nobody", "empty", "lonesome"),
        "hope" to setOf("hope", "tomorrow", "someday", "dream", "believe", "light", "rise"),
        "success" to setOf("boss", "king", "winning", "win", "top", "crown", "champion", "made", "fame"),
    )

    /** A phrase: a pattern over a part of a line (its words lower case, without apostrophes, one space between) and the
     *  moods it says. Phrases are tried in order and a word goes to one phrase at most, so the relief phrases come
     *  before the sad ones that share words ("wash my blues away" before "the blues"). Our own list, written for this. */
    private class Phrase(pattern: String, val moods: Map<String, Double>) { val re = Regex("\\b(?:$pattern)\\b") }
    private fun ph(pattern: String, vararg moods: Pair<String, Double>) = Phrase(pattern, moods.toMap())
    private const val POSS = "(?:my|the|our|your|his|her|their|all|those|these|all my|all the|all your)"
    private val PHRASES: List<Phrase> = listOf(
        // Relief and escape: troubles going away, tears ending, feeling good.
        ph("wash(?:es|ed|ing)? (?:$POSS )?(?:blues|worries|troubles|cares|sorrows|pain) (?:away|off)", "Happy" to 1.0, "Chill" to 0.6),
        ph("(?:blues|worries|troubles|cares|sorrows) (?:away|behind|gone|melt away|fade away|drift away)", "Happy" to 0.9, "Chill" to 0.5),
        ph("(?:leave|left|leaving|forget|forgot|forgetting) (?:$POSS )?(?:blues|worries|troubles|cares|problems)(?: behind| at home| at the door)?", "Happy" to 0.8, "Chill" to 0.6),
        ph("no more (?:tears|crying|sorrow|pain|heartache|rain|worries|blues|sadness|lonely nights)", "Happy" to 0.9, "Calm" to 0.3),
        ph("(?:dry|dried|wipe|wiped|drying|wiping) (?:$POSS )?(?:eyes|tears)", "Happy" to 0.5, "Calm" to 0.4),
        ph("(?:cant|cannot|can not|wont|couldnt) stop (?:smiling|laughing|grinning|singing)", "Happy" to 1.1),
        ph("(?:cant|cannot|can not|wont|couldnt) stop (?:dancing|moving|partying|jumping)", "Party" to 1.0, "Energetic" to 0.5, "Happy" to 0.3),
        ph("(?:never|not ever) (?:felt|been|feel) (?:so|this|more) (?:good|happy|alive|free|right|high)", "Happy" to 1.1, "Energetic" to 0.3),
        ph("(?:feel|feels|feeling|felt|fell) (?:so |like |really )?(?:alive|brand new|on fire)", "Energetic" to 0.9, "Happy" to 0.6),
        ph("(?:feel|feels|feeling|felt) (?:so |really |pretty )?(?:good|great|fine|free|happy|right|amazing|lucky)", "Happy" to 1.0),
        ph("nothing to lose", "Energetic" to 0.7, "Intense" to 0.3, "Happy" to 0.2),
        ph("no (?:worries|problems|regrets|cares|stress)", "Happy" to 0.7, "Chill" to 0.6),
        ph("(?:not a|no) care in the world|without a care", "Happy" to 0.8, "Chill" to 0.8),
        ph("(?:dont|do not|never) (?:worry|cry|be sad|you cry|you worry)", "Happy" to 0.5, "Calm" to 0.5),
        ph("(?:everything|it|things|we) (?:will be|is gonna be|s gonna be|is going to be|ll be|gonna be|will turn out) (?:ok|okay|alright|all right|fine)", "Happy" to 0.7, "Calm" to 0.7),
        ph("good (?:times|vibes|day|days|life|old days|feeling|feelings)", "Happy" to 1.0),
        ph("(?:the )?(?:sun|sunshine) (?:is |s )?(?:shining|coming out|comes out|is out|on my face|on our faces)", "Happy" to 0.9, "Chill" to 0.3),
        ph("(?:top|on top) of the world|on cloud nine|over the moon|walking on (?:air|sunshine)", "Happy" to 1.1),
        ph("(?:wanna|want to|gonna|going to|lets|let us|we) (?:celebrate|party|dance)(?: all night| tonight| till dawn| till the morning)?", "Party" to 1.0, "Happy" to 0.3),
        ph("all night long|till the sun comes up|until the sun comes up|till dawn", "Party" to 0.7, "Energetic" to 0.3),
        ph("(?:raise|lift|put) (?:your|our|a|my) (?:glass|glasses|hands|cups|drinks)(?: up)?", "Party" to 1.0),
        ph("turn (?:it|the music|the volume|the bass|this) up", "Party" to 0.8, "Energetic" to 0.5),
        ph("on the dance ?floor", "Party" to 1.0),
        ph("(?:toes|feet) in the (?:sand|water)|sand between (?:my|our|your) toes", "Chill" to 1.0, "Happy" to 0.5),
        ph("(?:on|at|to|down to|by) the (?:beach|shore|coast|sea|seaside|lake)", "Chill" to 0.8, "Happy" to 0.4),
        ph("(?:island|ocean|sea|tropical|summer) (?:breeze|time|life|air|days)", "Chill" to 0.9, "Happy" to 0.4),
        ph("(?:take|taking|takin) it (?:easy|slow)", "Chill" to 1.0),
        ph("(?:kick|kicking|kickin|lay|laying|layin|lie|lying|sit|sitting) back", "Chill" to 0.9),
        ph("(?:ride|riding|cruise|cruising|drive|driving|roll|rolling) (?:with the windows down|down the coast|by the sea|in the sun)", "Chill" to 0.7, "Happy" to 0.5),
        ph("(?:get|got|run|ran|sail|sailing|fly|flying|drive|driving|break|breaking|getting|running) away from (?:it all|the city|the world|everything)", "Happy" to 0.5, "Chill" to 0.5),
        ph("blue (?:sky|skies|water|waters|ocean|sea|lagoon|horizon)", "Happy" to 0.5, "Chill" to 0.5),
        ph("blue (?:eyes|jeans|dress|suede|car|light|lights)", "Romantic" to 0.1),
        // (8.4.25, the owner's) Friendship: standing by someone as a friend or family (My Blood: "I'll go with you", "you're
        // my blood"), before the love phrases that share their words
        ph("(?:my|your|our|a|the) (?:best|oldest|closest|true|real|dearest) friends?|best friends?|friends? (?:forever|for life|till the end|til the end)", "Friendship" to 1.3),
        ph("(?:my|our|your) (?:own )?blood|(?:blood|thicker) than water|brothers? (?:in|of) arms|ride or die|band of brothers", "Friendship" to 1.1),
        ph("(?:i ?ve|i have|i ?ll have|i ?m got|i got|we got|we ?ve got|got) (?:your|ya|my|our) backs?", "Friendship" to 1.1),
        ph("(?:i ?ll|i will|ill) (?:go|come|be|stand|fight|walk|ride) (?:with|by|beside|next to) you|(?:i ?ll|i will|ill) be there for you", "Friendship" to 0.8),
        ph("(?:you ?re|you are|youre) (?:not|never) alone|(?:never|wont|won ?t|not gonna) leave you behind|through thick and thin", "Friendship" to 0.8),
        ph("(?:my|the|our) (?:friends|crew|squad|people|homies|boys|girls) and (?:me|i)|(?:me|i) and (?:my|the) (?:friends|crew|boys|girls|homies)", "Friendship" to 0.9),
        // Love.
        ph("(?:fall|falling|fell|fallen) in love", "Romantic" to 1.2, "Happy" to 0.3),
        ph("(?:hold|holding|held) (?:me|you|us) (?:close|tight|closer)", "Romantic" to 1.0),
        ph("(?:be|stay) mine|(?:i|ill) (?:always )?love you|(?:make|making) love|meant to be", "Romantic" to 1.0),
        ph("slow danc(?:e|es|ing|ed)", "Romantic" to 0.7, "Calm" to 0.2),
        // Sadness, loss and longing.
        ph("(?:break|breaks|breaking|broke|broken) (?:my|your|our|his|her) heart|broken[ -]?hearted|heart (?:is |s )?broken", "Sad" to 1.2, "Romantic" to 0.2),
        ph("(?:tears|teardrops) (?:fall|falling|fell|on my|down my|in my)", "Sad" to 1.0),
        ph("cry(?:ing)? (?:myself )?to sleep", "Sad" to 1.2),
        ph("(?:miss|missing|missed) (?:you|her|him|them|us|home)", "Sad" to 0.8, "Romantic" to 0.3),
        ph("(?:left|leave|leaving|walked out on|gave up on) me", "Sad" to 0.8),
        ph("(?:youre|shes|hes|theyre|you are|she is|he is|they are) gone", "Sad" to 0.9),
        ph("(?:feel|feels|feeling|felt) (?:so |really |kinda )?(?:blue|down|low|empty|numb|lonely|lost|hollow|broken)|im (?:so )?(?:lonely|empty|numb|hollow|broken|blue)", "Sad" to 1.0),
        ph("(?:sing|singing|sang|got|have|had|get|getting|gettin) the blues", "Sad" to 0.9),
        ph("(?:lost|losing|lose) (?:you|her|him|them|everything|it all|my way|my love)", "Sad" to 0.9),
        ph("(?:say|said|saying|wave|waved) goodbye", "Sad" to 0.8),
        ph("(?:fall|falling|fell|fallen|came|come|coming) apart", "Sad" to 0.9),
        ph("(?:nothing|no one|nobody) (?:left|to hold|cares|at home|by my side)", "Sad" to 0.8),
        ph("(?:wish|wishing|wished) (?:you|i|she|he|we) (?:were|was|could|had|would)", "Sad" to 0.6, "Romantic" to 0.2),
        ph("(?:never|not) (?:coming|come|came) (?:back|home)", "Sad" to 0.9),
        ph("(?:end|ending) of the (?:road|line)|too late", "Sad" to 0.5),
        ph("(?:lonely|empty|cold) (?:nights|night|bed|room|house|road)", "Sad" to 0.8),
        ph("(?:dead|empty|numb|cold) inside", "Sad" to 0.8, "Dark" to 0.5),
        ph("(?:cant|cannot|can not) (?:breathe|sleep|go on|let go|forget)", "Sad" to 0.6, "Intense" to 0.2),
        ph("in the (?:dark|darkness|shadows)", "Dark" to 0.6, "Sad" to 0.2),
        // Fight, drive and swagger.
        ph("(?:dont|never|wont) (?:give up|back down|surrender|stop believing|look back)", "Energetic" to 0.9, "Hype" to 0.3, "Happy" to 0.2),
        ph("(?:rise|rising|stand|standing) up", "Energetic" to 0.7, "Hype" to 0.3),
        ph("(?:pump|pumped|pumping) (?:it )?up", "Energetic" to 0.9, "Hype" to 0.6),
        ph("(?:go|going|goin) (?:hard|crazy|wild|insane)", "Hype" to 0.8, "Energetic" to 0.5),
        ph("(?:burn|burning|burned|tear|tearing) it (?:all )?down", "Intense" to 1.0),
        ph("(?:fight|fighting) back|out for blood", "Intense" to 0.9, "Energetic" to 0.3),
        ph("(?:lose|losing|lost) (?:my|your) mind|(?:out of|outta) (?:my|your) mind", "Intense" to 0.6, "Dark" to 0.3),
        ph("(?:count|counting|stack|stacking|make|making) (?:my |the |that |up )?(?:money|bands|racks|paper|bread)", "Hype" to 1.0),
        ph("(?:keep|keeping|stay|staying|keepin) (?:going|goin|focused|moving|movin|pushing|pushin|fighting|fightin|running|on track)", "Focus" to 1.0, "Energetic" to 0.4),
        // (8.4) Focus: words to work hard and keep moving to
        ph("(?:never|don't|won't|ain't gonna|not gonna) (?:give up|back down|quit|stop|surrender|look back)", "Focus" to 1.0),
        ph("(?:rise|fired|level|power) up\\b", "Focus" to 0.6),
        ph("(?:can't|cannot|won't|nothing can|no one can|nobody can|nothing's gonna) (?:stop|hold|break|keep) (?:me|us)(?: down| back)?", "Focus" to 1.0, "Energetic" to 0.3),
        ph("born (?:for|to) (?:this|win|fight|be)", "Focus" to 1.0),
        ph("(?:on )?top of the world|to the top|sky(?:'s| is) the limit|no limits?|reach (?:for )?the (?:sky|stars|top)", "Focus" to 0.9),
        ph("where (?:you|i|we) (?:come|came) from", "Focus" to 0.7),
        ph("(?:fight|fighting) (?:for|till|until|to the)|(?:last|final) round|one more (?:rep|mile|round|step)", "Focus" to 0.9),
        ph("believe in (?:yourself|myself|ourselves|you|me)|prove (?:them|em|'em|everybody|everyone) wrong", "Focus" to 1.0),
        ph("pain (?:into|to) (?:power|strength|gold|glory)|what doesn't kill (?:you|me)", "Focus" to 1.0, "Intense" to 0.2),
        // (8.4, the owner's: many more of the kind)
        ph("whatever it takes|(?:go|going|went|goin) the distance|all the way (?:up|to the top)|against (?:all )?the odds|(?:beat|beating|beatin|defy|defying) the odds", "Focus" to 1.0),
        ph("(?:push|pushing|pushin|pushed|power|powering|fight|fighting|fightin|break|breaking) (?:through|past it|harder|forward|on)", "Focus" to 0.9),
        ph("(?:get|got|getting|gettin|pick|picked) (?:myself |yourself |ourselves )?back up|(?:fall|fell|falling) (?:down )?(?:seven|7) times|(?:stand|standing|stood|rise|rising) (?:back )?up again", "Focus" to 1.0),
        ph("(?:keep|kept|keeping) (?:my|your|our) head up|head held high|chin up|eyes? on the (?:prize|goal|finish|road ahead)", "Focus" to 0.9),
        ph("(?:work|working|workin|grind|grinding|grindin|train|training) (?:hard|harder|every day|all day|all night|for it|till|until)", "Focus" to 1.0),
        ph("no (?:days off|excuses|quitting|quittin|surrender|retreat|white flag)|(?:never|don't|won't) (?:tap out|bow down|fold|cave)", "Focus" to 1.0),
        ph("(?:rise|rising|risen|rose) (?:from|out of|up from) the (?:ashes|ground|dust|dirt|bottom)|started from the bottom", "Focus" to 1.0),
        ph("(?:climb|climbing|reach|reaching|aim|aiming) (?:higher|for the top|the summit|the mountain|for the stars|for more)", "Focus" to 0.9),
        ph("(?:stand|standing|stood) (?:tall|strong|my ground|our ground|firm)|(?:hold|holding) (?:my|your|our) ground", "Focus" to 0.9),
        ph("(?:this|it) is (?:my|our) (?:time|moment|year|day)|(?:it's|its) (?:my|our) (?:time|moment|year)|my time to shine|now or never", "Focus" to 0.9),
        ph("(?:i|we)(?: will|'ll| gonna| am gonna|'m gonna| are gonna|'re gonna) (?:win|survive|make it|rise|overcome|prevail|conquer|be great|get there)", "Focus" to 1.0),
        ph("(?:i'm|i am|we're|we are|you're|you are) (?:unstoppable|invincible|unbreakable|a champion|champions|a fighter|fighters|a survivor|survivors|a warrior|warriors|stronger than|built for this)", "Focus" to 1.0),
        ph("(?:come|came|coming) back (?:stronger|harder|better)|(?:stronger|tougher|better) than (?:ever|before)", "Focus" to 1.0),
        ph("(?:one|1) (?:step|day|rep|mile) at a time|(?:don't|never|won't) (?:stop|quit) (?:believing|trying|fighting|running|moving|dreaming|climbing)", "Focus" to 1.0),
        ph("(?:go|going|goin) hard|(?:level|leveled|levelling|leveling) up|(?:turn|turning) it up a notch|(?:raise|raising) the bar", "Focus" to 0.7),
        ph("(?:nothing|no one|nobody|nothin) (?:can|will|gonna|is gonna|'s gonna) (?:stand in (?:my|our) way|break (?:me|us)|bring (?:me|us) down|hold (?:me|us) back)", "Focus" to 1.0),
        ph("(?:get|got|gotta|getting) (?:it|up) (?:done|and go)|(?:run|running|runnin) the (?:race|world|show)|(?:to|cross) the finish line|(?:the )?last (?:mile|lap|rep)", "Focus" to 0.9),
        ph("(?:believe|believed|believing) in (?:yourself|myself|ourselves|what you|what i)|(?:prove|proved|proving) (?:them|em|'em|everybody|everyone|the world|the doubters) wrong", "Focus" to 1.0),
        ph("(?:fire|hunger|fight) in (?:my|your|our) (?:eyes|heart|soul|veins|belly)|(?:heart|eye) of (?:a|the) (?:lion|tiger|champion|warrior)", "Focus" to 1.0),
        ph("(?:keep|keeping|kept) (?:on )?(?:pushing|climbing|fighting|grinding|rising)", "Focus" to 0.8),
        ph("(?:dig|digging|diggin) deep|(?:give|giving|gave) it (?:all|everything|your all|my all|a hundred|100)|leave it all (?:on the|out there)", "Focus" to 1.0),
        ph("(?:feel|feeling|feelin) the burn|(?:no|without) pain,? no gain|sweat it out|(?:hit|hitting) the gym|(?:pump|pumping) iron", "Focus" to 1.0),
        ph("(?:let's|lets|let us) (?:get it|do this|work)|(?:game time|it's go time|go time|game on)", "Focus" to 0.4, "Energetic" to 0.3),
        ph("(?:time to|gotta|got to|have to|need to) (?:shine|rise|grind|win|fight)", "Focus" to 0.6),
        ph("(?:won't|will not|wont|refuse to|never gonna) (?:fail|bend|back down)|failure (?:is not|isn't|ain't) an option", "Focus" to 1.0),
        ph("(?:higher|stronger|faster|better)(?:,| and) (?:higher|stronger|faster|better)", "Focus" to 0.9),
        ph("(?:on|at) the (?:top|edge|starting line|frontline|front line)|(?:in|into) the (?:ring|arena|fight|zone)|(?:on|in) a mission", "Focus" to 0.8),
        ph("(?:break|breaking|broke|bust|busting) (?:the|these|my|those|free from the|out of the) (?:chains|walls|ceiling|limits|mold|cage)", "Focus" to 1.0),
        ph("(?:i|we) (?:was|were) (?:born|made|built) (?:for|to)|(?:born|made|built) (?:for|to) (?:this|win|fight|lead|rise|run)|(?:was|were) meant to be great", "Focus" to 1.0),
        ph("(?:no|nobody|no one) (?:gonna|is gonna|can|will) (?:stop|take) (?:me|us)|you can't (?:stop|break|hold|keep) (?:me|us)", "Focus" to 1.0),
        ph("(?:watch|see) (?:me|us) (?:rise|run|shine|fly|win|go)|(?:here|now) (?:i|we) (?:come|go|rise|stand)", "Focus" to 0.8),
        ph("(?:the )?(?:grind|hustle|work) (?:don't|doesn't|never|won't) stop|(?:stay|staying|stayin) (?:hungry|humble|focused|strong|ready|grinding)", "Focus" to 1.0),
        ph("(?:show|showing|showed) (?:them|em|'em|the world|everybody|everyone) what (?:i|we|you)(?:'ve| have)? got|(?:make|making) (?:them|em|'em) believe", "Focus" to 1.0),
        ph("(?:i|we|you)(?:'ve| have) (?:got|gotta) (?:this|what it takes)|(?:you|i|we) got this", "Focus" to 0.9),
        ph("still standing|work ethic|counted out|go[- ]getter|self[- ]made|battle[- ]tested|hard[- ]working|number one|beast mode|grind mode", "Focus" to 0.9),
        ph("(?:rise|rising|stand|standing) (?:above|over) (?:it all|the rest|the noise|them)|(?:above|beyond) the (?:clouds|limits|stars)", "Focus" to 0.8),
        // Calm and dreams.
        ph("(?:close|closing|shut) (?:my|your|our) eyes", "Dreamy" to 0.6, "Calm" to 0.5),
        ph("(?:drift|drifting|float|floating) (?:off|away|along)", "Dreamy" to 0.8, "Calm" to 0.5),
        ph("lost in (?:a |the |your |my )?(?:dream|dreams|stars|eyes|music|moment)", "Dreamy" to 1.0, "Romantic" to 0.3),
        ph("(?:in|of) (?:my|your|our) dreams", "Dreamy" to 0.8),
        ph("peace of mind", "Calm" to 1.0),
        ph("(?:slow|slowing) (?:it )?down", "Calm" to 0.7, "Chill" to 0.5),
    )

    /** Section names and timings, not words: "[Chorus]", "[00:12.34]". */
    private val NOISE = Regex("\\[[^\\]]*]|<\\d+:\\d+(?:\\.\\d+)?>")
    private val SECTION = Regex("^\\s*\\[([^\\]]*)]\\s*$")
    private val TOKEN = Regex("[\\p{L}']+")
    /** Where a line breaks into parts (a negation doesn't reach past one). */
    private val CLAUSE = Regex("[,.;:!?()\"“”…]+|\\s[-–—]+\\s")

    /** A word as the lists have it: lower case, no apostrophes ("don't": "dont"; "runnin'": "running"). */
    internal fun word(raw: String): String {
        var w = raw.lowercase().replace('’', '\'')
        if (w.endsWith("in'")) w = w.dropLast(1) + "g"
        return w.replace("'", "")
    }

    /** The lists' word for w, trying its plain form ("tears", "dreaming", "kissed"): null if it's in none. */
    private fun find(w: String): List<Pair<String, Double>>? {
        WORD[w]?.let { return it }
        val tries = ArrayList<String>()
        if (w.length > 3 && w.endsWith("s")) { tries += w.dropLast(1); if (w.endsWith("es")) tries += w.dropLast(2) }
        if (w.length > 5 && w.endsWith("ing")) { val b = w.dropLast(3); tries += b; tries += b + "e"; if (b.length > 2 && b.last() == b[b.length - 2]) tries += b.dropLast(1) }
        if (w.length > 4 && w.endsWith("ed")) { val b = w.dropLast(2); tries += b; tries += b + "e"; if (b.length > 2 && b.last() == b[b.length - 2]) tries += b.dropLast(1) }
        if (w.length > 4 && w.endsWith("ly")) tries += w.dropLast(2)
        if (w.length > 4 && (w.endsWith("ies") || w.endsWith("ied"))) tries += w.dropLast(3) + "y"
        for (t in tries) WORD[t]?.let { return it }
        return null
    }

    private fun tokens(text: String): List<String> = TOKEN.findAll(text).map { word(it.value) }.filter { it.isNotEmpty() }.toList()

    /** Whether the text is an instrumental's (no words, or only "Instrumental"). */
    fun isInstrumental(lyrics: String?): Boolean {
        val words = lyrics?.let { NOISE.replace(it, " ") }?.let { tokens(it) }.orEmpty()
        return words.isEmpty() || (words.size <= 3 && words.any { it == "instrumental" })
    }

    /** What one line says: points per mood (each mood at most [LINE_MOST], so one crowded line can't carry a song). */
    private fun readLine(clauses: List<List<String>>): Map<String, Double> {
        val pts = HashMap<String, Double>()
        var glad = 0.0; var gloomy = 0.0
        var blues = 0
        fun add(mood: String, v: Double, turned: Boolean) {
            if (turned) {
                // "not happy": takes from Happy, and a glad word turned around leans sad; "not sad" leans a little glad.
                pts.merge(mood, -0.5 * v, Double::plus)
                if (mood == "Happy" || mood == "Romantic" || mood == "Calm") pts.merge("Sad", 0.3 * v, Double::plus)
                if (mood == "Sad") pts.merge("Happy", 0.2 * v, Double::plus)
            } else {
                pts.merge(mood, v, Double::plus)
                if (mood in GLAD) glad += v else if (mood in GLOOMY) gloomy += v
            }
        }
        for (ws in clauses) {
            if (ws.isEmpty()) continue
            val used = BooleanArray(ws.size)
            // Phrases first.
            val text = ws.joinToString(" ")
            val starts = IntArray(ws.size)
            var o = 0
            for (i in ws.indices) { starts[i] = o; o += ws[i].length + 1 }
            fun at(c: Int): Int { var i = 0; while (i + 1 < ws.size && starts[i + 1] <= c) i++; return i }
            for (p in PHRASES) for (m in p.re.findAll(text)) {
                if (m.value.isBlank()) continue
                val a = at(m.range.first); val b = at(m.range.last)
                if ((a..b).any { used[it] }) continue
                for (i in a..b) used[i] = true
                // A negation just before turns the phrase around ("didn't break my heart").
                val turned = (maxOf(0, a - 2) until a).any { !used[it] && ws[it] in NOT && ws[it] != "stop" && ws[it] != "quit" }
                for ((mood, v) in p.moods) add(mood, PHRASE_K * v, turned)
            }
            // Then single words.
            var boost = 1.0; var boostLeft = 0
            var notLeft = 0
            val inClause = HashSet<String>()   // a word said twice ("alone, alone") counts once
            for ((i, w) in ws.withIndex()) {
                if (used[i]) { notLeft = 0; boostLeft = 0; continue }
                if (w in NOT) { notLeft = if (notLeft > 0 && (w == "stop" || w == "quit")) 0 else 3; continue }   // "can't stop": not turned
                if (w in MORE) { boost = 1.5; boostLeft = 2; continue }
                if (w in BLUE) { if (notLeft == 0 && inClause.add(w)) blues++; if (notLeft > 0) notLeft--; continue }
                val hits = find(w)
                if (hits != null && inClause.add(w)) {
                    val turned = notLeft > 0
                    val k = if (boostLeft > 0) boost else 1.0
                    for ((mood, v) in hits) add(mood, v * k, turned)
                    boostLeft = 0
                }
                if (notLeft > 0) notLeft--
                if (boostLeft > 0) boostLeft--
            }
        }
        // "Blue" on its own: a little sad, unless the line around it is glad.
        if (blues > 0 && glad <= gloomy) pts.merge("Sad", 0.4 * minOf(blues, 2), Double::plus)
        for (k in pts.keys.toList()) pts[k] = pts.getValue(k).coerceAtMost(LINE_MOST)
        return pts
    }

    private const val PHRASE_K = 1.3     // a phrase says more than a word
    private const val LINE_MOST = 1.6    // the most one line gives a mood

    private val PAST = Regex("\\b(?:used to|back then|there was a time|once upon|in the old days|i was once)\\b")
    private val NOW = Regex("\\b(?:but now|now i|now im|now were|these days|anymore|no longer|from now on|not anymore|any more)\\b")
    private val CHORUS = Regex("chorus|hook|refrain", RegexOption.IGNORE_CASE)

    /** The mood of the words (see the object's note): every mood's score, its mood and second, valence, energy, themes. */
    fun read(lyrics: String?): LyricsReading {
        if (isInstrumental(lyrics)) return LyricsReading(instrumental = true, confidence = 1.0)
        // The lines, in order: each one's words in parts (split at commas and the like), its section, how often it comes.
        class Line(val key: String, val clauses: List<List<String>>, val chorus: Boolean, var weight: Double)
        val lines = ArrayList<Line>()
        var inChorus = false
        var nowLeft = 0
        var first = 0; var third = 0
        for (raw in lyrics!!.lines()) {
            val section = SECTION.find(raw)
            if (section != null) { inChorus = CHORUS.containsMatchIn(section.groupValues[1]); continue }
            val clean = NOISE.replace(raw, " ")
            val clauses = clean.split(CLAUSE).map { tokens(it) }.filter { it.isNotEmpty() }
            if (clauses.isEmpty()) continue
            val all = clauses.flatten()
            for (w in all) { if (w in FIRST) first++ else if (w in THIRD) third++ }
            val key = all.joinToString(" ")
            // The past counts less, a turn to now more ("used to cry, but now I smile"), and the line after that too.
            var w = 1.0
            if (PAST.containsMatchIn(key)) w *= 0.6
            if (NOW.containsMatchIn(key)) { w *= 1.4; nowLeft = 1 } else if (nowLeft > 0) { w *= 1.2; nowLeft-- }
            lines += Line(key, clauses, inChorus, w)
        }
        if (lines.isEmpty()) return LyricsReading(instrumental = true, confidence = 1.0)
        // Each different line once, weighed by how often it comes: a chorus counts more than a passing line, not 10 times.
        val times = HashMap<String, Int>()
        for (l in lines) times.merge(l.key, 1, Int::plus)
        val total = HashMap<String, Double>()
        val linesWith = HashMap<String, Double>()   // how many different lines say each mood
        val themeHits = HashMap<String, Double>()
        val done = HashSet<String>()
        for (l in lines) {
            if (!done.add(l.key)) continue
            val n = times.getValue(l.key)
            val repeat = 1 + 0.45 * (minOf(n, 5) - 1)
            val w = l.weight * repeat * (if (l.chorus && n == 1) 1.25 else 1.0)
            for (word in l.clauses.flatten().toSet()) for ((theme, ws) in THEMES) if (word in ws) themeHits.merge(theme, repeat, Double::plus)
            for ((mood, v) in readLine(l.clauses)) {
                total.merge(mood, v * w, Double::plus)
                if (v >= 0.3) linesWith.merge(mood, l.weight.coerceAtMost(1.0), Double::plus)
            }
        }
        val unique = done.size
        // A story about someone else (he, she, they far more than I and you): read a little less surely.
        val story = third >= 6 && third > 1.5 * first
        // Each mood's score: how much is said (saturating), and across how many lines (a theme held through the song).
        val spread = maxOf(3.0, 0.3 * unique)
        val scores = HashMap<String, Double>()
        // (8.4: the party and hype words still count, for Energetic: fromScores gives them to it)
        for (m in MoodRules.ALL + MoodRules.MERGED) {
            val t = total[m] ?: 0.0
            if (t <= 0) continue
            val cover = minOf(1.0, (linesWith[m] ?: 0.0) / spread)
            var s = (1 - exp(-t / 3.5)) * (0.45 + 0.55 * cover)
            if (story) s *= 0.9
            if (s >= LyricsReading.MIN_SCORE) scores[m] = s
        }
        val themes = themeHits.entries.filter { it.value >= 2.0 }.sortedByDescending { it.value }.take(3).map { it.key }
        // Valence and energy: where the moods said sit, by how much each is said.
        var vSum = 0.0; var eSum = 0.0; var wSum = 0.0
        for ((m, s) in scores) { val (va, en) = PLACE.getValue(m); vSum += va * s; eSum += en * s; wSum += s }
        val valence = if (wSum > 0) vSum / wSum else 0.0
        val energy = if (wSum > 0) eSum / wSum else 0.5
        val ranked = scores.values.sortedDescending()
        val s1 = ranked.getOrElse(0) { 0.0 }; val s2 = ranked.getOrElse(1) { 0.0 }
        val said = total.values.filter { it > 0 }.sum()
        val lead = if (s1 > 0) (s1 - s2) / s1 else 0.0
        var sure = (1 - exp(-said / 6)) * (0.6 + 0.4 * lead) * (if (story) 0.8 else 1.0)
        // Too little said for a mood: a low, capped confidence (the sound decides).
        if (said < 1.2 || s1 < 0.3) sure = minOf(sure, 0.2)
        return LyricsReading.fromScores(scores, valence, energy, themes, "words", sure.coerceIn(0.0, 0.95))
    }
}

/** (8.4.2) Readings made before 8.4 (most of them by the AI) use the twelve moods of then: Intense meant charged and
 *  powerful (a resilient anthem as much as a dark one), Dark gloomy, Focus music to study to. Folding Intense and Dark
 *  into Sad, as 8.4 did, made every intense, determined song Sad ("#1" by Imagine Dragons: Intense 0.6, themes
 *  self-reliance and resilience). Here they're read for what they meant: Intense and Dark are Sad only when the words
 *  are gloomy (else Intense is Energetic), and Focus, now workout music that pushes you on, comes from the reading's
 *  themes (resilience, perseverance, determination…), not from the old study-music score. */
object LyricsOld {
    private val OLD = setOf("Intense", "Hype", "Party", "Dark", "Chill")
    /** Themes that say the words push you on (workout Focus). */
    val PUSH = setOf("resilience", "perseverance", "determination", "triumph", "empowerment", "ambition", "self-reliance",
        "self-belief", "motivation", "overcoming", "persistence", "endurance", "grit", "victory", "strength", "defiance",
        "inner strength", "drive", "hustle", "willpower", "courage", "self-empowerment", "comeback", "rising up")
    fun isOld(raw: Map<String, Double>): Boolean = raw.keys.any { k -> OLD.any { it.equals(k, true) } }
    fun pushes(themes: List<String>): Int = themes.count { it.lowercase().trim() in PUSH }
    fun translate(raw: Map<String, Double>, valence: Double, themes: List<String>): Map<String, Double> {
        val out = LinkedHashMap<String, Double>()
        fun put(m: String, v: Double) { out.merge(m, v) { a, b -> maxOf(a, b) } }
        for ((k0, v) in raw) {
            val k = MoodRules.ALL.firstOrNull { it.equals(k0, true) } ?: OLD.firstOrNull { it.equals(k0, true) } ?: continue
            when (k) {
                "Intense" -> if (valence <= -0.2) put("Sad", v) else put("Energetic", 0.8 * v)
                "Dark" -> if (valence <= -0.1) put("Sad", v)
                "Hype", "Party" -> put("Energetic", v)
                "Chill" -> put("Calm", v)
                "Focus" -> {}   // then: music to study to; now: workout music (from the themes, below)
                else -> put(k, v)
            }
        }
        val n = pushes(themes)
        if (n > 0) put("Focus", if (n >= 2) 0.85 else 0.7)
        return out
    }
    /** A mood named in an old reading (its main one, its second), as it's read now. */
    fun moodOf(m: String?, valence: Double): String {
        val k = m?.trim().orEmpty()
        return when {
            k.equals("Intense", true) -> if (valence <= -0.2) "Sad" else "Energetic"
            k.equals("Dark", true) -> if (valence <= -0.1) "Sad" else ""
            k.equals("Focus", true) -> ""
            else -> MoodRules.ALL.firstOrNull { it.equals(MoodRules.canon(k), true) }.orEmpty()
        }
    }
}


/** (8.4.13) A song's words' reading after its file is looked at again: the file's, unless the app has one of its own
 *  that is better, or the file shows none. A reading the app has is never dropped because the file doesn't show it
 *  (it is kept and written into the file again); only Remove all moods (wiped) clears it. Returns the reading and
 *  whether it is in the file. */
object WordsAfterLook {
    fun pick(appLyr: String, appInFile: Boolean, fileWords: String, wiped: Boolean): Pair<String, Boolean> {
        if (wiped) return "" to false
        val kept = appLyr.takeIf { !appInFile || fileWords.isEmpty() }.orEmpty()
        val keepOwn = kept.isNotEmpty() && (fileWords.isEmpty() ||
            (LyricsReading.parse(kept)?.rank ?: 0) > (LyricsReading.parse(fileWords)?.rank ?: 0))
        return if (keepOwn) kept to false else fileWords to fileWords.isNotEmpty()
    }
}
