package org.omarchy.music

import org.junit.Test
import org.junit.Assert.assertTrue

class ShareLinkTest {
    @Test fun whatIsSharedCarriesTheWebsiteToTapAndToRead() {
        assertTrue(ShareLink.URL.startsWith("https://") && ShareLink.URL.endsWith("/"))
        assertTrue(ShareLink.WORDS.endsWith(ShareLink.URL))          // a messaging app makes the last word a link
        assertTrue(ShareLink.BRAND.startsWith("Radon Player") && ShareLink.BRAND.endsWith(ShareLink.SHOWN))
        assertTrue(ShareLink.URL.contains(ShareLink.SHOWN))
    }
}
