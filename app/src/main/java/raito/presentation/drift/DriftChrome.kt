package raito.presentation.drift

import tachiyomi.presentation.core.theme.themeDecor
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.TravelExplore
import mihon.icons.materialsymbols.rounded.Settings
import kotlin.random.Random

/** The dark glass every floating Drift surface wears: the bar, the island and the pills over scenes. */
internal val DriftGlassColor = Color(0xCC18171D)
internal val DriftGlassFrostedColor = Color(0x8C18171D)
internal val DriftGlassRim = Color(0x26FFFFFF)

/**
 * The scene behind the floating surfaces, recorded once by the home shell. A glass surface draws a blurred
 * copy of the part of it that sits behind itself, which is the frosted look; null where nothing records it.
 */
internal val LocalDriftBackdrop = staticCompositionLocalOf<GraphicsLayer?> { null }

/**
 * Frosted glass: the backdrop blurred behind the shape on Android 12 and up (where a render effect can
 * blur), a flat dark glass below that or where no backdrop is recorded.
 */
@Composable
internal fun Modifier.driftGlass(shape: Shape): Modifier {
    // RK: perf: flat dark glass only. The frosted path was off (it crashed RenderThread on Xiaomi), but it still
    // made every glass surface allocate a graphics layer and write its screen position into state, so each pill,
    // card and row recomposed whenever it moved, which is every frame of a scroll.
    return this
        .clip(shape)
        .background(DriftGlassColor)
        .border(BorderStroke(1.dp, DriftGlassRim), shape)
}

/** Film grain: one small noise tile, repeated over the whole screen in Overlay so it textures what is under it. */
@Composable
internal fun DriftGrain(modifier: Modifier = Modifier, strength: Float = 0.2f) {
    if (strength <= 0.001f) return
    // RK: perf: signed noise (white and black specks of random opacity) drawn with plain source-over. The Overlay blend
    // it replaces has to read back what is under it, a full-screen pass every frame while the glows animate.
    val tile = remember {
        val size = 128
        val rnd = Random(7)
        val px = IntArray(size * size) {
            val v = rnd.nextInt(256)
            val alpha = kotlin.math.abs(v - 128) * 2 // 0..254: strongest at the extremes
            val ch = if (v >= 128) 255 else 0
            (alpha shl 24) or (ch shl 16) or (ch shl 8) or ch
        }
        Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    val brush = remember(tile) { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
    Box(
        modifier
            .fillMaxSize()
            .drawBehind { drawRect(brush, alpha = (strength * 0.55f).coerceIn(0f, 1f)) },
    )
}

/** A slow loop 0..1..0 that drives the drifting glow behind each scene. */
@Composable
internal fun rememberDriftPhase(durationMillis: Int = 14_000): State<Float> {
    val t = rememberInfiniteTransition(label = "driftPhase")
    // RK: perf: a State, read inside graphicsLayer blocks, so the loop redraws the glow without recomposing the pager 60 times a second
    return t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis, easing = LinearEasing), RepeatMode.Reverse),
        label = "driftPhaseValue",
    )
}

/**
 * The bar every screen shares: a glass search pill and the settings button. Tapping the pill opens
 * the global search; selection mode hands the top of the screen back to the screen's own toolbar.
 */
@Composable
internal fun DriftTopBar(
    hint: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onGlobalSearch: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    overflow: List<eu.kanade.presentation.components.AppBar.OverflowAction> = emptyList(),
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .themeDecor("topBar"), // RK
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .driftGlass(RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(MaterialSymbols.Rounded.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    MaterialSymbols.Rounded.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onQueryChange("") },
                )
            }
        }
        // The global search: every source, opened from here so the bar itself only searches this screen
        Box(
            modifier = Modifier
                .padding(start = 8.dp)
                .size(48.dp)
                .driftGlass(CircleShape)
                .clickable(onClick = onGlobalSearch),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MaterialSymbols.Rounded.TravelExplore, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Box(
            modifier = Modifier
                .padding(start = 8.dp)
                .size(48.dp)
                .driftGlass(CircleShape)
                .clickable(onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MaterialSymbols.Rounded.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        // The screen's "more" menu, the same one its Material 3 toolbar carries
        if (overflow.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(48.dp)
                    .driftGlass(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides Color.White,
                ) {
                    eu.kanade.presentation.components.AppBarActions(overflow, endPadding = 0.dp)
                }
            }
        }
    }
}

/**
 * Where the screen is, as one icon per screen (each tab's own icon): the current one sits in an accent-tinted
 * pill and takes the accent colour, the others stay dim. Each icon is a 44dp target.
 */
@Composable
internal fun DriftScreenIcons(
    icons: List<androidx.compose.ui.graphics.painter.Painter?>,
    current: Int,
    onSelect: (Int) -> Unit,
    labels: List<String>,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        icons.forEachIndexed { i, icon ->
            val selected = i == current
            val a by animateFloatAsState(if (selected) 1f else 0.55f, tween(250), label = "iconAlpha")
            val accent = MaterialTheme.colorScheme.primary
            val pill by animateFloatAsState(if (selected) 0.22f else 0f, tween(250), label = "iconPill")
            Box(
                modifier = Modifier
                    .padding(horizontal = 1.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = pill))
                    .clickable(onClickLabel = labels.getOrNull(i)) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                if (icon != null) {
                    Icon(
                        painter = icon,
                        contentDescription = labels.getOrNull(i),
                        tint = if (selected) accent else Color.White.copy(alpha = a),
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}
