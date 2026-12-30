package org.omarchy.music.ui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import org.omarchy.music.Music
import org.omarchy.music.Prefs

// Presets: the ready-made ones and yours.

// ───────────────────────────── Personalization presets ─────────────────────────────

/** Your Personalization presets: everything picked on the Personalization tab at once (look, theme, layout, the looks'
 *  own effects or the effects you picked and their colours, the Now playing look while nothing plays and Now playing's
 *  visualizer), saved under a name and put back with one tap. Kept with the app's settings, one a line
 *  (key|name|look|theme|layout|own|effects|np fallback|np visualizer), so backups and Sync carry them. */
object MyPresets {
    const val PREF = "my_presets"
    class Preset(val key: String, val name: String, val look: String, val theme: String, val layout: String,
                 val own: Boolean, val fx: String, val npFallback: String, val npVis: String,
                 val dual: Boolean = false, val npBottom: String = "", val wrapped: String = "", val card: String = "",
                 val visColor: String = "",
                 /** (8.2) one of yours made from a scene: that scene's row key ("d:Embers", "c:s3"), which it follows. */
                 val from: String = "",
                 /** Vibrancy, the visualizers' strength and their own colours, the clip style (null: saved before a preset held them). */
                 val more: org.omarchy.music.PresetMoreRules.More? = null) {
        val mine get() = key.startsWith("mypreset-")
    }

