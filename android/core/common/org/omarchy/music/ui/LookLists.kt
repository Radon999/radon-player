package org.omarchy.music.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.omarchy.music.CopiedRules
import org.omarchy.music.LookListRules
import org.omarchy.music.Music
import org.omarchy.music.Prefs
import org.omarchy.music.SceneBookRules

/** (8.2) What you copied from another kind with Copy to… ([CopiedRules]): each menu lists them under "Copied from other
 *  sources", apart from the ones you made yourself. */
object Copied {
    const val SCENE = "scene"
    private var from = "\u0000"; private var cache: Map<String, String> = emptyMap()
    fun all(): Map<String, String> {
        val text = Prefs.text(CopiedRules.PREF)
        if (text != from) { cache = CopiedRules.parse(text); from = text }
        return cache
    }
    /** The kind it was copied from (null: not a copy). */
    fun of(key: String): String? = all()[key]
    fun mark(key: String, kind: String) { if (key.isNotBlank()) Prefs.setText(CopiedRules.PREF, CopiedRules.added(Prefs.text(CopiedRules.PREF), key, kind)) }
    fun forget(key: String) { if (key in all()) Prefs.setText(CopiedRules.PREF, CopiedRules.removed(Prefs.text(CopiedRules.PREF), key)) }
}

/** (8.2) Your playlists of presets and scenes ([LookListRules]): made and filled from the presets menu and the scenes'
 *  Preview (right-click or ⋯ on one, or Select several), and shuffled by Personalization shuffle. */
object LookLists {
    private val R = LookListRules
    /** Bumped at every change, so the settings draw again. */
    var version by mutableStateOf(0)
        private set
    fun all(): List<LookListRules.Playlist> { version; return R.parse(Prefs.text(R.PREF)) }
    private fun write(l: List<LookListRules.Playlist>) { Prefs.setText(R.PREF, R.write(l)); version++ }

    /** A new playlist of that name (null, with a note: the name is taken or empty). */
    fun create(name: String): LookListRules.Playlist? {
        val all = all()
        R.nameProblem(all, name).takeIf { it.isNotEmpty() }?.let { Music.toast(it); return null }
        val id = R.newId(all, System.currentTimeMillis())
        write(R.added(all, id, name.trim()))
        return all().firstOrNull { it.id == id }
    }
    fun rename(id: String, name: String) {
        val all = all()
        R.nameProblem(all, name, id).takeIf { it.isNotEmpty() }?.let { Music.toast(it); return }
        write(R.renamed(all, id, name.trim()))
    }
    fun delete(id: String) {
        write(R.deleted(all(), id))
        Prefs.setText(R.FROM, R.fromText(R.from(Prefs.text(R.FROM), all()).map { it.id }))
    }
    fun add(id: String, items: List<String>) {
        val (next, n) = R.with(all(), id, items.filter { exists(it) })
        write(next)
        val name = next.firstOrNull { it.id == id }?.name.orEmpty()
        Music.toast(if (n == 0) "Already in “$name”" else "$n added to “$name”")
    }
    fun remove(id: String, item: String) = write(R.without(all(), id, item))

    private fun sceneOf(item: String) = SceneBookRules.sceneUsed(R.keyOf(item), SceneBook.mine())   // (your edited one, when you have one)
    fun exists(item: String): Boolean = if (R.isPreset(item)) MyPresets.of(R.keyOf(item)) != null else sceneOf(item) != null
    /** "Tablao · preset", "Embers · scene for red covers", "Sprint · energy scene". */
    fun label(item: String): String =
        if (R.isPreset(item)) (MyPresets.of(R.keyOf(item))?.name ?: "A preset that is gone") + " · preset"
        else sceneOf(item)?.let { (s, slot) -> s.name + if (SceneBookRules.isEnergy(slot)) " · energy scene" else " · scene (" + SceneBookRules.slotName(slot).lowercase() + ")" } ?: "A scene that is gone"

    /** One of a playlist put on: a preset as ever, a scene as its preview shows it (its own colour, whatever the cover). */
    fun putOn(item: String, skip: Set<String> = emptySet()): Boolean {
        if (R.isPreset(item)) { if (MyPresets.of(R.keyOf(item)) == null) return false; MyPresets.apply(R.keyOf(item), skip); return true }
        return CoverScene.pin(R.keyOf(item))
    }

    /** Add to a playlist…: which one (or a new one), for these presets and scenes. */
    fun ask(items: List<String>) {
        val ui = Ui.current ?: return
        if (items.isEmpty()) { Music.toast("Tap some first"); return }
        val fresh = "New playlist…" to {
            ui.askName = Triple("Name the playlist", "My playlist ${all().size + 1}") { n: String -> create(n)?.let { add(it.id, items) }; Unit }
        }
        ui.choices = (if (items.size == 1) "Add “${label(items[0]).substringBefore(" · ")}” to which playlist?" else "Add these ${items.size} to which playlist?") to
            (all().map { p -> "${p.name}   ${p.items.size}" to { add(p.id, items) } } + fresh)
    }

    // ---- the shuffle (Personalization shuffle) ----
    fun kind() = R.kind(Prefs.text(R.KIND))
    fun setKind(k: String) { Prefs.setText(R.KIND, k); version++ }
    fun every() = R.every(Prefs.text(R.EVERY), MyPresets.shuffleMinutes())
    fun setEvery(e: String) { Prefs.setText(R.EVERY, e); e.toIntOrNull()?.let { MyPresets.setShuffleMinutes(it) }; version++ }
    fun from(): List<LookListRules.Playlist> = R.from(Prefs.text(R.FROM), all())
    fun setFrom(ids: Collection<String>) { Prefs.setText(R.FROM, R.fromText(ids)); version++ }
    /** Your favourites of every kind: the presets, then the scenes (colour and energy alike). */
    private fun favourites(): List<String> = Favs.of(Favs.PRESETS).map { R.preset(it) } + SceneBook.favs().map { R.scene(it) }
    fun pool(): List<String> = R.pool(kind(), from(), favourites(), { MyPresets.of(it) != null },
        { k -> SceneBookRules.sceneUsed(k, SceneBook.mine())?.let { SceneBookRules.isEnergy(it.second) } })
    fun note(size: Int = pool().size): String = R.note(kind(), from(), size, every())
}
