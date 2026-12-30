package org.omarchy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import org.omarchy.music.Eq
import org.omarchy.music.Music
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch

// The EQ's sheet: its faders, presets, the ones for each output, and the headphone finder.

/** The DAC's own EQ (the presets set up in FiiO Control, kept in the DAC): on or off, and which preset, switched from
 *  here; shown while a DAC the app can switch is plugged in (a FiiO KA17). */
@Composable
internal fun DacEqRow() {
    val D = org.omarchy.music.DacPeq
    LaunchedEffect(Unit) { D.refresh() }
    val dac = D.dac ?: return
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(R.card).background(C.card).border(1.dp, C.line, R.card)
        .padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text("$dac's own EQ", style = T.body)
                Text(when {
                    !D.allowed -> "Allow the app to use the DAC, and its EQ presets (set up in FiiO Control) can be switched here"
                    D.busy -> "Switching…"
                    D.preset == null -> "Its PEQ presets, from FiiO Control: turn it off for speakers, say"
                    D.preset == D.OFF -> "Off: the DAC plays without its EQ"
                    else -> "On: ${D.name(D.preset)}"
                }, style = T.sub)
            }
            if (!D.allowed) Pill("Allow") { D.ask() }
            else Switch(D.preset != null && D.preset != D.OFF, { D.turn(it) }, enabled = !D.busy, colors = swColors())
        }
        if (D.allowed) Box(Modifier.padding(top = 6.dp)) {
            var open by remember { mutableStateOf(false) }
            Chip("Preset: ${D.name(D.preset)} ▾", false) { if (!D.busy) open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                (listOf(D.OFF to "Off (no EQ)") + D.PRESETS).forEach { (id, n) ->
                    androidx.compose.material3.DropdownMenuItem({ Text(if (id == D.preset) "$n ✓" else n, style = T.body) }, { open = false; D.choose(id) })
                }
            }
        }
        if (D.note.isNotEmpty()) Text(D.note, style = T.sub.copy(color = C.red), modifier = Modifier.padding(top = 4.dp))
    }
}

/** The equalizer: each output (the speaker, headphones, your car, earbuds, USB) has its own, used as soon
 *  as the sound goes there; 3, 5, 10, 15 or 31 bands; a correction for your headphones; bass and treble. */