    /** 90 ready-made presets, each a whole matching setup: a look and theme, a layout, effects, Now playing's visualizer
     *  (Dual: one in the middle, one along the bottom) and its colour, Wrapped's style and the lyrics card's style. */
    private fun b(n: Int, name: String, look: String, theme: String, layout: String, fx: String, vis: String, bottom: String,
                  wrapped: String, card: Int, color: String) =
        Preset("preset-$n", name, look, theme, layout, false, fx.replace(",", ";"), "apple-dark", vis, bottom.isNotEmpty(), bottom,
            wrapped, "card-$card", color)
    // (8.0: twenty-five of the first ninety were given the newer effects that fit them: the ocean, the trees, wind, the places and nights out)
    val BUILT: List<Preset> = listOf(
        // Follows the cover: the Now playing look, and with it a scene from each song's cover (CoverScene), on the Glass
        // theme (see-through cards over the cover's colours). The layout named here is never put on: yours stays.
        Preset(CoverScene.PRESET, "Follows the cover", Looks.NOW_PLAYING, "glass", UiLayouts.CLASSIC, false, "", "apple-dark", "ring", true, "wave",
            "look", LyricsCards.NOW, "cover"),
        // Glass cover: the Now playing look with the cover itself blurred behind the whole app, on the Frosted pills theme
        // (see-through pills and cards). Your visualizers and layout stay as they are; effects and a visualizer round the cover are cleared (8.2.2).
        Preset(CoverScene.GLASS_PRESET, "Glass cover", Looks.NOW_PLAYING, "frosted", UiLayouts.CLASSIC, false, "", "apple-dark", "ring", true, "wave",
            "look", LyricsCards.NOW, "cover"),
        b(1, "Midnight drive", "neon-retrowave", "glass", "classic", "grid,sun,twinkle", "sunburst", "skyline", "pink", 1, "synthwave"),
        b(2, "Northern lights", "nord", "rounded", "tabbar", "aurora,twinkle,constellation", "ring", "aurora", "green", 2, "aurora"),
        b(3, "Golden hour", "sunset", "elegant", "classic", "sunbeams,embers,meadow", "sunburst", "hills", "gold", 3, "sunset"),
        b(4, "Cherry blossom", "sakura", "playful", "tabbar", "blossomtree,petals,bokeh", "flower", "grass", "pink", 4, "candy"),
        b(5, "Deep ocean", "deepsea", "glass", "rail", "ocean,bubbles,moon", "ripples", "tides", "blue", 5, "ocean"),
        b(6, "Misty woods", "forest", "minimal", "zen", "pines,fog,wind", "iris", "grass", "green", 6, "forest"),
        b(7, "Desert mirage", "terracotta", "flat", "magazine", "mesas,dunes,eveningsun", "radar", "hills", "orange", 7, "sunset"),
        b(8, "Old TV", "mono", "retro", "classic", "crt,scanlines,grain", "lissajous", "", "mono", 8, "silver"),
        b(9, "Code rain", "matrix", "sharp", "compactrail", "digital,scanlines", "matrix", "", "green", 9, "acid"),
        b(10, "Cotton candy", "bubblegum", "playful", "tabbar", "bubbles,sparkle", "heart", "bounce", "pink", 10, "pastel"),
        b(11, "Thunderstorm", "slate", "outline", "rail", "rain,lightning,clouds,raindrops", "pulse", "rain", "blue", 11, "ice"),
        b(12, "First snow", "arctic", "roomy", "toptabs", "snowpeaks,snow", "iris", "needles", "white", 12, "ice"),
        b(13, "Galaxy quest", "neon-ultraviolet", "glass", "stage", "spiral,nebula,twinkle", "galaxy", "echoes", "purple", 13, "galaxy"),
        b(14, "Lava lamp", "ember", "bold", "classic", "lava,embers", "vortex", "flames", "orange", 14, "magma"),
        b(15, "Notebook", "paper", "lighttype", "magazine", "graph,grain", "steps", "", "paper", 15, "silver"),
        b(16, "Comic book", "lemonade", "bold", "headline", "halftone,burst", "sunburst", "blocks", "classic", 16, "neonpop"),
        b(17, "Vaporwave", "vaporwave", "glass", "dock", "grid,prism", "kaleido", "terrain", "cyan", 17, "synthwave"),
        b(18, "Firefly meadow", "olive", "rounded", "zen", "meadow,fireflies", "particles", "grass", "lime", 18, "forest"),
        b(19, "Love letter", "rose", "elegant", "classic", "hearts,bokeh", "heart", "ribbon", "pink", 19, "candy"),
        b(20, "Concert night", "neon-rave", "bold", "stage", "spotlight,lasershow,crowd,confetti", "off", "", "neon", 20, "neonpop"),
        b(21, "Circuit", "neon-hologram", "sharp", "studio", "circuit,glitch", "atom", "dots", "cyan", 21, "ice"),
        b(22, "Autumn walk", "coffee", "cards", "classic", "autumntree,leaves,wind", "sunflower", "hills", "orange", 22, "goldleaf"),
        b(23, "Moonlight", "midnight", "minimal", "zen", "moonpath,clouds,twinkle", "ring", "wave", "white", 23, "twilight"),
        b(24, "Hyperspace", "contrast", "flat", "cover", "warp,comets", "tunnel", "needles", "white", 24, "silver"),
        b(25, "Cabin fire", "crimson", "cards", "thumb", "plaid,campfire,embers", "vinyl", "flames", "red", 25, "fire"),
        b(26, "Polka pop", "peach", "playful", "tabbar", "polka,confetti", "polygons", "capsules", "pink", 26, "pastel"),
        b(27, "Neon frame", "neon-acid", "outline", "compactrail", "frame,hexagons", "honeycomb", "dotbars", "lime", 27, "acid"),
        b(28, "Contours", "mint", "minimal", "magazine", "topo", "ripples", "curtain", "green", 28, "mint"),
        b(29, "Meteor night", "neon-nebula", "glass", "stage", "meteors,constellation,twinkle", "starfield", "echoes", "purple", 29, "galaxy"),
        b(30, "Dream orbs", "lavender", "rounded", "dock", "orbs,drift,sparkle", "orbits", "bubbles", "purple", 30, "twilight"),
        // 4.0.14: thirty more, each built on one of the thirty new looks with its own effect, a new theme and layout, two of
        // the new visualizers in the look's own colour blend, and the Wrapped style and lyrics card made to match
        b(31, "Cathedral", "stainedglass", "cutglass", "songfirst", "sunbeams", "rosewindow", "glasstiles", "wrap-stainedglass", 31, "stainedglass"),
        b(32, "Old penny", "patina", "calm", "railpill", "patina", "target", "pipes", "wrap-patina", 32, "patina"),
        b(33, "Drawing office", "blueprint", "ledger", "sounddesk", "draft", "compass", "draftbars", "wrap-blueprint", 33, "blueprint"),
        b(36, "Design school", "bauhaus", "brutal", "twobuttons", "shapes", "target", "shards", "wrap-bauhaus", 36, "bauhaus"),
        b(38, "Reef dive", "coralreef", "bubble", "explorer", "coral,caustics", "anemone", "coralbars", "wrap-coralreef", 38, "coralreef"),
        b(39, "Honey jar", "amber", "storybook", "playlistbar", "drops", "whirlpool", "", "wrap-amber", 39, "amber"),
        b(40, "Calligraphy", "inkwash", "hairline", "rightpill", "blots", "enso", "inkstrokes", "wrap-inkwash", 40, "inkwash"),
        b(41, "Blue jeans", "denim", "dotted", "pinnedbar", "weave", "stringart", "stitches", "wrap-denim", 41, "denim"),
        b(42, "Opening night", "velvet", "poster", "centrestage", "drapes", "beacon", "lanternrow", "wrap-velvet", 42, "velvet"),
        b(43, "Ice cave", "glacier", "whisper", "playerontop", "icicles,cave", "crystal", "shards", "wrap-glacier", 43, "glacier"),
        b(44, "Volcano glass", "obsidian", "slab", "sidebyside", "facets,volcano,beat-lava", "off", "", "wrap-obsidian", 44, "obsidian"),
        b(45, "Fruit stand", "tropical", "sticker", "albumsfirst", "slices", "pinwheel", "toadstools", "wrap-tropical", 45, "tropical"),
        b(46, "Fairground", "carnival", "bigbuttons", "djbooth", "bunting,ferris", "pinwheel", "pennants", "wrap-carnival", 46, "carnival"),
        b(47, "Paper folds", "origami", "notched", "searchfirst", "cranes", "kite", "shards", "wrap-origami", 47, "origami"),
        b(48, "Museum", "marble", "novel", "librarytabs", "veins", "compass", "pipes", "wrap-marble", 48, "marble"),
        b(50, "Royal garden", "peacock", "capsule", "moodtabs", "shimmer", "peacockfan", "lanternrow", "wrap-peacock", 50, "peacock"),
        b(51, "Harbour light", "lighthouse", "ruled", "topdeck", "lighthouse,harbour", "beacon", "stitches", "wrap-lighthouse", 51, "lighthouse"),
        b(52, "Tea ceremony", "teahouse", "gallery", "rightbar", "vapour,pagoda", "enso", "inkstrokes", "wrap-teahouse", 52, "teahouse"),
        b(53, "Colouring book", "crayon", "sticker", "baronly", "scribbles", "kite", "abacus", "wrap-crayon", 53, "crayon"),
        b(54, "Lantern night", "lanternfest", "frosted", "singalong", "lanterns,stringlights", "lotus", "lanternrow", "wrap-lanternfest", 54, "lanternfest"),
        b(55, "Player two", "cartridge", "console", "statsrail", "pixels", "target", "glasstiles", "wrap-cartridge", 55, "cartridge"),
        b(56, "Fairy ring", "glowshroom", "monoround", "collector", "spores", "anemone", "toadstools", "wrap-glowshroom", 56, "glowshroom"),
        b(57, "Moonstone", "opal", "listfirst", "everything", "shimmer", "crystal", "pianokeys", "wrap-opal", 57, "opal"),
        b(58, "Shipyard", "foundry", "dense", "widescreen", "rivets", "stringart", "pipes", "wrap-foundry", 58, "foundry"),
        b(59, "Wine cellar", "plumwine", "zine", "statsdesk", "eddy", "whirlpool", "pipes", "wrap-plumwine", 59, "plumwine"),
        b(60, "Windy day", "kitesky", "ticket", "filecabinet", "kites,wind", "kite", "pennants", "wrap-kitesky", 60, "kitesky"),
        // 4.5.4: thirty more, one for each Music scene: its look, effects that move to the music, a visualizer round the
        // cover (Around the cover) with another along the bottom, and its own colours
        b(61, "Smoky jazz", "scene-jazz", "elegant", "nightstand", "beat-spots,beat-orbs,grain", "ar-glow", "curtain", "look", 3, "amber"),
        b(62, "Delta blues", "scene-blues", "novel", "sidebyside", "beat-wave,beat-stars", "ar-wave", "tides", "look", 5, "ocean"),
        b(63, "Mosh pit", "scene-punk", "brutal", "bigtype", "beat-tremor,beat-flash", "ar-spikes", "blocks", "pink", 7, "neonpop"),
        b(64, "Thunder riff", "scene-metal", "sharp", "stage", "beat-bolt,beat-glow", "ar-lightning", "flames", "red", 9, "fire"),
        b(65, "Island time", "scene-reggae", "rounded", "zen", "beat-orbs,beat-bubbles,beach,sunset", "ar-ripples", "", "look", 11, "forest"),
        b(66, "Block party", "scene-hiphop", "bold", "djbooth", "beat-speakers,beat-confetti", "ar-bars", "towers", "gold", 13, "goldleaf"),
        b(67, "Study session", "scene-lofi", "calm", "songfirst", "beat-stars,rain", "ar-halo", "rain", "look", 15, "twilight"),
        b(68, "Mirror ball", "scene-disco", "playful", "centrestage", "beat-disco,beat-flash,dancefloor,mirrorball", "ar-sparkle", "dotbars", "purple", 17, "neonpop"),
        b(69, "Get down", "scene-funk", "poster", "headline", "beat-confetti", "ar-dots", "bounce", "orange", 19, "sunset"),
        b(70, "Idol stage", "scene-kpop", "bubble", "playerontop", "beat-confetti,beat-spots,stage", "ar-petals", "pianokeys", "look", 21, "pastel"),
        b(71, "Back porch", "scene-country", "ruled", "bottomclassic", "fireflies,stringlights", "ar-beads", "grass", "look", 23, "amber"),
        b(72, "Garage tape", "scene-grunge", "dotted", "compactrail", "beat-glow,grain,scanlines", "ar-shadow", "stitches", "look", 25, "moss"),
        b(73, "Velvet crypt", "scene-goth", "whisper", "nightstand", "beat-heart,fog", "ar-heart", "pipes", "look", 27, "velvet"),
        b(74, "Warehouse", "scene-techno", "minimal", "sounddesk", "beat-flash,beat-lasers", "ar-neon", "needles", "cyan", 29, "ice"),
        b(75, "Main room", "scene-house", "capsule", "dock", "beat-lasers,beat-spots,crowd", "ar-rays", "", "gold", 31, "synthwave"),
        b(76, "Euphoria", "scene-trance", "glass", "cover", "beat-aurora,beat-stars", "ar-corona", "aurora", "blue", 33, "aurora"),
        b(77, "Jungle pressure", "scene-dnb", "slab", "railpill", "beat-grid,beat-sparks", "ar-march", "terrain", "green", 35, "acid"),
        b(78, "The drop", "scene-dubstep", "cutglass", "stage", "beat-rings,beat-bolt", "ar-burst", "blocks", "purple", 37, "galaxy"),
        b(79, "Drift", "scene-ambient", "airy", "zen", "beat-blobs,beat-fireflies", "ar-echo", "hills", "look", 39, "jade"),
        b(80, "Front row", "scene-classical", "gallery", "magazine", "beat-fireflies,sheen", "ar-fine", "pianokeys", "look", 41, "goldleaf"),
        b(81, "Grand finale", "scene-opera", "elegant", "stage", "beat-frame,beat-fireworks,crowd", "ar-ribbon", "curtain", "gold", 43, "velvet"),
        b(82, "Late night soul", "scene-soul", "roomy", "nightstand", "beat-fog,beat-orbs", "ar-glow", "lanternrow", "look", 45, "sunset"),
        b(83, "Sunday choir", "scene-gospel", "storybook", "singalong", "beat-burst,rays", "ar-corona", "pennants", "look", 47, "amber"),
        b(84, "Ipanema", "scene-bossa", "lighttype", "sidebyside", "beat-bloom,petals,sunsetsea,wind", "ar-petals", "wave", "look", 49, "tropical"),
        b(85, "Tablao", "scene-flamenco", "sharp", "headline", "beat-fireworks,beat-glow", "ar-flames", "flames", "red", 51, "magma"),
        b(86, "Lagos nights", "scene-afrobeat", "bold", "playlistbar", "beat-fountain,beat-confetti", "ar-blocks", "bounce", "gold", 53, "sunset"),
        b(87, "Salsa caliente", "scene-salsa", "playful", "djbooth", "beat-comets,beat-flash", "ar-twinwave", "ribbon", "orange", 55, "fire"),
        b(88, "Orbit", "scene-spacerock", "console", "explorer", "beat-radar,warp", "ar-orbits", "dots", "blue", 57, "galaxy"),
        b(89, "High score", "scene-chiptune", "console", "statsrail", "pixels", "ar-march", "capsules", "green", 58, "neonpop"),
        b(90, "Tokyo night drive", "scene-citypop", "frosted", "rightpill", "beat-sparks,skyline", "ar-spectrum", "skyline", "pink", 59, "synthwave"),
    ) + PRESETS8   // 8.0: a hundred more (Content8.kt)

