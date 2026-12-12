package raito.theme

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min

// RK --> The Studio live preview's decorations (Decor.tsx + layout()) ported to a draw modifier.
// Slots: topBar, navBar, button, card. It only draws, so it never changes layout or takes touches.
fun Modifier.remoteDecor(slot: String): Modifier = composed {
    val theme by RemoteThemeStore.active.collectAsState()
    val spec = theme?.decorations?.get(slot)?.let(decorTable::get) ?: return@composed Modifier
    var time by remember { mutableLongStateOf(0L) }
    if (spec.anim != "none") LaunchedEffect(spec.id) { while (true) withFrameNanos { time = it } }
    val art = remember(spec) { DecorArt(spec) }
    Modifier.drawWithContent {
        drawContent()
        drawDecoration(art, slot, time / 1_000_000_000f)
    }
}

internal class DecorArt(val spec: DecorSpec) {
    val paths = spec.layers.map { if (it.path.isEmpty()) Path() else parse(it.path) }
    val colors = spec.layers.map { hex(it.color) }
    val tints = spec.tints.map(::hex)
    private fun hex(s: String) = Color(0xFF000000L or s.removePrefix("#").toLong(16))
}

private fun parse(d: String) = PathParser().parsePathString(d).toPath()

private class Item(val x: Float, val y: Float, val size: Float, val phase: Float, val pivotY: Float)

/** 0..1..0 with ease-in-out, like CSS "alternate" with one leg of [leg] seconds. */
private fun wave(t: Float, leg: Float) = (1f - cos(PI.toFloat() * t / leg)) / 2f

/** Works in dp, exactly as the preview works in CSS pixels. */
internal fun DrawScope.drawDecoration(art: DecorArt, slot: String, t: Float) {
    val d = art.spec
    val w = size.width / density
    val h = size.height / density
    if (w <= 0f || h <= 0f) return
    val s = when (slot) {
        "topBar" -> 16f
        "card" -> (min(w, h) * 0.17f).coerceIn(12f, 26f)
        else -> (h * 0.3f).coerceIn(10f, 20f)
    }
    val edge = if (slot == "topBar") h else 0f
    val inset = if (slot == "navBar" || slot == "button") min(h * 0.3f, w * 0.15f) else 0f
    val span = w - inset * 2
    withTransform({ scale(density, density, Offset.Zero) }) {
        val items = mutableListOf<Item>()
        val strings = Path()
        when (d.layout) {
            "garland" -> {
                val n = maxOf(3, floor(span / (s * 1.9f)).toInt())
                strings.moveTo(inset, edge)
                for (i in 0 until n) {
                    val x = inset + (i + 0.5f) * span / n
                    val y = edge + (i % 2) * s * 0.3f
                    strings.quadraticTo(x - span / n / 2, y + s * 0.2f, x, y - s * 0.4f)
                    items += Item(x, y, s, i * 0.23f, y)
                }
                strings.lineTo(w - inset, edge)
            }
            "hang" -> {
                val sz = if (slot == "topBar") s else s * 0.85f
                val n = floor(span / (s * 3)).toInt().coerceIn(3, 9)
                for (i in 0 until n) {
                    val x = inset + (i + 0.5f) * span / n
                    val len = sz * floatArrayOf(0.3f, 0.9f, 0.55f)[i % 3]
                    strings.moveTo(x, edge)
                    strings.lineTo(x, edge + len)
                    items += Item(x, edge + len + sz * 0.45f, sz, i * 0.23f, edge)
                }
            }
            "corners" -> listOf(inset + s * 0.4f, w - inset - s * 0.4f).forEachIndexed { i, x ->
                items += Item(x, edge, s * 1.5f, i * 0.5f, edge)
            }
            "inside" -> {
                val n = floor(w * h / 1400).toInt().coerceIn(5, 18)
                for (i in 0 until n) {
                    items += Item((i * 0.618f + 0.1f) % 1f * w, (i * 0.37f + 0.2f) % 1f * h, s * (0.5f + ((i * 7) % 5) * 0.14f), i * 0.23f, 0f)
                }
            }
        }
        if (d.layout == "cap") {
            drawCap(art, w, inset, span, edge, s)
            return@withTransform
        }
        drawPath(strings, Color(0xAAC8C8D8), style = Stroke(1.1f, cap = StrokeCap.Round))
        if (d.layout == "inside") {
            clipRect(0f, 0f, w, h) { items.forEachIndexed { i, it -> drawItem(art, i, it, t, h) } }
        } else {
            items.forEachIndexed { i, it -> drawItem(art, i, it, t, h) }
        }
    }
}

