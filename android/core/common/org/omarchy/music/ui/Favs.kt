package org.omarchy.music.ui

import androidx.compose.foundation.layout.size
import org.omarchy.music.CardFavRules
import org.omarchy.music.CoverSceneRules
import org.omarchy.music.LookListRules
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.TimeOfDayRules
import org.omarchy.music.WidgetVisRules

// Favourites in the menus, and what you made kept the same on both devices.

// ───────────────────────────── Favourites, and right-click (or hold) on a choice ─────────────────────────────

/** Your favourite looks, layouts, visualizers and saved colours: they go to the top of their lists, marked ★. Kept with the
 *  settings (backups and Sync carry them). */
object Favs {
    const val LOOKS = "fav_looks"; const val LAYOUTS = "fav_layouts"; const val VIS = "fav_vis"
    const val LOOK_COLOURS = "fav_look_colours"; const val BLEND_COLOURS = "fav_blend_colours"
    const val THEMES = "fav_themes"; const val EFFECTS = "fav_effects"; const val WRAPPED = "fav_wrapped"
    const val VIS_COLOURS = "fav_vis_colours"; const val PRESETS = "fav_presets"; const val CARDS = "fav_cards"
    private fun stored(kind: String): Set<String> = Prefs.text(kind).split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    private val CF = CardFavRules
    /** A kind's favourites. (8.3) The lyrics card styles': their own, and your favourite presets, scenes and energy
     *  scenes too, as the cards the Style menu lists them as. */
    fun of(kind: String): Set<String> = if (kind == CARDS) CF.all(stored(kind), stored(PRESETS), runCatching { SceneBook.favs() }.getOrDefault(emptySet())) else stored(kind)
    fun isFav(kind: String, key: String) = key in of(kind)
    /** Taken off: a card that is a favourite preset or scene is taken off there too (the same favourite). true: one was. */
    private fun takeOff(kind: String, keys: Collection<String>): Boolean {
        if (kind != CARDS) { Prefs.setText(kind, (stored(kind) - keys.toSet()).joinToString(";")); return false }
        val presets = stored(PRESETS); val scenes = runCatching { SceneBook.favs() }.getOrDefault(emptySet())
        val (own, p, s) = CF.without(keys, stored(CARDS), presets, scenes)
        Prefs.setText(CARDS, own.joinToString(";"))
        if (p != presets) Prefs.setText(PRESETS, p.joinToString(";"))
        if (s != scenes) SceneBook.setFavs(s)
        return p != presets || s != scenes
    }
    fun toggle(kind: String, key: String) {
        val now = of(kind)
        val there = if (key in now) takeOff(kind, listOf(key)) else { Prefs.setText(kind, (stored(kind) + key).joinToString(";")); false }
        Music.toast(if (key in now) "Taken off your favourites" + (if (there) " (in Personalization too)" else "") else "A favourite: it's at the top of the list now")
    }
    /** Several made favourites (or taken off) at once: Select several in a menu. */
    fun setMany(kind: String, keys: List<String>, on: Boolean) {
        // (the time-of-day menus have scenes beside the presets: those are favourites of the scenes')
        val TD = TimeOfDayRules
        if (kind == PRESETS) keys.filter { TD.kind(it) == TD.SCENE_KIND }.takeIf { it.isNotEmpty() }?.let { sc ->
            SceneBook.favMany(sc.map { TD.keyOf(it) }, on); setMany(kind, keys - sc.toSet(), on); return }
        if (keys.isEmpty()) return
        val now = of(kind)
        if (on) Prefs.setText(kind, (stored(kind) + keys).joinToString(";")) else takeOff(kind, keys)
        val next = of(kind)
        val n = if (on) (next - now).size else (now - next).size
        Music.toast(if (on) "$n made favourite${if (n != 1) "s" else ""}: at the top of the list now" else "$n taken off your favourites")
    }
    /** The favourites first (★ before their names), the rest after, each in their own order. */
    fun sorted(kind: String, options: List<Pair<String, String>>): List<Pair<String, String>> {
        val f = of(kind)
        if (f.isEmpty()) return options
        return options.filter { it.first in f }.map { it.first to "★ ${it.second}" } + options.filter { it.first !in f }
    }
    /** Whether a menu's row is one of a kind's choices, to favourite and hide ("Pick one", "Off", "None", "Same as…" are not, nor a playlist). */
    fun choice(key: String): Boolean = key.isNotBlank() && key != "off" && key != CoverSceneRules.NONE && key != WidgetVisRules.TAB &&
        TimeOfDayRules.kind(key) != TimeOfDayRules.LIST_KIND
    /** The ⋯ of a row in any menu of a kind's choices. making: inside a maker or an editor, where Edit, Delete and Copy to… would
     *  leave what is being made, so they are left out. */
    fun rowMenu(kind: String, key: String, label: String, making: Boolean = false): List<Pair<String, () -> Unit>> {
        if (!choice(key)) return emptyList()
        val TD = TimeOfDayRules
        if (kind == PRESETS && TD.kind(key) == TD.SCENE_KIND) return SceneBook.menu(TD.keyOf(key))
        val all = menu(kind, key, label)
        return if (making) all.filter { it.first == "★ Favourite" || it.first == "☆ Take off favourites" || it.first == "Copy code" || it.first == "Hide" } else all
    }
    /** What right-click (or holding a finger on it) offers for a look, layout or visualizer: Favourite for all of them,
     *  Delete for the ones you made. */
    fun menu(kind: String, key: String, label: String): List<Pair<String, () -> Unit>> {
        val name = label.removePrefix("★ ").removePrefix("Start from: ").removeSuffix(" (yours)")
        val fav = (if (isFav(kind, key)) "☆ Take off favourites" else "★ Favourite") to { toggle(kind, key) }
        // Hide: out of its menu, kept under Hidden at the menu's end (a Personalization menu's choices only)
        val hide: List<Pair<String, () -> Unit>> = if (kind !in Hidden.KINDS) emptyList() else listOf("Hide" to {
            Music.toast(if (Hidden.hide(kind, listOf(key), emptySet()) > 0) "Hidden: it's under Hidden from the list, at the end" else "Already hidden") })
        // A ready-made preset: Edit changes its effects and visualizers (the look and the rest stay)
        val editBuilt: List<Pair<String, () -> Unit>> = if (kind == PRESETS && MyPresets.raw(key) != null) listOf("Edit" to { Ui.current?.presetEdit = listOf(key); Unit }) else emptyList()
        val mine = when (kind) {
            LOOKS -> key.startsWith("mylook-") && key != "mylook-draft"
            LAYOUTS -> key.startsWith("mine-") && key != "mine-draft"
            THEMES -> key.startsWith(Themes.MINE_PREFIX) && key != MyThemes.DRAFT
            VIS -> key.startsWith("myvis-")
            WRAPPED -> key.startsWith("mywrap-")
            VIS_COLOURS -> key.startsWith("mycol-") || key.startsWith(MyColours.PREFIX)
            PRESETS -> key.startsWith("mypreset-")
            CARDS -> key.startsWith("mycard-")
            else -> false
        }
        val share: List<Pair<String, () -> Unit>> = if (kind !in Hidden.KINDS) emptyList() else listOf("Copy code" to { ShareCodes.copy(kind, listOf(key)) })
        // 8.0: any kind copied to any other (a preset, a lyrics card or a Wrapped style to a scene, a card, a Wrapped style, a clip's style…)
        val copyTo: List<Pair<String, () -> Unit>> = when (kind) {
            PRESETS -> listOf("Copy to…" to { Convert.asking = Convert.ofPreset(key); Unit })
            CARDS -> listOf("Copy to…" to { Convert.asking = Convert.ofCard(key); Unit })
            WRAPPED -> listOf("Copy to…" to { Convert.asking = Convert.ofWrap(key); Unit })
            else -> emptyList()
        }
        // 8.0: Edit on any ready-made one: its maker, started from it; saved, yours takes its place (Replaced)
        // (8.2) a preset or a scene as a lyrics card (the Style menu's own sections): nothing of it to edit, share or delete
        if (kind == CARDS && LyricsCards.borrowed(key)) return listOf(fav) + copyTo + hide
        // (8.2) Shuffle and custom playlists: a preset into one of your playlists
        val list: List<Pair<String, () -> Unit>> = if (kind == PRESETS) listOf("Add to a playlist…" to { LookLists.ask(listOf(LookListRules.preset(key))) }) else emptyList()
        val editCopy: List<Pair<String, () -> Unit>> = if (Replaced.canEdit(kind, key)) listOf("Edit" to { Replaced.edit(kind, key) }) else emptyList()
        if (!mine) return editBuilt + editCopy + listOf(fav) + list + copyTo + share + hide
        // Edit: straight to its maker, with every setting it has (and its name) to change
        val edit = "Edit" to {
            if (kind == PRESETS) { MyPresets.apply(key); MyPresets.editing = key; Music.toast("Change anything on the tab, then Save changes") }
            else Ui.current?.let { ui -> ui.makerEdit = key; if (kind == CARDS) ui.lyricsCard = null
                ui.sheet = when (kind) { LOOKS -> "lookmaker"; LAYOUTS -> "layoutmaker"; THEMES -> "thememaker"; WRAPPED -> "wrapmaker"; CARDS -> "cardmaker"; else -> if (key.startsWith(MyColours.PREFIX)) "colourmaker" else "vismaker" } }
            Unit
        }
        return listOf(edit, fav) + list + copyTo + share + hide + listOf("Delete" to {
            val gone = {
                when (kind) { LOOKS -> MyLooks.delete(key); LAYOUTS -> UiLayouts.delete(key); THEMES -> MyThemes.delete(key); VIS -> MyVis.deleteStyle(key); WRAPPED -> MyWraps.delete(key)
                    VIS_COLOURS -> if (key.startsWith(MyColours.PREFIX)) MyColours.delete(key) else MyVis.deleteColor(key); PRESETS -> MyPresets.delete(key); CARDS -> LyricsCards.delete(key) }
                if (isFav(kind, key)) Prefs.setText(kind, (of(kind) - key).joinToString(";"))
                Copied.forget(key)
                Music.toast("Deleted “$name”")
            }
            // In a menu (ChoicePill) it's asked right there, so the menu stays open; elsewhere a box asks
            if (direct) gone() else Ui.current?.let { ui -> ui.confirm = "Delete “$name”?" to gone }
            Unit
        })
    }
    /** Set while a menu runs a Delete it already asked about itself. */
    var direct = false
}

