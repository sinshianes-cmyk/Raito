package eu.kanade.presentation.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState as collectFlowAsState // RK
import raito.theme.RemoteThemeStore // RK
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.materialkolor.DynamicMaterialExpressiveTheme
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.colorscheme.AmberColorScheme
import eu.kanade.presentation.theme.colorscheme.AsukaColorScheme
import eu.kanade.presentation.theme.colorscheme.BaseColorScheme
import eu.kanade.presentation.theme.colorscheme.DriftBlueColorScheme
import eu.kanade.presentation.theme.colorscheme.DriftCoralColorScheme
import eu.kanade.presentation.theme.colorscheme.DriftTealColorScheme
import eu.kanade.presentation.theme.colorscheme.ErzaColorScheme
import eu.kanade.presentation.theme.colorscheme.ItsukaColorScheme
import eu.kanade.presentation.theme.colorscheme.KanadeColorScheme
import eu.kanade.presentation.theme.colorscheme.LimeColorScheme
import eu.kanade.presentation.theme.colorscheme.MamimiColorScheme
import eu.kanade.presentation.theme.colorscheme.MikuColorScheme
import eu.kanade.presentation.theme.colorscheme.MionColorScheme
import eu.kanade.presentation.theme.colorscheme.MonetColorScheme
import eu.kanade.presentation.theme.colorscheme.RikkaColorScheme
import eu.kanade.presentation.theme.colorscheme.SakuraColorScheme
import eu.kanade.presentation.theme.colorscheme.ShanaColorScheme
import eu.kanade.presentation.theme.colorscheme.SkyColorScheme
import eu.kanade.presentation.theme.colorscheme.TotoroColorScheme
import mihon.app.di.appGraph
import raito.presentation.theme.DriftShapes // RK
import raito.presentation.theme.DriftTypography // RK
import raito.presentation.theme.LocalDrift // RK
import raito.presentation.theme.RaitoTypography // RK
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun TachiyomiTheme(
    appTheme: AppTheme? = null,
    amoled: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val uiPreferences = remember { context.appGraph.uiPreferences }
    AppDisplayScale {
        BaseTachiyomiTheme(
            appTheme = appTheme ?: uiPreferences.appTheme.get(),
            isAmoled = amoled ?: uiPreferences.themeDarkAmoled.get(),
            content = {
                WindowBackgroundSync()
                content()
            },
        )
    }
}

// RK --> the XML themes only cover the legacy palettes, so paint the window with the live scheme's
// background: no wrong-coloured flash behind transitions, keyboards or overscroll, in any theme.
@Composable
private fun WindowBackgroundSync() {
    val background = MaterialTheme.colorScheme.background
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        var ctx: Context? = view.context
        while (ctx is ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        (ctx as? Activity)?.window?.setBackgroundDrawable(ColorDrawable(background.toArgb()))
    }
}
// RK <--

// RK --> cover-based theming: when a seed color is given, build a dynamic scheme from it,
// otherwise fall back to the normal app theme.
@Composable
fun TachiyomiTheme(
    seedColor: Color?,
    amoled: Boolean? = null,
    typography: Typography = RaitoTypography, // RK
    content: @Composable () -> Unit,
) {
    val remote by RemoteThemeStore.active.collectFlowAsState() // RK: a theme can switch cover colours off
    if (seedColor == null || remote?.coverColors == false) {
        TachiyomiTheme(appTheme = null, amoled = amoled, content = content)
    } else {
        val context = LocalContext.current
        val uiPreferences = remember { context.appGraph.uiPreferences }
        val drift = uiPreferences.appTheme.get().drift // RK: so does Drift
        AppDisplayScale {
            CompositionLocalProvider(LocalDrift provides drift) {
                DynamicMaterialExpressiveTheme(
                    seedColor = seedColor,
                    isAmoled = amoled ?: uiPreferences.themeDarkAmoled.get(),
                    style = uiPreferences.themeCoverBasedStyle.get(),
                    typography = if (drift) DriftTypography else typography,
                    shapes = if (drift) DriftShapes else MaterialTheme.shapes,
                    animate = true,
                    content = content,
                )
            }
        }
    }
}
// RK <--

private const val BASE_UI_SCALE = 0.93f

/**
 * Applies the "UI scale" setting. The factor is applied to the device's own density rather than
 * the current LocalDensity, so nesting themes (cover-based theming inside a screen) never scales twice.
 * Text follows because sp resolves through the same density.
 */
@Composable
fun AppDisplayScale(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scalePref = remember { context.appGraph.uiPreferences.uiScale }
    val badgePref = remember { context.appGraph.uiPreferences.browseLibraryBadge }
    val libraryBadge by badgePref.collectAsState()
    val percent by scalePref.collectAsState()
    val base = context.resources.displayMetrics.density
    val fontScale = context.resources.configuration.fontScale * (RemoteThemeStore.active.collectFlowAsState().value?.textScale ?: 1f) // RK
    CompositionLocalProvider(
        LocalDensity provides Density(density = base * percent / 100f * BASE_UI_SCALE, fontScale = fontScale),
        eu.kanade.presentation.browse.components.LocalShowLibraryBadge provides libraryBadge,
        content = content,
    )
}

@Composable
fun TachiyomiPreviewTheme(
    appTheme: AppTheme = AppTheme.DEFAULT,
    isAmoled: Boolean = false,
    content: @Composable () -> Unit,
) = BaseTachiyomiTheme(appTheme, isAmoled, content)