    /** Goes up each time a preset is put on, so the tab's lines show the new choices. */
    var applied by mutableStateOf(0)
    /** The preset being edited: picked, then changed on the tab, then saved over with Save changes. */
    var editing by mutableStateOf<String?>(null)

    private fun clean(s: String) = s.replace('|', '/').replace('\n', ' ')
    private fun encode(p: Preset) = listOf(p.key, clean(p.name), p.look, p.theme, p.layout, if (p.own) "1" else "0",
        clean(p.fx), p.npFallback, p.npVis, if (p.dual) "1" else "0", p.npBottom, p.wrapped, p.card, p.visColor).joinToString("|") +
        (if (p.from.isEmpty() && p.more == null) "" else "|" + clean(p.from)) + (p.more?.let { "|" + org.omarchy.music.PresetMoreRules.write(it).joinToString("|") } ?: "")

    /** A preset as the line it is kept in (a share code carries it). */
    fun line(p: Preset): String = encode(p)
    /** The same for a share code: without your sizes, which are for your screens and not for theirs. */
    fun shareLine(p: Preset): String = org.omarchy.music.PresetMoreRules.withoutSizes(encode(p))
    /** Yours, kept with the app's settings. */
    const val DONE_82 = "presets82_done"
    fun mine(): List<Preset> {
        // (8.2, once on each device) the presets you made from scenes before one remembered its scene: one on the Now
        // playing look with a scene's name follows that scene from now on
        if (!Prefs.on(DONE_82)) runCatching {
            Prefs.set(DONE_82, true)
            val list = stored()
            if (list.any { it.look == Looks.NOW_PLAYING && !it.own && it.from.isEmpty() }) {
                val yours = SceneBook.mine()
                val next = list.map { p -> if (p.look != Looks.NOW_PLAYING || p.own || p.from.isNotEmpty()) p else {
                    val key = yours.firstOrNull { it.name == p.name }?.key
                        ?: org.omarchy.music.CoverSceneRules.ALL.firstOrNull { it.name == p.name }?.let { org.omarchy.music.SceneBookRules.defaultKey(it.name) }
                    if (key == null) p else Preset(p.key, p.name, p.look, p.theme, p.layout, p.own, p.fx, p.npFallback, p.npVis, p.dual, p.npBottom, p.wrapped, p.card, p.visColor, key, p.more) } }
                Prefs.setText(PREF, next.joinToString("\n") { encode(it) })
            }
        }
        return stored()
    }
    private fun stored(): List<Preset> = Prefs.text(PREF).lines().mapNotNull { l -> runCatching { val f = l.split("|")
        Preset(f[0], f[1], f[2], f[3], f[4], f[5] == "1", f[6], f[7], f[8], f.getOrNull(9) == "1", f.getOrElse(10) { "" },
            f.getOrElse(11) { "" }, f.getOrElse(12) { "" }, f.getOrElse(13) { "" }, f.getOrElse(14) { "" }, org.omarchy.music.PresetMoreRules.read(f.drop(org.omarchy.music.PresetMoreRules.AT))) }.getOrNull() }
    /** The ready-made ones, then yours. */
    fun all(): List<Preset> = BUILT.map { edited(it) } + mine().map { followed(it) }
    /** A scene's effects and visualizers as a preset keeps them: (effects, visualizer, Dual, bottom). */
    private fun sceneParts(s: org.omarchy.music.CoverSceneRules.Scene): List<Any> {
        val fx = ((if (s.stars) listOf("stars") else emptyList()) + s.fx).joinToString(";")
        // (a scene of your own with None in a place: the preset has only the other visualizer, or none; one round the cover's edge stays that)
        val t = org.omarchy.music.PresetVisRules.join(s.middle ?: s.around, s.below, "")
        return listOf(fx, t.now, t.dual, if (t.dual) t.bottom else "")
    }
    /** (8.2) One of yours made from a scene follows that scene: its effects and visualizers are the scene's as it is
     *  now, until the preset itself is saved over. The scene gone: the preset stays as it last was. */
    private fun followed(p: Preset): Preset {
        if (p.from.isEmpty()) return p
        val s = runCatching { org.omarchy.music.SceneBookRules.sceneOf(p.from, SceneBook.mine())?.first }.getOrNull() ?: return p
        val (fx, vis, dual, bottom) = sceneParts(s)
        return Preset(p.key, p.name, p.look, p.theme, p.layout, p.own, fx as String, p.npFallback, vis as String, dual as Boolean, bottom as String, p.wrapped, p.card, p.visColor, p.from,
            p.more?.copy(one = null, part = null, bottom = null))   // (its visualizers and their colour are the scene's)
    }
    /** A ready-made preset as it came (null: not one of them). */
    fun raw(key: String): Preset? = BUILT.firstOrNull { it.key == key }
    /** A ready-made preset with your edit of it (PresetEdits): its effects and Now playing's two visualizers; the rest as
     *  it came. The two that follow the cover take their effects and visualizers from each song, so they have none to edit. */
    private fun edited(p: Preset): Preset {
        val e = PresetEdits.of(p.key) ?: return p
        if (p.key == CoverScene.PRESET || p.key == CoverScene.GLASS_PRESET) return p
        val t = org.omarchy.music.PresetEditRules.vis(org.omarchy.music.PresetVisRules.Trio(p.npVis, p.dual, p.npBottom), e, Vis::isBottomStyle)
        return Preset(p.key, p.name, p.look, p.theme, p.layout, p.own, org.omarchy.music.PresetEditRules.fx(p.fx, e) { LookFx.keyOf(it) }, p.npFallback,
            t.now, t.dual, t.bottom, p.wrapped, p.card, e.color ?: p.visColor)
    }
    /** A preset's name in the menu: yours marked (yours). */
    fun label(p: Preset) = if (p.mine) "${p.name} (yours)" else p.name
    /** The preset that matches everything picked now, if one does (the Presets menu shows it as the one in use). */
    fun current(presets: List<Preset> = all()): Preset? {
        val here = now("")
        return presets.firstOrNull { p -> sameToSee(p, here) && p.layout == here.layout && (p.wrapped.isEmpty() || p.wrapped == here.wrapped) &&
            (p.card.isEmpty() || p.card == here.card) && p.more?.matches(here.more) != false }
    }
    /** The look, theme, effects, visualizers and colours of a preset are the ones on now. */
    private fun sameToSee(p: Preset, here: Preset) = p.look == here.look && p.theme == here.theme && p.own == here.own && (p.own || p.fx == here.fx) &&
        p.npVis == here.npVis && p.dual == here.dual && (!p.dual || p.npBottom == here.npBottom) && (p.visColor.isEmpty() || p.visColor == here.visColor)
    /** (9.2.2) The preset a card in Your look shows: the one in use, or the one it still is but for what no card has (the
     *  sizes, the layout, Wrapped's and the cards' own styles). Of several, the one put on last. */
    fun onCard(presets: List<Preset> = all()): Preset? = current(presets) ?: now("").let { here ->
        presets.filter { sameToSee(it, here) && it.more?.onCard()?.matches(here.more) != false }.let { l -> l.firstOrNull { it.key == lastApplied } ?: l.firstOrNull { it.mine } ?: l.firstOrNull() } }
    /** What a shared card or clip that shows the app's look says under the website ([org.omarchy.music.ShareLabelRules]):
     *  the scene from the cover that is on, else the preset in use; null with neither. */
    fun shareLabel(): String? = runCatching {
        val scene = CoverScene.now?.takeIf { !Simplistic.look }   // (the Simple look shows no scene)
        val p = if (scene == null) onCard() else null
        val yours = scene?.let { sc -> SceneBook.mine().firstOrNull { it.scene == sc } }
        org.omarchy.music.ShareLabelRules.label(scene?.name, yours != null && org.omarchy.music.ShareLabelRules.sceneIsYours(yours.from), p?.name, p?.mine == true)
    }.getOrNull()
    fun of(key: String) = all().firstOrNull { it.key == key }
    /** (8.2) Whether one of yours is a copy of a scene (it follows it): the menu lists those under "Scenes copied to presets". */
    private var sceneCopies: Pair<String, Set<String>>? = null
    fun followsScene(key: String): Boolean {
        val text = Prefs.text(PREF)
        val set = sceneCopies?.takeIf { it.first == text }?.second ?: stored().filter { it.from.isNotEmpty() }.map { it.key }.toSet().also { sceneCopies = text to it }
        return key in set
    }

