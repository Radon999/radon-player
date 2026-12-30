package org.omarchy.music.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.clickable
import org.omarchy.music.openIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import org.omarchy.music.Music
import org.omarchy.music.Listening
import org.omarchy.music.Wrapped
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// The slides' colours, a slide each in turn (the desktop's s0 to s7), and the second colour
// each one glows with in its top corner.
private val MAGENTA = Color(0xFFBB9AF7); private val YELLOW = Color(0xFFE0AF68); private val BLUE = Color(0xFF2AC3DE)
private val CYAN = Color(0xFF7DCFFF); private val ORANGE = Color(0xFFFF9E64)
private val SLIDE: List<Color> get() = listOf(C.accent, MAGENTA, C.green, YELLOW, C.red, BLUE, CYAN, ORANGE)
private val GLOW: List<Color> get() = listOf(MAGENTA, CYAN, YELLOW, C.red, MAGENTA, C.green, BLUE, YELLOW)
private val NEON_SLIDE = listOf(MAGENTA, CYAN, Color(0xFF1FFF6E), YELLOW, Color(0xFFFF2A6D), BLUE, CYAN, ORANGE)
private val NEON_GLOW = listOf(CYAN, MAGENTA, BLUE, MAGENTA, CYAN, MAGENTA, Color(0xFF1FFF6E), MAGENTA)

/** A Wrapped style you made (Settings › Personalization › Make your own › Wrapped): its colours (the background, text,
 *  muted text, accent, and a colour for each slide in turn), how the slides glow, its type, corners, covers, bars, and
 *  the stars and effects drawn behind every slide. */
data class MyWrap(val key: String, val name: String, val bg: Long, val fg: Long, val muted: Long, val accent: Long,
                  val slides: List<Long>, val gradients: Boolean = true, val glow: Float = 0.5f, val neonText: Boolean = false,
                  val heavy: Boolean = true, val textScale: Float = 1f, val corners: Int = 6, val roundCovers: Boolean = false,
                  val fx: Set<String> = emptySet(), val stars: Boolean = false, val bar: Float = 5f, val tiles: Boolean = true,
                  val coverSize: Float = 1f, val spacing: Float = 1f) {
    fun encode() = listOf(key, name.replace('|', '/'), bg.toString(16), fg.toString(16), muted.toString(16), accent.toString(16),
        slides.joinToString(",") { it.toString(16) }, gradients, glow, neonText, heavy, textScale, corners, roundCovers,
        fx.joinToString(","), stars, bar, tiles, coverSize, spacing).joinToString("|")
}

/** 4.0.14: thirty ready-made Wrapped styles, one for each of the new looks: its colours, a colour for each slide in
 *  turn, and its own effect behind every slide. They are styles like the ones you make, only they come with the app. */
val WRAPS_BUILT: List<MyWrap> = listOf(
    MyWrap("wrap-stainedglass", "Stained glass", 0xFF0F0B1E, 0xFFF3EEFF, 0xFF9A8FC0, 0xFFFFD23F, listOf(0xFFFFD23F, 0xFFE23D5A, 0xFF2F8FFF, 0xFF37D67A),
        gradients = true, glow = 0.45f, heavy = true, corners = 3, roundCovers = false, fx = setOf("sunbeams"), bar = 12f, tiles = true, coverSize = 1.1f, spacing = 1.05f),
    MyWrap("wrap-patina", "Copper patina", 0xFF2A1A12, 0xFFF6E9DD, 0xFFB89A84, 0xFF3FD0B0, listOf(0xFF3FD0B0, 0xFFC97B4A, 0xFF7FE3CF, 0xFFF2D0A9),
        gradients = true, glow = 0.45f, heavy = false, corners = 7, roundCovers = false, fx = setOf("patina"), bar = 3f, tiles = true, coverSize = 0.9f, spacing = 1f),
    MyWrap("wrap-blueprint", "Blueprint", 0xFF0F3D7A, 0xFFEAF2FF, 0xFF9DB9E0, 0xFFE8F1FF, listOf(0xFFE8F1FF, 0xFF7FB2FF, 0xFFFFFFFF, 0xFFBFD9FF),
        gradients = true, glow = 0.45f, heavy = false, corners = 0, roundCovers = false, fx = setOf("draft"), bar = 5f, tiles = false, coverSize = 1f, spacing = 1.15f),
    MyWrap("wrap-terrazzo", "Terrazzo", 0xFFF4EFE6, 0xFF2E2A26, 0xFF7C746A, 0xFFC8553D, listOf(0xFFC8553D, 0xFF3D7A8A, 0xFFE2A53B, 0xFF8C6BB1),
        gradients = true, glow = 0.25f, heavy = true, corners = 10, roundCovers = true, fx = setOf("chips"), bar = 8f, tiles = true, coverSize = 1.1f, spacing = 0.9f),
    MyWrap("wrap-artdeco", "Art deco", 0xFF0C1B1A, 0xFFF5EBD0, 0xFFA89F7E, 0xFFE8C25A, listOf(0xFFE8C25A, 0xFF1F8A7A, 0xFFF5EBD0, 0xFFB8862B),
        gradients = false, glow = 0.45f, heavy = true, corners = 0, roundCovers = false, fx = setOf("fans"), bar = 12f, tiles = true, coverSize = 0.9f, spacing = 1.05f),
    MyWrap("wrap-bauhaus", "Bauhaus", 0xFFF2EDE0, 0xFF1A1A1A, 0xFF6B6B6B, 0xFFE63329, listOf(0xFFE63329, 0xFF1F5FBF, 0xFFF5C518, 0xFF1A1A1A),
        gradients = true, glow = 0.25f, heavy = true, corners = 0, roundCovers = false, fx = setOf("shapes"), bar = 3f, tiles = false, coverSize = 1f, spacing = 1f),
    MyWrap("wrap-jade", "Jade", 0xFF0B2A22, 0xFFE8F7EE, 0xFF8DB5A2, 0xFF9FE8B8, listOf(0xFF9FE8B8, 0xFF3FBF8A, 0xFFD7F5E3, 0xFF1E8F6A),
        gradients = true, glow = 0.45f, heavy = false, corners = 12, roundCovers = true, fx = setOf("swirls"), bar = 5f, tiles = true, coverSize = 1.1f, spacing = 1.15f),
    MyWrap("wrap-coralreef", "Coral reef", 0xFF06283A, 0xFFEAF8FF, 0xFF86B4C8, 0xFFFF7A6B, listOf(0xFFFF7A6B, 0xFFFFC857, 0xFF2EC4B6, 0xFFFF4F79),
        gradients = true, glow = 0.45f, heavy = false, corners = 16, roundCovers = true, fx = setOf("coral"), bar = 8f, tiles = true, coverSize = 0.9f, spacing = 0.9f),
    MyWrap("wrap-amber", "Amber", 0xFF2B1500, 0xFFFFF3DC, 0xFFC9A36B, 0xFFFFB000, listOf(0xFFFFB000, 0xFFFF7A00, 0xFFFFE08A, 0xFFC85A00),
        gradients = true, glow = 0.45f, heavy = true, corners = 13, roundCovers = true, fx = setOf("drops"), bar = 12f, tiles = false, coverSize = 1f, spacing = 1.05f),
    MyWrap("wrap-inkwash", "Ink wash", 0xFFF3EFE7, 0xFF1D1D1D, 0xFF77736B, 0xFFB3261E, listOf(0xFFB3261E, 0xFF1D1D1D, 0xFF6B6B6B, 0xFFB3261E),
        gradients = false, glow = 0.25f, heavy = false, corners = 1, roundCovers = false, fx = setOf("blots"), bar = 3f, tiles = true, coverSize = 1.1f, spacing = 1f),
    MyWrap("wrap-denim", "Denim", 0xFF1E3557, 0xFFEDF2FA, 0xFF9FB2CC, 0xFFF2A93B, listOf(0xFFF2A93B, 0xFF6FA8FF, 0xFFFFFFFF, 0xFFF2A93B),
        gradients = true, glow = 0.45f, heavy = true, corners = 4, roundCovers = false, fx = setOf("weave"), bar = 5f, tiles = true, coverSize = 0.9f, spacing = 1.15f),
    MyWrap("wrap-velvet", "Velvet theatre", 0xFF3A0714, 0xFFFFEFE6, 0xFFC99AA0, 0xFFF2C14E, listOf(0xFFF2C14E, 0xFFC8102E, 0xFFFFD98A, 0xFF8A1030),
        gradients = true, glow = 0.45f, heavy = true, corners = 6, roundCovers = false, fx = setOf("drapes"), bar = 8f, tiles = false, coverSize = 1f, spacing = 0.9f),
    MyWrap("wrap-glacier", "Glacier cave", 0xFF061A2E, 0xFFEAF8FF, 0xFF8FB6CC, 0xFF7FE7FF, listOf(0xFF7FE7FF, 0xFF3FA9F5, 0xFFE6FBFF, 0xFF2B6CB0),
        gradients = true, glow = 0.45f, heavy = false, corners = 2, roundCovers = false, fx = setOf("icicles"), bar = 12f, tiles = true, coverSize = 1.1f, spacing = 1.05f),
    MyWrap("wrap-obsidian", "Obsidian", 0xFF0A0A0D, 0xFFEDEDF2, 0xFF8A8A96, 0xFFFF5A3C, listOf(0xFFFF5A3C, 0xFF8A8A96, 0xFFFFB199, 0xFFB01E0A),
        gradients = true, glow = 0.45f, heavy = true, corners = 0, roundCovers = false, fx = setOf("facets"), bar = 3f, tiles = true, coverSize = 0.9f, spacing = 1f),
    MyWrap("wrap-tropical", "Tropical punch", 0xFFFFF4D6, 0xFF3A2030, 0xFF8A6A70, 0xFFE8336D, listOf(0xFFE8336D, 0xFFFF9F1C, 0xFF2EC4B6, 0xFF8AC926),
        gradients = false, glow = 0.25f, heavy = true, corners = 20, roundCovers = true, fx = setOf("slices"), bar = 5f, tiles = false, coverSize = 1f, spacing = 1.15f),
    MyWrap("wrap-carnival", "Carnival", 0xFF1B1464, 0xFFFFF8E8, 0xFFB3ACD9, 0xFFFFD400, listOf(0xFFFFD400, 0xFFFF3B6B, 0xFF2ED1FF, 0xFF5BE36A),
        gradients = true, glow = 0.45f, heavy = true, corners = 8, roundCovers = true, fx = setOf("bunting"), bar = 8f, tiles = true, coverSize = 1.1f, spacing = 0.9f),
    MyWrap("wrap-origami", "Origami", 0xFFF7F5F0, 0xFF26282B, 0xFF7B7F85, 0xFFE8590C, listOf(0xFFE8590C, 0xFF2B6CB0, 0xFFF2B705, 0xFF26282B),
        gradients = true, glow = 0.25f, heavy = false, corners = 0, roundCovers = false, fx = setOf("cranes"), bar = 12f, tiles = true, coverSize = 0.9f, spacing = 1.05f),
    MyWrap("wrap-marble", "Marble hall", 0xFFEEEDEA, 0xFF222326, 0xFF7A7C82, 0xFF8A6D1D, listOf(0xFF8A6D1D, 0xFF6C7078, 0xFFC9A44A, 0xFF222326),
        gradients = true, glow = 0.25f, heavy = false, corners = 2, roundCovers = false, fx = setOf("veins"), bar = 3f, tiles = false, coverSize = 1f, spacing = 1f),
    MyWrap("wrap-moss", "Moss and stone", 0xFF22261F, 0xFFECEFE4, 0xFF9AA38C, 0xFFB5D46A, listOf(0xFFB5D46A, 0xFF7FA650, 0xFFD9E4B8, 0xFF8A8F7C),
        gradients = true, glow = 0.45f, heavy = false, corners = 11, roundCovers = true, fx = setOf("pebbles"), bar = 5f, tiles = true, coverSize = 1.1f, spacing = 1.15f),
    MyWrap("wrap-peacock", "Peacock", 0xFF0A1440, 0xFFEEF2FF, 0xFF97A2D6, 0xFF2FE0C2, listOf(0xFF2FE0C2, 0xFF1E6BFF, 0xFFB58CFF, 0xFFFFD166),
        gradients = false, glow = 0.45f, heavy = true, corners = 14, roundCovers = true, fx = setOf("shimmer"), bar = 8f, tiles = true, coverSize = 0.9f, spacing = 0.9f),
    MyWrap("wrap-lighthouse", "Lighthouse", 0xFF0B1626, 0xFFEEF3FA, 0xFF8FA3BD, 0xFFFFE28A, listOf(0xFFFFE28A, 0xFFFF6B5A, 0xFFFFFFFF, 0xFF5FA8D3),
        gradients = true, glow = 0.45f, heavy = false, corners = 4, roundCovers = false, fx = setOf("lighthouse"), bar = 12f, tiles = false, coverSize = 1f, spacing = 1.05f),
    MyWrap("wrap-teahouse", "Tea house", 0xFFF2EBDD, 0xFF2B2A22, 0xFF7C7766, 0xFF5E7D2B, listOf(0xFF5E7D2B, 0xFFA3B86C, 0xFFC46A3C, 0xFF2B2A22),
        gradients = true, glow = 0.25f, heavy = false, corners = 6, roundCovers = false, fx = setOf("vapour"), bar = 3f, tiles = true, coverSize = 1.1f, spacing = 1f),
    MyWrap("wrap-crayon", "Crayon box", 0xFFFFFDF7, 0xFF222222, 0xFF707070, 0xFF2F6FED, listOf(0xFF2F6FED, 0xFFF23B3B, 0xFFF7C325, 0xFF27AE60),
        gradients = true, glow = 0.25f, heavy = true, corners = 12, roundCovers = true, fx = setOf("scribbles"), bar = 5f, tiles = true, coverSize = 0.9f, spacing = 1.15f),
    MyWrap("wrap-lanternfest", "Lantern festival", 0xFF140A2E, 0xFFFFF2E6, 0xFFBFA6C9, 0xFFFF9F45, listOf(0xFFFF9F45, 0xFFFF5C8A, 0xFFFFD27A, 0xFFB26BFF),
        gradients = true, glow = 0.45f, heavy = false, corners = 16, roundCovers = true, fx = setOf("lanterns"), bar = 8f, tiles = false, coverSize = 1f, spacing = 0.9f),
    MyWrap("wrap-cartridge", "Game cartridge", 0xFF2B2D3A, 0xFFECECF4, 0xFFA2A5B8, 0xFF9D8CFF, listOf(0xFF9D8CFF, 0xFFE94F64, 0xFF53D8A8, 0xFFF2C94C),
        gradients = false, glow = 0.45f, heavy = true, corners = 1, roundCovers = false, fx = setOf("pixels"), bar = 12f, tiles = true, coverSize = 1.1f, spacing = 1.05f),
    MyWrap("wrap-glowshroom", "Glowshroom", 0xFF150B26, 0xFFF0EAFF, 0xFFA596C8, 0xFF5CF2E0, listOf(0xFF5CF2E0, 0xFFB46BFF, 0xFF9CFF6B, 0xFFFF7AD9),
        gradients = true, glow = 0.45f, heavy = false, corners = 18, roundCovers = true, fx = setOf("spores"), bar = 3f, tiles = true, coverSize = 0.9f, spacing = 1f),
    MyWrap("wrap-opal", "Opal", 0xFFF1F4F8, 0xFF262A36, 0xFF7C8497, 0xFF7A5CE0, listOf(0xFF7A5CE0, 0xFF5CC8D6, 0xFFF08FC0, 0xFFF2C879),
        gradients = true, glow = 0.25f, heavy = false, corners = 15, roundCovers = true, fx = setOf("shimmer"), bar = 5f, tiles = false, coverSize = 1f, spacing = 1.15f),
    MyWrap("wrap-foundry", "Rust and steel", 0xFF1C1F22, 0xFFE8EAEC, 0xFF949BA3, 0xFFFF7A2F, listOf(0xFFFF7A2F, 0xFFB0B6BD, 0xFFFFC08A, 0xFF8A4B1E),
        gradients = true, glow = 0.45f, heavy = true, corners = 0, roundCovers = false, fx = setOf("rivets"), bar = 8f, tiles = true, coverSize = 1.1f, spacing = 0.9f),
    MyWrap("wrap-plumwine", "Plum wine", 0xFF2A0A2E, 0xFFFCEBFA, 0xFFC29AC6, 0xFFFF8FB8, listOf(0xFFFF8FB8, 0xFFB03A8C, 0xFFFFD1E3, 0xFF7A1F6A),
        gradients = true, glow = 0.45f, heavy = false, corners = 14, roundCovers = true, fx = setOf("eddy"), bar = 12f, tiles = true, coverSize = 0.9f, spacing = 1.05f),
    MyWrap("wrap-kitesky", "Kite sky", 0xFFDDF1FF, 0xFF16324A, 0xFF5E7C96, 0xFFE8452C, listOf(0xFFE8452C, 0xFF2F80ED, 0xFFF2C94C, 0xFF27AE60),
        gradients = false, glow = 0.25f, heavy = true, corners = 10, roundCovers = true, fx = setOf("kites"), bar = 3f, tiles = false, coverSize = 1f, spacing = 1f),
) + WRAPS8   // 8.0: twenty-five more (Content8.kt)

