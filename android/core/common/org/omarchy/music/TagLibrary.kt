package org.omarchy.music

import java.io.File
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey

/** What [ExtraTags] does to a file on the phone and the PC alike, through the tag library. */
object TagLibrary {
    /** Lyrics (null: leave them) and named tags ("" takes one off) into f itself; false: a kind of file they aren't put in. */
    fun into(f: File, lyrics: String?, named: Map<String, String>): Boolean {
        if (MoreTags.has(f)) return MoreTags.write(f, named + (if (lyrics != null) mapOf("lyrics" to lyrics) else emptyMap()))   // Opus, AAC
        val af = AudioFileIO.read(f)
        val tag = af.tagOrCreateAndSetDefault
        if (lyrics != null) { if (lyrics.isEmpty()) tag.deleteField(FieldKey.LYRICS) else tag.setField(FieldKey.LYRICS, lyrics) }
        for ((k, v) in named) when (tag) {
            is org.jaudiotagger.tag.mp4.Mp4Tag -> {
                val id = "----:com.apple.iTunes:$k"
                tag.deleteField(id)
                if (v.isNotEmpty()) tag.setField(org.jaudiotagger.tag.mp4.field.Mp4TagReverseDnsField(id, "com.apple.iTunes", k, v))
            }
            is org.jaudiotagger.tag.vorbiscomment.VorbisCommentTag -> {
                tag.deleteField(k)
                if (v.isNotEmpty()) tag.setField(org.jaudiotagger.tag.vorbiscomment.VorbisCommentTagField(k, v))
            }
            else -> return false   // a kind of file we don't put named tags in
        }
        af.commit()
        return true
    }

    /** Whether the file has lyrics in it already (a kind of file only the tag library reads: WMA, DSF…). */
    fun hasLyrics(f: File): Boolean = runCatching {
        !(MoreTags.read(f)?.get("lyrics") ?: AudioFileIO.read(f).tag?.getFirst(FieldKey.LYRICS)).isNullOrBlank() }.getOrDefault(false)
}
