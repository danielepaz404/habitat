package app.phonehome.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.phonehome.R

/*
 * Colours come from the CSS of mockups/home-slate-gemini.html and home-tabs-gemini.html
 * (variants A, B and C). Plum mix (C) is the approved default; the others are selectable
 * in Settings.
 */
object Palette {
    // The ground, text and font follow the theme in use, so every screen changes with it.
    val Slate get() = Active.theme.slate
    val SlateDeep get() = Active.theme.slateDeep
    val Text get() = Active.theme.text
    /** Dark fill behind small badges. */
    val Ink get() = Active.theme.ink
    /** Text and icons on an accent fill. */
    val OnAccent get() = Active.theme.onAccent
    val Font get() = Active.theme.font

    val Coral = Color(0xFFE98B7D)
    val Peach = Color(0xFFF4B9A2)
    val Sage = Color(0xFF7FBFAE)
    val Teal = Color(0xFF5F9C97)
    val Plum = Color(0xFF8C5470)
    /** Pace glow: behind and late. Yellow and red on dark grounds, deeper on light ones. */
    val Behind get() = Active.theme.behind
    val Late get() = Active.theme.late
    /** Neutral overlay for quiet fills and tracks: white on dark themes, black on light ones. */
    val Wash get() = Active.theme.wash
}

private val SlateBase = Color(0xFF262B36)
private val SlateDeepBase = Color(0xFF1C2029)
private val TextBase = Color(0xFFEEF1F6)

/** The theme in use, read by Palette. HomeModel sets it from the saved choice. */
object Active {
    var theme by mutableStateOf(Themes.Plum)
}

@Immutable
data class LauncherTheme(
    val id: String,
    val name: String,
    val blurb: String,
    /** Three glow blobs: colour and strength, top left, middle right, bottom. */
    val glow: List<Pair<Color, Float>>,
    val hero: List<Pair<Color, Float>>,
    val card: Color,
    val cardAlpha: Float,
    /** Accent for "done" states, the Quests highlight and the selected tab. */
    val accent: Color,
    val accentLight: Color,
    val second: Color,
    val ring: List<Color>,
    val slate: Color = SlateBase,
    val slateDeep: Color = SlateDeepBase,
    val text: Color = TextBase,
    val muted: Color = TextBase.copy(alpha = 0.62f),
    val faint: Color = TextBase.copy(alpha = 0.38f),
    val hairline: Color = Color.White.copy(alpha = 0.10f),
    val ink: Color = SlateDeepBase,
    val onAccent: Color = SlateDeepBase,
    val font: FontFamily = Jakarta,
    /** Letter spacing of the small capital labels. */
    val labelSpacing: TextUnit = 1.2.sp,
    /** Where the glow blobs sit, as fractions of the screen. */
    val spots: List<Pair<Float, Float>> = listOf(0.1f to 0.05f, 0.95f to 0.38f, 0.35f to 0.88f),
    /** Accent fills as a gradient, or flat like the brand's single azul. */
    val gradientAccent: Boolean = true,
    val clockSpacing: TextUnit = (-1.5).sp,
    /** Largest corner radius; null keeps the soft rounded look. Squares the circles too. */
    val cornerMax: Dp? = null,
    /** A light ground: dark text, and dark status bar icons. */
    val light: Boolean = false,
    val wash: Color = Color.White,
    val behind: Color = Color(0xFFF4D84A),
    val late: Color = Color(0xFFFF5A5A),
) {
    val accentBrush get() = Brush.linearGradient(if (gradientAccent) listOf(accent, accentLight) else listOf(accent, accent))
    fun heroBrush() = Brush.linearGradient(hero.map { (c, a) -> c.copy(alpha = a) })
    fun cardBrush() = Brush.linearGradient(listOf(card.copy(alpha = cardAlpha), Palette.Slate.copy(alpha = 0.56f)))
}

