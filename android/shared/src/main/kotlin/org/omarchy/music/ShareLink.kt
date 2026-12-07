package org.omarchy.music

/** The app's website, as it goes out with what you share (a lyrics card, a picture card, a song clip, a collage,
 *  a Wrapped page): written on the card by the app's name, and sent along as words, which is the part that can be
 *  tapped (a picture's or a video's own writing never can be). */
object ShareLink {
    const val URL = "https://radon999.github.io/radon-player/"
    /** As written on a card: short enough to type, without the https. */
    const val SHOWN = "radon999.github.io/radon-player"
    /** The foot of a card: the app's name and where to get it. */
    const val BRAND = "Radon Player · $SHOWN"
    /** The words that go with a shared picture or clip, where the app it goes to takes words. */
    const val WORDS = "Made with Radon Player: $URL"
}