    /** The rest of what a preset holds, as it is now ([org.omarchy.music.PresetMoreRules]). */
    private fun moreNow(): org.omarchy.music.PresetMoreRules.More {
        val one = Around.style().ifEmpty { Vis.nowStyle() }
        return org.omarchy.music.PresetMoreRules.More(percent(Vibrancy.amount), percent(Vis.nowStrength()), Prefs.text(org.omarchy.music.ClipRules.STYLE),
            Vis.colorSet(one), if (Vis.dual(one)) Vis.colorSet("$one#bottom") else null, if (Vis.nowDual()) Vis.colorSet(Vis.nowBottom()) else null,
            phone = if (onPhone) sizesNow() else null, pc = if (onPhone) null else sizesNow())
    }
    private fun percent(v: Float) = Math.round(v * 100)
    /** The four sizes of this device (Settings › Personalization › Size), as they are now. */
    private fun sizesNow(): org.omarchy.music.PresetMoreRules.Sizes {
        val N = org.omarchy.music.NowSizeRules; val A = org.omarchy.music.UiSizeRules
        return org.omarchy.music.PresetMoreRules.Sizes(A.percent(Prefs.text(A.PREF)), N.percent(Prefs.text(N.PREF)), N.visPercent(Prefs.num(N.VIS_PREF, 100f)), N.coverPercent(Prefs.num(N.COVER_PREF, 100f)))
    }
    /** Puts sizes on, on this device. The phone draws its screen again only when Size of everything is another one. */
    private fun putSizes(s: org.omarchy.music.PresetMoreRules.Sizes) {
        val was = sizesNow(); if (was == s) return
        val N = org.omarchy.music.NowSizeRules
        if (s.now != was.now) Prefs.setText(N.PREF, s.now.toString())
        if (s.vis != was.vis) Prefs.setNum(N.VIS_PREF, s.vis.toFloat())
        if (s.cover != was.cover) Prefs.setNum(N.COVER_PREF, s.cover.toFloat())
        if (s.all != was.all) { Prefs.setText(org.omarchy.music.UiSizeRules.PREF, s.all.toString()); uiSizeChanged() }
    }
    /** What you had before the shuffle is kept by device: the note goes across with Personalization transfer. */
    private val B_SIZE get() = if (onPhone) "size-phone" else "size-pc"
    /** What's picked on the tab now, as a preset (not saved). */
    fun now(name: String, key: String = "") = Preset(key, name, Music.look,
        Prefs.text(Themes.PREF, Themes.STANDARD).takeIf { Themes.known(it) } ?: Themes.STANDARD,
        // (the visualizer around the cover is the middle one when it is on: a preset saved with it kept the one under it instead)
        // (the effects picked, with their colours; with Look's own effects on none are part of it, as the owner asked, 29 Dec 2026)
        UiLayouts.current.key, LookFx.ownOn(), if (LookFx.ownOn()) "" else Prefs.text(LookFx.PICK), Music.npFallback, Around.style().ifEmpty { Vis.nowStyle() },
        Vis.nowDual(), Vis.nowBottom(), Music.wrappedStyle, LyricsCards.picked(), Prefs.text(Vis.COLOR), more = moreNow())