object Themes {
    val Plum = LauncherTheme(
        id = "plum",
        name = "Plum mix",
        blurb = "Dusty plum grounding coral and sage. The original look.",
        glow = listOf(Palette.Coral to 0.28f, Palette.Plum to 0.34f, Palette.Sage to 0.24f),
        hero = listOf(Palette.Coral to 0.20f, Palette.Plum to 0.22f, Palette.Sage to 0.16f),
        card = Palette.Plum, cardAlpha = 0.16f,
        accent = Palette.Coral, accentLight = Palette.Peach, second = Palette.Sage,
        ring = listOf(Palette.Coral, Palette.Plum, Palette.Sage),
    )
    val Coral = LauncherTheme(
        id = "coral",
        name = "Coral",
        blurb = "Warmer. Peach surfaces with gentle sage accents.",
        glow = listOf(Palette.Coral to 0.34f, Palette.Peach to 0.24f, Palette.Coral to 0.20f),
        hero = listOf(Palette.Coral to 0.24f, Palette.Peach to 0.12f, Palette.Sage to 0.12f),
        card = Palette.Coral, cardAlpha = 0.14f,
        accent = Palette.Coral, accentLight = Palette.Peach, second = Palette.Sage,
        ring = listOf(Palette.Peach, Palette.Coral),
    )
    val Teal = LauncherTheme(
        id = "teal",
        name = "Teal",
        blurb = "Calmer. Sage surfaces with quiet coral highlights.",
        glow = listOf(Palette.Sage to 0.34f, Palette.Teal to 0.26f, Palette.Sage to 0.20f),
        hero = listOf(Palette.Sage to 0.24f, Palette.Teal to 0.13f, Palette.Peach to 0.10f),
        card = Palette.Teal, cardAlpha = 0.16f,
        accent = Palette.Sage, accentLight = Color(0xFFBFE3D8), second = Palette.Coral,
        ring = listOf(Palette.Sage, Palette.Teal),
    )
    /**
     * Hoefel Security consultancy brand (Tokens/hoefel-consultancy.css and the guidelines),
     * without the wordmark (decided 16 Nov 2026). Ink ground with one azul glow low on the
     * left like the brand's phone wallpaper, ice text, Azul Eletrico as the only accent,
     * Montserrat, wide tracked capital labels. AzulLight is a lighter tint of the azul for
     * small text, where the brand azul is too dark to read on ink.
     */
    private val Azul = Color(0xFF394CF6)
    private val AzulLight = Color(0xFF8592FF)
    private val Ice = Color(0xFFC9D1E8)
    val Hoefel = LauncherTheme(
        id = "hoefel",
        name = "Hoefel",
        blurb = "Ink and ice, one electric blue. The consultancy brand, no logo.",
        glow = listOf(Azul to 0f, Azul to 0f, Azul to 0.30f),
        hero = listOf(Azul to 0.10f, Color(0xFF10151F) to 0.55f, Color(0xFF10151F) to 0.55f),
        card = Color(0xFF10151F), cardAlpha = 0.85f,
        accent = Azul, accentLight = AzulLight, second = Ice,
        ring = listOf(Azul, AzulLight),
        slate = Color(0xFF0B0F1A),
        slateDeep = Color(0xFF070A12),
        text = Color(0xFFDDE3F2),
        muted = Color(0xFF8B96B4),
        faint = Color(0xFF5E6884),
        hairline = Color(0x338B96B4),
        ink = Color(0xFF070A12),
        onAccent = Color.White,
        font = Montserrat,
        labelSpacing = 0.24.em,
        spots = listOf(0.1f to 0.05f, 0.95f to 0.38f, 0.05f to 1.0f),
        gradientAccent = false,
        clockSpacing = (-0.5).sp,
        // Square cut like the brand's plates (decided 16 Nov 2026).
        cornerMax = 4.dp,
    )

    // ---------- more themes (29 Nov 2026), for other people and other tastes ----------

