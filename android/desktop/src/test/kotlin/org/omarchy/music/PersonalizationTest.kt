package org.omarchy.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.omarchy.music.ui.AROUND_STYLES
import org.omarchy.music.ui.Vis
import org.omarchy.music.ui.Looks
import org.omarchy.music.ui.LookFx
import org.omarchy.music.ui.LyricsCards
import org.omarchy.music.ui.MenuGroups
import org.omarchy.music.ui.MyPresets
import org.omarchy.music.ui.NP_VIS_STYLES
import org.omarchy.music.ui.Themes
import org.omarchy.music.ui.UiLayouts
import org.omarchy.music.ui.VIS_COLORS
import org.omarchy.music.ui.VIS_STYLES
import org.omarchy.music.ui.WRAPS_BUILT
import org.omarchy.music.ui.WS

/** Personalization's ready-made choices: thirty more of each kind came in 4.0.14. Every one has a name and a key of its
 *  own, and every preset only names things that are there (a preset naming a look that isn't would put on nothing). */
class PersonalizationTest {
    private fun unique(what: String, keys: List<String>) = assertEquals("$what: every key once", keys.size, keys.toSet().size)

    @Test fun thirtyMoreOfEachAndNoKeyTwice() {
        Harness.ctx
        val looks = Looks.ALL.map { it.first }
        unique("looks", looks); unique("themes", Themes.MENU.map { it.first }); unique("layouts", UiLayouts.BUILT_IN.map { it.key })
        unique("effects", LookFx.ALL.map { it.key }); unique("visualizers", VIS_STYLES.map { it.first }); unique("visualizer colours", VIS_COLORS.map { it.first })
        unique("Wrapped styles", WS.STYLES.map { it.first }); unique("lyrics cards", LyricsCards.PRESETS.map { it.key }); unique("presets", MyPresets.BUILT.map { it.key })
        assertTrue("the thirty new looks are in the Look menu", looks.containsAll(MenuGroups.NEW))
        assertEquals(30, MenuGroups.NEW.size)
        assertEquals(65, Themes.ALL.size); assertEquals(65, UiLayouts.BUILT_IN.size)
        assertEquals("the fifty looks of 8.0", 50, Looks.PLACES8.size); assertTrue(looks.containsAll(Looks.PLACES8))
        for (k in Looks.PLACES8) { assertTrue("$k says what it is", Looks.describe(k).isNotBlank()); for (e in Looks.colors(k).fx) assertTrue("$k's effect $e", LookFx.ALL.any { it.key == e }) }
        assertEquals("208 (8.2: Light trails taken out; 8.1: seven taken out, nineteen made): thirty more that move to the music, thirty-six for the scenes (Curtains of light taken out), the two trees, Wind and Ocean, and 8.0's eighteen places and eighteen nights out and sights", 208, LookFx.ALL.size); assertEquals(30, LookFx.ALL.count { it.music }); assertEquals("thirty Music scenes", 30, looks.count { it.startsWith("scene-") }); assertEquals(85, LyricsCards.PRESETS.size); assertEquals("the sound clips' own", 25, LyricsCards.CLIPS.size); assertEquals("a hundred and eighty-six (8.2: four removed), and Follows the cover and Glass cover", 188, MyPresets.BUILT.size)
        // The thirty for the Music scenes: everything they name is there
        for (p in MyPresets.BUILT.filter { it.look.startsWith("scene-") }) {
            assertTrue("look ${p.look}", p.look in looks); assertTrue("theme ${p.theme}", Themes.known(p.theme))
            assertTrue("layout ${p.layout}", UiLayouts.all().any { it.key == p.layout })
            for (e in p.fx.split(";")) assertTrue("effect $e in ${p.name}", LookFx.ALL.any { it.key == e })
            assertTrue("around ${p.npVis}", AROUND_STYLES.any { it.first == p.npVis }); assertTrue("bottom ${p.npBottom}", p.npBottom.isEmpty() || Vis.isBottomStyle(p.npBottom))
            assertTrue("colour ${p.visColor}", VIS_COLORS.any { it.first == p.visColor }); assertTrue("wrapped ${p.wrapped}", WS.STYLES.any { it.first == p.wrapped })
        }
        assertEquals(30, MyPresets.BUILT.count { it.look.startsWith("scene-") })
        assertEquals(55, WRAPS_BUILT.size)
        assertEquals("eighty-eight visualizers (Stalactites and Curtain folds taken out) and the twenty-five of 8.0, less Hands up and Spectrogram (8.1)", 111, VIS_STYLES.count { !it.first.startsWith("myvis-") })
        for (k in MenuGroups.NEW) assertTrue("a colour blend for $k", VIS_COLORS.any { it.first == k })
        // names don't repeat within a menu either (two things called the same can't be told apart)
        for ((what, names) in listOf("looks" to Looks.ALL.map { it.second }, "themes" to Themes.MENU.map { it.second }, "layouts" to UiLayouts.BUILT_IN.map { it.name },
            "effects" to LookFx.ALL.map { it.name }, "presets" to MyPresets.BUILT.map { it.name }))
            assertEquals("$what: every name once: " + names.groupBy { it }.filter { it.value.size > 1 }.keys, names.size, names.toSet().size)
    }

