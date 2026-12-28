package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.DiscordCoverRules as R

/** What is taken as a cover's address and as a picture. */
class DiscordCoverRulesTest {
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
}
