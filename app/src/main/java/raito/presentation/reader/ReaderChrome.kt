package raito.presentation.reader

import android.content.res.Resources
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset

/*
 * Reader chrome primitives (scrim color + top/bottom bar show-hide animation) for
 * [eu.kanade.presentation.reader.appbars.ReaderAppBars], which the one reader host draws for both
 * content types, and for the vertical rail.
 */

/** Slide timing for the bars. */
val ReaderBarsSlideSpec = tween<IntOffset>(200)

/** Fade timing for the bars. */
val ReaderBarsFadeSpec = tween<Float>(150)

/** Translucent toolbar / scrim color behind both readers' bars. */
@Composable
fun readerChromeColor(): Color = MaterialTheme.colorScheme
    .surfaceContainer // RK: DropSauce's reader panels (bg_reader_panel) sit on colorSurfaceContainer
    .copy(alpha = if (isSystemInDarkTheme()) 0.94f else 0.97f)

/** Bars travel 24 dp while fading, rather than their full height. */
private fun barSlideOffsetPx(fromBottom: Boolean): Int {
    val px = (24 * Resources.getSystem().displayMetrics.density).toInt()
    return if (fromBottom) px else -px
}

/** Enter transition for a top ([fromBottom] = false) or bottom ([fromBottom] = true) reader bar. */
fun readerBarEnter(fromBottom: Boolean): EnterTransition =
    slideInVertically(ReaderBarsSlideSpec) { barSlideOffsetPx(fromBottom) } + fadeIn(ReaderBarsFadeSpec)

/** Exit transition mirroring [readerBarEnter]. */
fun readerBarExit(fromBottom: Boolean): ExitTransition =
    slideOutVertically(ReaderBarsSlideSpec) { barSlideOffsetPx(fromBottom) } + fadeOut(ReaderBarsFadeSpec)


/**
 * Corner shape of a reader panel in the active theme: a generous even rounding. [radius] is the rounded corner.
 */
@Composable
fun readerPanelShape(radius: Int = 26): Shape =
    RoundedCornerShape(radius.dp)

/**
 * One panel look for every reader bar (top bar, chapter slider, action row, rail): the shared scrim,
 * a flat tonal surface with a hairline edge in the theme's own outline colour. No shadow, since the
 * panel floats over page content and depth is carried by the tone and the edge.
 */
@Composable
fun Modifier.readerPanel(shape: Shape = readerPanelShape()): Modifier =
    this
        .clip(shape)
        .background(readerChromeColor())
        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), shape)

/** The chapter slider in theme colours: accent fill, hairline track, a thumb in the on-surface tone. */
@Composable
fun readerSliderColors(): SliderColors = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

/** Numerals in the reader chrome (page counts, percentages) are monospace so they don't shift as they tick. */
@Composable
fun readerNumeralStyle(): TextStyle =
    MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace)
