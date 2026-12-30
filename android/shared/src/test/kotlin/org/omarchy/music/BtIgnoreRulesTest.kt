package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BtIgnoreRulesTest {
    private val car = setOf("Chevy")

    @Test fun listsRoundTrip() {
        assertEquals(listOf("a", "b"), BtIgnoreRules.parse(" a\n\nb\na "))
        assertEquals("a\nb", BtIgnoreRules.join(listOf("a", " b", "a", "")))
    }

    @Test fun seenKeepsNewestUpToTheLimit() {
        assertEquals(listOf("a", "b"), BtIgnoreRules.remember(listOf("a"), listOf("b", "a", "b")))
        val full = BtIgnoreRules.remember((1..30).map { "$it" }, listOf("new"))
        assertEquals(30, full.size)
        assertEquals("new", full.last())
        assertEquals("2", full.first())
    }

    @Test fun keepsTheHeadphonesWhenTheCarComes() {
        assertEquals("XM6", BtIgnoreRules.keepOn(true, car, listOf("Chevy", "XM6"), "XM6", listOf("XM6", "Chevy")))
    }

    @Test fun leavesTheSoundAlone() {
        assertNull(BtIgnoreRules.keepOn(false, car, listOf("Chevy"), "XM6", listOf("XM6")))          // ignoring off
        assertNull(BtIgnoreRules.keepOn(true, car, listOf("XM6"), "XM6", listOf("XM6")))             // no ignored device
        assertNull(BtIgnoreRules.keepOn(true, car, listOf("Chevy"), "XM6", listOf("Chevy")))         // headphones gone
        assertNull(BtIgnoreRules.keepOn(true, car, listOf("Chevy"), null, listOf("Chevy")))          // nothing before
        assertNull(BtIgnoreRules.keepOn(true, car, listOf("Chevy"), "Chevy", listOf("Chevy")))       // before was ignored
        assertNull(BtIgnoreRules.keepOn(true, emptySet(), listOf("Chevy"), "XM6", listOf("XM6")))    // none picked
    }

    @Test fun previousStaysWhileIgnoring() {
        assertEquals("XM6", BtIgnoreRules.previousAfter(true, car, listOf("XM6"), "XM6", null))
        assertEquals("XM6", BtIgnoreRules.previousAfter(true, car, listOf("Chevy", "XM6"), "Chevy", "XM6"))
        assertNull(BtIgnoreRules.previousAfter(false, car, listOf("Chevy"), "Chevy", "XM6"))
        assertNull(BtIgnoreRules.previousAfter(true, car, emptyList(), null, "XM6"))
    }

    @Test fun newestWins() {
        val at = mapOf("Buds" to 100L, "Truck" to 200L)
        assertEquals("Truck", BtIgnoreRules.newest(listOf("Buds", "Truck"), at, emptySet()))
        // Ignored first: the truck is ignored, so nothing to choose between
        assertNull(BtIgnoreRules.newest(listOf("Buds", "Truck"), at, setOf("Truck")))
        // One device: nothing to decide
        assertNull(BtIgnoreRules.newest(listOf("Buds"), at, emptySet()))
        // Came together: no telling
        assertNull(BtIgnoreRules.newest(listOf("Buds", "Truck"), mapOf("Buds" to 5L, "Truck" to 5L), emptySet()))
        // Three, the newest ignored: the next newest
        assertEquals("Truck", BtIgnoreRules.newest(listOf("Buds", "Truck", "Speaker"), at + ("Speaker" to 300L), setOf("Speaker")))
    }

    @Test fun arrivalsKeepTheirTime() {
        val was = mapOf("Buds" to 100L, "Gone" to 50L)
        assertEquals(mapOf("Buds" to 100L, "Truck" to 900L), BtIgnoreRules.arrivals(was, listOf("Buds", "Truck"), 900L))
    }

    @Test fun stirOnlyAroundIgnoredDevices() {
        val buds = setOf("Buds")
        val both = setOf("Buds", "Chevy")
        assertEquals(true, BtIgnoreRules.stirs(buds, both, emptySet(), car))        // the car arrives
        assertEquals(true, BtIgnoreRules.stirs(both, buds, car, emptySet()))        // the car leaves
        assertEquals(true, BtIgnoreRules.stirs(both, car, car, car))                // the buds drop out while the car's there
        assertEquals(false, BtIgnoreRules.stirs(emptySet(), buds, emptySet(), emptySet()))   // nothing ignored involved
        assertEquals(false, BtIgnoreRules.stirs(both, both, car, car))              // nothing changed
    }

    @Test fun nearIsEitherSide() {
        assertEquals(true, BtIgnoreRules.near(10_000L, 15_000L))
        assertEquals(true, BtIgnoreRules.near(15_000L, 10_000L))
        assertEquals(false, BtIgnoreRules.near(10_000L, 10_000L + BtIgnoreRules.STIR_MS))
        assertEquals(false, BtIgnoreRules.near(0L, 100L))   // never happened
    }
}