    /** A scene from Scenes from the cover kept as a preset of yours, to use outside the scenes: its effects and two
     *  visualizers, on the Now playing look in the cover's colours (as the scene is drawn); the theme, layout, Wrapped and
     *  lyrics card styles are the ones on now. false: one of yours has that name already. */
    /** One made elsewhere (8.0, Copy to…: from a lyrics card or a Wrapped style), kept with yours. */
    fun add(p: Preset) { Prefs.setText(PREF, (mine() + p).joinToString("\n") { encode(it) }); applied++ }
    fun addScene(name: String, s: org.omarchy.music.CoverSceneRules.Scene, from: String = ""): Boolean {
        val list = mine()
        if (list.any { it.name == name }) return false
        val n = now(name, "mypreset-" + System.currentTimeMillis().toString(36))
        val (fx, vis, dual, bottom) = sceneParts(s)
        val p = Preset(n.key, n.name, Looks.NOW_PLAYING, n.theme, n.layout, false, fx as String, n.npFallback, vis as String, dual as Boolean, bottom as String, n.wrapped, n.card, s.visColor.ifEmpty { "cover" }, from, n.more?.copy(one = null, part = null, bottom = null))
        Prefs.setText(PREF, (list + p).joinToString("\n") { encode(it) })
        Copied.mark(p.key, Copied.SCENE)   // (8.2: listed under "Scenes copied to presets")
        applied++
        return true
    }

    /** The tab's choices saved under name (over the one with key, when it's given). */
    fun save(name: String, key: String? = null): Preset {
        val list = mine()
        val n = now(name.trim().ifEmpty { "My preset" }, key ?: ("mypreset-" + System.currentTimeMillis().toString(36)))
        // (saved over: the sizes it has for your other device stay in it)
        val p = Preset(n.key, n.name, n.look, n.theme, n.layout, n.own, n.fx, n.npFallback, n.npVis, n.dual, n.npBottom, n.wrapped, n.card, n.visColor,
            more = n.more?.over(list.firstOrNull { it.key == n.key }?.more))
        val at = list.indexOfFirst { it.key == p.key }
        val next = if (at >= 0) list.toMutableList().also { it[at] = p } else list + p
        Prefs.setText(PREF, next.joinToString("\n") { encode(it) })
        return p
    }

    fun delete(key: String) {
        MadeSync.forget(key)
        Prefs.setText(PREF, mine().filter { it.key != key }.joinToString("\n") { encode(it) })
        if (editing == key) editing = null
    }

    /** Puts every choice of the preset on (the ones it names that are gone now, a deleted look say, are left as they are). */
    /** skip: the kinds of choice left as they are (Personalization Preset Shuffle's "Leave out of the shuffle":
     *  [org.omarchy.music.PresetShuffleRules.PARTS]). Picking a preset yourself leaves nothing out. */
    /** The last preset put on (picked, or by Preset Shuffle or the time of day): Save edits to… offers it first. */
    var lastApplied: String = ""

