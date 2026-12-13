package org.omarchy.music

/** Scenes from the cover, made your own (5.3.13): scenes you make for a colour, the ready-made ones you take out of the
 *  rotation, the ones you edited (a copy is made; the ready-made one stays, out of the rotation while its copy lives)
 *  and your favourites. The ready-made scenes themselves ([CoverSceneRules]) are never changed or removed. What comes
 *  up for a cover is picked by chance from that colour's rotation: its ready-made scenes still in, and yours. Pure. */
object SceneBookRules {
    /** The seventeen colours, in [CoverSceneRules.GROUPS]' order: a name and a colour to show it by. */
    val COLOURS: List<Pair<String, Int>> = listOf(
        "Black and white" to 0x1A1A1A, "Grey" to 0x808080, "Misty" to 0xE0E0E0, "Very dark" to 0x0A1030, "Very pale" to 0xFFE0EC,
        "Red" to 0xD8201C, "Orange" to 0xE8842A, "Yellow" to 0xE6CF2E, "Lime" to 0x9ACD32, "Green" to 0x2E9E3C, "Sea green" to 0x2EC88A,
        "Teal" to 0x1FB8A8, "Sky blue" to 0x2AA0E0, "Blue" to 0x2E4FD0, "Violet" to 0x6A2ED0, "Purple" to 0xB42ED0, "Pink" to 0xE02E90)

    /** A scene of yours. base: the ready-made scene it is an edited copy of ("": one you made from nothing). */
    data class Mine(val id: String, val slot: Int, val name: String, val fx: List<String>, val vis: String, val bottom: String,
                    val stars: Boolean = false, val base: String = "",
                    /** 8.0: the visualizers' colour ("": the cover's), and an energy scene's own background, top to bottom (none: the cover's). */
                    val visColor: String = "", val bg: List<Int> = emptyList(),
                    /** 8.2: the preset this scene is a copy of and follows (its key; "": none): its effects and
                     *  visualizers are the preset's as it is now, until you edit the scene itself. */
                    val from: String = "") {
        val key get() = "c:$id"
        val edited get() = base.isNotEmpty()
        val energy get() = isEnergy(slot)
        val scene get() = CoverSceneRules.Scene(name, fx, vis, bottom, stars, visColor, if (energy) bg else emptyList())
    }

    // ---- 8.0: energy scenes share all of this; their "colour" is a step of energy, numbered from ENERGY_BASE ----
    const val ENERGY_BASE = 100
    fun isEnergy(slot: Int) = slot in ENERGY_BASE until ENERGY_BASE + EnergySceneRules.STEPS
    /** The slot of an energy step (1 to 10). */
    fun energySlot(step: Int) = ENERGY_BASE + step.coerceIn(1, EnergySceneRules.STEPS) - 1
    fun validSlot(slot: Int) = slot in COLOURS.indices || isEnergy(slot)
    /** "Red", or "Energy 3: Easy". */
    fun slotName(slot: Int): String = if (isEnergy(slot)) EnergySceneRules.name(slot - ENERGY_BASE + 1) else COLOURS.getOrNull(slot)?.first.orEmpty()
    /** The slots of one kind in order: the seventeen colours, or the ten steps of energy. */
    fun slots(energy: Boolean): List<Int> = if (energy) (0 until EnergySceneRules.STEPS).map { ENERGY_BASE + it } else COLOURS.indices.toList()

