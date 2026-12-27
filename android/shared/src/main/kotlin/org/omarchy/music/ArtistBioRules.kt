package org.omarchy.music

import java.text.Normalizer

/** Whose bio an artist's page shows (9.0.5). A name only close to the artist's isn't the artist: Forrest was given the
 *  bio of FØRREST, a band from Kyiv, because the two names are nearly the same letters. The bio found by itself has to be
 *  of someone with this very name; any other one is yours to pick (an artist's page: "Wrong bio? Pick another…"). */
object ArtistBioRules {
    /** Whether theirs is the same name: capitals, accents (é, ö), dots and spaces, "&" and "and", a "The" in front and a
     *  note in brackets ("Hoax (UK)") don't matter; another letter does, Ø for O too. */
    fun same(name: String, theirs: String): Boolean = letters(name).let { it.isNotEmpty() && it == letters(theirs) }

    private fun letters(s: String): String {
        val t = BRACKETS.replace(s, "").ifBlank { s }.lowercase().replace("&", " and ").replace("+", " and ")
        val plain = Normalizer.normalize(t, Normalizer.Form.NFKD).filter { it.isLetterOrDigit() || it.isWhitespace() }.trim()
        return plain.removePrefix("the ").filterNot { it.isWhitespace() }.ifEmpty { s.trim().lowercase() }
    }
    private val BRACKETS = Regex("\\s*\\([^)]*\\)\\s*$")

    /** Where the bio you picked is kept (Prefs: it syncs and is in backups), by the name as it is compared. */
    fun key(name: String): String = "artist_bio:" + norm(name)

    const val NONE = "none"   // no bio at all
    fun genius(id: String) = "genius:$id"
    fun wikipedia(title: String) = "wiki:$title"
    /** A pick read back: where it's from ("genius", "wiki") and its id or title there; null for none or anything else. */
    fun read(pick: String): Pair<String, String>? = (pick.substringBefore(':', "") to pick.substringAfter(':', ""))
        .takeIf { it.first in setOf("genius", "wiki") && it.second.isNotBlank() }

    const val V = 1   // 1: only of someone with the very name
    /** Whether a kept bio is to be read again: found by the looser rule before 9.0.5, or for another pick than now's. */
    fun again(v: Int, forPick: String, pick: String): Boolean = v < V || forPick != pick
}