class AutoIgnoredTest {
    private val isCar = { n: String -> n == "CHEVROLET1512" }

    @Test fun theIgnoredTruckStaysIgnoredWhileAndroidAutoLingersAfterItsBluetoothWent() {
        // the truck's Bluetooth gone, wireless Android Auto still on: still the ignored car (the music stays on the earbuds)
        assertEquals(true, BtIgnoreRules.autoIgnored(true, true, setOf("CHEVROLET1512"), listOf("WF-1000XM6"), isCar))
        assertEquals(true, BtIgnoreRules.autoIgnored(true, true, setOf("CHEVROLET1512"), listOf("CHEVROLET1512", "WF-1000XM6"), isCar))
        assertEquals(true, BtIgnoreRules.autoIgnored(true, true, setOf(BtIgnoreRules.AUTO), emptyList(), isCar))
    }

    @Test fun notIgnoredWhenItIsnt() {
        assertEquals(false, BtIgnoreRules.autoIgnored(false, true, setOf("CHEVROLET1512"), emptyList(), isCar))   // Android Auto off
        assertEquals(false, BtIgnoreRules.autoIgnored(true, false, setOf("CHEVROLET1512"), emptyList(), isCar))   // ignoring off
        assertEquals(false, BtIgnoreRules.autoIgnored(true, true, setOf("Kitchen speaker"), listOf("WF-1000XM6"), isCar))   // only a speaker ignored
    }

    @Test fun theCarsOwnPlayIsLeftAloneWhenThereIsNowhereButTheSpeaker() {
        val R = BtIgnoreRules
        org.junit.Assert.assertTrue("the ignored car connects, no headphones: its Play starts nothing",
            R.carsOwnPlay(ignoring = true, playing = false, stirredLately = true, somewhereToPlay = false))
        org.junit.Assert.assertFalse("headphones on: Play plays", R.carsOwnPlay(true, false, true, somewhereToPlay = true))
        org.junit.Assert.assertFalse("no device came or went: it's you (the lock screen)", R.carsOwnPlay(true, false, stirredLately = false, somewhereToPlay = false))
        org.junit.Assert.assertFalse("Ignore Bluetooth devices off: the car plays, as always", R.carsOwnPlay(false, false, true, false))
    }

    @Test fun anIgnoredDeviceIsNowhereToPlayOnByItself() {
        val R = BtIgnoreRules
        val car = { n: String -> n == "Chevy" }
        org.junit.Assert.assertFalse(R.mayPlayOn("Chevy", true, true, setOf("Chevy"), car))
        org.junit.Assert.assertFalse("Android Auto ignored: the car's Bluetooth too", R.mayPlayOn("Chevy", true, true, setOf(R.AUTO), car))
        org.junit.Assert.assertTrue("your earbuds", R.mayPlayOn("Buds", true, true, setOf("Chevy"), car))
        org.junit.Assert.assertTrue("wired headphones", R.mayPlayOn(null, false, true, setOf("Chevy"), car))
        org.junit.Assert.assertTrue("not ignoring: anything connected", R.mayPlayOn("Chevy", true, false, setOf("Chevy"), car))
    }

