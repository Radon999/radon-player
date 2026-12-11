package org.omarchy.music

/** The fonts the app brings for themes you make (Personalization › Make your own › New theme › Type), beside the
 *  device's own font. Each is a file in the app (fonts/<key>-regular.ttf, and -bold.ttf where it has one), under the
 *  SIL Open Font License (fonts/LICENSES.txt). A font without a bold has its bold drawn from the regular. */
object BundledFonts {
    class Font(val key: String, val name: String, val bold: Boolean = true, val file: String = key)

    // The first three stand where the device's own serif, monospace and handwritten fonts did (their keys are kept, so
    // themes made before still name them): on some phones those three all came out as the phone's one font, so a
    // change between them showed nothing. Handwritten was Dancing Script on Android already; now it is on the PC too.
    val ALL = listOf(
        Font("serif", "Lora", file = "lora"), Font("mono", "JetBrains Mono", file = "jetbrainsmono"), Font("cursive", "Dancing Script", file = "dancingscript"),
        Font("poppins", "Poppins"), Font("lato", "Lato"), Font("montserrat", "Montserrat"), Font("firasans", "Fira Sans"),
        Font("quicksand", "Quicksand"), Font("comfortaa", "Comfortaa"), Font("oswald", "Oswald"), Font("bebasneue", "Bebas Neue", bold = false),
        Font("playfairdisplay", "Playfair Display"), Font("merriweather", "Merriweather"), Font("crimsontext", "Crimson Text"), Font("cinzel", "Cinzel"),
        Font("spacemono", "Space Mono"), Font("orbitron", "Orbitron"), Font("pacifico", "Pacifico", bold = false), Font("caveat", "Caveat"))

    fun of(key: String): Font? = ALL.firstOrNull { it.key == key }

    /** The files of a font, with whether each is the bold one. */
    fun files(f: Font): List<Pair<String, Boolean>> = listOf("fonts/${f.file}-regular.ttf" to false) + if (f.bold) listOf("fonts/${f.file}-bold.ttf" to true) else emptyList()
}
