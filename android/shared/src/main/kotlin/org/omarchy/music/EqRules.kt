package org.omarchy.music

/** What keeps an equalizer's filter a filter. Its numbers come from its frequency and width; a frequency at or over
 *  half the music's sample rate (a 22 kHz band on 44.1 kHz music), or no width at all, gives numbers that grow
 *  without end as the music plays, until there is no sound left. */
object EqRules {
    /** The frequency a filter is built at: its own, kept between 10 Hz and 45% of the sample rate. */
    /** Whether a Bluetooth device's name is a car's: a car word or make as a word of its own ("Ford SYNC", "My Car",
     *  "Audi MMI"), never inside another word ("Audio-Technica", "Nokia", "Oscar's Buds"). */
    fun carName(name: String): Boolean = CAR.containsMatchIn(name)

    /** "Is this a car?" is off for every Bluetooth device until you turn it on (5.3.27: it was guessed from the name,
     *  and learnt beside Android Auto, which made the owner's earbuds a car). For those who had the app before: the
     *  devices [seen] whose name made them a car until now, and that you hadn't said weren't, are kept as cars you
     *  marked, so nothing changes for them. Added to [markedCar]. */
    fun carsKept(seen: Collection<String>, markedCar: Collection<String>, markedNot: Collection<String>): List<String> =
        (markedCar + seen.filter { it !in markedNot && carName(it) }).distinct()

    /** Whether a Bluetooth output is likely a car, for what does no harm on headphones (a pause and play as it
     *  connects, keeping the music from Android Auto when you ignore it): what you said of it first (marked a car, or not a car), else its name. */
    fun isCar(name: String, markedCar: Collection<String>, markedNot: Collection<String>): Boolean =
        name !in markedNot && (name in markedCar || carName(name))
    private val CAR = Regex("(?i)(?<![\\p{L}])(car|carkit|car ?play|auto|android ?auto|sync|uconnect|vw|toyota|ford|honda|bmw|audi|mazda|kia|hyundai|chevy|chevrolet|colorado|silverado|gmc|mylink|nissan|tesla|subaru|jeep|dodge|mercedes|lexus)(?![\\p{L}])")

    /** A sample rate said in kHz: "44.1", "96" (it was printed as 44.1000). */
    fun khz(rate: Int): String = if (rate % 1000 == 0) "${rate / 1000}" else "%.1f".format(java.util.Locale.ROOT, rate / 1000.0)

    fun safeHz(hz: Double, rate: Double): Double {
        val top = (rate * 0.45).coerceAtLeast(20.0)
        return if (hz.isNaN()) 1000.0.coerceAtMost(top) else hz.coerceIn(10.0, top)
    }

    /** Its width (Q): its own, kept between 0.05 and 50. */
    fun safeQ(q: Double): Double = if (q.isNaN()) 0.71 else q.coerceIn(0.05, 50.0)
}
