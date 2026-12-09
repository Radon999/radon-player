package org.omarchy.music

/** Lyrics, Cards, and Clips (Utilities): what the app has saved to its folder (lyrics cards, song cards, collages,
 *  Wrapped pictures, clips), sorted into kinds by what the files are called. Pure. */
object SavedShareRules {
    /** What the tab shows: everything, or one kind. */
    val VIEWS = listOf("all" to "All", "lyrics" to "Lyrics", "card" to "Cards", "clip" to "Clips")

    /** A saved file's name without its ending and without the "(2)" a second copy is given. */
    fun title(file: String): String = file.substringBeforeLast('.', file).replace(Regex("\\s*\\(\\d+\\)$"), "").trim().ifEmpty { file }

    /** The kind of a saved file: a video is a clip, a picture called "… lyrics" a lyrics card, any other picture a card. */
    fun kind(file: String, video: Boolean): String = when {
        video -> "clip"
        title(file).endsWith(" lyrics", ignoreCase = true) || title(file).equals("lyrics", ignoreCase = true) -> "lyrics"
        else -> "card"
    }

    fun isVideo(file: String) = file.substringAfterLast('.', "").lowercase() in setOf("mp4", "webm", "mov", "mkv")
    fun isPicture(file: String) = file.substringAfterLast('.', "").lowercase() in setOf("png", "jpg", "jpeg", "webp")

    fun shows(view: String, file: String, video: Boolean) = view == "all" || view == kind(file, video)

    /** The heading over them: "12 SAVED", "3 CLIPS"… */
    fun heading(view: String, n: Int): String = "%,d ".format(n) + when (view) {
        "lyrics" -> if (n == 1) "LYRICS CARD" else "LYRICS CARDS"
        "card" -> if (n == 1) "CARD" else "CARDS"
        "clip" -> if (n == 1) "CLIP" else "CLIPS"
        else -> "SAVED"
    }

    /** What is said when a view has nothing. */
    fun none(view: String): String = when (view) {
        "lyrics" -> "No saved lyrics cards"
        "card" -> "No saved cards"
        "clip" -> "No saved clips"
        else -> "Nothing saved yet"
    }

    /** How many fit side by side in a space this many dp wide (three on a phone, more on a wide window). */
    fun columns(widthDp: Float): Int = (widthDp / 130f).toInt().coerceIn(3, 12)
}
