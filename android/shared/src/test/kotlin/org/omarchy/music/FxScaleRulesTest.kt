package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Test

class FxScaleRulesTest {
    private val R = FxScaleRules
    @Test fun aPhoneIsAsItAlwaysWas() {
        assertEquals(1f, R.scale(412f, 915f), 0.001f)
        assertEquals(1f, R.scale(360f, 780f), 0.001f)
        assertEquals(1f, R.scale(200f, 120f), 0.001f)   // a small preview: never smaller
    }
    @Test fun aBigWindowGetsBiggerThings() {
        assertEquals(1040f / 420f, R.scale(1920f, 1040f), 0.001f)   // a full HD PC window: about two and a half times
        assertEquals(3f, R.scale(3840f, 2100f), 0.001f)             // never more than three times
        assertEquals(R.scale(1920f, 1040f), R.scale(1040f, 1920f), 0.001f)
    }
    @Test fun nothingToDrawIn() { assertEquals(1f, R.scale(0f, 0f), 0f); assertEquals(1f, R.scale(Float.NaN, 5f), 0f) }
}