// ───────────────────────────── Your own looks, layouts and visualizers, kept on every device ─────────────────────────────

/** What you made (looks, layouts, visualizer styles and colour blends) comes together across devices: a sync or a
 *  restore adds the other side's to yours, one by one (each by its key), instead of one device's list replacing the
 *  other's. One you delete is remembered as gone, so a sync doesn't bring it back. */
object MadeSync {
    val KEYS: List<String> get() = listOf(MyLooks.PREF, MyVis.STYLES, MyVis.COLORS, UiLayouts.MINE, MyThemes.PREF, MyWraps.PREF, MyPresets.PREF, LyricsCards.PREF,
        SavedColours.LOOK, SavedColours.BLEND, MyColours.PREF)
    /** The keys of the ones you deleted, one a line (synced and backed up with the rest). */
    const val GONE = "made_gone"

    private fun keyOf(line: String) = line.substringBefore('|').trim()
    private fun draft(key: String) = key.endsWith("-draft") || key.endsWith("-preview")
    private fun gone(): Set<String> = Prefs.text(GONE).lines().map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    /** A deletion, remembered so the other device's copy goes too. */
    fun forget(key: String) {
        if (draft(key) || key.isBlank()) return
        Replaced.forget(key)   // (8.0: your edit of a ready-made one deleted: the ready-made one is back)
        Prefs.setText(GONE, (gone() + key).joinToString("\n"))
    }