    fun apply(key: String, skip: Set<String> = emptySet()) {
        val p0 = of(key) ?: return
        // (8.0: a ready-made look, theme, layout, visualizer, colour, Wrapped style or card you edited: yours is put on in its place)
        val p = Preset(p0.key, p0.name, Replaced.of(Favs.LOOKS, p0.look), Replaced.of(Favs.THEMES, p0.theme), Replaced.of(Favs.LAYOUTS, p0.layout), p0.own, p0.fx,
            p0.npFallback, Replaced.of(Favs.VIS, p0.npVis), p0.dual, Replaced.of(Favs.VIS, p0.npBottom), Replaced.of(Favs.WRAPPED, p0.wrapped), Replaced.of(Favs.CARDS, p0.card),
            Replaced.of(Favs.VIS_COLOURS, p0.visColor), more = p0.more)
        lastApplied = key
        CoverScene.unpin()   // (8.2: a scene kept on from a playlist gives way to the preset)
        // Follows the cover: its scenes on (any other preset: off). It changes colours, effects and visualizers with each
        // song, on the Glass theme, and leaves your layout alone.
        val cover = p.key == CoverScene.PRESET || p.key == CoverScene.GLASS_PRESET
        Prefs.set(CoverScene.ON, p.key == CoverScene.PRESET)
        Prefs.set(CoverScene.GLASS, p.key == CoverScene.GLASS_PRESET)   // Glass cover: the cover blurred behind everything
        val skip = if (cover) skip + "layout" else skip
        if ("theme" !in skip && Themes.known(p.theme)) Prefs.setText(Themes.PREF, p.theme)
        if ("effects" !in skip && !cover) { Prefs.set(LookFx.OWN, p.own); if (!p.own) Prefs.setText(LookFx.PICK, p.fx) }   // (saved with the look's own: your picks stay as they are)
        // (8.2.2) Glass cover: the effects and the visualizer round the cover left on by the preset before it are cleared
        // (it wore that preset's kites and outline). Your own visualizers and layout still stay; if the one before
        // had only a visualizer round the cover, the ring comes back so there is one.
        if (p.key == CoverScene.GLASS_PRESET) {
            if ("effects" !in skip) { Prefs.set(LookFx.OWN, false); Prefs.setText(LookFx.PICK, "") }
            if ("visualizer" !in skip && !Prefs.on(org.omarchy.music.PresetVisRules.KEEP_MIDDLE)) {
                Around.set("")
                if (Prefs.text(Vis.NOW, "slim") == "off") Prefs.setText(Vis.NOW, p.npVis)
            }
        }
        if ("visualizer" !in skip && !cover) {
            // Presets leave my middle / bottom visualizer (PresetVisRules): yours kept where its switch is on
            val VR = org.omarchy.music.PresetVisRules
            val keepM = Prefs.on(VR.KEEP_MIDDLE); val keepB = Prefs.on(VR.KEEP_BOTTOM)
            val around = Around.isAround(p.npVis)
            val pv = if (around) "" else p.npVis
            if (!keepM) Around.set(if (around) p.npVis else "")
            if (!keepM && !keepB) {
                if (pv.isNotBlank()) Prefs.setText(Vis.NOW, pv)
                // (8.1) one round the cover and none along the bottom: the style left from before is not drawn under it
                else if (around && (!p.dual || p.npBottom.isBlank())) Prefs.setText(Vis.NOW, "off")
                Prefs.set(Vis.NOW_DUAL, p.dual)
                if (p.npBottom.isNotBlank()) Prefs.setText(Vis.NOW_BOTTOM, p.npBottom)
            } else {
                val yours = Vis.stored()
                val t = VR.mix(yours, org.omarchy.music.PresetVisRules.Trio(pv.ifBlank { yours.now }, p.dual, p.npBottom.ifBlank { yours.bottom }), keepM, keepB, Vis::isBottomStyle)
                Prefs.setText(Vis.NOW, t.now); Prefs.set(Vis.NOW_DUAL, t.dual); Prefs.setText(Vis.NOW_BOTTOM, t.bottom)
            }
        }
        // Vibrancy, the visualizers' strength and own colours, the clip style. A ready-made one has none: yours stay (while the
        // shuffle runs, the ones you had when it was turned on, not the last preset's)
        val kept = if (p.more == null && shuffleOn()) before() else emptyMap()
        val keepOne = Prefs.on(org.omarchy.music.PresetVisRules.KEEP_MIDDLE); val keepTwo = Prefs.on(org.omarchy.music.PresetVisRules.KEEP_BOTTOM)
        if ("look" !in skip) (p.more?.vibrancy ?: kept["vib"]?.toIntOrNull())?.let { Prefs.setNum(org.omarchy.music.VibrancyRules.PREF, it / 100f) }
        if ("visualizer" !in skip && !cover && !(keepOne && keepTwo)) (p.more?.strength ?: kept["strength"]?.toIntOrNull())?.let { Prefs.setNum(Vis.NOW_STRENGTH, it / 100f) }
        if ("viscolor" !in skip && !cover) p.more?.let { m ->
            fun put(style: String, c: String?, kept: Boolean) { if (c != null && style.isNotBlank() && !kept) Vis.setColorFor(style, Replaced.of(Favs.VIS_COLOURS, c)) }
            val low = Vis.isBottomStyle(p.npVis)
            put(p.npVis, m.one, if (low) keepTwo else keepOne); put(p.npVis + "#bottom", m.part, keepTwo); put(p.npBottom, m.bottom, keepTwo)
        }
        if ("card" !in skip) p.more?.clip?.let { Prefs.setText(org.omarchy.music.ClipRules.STYLE, it) }
        if ("wrapped" !in skip && p.wrapped.isNotBlank() && WS.STYLES.any { it.first == p.wrapped }) Music.chooseWrappedStyle(p.wrapped)
        if ("card" !in skip && p.card.isNotBlank()) LyricsCards.pick(p.card)
        // (one of yours saved with the visualizer's own colour puts that back; a ready-made one with none leaves yours)
        if ("viscolor" !in skip && (p.visColor.isNotBlank() || p.mine) && !cover) Prefs.setText(Vis.COLOR, p.visColor)
        if ("nowplaying" !in skip) Music.chooseNpFallback(p.npFallback)
        if ("look" !in skip && Looks.known(p.look)) Music.chooseLook(p.look) else Music.applyLook()
        if ("layout" !in skip && UiLayouts.all().any { it.key == p.layout }) UiLayouts.choose(p.layout)
        applied++
        // The sizes, this device's (one without them leaves yours; while the shuffle runs, the ones you had when it was turned
        // on). Last: a new Size of everything has the phone draw its screen again
        if ("size" !in skip) (p.more?.sizes(onPhone) ?: if (shuffleOn()) org.omarchy.music.PresetMoreRules.Sizes.read(before()[B_SIZE]) else null)?.let { putSizes(it) }
    }

    /** The kinds of choice Personalization Preset Shuffle leaves as you set them. */
    private const val SHUFFLE_SKIP = "preset_shuffle_skip"
    fun shuffleSkip(): Set<String> = org.omarchy.music.PresetShuffleRules.read(Prefs.text(SHUFFLE_SKIP))
    fun toggleShuffleSkip(part: String) {
        Prefs.setText(SHUFFLE_SKIP, org.omarchy.music.PresetShuffleRules.write(org.omarchy.music.PresetShuffleRules.toggled(shuffleSkip(), part)))
    }

