package it.fast4x.riplay.ui.components.atelier

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.ThumbnailRoundness
import it.fast4x.riplay.ui.styling.ColorPalette
import it.fast4x.riplay.ui.styling.LocalAppearance

/** Token semantici della direzione visiva "Atelier", usati dalla UI dell'app. */
@Immutable
data class AtelierColors(
    val canvas: Color = Color(0xFF0B0D10),
    val surface: Color = Color(0xFF12151A),
    val surfaceRaised: Color = Color(0xFF1A1E25),
    val surfaceMax: Color = Color(0xFF242933),
    val hairline: Color = Color(0x17FFFFFF),
    val text: Color = Color(0xFFF3F4F6),
    val textSecondary: Color = Color(0xFFA1A8B3),
    // #808893: ≥ 4,5:1 su canvas e surface (WCAG AA per testo normale).
    val textTertiary: Color = Color(0xFF808893),
    val accent: Color = Color(0xFFF2A65A),
    val onAccent: Color = Color(0xFF211207),
    val accentSoft: Color = Color(0x26F2A65A),
)

val AtelierDarkColors = AtelierColors()

/**
 * Adatta i colori Atelier alla palette scelta dall'utente.
 * Così il rifacimento rispetta tema chiaro/scuro, palette dinamica e accento personale.
 */
fun atelierColorsFromApp(palette: ColorPalette): AtelierColors = AtelierColors(
    canvas = palette.background0,
    surface = palette.background1,
    surfaceRaised = palette.background2,
    surfaceMax = palette.background3,
    hairline = palette.text.copy(alpha = 0.08f),
    text = palette.text,
    textSecondary = palette.textSecondary,
    textTertiary = palette.textSecondary,
    accent = palette.accent,
    onAccent = palette.onAccent,
    accentSoft = palette.accent.copy(alpha = 0.16f),
)


val LocalAtelier = staticCompositionLocalOf { AtelierDarkColors }

@Composable
fun AtelierTheme(
    colors: AtelierColors = AtelierDarkColors,
    shapes: AtelierShapes = LocalAtelierShapes.current,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalAtelier provides colors,
        LocalAtelierShapes provides shapes,
        content = content,
    )
}

/** Scala di spaziatura per ruolo, non per schermata. */
object AtelierSpace {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

/**
 * Raggi Atelier per ruolo, derivati dalla preferenza utente
 * (Appearance.thumbnailRoundness): una sola scala, nessun raggio fisso.
 * Con roundness Heavy (12 dp) si ottengono i valori di riferimento Atelier:
 * 12 / 16 / 20 / 24 / 28 / 26.
 */
@Immutable
data class AtelierShapes(
    val artworkSmall: Dp,
    val artwork: Dp,
    val artworkLarge: Dp,
    val card: Dp,
    val hero: Dp,
    val sheet: Dp,
    val bar: Dp,
    val pill: Dp,
)

fun atelierShapesFor(roundness: ThumbnailRoundness): AtelierShapes {
    // "None" significa squadrato per davvero: nessun offset residuo sui ruoli.
    if (roundness == ThumbnailRoundness.None) return AtelierShapes(
        artworkSmall = 0.dp, artwork = 0.dp, artworkLarge = 0.dp, card = 0.dp,
        hero = 0.dp, sheet = 0.dp, bar = 0.dp, pill = 50.dp,
    )
    val r = roundness.radius
    return AtelierShapes(
        artworkSmall = r,
        artwork = r + 4.dp,
        artworkLarge = r + 8.dp,
        card = r + 12.dp,
        hero = r + 16.dp,
        sheet = r + 16.dp,
        bar = r + 14.dp,
        pill = 50.dp,
    )
}

/** Riferimento Heavy per contesti senza LocalAppearance (preview o fallback). */
val AtelierReferenceShapes = atelierShapesFor(ThumbnailRoundness.Heavy)

val LocalAtelierShapes = staticCompositionLocalOf { AtelierReferenceShapes }

/** Scala di forma dell'app: legge la preferenza utente come thumbnailShape(). */
@Composable
fun atelierShapes(): AtelierShapes {
    val roundness = LocalAppearance.current.thumbnailRoundness
    return remember(roundness) { atelierShapesFor(roundness) }
}

object AtelierMotion {
    const val quick = 160
    const val standard = 220
    const val emphasized = 300
}

/**
 * Tipografia per ruoli. Poppins (display/titoli) + Rubik (testo), le due
 * famiglie già presenti nell'app: nessun font nuovo da scaricare.
 */
object AtelierType {
    private val displayFamily = FontFamily(
        Font(R.font.poppins_w500, FontWeight.Medium),
        Font(R.font.poppins_w600, FontWeight.SemiBold),
        Font(R.font.poppins_w700, FontWeight.Bold),
    )

    private val textFamily = FontFamily(
        Font(R.font.rubik_w300, FontWeight.Light),
        Font(R.font.rubik_w400, FontWeight.Normal),
        Font(R.font.rubik_w500, FontWeight.Medium),
        Font(R.font.rubik_w600, FontWeight.SemiBold),
        Font(R.font.rubik_w700, FontWeight.Bold),
    )

    private val displayBase = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp,
    )

    private val heroBase = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 27.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    )

    private val sectionBase = TextStyle(
        fontFamily = displayFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    )

    private val cardTitleBase = TextStyle(
        fontFamily = textFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 19.sp,
    )

    private val bodyBase = TextStyle(
        fontFamily = textFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )

    private val labelBase = TextStyle(
        fontFamily = textFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )

    private val captionBase = TextStyle(
        fontFamily = textFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    )

    private val overlineBase = TextStyle(
        fontFamily = textFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.3.sp,
    )


    val display: TextStyle @Composable get() = displayBase.withUserFont()
    val hero: TextStyle @Composable get() = heroBase.withUserFont()
    val section: TextStyle @Composable get() = sectionBase.withUserFont()
    val cardTitle: TextStyle @Composable get() = cardTitleBase.withUserFont()
    val body: TextStyle @Composable get() = bodyBase.withUserFont()
    val label: TextStyle @Composable get() = labelBase.withUserFont()
    val caption: TextStyle @Composable get() = captionBase.withUserFont()
    val overline: TextStyle @Composable get() = overlineBase.withUserFont()
}


@Composable
private fun TextStyle.withUserFont(): TextStyle =
    copy(fontFamily = LocalAppearance.current.typography.xs.fontFamily)
