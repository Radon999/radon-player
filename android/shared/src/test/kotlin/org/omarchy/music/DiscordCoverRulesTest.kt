package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.DiscordCoverRules as R

/** (9.1.6, the owner's) Putting a cover online for Discord: what is taken as an address and as a picture. */
class DiscordCoverRulesTest {
    @Test fun theSitesAnswerIsRead() {
        assertEquals("https://d.uguu.se/abcdefgh.jpg", R.uploaded("""{"success":true,"files":[{"hash":"x","name":"cover.jpg","url":"https:\/\/d.uguu.se\/abcdefgh.jpg","size":123}]}"""))
        assertEquals(null, R.uploaded("""{"success":false,"errorcode":415,"description":"Filetype not allowed"}"""))
        assertEquals(null, R.uploaded("""{"success":true,"files":[]}"""))
        assertEquals(null, R.uploaded("<html>busy</html>")); assertEquals(null, R.uploaded(""))
        assertEquals("another site's address isn't taken", null, R.uploaded("""{"success":true,"files":[{"url":"https://uguu.se.example.com/a.jpg"}]}"""))
        assertEquals("not a safe one", null, R.uploaded("""{"success":true,"files":[{"url":"http://uguu.se/a.jpg"}]}"""))
    }

    @Test fun onlyAPictureCounts() {
        val jpg = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())
        assertTrue(R.isPicture(200, "image/jpeg", ByteArray(0)))
        assertTrue("some sites don't say what it is", R.isPicture(200, "application/octet-stream", jpg))
        assertFalse(R.isPicture(404, "image/jpeg", jpg)); assertFalse(R.isPicture(200, "text/html", "<html>".toByteArray()))
        assertFalse("Discord doesn't show these", R.isPicture(200, "image/svg+xml", ByteArray(0)))
    }

    @Test fun tooLongAnAddressIsLeftOut() {
        assertEquals(null, R.usable("https://a.b/" + "x".repeat(260))); assertEquals(null, R.usable("http://a.b/c.jpg")); assertEquals(null, R.usable(null))
    }

    /** Sending something online is chosen on each device: no sync and no other device's backup turns it on. */
    @Test fun eachDeviceTurnsItOnItself() {
        assertFalse(SyncRules.prefSyncs(R.PREF))
        val b = """{"${R.PREF}":true}"""
        assertTrue(R.PREF !in BackupMerge.switchesToRestore(b, crossDevice = true))
        assertEquals("its own backup brings it back", true, BackupMerge.switchesToRestore(b, crossDevice = false)[R.PREF])
    }

    @Test fun theUploadedAddressIsRenewedBeforeItIsDeleted() = assertTrue(R.KEEP_MS < 3 * 60 * 60_000L)
}