private fun DrawScope.drawCap(art: DecorArt, w: Float, inset: Float, span: Float, edge: Float, s: Float) {
    val n = maxOf(2, floor(span / (s * 1.3f)).toInt())
    val step = span / n
    val low = edge + s * 0.15f
    var bottom = low
    val cap = Path().apply {
        moveTo(inset, edge - 1)
        lineTo(w - inset, edge - 1)
        lineTo(w - inset, low)
        for (i in n - 1 downTo 0) {
            val x = inset + i * step
            val mid = x + step / 2
            when (art.spec.cap) {
                "arch" -> {
                    quadraticTo(mid + step * 0.4f, low + s * 0.1f, mid, low + s * 0.65f)
                    quadraticTo(mid - step * 0.4f, low + s * 0.1f, x, low)
                    bottom = maxOf(bottom, low + s * 0.65f)
                }
                "drip" -> {
                    val drop = s * if (i % 3 == 0) 1.3f else 0.5f
                    quadraticTo(mid, low + drop, x, low)
                    bottom = maxOf(bottom, low + drop / 2)
                }
                else -> {
                    quadraticTo(mid, low + s * 0.7f, x, low)
                    bottom = maxOf(bottom, low + s * 0.35f)
                }
            }
        }
        close()
    }
    withTransform({ translate(0f, 2f) }) { drawPath(cap, Color.Black.copy(alpha = 0.25f)) }
    drawPath(cap, art.colors[0])
    drawPath(cap, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Black.copy(alpha = 0.12f)), edge - 1, bottom))
}

private fun DrawScope.drawItem(art: DecorArt, index: Int, item: Item, t: Float, h: Float) {
    val anim = art.spec.anim
    val time = t + (item.phase % 1f) * 3f
    var y = item.y
    var alpha = 1f
    var rotation = 0f
    var pulse = 1f
    when (anim) {
        "twinkle" -> alpha = 1f - 0.7f * wave(time, 3f)
        "sway" -> rotation = -12f + 24f * wave(time, 1.5f)
        "bob" -> y += item.size * 0.15f * (2f * wave(time, 1.5f) - 1f)
        "pulse" -> pulse = 0.88f + 0.24f * wave(time, 1.5f)
        "drift" -> {
            y = ((t / 6f + item.y / h) % 1f) * h
            alpha = 0.8f
        }
    }
    withTransform({
        rotate(rotation, Offset(item.x, item.pivotY))
        translate(item.x, y)
        scale(item.size / 24f * pulse, item.size / 24f * pulse, Offset.Zero)
        translate(-12f, -12f)
    }) {
        art.paths.forEachIndexed { i, path ->
            val stroke = art.spec.layers[i].stroke
            val color = if (i == 0 && art.tints.isNotEmpty()) art.tints[index % art.tints.size] else art.colors[i]
            val style = if (stroke) Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round) else androidx.compose.ui.graphics.drawscope.Fill
            withTransform({ translate(0f, 2f) }) { drawPath(path, Color.Black.copy(alpha = 0.3f * alpha), style = style) }
            drawPath(path, color.copy(alpha = alpha), style = style)
        }
    }
}
// RK <--