    // ---- kept as text (settings) ----
    private fun clean(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
    fun write(list: List<Mine>): String = list.joinToString("\n") { m ->
        listOf(clean(m.id), m.slot.toString(), clean(m.name), m.fx.joinToString(",") { clean(it) }, clean(m.vis), clean(m.bottom), if (m.stars) "1" else "0", clean(m.base),
            clean(m.visColor), m.bg.joinToString(",") { "%06X".format(it and 0xFFFFFF) }, clean(m.from)).joinToString("\t") }
    fun parse(text: String): List<Mine> = text.lines().mapNotNull { l ->
        val f = l.split("\t")
        val slot = f.getOrNull(1)?.toIntOrNull()
        if (f.size < 6 || f[0].isBlank() || slot == null || !validSlot(slot) || f[2].isBlank() || f[4].isBlank() || f[5].isBlank()) null
        else Mine(f[0], slot, f[2], f[3].split(",").map { it.trim() }.filter { it.isNotEmpty() }, f[4], f[5], f.getOrNull(6) == "1", f.getOrNull(7).orEmpty(),
            f.getOrNull(8).orEmpty(), f.getOrNull(9).orEmpty().split(",").mapNotNull { it.trim().toIntOrNull(16) }, f.getOrNull(10).orEmpty().trim())
    }.let { all -> unclash(oneOfEach(all.map { tidied(it) })) }

    /** (8.2) The same scene twice, once following its preset and once not (a device on the version before wrote it back
     *  without that): one is kept, the one that follows. */
    private fun oneOfEach(all: List<Mine>): List<Mine> {
        val linked = all.filter { it.from.isNotEmpty() }.map { it.copy(from = "") }.toSet()
        return all.filter { it.from.isNotEmpty() || it !in linked }.distinct()
    }

    /** (8.2) A scene that follows a preset, as that preset is now: its effects, stars and visualizers. */
    fun following(m: Mine, fx: List<String>, vis: String, bottom: String, stars: Boolean): Mine =
        m.copy(fx = fx, vis = vis.ifBlank { CoverSceneRules.NONE }, bottom = bottom.ifBlank { CoverSceneRules.NONE }, stars = stars)

    /** (8.2, once) The scenes you copied from presets before a copy remembered its preset: one of yours with a preset's
     *  name ("Tablao", or "Tablao 2" where the name was taken) follows that preset from now on. presets: name to key. */
    const val DONE_82 = "scenes82_done"
    fun linkedByName(all: List<Mine>, presets: Map<String, String>): List<Mine> = all.map { m ->
        if (m.base.isNotEmpty() || m.from.isNotEmpty()) m
        else (presets[m.name.trim()] ?: presets[m.name.trim().replace(Regex(" \\d+$"), "")])?.let { m.copy(from = it) } ?: m }

    /** (8.1) Two scenes with the same id (one made on the phone, one on the PC, before a sync brought them together):
     *  both are kept, the later one under a new id. Before, the second was dropped: a sync could lose scenes. */
    fun unclash(all: List<Mine>): List<Mine> {
        val out = ArrayList<Mine>()
        for (m in all) out += if (out.any { it.id == m.id }) m.copy(id = newId(out)) else m
        return out
    }

    /** (8.1) Effects and visualizers that were taken out of the app, in a scene of yours: the ones put in their place
     *  (Lighthouse for its beam, the new Steam, the Concert crowd for Hands up), the rest simply gone. The same every time. */
    private val FX_GONE = setOf("feathers", "mosaic", "cracks", "zen", "beat-neon", "traffic")
    private val FX_NOW = mapOf("beam" to "lighthouse", "steam" to "vapour")
    fun tidied(m: Mine): Mine {
        fun key(e: String) = e.substringBefore('@')
        var fx = m.fx.filter { key(it) !in FX_GONE }.map { e -> FX_NOW[key(e)]?.let { it + e.removePrefix(key(e)) } ?: e }.distinctBy { key(it) }
        var vis = m.vis; var bottom = m.bottom
        if (vis == "handsup" || bottom == "handsup") { if (fx.none { key(it) == "crowd" }) fx = fx + "crowd" }
        if (vis == "handsup" || vis == "spectrogram") vis = CoverSceneRules.NONE
        if (bottom == "handsup" || bottom == "spectrogram") bottom = CoverSceneRules.NONE
        return if (fx == m.fx && vis == m.vis && bottom == m.bottom) m else m.copy(fx = fx, vis = vis, bottom = bottom)
    }

    /** (8.1, once) The owner's changes to the ready-made presets, made to the copies of them kept as scenes too (a scene
     *  of yours with a preset's name): what was taken off each, and what was added. A beach by day gets the Sunset. */
    const val DONE_81 = "scenes81_done"
    private val NIGHTISH = setOf("moon", "twinkle", "starfield", "sunrise", "sunset", "dawn", "moonsea", "moonpath", "sunsetsea", "dusksea", "eveningsun", "milkyway",
        "galaxy", "aurora", "fireflies", "stringlights", "skyrockets", "lanterns")
    private class Delta(val off: Set<String> = emptySet(), val add: List<String> = emptyList(), val noMiddle: Boolean = false, val noBottom: String? = null)
    private val PRESETS_81 = mapOf(
        "Concert night" to Delta(noMiddle = true, noBottom = "*"), "Midnight drive" to Delta(off = setOf("traffic")), "Tokyo night drive" to Delta(off = setOf("traffic")),
        "Island time" to Delta(noBottom = "wave"), "Honey jar" to Delta(noBottom = "toadstools"), "Under the stars" to Delta(noBottom = "candlerow"),
        "Back porch" to Delta(off = setOf("beat-ripples")), "High score" to Delta(off = setOf("beat-bubbles")), "Ipanema" to Delta(add = listOf("wind")),
        "Fire mountain" to Delta(add = listOf("beat-lava")), "Bonfire night" to Delta(add = listOf("campfire")), "Midnight pier" to Delta(add = listOf("moon")),
        "End of the pier" to Delta(add = listOf("moon", "fog")), "Rose arbour" to Delta(add = listOf("wind")), "Sakura temple" to Delta(add = listOf("wind")))
    fun upTo81(all: List<Mine>): List<Mine> = all.map { m0 ->
        fun key(e: String) = e.substringBefore('@')
        var m = tidied(m0)
        val d = if (m.base.isEmpty()) PRESETS_81[m.name.trim()] else null
        if (d != null) {
            val fx = m.fx.filter { key(it) !in d.off } + d.add.filter { a -> m.fx.none { key(it) == a } }
            m = m.copy(fx = fx, vis = if (d.noMiddle) CoverSceneRules.NONE else m.vis,
                bottom = if (d.noBottom == "*" || (d.noBottom != null && m.bottom == d.noBottom)) CoverSceneRules.NONE else m.bottom)
        }
        val keys = m.fx.map { key(it) }
        if ("beach" in keys && !m.stars && keys.none { it in NIGHTISH }) m = m.copy(fx = m.fx.map { if (key(it) == "sun") "sunset" else it }.let { if (it.any { e -> key(e) == "sunset" }) it else it + "sunset" })
        m
    }
    fun lines(text: String): Set<String> = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.toCollection(LinkedHashSet())
    fun writeLines(set: Set<String>): String = set.joinToString("\n")

    // ---- the rotation ----
    fun defaultKey(name: String) = "d:$name"
    private fun defaultsOf(slot: Int) = if (isEnergy(slot)) CoverScenes8.ENERGY[slot - ENERGY_BASE] else CoverSceneRules.GROUPS.getOrNull(slot).orEmpty()
    /** The ready-made scene of that name, and the colour it is for. */
    fun defaultNamed(name: String): Pair<CoverSceneRules.Scene, Int>? {
        CoverSceneRules.GROUPS.forEachIndexed { i, g -> g.firstOrNull { it.name == name }?.let { return it to i } }
        CoverScenes8.ENERGY.forEachIndexed { i, g -> g.firstOrNull { it.name == name }?.let { return it to ENERGY_BASE + i } }
        return null
    }

    /** Whether a ready-made scene comes up: not when you took it out ([out]: their names), nor while you have an edited copy of it. */
    fun inRotation(name: String, mine: List<Mine>, out: Set<String>) = name !in out && mine.none { it.base == name }

    /** What may come up for a colour: its ready-made scenes still in the rotation, and yours for it that you haven't
     *  taken out. With every one taken out, the ready-made ones all the same: a cover is never left without a scene. */
    fun rotation(slot: Int, mine: List<Mine>, out: Set<String>): List<CoverSceneRules.Scene> {
        val all = defaultsOf(slot)
        // (a scene of your own can be taken out too, kept for another day: its key is in [out] then; 5.3.38)
        val list = all.filter { inRotation(it.name, mine, out) } + mine.filter { it.slot == slot && it.key !in out }.map { it.scene }
        return list.ifEmpty { all }
    }

    /** One of the colour's rotation by chance, never [last] (the one just on) when there is another. */
    fun pick(rgb: Int?, mine: List<Mine>, out: Set<String>, last: CoverSceneRules.Scene? = null,
             rnd: kotlin.random.Random = kotlin.random.Random.Default): CoverSceneRules.Scene? {
        val slot = CoverSceneRules.slot(rgb) ?: return null
        return pickSlot(slot, mine, out, last, rnd)
    }
    /** One of a slot's rotation by chance (a colour's, or an energy step's), never [last] when there is another. */
    fun pickSlot(slot: Int, mine: List<Mine>, out: Set<String>, last: CoverSceneRules.Scene? = null,
                 rnd: kotlin.random.Random = kotlin.random.Random.Default): CoverSceneRules.Scene? {
        val list = rotation(slot, mine, out)
        return (list.filter { it != last }.ifEmpty { list }).randomOrNull(rnd)
    }

    /** A scene of yours moved to another slot as a new one (8.0: a colour scene made an energy scene, or the other way;
     *  to another colour): the same effects and visualizers; a background of its own only stays on an energy scene. */
    fun moved(m: Mine, slot: Int, mine: List<Mine>): Mine = m.copy(id = newId(mine), slot = slot, base = "", bg = if (isEnergy(slot)) m.bg else emptyList())
    /** A ready-made or own scene (by its row's key) as a new scene of yours in another slot; null: no such scene. */
    fun copyTo(key: String, slot: Int, mine: List<Mine>): Mine? {
        val k = real(key)
        mine.firstOrNull { it.key == k }?.let { return moved(it, slot, mine) }
        val s = sceneOf(k, mine)?.first ?: return null
        return Mine(newId(mine), slot, s.name, s.fx, s.vis, s.bottom, s.stars, "", s.visColor, if (isEnergy(slot)) s.bg else emptyList())
    }

    // ---- making, editing, deleting ----
    fun newId(mine: List<Mine>): String { var i = mine.size + 1; while (mine.any { it.id == "s$i" }) i++; return "s$i" }

    /** A new scene to start from, for a colour: that colour's first ready-made scene's parts, to change. */
    fun blank(slot: Int, mine: List<Mine>): Mine {
        val d = defaultsOf(slot).first()
        return Mine(newId(mine), slot, "", d.fx, d.vis, d.bottom, d.stars)
    }

    /** A new scene from scratch (Custom: "Start from scratch"): only the colour's background, with no effects and its
     *  two visualizers still to pick. */
    fun scratch(slot: Int, mine: List<Mine>) = Mine(newId(mine), slot, "", emptyList(), "", "", false)

    /** The scenes a new one for a colour can start from (Custom: "start from which?"): that colour's ready-made ones,
     *  then your own for it (the ones you made, and your edited copies), each by its row's key and its name. */
    fun bases(slot: Int, mine: List<Mine>): List<Pair<String, String>> =
        defaultsOf(slot).map { defaultKey(it.name) to it.name } +
            mine.filter { it.slot == slot }.map { it.key to it.name + if (it.edited) " (your edited one)" else " (yours)" }

    /** A new scene of your own for the colour, starting as a copy of the one picked (its effects and visualizers), to
     *  name and change: a scene of its own, the one it started from is left as it is. */
    fun from(key: String, slot: Int, mine: List<Mine>): Mine {
        val s = sceneOf(key, mine)?.first ?: return blank(slot, mine)
        return Mine(newId(mine), slot, "", s.fx, s.vis, s.bottom, s.stars)
    }

    /** The copy that editing a ready-made scene makes (the one you have of it already, if you edited it before). */
    fun editOf(name: String, mine: List<Mine>): Mine? {
        mine.firstOrNull { it.base == name }?.let { return it }
        val (d, slot) = defaultNamed(name) ?: return null
        return Mine(newId(mine), slot, d.name, d.fx, d.vis, d.bottom, d.stars, base = d.name)
    }

    /** Why a scene can't be saved as it is ("": it can). */
    fun problem(m: Mine): String = when {
        m.name.isBlank() -> "Give the scene a name"
        m.vis.isBlank() || m.bottom.isBlank() -> "Pick its two visualizers (or None for one)"
        else -> ""
    }

    /** The list with this one saved (in its place if it was there, else at the end). */
    fun saved(mine: List<Mine>, m: Mine): List<Mine> = if (mine.any { it.id == m.id }) mine.map { if (it.id == m.id) m else it } else mine + m

    /** A scene of yours deleted: (the list, your favourites) without it. An edited copy gone: its ready-made scene is
     *  back in the rotation by itself (unless you took that out yourself: [out] isn't touched). */
    /** (a deleted scene's key is taken from [favs]; from the ones out of the rotation too: [outWithout]) */
    fun outWithout(out: Set<String>, id: String): Set<String> = out.filterTo(LinkedHashSet()) { it != "c:$id" }
    fun deleted(mine: List<Mine>, favs: Set<String>, id: String): Pair<List<Mine>, Set<String>> =
        mine.filter { it.id != id } to favs.filterTo(LinkedHashSet()) { it != "c:$id" }

    // ---- the menu ----
    const val CUSTOM = "Custom scenes"; const val DEFAULT = "Default scenes"; const val FAVS = "Favourites"; const val EDITED = "Edited defaults"; const val OFF = "Off: not in the rotation"
    /** (8.2) The scenes of yours that are copies of something else (a preset, a lyrics card…), apart from the ones you made yourself. */
    const val COPIED = CopiedRules.SECTION

    /** One row of the Preview menu. key: "d:Embers", "c:s3", and "fav:" before either for its second row under Favourites.
     *  colour: the colour of cover it is for: inside each section the scenes fold away under their colour. */
    data class Row(val key: String, val label: String, val section: String, val colour: String)

    private fun colour(slot: Int) = slotName(slot)

    /** Every scene, in the menu's four sections (in this order: yours, the ready-made ones, favourites, edited ready-made
     *  ones), each under its colour. The ready-made ones are always all there; one out of the rotation says so. */
    fun rows(allMine: List<Mine>, out: Set<String>, favs: Set<String>, energy: Boolean = false, copied: Set<String> = emptySet()): List<Row> {
        val rows = ArrayList<Row>()
        val mine = allMine.filter { it.energy == energy }
        val order = slots(energy).map { colour(it) }
        fun mineLabel(m: Mine) = m.name + (if (m.edited) " (edited)" else "")
        // (8.1) one taken out of the rotation is listed under "Off: not in the rotation" only, not where it was
        // (8.2) Custom scenes holds only the ones you made; a copy of a preset (or of anything else) is under Copied from other sources
        fun isCopy(m: Mine) = m.from.isNotEmpty() || m.key in copied
        for (m in mine.filter { !it.edited }.sortedWith(compareBy({ isCopy(it) }, { it.slot }))) rows += Row(m.key, mineLabel(m), if (m.key in out) OFF else if (isCopy(m)) COPIED else CUSTOM, colour(m.slot))
        for (slot in slots(energy)) for (d in defaultsOf(slot)) { val replaced = mine.any { it.base == d.name }
            rows += Row(defaultKey(d.name), d.name + (if (replaced) "  (off: your edited one is used)" else ""), if (!replaced && d.name in out) OFF else DEFAULT, colour(slot)) }
        val edited = mine.filter { it.edited }.sortedBy { it.slot }.map { Row(it.key, mineLabel(it), if (it.key in out) OFF else EDITED, colour(it.slot)) }
        val off = (rows + edited).filter { it.section == OFF }.sortedBy { r -> order.indexOf(r.colour) }
        val on = rows.filter { it.section != OFF }
        val byKey = (rows + edited).associateBy { it.key }
        val all = ArrayList<Row>(on)
        // (favourites by colour too, in the colours' order)
        for (r in favs.mapNotNull { byKey[it] }.sortedBy { r -> order.indexOf(r.colour) })
            all += Row("fav:" + r.key, "★ " + r.label.substringBefore("  (off"), FAVS, r.colour)
        all += edited.filter { it.section != OFF }
        all += off
        // A favourite wears its star in its own section too, as in every menu with favourites (5.3.16)
        return all.map { if (it.key in favs) it.copy(label = "★ " + it.label) else it }
    }

    /** The key a row stands for (a favourite's second row is the scene itself). */
    fun real(key: String) = key.removePrefix("fav:")

    /** The scene a row shows, and the colour it is for. */
    fun sceneOf(key: String, mine: List<Mine>): Pair<CoverSceneRules.Scene, Int>? {
        val k = real(key)
        return if (k.startsWith("d:")) defaultNamed(k.removePrefix("d:")) else mine.firstOrNull { it.key == k }?.let { it.scene to it.slot }
    }

    /** (8.2.1) The scene that is really used for a row: a ready-made one you have an edited copy of is "off: your edited
     *  one is used", so wherever it is asked for (a favourite, a playlist, the shuffle, the time of day, a tap in
     *  Preview) your edited one is what goes on. Any other row: itself. */
    fun used(key: String, mine: List<Mine>): String {
        val k = real(key)
        if (!k.startsWith("d:")) return k
        return mine.firstOrNull { it.edited && it.base == k.removePrefix("d:") }?.key ?: k
    }
    fun sceneUsed(key: String, mine: List<Mine>): Pair<CoverSceneRules.Scene, Int>? = sceneOf(used(key, mine), mine)

    /** What a row's ⋯ offers, in order. */
    fun actions(key: String, mine: List<Mine>, out: Set<String>, favs: Set<String>): List<String> {
        val k = real(key)
        val fav = if (k in favs) "Unfavourite" else "★ Favourite"
        if (!k.startsWith("d:")) return listOf("Edit", if (k in out) "Put back in the rotation" else "Take out of the rotation", fav, "Delete")
        val name = k.removePrefix("d:")
        return listOf(when { mine.any { it.base == name } -> "Edit"; name in out -> "Put back in the rotation"; else -> "Take out of the rotation" },
            if (mine.any { it.base == name }) fav else "Edit", fav).distinct()
    }

    /** Preview's Select several: what is out of the rotation after the ticked ones (keys) are taken out (or put
     *  back), and how many changed. A ready-made scene goes by its name, a scene of your own by its key ("c:s3"). An
     *  edited one's ready-made scene is left as it is: it is out while your copy stands for it (the copy can be ticked). */
    fun outMany(out: Set<String>, keys: List<String>, mine: List<Mine>, takeOut: Boolean): Pair<Set<String>, Int> {
        val real = keys.map { real(it) }.distinct()
        val names = real.filter { it.startsWith("d:") }.map { it.removePrefix("d:") }.filter { n -> mine.none { it.base == n } } +
            real.filter { k -> mine.any { it.key == k } }
        val now = LinkedHashSet(out)
        var n = 0
        for (name in names) if (if (takeOut) now.add(name) else now.remove(name)) n++
        return now to n
    }

    /** What is said of a colour's rotation, under the editor: how many scenes may come up for it. */
    fun rotationText(slot: Int, mine: List<Mine>, out: Set<String>): String {
        val n = rotation(slot, mine, out).size
        return if (isEnergy(slot)) "Songs of energy %d have %d scene%s to pick from".format(slot - ENERGY_BASE + 1, n, if (n != 1) "s" else "")
        else "%s covers have %d scene%s to pick from".format(colour(slot), n, if (n != 1) "s" else "")
    }
}
