package org.omarchy.music

import kotlinx.serialization.Serializable

/** An artist's picture as it goes to the other device in a sync: its web address, or (one from a file) the mark its
 *  picture is sent under; whether you picked it yourself, and when (0: before that was noted). */
@Serializable
data class ArtistPic(val url: String = "", val from: String = "", val pic: String = "", val mine: Boolean = false, val at: Double = 0.0) {
    val none: Boolean get() = url.isEmpty() && pic.isEmpty()
}

/** (9.1.3, the owner's) The Artists tab the same on both devices, with Tags match: whose picture an artist gets, and
 *  which names aren't artists of their own. Pure. */
object ArtistsMatchRules {
    /** Whether the other device's picture of an artist replaces this one's. One you picked goes before one the app
     *  found, on whichever device you picked it; of two you picked the newer; else the main device's. */
    fun take(theirs: ArtistPic, mine: ArtistPic?, theyAreMain: Boolean): Boolean = when {
        theirs.none -> false
        mine == null || mine.none -> theirs.mine || theyAreMain
        theirs.mine != mine.mine -> theirs.mine
        samePicture(theirs, mine) -> false
        theirs.mine && theirs.at != mine.at -> theirs.at > mine.at
        else -> theyAreMain
    }

    fun samePicture(a: ArtistPic, b: ArtistPic) = a.url == b.url && a.pic == b.pic

    /** Whether a name is only a credit of several ("Wiz Khalifa, Ty Dolla ${'$'}ign") whose first artist is listed already
     *  (listed: [norm]): their songs are on that artist's page, so it is no artist of its own. A name that stays whole
     *  ("Tyler, The Creator") is one. */
    fun listedAlready(name: String, listed: Set<String>): Boolean {
        if (name.none { it == ',' || it == ';' } || WholeArtists.has(name)) return false
        val each = name.split(';').flatMap { creditPieces(it) }
        return each.size > 1 && norm(each[0]) != norm(name) && norm(each[0]) in listed
    }

    /** The names that stay on a device that isn't the main one: the ones the main device lists too, and the ones with a
     *  song here that it doesn't have (own). The rest are its artists under another name. */
    fun asOnMain(names: List<String>, main: Set<String>, own: Set<String>): List<String> =
        if (main.isEmpty()) names else names.filter { val k = norm(it); k in main || k in own }
}
