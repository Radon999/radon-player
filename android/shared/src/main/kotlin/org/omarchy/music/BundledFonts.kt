package org.omarchy.music

/** The fonts the app brings for themes you make (Personalization › Make your own › New theme › Type), beside the
 *  device's own four. Each is a file in the app (fonts/<key>-regular.ttf, and -bold.ttf where it has one), under the
 *  SIL Open Font License (fonts/LICENSES.txt). A font without a bold has its bold drawn from the regular. */
object BundledFonts {
    class Font(val key: String, val name: String, val bold: Boolean = true)

    val ALL = listOf(
        Font("poppins", "Poppins"), Font("lato", "Lato"), Font("montserrat", "Montserrat"), Font("firasans", "Fira Sans"),
        Font("quicksand", "Quicksand"), Font("comfortaa", "Comfortaa"), Font("oswald", "Oswald"), Font("bebasneue", "Bebas Neue", bold = false),
        Font("playfairdisplay", "Playfair Display"), Font("merriweather", "Merriweather"), Font("crimsontext", "Crimson Text"), Font("cinzel", "Cinzel"),
        Font("spacemono", "Space Mono"), Font("orbitron", "Orbitron"), Font("pacifico", "Pacifico", bold = false), Font("caveat", "Caveat"))

    fun of(key: String): Font? = ALL.firstOrNull { it.key == key }

    /** The files of a font, with whether each is the bold one. */
    fun files(f: Font): List<Pair<String, Boolean>> = listOf("fonts/${f.key}-regular.ttf" to false) + if (f.bold) listOf("fonts/${f.key}-bold.ttf" to true) else emptyList()
}