    /** A dark theme from its ground, text and three accents. */
    private fun dark(
        id: String, name: String, blurb: String, bg: Long, deep: Long, text: Long,
        accent: Long, accentLight: Long, second: Long, card: Long, onAccent: Long,
        glow: Float = 0.26f, font: FontFamily = Jakarta, cornerMax: Dp? = null,
        gradient: Boolean = true, labelSpacing: TextUnit = 1.2.sp, cardAlpha: Float = 0.22f,
    ): LauncherTheme {
        val a = Color(accent); val al = Color(accentLight); val sc = Color(second); val c = Color(card); val t = Color(text)
        return LauncherTheme(
            id = id, name = name, blurb = blurb,
            glow = listOf(a to glow, c to glow * 1.2f, sc to glow * 0.8f),
            hero = listOf(a to 0.18f, c to 0.26f, sc to 0.14f),
            card = c, cardAlpha = cardAlpha,
            accent = a, accentLight = al, second = sc, ring = listOf(a, al),
            slate = Color(bg), slateDeep = Color(deep), text = t,
            muted = t.copy(alpha = 0.66f), faint = t.copy(alpha = 0.42f),
            ink = Color(deep), onAccent = Color(onAccent), font = font,
            cornerMax = cornerMax, gradientAccent = gradient, labelSpacing = labelSpacing,
        )
    }

    /** A light theme: dark text on a pale ground, accentLight is a deeper shade for small text. */
    private fun light(
        id: String, name: String, blurb: String, bg: Long, deep: Long, text: Long,
        accent: Long, accentLight: Long, second: Long, onAccent: Long = 0xFFFFFFFF,
        font: FontFamily = Jakarta, cornerMax: Dp? = null, gradient: Boolean = true,
    ): LauncherTheme {
        val a = Color(accent); val al = Color(accentLight); val sc = Color(second); val t = Color(text)
        return LauncherTheme(
            id = id, name = name, blurb = blurb,
            glow = listOf(a to 0.20f, sc to 0.18f, a to 0.14f),
            hero = listOf(a to 0.16f, Color.White to 0.55f, sc to 0.14f),
            card = Color.White, cardAlpha = 0.80f,
            accent = a, accentLight = al, second = sc, ring = listOf(a, al),
            slate = Color(bg), slateDeep = Color(deep), text = t,
            muted = t.copy(alpha = 0.76f), faint = t.copy(alpha = 0.50f),
            hairline = t.copy(alpha = 0.14f), ink = Color.White,
            onAccent = Color(onAccent), font = font, cornerMax = cornerMax, gradientAccent = gradient,
            light = true, wash = Color.Black, behind = Color(0xFFC98A00), late = Color(0xFFD62F2F),
        )
    }