@Composable
internal fun EqSheet(ui: Ui) {
    val eq = Music.eq
    var tones by remember { mutableStateOf(false) }
    var outs by remember { mutableStateOf(false) }
    // Compact: the bands fill the screen, every one in view at once; the rest is one row.
    var compact by remember { mutableStateOf(false) }
    val screenH = screenHeightDp()
    FullScreen("Equalizer", { ui.sheet = null }, actions = {
        Chip("Compact", compact) { compact = !compact }
        Spacer(Modifier.width(6.dp))
        Switch(eq.on, { Music.setEqOn(it) }, colors = swColors())
    }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
          DacEqRow()
          if (compact) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    var counts by remember { mutableStateOf(false) }
                    Chip("${eq.count} bands ▾", true) { counts = true }
                    androidx.compose.material3.DropdownMenu(counts, { counts = false }, containerColor = C.light) {
                        org.omarchy.music.Eq.COUNTS.forEach { n ->
                            androidx.compose.material3.DropdownMenuItem({ Text("$n bands", style = T.body) }, { counts = false; Music.setEqCount(n) })
                        }
                    }
                }
                Box {
                    var presets by remember { mutableStateOf(false) }
                    Chip("${Eq.presets(eq)[eq.preset]?.first ?: "Custom"} ▾", false) { presets = true }
                    androidx.compose.material3.DropdownMenu(presets, { presets = false }, containerColor = C.light) {
                        Eq.presets(eq).forEach { (k, v) ->
                            androidx.compose.material3.DropdownMenuItem({ Text(v.first, style = T.body) }, { presets = false; Music.setEqPreset(k) })
                        }
                    }
                }
                Box {
                    var phones by remember { mutableStateOf(false) }
                    Chip("${Eq.headphones(eq)[eq.headphones]?.first ?: "None"} ▾", false) { phones = true }
                    androidx.compose.material3.DropdownMenu(phones, { phones = false }, containerColor = C.light) {
                        Eq.headphones(eq).forEach { (k, v) ->
                            androidx.compose.material3.DropdownMenuItem({ Text(v.first, style = T.body) }, { phones = false; Music.setEqHeadphones(k) })
                        }
                    }
                }
            }
            OutputPresets(ui, eq)
            val freqs = Eq.bandsFor(eq.count)
            val rowH = ((screenH - 150) / freqs.size).coerceIn(18, 48).dp
            freqs.forEachIndexed { i, hz ->
                val g = eq.bands.getOrElse(i) { 0.0 }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(rowH)) {
                    Text(Eq.label(hz), style = T.time, modifier = Modifier.width(40.dp))
                    Slider(g.toFloat(), { Music.setEqBand(i, it.toDouble()) }, valueRange = -12f..12f,
                        colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                        modifier = Modifier.weight(1f))
                    Text(Eq.fmtDb(g), style = T.time, modifier = Modifier.width(40.dp).clickable { Music.setEqBand(i, 0.0) })
                }
            }
          } else {
            if (Music.bitPerfect) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(R.card).background(C.card)
                .border(1.dp, C.red, R.card).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (Music.bpTones) "Bit-perfect is on: only Bass and Treble (under Bass and treble) are heard, the rest of the " +
                    "equalizer and each song's volume are bypassed. With both at 0 dB the DAC gets the music untouched."
                    else "Bit-perfect is on, so the equalizer and each song's volume are bypassed and your DAC gets " +
                    "the music untouched. Switch bit-perfect off to hear the settings here.", style = T.sub, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Pill("Turn off", quiet = true) { Music.chooseBitPerfect(false) }
            }
            if (Music.bitPerfect) Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Bass and Treble with bit-perfect", style = T.body)
                    Text("Just the two tone controls, on the samples as they go to the DAC (not bit-perfect while either isn't 0 dB)", style = T.sub)
                }
                androidx.compose.material3.Switch(Music.bpTones, { Music.chooseBpTones(it) },
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = C.accent))
            }
            // The output these settings are for.
            val key = eq.output.ifEmpty { Music.outputNow.key }
            val label = eq.outputs[key]?.label?.ifEmpty { null } ?: if (key == Music.outputNow.key) Music.outputNow.label else Music.outLabel(key)
            Box {
                Row(Modifier.fillMaxWidth().clip(R.card).background(C.card).border(1.dp, C.line, R.card).clickable { outs = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(outIcon(org.omarchy.music.Outputs.kindOf(key)), C.accent, 22.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(label, style = T.title.copy(color = C.accent), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (!eq.perOutput) "One equalizer for every output: these settings are used wherever the sound goes"
                            else if (key == Music.outputNow.key) "Playing through this now: changes are heard straight away"
                            else "Not playing through this now: these settings switch in when the sound goes here", style = T.sub)
                    }
                    Icon(Ico.DOWN, C.muted, 16.dp)
                }
                androidx.compose.material3.DropdownMenu(outs, { outs = false }, containerColor = C.light) {
                    val known = (eq.outputs.keys + Music.outputNow.key + "speaker" + (if (onPhone) listOf(Music.CAR) else emptyList())).distinct()
                    known.forEach { k ->
                        val l = eq.outputs[k]?.label?.ifEmpty { null } ?: if (k == Music.outputNow.key) Music.outputNow.label
                            else Music.outLabel(k)
                        androidx.compose.material3.DropdownMenuItem(
                            leadingIcon = { Icon(outIcon(org.omarchy.music.Outputs.kindOf(k)), if (k == key) C.accent else C.muted, 20.dp) },
                            text = { Text(l + if (k == Music.outputNow.key) "  · now" else "", style = T.body.copy(color = if (k == key) C.accent else C.fg)) },
                            onClick = { outs = false; Music.editEqOutput(k) },
                            trailingIcon = if (k != key && k != Music.outputNow.key && k != "speaker" && k != Music.CAR) ({
                                IconButton(Ico.CLOSE, C.muted, 14.dp, 6.dp, desc = "Forget") { Music.forgetEqOutput(k) }
                            }) else null)
                    }
                }
            }
            OutputPresets(ui, eq)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("A separate equalizer for each output (speaker, headphones, earbuds, car…), switched in by itself when the sound goes there", style = T.sub, modifier = Modifier.weight(1f))
                Switch(eq.perOutput, { Music.setEqPerOutput(it) }, colors = swColors())
            }
            // How many bands, and bass & treble.
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    var counts by remember { mutableStateOf(false) }
                    Row(Modifier.clip(R.pill).border(1.dp, C.accent.copy(alpha = 0.5f), R.pill).clickable { counts = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ico.EQ, C.accent, 18.dp)
                        Text("  ${eq.count} bands", style = T.tab.copy(color = C.accent))
                    }
                    androidx.compose.material3.DropdownMenu(counts, { counts = false }, containerColor = C.light) {
                        org.omarchy.music.Eq.COUNTS.forEach { n ->
                            androidx.compose.material3.DropdownMenuItem({ Text("$n bands", style = T.body.copy(color = if (n == eq.count) C.accent else C.fg)) },
                                { counts = false; Music.setEqCount(n) })
                        }
                    }
                }
                Chip("Bass and treble", tones) { tones = !tones }
            }
            if (tones) listOf("bass" to "Bass", "treble" to "Treble").forEach { (k, l) ->
                val g = if (k == "bass") eq.bass else eq.treble
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Text(l, style = T.sub, modifier = Modifier.width(60.dp))
                    Slider(g.toFloat(), { Music.setEqTone(k, it.toDouble()) }, valueRange = -12f..12f,
                        colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                        modifier = Modifier.weight(1f))
                    Text(Eq.fmtDb(g), style = T.time, modifier = Modifier.width(44.dp).clickable { Music.setEqTone(k, 0.0) })
                }
            }
            BoostFader(eq)
            Text("Sound", style = T.section, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            ChipRow(Eq.presets(eq).map { (k, v) -> k to v.first }, eq.preset) { Music.setEqPreset(it) }
            PresetTools(ui, eq)
            // The bands: one line each (31 fit this way), the frequency, the slider, the gain.
            val freqs = Eq.bandsFor(eq.count)
            Column(Modifier.padding(top = 10.dp).clip(R.card).background(C.cardAt(if (C.isLight) 1f else 0.6f)).padding(vertical = 6.dp)) {
                freqs.forEachIndexed { i, hz ->
                    val g = eq.bands.getOrElse(i) { 0.0 }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp).height(if (eq.count > 15) 34.dp else 42.dp)) {
                        Text(Eq.label(hz), style = T.time, modifier = Modifier.width(44.dp))
                        Slider(g.toFloat(), { Music.setEqBand(i, it.toDouble()) }, valueRange = -12f..12f,
                            colors = SliderDefaults.colors(thumbColor = C.accent, activeTrackColor = C.accent, inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                            modifier = Modifier.weight(1f))
                        Text(Eq.fmtDb(g), style = T.time, modifier = Modifier.width(44.dp).clickable { Music.setEqBand(i, 0.0) })
                    }
                }
            }
            Text("Headphones correction", style = T.section, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            ChipRow(Eq.headphones(eq).map { (k, v) -> k to v.first }, eq.headphones) { Music.setEqHeadphones(it) }
            AutoEqFinder()
            Text("On headphones, and between songs", style = T.section, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            TransitionSwitches()
            // Settings › Sound quality's switches too, so every sound option is here as well (Now playing's speaker opens this)
            Text("Sound quality", style = T.section, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
            SoundQuality(ui)
            Text(if (eq.on) "Pre-gain ${Eq.fmtDb(Eq.preamp(Eq.filters(eq)))} dB: the level is lowered this much by itself, so the EQ's boosts don't clip."
                else "The equalizer is off, so the music plays untouched. Switch it on at the top to hear your settings.",
                style = T.sub, modifier = Modifier.padding(top = 8.dp))
          }
        }
    }
}

