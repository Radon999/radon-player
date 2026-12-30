package org.omarchy.music

import kotlin.math.roundToInt

/** (8.4, the owner's) "Why this mood?": a song's moods in plain words, each with what put it there and how much (the
 *  sound, the words, Last.fm's tags of the song and of its artist, the file's genre), and the song's energy (1–10). */
object MoodWhyRules {
    private val CLUE = linkedMapOf("sound" to "the sound", "words" to "the words", "tags" to "Last.fm's tags",
        "artist" to "the artist's Last.fm tags", "genre" to "the genre")

    /** What the sound is like, in a few plain words ("slow (72 BPM), quiet, warm, minor key, a soft beat"). */
    fun soundWords(f: SoundFeatures): String {
        val out = ArrayList<String>()
        val loud = MoodRules.moodLoud(f)
        if (f.bpm > 0) out += (when { f.bpm < 90 -> "slow"; f.bpm < 115 -> "medium pace"; else -> "fast" }) + " (${f.bpm.roundToInt()} BPM)"
        else out += "no steady beat"
        out += when { loud >= -8.5 -> "loud"; loud >= -13 -> "medium loud"; else -> "quiet" }
        out += when { f.bright >= 2300 -> "bright"; f.bright <= 1500 -> "warm and dark"; else -> "neither bright nor dark" }
        out += when { f.major >= 0.25 -> "major key (a guess)"; f.major <= -0.25 -> "minor key (a guess)"; else -> "key unclear" }
        if (f.bpm > 0) out += when { f.beat >= 0.5 -> "a strong beat"; f.beat >= 0.3 -> "a clear beat"; else -> "a soft beat" }
        if (f.parts) out += "calm for ${(f.calm * 100).roundToInt()}% of it, lively for ${(f.lively * 100).roundToInt()}%"
        if (MoodRules.buildsUp(f)) out += "it builds up" else if (MoodRules.windsDown(f)) out += "it winds down"
        return out.joinToString(", ")
    }

    /** Each mood shown, with what put it there: "Sad: the sound 55%, the words 30%, Last.fm's tags 15%". Only clues that
     *  pushed it up count; a mood with nothing to show says so. */
    fun lines(moods: List<String>, why: Map<String, Map<String, Double>>, words: Boolean = true): List<String> = moods.map { m ->
        val parts = why[m].orEmpty().filterValues { it > 0.01 }
        val total = parts.values.sum()
        parts[MoodModel.LEARNT]?.let { return@map "$m: ${(it * 100).roundToInt()}% likely, by its whole sound" + (if (words) ", its words" else "") +
            " and its artist, learnt from over a thousand songs marked by hand" }
        if (total <= 0) "$m: what the song's other moods leave room for"
        else "$m: " + CLUE.keys.filter { (parts[it] ?: 0.0) > 0 }.sortedByDescending { parts[it] }
            .joinToString(", ") { "${CLUE[it]} ${((parts[it] ?: 0.0) / total * 100).roundToInt()}%" }
    }

    /** The energy line: "Energy 7 of 10". */
    fun energy(step: Int): String = "Energy $step of 10"
}