    /** Personalization Preset Shuffle: on, a different favourite preset (★) is put on every 5, 10, 15 or 30 minutes; only
     *  favourites. When it last switched is kept, so closing the app doesn't start the wait over. */
    const val SHUFFLE = "preset_shuffle"
    private const val SHUFFLE_AT = "preset_shuffle_at"
    private const val SHUFFLE_LAST = "preset_shuffle_last"
    private const val SHUFFLE_MIN = "preset_shuffle_minutes"
    val SHUFFLE_TIMES = listOf(5, 10, 15, 30)
    fun shuffleOn() = Prefs.on(SHUFFLE)
    fun shuffleMinutes() = Prefs.text(SHUFFLE_MIN, "15").toIntOrNull()?.takeIf { it in SHUFFLE_TIMES } ?: 15
    fun setShuffleMinutes(m: Int) { Prefs.setText(SHUFFLE_MIN, m.toString()) }
    // (Preset Shuffle and Presets by time of day both put presets on: one at a time, or they undid each other)
    fun setShuffle(on: Boolean) {
        if (on && todOn()) { Prefs.set(TOD, false); applied++; Music.toast("By time of day turned off: Personalization shuffle takes over") }
        val was = shuffleOn()
        if (on && !was) keepYours()   // (8.2.1) what you had set, to come back when the shuffle is turned off
        Prefs.set(SHUFFLE, on)
        if (on) shuffleNext() else if (was) backToYours()
    }

    // ---- (8.2.1) the shuffle borrows the app: what you had set is kept, and comes back when it is turned off ----
    /** What you had when the shuffle was turned on ("": nothing kept): each choice the shuffle changes, as "name=value" lines. */
    const val BEFORE = "preset_shuffle_before"
    private const val B_SCENES = "scenes"
    private fun before(): Map<String, String> = Prefs.text(BEFORE).lines().mapNotNull { l -> l.indexOf('=').takeIf { it > 0 }?.let { l.substring(0, it) to l.substring(it + 1) } }.toMap()
    private fun keepYours() {
        val m = linkedMapOf("look" to Music.look, "theme" to Prefs.text(Themes.PREF, Themes.STANDARD), "layout" to UiLayouts.current.key,
            "own" to (if (LookFx.ownOn()) "1" else "0"), "fx" to clean(Prefs.text(LookFx.PICK)), "fallback" to Music.npFallback,
            "around" to Prefs.text(Around.PREF), "vis" to Prefs.text(Vis.NOW, "slim"), "dual" to (if (Prefs.on(Vis.NOW_DUAL)) "1" else "0"), "bottom" to Prefs.text(Vis.NOW_BOTTOM, "slim"),
            "wrapped" to Music.wrappedStyle, "card" to LyricsCards.picked(), "viscolor" to Prefs.text(Vis.COLOR),
            "vib" to percent(Vibrancy.amount).toString(), "strength" to percent(Vis.nowStrength()).toString(), "clip" to Prefs.text(org.omarchy.music.ClipRules.STYLE), "viscolors" to Prefs.text(Vis.COLOR_FOR), B_SIZE to sizesNow().write(),
            B_SCENES to (if (CoverScene.on()) "1" else "0"), "glass" to (if (CoverScene.glassOn()) "1" else "0"), "pin" to CoverScene.pinKey())
        Prefs.setText(BEFORE, m.entries.joinToString("\n") { it.key + "=" + it.value })
    }
    /** Whether Scenes from the cover is on as you set it: while the shuffle runs it is kept on but does nothing, so the
     *  switch shows what you set, not what the shuffle made of it. */
    fun scenesWanted(): Boolean = if (shuffleOn()) before()[B_SCENES]?.let { it == "1" } ?: CoverScene.on() else CoverScene.on()
    /** The switch turned while the shuffle runs: noted for when the shuffle is turned off; nothing changes now. false: the shuffle is off. */
    fun wantScenes(on: Boolean): Boolean {
        if (!shuffleOn()) return false
        val m = before().ifEmpty { keepYours(); before() }
        Prefs.setText(BEFORE, (m + (B_SCENES to if (on) "1" else "0")).entries.joinToString("\n") { it.key + "=" + it.value }); applied++
        return true
    }
    private fun backToYours() {
        val m = before(); if (m.isEmpty()) return
        Prefs.setText(BEFORE, "")
        CoverScene.unpin(); Prefs.set(CoverScene.ON, false); Prefs.set(CoverScene.GLASS, false)
        m["theme"]?.takeIf { Themes.known(it) }?.let { Prefs.setText(Themes.PREF, it) }
        m["own"]?.let { Prefs.set(LookFx.OWN, it == "1") }; m["fx"]?.let { Prefs.setText(LookFx.PICK, it) }
        m["around"]?.let { Around.set(it) }; m["vis"]?.let { Prefs.setText(Vis.NOW, it) }
        m["dual"]?.let { Prefs.set(Vis.NOW_DUAL, it == "1") }; m["bottom"]?.let { Prefs.setText(Vis.NOW_BOTTOM, it) }
        m["viscolor"]?.let { Prefs.setText(Vis.COLOR, it) }
        m["vib"]?.toIntOrNull()?.let { Prefs.setNum(org.omarchy.music.VibrancyRules.PREF, it / 100f) }; m["strength"]?.toIntOrNull()?.let { Prefs.setNum(Vis.NOW_STRENGTH, it / 100f) }
        m["clip"]?.let { Prefs.setText(org.omarchy.music.ClipRules.STYLE, it) }; m["viscolors"]?.let { Prefs.setText(Vis.COLOR_FOR, it) }
        m["wrapped"]?.takeIf { w -> WS.STYLES.any { it.first == w } }?.let { Music.chooseWrappedStyle(it) }
        m["card"]?.takeIf { it.isNotBlank() }?.let { LyricsCards.pick(it) }
        m["fallback"]?.let { Music.chooseNpFallback(it) }
        m["look"]?.takeIf { Looks.known(it) }?.let { Music.chooseLook(it) }
        m["layout"]?.takeIf { l -> UiLayouts.all().any { it.key == l } && l != UiLayouts.current.key }?.let { UiLayouts.choose(it) }
        Prefs.set(CoverScene.GLASS, m["glass"] == "1")
        val pin = m["pin"].orEmpty()
        if (m[B_SCENES] == "1") CoverScene.set(true) else if (pin.isEmpty() || !CoverScene.pin(pin)) Music.applyLook()
        applied++
        org.omarchy.music.PresetMoreRules.Sizes.read(m[B_SIZE])?.let { putSizes(it) }
    }
    /** The ones it goes through (8.2: presets, scenes, energy scenes or all of them; your favourites, or the playlists
     *  you chose): [LookLists.pool]. */
    fun shufflePool(): List<String> = todList()?.items?.filter { LookLists.exists(it) } ?: LookLists.pool()
    /** Whether something is being gone through: the shuffle is on, or this part of the day has a playlist. */
    private fun shuffling() = shuffleOn() || todList() != null
    /** Puts on the next one: any of them but the one it put on last. */
    fun shuffleNext() {
        val last = Prefs.text(SHUFFLE_LAST).let { if (it.startsWith("p:") || it.startsWith("s:")) it else "p:$it" }
        val item = org.omarchy.music.LookListRules.next(shufflePool(), last) ?: return
        Prefs.setText(SHUFFLE_LAST, item)
        Prefs.setText(SHUFFLE_AT, System.currentTimeMillis().toString())
        LookLists.putOn(item, shuffleSkip())   // what you left out of the shuffle stays as you set it (a preset's parts)
    }
    /** Called every so often while the app is open: the next one when its minutes have gone by (not while you edit one). */
    fun shuffleTick() {
        if (!shuffling() || editing != null) return
        val at = Prefs.text(SHUFFLE_AT).toLongOrNull() ?: 0L
        if (org.omarchy.music.LookListRules.due(LookLists.every(), at, System.currentTimeMillis())) shuffleNext()
    }
    /** Called with the song playing whenever it changes: "Every song change" puts the next one on with each new song
     *  (not for the song already playing when the app opens). */
    private val NO_SONG = Any()
    private var songSeen: Any? = NO_SONG
    fun shuffleSong(id: Any?) {
        val first = songSeen === NO_SONG; val same = songSeen == id
        songSeen = id
        if (first || same || id == null || !shuffling() || editing != null) return
        if (LookLists.every() == org.omarchy.music.LookListRules.SONG) shuffleNext()
    }

