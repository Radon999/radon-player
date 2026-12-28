package org.omarchy.music

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.omarchy.music.MoodExampleRules as R

/** (9.1.8, the owner's) The mood examples as a file (mood-examples.json): Back up examples… saves it where you choose, and
 *  Restore examples… takes it in, on this device or the other. It holds the ones you made ("own"), the ones moved to the
 *  base app by hand ("moved") and, when asked for, the base app's ("base_app"), a line each as the app keeps them
 *  ([MoodExampleRules.line]), beside what the scan is tuned from ("examples"). */
object MoodExampleFileRules {
    const val APP = "Radon Player mood examples"
    const val BACK_UP = "Back up examples…"
    const val RESTORE = "Restore examples…"
    fun name(day: String) = "Radon Player mood examples $day.json"

    data class Held(val own: List<R.Example> = emptyList(), val moved: List<R.Example> = emptyList(), val base: List<R.Example> = emptyList()) {
        val isEmpty get() = own.isEmpty() && moved.isEmpty() && base.isEmpty()
    }

    private fun lines(l: List<R.Example>): JsonElement = JsonArray(l.map { JsonPrimitive(R.line(it)) })

    /** What goes into the file for these (base empty: only yours). */
    fun parts(h: Held): Map<String, JsonElement> = buildMap {
        put("own", lines(h.own)); put("moved", lines(h.moved))
        if (h.base.isNotEmpty()) put("base_app", lines(h.base))
    }

    /** The examples in a file, or null when it isn't one of these. One from before 9.1.8 has only "examples" (yours that
     *  weren't in the base app yet), without the lines: those are read. */
    fun read(text: String): Held? {
        val o = runCatching { JSON.parseToJsonElement(text.trim().removePrefix("\uFEFF")) as? JsonObject }.getOrNull() ?: return null
        if (o["app"].str != APP) return null
        fun of(k: String) = o[k].list.mapNotNull { e -> e.str?.let { R.parse(it) } }
        val own = if (o["own"] is JsonArray) of("own") else o["examples"].list.mapNotNull { example(it as? JsonObject ?: return@mapNotNull null) }
        return Held(own, of("moved"), of("base_app"))
    }

    private fun example(o: JsonObject): R.Example? {
        val title = o["title"].str?.takeIf { it.isNotBlank() } ?: return null
        val right = when (o["verdict"].str) { "right" -> true; "wrong" -> false; else -> return null }
        val on = (o["made_on"] as? JsonPrimitive)?.content == "true"   // (without it, the album is only for information)
        return R.Example(title, o["artist"].str.orEmpty(), o["had"].list.mapNotNull { it.str }, right, o["should"].list.mapNotNull { it.str },
            o["at"].long ?: 0, album = if (on) o["album"].str.orEmpty() else "", length = if (on) o["length"].long?.toInt() ?: 0 else 0)
    }

    /** What is here with a file's put in: nothing here is lost, and a song with an example in both keeps the newest. */
    fun restored(here: Held, file: Held): Held {
        fun both(a: List<R.Example>, b: List<R.Example>) = R.all(R.together(a.joinToString("\n") { R.line(it) }, b.joinToString("\n") { R.line(it) }))
        return Held(both(here.own, file.own), both(here.moved, file.moved), both(here.base, file.base))
    }

    /** How many examples were new here, or newer than the one here. */
    fun new(before: Held, after: Held): Int {
        fun came(a: List<R.Example>, b: List<R.Example>): List<R.Example> { val had = a.toSet(); return b.filter { it !in had } }
        return (came(before.own, after.own) + came(before.moved, after.moved) + came(before.base, after.base)).distinctBy { it.key to it.at }.size
    }

    private fun n(n: Int) = "%,d mood example%s".format(n, if (n == 1) "" else "s")
    fun backedUp(h: Held) = "Backed up " + (if (h.base.isEmpty()) "${n(h.own.size)} of yours" else "${n(h.own.size)} of yours and ${n(h.base.size)} of the base app's")
    fun said(new: Int, file: Held) = if (new == 0) "Everything in that backup is here already" else "Restored: ${n(new)} from the backup ${if (new == 1) "was" else "were"} new here"
    const val NOT_ONE = "That isn't a mood examples backup: choose a file saved with Back up examples…, or a mood-examples.json"

    const val MINE = "Your mood examples"
    const val BOTH = "The base app's and yours"
    /** made: how many you made; inBase: how many of those are the base app's now. */
    fun mineLine(made: Int, inBase: Int) = if (made == 0) "You haven't made any yet." else
        (if (made == 1) "The one" else "The ${"%,d".format(made)}") + " you made yourself" + (if (inBase > 0) ", the ${"%,d".format(inBase)} that are in the base app now included." else ".")
    fun bothLine(base: Int) = "The same, and the ${"%,d".format(base)} that come with the app."

    /** The ⓘ, before the file's place. */
    const val ABOUT = "Your mood examples are the songs you marked Mood is right or Mood is wrong, or gave moods yourself. Every time you change one, " +
        "the app saves all of them in a file, mood-examples.json, together with the base app's examples.\n\n" +
        "The file is here, in case you want to back it up yourself:"
    /** The ⓘ, after it. */
    fun about(onPhone: Boolean) = (if (onPhone) "Android keeps that folder private: file managers can't open it, and removing the app deletes it. So on the phone, " +
            "use $BACK_UP to save a copy where you can reach it, such as Downloads."
        else "Copy it to anywhere safe. To use the copy again, use $RESTORE and choose it: putting it back in that folder by hand does nothing, as the app writes over it.") +
        "\n\n$BACK_UP saves the same kind of file where you choose. It asks whether you want only your own examples, or the base app's too.\n\n" +
        "$RESTORE takes one in. Nothing you have is removed: the examples are added, and a song with one in both places keeps the newest. " +
        "Their songs get those moods.\n\n" +
        "To move your examples between the PC and the phone with a file: back them up on one, get the file to the other (a USB cable, or a cloud drive such as " +
        "Google Drive), and restore it there. When the two are paired, Sync takes them across without a file."
}