    /** Both sides' lines: theirs for the ones both have (the newer, as the sync decided), and the ones only one side has,
     *  less the deleted ones and the drafts. */
    fun merge(mine: String, theirs: String, goneToo: Set<String> = emptySet()): String {
        val out = LinkedHashMap<String, String>()
        val dead = gone() + goneToo
        for (l in mine.lines() + theirs.lines()) {
            val k = keyOf(l)
            if (k.isEmpty() || draft(k) || k in dead) continue
            out[k] = l   // theirs come second: theirs win where both have it
        }
        return out.values.joinToString("\n")
    }

    /** What's yours now, before a restore. */
    fun snapshot(): Map<String, String> = (KEYS + GONE).associateWith { Prefs.text(it) }

    /** After a restore: yours kept beside the backup's (the backup's own win where both have one). */
    fun afterRestore(before: Map<String, String>) {
        val goneNow = (before[GONE].orEmpty().lines() + Prefs.text(GONE).lines()).map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        Prefs.setText(GONE, goneNow.joinToString("\n"))
        for (k in KEYS) Prefs.setText(k, merge(before[k].orEmpty(), Prefs.text(k)))
    }

    /** A sync's value for one of these keys, put together with what's here (null: not one of them). */
    fun incoming(key: String, here: String, theirs: String): String? = when (key) {
        GONE -> (here.lines() + theirs.lines()).map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
        in KEYS -> merge(here, theirs)
        else -> null
    }
}
