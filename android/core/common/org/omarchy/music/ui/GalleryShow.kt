package org.omarchy.music.ui

import org.omarchy.music.Music

/** For the checks that picture every preset and every scene for the website (the PC's from its command line, the
 *  phone's in a test build): one put on the whole app, Now playing in front, and what it is said back. */
object GalleryShow {
    /** "preset preset-31", "scene 12" (the ready-made scene at that place, 0 on, a colour's ten after another's) or
     *  "vis blocks" (that visualizer alone along Now playing's bottom, at full strength). What was put on:
     *  "preset⇥key⇥name" (no name: no such preset), "scene⇥n⇥name⇥colour⇥colour's number⇥RRGGBB" ("end" past the
     *  last), "" for a visualizer; null when [rest] is none of these. */
    fun show(ui: Ui, rest: String): String? {
        val low = rest.lowercase()
        if (low.startsWith("preset ")) {
            val key = rest.drop(7).trim()
            MyPresets.apply(key)
            tidalNoticeOff = true
            ui.sheet = null   // (Settings, if it is open, would be in the way)
            goTo(ui, "player"); ui.pane = "art"
            return "preset\t" + key + "\t" + (MyPresets.of(key)?.name ?: "")
        }
        // "player" (Now playing, nothing changed), "queue" (its queue, Your queues open), "settings", "fx frame;notes" (those
        // effects of your own), "theme rounded"
        if (low == "player" || low == "queue") {
            ui.sheet = null; tidalNoticeOff = true
            if (low == "queue") org.omarchy.music.Prefs.set("np_queues_open", true)
            goTo(ui, "player"); ui.pane = if (low == "queue") "queue" else "art"; return ""
        }
        if (low == "settings") { ui.openSettings("Personalization"); return "" }
        if (low.startsWith("fx ")) {
            org.omarchy.music.Prefs.set(LookFx.OWN, false); org.omarchy.music.Prefs.setText(LookFx.PICK, rest.drop(3).trim()); org.omarchy.music.Music.applyLook(); return ""
        }
        if (low.startsWith("look ")) { org.omarchy.music.Music.chooseLook(rest.drop(5).trim()); return "" }
        if (low.startsWith("theme ")) { org.omarchy.music.Prefs.setText(Themes.PREF, rest.drop(6).trim()); return "" }
        if (low.startsWith("vis ")) {
            org.omarchy.music.Prefs.setText(Vis.NOW, rest.drop(4).trim())
            org.omarchy.music.Prefs.set(Vis.NOW_DUAL, false)
            org.omarchy.music.Prefs.setNum(Vis.NOW_STRENGTH, 1f)
            MyPresets.applied++
            ui.sheet = null
            goTo(ui, "player"); ui.pane = "art"
            return ""
        }
        // "keep Poppy field" (8.2): that ready-made scene kept on as one from a playlist is, in its own colour whatever the cover
        if (low.startsWith("keep ")) {
            val name = rest.drop(5).trim()
            val hit = org.omarchy.music.SceneBookRules.defaultNamed(name) ?: return "keep\t$name\t"
            tidalNoticeOff = true
            ui.sheet = null; SceneBook.gallery = null
            CoverScene.pin(org.omarchy.music.SceneBookRules.defaultKey(name))
            goTo(ui, "player"); ui.pane = "art"
            return "keep\t$name\t${org.omarchy.music.SceneBookRules.slotName(hit.second)}\t" + "%06X".format(SceneBook.slotRgb(hit.second))
        }
        if (low.startsWith("scene ")) {
            val R = org.omarchy.music.SceneBookRules
            val all = org.omarchy.music.CoverSceneRules.GROUPS.flatMapIndexed { i, g -> g.map { it to i } }
            val n = rest.drop(6).trim().toIntOrNull()
            // (8.0: the fifty energy scenes after the colours' ones, a step's five after another's: their "colour" is the step's name, numbered from 100)
            val energy = org.omarchy.music.CoverScenes8.ENERGY.flatMapIndexed { i, g -> g.map { it to R.ENERGY_BASE + i } }
            val hit = n?.let { (all + energy).getOrNull(it) } ?: return "end"
            val rgb = SceneBook.slotRgb(hit.second)
            tidalNoticeOff = true
            ui.sheet = null; SceneBook.gallery = null
            if (!CoverScene.on() || Music.look != Looks.NOW_PLAYING) MyPresets.apply(CoverScene.PRESET)
            Around.set("")   // (a preset pictured before may have left Around the cover on, which hides every scene's own middle visualizer)
            Music.coverRgb = rgb   // (the colour it is for, whatever the cover playing gave)
            CoverScene.show(hit.first)
            goTo(ui, "player"); ui.pane = "art"
            return "scene\t$n\t${hit.first.name}\t${R.slotName(hit.second)}\t${hit.second}\t" + "%06X".format(rgb)
        }
        return null
    }

    /** The scenes' colours, one a line: "number⇥name⇥RRGGBB" (a song with a cover of each is played for its scenes). */
    fun colours(): String = (org.omarchy.music.SceneBookRules.COLOURS.mapIndexed { i, c -> "$i\t${c.first}\t" + "%06X".format(c.second) } +
        // (8.0: and the ten energies, numbered from 100, each with the colour its scenes are pictured in)
        (1..org.omarchy.music.EnergySceneRules.STEPS).map { st -> val slot = org.omarchy.music.SceneBookRules.energySlot(st)
            "$slot\t${org.omarchy.music.SceneBookRules.slotName(slot)}\t" + "%06X".format(SceneBook.slotRgb(slot)) }).joinToString("\n")
}
