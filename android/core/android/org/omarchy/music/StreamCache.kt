package org.omarchy.music

import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource

/** (8.4.57, the owner's: "playback and crossfade share one download") What the phone's player streams is kept as it
 *  plays (up to [SIZE], the oldest going first, in the app's cache), and read from there when the same address is
 *  opened again: crossfade's second player opens a streamed song's ending from it, where the song used to be
 *  downloaded whole a second time; so does the song started again, or moved back in. Only what comes over the network
 *  is kept: your own files and the songs fetched whole are read as they are. */
object StreamCache {
    private const val SIZE = 384L * 1024 * 1024
    private var cache: SimpleCache? = null

    private fun cache(ctx: Ctx): SimpleCache? = synchronized(this) {
        cache ?: runCatching {
            SimpleCache(java.io.File(ctx.cacheDir, "streamed"), LeastRecentlyUsedCacheEvictor(SIZE),
                androidx.media3.database.StandaloneDatabaseProvider(ctx.applicationContext))
        }.onFailure { logWarn("The store of what's streamed couldn't be opened: $it") }.getOrNull()?.also { cache = it }
    }

    /** One source that keeps what comes over the network and reads everything else as it is. */
    private class Split(private val net: DataSource, private val plain: DataSource) : DataSource {
        private var now: DataSource? = null
        override fun addTransferListener(l: TransferListener) { net.addTransferListener(l); plain.addTransferListener(l) }
        override fun open(spec: DataSpec): Long {
            val s = spec.uri.scheme?.lowercase()
            val d = if (s == "http" || s == "https") net else plain
            now = d
            return d.open(spec)
        }
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = (now ?: error("not open")).read(buffer, offset, length)
        override fun getUri() = now?.uri
        override fun getResponseHeaders(): Map<String, List<String>> = now?.responseHeaders ?: emptyMap()
        override fun close() { val d = now; now = null; d?.close() }
    }

    /** What the players are built with (the usual one when the store can't be opened). */
    fun sources(ctx: Ctx): MediaSource.Factory {
        val plain = DefaultDataSource.Factory(ctx)
        val c = cache(ctx) ?: return DefaultMediaSourceFactory(plain)
        val net = CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(plain)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return DefaultMediaSourceFactory(DataSource.Factory { Split(net.createDataSource(), plain.createDataSource()) })
    }
    /** (blocking) An address read whole: from what the player kept of it, the network for what it hasn't got. */
    fun read(ctx: Ctx, url: String): ByteArray {
        val c = cache(ctx) ?: return httpBytes(url)
        val ds = CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(DefaultDataSource.Factory(ctx))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR).createDataSource()
        try {
            ds.open(DataSpec(android.net.Uri.parse(url)))
            return androidx.media3.datasource.DataSourceUtil.readToEnd(ds)
        } finally { runCatching { ds.close() } }
    }

    /** Whether the store is there (then a streamed song's ending can be opened from it). */
    fun on(ctx: Ctx): Boolean = cache(ctx) != null
}