/** Boost: a fader from normal (the bottom) to 12 dB louder, on everything, for this output. A line marks how far it
 *  goes cleanly (the EQ's own pre-cut back, and a little the limiter does unheard); above it the limiter squashes peaks. */
@Composable
private fun BoostFader(eq: org.omarchy.music.EqSettings) {
    val clean = Eq.boostClean(eq)
    val b = eq.boost
    val over = b > clean
    val red = MONO_RED
    Text("Boost", style = T.section, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        val h = 170.dp
        val inset = 10.dp   // the thumb's room at each end
        Box(Modifier.width(56.dp).height(h)) {
            Slider(b.toFloat(), { Music.setEqBoost(it.toDouble()) }, valueRange = 0f..Eq.BOOST_MAX.toFloat(),
                colors = SliderDefaults.colors(thumbColor = if (over) red else C.accent, activeTrackColor = if (over) red else C.accent,
                    inactiveTrackColor = C.fg.copy(alpha = 0.1f)),
                modifier = Modifier.align(Alignment.Center).requiredWidth(h).graphicsLayer { rotationZ = -90f })
            // the clean line, across the fader
            val y = inset + (h - inset * 2) * (1f - (clean / Eq.BOOST_MAX).toFloat())
            Box(Modifier.offset(y = y - 1.dp).fillMaxWidth().height(2.dp).background(red.copy(alpha = 0.8f)))
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(if (b == 0.0) "Off: normal volume" else "+${"%.1f".format(b).removeSuffix(".0")} dB louder",
                style = T.title.copy(color = if (over) red else C.fg))
            Text(when {
                b == 0.0 -> "Makes everything you play louder, up to 12 dB, for quiet headphones, and only on this " +
                    "output. It stays clean up to the red line (+${"%.1f".format(clean).removeSuffix(".0")} dB here); past it, a " +
                    "limiter squashes the peaks so they don't distort"
                over -> "Past the red line: a limiter is squashing the loudest peaks so they don't distort. Fine " +
                    "for noisy places; for the best sound stay at or under +${"%.1f".format(clean).removeSuffix(".0")} dB"
                else -> "Clean: you're under the red line (+${"%.1f".format(clean).removeSuffix(".0")} dB here, " +
                    "and higher when the EQ turns things down), so nothing is squashed"
            }, style = T.sub)
            if (b > 0) Pill("Off", quiet = true) { Music.setEqBoost(0.0) }
        }
    }
    // Dual volume: the Boost and a song's own volume (Volume…) together, or the song's own alone
    var dual by remember { mutableStateOf(Music.dualVolume()) }
    val ownNow = Music.current()?.let { Music.gainNow(it) != 0.0 } == true
    Line("Dual volume", if (!dual && ownNow && b > 0) "The song playing has its own volume, so the Boost is left out now" else "",
        dual) {
        Switch(dual, { dual = it; Music.setDualVolume(it) }, colors = swColors())
    }
}