/** The Wrapped styles you made, kept with the settings (Sync and backups carry them, added to the other device's). */
object MyWraps {
    const val PREF = "my_wrapped"
    private var from = "\u0000"; private var cache: List<MyWrap> = emptyList()
    fun all(): List<MyWrap> {
        val text = org.omarchy.music.Prefs.text(PREF)
        if (text != from) {
            cache = text.lines().mapNotNull { l -> runCatching { val p = l.split("|")
                MyWrap(p[0], p[1], p[2].toLong(16), p[3].toLong(16), p[4].toLong(16), p[5].toLong(16),
                    p[6].split(",").filter { it.isNotBlank() }.map { it.toLong(16) }.ifEmpty { listOf(p[5].toLong(16)) },
                    p[7].toBoolean(), p[8].toFloat(), p[9].toBoolean(), p[10].toBoolean(), p[11].toFloat(), p[12].toInt(), p[13].toBoolean(),
                    p.getOrElse(14) { "" }.split(",").filter { it.isNotBlank() }.toSet(), p.getOrElse(15) { "false" }.toBoolean(),
                    p.getOrElse(16) { "5" }.toFloat(), p.getOrElse(17) { "true" }.toBoolean(), p.getOrElse(18) { "1" }.toFloat(),
                    p.getOrElse(19) { "1" }.toFloat()) }.getOrNull() }
            from = text
        }
        return cache
    }
    fun style(key: String): MyWrap? = WRAPS_BUILT.firstOrNull { it.key == key } ?: all().firstOrNull { it.key == key }
    fun save(w: MyWrap): MyWrap {
        val keyed = if (w.key.startsWith("mywrap-")) w else w.copy(key = "mywrap-" + System.currentTimeMillis().toString(36))
        org.omarchy.music.Prefs.setText(PREF, (all().filter { it.key != keyed.key } + keyed).joinToString("\n") { it.encode() })
        return keyed
    }
    fun delete(key: String) {
        MadeSync.forget(key)
        org.omarchy.music.Prefs.setText(PREF, all().filter { it.key != key }.joinToString("\n") { it.encode() })
        if (Music.wrappedStyle == key) Music.chooseWrappedStyle("classic")
    }
    /** The one being made: Wrapped's preview in the maker draws this. */
    var draft by mutableStateOf<MyWrap?>(null)
}

/** Wrapped's styles: Classic (the one it had, and the default), Your look (the app's look in use, its stars and effects
 *  too), Neon, Minimal, Paper, Mono, a neon one per colour (black slides lit by it), and the ones you made. */
object WS {
    val STYLES: List<Pair<String, String>> get() = listOf("classic" to "Classic", "look" to "Your look", "neon" to "Neon",
        "minimal" to "Minimal", "paper" to "Paper", "mono" to "Mono", org.omarchy.music.SimplisticRules.STYLE to org.omarchy.music.SimplisticRules.STYLE_NAME) + Looks.NEON.map { (k, v) -> k to "Neon ${v.first.lowercase()}" } +
        WRAPS_BUILT.map { it.key to it.name } + MyWraps.all().map { it.key to "${it.name} (yours)" }
    private val style get() = Music.wrappedStyle
    private val my: MyWrap? get() = MyWraps.draft ?: if (style.startsWith("mywrap-") || style.startsWith("wrap-")) MyWraps.style(style) else null
    /** (9.1) Simplistic: the playing cover blurred behind see-through tiles, white writing (Your look too in Simplistic mode). */
    val simple: Boolean get() = my == null && (style == org.omarchy.music.SimplisticRules.STYLE || (style == "look" && Simplistic.shown))
    /** The Simple look (not the mode) as Your look: your stars and effects are over it. */
    val simpleLook: Boolean get() = my == null && style == "look" && Simplistic.look && !Simplistic.on
    private val look get() = my == null && style == "look" && !simple
    private val neon get() = if (my != null || look) null else Looks.NEON[style]?.second
    private val black get() = my == null && !look && !simple && (style == "neon" || style == "mono" || neon != null)
    val bg: Color get() = my?.let { Color(it.bg) } ?: if (simple) SIMPLE_BG else if (look) C.bg else if (style == "paper") Color(0xFFF2EBDD) else if (black) Color.Black else C.darker
    val fg: Color get() = my?.let { Color(it.fg) } ?: when { simple -> Color(0xFFF5F5F7); look -> C.fg; style == "paper" -> Color(0xFF1F1A14); style == "mono" -> Color.White; black -> Color(0xFFF5F2F2); else -> C.fg }
    val muted: Color get() = my?.let { Color(it.muted) } ?: when { simple -> if (simpleLook) C.muted else Color(0xFFC9CBD2); look -> C.muted; style == "paper" -> Color(0xFF6D6354); style == "mono" -> Color(0xFFB0B0B0)
        neon != null -> lerp(Color(0xFF9A9A9A), neon!!, 0.3f); else -> C.muted }
    val accent: Color get() = my?.let { Color(it.accent) } ?: if (simple) (if (simpleLook) C.accent else Color.White) else if (look) C.accent else when (style) { "paper" -> Color(0xFFC2410C); "mono" -> Color.White; "minimal" -> C.fg
        "neon" -> CYAN; else -> neon ?: C.accent }
    val card: Color get() = if (simple) Color.White.copy(alpha = 0.12f) else if (my != null || look) fg.copy(alpha = 0.06f) else if (style == "paper") Color.White.copy(alpha = 0.55f) else if (black) Color.Black else C.bg
    val line: Color get() = if (neon != null) neon!!.copy(alpha = 0.55f) else fg.copy(alpha = 0.15f)
    val shadow: Shadow? get() = if (my?.neonText == true || (look && C.glow) || (my == null && !look && (style == "neon" || neon != null)))
        Shadow(accent.copy(alpha = 0.85f), blurRadius = 18f) else null
    val gradients get() = my?.gradients ?: (look || !simple && style !in setOf("minimal", "paper", "mono"))
    val tintAlpha get() = my?.glow ?: if (look) 0.35f else if (neon != null) 0.20f else if (style == "neon") 0.30f else 0.5f
    fun tint(i: Int): Color = my?.let { Color(it.slides[i % it.slides.size]) }
        ?: if (simple) SIMPLE_TINT else if (look) hueStep(C.accent, i) else neon ?: if (style == "neon") NEON_SLIDE[i % 8] else SLIDE[i % 8]
    fun glow(i: Int): Color = my?.let { Color(it.slides[(i + 1) % it.slides.size]) }
        ?: if (simple) SIMPLE_TINT else if (look) hueStep(C.accent, i + 3) else neon ?: if (style == "neon") NEON_GLOW[i % 8] else GLOW[i % 8]
    /** The look's accent turned round the colour wheel a little for each slide, so the slides differ but stay its colours. */
    private fun hueStep(c: Color, i: Int): Color {
        val hsv = FloatArray(3); android_like_hsv(c, hsv)
        return Color.hsv((hsv[0] + (i % 8) * 24f) % 360f, hsv[1].coerceIn(0.35f, 1f), hsv[2].coerceIn(0.5f, 1f))
    }
    private fun android_like_hsv(c: Color, out: FloatArray) {
        val r = c.red; val g = c.green; val b = c.blue
        val max = maxOf(r, g, b); val min = minOf(r, g, b); val d = max - min
        out[0] = when { d == 0f -> 0f; max == r -> 60f * (((g - b) / d) % 6f); max == g -> 60f * ((b - r) / d + 2f); else -> 60f * ((r - g) / d + 4f) }.let { if (it < 0) it + 360f else it }
        out[1] = if (max == 0f) 0f else d / max; out[2] = max
    }
    // The finer choices of a style you made (the built-in ones as they always were)
    val scale: Float get() = my?.textScale ?: 1f
    val heavy: Boolean get() = my?.heavy ?: true
    val corner: Int get() = my?.corners ?: 6
    val roundCovers: Boolean get() = my?.roundCovers ?: false
    val bar: Float get() = my?.bar ?: 5f
    val tiles: Boolean get() = my?.tiles ?: true
    val coverSize: Float get() = my?.coverSize ?: 1f
    val spacing: Float get() = my?.spacing ?: 1f
    /** The stars and effects behind every slide: yours, or the look's with Your look. */
    val fx: Set<String> get() = my?.fx ?: if (look || simpleLook) C.fx else emptySet()
    val stars: Boolean get() = my?.stars ?: ((look || simpleLook) && C.stars)
    /** The colour of the effects that follow the look. */
    val follow: Color get() = if (my == null && (look || simpleLook)) LookFx.lookColour() else accent
}
private val SIMPLE_BG = Color(0xFF1B1C21); private val SIMPLE_TINT = Color(0xFFE8E9EE)
private val KINDS = listOf("week" to "Week", "month" to "Month", "year" to "Year", "all" to "All time")

private object W {
    private fun k(v: Float) = (v * WS.scale).sp
    private fun wt(heavy: FontWeight, light: FontWeight) = if (WS.heavy) heavy else light
    val kicker get() = T.body.copy(color = WS.fg.copy(alpha = 0.72f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.SemiBold), letterSpacing = 2.sp, fontSize = k(11f))
    val big get() = T.body.copy(color = WS.fg, fontSize = k(27f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), lineHeight = k(32f))
    val huge get() = T.body.copy(color = WS.fg, fontSize = k(48f), fontWeight = wt(FontWeight.Black, FontWeight.Light), lineHeight = k(54f), shadow = WS.shadow)
    val sub get() = T.body.copy(color = WS.fg.copy(alpha = 0.85f), fontSize = k(14f))
    val small get() = T.body.copy(color = WS.muted, fontSize = k(11.5f))
    val rank get() = T.body.copy(color = WS.accent, fontWeight = wt(FontWeight.Black, FontWeight.Medium), fontSize = k(16f), shadow = WS.shadow)
    val name get() = T.body.copy(color = WS.fg, fontWeight = wt(FontWeight.Bold, FontWeight.Normal), fontSize = k(14f))
    val mid get() = T.body.copy(color = WS.fg, fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), fontSize = k(19f))
}

private fun n(i: Int) = "%,d".format(i)

private class Slide(val color: Int, val content: @Composable ColumnScope.() -> Unit)

/** The space a slide has on screen (the summary card fills it), in the slide's own (scaled) dp. */
private val LocalSlideSize = androidx.compose.runtime.compositionLocalOf { androidx.compose.ui.unit.DpSize(400.dp, 800.dp) }
/** Drawn small in Make your own Wrapped (no room kept for the phone's buttons). */
private val LocalSlideInPreview = androidx.compose.runtime.compositionLocalOf { false }
/** How many times bigger the slide is drawn (see [slideScale]). */
private val LocalSlideScale = androidx.compose.runtime.compositionLocalOf { 1f }

/** How many times bigger a slide's content is drawn in room w × h: 1 on a phone; in a big window (the PC's, a
 *  tablet's) it grows with the room, so a slide fills the screen as it does a phone's instead of sitting small in it. */
private fun slideScale(w: Dp, h: Dp): Float = minOf(w.value / 520f, h.value / 900f).coerceIn(1f, 1.5f)

/** The widest a slide's content gets (in its scaled dp), so lines don't run across a whole wide window. */
private val SLIDE_MAX_WIDTH = 800.dp

/** content drawn scale times bigger, all of it alike (type, pictures, bars, spacing), by drawing it at a higher density;
 *  LocalSlideSize is the room in those bigger dp. At 1 (a phone) nothing changes. */
@Composable
private fun SlideScaled(w: Dp, h: Dp, content: @Composable () -> Unit) {
    val k = slideScale(w, h)
    val d = LocalDensity.current
    val room = androidx.compose.ui.unit.DpSize(w / k, h / k)
    if (k <= 1f) CompositionLocalProvider(LocalSlideSize provides room, LocalSlideScale provides 1f, content = content)
    else CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale), LocalSlideSize provides room,
        LocalSlideScale provides k, content = content)
}

/** A slide's column: centred, at most [SLIDE_MAX_WIDTH] wide, the top bar's room above it; a long slide (a top 15)
 *  scrolls, a short one sits in the middle. In [SlideScaled]. */
@Composable
private fun SlideColumn(spacing: Dp, centred: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val room = LocalSlideSize.current
    val k = LocalSlideScale.current
    // Clear of the phone's buttons at the bottom too (Share… was under them): their height, read from the app's window
    // when the full-screen Wrapped doesn't get it; none in Make your own Wrapped's pictures
    val nav = if (LocalSlideInPreview.current) 0.dp else navBarBottom() / k
    FitHeight {
        Column(Modifier.widthIn(max = SLIDE_MAX_WIDTH + 56.dp).fillMaxWidth().heightIn(min = room.height)
            .padding(bottom = nav).padding(start = 28.dp, end = 28.dp, top = 112.dp / k, bottom = 24.dp),
            verticalArrangement = if (centred) Arrangement.spacedBy(spacing, Alignment.CenterVertically) else Arrangement.spacedBy(spacing),
            content = content)
    }
}

