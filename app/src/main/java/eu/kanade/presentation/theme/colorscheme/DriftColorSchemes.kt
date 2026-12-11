package eu.kanade.presentation.theme.colorscheme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance


private fun contrast(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}

/** The text colour for a fill: white or the ink, whichever reads better on [fill] (the teal accent fails with white). */
private fun onAccent(fill: Color, ink: Color): Color =
    if (contrast(Color.White, fill) >= contrast(ink, fill)) Color.White else ink

/** The accent deepened until it holds [minRatio] against [ground], so accent text and rings stay visible on the paper. */
private fun accentOn(ground: Color, accent: Color, minRatio: Float = 3f): Color {
    var c = accent
    var step = 0
    while (contrast(c, ground) < minRatio && step < 12) {
        c = lerp(c, Color.Black, 0.08f)
        step++
    }
    return c
}

/**
 * Raito Drift palettes: a cool, slightly violet paper in the light and a deep ink in the dark, with one
 * accent. The accent means progress, the primary action and the active screen, never decoration.
 */
internal class DriftColorScheme(
    accent: Color,
) : BaseColorScheme() {

    override val darkScheme: ColorScheme = run {
        val bg = Color(0xFF08070B)
        val surf = Color(0xFF131217)
        val s2 = Color(0xFF1C1B22)
        val text = Color(0xFFF3F2F6)
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent(accent, bg),
            primaryContainer = lerp(s2, accent, 0.30f),
            onPrimaryContainer = text,
            inversePrimary = accent,
            secondary = Color(0xFFB9B7C4),
            onSecondary = bg,
            secondaryContainer = Color(0xFF26252E),
            onSecondaryContainer = text,
            tertiary = Color(0xFF9A98A6),
            onTertiary = bg,
            tertiaryContainer = s2,
            onTertiaryContainer = text,
            background = surf,
            onBackground = text,
            surface = surf,
            onSurface = text,
            surfaceVariant = Color(0xFF211F28),
            onSurfaceVariant = Color(0xFF9A98A6),
            surfaceTint = accent,
            inverseSurface = text,
            inverseOnSurface = bg,
            error = Color(0xFFFF8A75),
            onError = Color(0xFF3A0A02),
            errorContainer = Color(0xFF5C1A0E),
            onErrorContainer = Color(0xFFFFDAD3),
            outline = Color(0xFF6D6B77),
            outlineVariant = Color(0x33FFFFFF),
            scrim = Color.Black,
            surfaceBright = Color(0xFF2A2931),
            surfaceDim = bg,
            surfaceContainerLowest = bg,
            surfaceContainerLow = Color(0xFF17161C),
            surfaceContainer = Color(0xFF1B1A21),
            surfaceContainerHigh = s2,
            surfaceContainerHighest = Color(0xFF25242C),
        )
    }

    override val lightScheme: ColorScheme = run {
        val surf = Color(0xFFF6F5F3)
        val s2 = Color(0xFFE6E4EA)
        val text = Color(0xFF16151A)
        val primary = accentOn(surf, accent)
        lightColorScheme(
            primary = primary,
            onPrimary = onAccent(primary, text),
            primaryContainer = lerp(s2, primary, 0.20f),
            onPrimaryContainer = text,
            inversePrimary = accent,
            secondary = Color(0xFF55535E),
            onSecondary = Color.White,
            secondaryContainer = s2,
            onSecondaryContainer = text,
            tertiary = Color(0xFF6D6B77),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFEDEBF1),
            onTertiaryContainer = text,
            background = surf,
            onBackground = text,
            surface = surf,
            onSurface = text,
            surfaceVariant = Color(0xFFECEAEF),
            onSurfaceVariant = Color(0xFF6D6B77),
            surfaceTint = primary,
            inverseSurface = text,
            inverseOnSurface = surf,
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
            outline = Color(0xFF8E8C98),
            outlineVariant = Color(0x1A16151A),
            scrim = Color.Black,
            surfaceBright = Color.White,
            surfaceDim = Color(0xFFDEDCE2),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF1F0EE),
            surfaceContainer = Color(0xFFECEAEF),
            surfaceContainerHigh = s2,
            surfaceContainerHighest = Color(0xFFDDDBE2),
        )
    }
}

internal val DriftCoralColorScheme = DriftColorScheme(Color(0xFFFF5B3A))
internal val DriftBlueColorScheme = DriftColorScheme(Color(0xFF4F7BFF))
internal val DriftTealColorScheme = DriftColorScheme(Color(0xFF19C3A5))
