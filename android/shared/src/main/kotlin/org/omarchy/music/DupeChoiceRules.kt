package org.omarchy.music

/** Before downloading songs you may have already (6.0.2): each one gets its own answer, so of three you can keep both
 *  copies of one, replace your copy of another and leave the third out. Pure. */
object DupeChoiceRules {
    const val KEEP = "keep"         // download it, your copy stays too
    const val REPLACE = "replace"   // download it, your old copy goes once it's down
    const val SKIP = "skip"         // not downloaded: your copy is the one you have
    val ALL = listOf(KEEP to "Keep both", REPLACE to "Replace mine", SKIP to "Leave out")

    /** A song's answer (one not answered, or answered with something unknown: [KEEP], which takes nothing away). */
    fun of(choices: Map<String, String>, id: String): String = choices[id]?.takeIf { c -> ALL.any { it.first == c } } ?: KEEP

    /** The ids to download, in the order asked for: every song that isn't a possible duplicate, and the duplicates
     *  not left out. */
    fun toDownload(asked: List<String>, dupes: Set<String>, choices: Map<String, String>): List<String> =
        asked.filter { it !in dupes || of(choices, it) != SKIP }

    /** The possible duplicates whose old copies go once the new one is down. */
    fun toReplace(dupes: Collection<String>, choices: Map<String, String>): List<String> = dupes.filter { of(choices, it) == REPLACE }

    /** What the button says it will do: "Download 5 (replace 1, leave out 2)". */
    fun said(asked: List<String>, dupes: Set<String>, choices: Map<String, String>): String {
        val n = toDownload(asked, dupes, choices).size
        val r = toReplace(dupes, choices).size; val s = dupes.count { of(choices, it) == SKIP }
        val more = listOfNotNull(if (r > 0) "replace $r" else null, if (s > 0) "leave out $s" else null)
        return (if (n == 0) "Download nothing" else "Download $n") + if (more.isEmpty()) "" else " (${more.joinToString(", ")})"
    }
}