@Composable
private fun BaseTachiyomiTheme(
    appTheme: AppTheme,
    isAmoled: Boolean,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val remote by RemoteThemeStore.active.collectFlowAsState() // RK: online theme, null = the app's own
    CompositionLocalProvider(LocalDrift provides appTheme.drift) { // RK
        MaterialExpressiveTheme(
            colorScheme = remember(appTheme, isDark, isAmoled, remote) {
                val base = getThemeColorScheme(
                    context = context,
                    appTheme = appTheme,
                    isDark = isDark,
                    isAmoled = isAmoled,
                )
                remote?.let { r ->
                    // The event restyles the user's own M3 or Drift theme while it runs; pure-black (AMOLED) stays black
                    val roles = if (isDark) r.dark else r.light
                    base.withRemote(if (isDark && isAmoled) roles - "background" - "surface" else roles)
                } ?: base // RK
            },
            shapes = remote?.takeIf { it.shapes.isNotEmpty() && !appTheme.drift }?.let { r -> // RK
                DropSauceShapes.let { d ->
                    Shapes(
                        extraSmall = RoundedCornerShape((r.shapes["extraSmall"] ?: 4).dp),
                        small = RoundedCornerShape((r.shapes["small"] ?: 8).dp),
                        medium = RoundedCornerShape((r.shapes["medium"] ?: 16).dp),
                        large = RoundedCornerShape((r.shapes["large"] ?: 24).dp),
                        extraLarge = RoundedCornerShape((r.shapes["extraLarge"] ?: 28).dp),
                    )
                }
            } ?: if (appTheme.drift) DriftShapes else DropSauceShapes, // RK
            typography = if (appTheme.drift) DriftTypography else RaitoTypography, // RK
            content = content,
        )
    }
}

// RK --> overlay only the roles the theme set; everything else keeps the app's value
private fun ColorScheme.withRemote(o: Map<String, Color>): ColorScheme = copy(
    primary = o["primary"] ?: primary, onPrimary = o["onPrimary"] ?: onPrimary,
    primaryContainer = o["primaryContainer"] ?: primaryContainer, onPrimaryContainer = o["onPrimaryContainer"] ?: onPrimaryContainer,
    secondary = o["secondary"] ?: secondary, onSecondary = o["onSecondary"] ?: onSecondary,
    secondaryContainer = o["secondaryContainer"] ?: secondaryContainer, onSecondaryContainer = o["onSecondaryContainer"] ?: onSecondaryContainer,
    tertiary = o["tertiary"] ?: tertiary, onTertiary = o["onTertiary"] ?: onTertiary,
    tertiaryContainer = o["tertiaryContainer"] ?: tertiaryContainer, onTertiaryContainer = o["onTertiaryContainer"] ?: onTertiaryContainer,
    background = o["background"] ?: background, onBackground = o["onBackground"] ?: onBackground,
    surface = o["surface"] ?: surface, onSurface = o["onSurface"] ?: onSurface,
    surfaceVariant = o["surfaceVariant"] ?: surfaceVariant, onSurfaceVariant = o["onSurfaceVariant"] ?: onSurfaceVariant,
    surfaceContainerLowest = o["surfaceContainerLowest"] ?: surfaceContainerLowest, surfaceContainerLow = o["surfaceContainerLow"] ?: surfaceContainerLow,
    surfaceContainer = o["surfaceContainer"] ?: surfaceContainer, surfaceContainerHigh = o["surfaceContainerHigh"] ?: surfaceContainerHigh,
    surfaceContainerHighest = o["surfaceContainerHighest"] ?: surfaceContainerHighest,
    outline = o["outline"] ?: outline, outlineVariant = o["outlineVariant"] ?: outlineVariant,
    error = o["error"] ?: error, onError = o["onError"] ?: onError,
)
// RK <--

// DropSauce corner tokens: small 8, medium 16, large 24, extraLarge 28
private val DropSauceShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun getThemeColorScheme(
    context: Context,
    appTheme: AppTheme,
    isDark: Boolean,
    isAmoled: Boolean,
): ColorScheme {
    val colorScheme = if (appTheme == AppTheme.MONET) {
        MonetColorScheme(context)
    } else {
        colorSchemes.getOrDefault(appTheme, TotoroColorScheme)
    }
    return colorScheme.getColorScheme(
        isDark = isDark,
        isAmoled = isAmoled,
        overrideDarkSurfaceContainers = appTheme != AppTheme.MONET && !appTheme.drift,
    )
}

private val colorSchemes: Map<AppTheme, BaseColorScheme> = mapOf(
    AppTheme.DEFAULT to TotoroColorScheme, // RK
    AppTheme.DS_AMBER to AmberColorScheme, // RK
    AppTheme.DS_ASUKA to AsukaColorScheme, // RK
    AppTheme.DS_ITSUKA to ItsukaColorScheme, // RK
    AppTheme.DS_KANADE to KanadeColorScheme, // RK
    AppTheme.DS_LIME to LimeColorScheme, // RK
    AppTheme.DS_MAMIMI to MamimiColorScheme, // RK
    AppTheme.DS_MIKU to MikuColorScheme, // RK
    AppTheme.DS_MION to MionColorScheme, // RK
    AppTheme.DS_RIKKA to RikkaColorScheme, // RK
    AppTheme.DS_SAKURA to SakuraColorScheme, // RK
    AppTheme.DS_SHANA to ShanaColorScheme, // RK
    AppTheme.DS_SKY to SkyColorScheme, // RK
    AppTheme.DS_TOTORO to TotoroColorScheme, // RK
    AppTheme.DS_ERZA to ErzaColorScheme, // RK
    AppTheme.DRIFT_CORAL to DriftCoralColorScheme, // RK
    AppTheme.DRIFT_BLUE to DriftBlueColorScheme, // RK
    AppTheme.DRIFT_TEAL to DriftTealColorScheme, // RK
)
