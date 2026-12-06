package raito.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.MaterialTheme

/**
 * Progressive blur + surface fade over the content scrolling under the floating nav pill, ported from
 * DropSauce's BarBlur. Draws a plain gradient fade (no shader, see below). With [enabled] off the content simply runs under the pill.
 *
 * [zoneHeight] is the height of the blurred strip at the bottom of the content.
 */
@Composable
fun BarBlurContainer(
    enabled: Boolean,
    zoneHeight: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val tint = MaterialTheme.colorScheme.background
    val density = LocalDensity.current
    val zonePx = with(density) { zoneHeight.toPx() }

    Box(modifier = modifier) {
        // RK: the AGSL RuntimeShader path is gone. A full-screen shader layer (81 samples per pixel over
        // the whole library) crashed RenderThread with a native SIGSEGV on some devices (Xiaomi), so
        // every API level gets the plain gradient fade.
        run {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (enabled && zonePx >= 1f) {
                            Modifier.drawWithContent {
                                drawContent()
                                val h = zonePx.coerceAtMost(size.height)
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, tint.copy(alpha = 0.85f)),
                                        startY = size.height - h,
                                        endY = size.height,
                                    ),
                                    topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - h),
                                    size = androidx.compose.ui.geometry.Size(size.width, h),
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
                content = content,
            )
        }
    }
}
