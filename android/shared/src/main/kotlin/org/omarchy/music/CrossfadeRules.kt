package org.omarchy.music

/** When a song fades into the next (Settings › Playback › Between songs › Crossfade), and when it doesn't: the rules alone, taken out of Music
 *  (the playback service, docs/rebuild/RADON_REBUILD_PLAN.md, Phase 9). The fading itself, with its second player,
 *  stays where the players are. Seconds throughout. */
object CrossfadeRules {
    /** Crossfade isn't used at all now: it's off, or it can't be done (bit-perfect: the music goes out untouched;
     *  Repeat one; this device is only the remote; casting; a stream, which can't be opened twice) or shouldn't
     *  (the music is turned down under the DJ's voice). */
    fun unavailable(on: Boolean, bitPerfect: Boolean, repeatOne: Boolean, remote: Boolean, casting: Boolean, streaming: Boolean, ducked: Boolean): Boolean =
        !on || bitPerfect || repeatOne || remote || casting || streaming || ducked

    /** Whether the song playing comes straight off the network (the stream's own address, or one in pieces): its
     *  ending can't be opened a second time to fade out. A streamed song that was fetched whole while the one before
     *  it played (Fetch the next song ahead) plays from that fetched file, and fades like a file of yours (6.1.1:
     *  no streamed song was ever crossfaded). (9.0) The phone's player keeps what it streams, and its second player
     *  opens the ending from that (Engine.reopensStreams): there such a song fades too, with nothing fetched again. */
    fun streamedDirect(streaming: Boolean, uri: String?): Boolean =
        streaming && (uri == null || uri.startsWith("http") || uri.startsWith("data:") || uri.contains(".m3u8") || uri.contains("base64,"))

    /** Where in a song of this length the fade begins, fading over this many seconds; null for a song too short to
     *  fade (under three times the fade). */
    fun fadeAt(length: Double, seconds: Double): Double? = if (length < seconds * 3) null else length - seconds

    /** These two songs aren't faded into each other: they follow each other on one album (Smart transitions: they
     *  flow as the record has them), or the DJ talks between them (a new set, or a word before the next song). */
    fun keptApart(sameAlbum: Boolean, smartTransitions: Boolean, djTalksBetween: Boolean, pair: Boolean = false): Boolean =
        (smartTransitions && sameAlbum) || djTalksBetween || pair   // (a transition pair runs on as the songs do, never faded)

    /** Time to get the ending ready in its second player: in the five seconds before the fade, if it isn't yet. */
    fun getReady(position: Double, fadeAt: Double, ready: Boolean): Boolean = !ready && position >= fadeAt - 5 && position < fadeAt

    /** (8.4.13) With Repeat all, the last song of a list that isn't shuffled goes into its first: that's the song coming
     *  next, so it fades in (a shuffled list is shuffled again first, so what comes next isn't known yet). */
    fun roundsTo(after: QueueRules.After, shuffled: Boolean, size: Int): Boolean =
        after == QueueRules.After.ROUND_AGAIN && !shuffled && size > 1
}

/** (8.4.13, the owner's) Settings › Playback › Between songs: what happens as one song ends and the next begins. Normal:
 *  the next is loaded once the song has ended (a moment's gap). Gapless: the next is ready, paused at its start, in a
 *  second player before the song ends and starts the moment its last sound is out, so an album that runs on (a live
 *  album, a mix) runs on. Crossfade: the two overlap, one fading out as the other fades in. One at a time. */
object BetweenSongs {
    const val NORMAL = "normal"; const val GAPLESS = "gapless"; const val CROSSFADE = "crossfade"
    /** (8.4.18, the owner's: "a mix of gapless and crossfade… the crossfade would just start sooner, before the sound
     *  even ends") A crossfade timed to the songs' sound, not their files: it ends at this song's last sound (the
     *  silence after it skipped) and the next comes in from its first sound. Both switches on. */
    const val BLEND = "blend"
    val MODES = listOf(NORMAL to "Normal", GAPLESS to "Gapless", CROSSFADE to "Crossfade", BLEND to "Gapless crossfade")

    /** The way set, from the two switches (crossfade first: it was there before gapless; both: Gapless crossfade). */
    fun mode(crossfade: Boolean, gapless: Boolean): String =
        if (crossfade && gapless) BLEND else if (crossfade) CROSSFADE else if (gapless) GAPLESS else NORMAL

    /** The two switches for a way: (crossfade, gapless). */
    fun switches(mode: String): Pair<Boolean, Boolean> = (mode == CROSSFADE || mode == BLEND) to (mode == GAPLESS || mode == BLEND)

    /** Whether the way has a crossfade (and its length slider). */
    fun fades(mode: String): Boolean = mode == CROSSFADE || mode == BLEND
}

/** Gapless's rules (the doing of it is the playback's). Seconds, except where it says milliseconds. */
object GaplessRules {
    /** The next song is got ready in its second player this long before the end. */
    const val READY_S = 8.0
    /** From this long before the end the end is watched closely (every few milliseconds at the last). */
    const val WATCH_S = 2.0
    /** The next song is started this long before the last sound of this one is out: the moment a paused, ready player
     *  takes to sound once told to. */
    const val LEAD_MS = 40L
    /** A song shorter than this goes the usual way (there's no time to get the next one ready). */
    const val MIN_S = 15.0

    /** Gapless isn't used now: it's off, Crossfade is on (it has the change), bit-perfect (the music goes out untouched,
     *  and the hand-over turns volumes), Repeat one, this device is only the remote, casting, or the DJ is talking over it. */
    fun unavailable(on: Boolean, crossfade: Boolean, bitPerfect: Boolean, repeatOne: Boolean, remote: Boolean, casting: Boolean, ducked: Boolean): Boolean =
        !on || crossfade || bitPerfect || repeatOne || remote || casting || ducked

    /** A song address gapless can open a second time: a file (yours, a download, a streamed song fetched whole), never
     *  a stream straight off the network. */
    fun usable(uri: String?): String? = uri?.takeIf { it.isNotEmpty() && !CrossfadeRules.streamedDirect(true, it) }

    /** Time to start the next song: this one says it's over, or it's within [LEAD_MS] of its end (not a file running
     *  on past the length it says, more than a moment: that one is waited for to say it's over). */
    fun startNext(remainMs: Long, over: Boolean): Boolean = over || remainMs in -200L..LEAD_MS

    /** (8.4.15) How long is left of the song now, ms: the player says where it is only now and then (a jump every so
     *  often), so between two of its words the time since the last one is counted on (at the song's speed). Gapless
     *  missed its moment going by the last word alone, and the song ended the usual way, with its gap. */
    fun remainNow(durationMs: Long, lastPosMs: Long, sinceLastMs: Long, speed: Float = 1f): Long =
        durationMs - (lastPosMs + (sinceLastMs.coerceIn(0L, 1000L) * speed.coerceIn(0.25f, 4f)).toLong())
}