private fun outIcon(kind: String) = when (kind) {
    "speaker" -> Ico.VIS; "wired" -> Ico.HEADPHONES; "usb" -> Ico.DOWNLOAD; "car" -> Ico.CAR; else -> Ico.BLUETOOTH
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(items: List<Pair<String, String>>, on: String, pick: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (k, l) -> Chip(l, k == on) { pick(k) } }
    }
}

/** Your own Sound presets: Save as preset… (the bands as they are now), Save over the one of yours the bands were
 *  changed from, Rename and Delete for one of yours that's picked, Import (a GraphicEQ or parametric file), Export
 *  (the Sound as a GraphicEQ file). */
@Composable
private fun PresetTools(ui: Ui, eq: org.omarchy.music.EqSettings) {
    var naming by remember { mutableStateOf<String?>(null) }
    val importer = rememberOpenFile { uri -> if (uri != null) Music.importPresetFile(uri) }
    val exporter = rememberSaveFile("text/plain") { uri -> if (uri != null) Music.exportPreset(uri) }
    val label = org.omarchy.music.Eq.presets(eq)[eq.preset]?.first ?: "Sound"
    // The preset of yours these bands were changed from (pick one of yours, move the bands): Save over puts them in it
    val from = eq.myPresets[eq.soundFrom]?.takeIf { eq.preset == "custom" }
    Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (from != null) Pill("Save over “${from.name}”") { Music.overwritePreset() }
        Pill("Save as Sound preset…", quiet = true) { naming = if (eq.preset == "custom" || eq.preset.startsWith("my:")) "" else "$label (mine)" }
        if (eq.preset.startsWith("my:")) Pill("Rename “$label”", quiet = true) {
            ui.askName = Triple("Rename your preset", label) { n -> Music.renamePreset(eq.preset, n) } }
        Pill("Import", quiet = true) { importer.launch(arrayOf("text/*", "application/octet-stream")) }
        Pill("Export", quiet = true) { exporter.launch("${label.replace(Regex("[^\\w .()-]"), "")} GraphicEQ.txt") }
        if (eq.preset.startsWith("my:")) Pill("Delete “$label”", quiet = true) { ui.confirm = "Delete your preset “$label”?" to { Music.deletePreset(eq.preset) } }
    }
    if (eq.preset.startsWith("my:")) Text("To change “$label”, move the bands, then Save over “$label”.", style = T.sub, modifier = Modifier.padding(top = 4.dp))
    naming?.let { start ->
        var name by remember { mutableStateOf(start) }
        AlertDialog(onDismissRequest = { naming = null }, containerColor = C.light,
            title = { Text("Save as a Sound preset", style = T.title) },
            text = { Column {
                Text("The bands as they are now, kept among your Sound presets (in your backups too).", style = T.sub)
                Spacer(Modifier.height(8.dp))
                Field(name, "Its name") { name = it }
            } },
            confirmButton = { TextButton({ naming = null; Music.savePreset(name) }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ naming = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** The presets of the output being set (picked at the top of the Equalizer): a drop-down under its name with each one
 *  (tap: use it; ✎ edit its name and whether it's the default, or put it on to change its sound; ★ its default,
 *  switched in each time the sound goes to it; × delete), Save over (the one these settings were put on from, once
 *  they're changed) and Save as preset… (a name, and whether it's the default). Each one keeps the output's whole EQ.
 *  Synced and in your backups. */
@Composable
private fun OutputPresets(ui: Ui, eq: org.omarchy.music.EqSettings) {
    if (!eq.perOutput) return
    val key = eq.output.ifEmpty { Music.outputNow.key }
    val label = eq.outputs[key]?.label?.ifEmpty { null } ?: if (key == Music.outputNow.key) Music.outputNow.label else Music.outLabel(key)
    val list = Music.eqPresetsFor(key)
    val default = eq.outputDefaults[key]
    // The preset these settings are now, if they're one of them unchanged
    val now = list.firstOrNull { it.second.eq.sameAs(eq.toOutput("")) }
    var open by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    // The preset these settings were put on from (or last saved as), now changed: Save over puts them in it
    val from = if (now == null) eq.outputFrom[key]?.let { k -> list.firstOrNull { it.first == k } } else null
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Chip("$label: ${now?.second?.name ?: if (list.isEmpty()) "no presets yet" else "presets"} ▾", now != null) { open = true }
            androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = C.light) {
                if (list.isEmpty()) androidx.compose.material3.DropdownMenuItem(
                    { Text("No presets for $label yet: set it as you like it, then Save as preset…", style = T.sub) }, {}, enabled = false)
                list.forEach { (k, p) ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(p.name + if (k == default) "  · default" else "", style = T.body.copy(color = if (k == now?.first) C.accent else C.fg)) },
                        onClick = { open = false; Music.useOutputPreset(k) },
                        trailingIcon = { Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (k == default) "★" else "☆", style = T.title.copy(color = if (k == default) C.accent else C.muted),
                                modifier = Modifier.clip(R.pill).clickable { Music.setOutputDefault(key, if (k == default) null else k) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp))
                            Text("✎", style = T.title.copy(color = C.muted), modifier = Modifier.clip(R.pill)
                                .clickable { open = false; editing = k }.padding(horizontal = 8.dp, vertical = 4.dp))
                            Text("×", style = T.title.copy(color = C.muted), modifier = Modifier.clip(R.pill)
                                .clickable { open = false; ui.confirm = "Delete the preset “${p.name}” of $label?" to { Music.deleteOutputPreset(k) } }
                                .padding(horizontal = 8.dp, vertical = 4.dp))
                        } })
                }
            }
        }
        if (from != null) Pill("Save over “${from.second.name}”") { Music.overwriteOutputPreset(from.first) }
        Pill("Save as preset…", quiet = true) { naming = now?.second?.name ?: "" }
    }
    if (default != null) Text("${list.firstOrNull { it.first == default }?.second?.name ?: "Its default"} is switched in each time the sound goes to $label (★ in the list to change it)",
        style = T.sub, modifier = Modifier.padding(top = 4.dp))
    naming?.let { start ->
        var name by remember { mutableStateOf(start) }
        var asDefault by remember { mutableStateOf(default == null) }
        AlertDialog(onDismissRequest = { naming = null }, containerColor = C.light,
            title = { Text("Save as a preset of $label", style = T.title) },
            text = { Column {
                Text("$label's equalizer as it is now (Sound, bands, correction, bass and treble, Boost), kept in its list. " +
                    (if (org.omarchy.music.SyncRules.portableOutput(key)) "Synced to your other device and in your backups."
                    else "In your backups (this $DEVICE's own output, so it isn't synced)."), style = T.sub)
                Spacer(Modifier.height(8.dp))
                Field(name, "Its name") { name = it }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Default: switched in each time the sound goes to $label", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(asDefault, { asDefault = it }, colors = swColors())
                }
            } },
            confirmButton = { TextButton({ if (name.isNotBlank()) { naming = null; Music.saveOutputPreset(name, asDefault) } }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ naming = null }) { Text("Cancel", color = C.muted) } })
    }
    editing?.let { k ->
        val p = list.firstOrNull { it.first == k }?.second ?: run { editing = null; return@let }
        var name by remember(k) { mutableStateOf(p.name) }
        var asDefault by remember(k) { mutableStateOf(default == k) }
        AlertDialog(onDismissRequest = { editing = null }, containerColor = C.light,
            title = { Text("Edit “${p.name}”", style = T.title) },
            text = { Column {
                Field(name, "Its name") { name = it }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Default: switched in each time the sound goes to $label", style = T.sub, modifier = Modifier.weight(1f))
                    Switch(asDefault, { asDefault = it }, colors = swColors())
                }
                Text("To change its sound: put it on, set the equalizer as you like it, then tap Save over “${p.name}”.",
                    style = T.sub, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.padding(top = 6.dp)) {
                    Pill("Put it on to change its sound", quiet = true) {
                        Music.editOutputPreset(k, name, asDefault); Music.useOutputPreset(k); editing = null }
                }
            } },
            confirmButton = { TextButton({ if (name.isNotBlank()) { editing = null; Music.editOutputPreset(k, name, asDefault) } }) { Text("Save", color = C.accent) } },
            dismissButton = { TextButton({ editing = null }) { Text("Cancel", color = C.muted) } })
    }
}