    @Test fun everyPresetNamesThingsThatAreThere() {
        Harness.ctx
        val fx = LookFx.ALL.map { it.key }.toSet() + "stars"
        val vis = NP_VIS_STYLES.map { it.first }.toSet()
        val wraps = WS.STYLES.map { it.first }.toSet()
        val colours = VIS_COLORS.map { it.first }.toSet()
        for (p in MyPresets.BUILT) {
            assertTrue("${p.name}: its look ${p.look}", Looks.known(p.look))
            assertTrue("${p.name}: its theme ${p.theme}", Themes.known(p.theme))
            assertTrue("${p.name}: its layout ${p.layout}", UiLayouts.BUILT_IN.any { it.key == p.layout })
            for (e in p.fx.split(';').filter { it.isNotBlank() }) assertTrue("${p.name}: its effect $e", LookFx.keyOf(e) in fx || e == "stars")
            assertTrue("${p.name}: its visualizer ${p.npVis}", p.npVis in vis || AROUND_STYLES.any { it.first == p.npVis })   // round the cover too (4.5.4)
            if (p.npBottom.isNotEmpty()) assertTrue("${p.name}: its bottom visualizer ${p.npBottom}", p.npBottom in vis)
            if (p.wrapped.isNotEmpty()) assertTrue("${p.name}: its Wrapped style ${p.wrapped}", p.wrapped in wraps)
            if (p.card.isNotEmpty()) assertTrue("${p.name}: its lyrics card ${p.card}", p.card == LyricsCards.LOOK || p.card == LyricsCards.NOW || LyricsCards.of(p.card) != null)
            if (p.visColor.isNotEmpty()) assertTrue("${p.name}: its visualizer colour ${p.visColor}", p.visColor in colours)
        }
        // each new look's own effect is one that can be drawn
        for (k in MenuGroups.NEW) assertTrue("a section for $k", MenuGroups.look(k).startsWith("Materials and places"))
    }

    @Test fun theMenusFoldIntoAFewSections() {
        Harness.ctx
        fun sections(what: String, keys: List<String>, of: (String) -> String, most: Int) {
            val by = keys.groupBy(of)
            assertTrue("$what in ${by.size} sections: ${by.mapValues { it.value.size }}", by.size in 3..10)
            assertTrue("$what: no section longer than $most: ${by.mapValues { it.value.size }}", by.values.all { it.size <= most })
        }
        sections("Looks", Looks.ALL.map { it.first }, MenuGroups::look, 40)
        sections("Themes", Themes.MENU.map { it.first }, MenuGroups::theme, 30)
        sections("Layouts", UiLayouts.BUILT_IN.map { it.key }, MenuGroups::layout, 30)
        sections("Effects", LookFx.MENU.map { it.first }, MenuGroups::effect, 44)
        sections("Visualizers", NP_VIS_STYLES.map { it.first }, MenuGroups::vis, 36)
    }

    @Test fun everySceneFromACoverCanBeDrawn() {
        Harness.ctx
        val fx = LookFx.ALL.map { it.key }.toSet()
        val middle = org.omarchy.music.ui.Vis.BUILT_CENTRED
        val all = VIS_STYLES.map { it.first }.toSet()
        for (s in CoverSceneRules.ALL) {
            for (e in s.fx) assertTrue("${s.name}: its effect $e", e in fx)
            assertTrue("${s.name}: ${s.vis} goes round the cover (or none: 8.1)", s.vis == CoverSceneRules.NONE || s.vis in middle)
            assertTrue("${s.name}: ${s.bottom} stands along the bottom (or none: 5.3.39)", s.bottom == CoverSceneRules.NONE || (s.bottom in all && s.bottom !in middle))
        }
    }

