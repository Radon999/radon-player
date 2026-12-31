package org.omarchy.music.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Size
import androidx.compose.ui.graphics.asImageBitmap
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options
import coil.size.Dimension
import java.lang.ref.WeakReference
import org.omarchy.music.CoverStamp
import org.omarchy.music.FolderCover
import org.omarchy.music.embeddedPicture

/** Coil's loader for a song's own cover (FileArt): the picture inside the file, or Android's thumbnail of it. */
class FileArtFetcher(private val art: FileArt, private val options: Options) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val ctx = options.context
        val px = (options.size.width as? Dimension.Pixels)?.px ?: 0
        CoverStamp.reading(art.uri)
        val key = "${art.uri}|${CoverStamp.of(art.uri)}|${art.fallback}"
        // A bigger one of it is still about (Now playing's, read ahead): this one is made from that, not out of the file again
        big[key]?.get()?.takeIf { px in 1..it.width }?.let { return result(ctx, smaller(it, px)) }
        val bmp = read(ctx, px)?.let { smaller(it, px) } ?: return null
        if (px >= KEEP_FROM) { if (big.size > 60) big.entries.removeAll { it.value.get() == null }; big[key] = WeakReference(bmp) }
        return result(ctx, bmp)
    }

    private fun result(ctx: Context, bmp: Bitmap) = DrawableResult(android.graphics.drawable.BitmapDrawable(ctx.resources, bmp), false, DataSource.DISK)

    private fun read(ctx: Context, px: Int): Bitmap? =
        embedded(ctx, art.uri, px) ?: runCatching {
            ctx.contentResolver.loadThumbnail(Uri.parse(art.uri), Size(512, 512), null)
        }.getOrNull()
            // No picture inside the file: the cover beside it in its folder (cover.jpg…), as the PC shows
            ?: runCatching { FolderCover.bytes(art.uri)?.let { decode(it, px) } }.getOrNull()
            ?: art.fallback.takeIf { it.isNotEmpty() }?.let { f ->   // a cover picked before 3.0.0
            runCatching {
                val b = if (f.startsWith("http")) java.net.URL(f).openStream().use { it.readBytes() }
                    else java.io.File(if (f.startsWith("file:")) Uri.parse(f).path ?: f else f).readBytes()
                decode(b, px)
            }.getOrNull()
        }

    /** (9.2.2) A cover read once is kept in the app's memory, by its file, the file's edition ([CoverStamp]) and
     *  the size it was read at: without a name to keep it under, it was taken out of the file again each time it was drawn. */
    class Key : coil.key.Keyer<FileArt> {
        override fun key(data: FileArt, options: Options): String =
            "own|${data.uri}|${CoverStamp.of(data.uri)}|${data.fallback}|${(options.size.width as? Dimension.Pixels)?.px ?: 0}"
    }

    class Factory : Fetcher.Factory<FileArt> {
        override fun create(data: FileArt, options: Options, imageLoader: ImageLoader) = FileArtFetcher(data, options)
    }

    companion object {
        private const val KEEP_FROM = 300
        private val big = java.util.concurrent.ConcurrentHashMap<String, WeakReference<Bitmap>>()

        /** The picture at about px across when it is much bigger: a file's 2,400-pixel cover was handed to the screen whole, 23 MB of
         *  it, and the screen stood still while it was taken in. Halved step by step, so it stays smooth. */
        fun smaller(b: Bitmap, px: Int): Bitmap = runCatching {
            var from = b; var side = maxOf(b.width, b.height)
            if (px <= 0 || side <= px * 1.2) return b
            while (side > px * 1.2) {
                val to = if (side >= px * 2) side / 2 else px
                val k = to.toFloat() / side
                val next = Bitmap.createScaledBitmap(from, (from.width * k).toInt().coerceAtLeast(1), (from.height * k).toInt().coerceAtLeast(1), true)
                if (from !== b && next !== from) from.recycle()
                from = next; side = maxOf(next.width, next.height)
                if (to == px) break
            }
            from
        }.getOrDefault(b)

        fun embedded(ctx: Context, uri: String, px: Int = 0): Bitmap? = runCatching {
            embeddedPicture(ctx, uri)?.let { decode(it, px) }
        }.getOrNull()

        /** A picture decoded at about px across (0: full size): a big cover (a re-saved 3000-pixel one) is read halved
         *  as often as it can be, so it doesn't run out of memory or get too big to draw. */
        fun decode(b: ByteArray, px: Int): Bitmap? {
            if (b.isEmpty()) return null
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(b, 0, b.size, o)
            var sample = 1
            val side = maxOf(o.outWidth, o.outHeight)
            val want = if (px > 0) px else 2048   // full size still capped: past this a cover only costs memory
            while (side / (sample * 2) >= want) sample *= 2
            return BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }
}

/** The cover's colour from an Android bitmap (the home-screen widget's). */
fun Tint.artColor(bmp: Bitmap): Int =
    artColor(bmp.copy(Bitmap.Config.ARGB_8888, false).asImageBitmap())
