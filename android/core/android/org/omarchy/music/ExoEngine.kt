package org.omarchy.music

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/** The phone's engine: an ExoPlayer (or the cast device's player) under the app. */
class ExoEngine(val p: Player, private val ctx: Ctx, private val eq: EqProcessor? = null) : Engine {
    // Ignore Bluetooth devices: this player plays where the music's kept too (not the cast device's: it has no output here)
    init {
        (p as? ExoPlayer)?.let { BtRoute.attach(it) }
        // Sound only: a cover picture stored in a file as a one-frame video (or an image or lyrics track) kept the player
        // "playing" after the music had ended, its clock running on past the song's end for a second or two before
        // the next song came (Problems: "ran on past its end", nearly every song).
        runCatching {
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).setTrackTypeDisabled(C.TRACK_TYPE_IMAGE, true)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
        }
    }
    // A song with sound in it that the player can't play (a kind of samples it has no way with) "plays" in silence, its
    // clock counting: said in Settings › Problems with what the file holds, and to the listener.
    init {
        p.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                if (!tracks.containsType(C.TRACK_TYPE_AUDIO) || tracks.isTypeSupported(C.TRACK_TYPE_AUDIO)) return
                val what = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.flatMap { g -> (0 until g.length).map { g.getTrackFormat(it) } }
                    .joinToString("; ") { f -> "${f.sampleMimeType}, samples ${f.pcmEncoding}, ${f.sampleRate} Hz, ${f.channelCount} ch" }
                Crashes.note("“${Music.current()?.title}” has sound the player can't play, so it is silent ($what)")
                Music.toast("This song's sound is of a kind the app can't play: it's noted in Settings › Problems")
            }
        })
    }
    // The music is all played out: the output says so, or (an output that never says so: seen over Bluetooth with the
    // DJ on, where every song heard to its end was followed by a minute of nothing) the song's end was handed to it half
    // a second ago or more and the player's clock has reached the song's length.
    override val audioEnded: Boolean get() {
        val e = eq ?: return false
        if (e.sinkEnded) return true
        val d = p.duration
        return e.sinkEos && System.currentTimeMillis() - e.sinkEosAt >= 500 && d > 0 && p.currentPosition >= d - 50
    }
    // Music is still coming out: the output took more of it in the last second and a half, or the song's end was handed
    // to it under four seconds ago and it hasn't played out (what it still holds is a second or so, never a minute).
    override val audioPlaying: Boolean? get() = eq?.let {
        val now = System.currentTimeMillis()
        (!it.sinkEos && now - it.sinkFedAt < 1500) || (it.sinkEos && !it.sinkEnded && now - it.sinkEosAt < 4000)
    }

    override val isPlaying get() = p.isPlaying
    override val positionMs get() = p.currentPosition
    override val durationMs get() = p.duration.coerceAtLeast(0)
    override val state get() = p.playbackState
    override val hasItem get() = p.mediaItemCount > 0
    override val currentUri get() = p.currentMediaItem?.localConfiguration?.uri?.toString()
    override var volume: Float
        get() = p.volume
        set(v) { p.volume = v }
    override var playWhenReady: Boolean
        get() = p.playWhenReady
        set(v) { p.playWhenReady = v }

    override fun play() = p.play()
    override fun pause() = p.pause()
    override fun seekTo(ms: Long) = p.seekTo(ms)

    override fun load(item: PlayItem, startMs: Long) {
        queuedId = null; skipping = false
        p.setMediaItem(mediaItem(item), startMs)
        p.prepare()
    }

    private fun mediaItem(item: PlayItem): MediaItem {
        val art = ArtProvider.uri(ctx, item.art)   // content:// so Android Auto can show it (it can't open file://)
        return MediaItem.Builder().setUri(item.uri).setMediaId(item.id)
            .apply { item.mime?.let { setMimeType(it) } }
            .setMediaMetadata(MediaMetadata.Builder().setTitle(item.title).setArtist(item.artist).setAlbumTitle(item.album)
                .setArtworkUri(art).build())
            .build()
    }

    // ---- (8.4.16) ExoPlayer's own gapless: the next song as a second item in this player ----
    @Volatile private var queuedId: String? = null
    private var queuedStart = 0L        // (8.4.17) where the song in line starts: past the silence at its start
    private var skipping = false        // (8.4.17) gone to it early, the silence at this one's end skipped
    private var queuedStarted: (() -> Unit)? = null
    override fun queueNext(item: PlayItem?, startMs: Long): Boolean {
        if (p !is ExoPlayer) return false
        runCatching { while (p.mediaItemCount > p.currentMediaItemIndex + 1) p.removeMediaItem(p.mediaItemCount - 1) }
        queuedId = null; queuedStart = 0L; skipping = false
        if (item == null) return true
        return runCatching { p.addMediaItem(mediaItem(item)); queuedId = item.id; queuedStart = startMs.coerceAtLeast(0L); true }.getOrDefault(false)
    }
    override fun skipToQueued(): Boolean {
        if (p !is ExoPlayer || queuedId == null || p.mediaItemCount <= p.currentMediaItemIndex + 1) return false
        skipping = true
        return runCatching { p.seekTo(p.currentMediaItemIndex + 1, queuedStart); true }.getOrElse { skipping = false; false }
    }
    override fun onQueuedStarted(run: (() -> Unit)?) { queuedStarted = run }
    init {
        p.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val q = queuedId ?: return
                val auto = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                if (!(auto || (skipping && reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)) || mediaItem?.mediaId != q) return
                queuedId = null; skipping = false
                // (8.4.17) moved on by itself: past the silence at the new song's start (a skip went straight there)
                if (auto && queuedStart > 0) runCatching { p.seekTo(queuedStart) }
                queuedStart = 0L
                // the song that ended out of the player (it holds one song again, as the rest of the app expects)
                runCatching { while (p.currentMediaItemIndex > 0) p.removeMediaItem(0) }
                queuedStarted?.invoke()
            }
        })
    }

    override fun setSpeed(speed: Float, pitch: Float) { p.playbackParameters = PlaybackParameters(speed, pitch) }

    override val audioRate get() = (p as? ExoPlayer)?.audioFormat?.sampleRate ?: 0
    override val audioBits get() = (p as? ExoPlayer)?.audioFormat?.let { pcmBits(it.pcmEncoding) } ?: 0

    /** Crossfade's ending song: a player of its own with the same EQ, Boost, limiter and the rest as the main one
     *  (a copy of its processor), so the ending sounds just as it did; before, it played without them and came in
     *  loud for a moment. */
    override val reopensStreams: Boolean get() = p is ExoPlayer && StreamCache.on(ctx)

    override fun tail(uri: String, startMs: Long): Engine? {
        if (p !is ExoPlayer) return null
        val eq = EqProcessor().apply { copyFrom(Music.eqProcessor) }
        val x = ExoPlayer.Builder(ctx, renderers(ctx, eq))
            .setMediaSourceFactory(StreamCache.sources(ctx))   // (9.0) a streamed song's ending: from what the player kept
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
            .build()
        BtRoute.withoutFocus(x)
        // (the song as the player has it: a stream in pieces needs its kind said, as it was for the player)
        val same = p.currentMediaItem?.takeIf { it.localConfiguration?.uri?.toString() == uri }
        x.setMediaItem(same ?: MediaItem.fromUri(uri), startMs)
        x.volume = 0f
        x.playWhenReady = false
        x.prepare()
        return ExoEngine(x, ctx, eq)
    }

    override fun onceSounding(run: () -> Unit) {
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) return
                p.removeListener(this)
                run()
            }
        })
    }

    override fun release() {
        (p as? ExoPlayer)?.let { BtRoute.detach(it) }
        p.release()
    }

    companion object {
        /** The phone's renderers: the EQ in the audio path, for 16-bit music and (EqSink) hi-res too. Smooth distortion's
         *  peak repair goes first, so resampling and the EQ get the rebuilt peaks and its 3 dB of room. */
        fun renderers(ctx: Ctx, eq: EqProcessor) = object : DefaultRenderersFactory(ctx) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
                val inner = DefaultAudioSink.Builder(context)   // bit-perfect straight to a USB DAC: see UsbDirect
                    .setAudioProcessors(arrayOf(PeakRepairProcessor(eq), ResampleProcessor(context), eq))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build().also { SoundPlace.of(it) }   // (9.2.5) asked where it really plays, for the EQ
                return EqSink(UsbAudioSink(inner), eq, inner)
            }

            // The decoder's renderer, with room for any FLAC frame (DecoderRoom): the stock one gives the decoder what
            // the file says its biggest frame is, or the decoder's own default when it doesn't say, and throws away
            // every frame that doesn't fit.
            override fun buildAudioRenderers(context: android.content.Context, extensionRendererMode: Int,
                                             mediaCodecSelector: androidx.media3.exoplayer.mediacodec.MediaCodecSelector, enableDecoderFallback: Boolean,
                                             audioSink: AudioSink, eventHandler: android.os.Handler,
                                             eventListener: androidx.media3.exoplayer.audio.AudioRendererEventListener,
                                             out: java.util.ArrayList<androidx.media3.exoplayer.Renderer>) {
                val made = java.util.ArrayList<androidx.media3.exoplayer.Renderer>()
                super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, made)
                for (r in made) out.add(if (r is androidx.media3.exoplayer.audio.MediaCodecAudioRenderer)
                    RoomyAudioRenderer(context, codecAdapterFactory, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, audioSink) else r)
            }
        }.setEnableAudioFloatOutput(true).setMediaCodecSelector { mime, secure, tunneling ->
            // Settings › Sound quality › Android's own FLAC decoder: the phone maker's (c2.sec…, OMX.SEC…, and any other
            // that isn't Android's) goes after Android's (c2.android…, OMX.google…), for FLAC only. Asked at each song.
            val all = androidx.media3.exoplayer.mediacodec.MediaCodecUtil.getDecoderInfos(mime, secure, tunneling)
            // With bit-perfect on too: the decoders are asked for float then (EqSink), and the phone maker's FLAC decoder
            // gives 16-bit FLACs as loud static in float, whatever the output (the owner heard it on the speaker with the DAC
            // unplugged, 22 Nov 2026); Android's gives them right
            if (mime == androidx.media3.common.MimeTypes.AUDIO_FLAC && (Prefs.on(Prefs.PLAIN_FLAC) || Music.bitPerfect))
                all.sortedBy { if (it.name.startsWith("c2.android.") || it.name.startsWith("OMX.google.")) 0 else 1 }
            else all
        }
    }
}

/** The stock audio renderer, giving the decoder room for any FLAC frame ([DecoderRoom]). */
class RoomyAudioRenderer(context: android.content.Context, factory: androidx.media3.exoplayer.mediacodec.MediaCodecAdapter.Factory,
                         selector: androidx.media3.exoplayer.mediacodec.MediaCodecSelector, fallback: Boolean, handler: android.os.Handler?,
                         listener: androidx.media3.exoplayer.audio.AudioRendererEventListener?, sink: AudioSink) :
    androidx.media3.exoplayer.audio.MediaCodecAudioRenderer(context, factory, selector, fallback, handler, listener, sink) {
    override fun getCodecMaxInputSize(codecInfo: androidx.media3.exoplayer.mediacodec.MediaCodecInfo, format: androidx.media3.common.Format,
                                      streamFormats: Array<androidx.media3.common.Format>): Int {
        val stock = super.getCodecMaxInputSize(codecInfo, format, streamFormats)
        return if (format.sampleMimeType == androidx.media3.common.MimeTypes.AUDIO_FLAC) DecoderRoom.flac(format.channelCount, stock) else stock
    }
}