    val Matrix = dark(
        "matrix", "Matrix", "Green rain on black, monospaced. For the terminal crowd.",
        0xFF030805, 0xFF000000, 0xFFB6FFC8, 0xFF22E06B, 0xFF7CFFA6, 0xFF0FA34A, 0xFF0B3D1E, 0xFF001A08,
        glow = 0.16f, font = FontFamily.Monospace, cornerMax = 2.dp, gradient = false, labelSpacing = 0.3.em,
    )
    val Velvet = dark(
        "velvet", "Velvet", "Wine velvet and old gold, in a serif. Evening elegance.",
        0xFF24101A, 0xFF160810, 0xFFF6E9EE, 0xFFD4AF6A, 0xFFF0D79C, 0xFFE07A9E, 0xFF7A1F3D, 0xFF2A1206,
        font = FontFamily.Serif,
    )
    val Synthwave = dark(
        "synthwave", "Synthwave", "Hot pink and cyan over a purple dusk. Retro arcade nights.",
        0xFF1B1033, 0xFF0E0820, 0xFFF5EDFF, 0xFFFF4FA3, 0xFFFF9BD0, 0xFF3DE3FF, 0xFF6B2FB3, 0xFF1B0614,
        glow = 0.32f,
    )
    val Nightshade = dark(
        "nightshade", "Nightshade", "Soft violet and pink on charcoal. A coder's night classic.",
        0xFF282A36, 0xFF1E1F29, 0xFFF8F8F2, 0xFFBD93F9, 0xFFD6BCFF, 0xFFFF79C6, 0xFF44475A, 0xFF1E1F29,
    )
    val Fjord = dark(
        "fjord", "Fjord", "Arctic frost blues and moss on slate. Cool and quiet.",
        0xFF2E3440, 0xFF242933, 0xFFECEFF4, 0xFF88C0D0, 0xFFB5DCE6, 0xFFA3BE8C, 0xFF4C566A, 0xFF1F2530,
    )
    val Ember = dark(
        "ember", "Ember", "Campfire orange and mustard on warm brown. Cosy retro.",
        0xFF282828, 0xFF1D2021, 0xFFEBDBB2, 0xFFFE8019, 0xFFFABD2F, 0xFFB8BB26, 0xFF504945, 0xFF1D2021,
    )
    val NeonCity = dark(
        "neoncity", "Neon City", "Electric blue and lilac on a midnight street.",
        0xFF1A1B26, 0xFF13141C, 0xFFC0CAF5, 0xFF7AA2F7, 0xFFA9C1FF, 0xFFBB9AF7, 0xFF2F3549, 0xFF11121A,
    )
    val MoonPine = dark(
        "moonpine", "Moon Pine", "Rose, iris and pine under a dark sky. Gentle and dreamy.",
        0xFF191724, 0xFF12101B, 0xFFE0DEF4, 0xFFEBBCBA, 0xFFF6DAD8, 0xFFC4A7E7, 0xFF31748F, 0xFF191724,
    )
    val DeepSea = dark(
        "deepsea", "Deep Sea", "Aqua glow and coral in the deep navy. Calm focus.",
        0xFF0B1B2E, 0xFF06101D, 0xFFE4F1FA, 0xFF2EC4B6, 0xFF8DEBE2, 0xFFFF8A65, 0xFF124E78, 0xFF04201D,
    )
    val Forest = dark(
        "forest", "Forest", "Moss and amber in a dark wood. For outdoor people.",
        0xFF132019, 0xFF0B140F, 0xFFE6EFE2, 0xFF8FBF6A, 0xFFC2E3A4, 0xFFE0A84F, 0xFF2E4A33, 0xFF0E1A0F,
    )
    val Oled = dark(
        "oled", "Pure Black", "True black and silver. Saves battery on OLED screens, no distractions.",
        0xFF000000, 0xFF000000, 0xFFF2F2F2, 0xFFE6E6E6, 0xFFFFFFFF, 0xFF9A9A9A, 0xFF1A1A1A, 0xFF000000,
        glow = 0f, gradient = false, cardAlpha = 0.9f,
    )
    val Aurora = dark(
        "aurora", "Aurora", "Northern lights green and violet over the polar night.",
        0xFF0D1826, 0xFF070E18, 0xFFE8F4F8, 0xFF5CF2B5, 0xFFA8FFD9, 0xFF9D7BFF, 0xFF1F3A4D, 0xFF042016,
        glow = 0.30f,
    )
    val Espresso = dark(
        "espresso", "Espresso", "Caramel and cream on dark roast. Slow mornings.",
        0xFF1F1611, 0xFF140E0A, 0xFFF3E7DA, 0xFFD9A066, 0xFFEFC79A, 0xFFA7C4A0, 0xFF4A3326, 0xFF24150A,
        font = Montserrat,
    )
    val Volcano = dark(
        "volcano", "Volcano", "Lava red and flame yellow on basalt. High energy.",
        0xFF1A0D0B, 0xFF0F0605, 0xFFFBE9E4, 0xFFFF5A36, 0xFFFF9A7A, 0xFFFFC247, 0xFF5A1A12, 0xFF2A0700,
    )
    val Cosmos = dark(
        "cosmos", "Cosmos", "Magenta nebula and starlight gold in deep indigo.",
        0xFF140F2E, 0xFF0A0719, 0xFFEEE9FF, 0xFFE05FFF, 0xFFEFA6FF, 0xFFFFD36B, 0xFF3A2A7A, 0xFF22062B,
        glow = 0.30f,
    )

