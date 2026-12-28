package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.DiscordCoverRules as R

/** (9.1.6, the owner's) Putting a cover online for Discord: what is taken as an address and as a picture. */
class DiscordCoverRulesTest {
    @Test fun theSitesAnswerIsRead() {
        assertEquals("https://litter.catbox.moe/abc123.jpg", R.uploaded("https://litter.catbox.moe/abc123.jpg\n"))
        assertEquals(null, R.uploaded("Invalid uploader")); assertEquals(null, R.uploaded("<html>busy</html>")); assertEquals(null, R.uploaded(""))
        assertEquals("another site's address isn't taken", null, R.uploaded("https://catbox.moe.example.com/a.jpg"))
        assertEquals("not a safe one", null, R.uploaded("http://litter.catbox.moe/a.jpg"))
        assertEquals("only the address", null, R.uploaded("https://litter.catbox.moe/a.jpg was saved"))
    }

    @Test fun aNoFromTheSiteIsSaidUnderTheSwitch() {
        assertTrue("refuses some internet connections" in R.line(true, R.why(true)))
        assertTrue("can't be reached" in R.line(true, R.why(false)))
        assertTrue("off, nothing is wrong", R.line(false, R.why(true)).startsWith("Off."))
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

    @Test fun theUploadedAddressIsRenewedBeforeItIsDeleted() = assertTrue(R.KEEP_MS < R.TIME.removeSuffix("h").toLong() * 60 * 60_000L)
}
