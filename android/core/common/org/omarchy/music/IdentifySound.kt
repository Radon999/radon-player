package org.omarchy.music

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/** Identify by sound…: AcoustID, by the song's sound. */
object IdentifySound {
    data class Identified(val title: String, val artist: String, val album: String, val type: String, val score: Double)

    /** (blocking) What a song is by its sound (AcoustID, then MusicBrainz's names), the likeliest first. */
    fun identify(path: String, secs: Int): List<Identified> {
        val key = Music.apiKeys["acoustid"] ?: error("Identify by sound needs an AcoustID key (Settings › More › Settings)")
        val (fp, d) = AudioTools.fingerprint(path, secs)
        val body = "client=${enc(key)}&duration=$d&fingerprint=${enc(fp)}&format=json&meta=${enc("recordings releasegroups compress")}"
        val res = httpJson("https://api.acoustid.org/v2/lookup", mapOf("Content-Type" to "application/x-www-form-urlencoded"),
            body.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
        if (res["status"].str != "ok") error(res["error"]["message"].str ?: "AcoustID didn't answer")
        val out = ArrayList<Identified>(); val seen = HashSet<String>()
        for (r in res["results"].list) for (rec in r["recordings"].list) {
            val title = rec["title"].str ?: ""
            val artist = rec["artists"].list.joinToString(", ") { it["name"].str ?: "" }
            for (g in rec["releasegroups"].list.ifEmpty { listOf(null) }.take(3)) {
                val k = "${norm(title)}|${norm(artist)}|${norm(g["title"].str ?: "")}"
                if (title.isNotEmpty() && seen.add(k)) out += Identified(title, artist, g["title"].str ?: "", g["type"].str ?: "", r["score"].dbl ?: 0.0)
            }
        }
        return out.take(12)
    }
}