/** Its content all on screen at once: measured at its full height, then shrunk (from the top middle) when that's
 *  taller than the room, so a long slide (a top 15) never needs scrolling. */
@Composable
private fun FitHeight(content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxSize()) { ms, c ->
        val p = ms.first().measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        val s = if (c.hasBoundedHeight && p.height > c.maxHeight) c.maxHeight.toFloat() / p.height else 1f
        val w = if (c.hasBoundedWidth) c.maxWidth else p.width
        val h = if (c.hasBoundedHeight) c.maxHeight else p.height
        layout(w, h) {
            p.placeWithLayer((w - p.width) / 2, 0) {
                scaleX = s; scaleY = s
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
            }
        }
    }
}

/** The summary slide's Share…: opens the top's menu, and isn't in the picture. */
private class Sharing(val open: () -> Unit, val busy: Boolean)
private val LocalSharing = compositionLocalOf<Sharing?> { null }

/** Apps a slide's picture can go to straight away, when they're installed. */
private val SHARE_APPS = listOf("com.instagram.android" to "Instagram", "com.facebook.katana" to "Facebook")

/** Your week, month or year in music (or all of it) from your Last.fm history, a slide at a
 *  time: tap the right of a slide for the next, the left to go back; Week · Month · Year ·
 *  All time at the top, and which one of them. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrappedScreen(onClose: () -> Unit) {
    // Nothing is loaded until you say which one you want: Wrapped opens asking (this week, this month, this year,
    // all time) and loads only the one you tap. (It used to start on the year at once, which was time and data spent
    // on a Wrapped you may not have wanted.) Asked for from outside (the PC's "wrapped month"): that one, at once.
    val asked0 = remember { WrappedAsk.take() }
    WrappedPick.ask?.let { WrappedCoverDialog(it) }
    WrappedPick.held?.let { WrappedHoldDialog(it) }
    var chosen by remember { mutableStateOf(asked0 != null) }
    var period by remember { mutableStateOf<Wrapped.Period>(asked0 ?: Wrapped.Period.Year(Wrapped.year())) }
    var data by remember { mutableStateOf<Wrapped.Data?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf("") }
    var seq by remember { mutableIntStateOf(0) }
    LaunchedEffect(period, seq, chosen) {
        data = null; error = null; progress = ""
        if (!chosen) return@LaunchedEffect
        val mine = seq
        // What comes back is shown only if it is still the time asked for. Wrapped opens on the year and starts
        // loading it; pick All time before that is done and both are being loaded, and whichever came back last was
        // shown: All time, then a moment later the year in its place, under All time's name.
        val asked = period
        Music.bg({ Wrapped.load(Music.ctx, asked) { p -> Music.scope.launch { if (mine == seq && asked == period) progress = p } } }) { d, err ->
            if (mine != seq || asked != period) return@bg
            data = d; error = err?.message?.take(200) ?: if (d == null) "nothing came back" else null
        }
    }
    val label = period.name.uppercase()
    // What it shows: without what you hid from stats, made again the moment you hide something (held on a row here, or
    // anywhere else), each list's next one taking its place
    val hidesNow = org.omarchy.music.StatHides.version
    val shown = remember(data, hidesNow) { data?.let { Wrapped.shown(it) } }
    val slides: List<Slide> = when {
        !chosen -> listOf(Slide(0) {
            Text("YOUR WRAPPED", style = W.kicker)
            Text("Which one do you want to see?", style = W.big)
            Text("It is put together when you pick it.", style = W.sub)
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("week" to "This week", "month" to "This month", "year" to "This year", "all" to "All time").forEach { (kind, name) ->
                    Pill(name) { period = Wrapped.Period.current(kind); chosen = true }
                }
            }
        })
        error != null -> listOf(Slide(4) {
            Text("COULDN'T OPEN YOUR WRAPPED", style = W.kicker)
            Text(error!!, style = W.sub)
            Spacer(Modifier.height(8.dp))
            Pill("Try again") { seq++ }
        })
        data == null -> listOf(Slide(0) {
            CircularProgressIndicator(color = WS.fg, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, style = W.kicker)
            Text("Your Wrapped is on its way", style = W.big)
            Text(progress, style = W.sub)
        })
        data!!.empty -> listOf(Slide(0) {
            Text(label, style = W.kicker)
            Text("No scrobbles here yet", style = W.big)
            Text("Play some music and come back: everything you play is scrobbled to Last.fm.", style = W.sub)
        })
        shown!!.period == Wrapped.Period.All -> allTime(shown)
        else -> periodSlides(shown!!)
    }
    Dialog(onDismissRequest = onClose, properties = fullScreenDialog()) {
        val pager = rememberPagerState { slides.size }
        val scope = rememberCoroutineScope()
        LaunchedEffect(data) { pager.scrollToPage(0) }   // a new Wrapped from its start (hiding a row stays on its slide)
        val layers = remember { HashMap<Int, GraphicsLayer>() }   // each page's drawing, for its picture
        var busy by remember { mutableStateOf(false) }
        var menu by remember { mutableStateOf(false) }
        var about by remember { mutableStateOf(false) }   // What Wrapped counts, over the slides
        val apps = remember { SHARE_APPS.filter { (pkg, _) -> appInstalled(pkg) } }

        /** A picture of the slide showing: saved to Pictures, or sent to an app (pkg) or to the one you pick (null). */
        fun share(save: Boolean, pkg: String? = null) {
            val d = data ?: return
            val i = pager.currentPage
            val layer = layers[i] ?: return
            scope.launch {
                busy = true                            // the Share… button hides,
                withFrameNanos {}; withFrameNanos {}   // and the page is drawn again without it
                val bmp = runCatching { layer.toImageBitmap() }.getOrNull()
                busy = false
                val last = i == slides.size - 1   // the summary: named as it always was
                val name = "Wrapped ${label.lowercase().replaceFirstChar { it.uppercase() }} · ${d.user}${if (last) "" else " · ${i + 1}"}"
                when {
                    bmp == null -> Music.toast("Couldn't make the picture")
                    save -> Music.bg({ savePicture(bmp, name) }) { ok, _ -> Music.toast(if (ok == true) savedPictureNote() else "Couldn't save it") }
                    else -> if (!sharePicture(bmp, name, pkg)) Music.toast("Couldn't share it")
                }
            }
        }
        // The keyboard (the PC, or a phone's): → Space PageDown l the next slide, ← PageUp h the one before, Home/End the
        // first/last, s copies or shares the slide, Esc closes (the Python app's keys)
        val focus = remember { androidx.compose.ui.focus.FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        Box(Modifier.fillMaxSize().background(WS.bg).focusRequester(focus).focusable().onKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
            val n = slides.size
            fun go(i: Int) { scope.launch { pager.animateScrollToPage(i.coerceIn(0, maxOf(0, n - 1))) } }
            when (e.key) {
                Key.DirectionRight, Key.Spacebar, Key.PageDown, Key.L -> go(pager.currentPage + 1)
                Key.DirectionLeft, Key.PageUp, Key.H -> go(pager.currentPage - 1)
                Key.MoveHome -> go(0)
                Key.MoveEnd -> go(n - 1)
                Key.S -> share(save = false)
                Key.Escape -> { if (about) about = false else onClose() }
                else -> return@onKeyEvent false
            }
            true
        }) {
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { "$label-${slides.size}-$it" }) { i ->
                val s = slides[i]
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
                    val tint = WS.tint(s.color)
                    val glow = WS.glow(s.color)
                    val g = if (WS.gradients) 1f else 0f
                    val layer = rememberGraphicsLayer()
                    DisposableEffect(i, layer) { layers[i] = layer; onDispose { layers.remove(i, layer) } }
                    Box(Modifier.fillMaxSize()
                        .drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) }
                        .background(WS.bg)
                        .background(Brush.linearGradient(0f to tint.copy(alpha = WS.tintAlpha * g), 0.62f to WS.bg.copy(alpha = 0f),
                            start = Offset(w * 0.4f, 0f), end = Offset(w * 0.6f + h * 0.27f, h)))
                        .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.30f * g), Color.Transparent),
                            center = Offset(w * 0.92f, h * 0.08f), radius = maxOf(w, h) * 0.38f))
                        .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.22f * g), Color.Transparent),
                            center = Offset(0f, h), radius = maxOf(w, h) * 0.45f))
                        .pointerInput(i, slides.size) {
                            detectTapGestures { o ->
                                val to = (if (o.x < size.width * 0.3f) i - 1 else i + 1).coerceIn(0, slides.size - 1)
                                scope.launch { pager.animateScrollToPage(to) }
                            }
                        }) {
                        // The style's stars and effects behind the slide (yours, or the look's with Your look)
                        if (WS.simple) SimplisticBackdrop(picture = true, vivid = WS.simpleLook)
                        if (WS.stars) Stars()
                        if (WS.fx.isNotEmpty()) LookEffects(WS.fx, accent = WS.accent, fg = WS.fg, bg = WS.bg, look = WS.follow)   // in the Wrapped style's colours
                        CompositionLocalProvider(LocalSharing provides Sharing({ menu = true }, busy)) {
                            // Bigger in a big window (the PC's): the slide fills it. A long slide (a top 15) scrolls; a
                            // short one sits in the middle as before
                            SlideScaled(this@BoxWithConstraints.maxWidth, this@BoxWithConstraints.maxHeight) {
                                SlideColumn(10.dp, centred = true, content = s.content)
                            }
                        }
                    }
                }
            }
            if (about) BoxWithConstraints(Modifier.fillMaxSize().background(WS.bg).pointerInput(Unit) { detectTapGestures { } }) {
                if (WS.simple) SimplisticBackdrop(picture = true, vivid = WS.simpleLook)
                SlideScaled(maxWidth, maxHeight) {
                    SlideColumn(8.dp, centred = false) {
                        WhatCounts(data?.log?.since ?: 0L)
                        Spacer(Modifier.height(8.dp))
                        Pill("Back to your Wrapped") { about = false }
                    }
                }
            }
            // The top: a segment a slide and close; under them Week · Month · Year · All time, and which one.
            Column(Modifier.statusBarsPadding().padding(start = 16.dp, end = 12.dp, top = 14.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (slides.size > 1) repeat(slides.size) { k ->
                            Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                                .background(if (k <= pager.currentPage) WS.fg else WS.fg.copy(alpha = 0.25f)))
                        }
                    }
                    // Save: this slide as a picture on this device, straight away
                    if (data?.empty == false) Text("Save", style = T.tab.copy(fontSize = 12.sp, color = WS.fg), modifier = Modifier.clip(CircleShape)
                        .background(WS.bg.copy(alpha = 0.4f)).pointerInput(Unit) { detectTapGestures { share(save = true) } }
                        .padding(horizontal = 12.dp, vertical = 8.dp))
                    if (data?.empty == false) Box {
                        Text("Share", style = T.tab.copy(fontSize = 12.sp, color = WS.fg), modifier = Modifier.clip(CircleShape).background(WS.bg.copy(alpha = 0.4f))
                            .pointerInput(Unit) { detectTapGestures { menu = true } }.padding(horizontal = 12.dp, vertical = 8.dp))
                        DropdownMenu(menu, { menu = false }, containerColor = C.light) {
                            DropdownMenuItem({ Text(SAVE_PICTURE, style = T.body) }, { menu = false; share(save = true) })
                            apps.forEach { (pkg, name) ->
                                DropdownMenuItem({ Text("Post to $name", style = T.body) }, { menu = false; share(save = false, pkg = pkg) })
                            }
                            DropdownMenuItem({ Text(SHARE_PICTURE, style = T.body) }, { menu = false; share(save = false) })
                        }
                    }
                    Text(if (about) "Slides" else "What counts", style = T.tab.copy(fontSize = 12.sp, color = WS.fg), modifier = Modifier.clip(CircleShape)
                        .background(WS.fg.copy(alpha = 0.12f)).pointerInput(about) { detectTapGestures { about = !about } }
                        .padding(horizontal = 12.dp, vertical = 8.dp))
                    // The styles: hold one down (or its ⋯, or right-click) to favourite it, or edit or delete one you made
                    ChoicePill(Favs.sorted(Favs.WRAPPED, WS.STYLES), Music.wrappedStyle, prefix = "Style: ", group = { MenuGroups.wrapped(it) }, always = listOf(MenuGroups.COPIED, MenuGroups.YOURS),
                        kind = Favs.WRAPPED, menu = { k, l -> Favs.menu(Favs.WRAPPED, k, l) }) { Music.chooseWrappedStyle(it) }
                    Text("✕", style = T.title.copy(color = WS.fg), modifier = Modifier.clip(CircleShape).background(WS.bg.copy(alpha = 0.4f))
                        .pointerInput(Unit) { detectTapGestures { onClose() } }.padding(horizontal = 11.dp, vertical = 7.dp))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.clip(RoundedCornerShape(4.dp)).background(WS.bg.copy(alpha = 0.45f))) {
                        KINDS.forEach { (kind, name) ->
                            val on = chosen && period.kind == kind
                            Text(name, style = T.tab.copy(color = if (on) WS.bg else WS.fg.copy(alpha = 0.75f), fontSize = 12.sp),
                                modifier = Modifier.background(if (on) WS.accent else Color.Transparent)
                                    .pointerInput(kind, period, chosen) { detectTapGestures { if (!on) { period = Wrapped.Period.current(kind); chosen = true } } }
                                    .padding(horizontal = 11.dp, vertical = 6.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    val choices = Wrapped.Period.choices(period.kind, data?.years ?: listOf(LocalDate.now().year))
                    if (choices.isNotEmpty() && chosen) {
                        var open by remember { mutableStateOf(false) }
                        Box {
                            Pill("${choices.firstOrNull { it.first == period }?.second ?: period.name} ▾", quiet = true) { open = true }
                            DropdownMenu(open, { open = false }, containerColor = C.light) {
                                choices.forEach { (p, name) ->
                                    DropdownMenuItem({ Text(name, style = T.body) }, { open = false; if (p != period) period = p })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A picture for a row: an address (a web picture's, or a picture file's path, made a File so both platforms' loaders
 *  read it, Windows paths too), or the model itself (a song file's own cover, FileArt). */
private fun picModel(art: Any?): Any? = when {
    art !is String -> art
    art.isEmpty() -> null
    art.startsWith("file:") -> runCatching { java.io.File(java.net.URI(art)) }.getOrNull() ?: java.io.File(art.removePrefix("file://"))
    art.startsWith("/") || (art.length > 2 && art[1] == ':') -> java.io.File(art)
    else -> art
}

/** A Wrapped row's picture: the cover inside your own file of it first, then its other picture (saved, Last.fm, Deezer). */
private fun rowPic(file: String, art: String): Any? = if (file.isNotEmpty()) FileArt(file, art.ifEmpty { MyCopies.savedArt(file) }) else picModel(art)
private val Wrapped.Song.pic: Any? get() {
    // Your copy now (found by title and artist, as plays are counted): its own cover, then what the rest of the app shows
    val mine = runCatching { MyCopies.of(org.omarchy.music.Track(id = "", source = "mine", title = title, artist = artist)) }.getOrNull()
    if (mine?.file != null && (file.isEmpty() || !java.io.File(picPath(file)).exists()))
        return FileArt(mine.file!!, art.ifEmpty { MyCopies.savedArt(mine.file!!) })
    return rowPic(file, art)
}
/** A file: address or path, as a path. */
private fun picPath(f: String): String = if (f.startsWith("file:")) runCatching { java.io.File(java.net.URI(f)).path }.getOrDefault(f.removePrefix("file://")) else f
private val Wrapped.AlbumPlays.pic: Any? get() = rowPic(file, art)
/** A song the app counted (skips, heard out): its own file's cover first, else what the app draws for it. */
private fun trackPic(t: org.omarchy.music.Track): Any? {
    // Your copy of it as it is now (the counted song may be an old copy, moved, or played from a service): its file's cover
    val mine = MyCopies.of(t)
    if (mine != null) return FileArt(mine.file!!, artModel(mine)?.takeIf { it is java.io.File }?.let { (it as java.io.File).path } ?: t.thumb)
    return t.file?.let { FileArt(it, t.thumb) } ?: artModel(t)   // not yours: its picture (downloaded once, then kept)
}

/** Your songs by title and artist (the way plays are counted), to find your own copy of a counted song. */
private object MyCopies {
    private var ver = -1
    private var map: Map<Pair<String, String>, org.omarchy.music.Track> = emptyMap()
    private var loose: Map<Pair<String, String>, org.omarchy.music.Track> = emptyMap()
    private fun looseKey(t: org.omarchy.music.Track) = org.omarchy.music.looseTitle(t.title) to org.omarchy.music.Stats.statsKey(t.title, t.artist).second
    fun of(t: org.omarchy.music.Track): org.omarchy.music.Track? {
        val v = Music.musicVersion
        if (v != ver) {
            map = runCatching { Music.mySongs().filter { !it.file.isNullOrEmpty() }
                .associateBy { org.omarchy.music.Stats.statsKey(it.title, it.artist) } }.getOrDefault(emptyMap())
            loose = map.values.associateBy { looseKey(it) }
            ver = v
        }
        return map[org.omarchy.music.Stats.statsKey(t.title, t.artist)] ?: loose[looseKey(t)]?.takeIf { !org.omarchy.music.apartByDash(it.title, t.title) }
    }

    /** The cover the rest of the app shows for your file (the one saved when it was scanned), as a path: Wrapped's
     *  fallback when the file's own picture can't be read here (some M4A/AAC covers), so the row isn't left blank. */
    fun savedArt(file: String): String {
        val v = Music.musicVersion
        if (v != byFileVer) {
            byFile = runCatching { Music.mySongs().filter { !it.file.isNullOrEmpty() }.associateBy { same(it.file!!) } }.getOrDefault(emptyMap())
            byFileVer = v
        }
        val t = byFile[same(file)] ?: return ""
        return (runCatching { artModel(t) }.getOrNull() as? java.io.File)?.path ?: ""
    }
    /** A file's address as one form (file: or a path, either slash, any case), to match the same file. */
    private fun same(f: String) = picPath(f).replace('\\', '/').lowercase()
    private var byFileVer = -1
    private var byFile: Map<String, org.omarchy.music.Track> = emptyMap()
}

@Composable
private fun Pic(art: Any?, size: Dp, round: Boolean = false) {
    val model = picModel(art)
    Box(Modifier.size(size * WS.coverSize).clip(if (round || WS.roundCovers) CircleShape else RoundedCornerShape(WS.corner.coerceAtMost(40).dp * 0.7f)).background(C.light)) {
        if (model != null) AsyncImage(model, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** A cover you pick for a Wrapped row (a right-click or a long press on it): asked for, and kept by its artist and name
 *  (Pictures' chosen covers), so the row shows it from then on, in every Wrapped. */
private object WrappedPick {
    class Ask(val name: String, val artist: String, val file: String?)
    var ask by mutableStateOf<Ask?>(null)
    /** A row held: what can be done with it. kind: what hiding it from stats hides ("song", "album", "artist"; null:
     *  nothing, a genre or a mood); cover: the cover it can be given (null: a row without a picture). */
    class Held(val name: String, val artist: String, val kind: String?, val cover: Ask?)
    var held by mutableStateOf<Held?>(null)
    var v by mutableStateOf(0)
    /** The cover picked for this row, or null. */
    fun over(name: String, artist: String): Any? {
        v.let { }
        if (artist.isBlank() || name.isBlank()) return null
        return runCatching { org.omarchy.music.Pictures.cover(artist, name) }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { picModel(it) }
    }
    /** (blocking) Keep src (a web address, or a picture file) as the row's cover: a copy kept here, and put into your own
     *  file of it too when it is one of your songs. */
    fun keep(a: Ask, src: String) {
        val raw = if (src.startsWith("http")) org.omarchy.music.httpBytes(src) else Music.ctx.openIn(src)!!.use { it.readBytes() }
        val jpeg = org.omarchy.music.Covers.jpeg(raw)
        val f = java.io.File(java.io.File(Music.ctx.filesDir, "covers").apply { mkdirs() }, "${org.omarchy.music.randomHex(8)}.jpg").apply { writeBytes(jpeg) }
        org.omarchy.music.Pictures.chooseCover(a.artist, a.name, f.path)
        val file = a.file ?: return
        val t = runCatching { Music.mySongs().firstOrNull { it.file == file } ?: Music.lib.items.values.firstOrNull { it.file == file }?.track() }.getOrNull() ?: return
        Music.scope.launch { Music.setCover(listOf(t), f.path, wholeAlbum = false) }
    }
}

/** A row held in Wrapped: hide it from stats (it leaves Wrapped, Most played and the other stats lists, and the next
 *  one takes its place at once; Settings › Hidden from stats brings it back), or pick its cover. */
@Composable
private fun WrappedHoldDialog(h: WrappedPick.Held) {
    val close = { WrappedPick.held = null }
    val what = when (h.kind) { "artist" -> "the artist"; "album" -> "the release"; else -> "the song" }
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text(if (h.kind == "artist" || h.artist.isBlank()) "“${h.name}”" else "“${h.name}” · ${h.artist}", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Text("Hide from stats takes $what out of Wrapped, Most played and the other stats lists, and the next one moves " +
                "up into its place. Its plays are still counted. Settings › Hidden from stats brings it back.", style = T.sub)
        },
        confirmButton = {
            androidx.compose.material3.TextButton({
                val H = org.omarchy.music.StatHides
                when (h.kind) { "artist" -> H.hideArtist(h.name); "album" -> H.hideAlbum(h.name, h.artist); else -> H.hideSong(h.name, h.artist) }
                close()
                Music.toast("${h.name} is hidden from stats. Settings › Hidden from stats brings it back")
            }) { Text("Hide from stats", color = C.accent) }
        },
        dismissButton = {
            Row {
                h.cover?.let { c -> androidx.compose.material3.TextButton({ close(); WrappedPick.ask = c }) { Text("Pick its cover…", color = C.accent) } }
                androidx.compose.material3.TextButton(close) { Text("Cancel", color = C.muted) }
            }
        })
}

/** Pick a cover for a Wrapped row: found on Google, Genius and Wikipedia, a picture of the artist, or a picture of yours. */
@Composable
private fun WrappedCoverDialog(a: WrappedPick.Ask) {
    var query by remember(a) { mutableStateOf("${a.artist} - ${a.name}") }
    var asked by remember(a) { mutableStateOf(query) }
    var choices by remember(a) { mutableStateOf<List<org.omarchy.music.Pictures.Choice>?>(null) }
    var busy by remember(a) { mutableStateOf(false) }
    val close = { WrappedPick.ask = null }
    val use = { src: String ->
        busy = true
        Music.bg({ WrappedPick.keep(a, src) }) { _, err ->
            busy = false
            if (err != null) Music.toast("Couldn't use that picture: ${err.message?.take(80)}")
            else { WrappedPick.v++; Music.toast("Cover kept for “${a.name}”"); close() }
        }
    }
    val pick = rememberOpenFile { uri -> if (uri != null) use(uri) }
    LaunchedEffect(asked) {
        choices = null
        val (ar, al) = if (" - " in asked) asked.substringBefore(" - ").trim() to asked.substringAfter(" - ").trim() else "" to asked.trim()
        Music.bg({ org.omarchy.music.Pictures.coverChoices(ar, al) + runCatching { org.omarchy.music.Pictures.artistChoices(a.artist) }.getOrDefault(emptyList()) }) { c, _ -> choices = c ?: emptyList() }
    }
    androidx.compose.material3.AlertDialog(onDismissRequest = close, containerColor = C.light,
        title = { Text("Cover of “${a.name}”", style = T.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.text.BasicTextField(query, { query = it }, singleLine = true, textStyle = T.body,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(C.accent),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { asked = query }),
                        modifier = Modifier.weight(1f).background(C.bg, RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 10.dp))
                    Pill("Search", quiet = true) { asked = query }
                }
                val c = choices
                Text(when { busy -> "Putting it in place…"; c == null -> "Looking on Google, Genius and Wikipedia…"
                    c.isEmpty() -> "Nothing found: search another way, or pick a picture of yours."
                    else -> "Tap one. It is kept for this row" + (if (a.file != null) ", and put into your file of it" else "") }, style = T.sub,
                    modifier = Modifier.padding(bottom = 8.dp))
                if (!busy && !c.isNullOrEmpty()) androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    items((c.size + 2) / 3) { row ->
                        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                            for (ch in c.drop(row * 3).take(3)) Column(Modifier.clickable { use(ch.url) }) {
                                ArtImage(ch.thumb, 84.dp)
                                Text(ch.from, style = T.time)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ pick.launch(arrayOf("image/*")) }) { Text("A picture of yours…", color = C.accent) } },
        dismissButton = { androidx.compose.material3.TextButton(close) { Text("Cancel", color = C.muted) } })
}

@Composable
private fun Ranked(items: List<Triple<String, String, Int>>, art: List<Any?>? = null, start: Int = 1, meter: Boolean = false, hide: String? = null) {
    val top = (items.maxOfOrNull { it.third } ?: 0).coerceAtLeast(1)
    // A long list (a top 15) a little tighter, so all of it fits on one screen
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy((if (items.size > 10) 8.dp else 12.dp) * WS.spacing)) {
        items.forEachIndexed { i, (name, sub, plays) ->
            // Right-click or long-press a row: hide it from stats (the next one takes its place), or pick its cover yourself
            val cover = if (art == null || sub.isBlank()) null else WrappedPick.Ask(name, sub, (art.getOrNull(i) as? FileArt)?.uri)
            val hold: (() -> Unit)? = when {
                hide != null -> ({ WrappedPick.held = WrappedPick.Held(name, sub, hide, cover) })
                cover != null -> ({ WrappedPick.ask = cover })
                else -> null
            }
            Row((if (hold != null) Modifier.holdOnly(hold) else Modifier), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + start}", style = W.rank, modifier = Modifier.widthIn(min = 26.dp))
                art?.let { Pic(WrappedPick.over(name, sub) ?: it.getOrNull(i), if (items.size > 10) 34.dp else if (items.size > 6) 38.dp else 44.dp) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, style = W.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (sub.isNotEmpty()) Text(sub, style = W.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (meter) Meter(plays.toFloat() / top)
                }
                Text(n(plays), style = W.small)
            }
        }
    }
}

/** A thin bar, filled as far as fraction (0..1). */
@Composable
private fun Meter(fraction: Float) {
    Box(Modifier.fillMaxWidth().height(WS.bar.dp).clip(RoundedCornerShape(50)).background(WS.fg.copy(alpha = 0.12f))) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(WS.accent))
    }
}

/** A short accent line under a heading. */
@Composable
private fun Rule() = Box(Modifier.width(36.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(WS.accent))

/** Numbers in tiles, two to a row: (value, what it is). */
@Composable
private fun Stats(tiles: List<Pair<String, String>>) {
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (value, what) ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(WS.corner.dp)).background(WS.fg.copy(alpha = if (WS.tiles) 0.07f else 0f))
                        .border(1.dp, WS.fg.copy(alpha = if (WS.tiles) 0.10f else 0f), RoundedCornerShape(WS.corner.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Text(value, style = W.mid, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(what, style = W.small)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** "▲ 12% more than the month before" (or less), when there's something to compare with. */
@Composable
private fun Change(d: Wrapped.Data) {
    val before = d.prevCount ?: return
    if (before <= 0 || d.period == Wrapped.Period.All) return
    val pct = Math.round((d.scrobbles - before) * 100.0 / before).toInt()
    val than = if (d.partial) "this far into the ${d.period.kind} before" else "the ${d.period.kind} before"
    val text = if (pct > 0) "▲ $pct% more than $than" else if (pct < 0) "▼ ${-pct}% less than $than" else "Just like $than"
    val color = if (pct >= 0) C.green else C.red
    Text(text, style = W.small.copy(color = color, fontWeight = FontWeight.Bold),
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.18f)).padding(horizontal = 12.dp, vertical = 4.dp))
}

/** A little bar chart; top is the bar to light up. A label sits under its bar and runs on
 *  under the unlabelled ones after it, so 24 hours fit. */
@Composable
private fun Bars(values: List<Int>, labels: List<String>, height: Dp = 110.dp, top: Int) {
    val peak = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            values.forEachIndexed { i, v ->
                Box(Modifier.weight(1f).height(maxOf(3.dp, height * (v.toFloat() / peak))).clip(RoundedCornerShape(2.dp))
                    .background(if (i == top) WS.accent else WS.fg.copy(alpha = 0.22f)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            var i = 0
            while (i < labels.size) {
                val span = ((i + 1 until labels.size).firstOrNull { labels[it].isNotEmpty() } ?: labels.size) - i
                Text(labels[i], style = W.small, maxLines = 1, modifier = Modifier.weight(span.toFloat()))
                i += span
            }
        }
    }
}

private val WEEK_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

private fun day(t: Long, pattern: String) =
    DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH).format(Instant.ofEpochSecond(t).atZone(ZoneId.systemDefault()))

/** A year's, a month's or a week's Wrapped. */
private fun periodSlides(d: Wrapped.Data): List<Slide> {
    val p = d.period
    val out = ArrayList<Slide>()
    out += Slide(0) {
        Text("YOUR", style = W.kicker)
        Text(p.title, style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text("WRAPPED", style = W.big)
        Rule()
        Text("${d.user} · ${n(d.scrobbles)} scrobbles", style = W.sub)
        Change(d)
        Text("Tap, or swipe, to start", style = W.small)
    }
    out += Slide(1) {
        Text("YOU LISTENED FOR", style = W.kicker)
        Text(n(d.minutes), style = W.huge)
        Text("minutes", style = W.big)
        val hours = d.minutes / 60.0
        Text(if (hours >= 48) "That's ${"%.1f".format(d.minutes / 1440.0)} days of music." else "That's ${"%.1f".format(hours)} hours of music.",
            style = W.sub)
        Stats(listOf(n(d.songCount) to "different songs", n(d.artistCount) to "artists",
            "${d.days} of ${d.spanDays}" to "days with music", n(Math.round(d.minutes.toDouble() / d.spanDays.coerceAtLeast(1)).toInt()) to "minutes a day"))
    }
    if (d.fileGenres.isNotEmpty()) out += genreSlide(d)
    else if (d.genres.isNotEmpty()) out += Slide(2) {
        Text("YOUR TOP GENRE", style = W.kicker)
        Text(d.genres[0], style = W.big.copy(color = WS.accent, shadow = WS.shadow))
        Rule()
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            d.genres.drop(1).forEachIndexed { i, g ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${i + 2}", style = W.rank, modifier = Modifier.widthIn(min = 26.dp)); Text(g, style = W.name, maxLines = 1)
                }
            }
        }
        Text("From your top artists' tags on Last.fm (your files have no genre tags)", style = W.small)
    }
    out += moodSlides(d)
    val (name, plays) = d.artists[0]
    val share = if (d.scrobbles > 0) plays.toFloat() / d.scrobbles else 0f
    out += Slide(3) {
        Text("YOUR TOP ARTIST", style = W.kicker)
        Pic(d.artistImage, 210.dp, round = true)
        Text(name, style = W.big)
        Text("${n(plays)} plays · ${Math.round(share * 100)}% of everything you played", style = W.sub)
        Meter(share)
        d.topArtistSong?.let { (title, k) -> Text("Most of all, “$title”: ${n(k)} plays", style = W.small) }
    }
    out += Slide(4) {
        Text("YOUR TOP ARTISTS", style = W.kicker)
        Text("#1 of ${n(d.artistCount)}", style = W.mid.copy(color = WS.accent, shadow = WS.shadow))
        Ranked(d.artists.take(Wrapped.TOP).map { Triple(it.first, "", it.second) }, meter = true, hide = "artist")
    }
    d.songs.firstOrNull()?.let { s ->
        out += Slide(5) {
            Text("YOUR TOP SONG", style = W.kicker)
            Pic(s.pic, 220.dp)
            Text(s.title, style = W.big)
            Text(s.artist, style = W.sub)
            // (the first play in this time: the first ever only in All time, so it's said as what it is)
            Text("${n(s.plays)} plays" + (s.first?.let { if (d.period == Wrapped.Period.All) " · first played on ${day(it, "MMMM d, yyyy")}"
                else " · first this ${d.period.kind} on ${day(it, "MMMM d")}" } ?: ""), style = W.small)
        }
    }
    out += Slide(6) {
        Text("YOUR TOP SONGS", style = W.kicker)
        Ranked(d.songs.take(Wrapped.TOP).map { Triple(it.title, it.artist, it.plays) }, d.songs.take(Wrapped.TOP).map { it.pic }, meter = true, hide = "song")
    }
    d.albums.firstOrNull()?.let { a ->
        out += Slide(7) {
            Text("YOUR TOP ALBUM", style = W.kicker)
            Pic(a.pic, 200.dp)
            Text(a.name, style = W.big)
            Text("${a.artist} · ${n(a.plays)} plays", style = W.sub)
        }
        if (d.albums.size > 1) out += Slide(0) {
            Text("YOUR TOP ALBUMS", style = W.kicker)
            Ranked(d.albums.take(Wrapped.TOP).map { Triple(it.name, it.artist, it.plays) }, d.albums.take(Wrapped.TOP).map { it.pic }, meter = true, hide = "album")
        }
    }
    out += releaseSlides(d)
    out += discoverySlides(d)
    val hours = d.hours
    val peak = (0 until 24).maxBy { hours[it] }
    val night = listOf(22, 23, 0, 1, 2, 3).sumOf { hours[it] }
    val morning = (5 until 10).sumOf { hours[it] }
    val kind = if (night > 0.25 * d.scrobbles) "Night owl" else if (morning > 0.3 * d.scrobbles) "Early bird" else "Daytime listener"
    val weekday = (0 until 7).maxBy { d.weekdays[it] }
    out += Slide(0) {
        Text("WHEN YOU LISTEN", style = W.kicker)
        Text(kind, style = W.big.copy(color = WS.accent, shadow = WS.shadow))
        Text("You listened most around ${if (peak % 12 == 0) 12 else peak % 12} ${if (peak < 12) "AM" else "PM"}.", style = W.sub)
        Bars(hours, (0 until 24).map { when (it) { 0 -> "12a"; 6 -> "6a"; 12 -> "12p"; 18 -> "6p"; else -> "" } }, top = peak)
        Text("And most of all on ${Wrapped.WEEKDAYS[weekday]}.", style = W.sub)
        Bars(d.weekdays, WEEK_LETTERS, height = 50.dp, top = weekday)
    }
    if (p is Wrapped.Period.Year) {
        val best = (0 until 12).maxBy { d.months[it] }
        out += Slide(1) {
            Text("MONTH BY MONTH", style = W.kicker)
            Text("${Wrapped.MONTH_NAMES[best]} was your month", style = W.big)
            Text("${n(d.months[best])} scrobbles in ${Wrapped.MONTHS[best]}.", style = W.sub)
            Bars(d.months, Wrapped.MONTHS.map { it.take(1) }, height = 150.dp, top = best)
        }
        if (d.monthTops.size >= 2) out += Slide(6) {
            Text("YOUR YEAR, MONTH BY MONTH", style = W.kicker)
            Text("Each month's top artist", style = W.big)
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                d.monthTops.forEach { (m, artist) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(Wrapped.MONTHS[m], style = W.rank, modifier = Modifier.widthIn(min = 42.dp))
                        Text(artist, style = W.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        // (8.4, the owner's) the mood calendar: each month's top mood, and the month most given to one
        if (d.monthMoods.size >= 2) out += Slide(6) {
            Text("YOUR MOODS, MONTH BY MONTH", style = W.kicker)
            Text(d.moodiestMonth?.let { (m, mood, pct) -> "${Wrapped.MONTH_NAMES[m]} was your most $mood month" } ?: "Each month's top mood", style = W.big)
            d.moodiestMonth?.let { (m, mood, pct) -> Text("$pct% of your plays of your own songs in ${Wrapped.MONTHS[m]} were $mood.", style = W.sub) }
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                d.monthMoods.forEach { (m, mood) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(Wrapped.MONTHS[m], style = W.rank, modifier = Modifier.widthIn(min = 42.dp))
                        Text(mood, style = W.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    } else if (d.daily.isNotEmpty()) {
        val best = d.daily.indices.maxBy { d.daily[it] }
        val bestDay = p.start().plusDays(best.toLong())
        out += Slide(1) {
            Text("DAY BY DAY", style = W.kicker)
            Text(if (p is Wrapped.Period.Week) "${DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH).format(bestDay)} was your day"
                 else "${DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH).format(bestDay)} was your day", style = W.big)
            Text("${n(d.daily[best])} scrobbles that day.", style = W.sub)
            Bars(d.daily, if (p is Wrapped.Period.Week) WEEK_LETTERS else d.daily.indices.map { if (it % 7 == 0) "${it + 1}" else "" },
                height = 150.dp, top = best)
        }
    }
    out += Slide(2) {
        Text("MOMENTS", style = W.kicker)
        val busiest = d.busiest?.let { DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH).format(it) } ?: ""
        val moments = ArrayList<Pair<String, String>>()
        if (p !is Wrapped.Period.Week) moments += "${d.streak} days" to "your longest run of music, day after day"
        moments += busiest to "your biggest day: ${n(d.busiestN)} scrobbles"
        moments += (d.first?.title ?: "") to "your first song of ${p.of}, by ${d.first?.artist}"
        moments += "${d.days} days" to "of ${d.spanDays} had music in them"
        d.dayRepeat?.let { r -> moments += "“${r.song.title}”" to "on repeat: ${r.song.plays} times on ${DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH).format(r.day)}, by ${r.song.artist}" }
        moments.forEach { (big, small) ->
            Text(big, style = W.big.copy(fontSize = 22.sp, lineHeight = 26.sp)); Text(small, style = W.sub)
        }
    }
    out += loopSlides(d)
    out += diarySlides(d)
    out += typeSlide(d)
    // (no Milestones in a week's, a month's or a year's: a milestone is about all your plays, and is in All time)
    out += habitSlides(p)
    out += summary(d, p.name.uppercase())
    out += librarySlides(d)
    return out
}

private fun allTime(d: Wrapped.Data): List<Slide> {
    val out = ArrayList<Slide>()
    out += Slide(0) {
        Text("YOUR", style = W.kicker)
        Text("ALL TIME", style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text("since ${d.since}", style = W.big)
        Rule()
        Text("${d.user} · ${n(d.scrobbles)} scrobbles", style = W.sub)
        Text("Tap, or swipe, to start", style = W.small)
    }
    out += Slide(1) {
        Text("YOU'VE LISTENED FOR ABOUT", style = W.kicker)
        Text(n(d.minutes), style = W.huge)
        Text("minutes", style = W.big)
        Text("That's around ${n(Math.round(d.minutes / 1440.0).toInt())} days of music.", style = W.sub)
        val years = (LocalDate.now().year - d.since + 1).coerceAtLeast(1)
        // A day's and a year's: over the days since your first play, not whole calendar years (a history begun last
        // December was two years, and halved both)
        val days = d.first?.time?.takeIf { it > 0 }?.let { ((System.currentTimeMillis() / 1000 - it) / 86400.0).coerceAtLeast(1.0) } ?: (years * 365.0)
        Stats(listOf(n(d.scrobbles) to "scrobbles", "$years" to "years of history",
            n(Math.round(d.scrobbles / (days / 365.0).coerceAtLeast(1.0)).toInt()) to "scrobbles a year",
            n(Math.round(d.minutes / days).toInt()) to "minutes a day"))
    }
    if (d.fileGenres.isNotEmpty()) out += genreSlide(d)
    else if (d.genres.isNotEmpty()) out += Slide(2) {
        Text("YOUR GENRES", style = W.kicker)
        Text(d.genres[0], style = W.big.copy(color = WS.accent, shadow = WS.shadow))
        Rule()
        d.genres.drop(1).forEach { Text(it, style = W.sub) }
    }
    out += moodSlides(d)
    d.artists.firstOrNull()?.let { (name, plays) ->
        out += Slide(3) {
            Text("YOUR ARTIST OF ALL TIME", style = W.kicker)
            Pic(d.artistImage, 200.dp, round = true)
            Text(name, style = W.big)
            Text("${n(plays)} plays", style = W.sub)
            Ranked(d.artists.drop(1).take(Wrapped.TOP - 1).map { Triple(it.first, "", it.second) }, start = 2, meter = true, hide = "artist")
        }
    }
    out += Slide(5) {
        Text("YOUR SONGS OF ALL TIME", style = W.kicker)
        Ranked(d.songs.take(Wrapped.TOP).map { Triple(it.title, it.artist, it.plays) }, d.songs.take(Wrapped.TOP).map { it.pic }, meter = true, hide = "song")
    }
    if (d.albums.isNotEmpty()) out += Slide(7) {
        Text("YOUR ALBUMS OF ALL TIME", style = W.kicker)
        Ranked(d.albums.take(Wrapped.TOP).map { Triple(it.name, it.artist, it.plays) }, d.albums.take(Wrapped.TOP).map { it.pic }, meter = true, hide = "album")
    }
    out += releaseSlides(d)
    val counts = d.yearsCount
    // (no page when no play has a date: a library's undated counts belong to no year, and it said "0 scrobbles")
    if (counts.isNotEmpty() && counts.any { it.second > 0 }) {
        val best = counts.indices.maxBy { counts[it].second }
        out += Slide(1) {
            Text("YEAR BY YEAR", style = W.kicker)
            Text("${counts[best].first} was your year", style = W.big)
            Text("${n(counts[best].second)} scrobbles.", style = W.sub)
            Bars(counts.map { it.second }, counts.mapIndexed { i, (y, _) -> if (counts.size <= 14 || i % 2 == 0) "’${y.toString().drop(2)}" else "" },
                height = 150.dp, top = best)
        }
    }
    out += loopSlides(d)
    out += diarySlides(d)
    out += typeSlide(d)
    out += milestoneSlides(d, "so far")
    out += habitSlides(Wrapped.Period.All)
    out += summary(d, "ALL TIME")
    out += librarySlides(d)
    return out
}

/** Milestones: the songs and artists that reached 100, 250, 500, 1,000… plays (in the period, or ever). */
private fun milestoneSlides(d: Wrapped.Data, whenText: String): List<Slide> {
    val ms = d.milestones
    val top = ms.firstOrNull() ?: return emptyList()
    return listOf(Slide(4) {
        Text("MILESTONES", style = W.kicker)
        Text(n(top.plays), style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text("plays of " + (if (top.what == "song") "“${top.name}”" else top.name), style = W.big)
        Text((if (top.what == "song" && top.artist.isNotEmpty()) "by ${top.artist} · " else "") + "reached $whenText" +
            (if (top.at > 0) ", on ${day(top.at, "MMMM d")}" else ""), style = W.sub)
        if (ms.size > 1) {
            Spacer(Modifier.height(6.dp)); Rule()
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ms.drop(1).take(5).forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(n(m.plays), style = W.rank)
                        Text(if (m.what == "song" && m.artist.isNotEmpty()) "“${m.name}” · ${m.artist}" else m.name, style = W.name,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    })
}

/** How you took your songs, from the app's own counts: skips, songs always heard out, the ones you starred. */
private fun habitSlides(p: Wrapped.Period): List<Slide> {
    val z = java.time.ZoneId.systemDefault()
    val h = Music.songStats.habits(p.start().atStartOfDay(z).toEpochSecond().toDouble(),
        p.end().atStartOfDay(z).toEpochSecond().toDouble(), Music.favorites) { org.omarchy.music.StatHides.any && org.omarchy.music.StatHides.play(it.title, it.artist, it.album) }   // without what you hid from stats
    val out = ArrayList<Slide>()
    if (h.skips + h.full > 0) out += Slide(5) {
        val heard = h.full * 100 / maxOf(1, h.skips + h.full)
        Text("HOW YOU LISTEN", style = W.kicker)
        Text("$heard%", style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text("of songs heard to the end", style = W.big)
        Meter(heard / 100f)
        Text(if (heard >= 80) "A finisher: you let songs play out." else if (heard < 50) "Picky: you skip till it's the right one."
             else "You know when to move on.", style = W.sub)
        Stats(listOf(n(h.skips) to "skips", n(h.full) to "songs heard out", n(h.neverCount) to "never skipped", n(h.favsTotal) to "favorites"))
    }
    // Least skipped (it was Never skipped: few songs, as some aren't right for the mood now and then): the ones you hardly
    // ever skip, the never-skipped first, then the ones skipped only now and then
    if (h.least.isNotEmpty()) out += Slide(6) {
        val (t, sk, f) = h.least[0]
        // (songs that aren't yours came with no picture: looked up as Most played's are, each shown as it is found)
        LaunchedEffect(Unit) { TopArt.lookUp { h.least.map { it.first } } }
        val found = TopArt.tick
        Text("LEAST SKIPPED", style = W.kicker)
        // (a top 15: the first one's line is one short line, so the whole list fits)
        Text("“${t.title}” by ${t.artist}: heard to the end $f times, " + if (sk == 0) "not skipped once" else "skipped only ${if (sk == 1) "once" else "$sk times"}",
            style = W.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        // each one's share heard to the end (100: never skipped), its bar the same
        Ranked(h.least.map { (s, k, f) -> Triple(s.title, s.artist, Math.round((1 - org.omarchy.music.SongStats.rate(k, f)) * 100).toInt()) },
            h.least.map { if (found >= 0) trackPic(TopArt.withCover(it.first)) else null }, meter = true, hide = "song")
        Text("% of plays heard to the end (100: never skipped)", style = W.small)
    }
    if (h.mostSkipped.isNotEmpty()) out += Slide(4) {
        val (t, k) = h.mostSkipped[0]
        LaunchedEffect(Unit) { TopArt.lookUp { h.mostSkipped.map { it.first } } }
        val found = TopArt.tick
        Text("MOST SKIPPED", style = W.kicker)
        Text("“${t.title}” by ${t.artist}: skipped $k time${if (k != 1) "s" else ""}", style = W.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Ranked(h.mostSkipped.map { Triple(it.first.title, it.first.artist, it.second) }, h.mostSkipped.map { if (found >= 0) trackPic(TopArt.withCover(it.first)) else null }, meter = true, hide = "song")
        Text("Skips: gone with more than ${org.omarchy.music.SongStats.SKIP_LEFT} seconds left", style = W.small)
    }
    if (h.favsAdded.isNotEmpty()) out += Slide(7) {
        Text("NEW FAVORITES", style = W.kicker)
        Text(n(h.favsAdded.size), style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text(if (h.favsAdded.size == 1) "song starred" else "songs starred", style = W.big)
        h.favsAdded.take(5).forEach { Text("★  ${it.title} · ${it.artist}", style = W.sub, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
    return out
}

/** The last slide: the lot on one card, to save as a picture. */
private fun summary(d: Wrapped.Data, title: String) = Slide(3) {
    // The card fills the screen: its height is the slide's (less the top bar and Share), and the type grows with it
    val room = LocalSlideSize.current   // (in the slide's scaled dp: the top bar's 112dp is 112 / scale of them)
    val cardH = (room.height - 112.dp / LocalSlideScale.current - 40.dp - 70.dp).coerceAtLeast(420.dp)
    // a list line's font size: 16 lines fit the height, and about 34 letters a column fit the width
    // (with repeats in this time there is a third list, your top obsessions: three narrower columns, a little smaller)
    val obsessions = d.loops?.top.orEmpty().take(15)
    val cols = if (obsessions.isEmpty()) 2 else 3
    val colW = ((minOf(room.width, SLIDE_MAX_WIDTH + 56.dp) - 56.dp).value / cols)
    // A tall, narrow card (a phone held upright): the lists go one under another, each the card's whole width, so a
    // song's whole name, its artist and its repeats are always there (side by side they were cut off). Top artists,
    // whose names are short, take eight rows in two columns (each with its plays); songs and obsessions fifteen rows each.
    val tall = room.width.value < 560f && cardH.value > room.width.value * 1.15f
    val line = if (tall) (cardH.value / 46f).coerceIn(9f, 16f)   // (a tall card: the genres' line; the lists size themselves)
        else minOf((cardH.value * 0.56f) / 16f * 0.55f, colW / (if (cols == 3) 26f else 34f) / 0.55f).coerceIn(if (cols == 3) 9f else 10f, 20f)
    val k = if (tall) 0.85f else line / 11f
    Column(Modifier.fillMaxWidth().height(cardH)
        .background(WS.card).background(Brush.linearGradient(listOf(WS.accent.copy(alpha = 0.20f), Color.Transparent)))
        .border(1.dp, WS.line, RoundedCornerShape(4.dp)).padding(horizontal = (16 * k).coerceAtMost(32f).dp, vertical = (16 * k).coerceAtMost(28f).dp),
        verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Pic(d.artistImage, (48 * k).coerceAtMost(80f).dp, round = true)
            Column(Modifier.weight(1f)) {
                Text("$title WRAPPED", style = W.kicker.copy(fontSize = W.kicker.fontSize * k.coerceAtMost(1.4f)))
                Text(d.user, style = W.mid.copy(fontSize = W.mid.fontSize * k.coerceAtMost(1.4f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Rule()
        // Top 15 artists and top 15 songs side by side (and your 15 most repeated songs, each with its repeats), then the top 5 genres, then the time in minutes and hours
        val obsessionLines = obsessions.map { (l, c) ->
            val t = runCatching { org.omarchy.music.Music.mineOf(l.track) }.getOrDefault(l.track)
            "${n(c)}×  ${t.title}" + (t.artist.split(",")[0].trim().takeIf { !org.omarchy.music.noArtistNamed(it) }?.let { " - $it" } ?: "") }
        // Each with its count first, as the obsessions have theirs: an artist's plays, a song's plays
        val artistLines = d.artists.take(15).map { (name, plays) -> "${n(plays)}×  $name" }
        val songLines = d.songs.take(15).map { "${n(it.plays)}×  ${it.title} - ${it.artist.split(",")[0].trim()}" }
        // (8.4.48, the owner's: "increase the size as much as possible on the font… so that it is easier and clearer to
        // read") A tall card: the lists take all the room the card's other parts leave, measured, and their type is as
        // big as fits it (it was sized for a guess at that room, and came out small with space to spare).
        if (tall) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp)) {
            val heads = if (obsessionLines.isEmpty()) 2 else 3
            val lines = 8 + songLines.size + obsessionLines.size + heads * 1.45f
            val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
            val big = (maxHeight.value / lines / 1.16f / fs).coerceIn(7f, 24f)
            val exact = androidx.compose.ui.text.style.LineHeightStyle(androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                androidx.compose.ui.text.style.LineHeightStyle.Trim.None)
            val item = W.name.copy(fontSize = big.sp, lineHeight = (big * 1.16f).sp, lineHeightStyle = exact)
            val head = W.small.copy(fontSize = (big * 0.85f).sp, lineHeight = (big * 1.16f).sp, lineHeightStyle = exact)
            Column {
            Text("TOP ARTISTS", style = head)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 0 until 2) Column(Modifier.weight(1f)) {
                    for (i in c * 8 until minOf(artistLines.size, c * 8 + 8)) Text("${i + 1}  ${artistLines[i]}", style = item, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text("TOP SONGS", style = head, modifier = Modifier.padding(top = (big * 0.29f).dp))
            songLines.forEachIndexed { i, it -> Text("${i + 1}  $it", style = item, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (obsessionLines.isNotEmpty()) {
                Text("TOP OBSESSIONS", style = head, modifier = Modifier.padding(top = (big * 0.29f).dp))
                obsessionLines.forEachIndexed { i, it -> Text("${i + 1}  $it", style = item, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            }
        } else
        Row(horizontalArrangement = Arrangement.spacedBy(((if (cols == 3) 10 else 16) * k).dp)) {
            // (an obsession's count goes first, so it is never the part cut off: "164×  Next Semester - twenty one pilots")
            (listOf("TOP ARTISTS" to artistLines, "TOP SONGS" to songLines) +
                (if (obsessions.isEmpty()) emptyList() else listOf("TOP OBSESSIONS" to obsessionLines))).forEach { (head, items) ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy((3 * k).dp)) {
                    Text(head, style = W.small.copy(fontSize = W.small.fontSize * k.coerceAtMost(1.4f)))
                    items.forEachIndexed { i, it -> Text("${i + 1}  $it", style = W.name.copy(fontSize = line.sp), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        val genres = d.fileGenres.map { it.first }.ifEmpty { d.genres }.take(5)
        if (genres.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("TOP GENRES", style = W.small.copy(fontSize = W.small.fontSize * k.coerceAtMost(1.4f)))
            Text(genres.mapIndexed { i, g -> "${i + 1}  $g" }.joinToString("   "), style = W.name.copy(fontSize = line.sp), maxLines = if (tall) 1 else 2, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf("MINUTES" to n(d.minutes), "HOURS" to n(((d.minutes + 30) / 60).toInt()), "SCROBBLES" to n(d.scrobbles)).forEach { (head, value) ->
                Column(Modifier.weight(1f)) {
                    Text(head, style = W.small.copy(fontSize = W.small.fontSize * k.coerceAtMost(1.4f)))
                    Text(value, style = W.mid.copy(color = WS.accent, shadow = WS.shadow, fontSize = W.mid.fontSize * k.coerceAtMost(2f)),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    val sharing = LocalSharing.current
    Box(Modifier.alpha(if (sharing?.busy == true) 0f else 1f)) {   // (kept in place, so nothing moves)
        Pill("Share…") { sharing?.open?.invoke() }
    }
}




// ---- the pages from your files, your history and the listening diary ----

/** "12 hours", "45 min": how long seconds of listening is. */
private fun span(secs: Double) = Listening.duration(secs)

/** A page that needs the listening diary when it has nothing yet (it counts from 3.0 on). */
@Composable
private fun DiaryEmpty(what: String) {
    Text("Counting from now: play some music", style = W.big)
    Text("$what comes from the app's own listening diary, which started with this version. Play some music and come back.", style = W.sub)
}

/** Your top genres by your files' genre tags. */
private fun genreSlide(d: Wrapped.Data): Slide {
    val g = d.fileGenres
    return Slide(2) {
        Text("YOUR TOP GENRES", style = W.kicker)
        Text(g[0].first, style = W.big.copy(color = WS.accent, shadow = WS.shadow))
        Text("${n(g[0].second)} plays", style = W.sub)
        Rule()
        if (g.size > 1) Ranked(g.drop(1).map { Triple(it.first, "", it.second) }, start = 2, meter = true)
        Text("Genre variety: ${Math.round(d.genreScore * 100)} of 100, ${Listening.diversityWord(d.genreScore)}. " +
            "From the genre tags in your own files.", style = W.small)
    }
}

/** Your top moods (Moods), and how varied they were. */
private fun moodSlides(d: Wrapped.Data): List<Slide> {
    val m = d.moods
    if (m.isEmpty()) return emptyList()
    return listOf(Slide(6) {
        Text("YOUR TOP MOODS", style = W.kicker)
        Text(m[0].first.replaceFirstChar { it.uppercase() }, style = W.big.copy(color = WS.accent, shadow = WS.shadow))
        Text("${Math.round(m[0].second * 100.0 / m.sumOf { it.second }.coerceAtLeast(1))}% of your plays of your own songs", style = W.sub)
        Rule()
        Ranked(m.map { Triple(it.first.replaceFirstChar { c -> c.uppercase() }, "", it.second) }, meter = true)
        Text("Mood variety: ${Math.round(d.moodScore * 100)} of 100, ${Listening.diversityWord(d.moodScore)}.", style = W.small)
    })
}

/** Your top singles, EPs and soundtracks (your own songs that sit in Singles, EPs and Soundtracks). */
private fun releaseSlides(d: Wrapped.Data): List<Slide> {
    val out = ArrayList<Slide>()
    listOf(Triple("YOUR TOP SINGLES", d.singles, 3), Triple("YOUR TOP EPS", d.eps, 5), Triple("YOUR TOP SOUNDTRACKS", d.soundtracks, 6)).forEach { (head, list, color) ->
        if (list.isNotEmpty()) out += Slide(color) {
            Text(head, style = W.kicker)
            if (list.size <= 6) {   // a few: the top one big
                Box(Modifier.holdOnly({ WrappedPick.ask = WrappedPick.Ask(list[0].name, list[0].artist, list[0].file.ifEmpty { null }) })) {
                    Pic(WrappedPick.over(list[0].name, list[0].artist) ?: list[0].pic, 150.dp) }
                Text(list[0].name, style = W.big)
                Text("${list[0].artist} · ${n(list[0].plays)} plays", style = W.sub)
                if (list.size > 1) Ranked(list.drop(1).map { Triple(it.name, it.artist, it.plays) }, list.drop(1).map { it.pic }, start = 2, meter = true, hide = "album")
            } else   // a full top 15: one list, as the top songs, so all of it fits on one screen
                Ranked(list.map { Triple(it.name, it.artist, it.plays) }, list.map { it.pic }, meter = true, hide = "album")
        }
    }
    return out
}

/** Discoveries: songs and artists you played for the first time ever in the period. */
private fun discoverySlides(d: Wrapped.Data): List<Slide> {
    if (!d.firstsKnown || d.discoveredCount == 0) return emptyList()
    val out = ArrayList<Slide>()
    out += Slide(5) {
        Text("YOUR DISCOVERIES", style = W.kicker)
        Text(n(d.discoveredCount), style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text(if (d.discoveredCount == 1) "song new to you" else "songs new to you", style = W.big)
        Text("Played for the very first time in ${d.period.of}. The ones you played most:", style = W.sub)
        Ranked(d.discovered.map { Triple(it.title, it.artist, it.plays) }, d.discovered.map { it.pic }, meter = true, hide = "song")
    }
    if (d.newArtists.isNotEmpty()) out += Slide(1) {
        Text("NEW ARTISTS", style = W.kicker)
        Text(n(d.newArtistCount), style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text("artists you'd never played before", style = W.big)
        if (d.artistCount > 0) Text("${Math.round(d.newArtistCount * 100.0 / d.artistCount)}% of the artists you played.", style = W.sub)
        Ranked(d.newArtists.map { Triple(it.first, "", it.second) }, meter = true, hide = "artist")
    }
    return out
}

private val FROM_NAMES = mapOf("playlist" to "Your playlists", "album" to "Albums", "artist" to "Artist pages", "search" to "Search",
    "dj" to "The DJ", "radio" to "Radio and ∞", "other" to "Other lists: My music, folders, favourites…")
private val OUT_NAMES = mapOf("car" to "Car", "bluetooth" to "Bluetooth", "speaker" to "Speaker", "usb" to "USB", "wired" to "Wired", "headset" to "Wired")

/** From the listening diary: your playlists, where your music was played from, your outputs, and your searches. */
private fun diarySlides(d: Wrapped.Data): List<Slide> {
    val log = d.log
    val empty = log.secs <= 0
    val out = ArrayList<Slide>()
    out += Slide(7) {
        Text("YOUR TOP PLAYLISTS", style = W.kicker)
        if (empty) DiaryEmpty("Time in your playlists")
        else if (log.playlists.isEmpty()) {
            Text("No playlists yet", style = W.big)
            Text("None of your listening came from your own playlists this time.", style = W.sub)
        } else {
            val p = log.playlists[0]
            Text(p.name, style = W.big.copy(color = WS.accent, shadow = WS.shadow))
            Text("${span(p.secs)} · ${n(p.plays)} songs · ${Math.round(p.shuffledSecs * 100 / p.secs.coerceAtLeast(1.0))}% shuffled", style = W.sub)
            Rule()
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                log.playlists.forEachIndexed { i, x ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("${i + 1}", style = W.rank, modifier = Modifier.widthIn(min = 26.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(x.name, style = W.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sh = Math.round(x.shuffledSecs * 100 / x.secs.coerceAtLeast(1.0))
                            Text("${n(x.plays)} songs · " + if (sh >= 95) "shuffled" else if (sh <= 5) "in order" else "$sh% shuffled", style = W.small)
                            Meter((x.secs / log.playlists[0].secs.coerceAtLeast(1.0)).toFloat())
                        }
                        Text(span(x.secs), style = W.small)
                    }
                }
            }
        }
    }
    if (!empty) out += Slide(2) {
        Text("WHERE YOUR MUSIC CAME FROM", style = W.kicker)
        val top = log.kinds.first()
        Text(FROM_NAMES[top.first] ?: top.first, style = W.big.copy(color = WS.accent, shadow = WS.shadow))
        Text("${Math.round(top.second * 100 / log.secs)}% of your listening time", style = W.sub)
        Rule()
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            log.kinds.forEach { (k, secs) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row { Text(FROM_NAMES[k] ?: k, style = W.name, modifier = Modifier.weight(1f)); Text(span(secs), style = W.small) }
                    Meter((secs / log.secs).toFloat())
                }
            }
        }
        log.shuffle?.let { Text("From your lists, ${Math.round(it * 100)}% was shuffled and ${100 - Math.round(it * 100)}% in order.", style = W.small) }
        if (log.session > 0) Text("Your longest session: ${span(log.session)} of music, one song after another.", style = W.small)
    }
    out += Slide(5) {
        Text("WHERE YOU LISTENED", style = W.kicker)
        if (empty) DiaryEmpty("Listening by device")
        else {
            val top = log.devices.first()
            Text(top.name, style = W.big.copy(color = WS.accent, shadow = WS.shadow))
            Text("${span(top.secs)} · ${Math.round(top.secs * 100 / log.secs)}% of your listening", style = W.sub)
            Rule()
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                log.devices.forEach { x ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row {
                            Text(x.name, style = W.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(span(x.secs), style = W.small)
                        }
                        Text("${OUT_NAMES[x.kind] ?: x.kind.replaceFirstChar { it.uppercase() }} · ${n(x.plays)} songs", style = W.small)
                        Meter((x.secs / log.secs).toFloat())
                    }
                }
            }
        }
    }
    out += Slide(3) {
        Text("MOST SEARCHED", style = W.kicker)
        if (empty) DiaryEmpty("Your most searched songs")
        else if (log.searched.isEmpty()) {
            Text("Nothing from search yet", style = W.big)
            Text("Songs you play from search, or put in the queue from it, show up here, and songs you ask for by name with hands-free.", style = W.sub)
        } else {
            val s = log.searched[0]
            Text("The songs you went looking for: played from search, put in the queue from it, or asked for by name with hands-free", style = W.sub)
            Pic(s.pic, 150.dp)
            Text(s.title, style = W.big)
            Text("${s.artist} · started from search ${s.plays} time${if (s.plays != 1) "s" else ""}", style = W.sub)
            if (log.searched.size > 1) Ranked(log.searched.drop(1).map { Triple(it.title, it.artist, it.plays) },
                log.searched.drop(1).map { it.pic }, start = 2, meter = true, hide = "song")
        }
    }
    return out
}

/** The listener type: a fun name, a line, and what made it. */
/** Repeats: the songs you let play again with Repeat one in this time (RepeatFactsRules.Summary). Nothing when there
 *  were none. */
private fun loopSlides(d: Wrapped.Data): List<Slide> {
    val l = d.loops ?: return emptyList()
    val out = ArrayList<Slide>()
    fun pic(t: org.omarchy.music.Track): Any? = trackPic(org.omarchy.music.Music.mineOf(t))
    val first = l.top.first()
    out += Slide(2) {
        Text("ON REPEAT ONE", style = W.kicker)
        Text("${n(l.total)} repeat${if (l.total != 1) "s" else ""}", style = W.huge.copy(fontSize = 36.sp, lineHeight = 42.sp, color = WS.accent, shadow = WS.shadow))
        val hours = l.secs / 3600.0
        Text("You let ${n(l.songs)} song${if (l.songs != 1) "s" else ""} play again by ${if (l.songs != 1) "themselves" else "itself"}" +
            (if (hours >= 1.0) ": about ${n(hours.toInt())} hour${if (hours.toInt() != 1) "s" else ""} of the same songs, again" else if (l.secs >= 120) ": about ${n((l.secs / 60).toInt())} minutes of the same songs, again" else "") + ".", style = W.sub)
        l.type?.let { (name, why) ->
            Rule()
            Text(name, style = W.mid.copy(color = WS.accent, shadow = WS.shadow))
            Text(why, style = W.small)
        }
    }
    out += Slide(5) {
        Text("YOUR BIGGEST OBSESSION", style = W.kicker)
        Pic(pic(first.first.track), 220.dp)
        Text(first.first.track.title, style = W.big)
        Text(first.first.track.artist, style = W.sub)
        Text(org.omarchy.music.RepeatLoopRules.times(first.second) + (if (first.first.best >= 3) " · ${first.first.best} times in a row at most" else ""), style = W.small)
    }
    if (l.top.size >= 2) out += Slide(6) {
        Text("YOUR MOST REPEATED SONGS", style = W.kicker)
        Ranked(l.top.map { Triple(it.first.track.title, it.first.track.artist, it.second) }, l.top.map { pic(it.first.track) }, meter = true, hide = "song")
    }
    if (l.artists.size >= 2) out += Slide(4) {
        Text("YOUR MOST REPEATED ARTISTS", style = W.kicker)
        Ranked(l.artists.map { Triple(it.first, "", it.second) }, meter = true, hide = "artist")
    }
    val moments = ArrayList<Pair<String, String>>()
    l.bestRun?.let { (loop, run) -> moments += "$run in a row" to "your longest run: “${loop.track.title}” by ${loop.track.artist}" +
        (runCatching { " on " + DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH).format(LocalDate.parse(loop.bestDay)) }.getOrDefault("")) }
    l.topDay?.let { (day, count, song) -> runCatching { DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH).format(LocalDate.parse(day)) }.getOrNull()?.let {
        moments += it to "your repeat day: ${n(count)} repeat${if (count != 1) "s" else ""}" + if (song.isNotEmpty()) ", mostly “$song”" else "" } }
    if (l.weekdays.sum() >= 5) { val wd = l.weekdays.indices.maxBy { l.weekdays[it] }
        moments += listOf("Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays")[wd] to "the day of the week you repeat songs most" }
    if (l.hours.sum() >= 5) { val h = l.hours.indices.maxBy { l.hours[it] }
        moments += (when (h) { in 5..11 -> "Mornings"; in 12..16 -> "Afternoons"; in 17..21 -> "Evenings"; else -> "Late nights" }) to
            "when you repeat songs most (around ${if (h % 12 == 0) 12 else h % 12} ${if (h < 12) "am" else "pm"})" }
    if (moments.isNotEmpty()) out += Slide(7) {
        Text("REPEAT MOMENTS", style = W.kicker)
        moments.forEach { (big, small) -> Text(big, style = W.big.copy(fontSize = 22.sp, lineHeight = 26.sp)); Text(small, style = W.sub) }
    }
    if (l.months.size >= 2) out += Slide(1) {
        Text("OBSESSION OF EACH MONTH", style = W.kicker)
        Text("The song you repeated most", style = W.big)
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            l.months.takeLast(12).forEach { (month, loop, count) ->
                // held: hide it from stats, and the month's next most repeated song takes its place
                Row(Modifier.holdOnly({ WrappedPick.held = WrappedPick.Held(loop.track.title, loop.track.artist, "song", null) }),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(Wrapped.MONTHS.getOrElse((month.drop(5).toIntOrNull() ?: 1) - 1) { "" }, style = W.rank, modifier = Modifier.widthIn(min = 42.dp))
                    // the song, then whose it is and how often it went round that month
                    // (as your own file names it when you have it: a history may have it under someone else)
                    val t = remember(loop.track) { runCatching { org.omarchy.music.Music.mineOf(loop.track) }.getOrDefault(loop.track) }
                    val who = t.artist.split(",")[0].trim().takeIf { !org.omarchy.music.noArtistNamed(it) }
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = W.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text((if (who != null) "$who · " else "") + org.omarchy.music.RepeatLoopRules.times(count), style = W.small,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    return out
}

private fun typeSlide(d: Wrapped.Data): List<Slide> {
    val k = d.type ?: return emptyList()
    return listOf(Slide(4) {
        Text("YOUR LISTENER TYPE", style = W.kicker)
        Text(k.name, style = W.huge.copy(fontSize = 36.sp, lineHeight = 42.sp, color = WS.accent, shadow = WS.shadow))
        Text(k.line, style = W.sub)
        Rule()
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            k.traits.forEach { t ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(WS.fg.copy(alpha = 0.07f))
                    .border(1.dp, WS.fg.copy(alpha = 0.10f), RoundedCornerShape(6.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(t.word, style = W.mid)
                    Text(t.why, style = W.small)
                }
            }
        }
        if (k.traits.isEmpty()) Text("No one habit stands out: you're a bit of everything.", style = W.small)
    })
}

/** The ending: your library now, how long it would take to play it all, and how varied it is. */
private fun librarySlides(d: Wrapped.Data): List<Slide> {
    val l = d.library ?: return emptyList()
    if (l.songs == 0) return emptyList()
    return listOf(Slide(0) {
        Text("YOUR LIBRARY", style = W.kicker)
        Text(n(l.songs), style = W.huge.copy(color = WS.accent, shadow = WS.shadow))
        Text("songs, and counting", style = W.big)
        Text("Playing every one of them back to back would take ${span(l.secs)}.", style = W.sub)
        Stats(listOf(n(l.albums) to "albums", n(l.eps) to "EPs", n(l.singles) to "singles", n(l.artists) to "artists",
            n(l.genres.size) to "genres", n(l.moods.size) to "moods"))
        Spacer(Modifier.height(4.dp))
        Text("GENRE VARIETY · ${Math.round(l.genreScore * 100)} OF 100", style = W.kicker)
        Meter(l.genreScore.toFloat())
        Text(Listening.diversitySentence(l.genreScore, l.genres.size, "genre", l.genres.firstOrNull()?.first), style = W.sub)
        if (l.moods.isNotEmpty()) {
            Text("MOOD VARIETY · ${Math.round(l.moodScore * 100)} OF 100", style = W.kicker)
            Meter(l.moodScore.toFloat())
            Text(Listening.diversitySentence(l.moodScore, l.moods.size, "mood", l.moods.firstOrNull()?.first), style = W.sub)
        }
        Text("Variety: how evenly your songs spread across genres (or moods). 100: all the same size; near 0: one has nearly all.", style = W.small)
    })
}

/** What Wrapped counts: every source and stat, in plain words (diarySince: when the listening diary began). */
@Composable
private fun WhatCounts(diarySince: Long) {
    Text("WHAT WRAPPED COUNTS", style = W.kicker)
    Text("Where every number comes from", style = W.big)
    Rule()
    Wrapped.COUNTS.forEach { (head, what) ->
        Text(head, style = W.name.copy(color = WS.accent), modifier = Modifier.padding(top = 6.dp))
        Text(what, style = W.sub)
    }
    if (diarySince > 0) Text("The listening diary on this device began on ${day(diarySince, "MMMM d, yyyy")}.", style = W.small)
}

/** A period asked for from outside (the PC's command line: wrapped month): Wrapped opens on it. */
object WrappedAsk {
    @Volatile var period: Wrapped.Period? = null
    fun take(): Wrapped.Period? = period.also { period = null }
}


/** Your Wrapped (this year's) to try a style on, for Make your own Wrapped's pictures; loaded once. */
private var previewData by mutableStateOf<Wrapped.Data?>(null)
private var previewLoading = false

/** Make your own Wrapped's pictures: every slide of your Wrapped (this year's) in the style being made, small, to swipe
 *  left and right through; the sample slide (fallback) until yours has loaded, or when there's nothing to show yet. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WrapSlidesPreview(modifier: Modifier, fallback: @Composable () -> Unit) {
    LaunchedEffect(Unit) {
        if (previewData == null && !previewLoading) {
            previewLoading = true
            Music.bg({ Wrapped.load(Music.ctx, Wrapped.Period.Year(Wrapped.year())) { } }) { d, _ ->
                previewLoading = false
                if (d != null && !d.empty) previewData = d
            }
        }
    }
    val d = previewData
    if (d == null) { Box(modifier) { fallback() }; return }
    val slides = remember(d) { if (d.period == Wrapped.Period.All) allTime(d) else periodSlides(d) }
    val pager = rememberPagerState { slides.size }
    val scope = rememberCoroutineScope()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val fullW = 400.dp; val fullH = 780.dp   // drawn at a phone's size, then shrunk into the picture
            val k = minOf(maxWidth / fullW, maxHeight / fullH)
            HorizontalPager(pager, Modifier.fillMaxSize(), pageSpacing = 10.dp) { i ->
                val sl = slides[i]
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(Modifier.requiredSize(fullW, fullH).graphicsLayer(scaleX = k, scaleY = k).clip(RoundedCornerShape(28.dp))) {
                        BoxWithConstraints(Modifier.fillMaxSize()) {
                            val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
                            val tint = WS.tint(sl.color); val glow = WS.glow(sl.color); val g = if (WS.gradients) 1f else 0f
                            Box(Modifier.fillMaxSize().background(WS.bg)
                                .background(Brush.linearGradient(0f to tint.copy(alpha = WS.tintAlpha * g), 0.62f to WS.bg.copy(alpha = 0f),
                                    start = Offset(w * 0.4f, 0f), end = Offset(w * 0.6f + h * 0.27f, h)))
                                .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.30f * g), Color.Transparent),
                                    center = Offset(w * 0.92f, h * 0.08f), radius = maxOf(w, h) * 0.38f))
                                .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.22f * g), Color.Transparent),
                                    center = Offset(0f, h), radius = maxOf(w, h) * 0.45f))) {
                                if (WS.simple) SimplisticBackdrop(picture = true, vivid = WS.simpleLook)
                                if (WS.stars) Stars()
                                if (WS.fx.isNotEmpty()) LookEffects(WS.fx, accent = WS.accent, fg = WS.fg, bg = WS.bg, look = WS.follow)
                                CompositionLocalProvider(LocalSlideInPreview provides true) {
                                    SlideScaled(fullW, fullH) { SlideColumn(10.dp, centred = true, content = sl.content) }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("\u2039", style = T.title.copy(color = C.accent), modifier = Modifier.clip(CircleShape)
                .pointerInput(Unit) { detectTapGestures { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } } }
                .padding(horizontal = 12.dp, vertical = 2.dp))
            Text("Slide ${pager.currentPage + 1} of ${slides.size} \u00B7 swipe for the others", style = T.sub)
            Text("\u203A", style = T.title.copy(color = C.accent), modifier = Modifier.clip(CircleShape)
                .pointerInput(Unit) { detectTapGestures { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(slides.size - 1)) } } }
                .padding(horizontal = 12.dp, vertical = 2.dp))
        }
    }
}

/** Make your own Wrapped's picture: a slide in the style being made (MyWraps.draft), with its colours, glow, type, covers,
 *  bars, tiles, stars and effects; i: which slide colour it shows. */
@Composable
fun WrapStylePreview(i: Int, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(18.dp)).background(WS.bg)) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val tint = WS.tint(i); val glow = WS.glow(i); val g = if (WS.gradients) 1f else 0f
        Box(Modifier.fillMaxSize()
            .background(Brush.linearGradient(0f to tint.copy(alpha = WS.tintAlpha * g), 0.62f to WS.bg.copy(alpha = 0f),
                start = Offset(w * 0.4f, 0f), end = Offset(w * 0.6f + h * 0.27f, h)))
            .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.30f * g), Color.Transparent), center = Offset(w * 0.92f, h * 0.08f), radius = maxOf(w, h) * 0.38f))
            .background(Brush.radialGradient(listOf(tint.copy(alpha = 0.22f * g), Color.Transparent), center = Offset(0f, h), radius = maxOf(w, h) * 0.45f))) {
            if (WS.simple) SimplisticBackdrop(picture = true, vivid = WS.simpleLook)
            if (WS.stars) Stars()
            if (WS.fx.isNotEmpty()) LookEffects(WS.fx, accent = WS.accent, fg = WS.fg, bg = WS.bg, look = WS.follow)   // in the Wrapped style's colours
            Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp * WS.spacing)) {
                Text("YOUR TOP SONGS", style = W.kicker)
                Text("Your year in music", style = W.big)
                Text("12,480 minutes", style = W.huge.copy(fontSize = W.huge.fontSize * 0.6f, lineHeight = W.huge.lineHeight * 0.6f))
                Ranked(listOf(Triple("A song you love", "Its artist", 120), Triple("Another one", "Someone else", 84), Triple("And a third", "A band", 52)),
                    listOf(null, null, null), meter = true)
                Stats(listOf("214" to "artists", "38" to "day streak"))
            }
        }
    }
}

/** A Wrapped style's colours worked out for any look (not only the one in use), for a preset's picture: what WS gives
 *  for the style in use, for style with look's colours. */
private class WrapPal(val bg: Color, val fg: Color, val muted: Color, val accent: Color, val gradients: Boolean, val tintAlpha: Float,
                      val tint: Color, val glow: Color, val shadow: Shadow?, val heavy: Boolean, val scale: Float, val round: Boolean,
                      val bar: Float, val fx: Set<String>, val stars: Boolean, val simple: Boolean = false, val vivid: Boolean = false)

/** The look a sample slide is drawn in. live: the app as it is now, its effects, stars and the cover's colours too (Your
 *  look in Wrapped's Style menu came out as plain as Simplistic mode with the Simple look: 30 Dec 2026, the owner's). */
@Composable
private fun wrapLook(look: String, live: Boolean): SeenLook = seenLook(look, here = live)

/** fx: the effects a preset has, in place of the look's own (null: the look's). */
private fun wrapPal(style: String, c: Looks.LookColors, key: String = "", fx: Set<String>? = null): WrapPal {
    val fxHere = fx?.filter { LookFx.keyOf(it) != "stars" }?.toSet() ?: c.fx
    val starsHere = fx?.let { LookFx.has(it, "stars") } ?: c.stars
    val my = if (style.startsWith("mywrap-") || style.startsWith("wrap-")) MyWraps.style(style) else null
    if (my != null) return WrapPal(Color(my.bg), Color(my.fg), Color(my.muted), Color(my.accent), my.gradients, my.glow,
        Color(my.slides[0]), Color(my.slides[1 % my.slides.size]), if (my.neonText) Shadow(Color(my.accent).copy(alpha = 0.85f), blurRadius = 18f) else null,
        my.heavy, my.textScale, my.roundCovers, my.bar, my.fx, my.stars)
    // (the Simple look, not the mode: your effects and stars are over it, as WS has them)
    val simpleLook = style == "look" && key == Looks.SIMPLISTIC && !Simplistic.on
    if (style == org.omarchy.music.SimplisticRules.STYLE || (style == "look" && Simplistic.on) || simpleLook) return WrapPal(SIMPLE_BG, Color(0xFFF5F5F7), if (simpleLook) c.muted else Color(0xFFC9CBD2), if (simpleLook) c.accent else Color.White,
        false, 0f, SIMPLE_TINT, SIMPLE_TINT, null, true, 1f, false, 5f,
        if (simpleLook) fxHere else emptySet(), simpleLook && starsHere, simple = true, vivid = simpleLook)
    val look = style == "look"
    val neon = if (look) null else Looks.NEON[style]?.second
    val black = !look && (style == "neon" || style == "mono" || neon != null)
    val darker = lerp(c.bg, Color.Black, if (c.bg.luminance() > 0.5f) 0.07f else 0.45f)
    val bg = if (look) c.bg else if (style == "paper") Color(0xFFF2EBDD) else if (black) Color.Black else darker
    val fg = when { look -> c.fg; style == "paper" -> Color(0xFF1F1A14); style == "mono" -> Color.White; black -> Color(0xFFF5F2F2); else -> c.fg }
    val muted = when { look -> c.muted; style == "paper" -> Color(0xFF6D6354); style == "mono" -> Color(0xFFB0B0B0)
        neon != null -> lerp(Color(0xFF9A9A9A), neon, 0.3f); else -> c.muted }
    val accent = if (look) c.accent else when (style) { "paper" -> Color(0xFFC2410C); "mono" -> Color.White; "minimal" -> c.fg
        "neon" -> CYAN; else -> neon ?: c.accent }
    val shadow = if ((look && c.glow) || (!look && (style == "neon" || neon != null))) Shadow(accent.copy(alpha = 0.85f), blurRadius = 18f) else null
    val gradients = look || style !in setOf("minimal", "paper", "mono")
    val tintAlpha = if (look) 0.35f else if (neon != null) 0.20f else if (style == "neon") 0.30f else 0.5f
    val tint = if (look) c.accent else neon ?: if (style == "neon") NEON_SLIDE[0] else c.accent
    val glow = if (look) c.accent else neon ?: if (style == "neon") NEON_GLOW[0] else MAGENTA
    return WrapPal(bg, fg, muted, accent, gradients, tintAlpha, tint, glow, shadow, true, 1f, false, 5f,
        if (look) fxHere else emptySet(), look && starsHere)
}

/** A preset's Wrapped: one slide (your top songs) in its Wrapped style and look, as a picture to swipe to. */
@Composable
fun WrapPresetSlide(style: String, look: String, modifier: Modifier, fx: Set<String>? = null, live: Boolean = false) {
    val seen = wrapLook(look, live); val p = wrapPal(style, seen.c, look, fx)
    val follow = if (style == "look") seen.follow else p.accent   // (the effects set to the look's colour)
    val thumb = if (style == "look" && seen.cover && !Simplistic.on) seen.follow else p.accent   // (the sample covers: in the playing one's colour, not white)
    fun k(v: Float) = (v * p.scale).sp
    val wt = { heavy: FontWeight, light: FontWeight -> if (p.heavy) heavy else light }
    BoxWithConstraints(modifier.clip(RoundedCornerShape(18.dp)).background(p.bg)) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val g = if (p.gradients) 1f else 0f
        Box(Modifier.fillMaxSize()
            .background(Brush.linearGradient(0f to p.tint.copy(alpha = p.tintAlpha * g), 0.62f to p.bg.copy(alpha = 0f),
                start = Offset(w * 0.4f, 0f), end = Offset(w * 0.6f + h * 0.27f, h)))
            .background(Brush.radialGradient(listOf(p.glow.copy(alpha = 0.30f * g), Color.Transparent), center = Offset(w * 0.92f, h * 0.08f), radius = maxOf(w, h) * 0.38f))
            .background(Brush.radialGradient(listOf(p.tint.copy(alpha = 0.22f * g), Color.Transparent), center = Offset(0f, h), radius = maxOf(w, h) * 0.45f))) {
            if (p.simple) SimplisticBackdrop(picture = true, vivid = p.vivid)
            if (p.stars) Stars()
            if (p.fx.isNotEmpty()) LookEffects(p.fx, accent = p.accent, fg = p.fg, bg = p.bg, look = follow)
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                Text("YOUR TOP SONGS", style = T.body.copy(color = p.fg.copy(alpha = 0.72f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.SemiBold),
                    letterSpacing = 2.sp, fontSize = k(10f)))
                Text("Your year in music", style = T.body.copy(color = p.fg, fontSize = k(21f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), lineHeight = k(25f)))
                Text("12,480 minutes", style = T.body.copy(color = p.fg, fontSize = k(27f), fontWeight = wt(FontWeight.Black, FontWeight.Light),
                    lineHeight = k(31f), shadow = p.shadow))
                listOf(Triple("A song you love", "Its artist", 1f), Triple("Another one", "Someone else", 0.7f), Triple("And a third", "A band", 0.43f))
                    .forEachIndexed { i, (song, who, part) ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${i + 1}", style = T.body.copy(color = p.accent, fontWeight = wt(FontWeight.Black, FontWeight.Medium), fontSize = k(14f), shadow = p.shadow))
                            Box(Modifier.size(30.dp).clip(if (p.round) CircleShape else RoundedCornerShape(6.dp))
                                .background(Brush.linearGradient(listOf(thumb, p.tint.copy(alpha = 0.6f), p.bg))))
                            Column(Modifier.weight(1f)) {
                                Text(song, style = T.body.copy(color = p.fg, fontWeight = wt(FontWeight.Bold, FontWeight.Normal), fontSize = k(12f)), maxLines = 1)
                                Text(who, style = T.body.copy(color = p.muted, fontSize = k(10f)), maxLines = 1)
                                Box(Modifier.padding(top = 3.dp).fillMaxWidth(part).height((p.bar * 0.8f).dp).clip(RoundedCornerShape(3.dp)).background(p.accent))
                            }
                        }
                    }
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("214" to "artists", "38" to "day streak").forEach { (n, what) ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(p.fg.copy(alpha = 0.07f)).padding(8.dp)) {
                            Text(n, style = T.body.copy(color = p.fg, fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), fontSize = k(16f), shadow = p.shadow))
                            Text(what, style = T.body.copy(color = p.muted, fontSize = k(10f)))
                        }
                    }
                }
            }
        }
    }
}

/** Two more sample slides in a Wrapped style, for the previews in Personalization: your top artist (a big round
 *  cover, the plays, the hours you listen at), or your year in numbers (minutes, songs, a mood, the months as bars). */
@Composable
fun WrapPresetSlide2(style: String, look: String, modifier: Modifier, artist: Boolean, fx: Set<String>? = null, live: Boolean = false) {
    val seen = wrapLook(look, live); val p = wrapPal(style, seen.c, look, fx)
    val follow = if (style == "look") seen.follow else p.accent   // (the effects set to the look's colour)
    val thumb = if (style == "look" && seen.cover && !Simplistic.on) seen.follow else p.accent   // (the sample covers: in the playing one's colour, not white)
    fun k(v: Float) = (v * p.scale).sp
    val wt = { heavy: FontWeight, light: FontWeight -> if (p.heavy) heavy else light }
    BoxWithConstraints(modifier.clip(RoundedCornerShape(18.dp)).background(p.bg)) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val g = if (p.gradients) 1f else 0f
        Box(Modifier.fillMaxSize()
            .background(Brush.linearGradient(0f to p.glow.copy(alpha = p.tintAlpha * g), 0.62f to p.bg.copy(alpha = 0f), start = Offset(w * 0.6f, 0f), end = Offset(w * 0.2f, h)))
            .background(Brush.radialGradient(listOf(p.tint.copy(alpha = 0.28f * g), Color.Transparent), center = Offset(w * 0.1f, h * 0.12f), radius = maxOf(w, h) * 0.4f))) {
            if (p.simple) SimplisticBackdrop(picture = true, vivid = p.vivid)
            if (p.stars) Stars()
            if (p.fx.isNotEmpty()) LookEffects(p.fx, accent = p.accent, fg = p.fg, bg = p.bg, look = follow)
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                horizontalAlignment = if (artist) Alignment.CenterHorizontally else Alignment.Start) {
                Text(if (artist) "YOUR TOP ARTIST" else "YOUR YEAR", style = T.body.copy(color = p.fg.copy(alpha = 0.72f), fontWeight = wt(FontWeight.ExtraBold, FontWeight.SemiBold),
                    letterSpacing = 2.sp, fontSize = k(10f)))
                if (artist) {
                    Box(Modifier.size(96.dp).clip(if (p.round) CircleShape else RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(thumb, p.tint.copy(alpha = 0.6f), p.bg))))
                    Text("An artist", style = T.body.copy(color = p.fg, fontSize = k(24f), fontWeight = wt(FontWeight.Black, FontWeight.Light), shadow = p.shadow))
                    Text("1,204 plays · 61 hours", style = T.body.copy(color = p.muted, fontSize = k(11f)))
                    // the hours of the day you listen at, as bars
                    Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(46.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        listOf(0.2f, 0.12f, 0.08f, 0.3f, 0.55f, 0.4f, 0.62f, 0.8f, 1f, 0.72f, 0.5f, 0.34f).forEach { v ->
                            Box(Modifier.weight(1f).fillMaxHeight(v).clip(RoundedCornerShape((p.bar * 0.4f).dp)).background(p.accent.copy(alpha = 0.45f + 0.55f * v))) }
                    }
                    Text("You listen most in the evening", style = T.body.copy(color = p.fg.copy(alpha = 0.85f), fontSize = k(10.5f)))
                } else {
                    Text("12,480", style = T.body.copy(color = p.fg, fontSize = k(40f), fontWeight = wt(FontWeight.Black, FontWeight.Light), lineHeight = k(44f), shadow = p.shadow))
                    Text("minutes of music", style = T.body.copy(color = p.fg.copy(alpha = 0.85f), fontSize = k(13f)))
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("2,317" to "songs", "214" to "artists", "Chill" to "top mood").forEach { (n, what) ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(p.fg.copy(alpha = 0.07f)).padding(8.dp)) {
                                Text(n, style = T.body.copy(color = p.accent, fontWeight = wt(FontWeight.ExtraBold, FontWeight.Medium), fontSize = k(14f), shadow = p.shadow), maxLines = 1)
                                Text(what, style = T.body.copy(color = p.muted, fontSize = k(9.5f)), maxLines = 1)
                            }
                        }
                    }
                    Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(54.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0.5f, 0.42f, 0.6f, 0.7f, 0.55f, 0.9f, 1f, 0.8f, 0.66f, 0.74f, 0.58f, 0.85f).forEachIndexed { i, v ->
                            Box(Modifier.weight(1f).fillMaxHeight(v).clip(RoundedCornerShape((p.bar * 0.4f).dp)).background(if (i == 6) p.accent else p.tint.copy(alpha = 0.55f))) }
                    }
                    Text("July was your biggest month", style = T.body.copy(color = p.muted, fontSize = k(10f)))
                }
            }
        }
    }
}