    @Test fun theColourLibraryHasEveryColourAndBlendAndYours() {
        Harness.ctx
        val keys = VIS_COLORS.map { it.first }
        assertEquals(30, org.omarchy.music.ui.PLAIN8.size); assertEquals(30, org.omarchy.music.ui.BLENDS8.size)
        for (k in org.omarchy.music.ui.PLAIN8.map { it.first } + org.omarchy.music.ui.BLENDS8.map { it.key }) assertTrue("$k is in every colour list", k in keys)
        // the lists' three drop-downs (and Basics): the plain ones under Colours, every blend under Blends, yours under Custom
        assertTrue(keys.map { MenuGroups.visColour(it) }.toSet().let { it.containsAll(setOf("Basics", "Colours", "Blends")) && (it - setOf("Basics", "Colours", "Blends", "Custom")).isEmpty() })
        assertEquals("the ten there were and thirty more", 40, keys.count { MenuGroups.visColour(it) == "Colours" })
        val lib = org.omarchy.music.ui.ColourLibrary
        assertEquals(40, lib.colours().size); assertTrue(lib.colours().all { it.colors.size == 1 })
        val blends = lib.blends(androidx.compose.ui.graphics.Color.Red)
        assertTrue("over ninety blends: ${blends.size}", blends.size > 90); assertTrue(blends.all { it.colors.size == 4 && it.fold.isNotEmpty() })
        // a colour of your own: kept, in the lists under Custom, drawn in its colour, and gone when deleted
        val mine = org.omarchy.music.ui.MyColours.save("Test teal", androidx.compose.ui.graphics.Color(0xFF118877))
        assertTrue(VIS_COLORS.any { it.first == mine.key }); assertEquals("Custom", MenuGroups.visColour(mine.key))
        assertEquals(androidx.compose.ui.graphics.Color(0xFF118877), org.omarchy.music.ui.MyColours.plain(mine.key))
        assertTrue(lib.custom(androidx.compose.ui.graphics.Color.Red).any { it.key == mine.key })
        org.omarchy.music.ui.MyColours.delete(mine.key)
        assertTrue(VIS_COLORS.none { it.first == mine.key })
    }

    @Test fun everyKindCopiesToEveryOtherKind() {
        Harness.ctx
        val C8 = org.omarchy.music.ui.Convert
        val from = listOf(C8.ofPreset("preset-91"), C8.ofPreset("preset-5"), C8.ofCard("card-61"), C8.ofCard("clip-1"), C8.ofWrap("wrap-beachday"),
            C8.ofScene("d:" + CoverSceneRules.ALL.first().name), C8.ofScene("d:" + EnergySceneRules.ALL.first().name))
        from.forEachIndexed { i, r -> assertTrue("source $i can be read", r != null) }
        val fx = LookFx.ALL.map { it.key }.toSet()
        for (r in from.filterNotNull()) {
            val card = C8.toCard(r)
            assertTrue("${r.name}: a lyrics card of yours", LyricsCards.of(card.key) != null && card.key.startsWith("mycard-"))
            val wrap = C8.toWrap(r)
            assertTrue("${r.name}: a Wrapped style of yours", WS.STYLES.any { it.first == wrap.key })
            for (slot in listOf(0, SceneBookRules.energySlot(7))) {
                val m = C8.toScene(r, slot)
                assertEquals("", SceneBookRules.problem(m))
                assertTrue("${r.name}: a scene's effects are plain ones (drawn in the cover's colours): ${m.fx}", m.fx.all { it in fx })
                assertTrue("${r.name}: round the cover ${m.vis}", m.vis == CoverSceneRules.NONE || m.vis in Vis.BUILT_CENTRED || m.vis.startsWith(CoverSceneRules.AROUND))
                assertTrue("${r.name}: along the bottom ${m.bottom}", m.bottom == CoverSceneRules.NONE || Vis.isBottomStyle(m.bottom))
                org.omarchy.music.ui.SceneBook.delete(m.id)
            }
            LyricsCards.delete(card.key); org.omarchy.music.ui.MyWraps.delete(wrap.key)
        }
        // the clips' own styles are lyrics cards too
        assertEquals(25, LyricsCards.CLIPS.size); assertTrue(LyricsCards.CLIPS.all { LyricsCards.of(it.key) != null && MenuGroups.card(it.key) == "Sound clips" })
    }

    @Test fun anEditOfAReadyMadeOneTakesItsPlace() {
        Harness.ctx
        val R8 = org.omarchy.music.ui.Replaced
        assertTrue(R8.canEdit(org.omarchy.music.ui.Favs.LOOKS, "beachdusk")); assertTrue(!R8.canEdit(org.omarchy.music.ui.Favs.VIS_COLOURS, "auto"))
        assertTrue(!R8.canEdit(org.omarchy.music.ui.Favs.LOOKS, "mylook-1")); assertTrue(R8.canEdit(org.omarchy.music.ui.Favs.CARDS, "card-61"))
        assertEquals("untouched: itself", "beachdusk", R8.of(org.omarchy.music.ui.Favs.LOOKS, "beachdusk"))
        R8.from = "beachdusk"; R8.done(org.omarchy.music.ui.Favs.LOOKS, "mylook-test")
        assertEquals("yours in its place", "mylook-test", R8.of(org.omarchy.music.ui.Favs.LOOKS, "beachdusk"))
        assertTrue("the ready-made one leaves the menu", "beachdusk" in org.omarchy.music.ui.Hidden.of(org.omarchy.music.ui.Favs.LOOKS))
        R8.forget("mylook-test")
        assertEquals("yours deleted: the ready-made one is back", "beachdusk", R8.of(org.omarchy.music.ui.Favs.LOOKS, "beachdusk"))
        assertTrue("beachdusk" !in org.omarchy.music.ui.Hidden.of(org.omarchy.music.ui.Favs.LOOKS))
    }
}
