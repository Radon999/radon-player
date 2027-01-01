package org.omarchy.music

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** (1 Jan 2027, the owner's: no synced lyrics while one device plays for the other) The lyrics of a song that plays from the
 *  other device's file: the PC's song shown on the phone (its remote), or the phone's song played on the PC. Its file can't
 *  be read here, so its timed lyrics were never found and only what the lyrics sites had was shown. The device that has the
 *  song is asked; then your own copy of it here. */
object AwayLyrics {
    private val client by lazy { HTTP.newBuilder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS).build() }
    /** Found here by hand (the Lyrics tab's search) for such a song: shown until the app closes. */
    private val picked = ConcurrentHashMap<String, Lyrics.Got>()

    /** A phone's song, as the PC plays it ([PhoneShare]). */
    private fun phones(t: Track) = t.id.startsWith("ph") && t.file.orEmpty().let { it.startsWith("http") && "/song/" in it }

    fun isAway(t: Track): Boolean = phones(t) || (Remote.active && Remote.status.let { s -> s.track?.id == t.id || s.queue.any { it.id == t.id } })

    /** This device's own song when that is what the other one plays (the phone's, on the PC), else t. */
    fun own(t: Track): Track = if (phones(t)) PhoneShare.ownSong(t) ?: t else t

    fun pick(t: Track, g: Lyrics.Got) { if (isAway(t)) picked[t.id] = g }

    private fun timed(g: Lyrics.Got?) = g != null && (g.instrumental || Lyrics.parseLrc(g.synced).isNotEmpty())

    /** (blocking) The lyrics of t, a song that [isAway], or null: then they're looked up by its name as any song's are. */
    fun get(ctx: Ctx, t: Track): Lyrics.Got? {
        picked[t.id]?.let { return it }
        val there = runCatching { ask(t) }.getOrNull()
        if (timed(there)) return there
        val here = yourCopy(t)?.let { runCatching { Lyrics.get(ctx, it) }.getOrNull() }
        return if (timed(here)) here else there ?: here
    }

    /** Your own copy of it on this device (the same song by name, artist, album and length). */
    private fun yourCopy(t: Track): Track? = runCatching { Music.localOf(t.copy(id = "away:" + t.id, source = "away", file = null)) }.getOrNull()
        ?.takeIf { it.isFile || Music.lib.has(it.id) }

    /** What the other device has for it. (An app there too old to say answers with an error: null.) */
    private fun ask(t: Track): Lyrics.Got? {
        val answer = if (Remote.active) http("http://${Remote.host}/lyrics?id=${enc(t.id)}", Remote.headers(), client = client)
            else if (phones(t)) http(t.file!!.replaceFirst("/song/", "/lyrics/"), client = client) else return null
        return JSON.decodeFromString(Lyrics.Got.serializer(), answer).takeIf { it.has }
    }

    /** What is answered to the other device: a song's lyrics as they're shown here. */
    fun said(g: Lyrics.Got): String = JSON.encodeToString(Lyrics.Got.serializer(), g)
}
