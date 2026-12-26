package org.omarchy.music

/** The player underneath the app: ExoPlayer on the phone (or a cast device), mpv on the PC. The app (Music) tells it
 *  what to play and asks it where it is; everything else (queues, plays, crossfade's timing) is the app's own. */
interface Engine {
    /** Sounding now (not paused, not loading). */
    val isPlaying: Boolean
    /** Where it is, and how long the song is (0 if not known yet), in milliseconds. */
    val positionMs: Long
    val durationMs: Long
    /** One of [IDLE], [BUFFERING], [READY], [ENDED]. */
    val state: Int
    /** Whether it has a song loaded at all. */
    val hasItem: Boolean
    /** The address of the song loaded (for crossfade's second player), or null. */
    val currentUri: String?
    /** 0 to 1. */
    var volume: Float
    /** Plays as soon as it can (true), or waits paused (false). */
    var playWhenReady: Boolean

    fun play()
    fun pause()
    fun seekTo(ms: Long)
    /** Load item, from startMs; it plays once [playWhenReady]. */
    fun load(item: PlayItem, startMs: Long)
    /** Speed (1 = as recorded); pitch 1 keeps the pitch, otherwise it goes with the speed. */
    fun setSpeed(speed: Float, pitch: Float)
    /** The song's sample rate and bits (0 if not known), for bit-perfect. */
    val audioRate: Int
    val audioBits: Int

    /** A second player of the same kind, the song at uri ready and paused at startMs, silent: crossfade's ending song.
     *  null where there's none to be had (a cast device). */
    fun tail(uri: String, startMs: Long): Engine?
    /** (8.4.57) Whether [tail] can open a song that plays straight off the network without downloading it again: the
     *  phone's player keeps what it streams as it plays, and the second player reads the ending from that. Where it
     *  can't (the PC's), crossfade opens a streamed song's ending from a copy fetched whole. */
    val reopensStreams: Boolean get() = false
    /** The song's last sound has been played (all of it out of the speakers), though the player may not have said it
     *  ended yet. false where it can't be told (the PC's mpv says so itself). */
    val audioEnded: Boolean get() = false
    /** There's still music coming out (the player is still handing it over, or its last sound is still playing out):
     *  a song whose file runs longer than its length says is still playing, not run on. null: can't be told (mpv). */
    val audioPlaying: Boolean? get() = null
    /** (8.4.16, the owner's: "gapless is still not working") The player's own gapless: the next song put in line inside
     *  this very player, so it follows this one with no gap at all (the player itself goes from the last sample of one
     *  to the first of the next). null: nothing in line. Whether this player can (false: gapless goes the old way). */
    fun queueNext(item: PlayItem?, startMs: Long = 0): Boolean = false
    /** Run (on the screen's thread) when the player has moved on by itself to the song [queueNext] put in line. */
    fun onQueuedStarted(run: (() -> Unit)?) {}
    /** (8.4.17) Gapless's silence cut: go now to the song [queueNext] put in line (at the place it was to start), the
     *  silence left at the end of this one skipped. Seen as the player moving on by itself ([onQueuedStarted]). false:
     *  nothing in line, or this player can't. */
    fun skipToQueued(): Boolean = false
    /** Run once when this one starts sounding. */
    fun onceSounding(run: () -> Unit)
    /** Done with it (a tail). */
    fun release()

    companion object {
        const val IDLE = 1
        const val BUFFERING = 2
        const val READY = 3
        const val ENDED = 4
    }
}

/** A song for the engine: where it is, what kind (null: the engine works it out), and what it's called (for the
 *  notification and the lock screen). art: a picture's address (a path or a web address), or null. */
data class PlayItem(val uri: String, val id: String, val mime: String?, val title: String, val artist: String,
                    val album: String, val art: String?)
