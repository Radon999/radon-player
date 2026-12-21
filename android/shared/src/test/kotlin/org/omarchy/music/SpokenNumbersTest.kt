package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenNumbersTest {
    @Test fun wordsBecomeDigits() {
        assertEquals("5", SpokenNumbers.digits("five"))
        assertEquals("21 pilots", SpokenNumbers.digits("twenty one pilots"))
        assertEquals("Maroon 5", SpokenNumbers.digits("Maroon five"))
        assertEquals("100 gecs", SpokenNumbers.digits("one hundred gecs"))
        assertEquals("someone like you", SpokenNumbers.digits("someone like you"))   // only whole words
        assertEquals("a song", SpokenNumbers.digits("a song"))
    }

    @Test fun digitsBecomeWords() {
        assertEquals("five", SpokenNumbers.words("5"))
        assertEquals("twenty one", SpokenNumbers.words("21"))
        assertEquals("the 1975", SpokenNumbers.words("the 1975"))   // a year stays
    }

    @Test fun namesMatchEitherWay() {
        assertTrue(SpokenNumbers.same("5", "Five"))
        assertTrue(SpokenNumbers.same("Twenty One Pilots", "twenty-one pilots"))
        assertTrue(SpokenNumbers.same("21 Pilots", "Twenty One Pilots"))
        assertTrue(SpokenNumbers.same("maroon five", "Maroon 5"))
        assertEquals(listOf("5", "five"), SpokenNumbers.variants("5"))
    }
}
