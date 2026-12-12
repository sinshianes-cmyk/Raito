package raito.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// RK --> Event download screen: a liquid orb fills with the real progress, bursts when the package is verified,
// takes on the new theme's colours and decorations, then a circle opens onto the already restyled app.
@Composable
fun ThemeUpdateOverlay() {
    val state by RemoteThemeStore.update.collectAsState()
    var last by remember { mutableStateOf<RemoteThemeStore.Update>(RemoteThemeStore.Update.Idle) }
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(state) {
        if (state !is RemoteThemeStore.Update.Idle) {
            reveal.snapTo(0f)
            last = state
            if (state is RemoteThemeStore.Update.Ready) {
                delay(1700)
                RemoteThemeStore.commit()
            }
        } else if (last !is RemoteThemeStore.Update.Idle) {
            reveal.animateTo(1f, tween(750, easing = FastOutSlowInEasing))
            last = RemoteThemeStore.Update.Idle
        }
    }

    val shownState = if (state is RemoteThemeStore.Update.Idle) last else state
    if (shownState is RemoteThemeStore.Update.Idle) return

    val ready = shownState as? RemoteThemeStore.Update.Ready
    val failed = shownState as? RemoteThemeStore.Update.Failed
    val scheme = MaterialTheme.colorScheme
    val palette = ready?.theme?.let { if (isSystemInDarkTheme()) it.dark else it.light }.orEmpty()
    fun role(name: String, fallback: Color) = palette[name] ?: fallback
    val background = role("background", scheme.background)
    val primary = role("primary", scheme.primary)
    val container = role("primaryContainer", scheme.primaryContainer)
    val ink = role("onBackground", scheme.onBackground)
    val progress = when (shownState) {
        is RemoteThemeStore.Update.Downloading -> shownState.progress
        is RemoteThemeStore.Update.Ready -> 1f
        else -> 0f
    }
    val name = when (shownState) {
        is RemoteThemeStore.Update.Downloading -> shownState.name
        is RemoteThemeStore.Update.Ready -> shownState.theme.name
        is RemoteThemeStore.Update.Failed -> shownState.name
        else -> ""
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (reveal.value > 0f) {
                    drawCircle(Color.Black, hypot(size.width, size.height) / 2 * reveal.value, center, blendMode = BlendMode.Clear)
                }
            }
            // Swallow touches so nothing underneath is used mid-update
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(background)
            drawRect(Brush.radialGradient(listOf(container, Color.Transparent), center, size.height * 0.55f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            DownloadOrb(progress, done = ready != null, failed = failed != null, primary, ink)
            Text(
                when {
                    ready != null -> "$name is here"
                    failed != null -> "Couldn’t get $name"
                    else -> "Unwrapping $name"
                },
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                color = ink, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp),
            )
            Text(
                when {
                    ready != null -> "Applying your new look…"
                    failed != null -> "Check your connection and try again."
                    progress < 0f -> "Downloading…"
                    progress >= 1f -> "Verifying…"
                    else -> "${(progress * 100).toInt()}%"
                },
                style = MaterialTheme.typography.bodyLarge, color = ink.copy(alpha = 0.72f),
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
            if (ready == null) {
                Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = RemoteThemeStore::dismiss) {
                        Text(if (failed != null) "Not now" else "Continue in background", color = primary)
                    }
                    if (failed != null) {
                        Button(
                            onClick = RemoteThemeStore::refresh,
                            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = background),
                        ) { Text("Retry") }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadOrb(progress: Float, done: Boolean, failed: Boolean, primary: Color, ink: Color) {
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { time = it } }
    val level = remember { Animatable(0f) }
    LaunchedEffect(progress) { level.animateTo(if (progress < 0f) 0.5f else progress, tween(450)) }
    val burst = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    val check = remember { Animatable(0f) }
    LaunchedEffect(done) {
        if (done) {
            pop.snapTo(0.86f)
            pop.animateTo(1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMediumLow))
        }
    }
    LaunchedEffect(done) { if (done) burst.animateTo(1f, tween(900)) else burst.snapTo(0f) }
    LaunchedEffect(done) { if (done) check.animateTo(1f, tween(520, delayMillis = 180)) else check.snapTo(0f) }

    Canvas(Modifier.size(220.dp)) {
        val t = time / 1_000_000_000f
        val r = size.minDimension * 0.3f * pop.value
        val c = center
        // Rings that ripple outwards while working
        if (!done && !failed) for (i in 0 until 3) {
            val p = (t * 0.45f + i / 3f) % 1f
            drawCircle(primary.copy(alpha = 0.35f * (1f - p)), r + p * r * 0.65f, c, style = Stroke(2.dp.toPx()))
        }
        drawCircle(ink.copy(alpha = 0.1f), r, c)
        // Liquid: two waves at the current level, clipped to the orb
        val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
        drawContext.canvas.save()
        drawContext.canvas.clipPath(circle)
        val surface = c.y + r - 2 * r * level.value
        for (layer in 0 until 2) {
            val amp = r * 0.08f * (1f - level.value * 0.7f)
            val wave = Path().apply {
                moveTo(c.x - r, c.y + r)
                var x = -r
                while (x <= r + 4f) {
                    lineTo(c.x + x, surface + sin(x / r * PI.toFloat() * 1.6f + t * (3f + layer) + layer * 2f) * amp)
                    x += 4f
                }
                lineTo(c.x + r, c.y + r)
                close()
            }
            drawPath(wave, primary.copy(alpha = if (layer == 0) 0.45f else 0.85f))
        }
        drawContext.canvas.restore()
        drawCircle(primary, r, c, style = Stroke(3.dp.toPx()))
        // Burst of sparks when the package lands
        if (burst.value > 0f && burst.value < 1f) for (i in 0 until 16) {
            val a = i * PI.toFloat() / 8f
            val dist = r * (1.05f + burst.value * (0.55f + (i % 3) * 0.12f))
            drawCircle(primary.copy(alpha = 1f - burst.value), (5 - i % 3).dp.toPx(), Offset(c.x + cos(a) * dist, c.y + sin(a) * dist))
        }
        val mark = Color.White
        val s = r * 0.5f
        val pen = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (done) {
            val full = Path().apply { moveTo(c.x - s * 0.75f, c.y); lineTo(c.x - s * 0.15f, c.y + s * 0.55f); lineTo(c.x + s * 0.8f, c.y - s * 0.5f) }
            val measure = PathMeasure().apply { setPath(full, false) }
            val part = Path().also { measure.getSegment(0f, measure.length * check.value, it, true) }
            drawPath(part, mark, style = pen)
        } else if (failed) {
            drawLine(primary, Offset(c.x, c.y - s * 0.6f), Offset(c.x, c.y + s * 0.15f), 8.dp.toPx(), StrokeCap.Round)
            drawCircle(primary, 5.dp.toPx(), Offset(c.x, c.y + s * 0.6f))
        }
    }
}
// RK <--
