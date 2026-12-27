package org.omarchy.music

import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** (9.1.3, the owner's: the phone ran out of memory in a sync) one file at a time comes to just what all at once did. */
class SyncMergeTextsTest {
    private fun trees(m: Map<String, String>): Map<String, JsonElement> =
        m.mapNotNull { (n, t) -> runCatching { n to JSON.parseToJsonElement(t) }.getOrNull() }.toMap()

    private fun side(r: Random): Map<String, String> {
        fun track(i: Int) = """{"id":"t$i","title":"Song $i","artist":"Artist ${i % 5}","album":"Album ${i % 3}","duration":${100 + i}}"""
        fun some(n: Int) = (0 until n).filter { r.nextInt(4) > 0 }
        fun obj(n: Int, v: (Int) -> String) = some(n).joinToString(",", "{", "}") { "\"song $it|artist ${it % 5}\":" + v(it) }
        val list = some(6).joinToString(",", "[", "]") { p -> """{"id":"p$p","name":"List $p${if (r.nextInt(5) == 0) " new" else ""}","updated":${r.nextInt(9)},"synced":true,""" +
            (if (p == 5) "\"smart\":{\"kind\":\"top\"}," else "") + """"tracks":[${some(12).joinToString(",") { track(it) }}]}""" }
        return mapOf("playlists.json" to list,
            "playlist-folders.json" to some(3).joinToString(",", "[", "]") { """{"id":"f$it","name":"Folder $it","playlists":[]}""" },
            "favorites.json" to obj(12) { """{"added":${r.nextInt(3)},"track":${track(it)}}""" },
            "plays.json" to obj(20) { val at = List(r.nextInt(5)) { r.nextInt(50) }.distinct().sorted(); """{"plays":${at.size + r.nextInt(3)},"at":$at,"last":${at.lastOrNull() ?: 0},"track":${track(it)}}""" },
            "skips.json" to obj(10) { """{"skips":1,"skips_at":[${r.nextInt(9)}],"full":2,"full_at":[1,${2 + r.nextInt(9)}],"last_skip":3,"track":${track(it)}}""" },
            "song-volume.json" to obj(8) { "${r.nextInt(6)}" },
            "song-volume-outputs.json" to """{"bt:a":${obj(4) { "${r.nextInt(3)}" }}}""",
            "song-eq.json" to """{"bt:a":${obj(3) { "\"eq${r.nextInt(3)}\"" }}}""",
            SyncRules.STATE to """{"pins":[{"kind":"artist","id":"A${r.nextInt(3)}"}],"look":"l${r.nextInt(3)}","eq":{"myPresets":{"P${r.nextInt(3)}":1}}}""",
            SyncRules.SWITCHES to """{"followed_artists":"A\\nB${r.nextInt(4)}","crossfade":"${r.nextInt(3)}"}""")
    }

    private fun check(sent: Map<String, String>, now: Map<String, String>, theirs: Map<String, String>, preferLocal: Boolean) {
        val here = trees(now)
        val whole = SyncMerge.mergeAll(trees(sent), here, trees(theirs), preferLocal)
        val one = SyncMerge.mergeTexts(sent, now, theirs, preferLocal)
        assertEquals(whole.toMap(), trees(one.files))
        assertEquals(whole.filter { (n, v) -> here[n] != v }.keys, one.changed)
        assertEquals(SyncMerge.summary(whole, here).text(), one.summary.text())
        assertEquals(SyncMerge.summary(whole, here).changed, one.summary.changed)
        assertEquals(SyncChangesRules.lines(here, whole), one.lines)
    }

    @Test fun theSameAsAllAtOnce() {
        for (seed in 0 until 60) {
            val r = Random(seed); val sent = side(r); val other = side(r)
            check(sent, sent, other, seed % 2 == 0)                    // nothing changed here meanwhile
            check(sent, side(r), other, seed % 2 == 0)                 // everything did
            check(sent, sent + ("plays.json" to side(r).getValue("plays.json")), other, false)   // a play counted meanwhile
            check(sent, sent, sent, false)
        }
    }

    @Test fun aFileThatCantBeReadIsLeftOutAndTheRestGoOn() {
        val s = mapOf("song-volume.json" to """{"a":1}""", "favorites.json" to "{ broken", "taste.json" to """{"x":1}""")
        val o = SyncMerge.mergeTexts(s, s, mapOf("song-volume.json" to """{"a":2}""", "favorites.json" to "{}"), false)
        assertEquals(setOf("song-volume.json"), o.files.keys)
        assertTrue("song-volume.json" in o.changed); assertFalse("taste.json" in o.changed)
        assertEquals("""{"a":2}""", o.files["song-volume.json"])
        check(s, s, mapOf("song-volume.json" to """{"a":2}"""), false)
    }

    @Test fun whatChangedIsSaidInTheSameOrder() = assertEquals("playlists.json", SyncChangesRules.ORDER.first())
}
