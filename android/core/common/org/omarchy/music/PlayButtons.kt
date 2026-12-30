package org.omarchy.music

/** Play, Pause, Next, a seek and the heart, wherever they are pressed: in the app, on the headphones, in the car, on
 *  the lock screen or the PC's media keys. While the app is the desktop's remote they go to the desktop. [Music]
 *  keeps the names the screens call and hands on. */
object PlayButtons {
    /** Play from the headphones, the car, the lock screen or the notification: what the app's own Play does, so the DJ
     *  is never left stuck (talking that never came, a set it was still picking, a set it hadn't introduced yet). */
    fun play() {
        if (Remote.active) { Remote.cmd("play"); return }
        val p = Music.player ?: return
        if (DjDirector.djPlay(p)) return   // the DJ's part of Play: it is never left stuck
        if (p.state == Engine.ENDED) {
            // The queue ran out and its last song is over: Play starts that song again (on the phone the player's own
            // play() did nothing there: the button said playing, in silence)
            Music.loadCurrent()
        } else if (p.state == Engine.IDLE || !p.hasItem) {
            // The player let go of the song it was playing: it goes on from where it was, not from its beginning
            if (PlaybackCore.loadedFor == Music.current()?.id && Music.position > 1.0) PlaybackCore.resumeAt = Music.position
            Music.loadCurrent()
        } else {
            // Playing on, so the queue isn't "ended" any more (Next on the last song had left it marked ended: the next
            // song added to the queue then cut this one off)
            PlaybackCore.ended = false
            p.play()
        }
    }

    /** Next from your headphones, the car, the lock screen or the PC's media keys. Paused (not while the DJ is talking),
     *  it's "Hey DJ" (8.4.34, the owner's): a beep, and the DJ listens; say "skip set" or anything else. Playing, Next
     *  skips one song as always. */
    fun next() {
        if (PlayButtonRules.buttonsWake(WakeWord.on) && PlayButtonRules.nextWakes(Remote.active, Music.paused, Music.djTalking, Music.current() != null)) {
            WakeWord.wokeByButton()
            return
        }
        // (8.4.35) where you were, for Next then Previous
        nextAt = System.currentTimeMillis(); fromId = Music.current()?.id; fromIndex = Music.index; fromAt = Music.position
        Music.next()
    }

    /** (9.0, the owner's) The app's own Next button: paused, the DJ listens ([PlayButtonRules.appNextWakes]);
     *  otherwise Next as always. */
    fun appNext() {
        if (PlayButtonRules.buttonsWake(WakeWord.on) && PlayButtonRules.appNextWakes(Remote.active, Music.paused, Music.djTalking, Music.current() != null)) {
            WakeWord.wokeByButton()
            return
        }
        Music.next()
    }

    private var nextAt = 0L
    private var fromId: String? = null
    private var fromIndex = 0
    private var fromAt = 0.0

    /** Previous from the phone's headphones, the car or the lock screen (not the app's own buttons, nor the PC's media
     *  keys: the owner's, "on PC… there's no need to really be hands-free"). Just after Next (8.4.35, the
     *  owner's: "using only buttons on the car's steering wheel"): the song you were on comes back where it was, and the
     *  DJ listens, as after "Hey DJ". Otherwise Previous as always. */
    fun previous() {
        val since = if (nextAt == 0L) -1L else System.currentTimeMillis() - nextAt
        // (9.2.4: the place you were at. A song in the queue twice, asked for again hours later, had its first place taken,
        // and the DJ went through all it had played since once more)
        val back = QueueUndoRules.indexIn(Music.queue.map { it.id }, fromIndex, fromId) ?: -1
        if (PlayButtonRules.buttonsWake(WakeWord.on) && PlayButtonRules.previousWakes(Remote.active, since, Music.current() != null) && back >= 0) {
            nextAt = 0L
            PlaybackCore.step("hands-free: Next then Previous")
            if (back != Music.index) { Music.resumeAt = fromAt; Music.playIndex(back) }
            WakeWord.wokeByButton()
            return
        }
        nextAt = 0L
        Music.previous()
    }

    fun togglePause() {
        if (Remote.active) { Remote.cmd(if (Remote.status.paused) "play" else "pause"); return }
        val p = Music.player ?: return
        if (Music.current() == null) return
        // Pause while the DJ talks: she stops, and the set's song waits paused at its start
        if (Music.djTalking) { Music.djHush(); p.pause(); return }
        if (p.isPlaying) p.pause() else play()
    }

    fun seek(seconds: Double) {
        if (Remote.active) { Remote.cmd("seek", "position" to seconds); return }
        Music.player?.seekTo((seconds * 1000).toLong())
        Music.position = seconds
    }

    /** The heart: liked on the song's own service (and loved on Last.fm); taken back if the service says no. */
    fun toggleLike() {
        if (Remote.active) { Remote.cmd("like"); return }
        val t = Music.current() ?: return
        val src = Music.sources[t.source] ?: return
        if (!src.signedIn) return
        val like = t.id !in Music.liked
        Music.liked = if (like) Music.liked + t.id else Music.liked - t.id
        Music.bg({ src.rate(t, like); if (LastFm.connected) runCatching { LastFm.love(t, like) } }) { _, err ->
            if (err != null) {
                Music.liked = if (like) Music.liked - t.id else Music.liked + t.id
                Music.toast("Couldn't ${if (like) "like" else "unlike"} it: ${err.message?.take(80)}")
            }
        }
    }
}
