package org.omarchy.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.omarchy.music.Music

internal fun Long.col() = Color(this)
internal fun Color.long(): Long = toArgb().toLong() and 0xFFFFFFFFL

// ───────────────────────────── In Settings › Personalization ─────────────────────────────

/** The makers' lines: make your own look, layout or visualizer, and change or delete the ones you made. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MakerLines(ui: Ui) {
    InfoRow("Make your own", "Looks, themes, layouts and visualizers of your own, kept with your settings (backups and Sync carry them).\n\n" +
        "What you make is in its own menu (Look, Layout, the visualizer menus, Wrapped's Style, the Lyrics card's Style): hold it or tap its \u22EF " +
        "(right-click on the PC) to edit, favourite or delete it.\n\n" +
        "Colours: above every colour in these makers is a small paintbrush. Choose preset opens the colour library (Colours, Blends and Custom); " +
        "Save preset keeps that colour under Custom, where every colour list has it. New colour makes one from scratch. A blend stays a blend " +
        "where there is room for several colours (a visualizer, a background's fade, Wrapped's slides); where there is room for one, its main colour is used.\n\n" +
        "Ready-made ones can be edited too: Edit in a ready-made choice's ⋯ opens it in its maker. Saved, your edit takes its place in the lists " +
        "(and in the presets that use it); delete yours and the ready-made one is back.\n\n" +
        "Copy to… (a preset's, lyrics card's, Wrapped style's or scene's ⋯) copies it to another kind: a preset, a scene for a colour or an energy, " +
        "a lyrics card, a Wrapped style or a sound clip's style.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill("New look") { ui.makerEdit = null; ui.sheet = "lookmaker" }
        Pill("New layout") { ui.makerEdit = null; ui.sheet = "layoutmaker" }
        Pill("New theme") { ui.makerEdit = null; ui.sheet = "thememaker" }
        Pill("New visualizer") { ui.makerEdit = null; ui.sheet = "vismaker" }
        Pill("New Wrapped") { ui.makerEdit = null; ui.sheet = "wrapmaker" }
        Pill("New lyrics card") { ui.makerEdit = null; ui.sheet = "cardmaker" }
        Pill("New colour") { ui.makerEdit = null; ui.sheet = "colourmaker" }
    }
    // Share: anything from these menus as a code (ShareCodes), and a code pasted here
    var pasted by remember { mutableStateOf("") }
    InfoRow("Share", "Anything in these menus can go to someone (or to your other device) as a code, one line of text. To get a code: open a menu " +
        "(Look, Theme, Layout, Effects, a visualizer menu, Wrapped style, Lyrics card style, Presets), hold a choice or tap its \u22EF (right-click on " +
        "the PC) and tap Copy code. For several at once: Select several, tick them, Copy codes. A preset goes whole, with the look, layout, " +
        "visualizers and the rest it uses. To use a code someone sent: paste it under Share and tap Add. A code holds only those choices, nothing about you.")
    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Pill("Copy everything on now", quiet = true) { ShareCodes.copySetup() }
        Pill("Copy my effects", quiet = true) { ShareCodes.copyEffects() }
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f)) { Field(pasted, "Paste a code (RadonShare:…)") { pasted = it } }
        Pill("Add") {
            val did = ShareCodes.add(pasted)
            if (did == null) Music.toast("That isn't a share code: one starts with RadonShare: (copy all of it)") else { pasted = ""; Music.toast(did) }
        }
    }
}
