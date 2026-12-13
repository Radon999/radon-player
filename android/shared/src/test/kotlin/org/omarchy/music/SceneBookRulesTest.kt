package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneBookRulesTest {
    @org.junit.Test fun aNewSceneStartsFromTheOneYouPick() {
        val S = SceneBookRules
        val red = 0
        val names = CoverSceneRules.GROUPS[red].map { it.name }
        val first = S.blank(red, emptyList())
        val mine = listOf(first.copy(name = "Bonfire"), S.editOf(names[1], emptyList())!!.copy(id = "s9"), S.blank(3, emptyList()).copy(id = "s7", name = "Elsewhere"))
        val bases = S.bases(red, mine)
        org.junit.Assert.assertEquals("the colour's five, then yours for it", names + listOf("Bonfire (yours)", names[1] + " (your edited one)"), bases.map { it.second })
        // picked: a new scene with that one's parts, no name yet, a scene of its own
        val d = CoverSceneRules.GROUPS[red][2]
        val made = S.from(S.defaultKey(d.name), red, mine)
        org.junit.Assert.assertEquals(listOf(d.fx, d.vis, d.bottom), listOf(made.fx, made.vis, made.bottom))
        org.junit.Assert.assertEquals("", made.name); org.junit.Assert.assertEquals("", made.base); org.junit.Assert.assertEquals(red, made.slot)
        org.junit.Assert.assertTrue(mine.none { it.id == made.id })
        val own = S.from(mine[0].key, red, mine)
        org.junit.Assert.assertEquals(mine[0].fx, own.fx); org.junit.Assert.assertTrue(own.id != mine[0].id)
        org.junit.Assert.assertEquals("one that is gone: the colour's first", first.fx, S.from("c:nothing", red, mine).fx)
    }

    private val R = SceneBookRules
    private val red = 0xD8201C
    private val RED = 5
    private fun mine(id: String, name: String, slot: Int = RED, base: String = "") = SceneBookRules.Mine(id, slot, name, listOf("embers", "rain"), "vortex", "flames", base = base)

    @Test fun seventeenColoursEachTheColourItSays() {
        assertEquals(17, R.COLOURS.size)
        R.COLOURS.forEachIndexed { i, (name, rgb) -> assertEquals(name, i, CoverSceneRules.slot(rgb)) }
        assertEquals(RED, CoverSceneRules.slot(red))
        assertNull(CoverSceneRules.slot(null))
    }

    @Test fun keptAsTextAndReadBack() {
        val list = listOf(mine("s1", "Bonfire"), mine("s2", "Embers", base = "Embers").copy(stars = true), SceneBookRules.Mine("s3", 0, "Tab\there", emptyList(), "ring", "bars"))
        val back = R.parse(R.write(list))
        assertEquals(list.map { it.copy(name = it.name.replace('\t', ' ')) }, back)
        assertTrue(R.parse("").isEmpty())
        assertTrue("a line that isn't a scene is left out", R.parse("junk\nx\t99\tname\tfx\tvis\tbottom").isEmpty())
        assertEquals(setOf("Embers", "Rain"), R.lines(R.writeLines(linkedSetOf("Embers", "Rain"))))
    }

    @Test fun theRotationIsTheReadyMadeOnesStillInAndYours() {
        val names = { m: List<SceneBookRules.Mine>, out: Set<String> -> R.rotation(RED, m, out).map { it.name } }
        assertEquals(listOf("Embers", "Volcano", "Ruby", "Fire dance", "Red planet", "Magma", "Opening night", "Blood moon", "Candlelight", "Red silk", "Lava flow", "Red canyon", "Shrine gate", "Red lanterns", "Poppy field", "Rock show", "Rose garden", "Hearth", "Fire festival", "Cherry cola"), names(emptyList(), emptySet()))
        assertEquals("one taken out", listOf("Embers", "Ruby", "Fire dance", "Red planet", "Magma", "Opening night", "Blood moon", "Candlelight", "Red silk", "Lava flow", "Red canyon", "Shrine gate", "Red lanterns", "Poppy field", "Rock show", "Rose garden", "Hearth", "Fire festival", "Cherry cola"), names(emptyList(), setOf("Volcano")))
        assertEquals("one of yours added", 21, names(listOf(mine("s1", "Bonfire")), emptySet()).size)
        assertEquals("another colour's isn't", 20, names(listOf(mine("s1", "Bonfire", slot = 13)), emptySet()).size)
        val edited = listOf(mine("s2", "Embers", base = "Embers"))
        assertEquals("an edited one stands in for the ready-made one", 20, names(edited, emptySet()).size)
        assertEquals(1, R.rotation(RED, edited, emptySet()).count { it.name == "Embers" && it.fx == listOf("embers", "rain") })
        val all = setOf("Embers", "Volcano", "Ruby", "Fire dance", "Red planet", "Magma", "Opening night", "Blood moon", "Candlelight", "Red silk", "Lava flow", "Red canyon", "Shrine gate", "Red lanterns", "Poppy field", "Rock show", "Rose garden", "Hearth", "Fire festival", "Cherry cola")
        assertEquals("all taken out and none of yours: the ready-made ones all the same", 20, names(emptyList(), all).size)
        assertEquals("all taken out but one of yours: only yours", listOf("Bonfire"), names(listOf(mine("s1", "Bonfire")), all))
    }

    @Test fun pickedByChanceFromTheRotationNeverTheSameTwice() {
        val rnd = kotlin.random.Random(3)
        val out = setOf("Volcano", "Ruby", "Lava flow", "Red canyon", "Shrine gate", "Red lanterns", "Poppy field", "Rock show", "Rose garden", "Hearth", "Fire festival", "Cherry cola")
        val m = listOf(mine("s1", "Bonfire"))
        val seen = HashSet<String>(); var last: CoverSceneRules.Scene? = null
        repeat(300) { val s = R.pick(red, m, out, last, rnd)!!; assertTrue(s != last); seen += s.name; last = s }
        assertEquals(setOf("Embers", "Fire dance", "Red planet", "Magma", "Opening night", "Blood moon", "Candlelight", "Red silk", "Bonfire"), seen)
        val only = R.pick(red, m, setOf("Embers", "Volcano", "Ruby", "Fire dance", "Red planet", "Magma", "Opening night", "Blood moon", "Candlelight", "Red silk", "Lava flow", "Red canyon", "Shrine gate", "Red lanterns", "Poppy field", "Rock show", "Rose garden", "Hearth", "Fire festival", "Cherry cola"), m[0].scene, rnd)
        assertEquals("only one left: it comes again", "Bonfire", only!!.name)
        assertNull(R.pick(null, m, out, null, rnd))
    }

    @Test fun editingAReadyMadeOneMakesACopyAndDeletingItBringsTheReadyMadeBack() {
        val copy = R.editOf("Embers", emptyList())!!
        assertEquals("Embers", copy.base); assertEquals(RED, copy.slot); assertEquals(CoverSceneRules.BY_HUE[0][0].fx, copy.fx)
        val list = R.saved(emptyList(), copy.copy(fx = listOf("snow")))
        assertTrue(!R.inRotation("Embers", list, emptySet()))
        assertEquals("editing it again opens the copy you have", list[0], R.editOf("Embers", list))
        val (after, favs) = R.deleted(list, linkedSetOf(copy.key, "d:Rain"), copy.id)
        assertTrue(after.isEmpty()); assertEquals(setOf("d:Rain"), favs)
        assertTrue("the ready-made one is back", R.inRotation("Embers", after, emptySet()))
        assertNull(R.editOf("No such scene", emptyList()))
        assertEquals("saved in its place", listOf("B"), R.saved(listOf(mine("s1", "A")), mine("s1", "B")).map { it.name })
        assertEquals("s2", R.newId(listOf(mine("s1", "A"))))
        assertTrue(R.problem(mine("s1", " ")).isNotEmpty()); assertEquals("", R.problem(mine("s1", "A")))
        assertEquals("", R.blank(RED, emptyList()).name)
    }

    @Test fun theMenuHasEveryReadyMadeSceneAlwaysAndYoursInTheirSections() {
        val m = listOf(mine("s1", "Bonfire"), mine("s2", "Embers", base = "Embers"))
        val rows = R.rows(m, setOf("Volcano"), linkedSetOf("d:Rain", "c:s1", "c:s2", "c:gone"))
        assertEquals("all 322 ready-made ones stay: the one out of the rotation under Off", 321, rows.count { it.section == R.DEFAULT })
        assertEquals(listOf(R.CUSTOM, R.DEFAULT, R.FAVS, R.EDITED, R.OFF), rows.map { it.section }.distinct())
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
        assertEquals("a favourite wears its star in its own section too", "★ Bonfire", rows.first { it.key == "c:s1" }.label); assertEquals("★ Rain", rows.first { it.key == "d:Rain" }.label); assertEquals("Red", rows.first { it.key == "c:s1" }.colour)
        assertEquals("Embers  (off: your edited one is used)", rows.first { it.key == "d:Embers" }.label)
        // (8.1) one out of the rotation: in the Off drop-down only, under its colour, and not in the list it was in
        assertEquals(listOf("Volcano" to "Red"), rows.filter { it.section == R.OFF }.map { it.label to it.colour })
        assertEquals("Ruby", rows.first { it.key == "d:Ruby" }.label)
        assertTrue("seventeen colours under Default scenes, fifteen to twenty in each", rows.filter { it.section == R.DEFAULT }.groupBy { it.colour }.values.map { it.size }.let { it.size == 17 && it.all { n -> n in 14..20 } })
        assertEquals(SceneBookRules.COLOURS.map { it.first }, rows.filter { it.section == R.DEFAULT }.map { it.colour }.distinct())
        assertEquals(listOf("Red" to "★ Bonfire", "Red" to "★ Embers (edited)", "Blue" to "★ Rain"), rows.filter { it.section == R.FAVS }.map { it.colour to it.label })
        assertEquals("★ Embers (edited)", rows.first { it.section == R.EDITED }.label)
        assertEquals("Rain", R.sceneOf("fav:d:Rain", m)!!.first.name)
        assertEquals(listOf("embers", "rain"), R.sceneOf("c:s2", m)!!.first.fx)
        assertNull(R.sceneOf("c:nope", m))
    }

    @Test fun whatEachRowOffers() {
        val m = listOf(mine("s1", "Bonfire"), mine("s2", "Embers", base = "Embers"))
        assertEquals(listOf("Take out of the rotation", "Edit", "★ Favourite"), R.actions("d:Ruby", m, emptySet(), emptySet()))
        assertEquals(listOf("Put back in the rotation", "Edit", "Unfavourite"), R.actions("fav:d:Volcano", m, setOf("Volcano"), setOf("d:Volcano")))
        assertEquals("one you edited: Edit opens your copy", listOf("Edit", "★ Favourite"), R.actions("d:Embers", m, emptySet(), emptySet()))
        assertEquals(listOf("Edit", "Take out of the rotation", "★ Favourite", "Delete"), R.actions("c:s1", m, emptySet(), emptySet()))
        assertEquals("Red covers have 21 scenes to pick from", R.rotationText(5, m, emptySet()))
    }

    @Test fun aSceneCanStartFromScratch() {
        val m = SceneBookRules.scratch(3, emptyList())
        assertEquals(3, m.slot); assertEquals(emptyList<String>(), m.fx); assertEquals(false, m.stars)
        assertEquals("its visualizers are still to pick", "Pick its two visualizers (or None for one)", SceneBookRules.problem(m.copy(name = "Mine")))
        assertEquals("", SceneBookRules.problem(m.copy(name = "Mine", vis = "radar", bottom = "bars")))
    }

    @Test fun severalScenesGoOutOfTheRotationAndComeBackAtOnce() {
        val mineList = listOf(mine("s1", "Bonfire"), mine("s2", "Embers", base = "Embers"))
        // two ready-made ones and a scene of your own go out; an edited one's ready-made scene is left as it is
        val (out, n) = SceneBookRules.outMany(setOf("Noir"), listOf("d:Mist", "fav:d:Gossamer", "c:s1", "d:Embers", "d:Noir", "c:gone"), mineList, true)
        assertEquals(setOf("Noir", "Mist", "Gossamer", "c:s1"), out); assertEquals(3, n)
        val (back, m) = SceneBookRules.outMany(out, listOf("d:Mist", "d:Noir", "d:Glacier", "c:s1"), mineList, false)
        assertEquals(setOf("Gossamer"), back); assertEquals(3, m)
    }

    @Test fun aSceneOfYourOwnCanBeTakenOutOfTheRotationAndKept() {
        val bonfire = mine("s1", "Bonfire")
        val inNow = SceneBookRules.rotation(RED, listOf(bonfire), emptySet())
        assertTrue(bonfire.scene in inNow)
        val outNow = SceneBookRules.rotation(RED, listOf(bonfire), setOf("c:s1"))
        assertTrue("out: it doesn't come up", bonfire.scene !in outNow); assertEquals(inNow.size - 1, outNow.size)
        // it stays in the list, saying so, with Put back in its menu
        assertEquals(SceneBookRules.OFF, SceneBookRules.rows(listOf(bonfire), setOf("c:s1"), emptySet()).first { it.key == "c:s1" }.section)
        assertEquals(listOf("Edit", "Put back in the rotation", "★ Favourite", "Delete"), SceneBookRules.actions("c:s1", listOf(bonfire), setOf("c:s1"), emptySet()))
        assertEquals(listOf("Edit", "Take out of the rotation", "★ Favourite", "Delete"), SceneBookRules.actions("c:s1", listOf(bonfire), emptySet(), emptySet()))
        // deleted: its note goes with it
        assertEquals(setOf("Noir"), SceneBookRules.outWithout(setOf("Noir", "c:s1"), "s1"))
    }

    @Test fun aSceneOfYourOwnMayHaveNoVisualizerInAPlace() {
        val noBottom = mine("s9", "Quiet").copy(bottom = CoverSceneRules.NONE)
        assertEquals("None is a choice made: the scene can be saved", "", SceneBookRules.problem(noBottom))
        assertEquals("vortex", noBottom.scene.middle); assertNull(noBottom.scene.below)
        // only the one round the cover is drawn, and your own bottom style stays set for later
        assertEquals(PresetVisRules.Trio("vortex", false, "slim"), PresetVisRules.join(noBottom.scene.middle, noBottom.scene.below, "slim"))
        val neither = noBottom.copy(vis = CoverSceneRules.NONE).scene
        assertEquals(PresetVisRules.Trio("off", false, "slim"), PresetVisRules.join(neither.middle, neither.below, "slim"))
        // it is written and read back as it is
        assertEquals(CoverSceneRules.NONE, SceneBookRules.parse(SceneBookRules.write(listOf(noBottom))).single().bottom)
    }

    @Test fun energyScenesAreKeptPickedAndListedTheSameWay() {
        val e3 = R.energySlot(3)
        assertTrue(R.isEnergy(e3)); assertTrue(!R.isEnergy(RED)); assertEquals("Energy 3: Gentle", R.slotName(e3)); assertEquals("Red", R.slotName(RED))
        val own = SceneBookRules.Mine("s9", e3, "My calm", listOf("lake@FF112233"), "ring", "glow", visColor = "ice", bg = listOf(0x102030, 0x405060))
        assertEquals("kept as text with its colours", listOf(own), R.parse(R.write(listOf(own))))
        assertEquals(listOf(0x102030, 0x405060), own.scene.bg); assertEquals("ice", own.scene.visColor)
        assertEquals("a colour scene keeps no background of its own", emptyList<Int>(), own.copy(slot = RED).scene.bg)
        assertEquals("the step's five and yours", 6, R.rotation(e3, listOf(own), emptySet()).size)
        assertEquals(listOf("Sailing home", "Meadow walk", "Old harbour", "Reeds at dusk", "Tea house"), R.rotation(e3, emptyList(), emptySet()).map { it.name })
        val rnd = kotlin.random.Random(5); val seen = HashSet<String>(); var last: CoverSceneRules.Scene? = null
        repeat(200) { val sc = R.pickSlot(e3, listOf(own), setOf("Tea house"), last, rnd)!!; assertTrue(sc != last); seen += sc.name; last = sc }
        assertEquals(setOf("Sailing home", "Meadow walk", "Old harbour", "Reeds at dusk", "My calm"), seen)
        // the menu of energy scenes: the fifty under their ten steps, yours of that kind only
        val rows = R.rows(listOf(own, mine("s1", "Bonfire")), emptySet(), linkedSetOf("c:s9"), energy = true)
        assertEquals(46, rows.count { it.section == R.DEFAULT })
        assertEquals((1..10).map { EnergySceneRules.name(it) }, rows.filter { it.section == R.DEFAULT }.map { it.colour }.distinct())
        assertEquals(listOf("★ My calm"), rows.filter { it.section == R.CUSTOM }.map { it.label })
        assertTrue("and the colour menu doesn't show it", R.rows(listOf(own, mine("s1", "Bonfire")), emptySet(), emptySet()).none { it.key == "c:s9" })
        assertEquals(e3, R.sceneOf("d:Tea house", emptyList())!!.second)
        // moved between the kinds: a new scene, the same parts
        val asRed = R.copyTo("c:s9", RED, listOf(own))!!
        assertEquals(RED, asRed.slot); assertEquals(own.fx, asRed.fx); assertTrue(asRed.id != own.id); assertTrue(asRed.bg.isEmpty()); assertEquals("ice", asRed.visColor)
        val asEnergy = R.copyTo("d:Embers", R.energySlot(9), emptyList())!!
        assertEquals("Embers", asEnergy.name); assertEquals("", asEnergy.base); assertEquals(R.energySlot(9), asEnergy.slot)
        assertNull(R.copyTo("c:nope", RED, emptyList()))
        assertEquals("Songs of energy 3 have 6 scenes to pick from", R.rotationText(e3, listOf(own), emptySet()))
    }

    @Test fun anEnergySceneCanBeTakenOutOfTheRotationToo() {
        val e1 = R.energySlot(1)
        val all = R.rotation(e1, emptyList(), emptySet()).map { it.name }
        assertEquals(5, all.size); assertTrue("Quiet shore" in all)
        // taken out: it no longer comes up for a song of that energy, and its menu offers to put it back
        val left = R.rotation(e1, emptyList(), setOf("Quiet shore")).map { it.name }
        assertEquals(all - "Quiet shore", left)
        repeat(40) { assertTrue(R.pickSlot(e1, emptyList(), setOf("Quiet shore"))!!.name != "Quiet shore") }
        assertTrue("Put back in the rotation" in R.actions("d:Quiet shore", emptyList(), setOf("Quiet shore"), emptySet()))
        assertTrue("Take out of the rotation" in R.actions("d:Sundown", emptyList(), setOf("Quiet shore"), emptySet()))
        // every one of a step taken out: the step is never left without a scene
        assertEquals(5, R.rotation(e1, emptyList(), all.toSet()).size)
        // what is out of the rotation, the favourites and the colours you made go to the other device (and so into backups)
        for (k in listOf("cover_scenes_out", "cover_scenes_mine", "my_colours", "fav_vis_colours", "fav_look_colours", "fav_blend_colours", "default_edits"))
            assertTrue(k, SyncRules.prefSyncs(k))
    }

    @Test fun scenesMadeOnBothDevicesAreAllKeptAfterASync() {
        // (8.1) the phone and the PC each made a scene before a sync: the same id, two scenes. Both stay.
        val both = R.write(listOf(mine("s1", "Phone's"))) + "\n" + R.write(listOf(mine("s1", "PC's"), mine("s2", "Another")))
        val got = R.parse(both)
        assertEquals(listOf("Phone's", "PC's", "Another"), got.map { it.name }); assertEquals(3, got.map { it.id }.toSet().size)
        assertEquals("the same line twice is one scene", 1, R.parse(R.write(listOf(mine("s1", "A"))) + "\n" + R.write(listOf(mine("s1", "A")))).size)
        for (k in listOf("cover_scenes_mine", "cover_scenes_out", "cover_scenes_fav", PresetEditRules.PREF)) assertTrue("$k is merged a line at a time", k in SyncRules.LINE_SWITCHES)
        assertTrue("each device does its own once", !SyncRules.prefSyncs(R.DONE_81))
    }

    @Test fun whatWasTakenOutOfTheAppIsTakenOutOfYourScenesToo() {
        val old = SceneBookRules.Mine("s1", RED, "Mine", listOf("beam", "feathers", "steam@ff112233", "rain"), "spectrogram", "handsup")
        val now = R.parse(R.write(listOf(old))).single()
        assertEquals(listOf("lighthouse", "vapour@ff112233", "rain", "crowd"), now.fx)
        assertEquals(CoverSceneRules.NONE, now.vis); assertEquals(CoverSceneRules.NONE, now.bottom)
        assertEquals("the same again", now, R.tidied(now))
    }

    @Test fun yourCopiesOfThePresetsGetTheirChangesToo() {
        fun copy(name: String, fx: List<String>, vis: String = "nova", bottom: String = "towers", base: String = "") = SceneBookRules.Mine("s" + name.length, RED, name, fx, vis, bottom, base = base)
        val got = R.upTo81(listOf(copy("Concert night", listOf("spotlight", "crowd")), copy("Midnight drive", listOf("grid", "sun", "traffic"), bottom = "skyline"),
            copy("Fire mountain", listOf("volcano", "embers")), copy("Island time", listOf("beat-orbs", "beach"), bottom = "wave"),
            copy("My own", listOf("beach", "moon")), copy("Embers", listOf("grid"), base = "Embers"))).associateBy { it.name }
        assertEquals(CoverSceneRules.NONE to CoverSceneRules.NONE, got.getValue("Concert night").let { it.vis to it.bottom })
        assertEquals(listOf("grid", "sun"), got.getValue("Midnight drive").fx); assertEquals("skyline", got.getValue("Midnight drive").bottom)
        assertEquals(listOf("volcano", "embers", "beat-lava"), got.getValue("Fire mountain").fx)
        assertEquals("a beach by day has the sunset", listOf("beat-orbs", "beach", "sunset"), got.getValue("Island time").fx); assertEquals(CoverSceneRules.NONE, got.getValue("Island time").bottom)
        assertEquals("a beach at night is left", listOf("beach", "moon"), got.getValue("My own").fx)
        assertEquals("an edited ready-made scene is not a preset's copy", listOf("grid"), got.getValue("Embers").fx)
    }

    @Test fun aCopyOfAPresetFollowsItsPreset() {
        val copy = SceneBookRules.Mine("s1", RED, "Tablao", listOf("beat-glow"), CoverSceneRules.NONE, "flames", from = "preset-85")
        // kept and read back with what it follows
        assertEquals(listOf(copy), R.parse(R.write(listOf(copy))))
        // as its preset is now: the one round the cover's edge too, which is not a middle visualizer
        val now = R.following(copy, listOf("beat-fireworks", "beat-glow"), "ar-flames", "", true)
        assertEquals(listOf("beat-fireworks", "beat-glow"), now.fx); assertEquals(CoverSceneRules.NONE, now.bottom); assertTrue(now.stars)
        assertEquals("ar-flames", now.scene.around); assertNull(now.scene.middle); assertEquals("preset-85", now.from)
        assertNull(SceneBookRules.Mine("s2", RED, "x", listOf("rain"), "nova", "towers").scene.around)
        // a device on the version before wrote the scene back without its preset: one scene, still following
        val old = R.write(listOf(copy.copy(from = "")))
        assertEquals(listOf(copy), R.parse(R.write(listOf(copy)) + "\n" + old))
    }

    @Test fun copiesMadeBeforeAreLinkedByTheirPresetsName() {
        val presets = mapOf("Tablao" to "preset-85", "Fire mountain" to "preset-97")
        fun s(id: String, name: String, base: String = "") = SceneBookRules.Mine(id, RED, name, listOf("rain"), "nova", "towers", base = base)
        val got = R.linkedByName(listOf(s("s1", "Tablao"), s("s2", "Tablao 2"), s("s3", "My own"), s("s4", "Fire mountain", base = "Fire mountain")), presets)
        assertEquals(listOf("preset-85", "preset-85", "", ""), got.map { it.from })
    }

    @Test fun lightTrailsAreGoneFromYourScenesToo() {
        assertEquals(listOf("metropolis"), R.tidied(SceneBookRules.Mine("s1", RED, "x", listOf("metropolis", "traffic"), "nova", "towers")).fx)
    }

    @Test fun copiesHaveASectionOfTheirOwnApartFromTheOnesYouMade() {
        val made = SceneBookRules.Mine("s1", 5, "Mine", listOf("rain"), "ring", "wave")
        val follows = SceneBookRules.Mine("s2", 5, "Tablao", listOf("rain"), "ring", "wave", from = "preset-12")
        val edited = SceneBookRules.Mine("s3", 6, "Was a card", listOf("rain"), "ring", "wave")   // (a copy, edited since: still a copy)
        val rows = SceneBookRules.rows(listOf(made, follows, edited), emptySet(), emptySet(), copied = setOf("c:s3"))
        assertEquals(SceneBookRules.CUSTOM, rows.first { it.key == "c:s1" }.section)
        assertEquals(SceneBookRules.COPIED, rows.first { it.key == "c:s2" }.section)
        assertEquals(SceneBookRules.COPIED, rows.first { it.key == "c:s3" }.section)
        // (the ones you made come first, then the copies, then the ready-made ones)
        assertTrue(rows.indexOfFirst { it.section == SceneBookRules.CUSTOM } < rows.indexOfFirst { it.section == SceneBookRules.COPIED })
        assertTrue(rows.indexOfFirst { it.section == SceneBookRules.COPIED } < rows.indexOfFirst { it.section == SceneBookRules.DEFAULT })
        // (one taken out of the rotation is under Off, as before)
        assertEquals(SceneBookRules.OFF, SceneBookRules.rows(listOf(follows), setOf("c:s2"), emptySet()).first { it.key == "c:s2" }.section)
    }

    @Test fun aReadyMadeSceneYouEditedIsYourEditedOneWhereverItIsAskedFor() {
        val d = CoverSceneRules.GROUPS[0].first()
        val edited = SceneBookRules.Mine("7", 0, d.name, listOf("rain"), "ring", "", base = d.name)
        val own = SceneBookRules.Mine("8", 0, "Mine", listOf("snow"), "ring", "")
        val mine = listOf(edited, own)
        // the ready-made one, favourited or not: your edited one is used
        assertEquals(edited.key, SceneBookRules.used("d:" + d.name, mine))
        assertEquals(edited.key, SceneBookRules.used("fav:d:" + d.name, mine))
        assertEquals(edited.scene, SceneBookRules.sceneUsed("fav:d:" + d.name, mine)?.first)
        // no edited copy: the ready-made one itself; your own scenes: themselves
        assertEquals("d:" + d.name, SceneBookRules.used("d:" + d.name, listOf(own)))
        assertEquals(d, SceneBookRules.sceneUsed("d:" + d.name, listOf(own))?.first)
        assertEquals(own.key, SceneBookRules.used(own.key, mine))
    }
}