    val Beach = light(
        "beach", "Beach", "Warm sand, sea teal and a coral sunset. Light and sunny.",
        0xFFF6EBD9, 0xFFEAD8BC, 0xFF17303A, 0xFF0E8C9A, 0xFF0A6670, 0xFFF07A5A,
    )
    val PinkWorld = light(
        "pinkworld", "Pink World", "Everything pink, with a hot pink pop. Bold and playful.",
        0xFFFFE4F0, 0xFFFFC9E0, 0xFF4A1638, 0xFFE0338A, 0xFFA8185F, 0xFF8E5CF0,
    )
    val Paper = light(
        "paper", "Old Paper", "Cream paper, ink blue and rust, in a serif. Like a notebook.",
        0xFFF7F0DE, 0xFFEDE3C8, 0xFF2E2A24, 0xFF2B5DA8, 0xFF1F4782, 0xFFB5532E,
        font = FontFamily.Serif, cornerMax = 6.dp, gradient = false,
    )
    val CottonCandy = light(
        "cottoncandy", "Cotton Candy", "Lavender with violet and bubblegum. Soft pastels.",
        0xFFF3EEFF, 0xFFE3D9FF, 0xFF2D2350, 0xFF8A5CF5, 0xFF6236D1, 0xFFFF7EB6,
    )
    val Citrus = light(
        "citrus", "Citrus", "Lemon light with orange and lime. Bright and awake.",
        0xFFFFF8DC, 0xFFFFEDB0, 0xFF3A2E05, 0xFFE07B00, 0xFF9A5200, 0xFF4FA83D, onAccent = 0xFF2A1A00, gradient = false,
    )
    val Arctic = light(
        "arctic", "Arctic", "Ice white and clear blue. Clean, for daytime and sunlight.",
        0xFFEEF4FA, 0xFFDCE7F3, 0xFF13243A, 0xFF2F6FEB, 0xFF1F4FB5, 0xFF12A5A5, font = Montserrat,
    )
    val Matcha = light(
        "matcha", "Matcha", "Green tea, oat and clay. Calm and natural.",
        0xFFEEF2E1, 0xFFDDE5C6, 0xFF22301A, 0xFF5E8C3A, 0xFF3F6624, 0xFFC98A5B,
    )

    val all = listOf(
        Plum, Coral, Teal, Hoefel,
        Matrix, Velvet, Synthwave, Nightshade, Fjord, Ember, NeonCity, MoonPine, DeepSea, Forest,
        Oled, Aurora, Espresso, Volcano, Cosmos,
        Beach, PinkWorld, Paper, CottonCandy, Citrus, Arctic, Matcha,
    )
    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: Plum
}

val LocalLauncherTheme = staticCompositionLocalOf { Themes.Plum }

@OptIn(ExperimentalTextApi::class)
private fun jakarta(w: Int) = Font(
    R.font.plus_jakarta_sans,
    weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

val Jakarta = FontFamily(jakarta(300), jakarta(400), jakarta(500), jakarta(600), jakarta(700))

/** Montserrat, the Hoefel brand face (OFL, licences/Montserrat-OFL.txt). */
val Montserrat = FontFamily(
    Font(R.font.montserrat_light, FontWeight.Light),
    Font(R.font.montserrat_regular, FontWeight.Normal),
    Font(R.font.montserrat_medium, FontWeight.Medium),
    Font(R.font.montserrat_semibold, FontWeight.SemiBold),
)

/** A rounded shape, cut down to the theme's largest corner. */
fun rounded(r: Dp): Shape = Active.theme.cornerMax?.let { RoundedCornerShape(minOf(r, it)) } ?: RoundedCornerShape(r)

/** A circle, or a small rounded square in a square cut theme. */
fun circle(): Shape = Active.theme.cornerMax?.let { RoundedCornerShape(it) } ?: CircleShape

/** Bottom sheets: rounded top corners, cut down like the rest. */
fun sheetShape(): Shape = (Active.theme.cornerMax ?: 28.dp).let { RoundedCornerShape(topStart = it, topEnd = it) }
