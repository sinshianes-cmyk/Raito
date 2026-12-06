package raito.presentation.theme

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.R

/**
 * True inside Drift's dark Browse pages (Extensions today). Shared Browse rows read it to draw as glass cards with
 * white text instead of Material tonal tiles, so the same row code serves both the Drift and the regular themes.
 */
val LocalDriftSurface = compositionLocalOf { false }

/** Material colours for text and spinners that sit directly on a Drift page; unchanged anywhere else. */
@Composable
fun DriftContentScheme(content: @Composable () -> Unit) {
    if (!LocalDriftSurface.current) {
        content()
        return
    }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = androidx.compose.ui.graphics.Color.White,
            onSurface = androidx.compose.ui.graphics.Color.White,
            onSurfaceVariant = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.62f),
        ),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}

/** True while the Raito Drift design style is active; the home shell and the three screens branch on it. */
val LocalDrift = compositionLocalOf { false }

/**
 * The three dials from Drift's settings: corner roundness (1 = the design's own radii), film grain and
 * the glow behind each title, the last two as 0..1.
 */
class DriftTuning(val radius: Float = 1f, val grain: Float = 0.22f, val glow: Float = 0.75f)

val LocalDriftTuning = compositionLocalOf { DriftTuning() }

/** A corner radius scaled by the roundness dial, so every Drift surface follows it together. */
@Composable
@ReadOnlyComposable
fun driftShape(base: Int): RoundedCornerShape = RoundedCornerShape((base * LocalDriftTuning.current.radius).dp)

// Bricolage Grotesque (variable): the demo's one typeface. Width 75 gives the condensed display cut,
// 100 the text cut. One family per weight and width, since a variable font takes both from the axes.
private fun bricolage(weight: Int, width: Float = 100f, opsz: Float = 14f) = FontFamily(
    Font(
        resId = R.font.bricolage_variable,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight),
            FontVariation.Setting("wdth", width),
            FontVariation.Setting("opsz", opsz),
        ),
    ),
)

private fun display(weight: Int, size: Int, line: Int, spacing: Float) = TextStyle(
    fontFamily = bricolage(weight, width = 75f, opsz = 48f),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.em,
)

private fun text(weight: Int, size: Int, line: Int, spacing: Float = 0f) = TextStyle(
    fontFamily = bricolage(weight),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.em,
)

/**
 * Same size scale as [RaitoTypography] (Material 3), so Drift and the regular theme read at one default size;
 * Drift keeps only its own typeface, weights and tracking.
 */
val DriftTypography = Typography(
    displayLarge = display(800, 48, 56, -0.02f),
    displayMedium = display(800, 36, 44, -0.02f),
    displaySmall = display(800, 30, 38, -0.015f),
    headlineLarge = display(800, 32, 40, -0.015f),
    headlineMedium = display(800, 28, 36, -0.01f),
    headlineSmall = display(800, 24, 32, -0.01f),
    titleLarge = text(800, 22, 28, -0.01f),
    titleMedium = text(700, 18, 24, 0.005f),
    titleSmall = text(700, 14, 20, 0.007f),
    bodyLarge = text(500, 16, 24, 0.03f),
    bodyMedium = text(500, 14, 20, 0.018f),
    bodySmall = text(500, 12, 16, 0.033f),
    labelLarge = text(700, 16, 20, 0.006f),
    labelMedium = text(700, 14, 16, 0.036f),
    labelSmall = text(700, 11, 16, 0.045f),
)

val DriftShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

/**
 * The ground behind Drift's settings pages: the scheme's own background with two soft pools of the accent, so it
 * reads in both the light and the dark Drift palettes. Placed low enough to clear the opaque top bar.
 */
@Composable
fun Modifier.driftSettingsBackdrop(): Modifier {
    val accent = MaterialTheme.colorScheme.primary
    return this
        .background(MaterialTheme.colorScheme.background)
        .background(
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(1000f, 800f),
                radius = 1000f,
            ),
        )
        .background(
            Brush.radialGradient(
                listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(0f, 2100f),
                radius = 1300f,
            ),
        )
}

/** Drift's glass fill and rim as scheme colours, so glass reads on both the dark and the light Drift palettes. */
@Composable
fun driftGlassContainer(): Color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)

@Composable
fun driftGlassRim(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)

/** Settings sub-screens: Drift's backdrop behind the page under a Drift theme, nothing otherwise. */
@Composable
fun Modifier.driftSettingsPage(): Modifier = if (LocalDrift.current) driftSettingsBackdrop() else this

/** The Scaffold colour for a settings sub-screen: clear under Drift so [driftSettingsPage] shows through. */
@Composable
fun driftSettingsContainer(default: Color = MaterialTheme.colorScheme.background): Color =
    if (LocalDrift.current) Color.Transparent else default