    // ---- Presets by time of day (TimeOfDayRules) ----
    const val TOD = "preset_by_time"
    private const val TOD_LAST = "preset_by_time_last"
    fun todOn() = Prefs.on(TOD)
    fun todPreset(part: String): String = Prefs.text("preset_time_$part")
    fun setTodPreset(part: String, key: String) { Prefs.setText("preset_time_$part", key); Prefs.setText(TOD_LAST, ""); todTick() }
    fun setTod(on: Boolean) {
        if (on && shuffleOn()) { Prefs.set(SHUFFLE, false); backToYours(); applied++; Music.toast("Personalization shuffle turned off: By time of day takes over") }
        Prefs.set(TOD, on); Prefs.setText(TOD_LAST, ""); todTick()
    }
    /** Called every so often while the app is open: this part of the day's preset put on when the part begins. */
    fun todTick() {
        if (editing != null) return
        val now = java.time.LocalDateTime.now(); val part = org.omarchy.music.TimeOfDayRules.part(now.hour)
        val key = todPreset(part)
        if (!org.omarchy.music.TimeOfDayRules.due(todOn(), key, part, now.dayOfYear, Prefs.text(TOD_LAST))) return
        Prefs.setText(TOD_LAST, "$part@${now.dayOfYear}")
        val T = org.omarchy.music.TimeOfDayRules
        when (T.kind(key)) {
            T.SCENE_KIND -> CoverScene.pin(T.keyOf(key))   // a scene or an energy scene: on as its preview shows it
            T.LIST_KIND -> shuffleNext()                    // a playlist: one of it now, the next as often as Change every says
            else -> if (of(key) != null) apply(key)
        }
    }
    /** (8.2) The playlist this part of the day goes through (null: none, or it is off). */
    fun todList(): org.omarchy.music.LookListRules.Playlist? {
        if (!todOn()) return null
        val id = org.omarchy.music.TimeOfDayRules.listNow(true, todPreset(org.omarchy.music.TimeOfDayRules.part(java.time.LocalDateTime.now().hour))) ?: return null
        return LookLists.all().firstOrNull { it.id == id }
    }

    /** Everything a preset holds, in words: what saving one now would keep, and so what putting it on changes. */
    fun holds(p: Preset): String {
        val lay = UiLayouts.all().firstOrNull { it.key == p.layout }?.name ?: p.layout
        val names = LookFx.keys(p.fx.split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()).map { k -> LookFx.MENU.firstOrNull { it.first == k }?.second ?: k }
        val fx = if (p.own) "the look's own effects" else if (names.isEmpty()) "no effects"
            else "${names.size} effect${if (names.size != 1) "s" else ""}, each with its colour (${names.joinToString(", ")})"
        val look = Looks.ALL.firstOrNull { it.first == p.look }?.second ?: p.look
        fun vis(k: String) = when {
            k.isBlank() -> "none"
            Around.isAround(k) -> "around the cover (${Around.name(k)})"
            else -> (Vis.MIDDLE_STYLES + Vis.BOTTOM_STYLES).firstOrNull { it.first == k }?.second ?: k
        }
        return listOfNotNull("$look look", "${Themes.of(p.theme)?.name ?: p.theme} theme", "$lay layout", fx,
            "Now playing's visualizer: ${vis(p.npVis)}", if (p.dual) "a second one at the bottom: ${vis(p.npBottom)}" else null,
            "the visualizers' colours" + (p.more?.strength?.let { " and strength ($it%)" } ?: ""), p.more?.vibrancy?.let { "Vibrancy at $it%" },
            if (p.more?.clip != null) "your Wrapped, lyrics card and song clip styles" else "your Wrapped and lyrics card styles",
            p.more?.sizes(onPhone)?.let { "this $DEVICE's sizes (everything ${it.all}%, Now playing ${it.now}%, its visualizer ${it.vis}%, the album cover ${it.cover}%)" }).joinToString(" · ")
    }

    /** One preset's short summary for its menu. */
    fun describe(key: String): String {
        val p = of(key) ?: return ""
        val lay = UiLayouts.all().firstOrNull { it.key == p.layout }?.name ?: p.layout
        val n = LookFx.keys(p.fx.split(';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()).size
        val fx = if (p.own) "the look's own effects" else if (n == 0) "no effects" else "$n effects"
        val look = Looks.ALL.firstOrNull { it.first == p.look }?.second ?: p.look
        return "$look look, ${Themes.of(p.theme)?.name ?: p.theme} theme, $lay layout, $fx"
    }
}
