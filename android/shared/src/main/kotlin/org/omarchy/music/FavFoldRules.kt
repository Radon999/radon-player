package org.omarchy.music

/** Drop-downs of your own in Favorite settings (5.3.40): you name one and pick which of your starred settings go in it;
 *  the ones in none stay loose at the top. A setting is in one drop-down at most. Kept as a setting, a drop-down a line
 *  ("name<TAB>setting<TAB>setting…"), in the order you made them, so backups and Sync carry them. Pure. */
object FavFoldRules {
    const val PREF = "fav_setting_folds"
    const val MAX_NAME = 40

    data class Fold(val name: String, val items: List<String>)

    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    fun parse(text: String): List<Fold> {
        val seen = HashSet<String>(); val taken = HashSet<String>()
        return text.lines().mapNotNull { l ->
            val f = l.split('\t').map { it.trim() }
            val name = f[0]
            if (name.isEmpty() || !seen.add(name.lowercase())) null
            else Fold(name, f.drop(1).filter { it.isNotEmpty() && taken.add(it) })
        }
    }
    fun write(folds: List<Fold>): String = folds.joinToString("\n") { (listOf(clean(it.name)) + it.items.map(::clean)).joinToString("\t") }

    /** The name as it is kept (tidied, not too long); null: empty, or one of yours has it already (whatever its capitals). */
    fun nameFor(folds: List<Fold>, name: String, renaming: String? = null): String? {
        val n = clean(name).take(MAX_NAME).trim()
        return if (n.isEmpty() || folds.any { it.name != renaming && it.name.equals(n, ignoreCase = true) }) null else n
    }
    fun added(folds: List<Fold>, name: String): List<Fold> = nameFor(folds, name)?.let { folds + Fold(it, emptyList()) } ?: folds
    fun renamed(folds: List<Fold>, old: String, new: String): List<Fold> {
        val n = nameFor(folds, new, old) ?: return folds
        return folds.map { if (it.name == old) it.copy(name = n) else it }
    }
    fun removed(folds: List<Fold>, name: String): List<Fold> = folds.filter { it.name != name }
    /** A drop-down moved one place up (-1) or down (+1). */
    fun moved(folds: List<Fold>, name: String, by: Int): List<Fold> {
        val i = folds.indexOfFirst { it.name == name }; val j = i + by
        if (i < 0 || j !in folds.indices) return folds
        return folds.toMutableList().also { val f = it.removeAt(i); it.add(j, f) }
    }
    /** A setting ticked or unticked for a drop-down: put in it (and taken out of any other), or taken out. */
    fun toggled(folds: List<Fold>, name: String, setting: String): List<Fold> {
        val s = clean(setting); if (s.isEmpty()) return folds
        val was = folds.firstOrNull { it.name == name }?.items?.contains(s) ?: return folds
        return folds.map { f -> when { f.name == name && !was -> f.copy(items = f.items + s); else -> f.copy(items = f.items - s) } }
    }
    /** A setting unstarred: in no drop-down any more. */
    fun without(folds: List<Fold>, setting: String): List<Fold> = folds.map { it.copy(items = it.items - setting) }
    /** The drop-down a setting is in (null: none, it is loose). */
    fun foldOf(folds: List<Fold>, setting: String): String? = folds.firstOrNull { setting in it.items }?.name
    /** The starred settings in no drop-down, in the order they were starred. */
    fun loose(folds: List<Fold>, favs: Set<String>): Set<String> { val inOne = folds.flatMap { it.items }.toSet(); return favs.filterTo(LinkedHashSet()) { it !in inOne } }
    /** What a drop-down shows: its settings that are still starred. */
    fun shown(fold: Fold, favs: Set<String>): Set<String> = fold.items.filterTo(LinkedHashSet()) { it in favs }
}