    @Test fun aCarThatArrivesWhileMusicPlaysGetsItsPauseAndPlay() {
        val R = BtIgnoreRules
        val car = { n: String -> n == "Chevy" }
        // the truck's Bluetooth connects
        org.junit.Assert.assertTrue(R.carPlays(false, false, false, emptySet(), listOf("Buds", "Chevy"), car))
        org.junit.Assert.assertTrue("it just came", R.carArrived(plays = true, played = false, auto = false, autoWas = false))
        org.junit.Assert.assertFalse("still here: once is enough", R.carArrived(true, true, false, false))
        org.junit.Assert.assertTrue("Android Auto starts on it a few seconds later: again", R.carArrived(true, true, auto = true, autoWas = false))
        // a car you ignore gets none: the music isn't going to it
        org.junit.Assert.assertFalse(R.carPlays(false, false, true, setOf("Chevy"), listOf("Buds", "Chevy"), car))
        org.junit.Assert.assertFalse(R.carPlays(auto = true, autoIgnored = true, ignoring = true, ignored = setOf(R.AUTO), bluetooth = emptyList(), isCar = car))
        org.junit.Assert.assertFalse("earbuds alone are no car", R.carPlays(false, false, false, emptySet(), listOf("Buds"), car))
        org.junit.Assert.assertTrue("Android Auto alone is the car", R.carPlays(true, false, false, emptySet(), emptyList(), car))
    }

    /** (9.2.5, the owner's) Voice typing made the headphones on the dashboard the one that plays: the car is asked for. */
    @Test fun theCarPushedAsideIsAskedFor() {
        val cars = setOf("Truck"); val none = emptySet<String>()
        org.junit.Assert.assertEquals("Truck", BtIgnoreRules.carToBring(cars, none, listOf("Buds"), listOf("Buds", "Truck")))
        org.junit.Assert.assertNull("it has the music already", BtIgnoreRules.carToBring(cars, none, listOf("Truck"), listOf("Buds", "Truck")))
        org.junit.Assert.assertNull("not connected", BtIgnoreRules.carToBring(cars, none, listOf("Buds"), listOf("Buds")))
        org.junit.Assert.assertNull("ignored", BtIgnoreRules.carToBring(cars, cars, listOf("Buds"), listOf("Buds", "Truck")))
        org.junit.Assert.assertNull("not said to be a car", BtIgnoreRules.carToBring(none, none, listOf("Buds"), listOf("Buds", "Truck")))
    }

    /** …and an app that left the phone set for a call doesn't send the music to the headphones. */
    @Test fun afterACallTheMusicGoesToTheCar() {
        fun side(outs: List<String?>, ignored: Set<String> = emptySet(), first: Boolean = false, auto: Boolean = false) =
            BtIgnoreRules.musicSide(outs, ignored, first, auto) { it == "Truck" }.let { if (it < 0) null else outs[it] }
        org.junit.Assert.assertEquals("Buds", side(listOf("Buds", "Truck")))
        org.junit.Assert.assertEquals("Truck", side(listOf("Buds", "Truck"), first = true))
        org.junit.Assert.assertEquals("Buds", side(listOf("Buds"), first = true))
        org.junit.Assert.assertNull("Android Auto has it", side(listOf("Buds"), auto = true))
        org.junit.Assert.assertEquals("Truck", side(listOf("Buds", "Truck"), auto = true))
        org.junit.Assert.assertEquals("Buds", side(listOf("Truck", "Buds"), ignored = setOf("Truck"), first = true))
    }
}