/** Auto EQ: find any headphones in AutoEq's results as you type, or Detect the ones connected;
 *  their correction is added to Headphones and used (and comes back whenever they connect). */
@Composable
private fun AutoEqFinder() {
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<org.omarchy.music.AutoEq.Entry>>(emptyList()) }
    var note by remember { mutableStateOf("") }
    val api = Music.apiKeys["autoeq_api"].orEmpty()
    LaunchedEffect(q) {
        if (q.trim().length < 2) { found = emptyList(); note = ""; return@LaunchedEffect }
        kotlinx.coroutines.delay(300)
        Music.bg({ if (api.isNotEmpty()) org.omarchy.music.AutoEq.apiSearch(api, q) else org.omarchy.music.AutoEq.search(org.omarchy.music.AutoEq.index(Music.ctx), q) }) { r, err ->
            found = r ?: emptyList()
            note = if (err != null) "AutoEq couldn't be reached: ${err.message?.take(80)}" else if (found.isEmpty()) "Nothing in AutoEq by that name" else ""
        }
    }
    val importer = rememberOpenFile { uri -> if (uri != null) Music.importEqFile(uri) }
    val exporter = rememberSaveFile("text/plain") { uri -> if (uri != null) Music.exportCorrection(uri) }
    Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // Collect: every source AutoEq has for the headphones connected (or the ones typed), all added to compare
        Pill("Collect all sources", quiet = true) {
            val dev = q.trim().ifEmpty { org.omarchy.music.AutoEq.output(Music.ctx) }
            if (dev.isEmpty()) { note = "Connect your headphones, or type their name, then Collect"; return@Pill }
            note = "Collecting every correction for $dev…"
            Music.collectCorrections(dev) { n -> note = if (n == 0) "AutoEq has nothing for $dev" else ""; if (n > 0) q = "" }
        }
        Pill("Export", quiet = true) {
            val name = org.omarchy.music.Eq.headphones(Music.eq)[Music.eq.headphones]?.first ?: "Correction"
            exporter.launch("${name.replace(Regex("[^\\w .()-]"), "")} ParametricEQ.txt")
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Box(Modifier.weight(1f)) { Field(q, "Auto EQ: find your headphones") { q = it } }
        Spacer(Modifier.width(6.dp))
        Pill("Import", quiet = true) { importer.launch(arrayOf("text/*", "application/octet-stream")) }
        Spacer(Modifier.width(6.dp))
        Pill("Detect", quiet = true) {
            val dev = org.omarchy.music.AutoEq.output(Music.ctx)
            if (dev.isEmpty()) { note = "No headphones connected"; return@Pill }
            note = "Looking…"
            Music.bg({ org.omarchy.music.AutoEq.matchDevice(listOf(dev), org.omarchy.music.AutoEq.index(Music.ctx)) }) { m, err ->
                found = listOfNotNull(m)
                note = when {
                    err != null -> "AutoEq couldn't be reached: ${err.message?.take(80)}"
                    m != null -> "$dev is connected: AutoEq has"
                    else -> "$dev is connected: AutoEq has nothing by that name. Look yours up."
                }
            }
        }
    }
    if (note.isNotEmpty()) Text(note, style = T.sub, modifier = Modifier.padding(top = 4.dp))
    found.take(8).forEach { e ->
        Text("${e.name} · ${e.source}", style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable {
                note = "Getting ${e.name}…"
                Music.bg({ org.omarchy.music.AutoEq.profile(e, api) }) { f, err ->
                    if (f != null) { found = emptyList(); note = ""; q = ""; Music.addAutoEq(e, f) }
                    else note = "Couldn't get it: ${err?.message?.take(80)}"
                }
            }.padding(vertical = 8.dp))
    }
}
