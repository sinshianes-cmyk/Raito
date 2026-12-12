package raito.theme

import kotlin.math.cos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.sin

// RK --> Seasonal particles drawn over the whole window, no input handling, no layout cost.
@Composable
fun ThemeEffectsOverlay(modifier: Modifier = Modifier) {
    val effect = RemoteThemeStore.active.collectAsState().value?.effect ?: return
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(effect) { while (true) withFrameNanos { time = it } }
    val rise = effect.type == "hearts" || effect.type == "embers"
    Canvas(modifier.fillMaxSize()) {
        val t = time / 1_000_000_000f
        fun rnd(i: Int, k: Int): Float { val x = sin(i * 12.9898f + k * 78.233f) * 43758.547f; return x - kotlin.math.floor(x) }
        for (i in 0 until effect.count) {
            val depth = 0.55f + rnd(i, 1) * 0.9f
            val dur = (11f + rnd(i, 2) * 12f) / effect.speed
            val p = ((t / dur) + rnd(i, 7)) % 1f
            val y = size.height * (if (rise) 1.06f - p * 1.12f else -0.06f + p * 1.12f)
            val swing = -cos(PI.toFloat() * (t / (3f + rnd(i, 6) * 3f) + rnd(i, 8))) // -1..1, eased
            val x = size.width * rnd(i, 3) + swing * (rnd(i, 4) - 0.5f) * 60f * density
            val r = 3.5f * depth * density
            val c = effect.color
            when (effect.type) {
                "stars" -> rotate(swing * (rnd(i, 5) - .5f) * 540f, Offset(x, y)) { drawPath(star(x, y, r * 2.2f), c.copy(alpha = c.alpha * (0.55f + 0.45f * sin(t * 2f + i)))) }
                "hearts" -> drawPath(heart(x, y, r * 2.6f), c)
                "embers" -> {
                    drawCircle(c.copy(alpha = c.alpha * 0.3f), r * 1.8f, Offset(x, y))
                    drawCircle(c, r * 0.7f, Offset(x, y))
                }
                else -> {
                    drawCircle(c.copy(alpha = c.alpha * 0.25f), r * 1.7f, Offset(x, y))
                    drawCircle(c, r, Offset(x, y))
                }
            }
        }
    }
}

private fun star(cx: Float, cy: Float, r: Float) = Path().apply {
    for (i in 0 until 8) {
        val a = (i * 45 - 90) * PI.toFloat() / 180f
        val rad = if (i % 2 == 0) r else r * 0.35f
        val px = cx + kotlin.math.cos(a) * rad; val py = cy + sin(a) * rad
        if (i == 0) moveTo(px, py) else lineTo(px, py)
    }
    close()
}

private fun heart(cx: Float, cy: Float, s: Float) = Path().apply {
    moveTo(cx, cy + s * .5f)
    cubicTo(cx - s, cy - s * .1f, cx - s * .5f, cy - s * .8f, cx, cy - s * .3f)
    cubicTo(cx + s * .5f, cy - s * .8f, cx + s, cy - s * .1f, cx, cy + s * .5f)
    close()
}
// RK <--
