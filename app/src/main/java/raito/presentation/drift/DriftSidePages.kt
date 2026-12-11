package raito.presentation.drift

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.hypot

/** Sentinel for "no page is moving". */
const val NO_PAGE = Int.MIN_VALUE

/** Page ids of the full-screen layer: Suggestions, then Extensions. Browse itself is -1. */
const val SIDE_SUGGESTIONS = 0
const val SIDE_EXTENSIONS = 1

/** A page grown out of its rail icon, or one that slides in from the right edge. */
enum class PageMotion { Reveal, Slide }

// Opening starts fast and eases to rest so the growth from the icon reads as a pop; closing mirrors it.
internal val RevealOpenEasing = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)
internal val RevealCloseEasing = CubicBezierEasing(0.5f, 0f, 0.2f, 1f)

// Gentle S-curve for the settle after a slide, so the page is seen travelling in from the right edge.
internal val SlideEasing = CubicBezierEasing(0.5f, 0.1f, 0.15f, 1f)

internal val DriftRailWidth = 56.dp
private const val FlingVelocity = 500f
private const val SlideCommitFraction = 0.22f

// Dragging with the pop: fully grown after 70% of the screen width, and a release past half of that commits.
private const val RevealSpan = 0.7f
private const val RevealCommitFraction = 0.5f

/**
 * State and gestures of Browse's two side screens (Suggestions, Extensions). They are drawn by [DriftSidePageHost]
 * at the root of the Drift home, above the top bar and island, so each is a screen of its own over the whole app
 * rather than a part of the Browse tab. Browse feeds the content in and starts the gestures from its rail.
 */
class DriftSideController(
    internal val scope: CoroutineScope,
    private val animationsOff: () -> Boolean,
) {
    /** How far the moving page is open: 0 hidden, 1 fully open. A finger drives [dragProgress]; everything else animates this. */
    val progress = Animatable(0f)
    var dragProgress by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)

    /** The open page, or -1 while Browse is showing. */
    var shown by mutableIntStateOf(-1)
    var moving by mutableIntStateOf(NO_PAGE)
    var base by mutableIntStateOf(-1)

    /** Where a swipe right goes: the page a swipe came from, Browse for a page opened from the rail. */
    var backTo by mutableIntStateOf(-1)
    var motion by mutableStateOf(PageMotion.Reveal)

    /** Window y of the icon the moving page grows out of or shrinks into. */
    var originY by mutableFloatStateOf(0f)

    var suggestionsEnabled by mutableStateOf(true)
    var content: (@Composable (page: Int, onBack: () -> Unit) -> Unit)? by mutableStateOf(null)

    /** Window y of each rail icon's centre, written by the rail. */
    val buttonCenters = FloatArray(2)

    val isOpen: Boolean get() = shown != -1 || moving != NO_PAGE

    fun currentProgress(): Float = if (dragging) dragProgress else progress.value

    /** Runs the moving page to open or hidden, then makes the result the shown page. */
    internal suspend fun settle(toOpen: Boolean, chained: Boolean, spec: AnimationSpec<Float>) {
        val end = if (toOpen) 1f else 0f
        if (animationsOff()) progress.snapTo(end) else progress.animateTo(end, spec)
        if (toOpen) {
            backTo = if (chained) base else -1
            shown = moving
        } else {
            shown = base
        }
        moving = NO_PAGE
    }

    /** A tap: opens [target] out of its icon, or, for -1, shrinks the open page back into its icon. */
    fun go(target: Int) {
        if (target == shown || moving != NO_PAGE) return
        val closing = target == -1
        originY = buttonCenters[if (closing) shown else target]
        motion = PageMotion.Reveal
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (closing) {
                // The page being closed stays on top and shrinks into its icon, uncovering Browse.
                progress.snapTo(1f)
                moving = shown
                base = -1
                settle(false, false, tween(480, easing = RevealCloseEasing))
            } else {
                progress.snapTo(0f)
                base = shown
                moving = target
                settle(true, false, tween(600, easing = RevealOpenEasing))
            }
        }
    }

    fun onSuggestionsDisabled() {
        if (backTo == SIDE_SUGGESTIONS) backTo = -1
        if (shown == SIDE_SUGGESTIONS && moving == NO_PAGE) shown = -1
    }

    /** Browse left the screen: drop whatever was open without animating. */
    fun reset() {
        shown = -1
        moving = NO_PAGE
        base = -1
        backTo = -1
        dragging = false
    }
}

val LocalDriftSide = staticCompositionLocalOf<DriftSideController?> { null }

/**
 * Horizontal swipes on the side screens. Left from Browse grows Suggestions (or the icon the finger started on) out
 * of its icon, following the finger; left on Suggestions slides Extensions in; right closes the open page, shrinking
 * it back into its icon when it came from Browse. [handleAt] names the rail icon under a touch, if any.
 */
fun Modifier.driftSideSwipe(c: DriftSideController, handleAt: (Offset, Int) -> Int? = { _, _ -> null }): Modifier =
    pointerInput(c) {
        awaitEachGesture {
            // A child that scrolls sideways (the genre chips) consumes its moves first and so cancels the swipe.
            val down = awaitFirstDown(requireUnconsumed = false)
            if (c.moving != NO_PAGE) return@awaitEachGesture
            var over = 0f
            awaitHorizontalTouchSlopOrCancellation(down.id) { change, amount ->
                change.consume()
                over = amount
            } ?: return@awaitEachGesture

            val width = size.width.toFloat().coerceAtLeast(1f)
            val opening = over < 0
            val handle = if (opening && c.shown == -1) handleAt(down.position, size.width) else null
            val target = when {
                opening && c.shown == -1 -> handle ?: if (c.suggestionsEnabled) SIDE_SUGGESTIONS else SIDE_EXTENSIONS
                opening && c.shown == SIDE_SUGGESTIONS -> SIDE_EXTENSIONS
                !opening && c.shown != -1 -> c.shown
                else -> return@awaitEachGesture
            }
            val closeTo = if (c.backTo == SIDE_SUGGESTIONS && c.suggestionsEnabled) SIDE_SUGGESTIONS else -1
            val baseAfter = if (opening) c.shown else closeTo
            // The pop out of an icon whenever Browse is the other end; a slide only between the two side pages.
            val reveal = baseAfter == -1
            val span = if (reveal) width * RevealSpan else width
            c.motion = if (reveal) PageMotion.Reveal else PageMotion.Slide
            if (reveal) c.originY = c.buttonCenters[target]
            c.base = baseAfter
            c.dragProgress = if (opening) 0f else 1f
            c.moving = target
            c.dragging = true
            c.dragProgress = (c.dragProgress - over / span).coerceIn(0f, 1f)

            val tracker = VelocityTracker()
            horizontalDrag(down.id) { change ->
                // RK: read the delta before consuming: positionChange() is zero once the change is consumed,
                // which left the page frozen at its starting size however far the finger moved.
                val dx = change.positionChangeIgnoreConsumed().x
                change.consume()
                tracker.addPosition(change.uptimeMillis, change.position)
                c.dragProgress = (c.dragProgress - dx / span).coerceIn(0f, 1f)
            }
            val velocity = tracker.calculateVelocity().x
            val commit = if (reveal) RevealCommitFraction else SlideCommitFraction
            val toOpen = when {
                velocity.absoluteValue > FlingVelocity -> velocity < 0
                opening -> c.dragProgress > commit
                else -> c.dragProgress > 1f - commit
            }
            val from = c.dragProgress
            c.scope.launch {
                // Hand the finger's position to the animation before the drag state is released, so there is no jump.
                c.progress.snapTo(from)
                c.dragging = false
                val remaining = if (toOpen) 1f - from else from
                val spec = tween<Float>(
                    (150 + 450 * remaining).toInt(),
                    easing = when {
                        !reveal -> SlideEasing
                        toOpen -> RevealOpenEasing
                        else -> RevealCloseEasing
                    },
                )
                c.settle(toOpen, true, spec)
            }
        }
    }

/** The side screens, drawn over the whole home (top bar and island included) while one is open or moving. */
@Composable
fun DriftSidePageHost(c: DriftSideController) {
    val content = c.content
    if (content == null || !c.isOpen) return
    var hostTop by remember { mutableFloatStateOf(0f) }
    BackHandler(enabled = c.moving == NO_PAGE) { c.go(-1) }
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { hostTop = it.positionInRoot().y }
            .driftSideSwipe(c),
    ) {
        // RK: Browse dims as the page blooms over it, and clears as it folds back into its icon
        if (c.moving != NO_PAGE && c.motion == PageMotion.Reveal) {
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(1.5f)
                    .graphicsLayer { alpha = 0.55f * c.currentProgress().coerceIn(0f, 1f) }
                    .background(Color.Black),
            )
        }
        for (page in SIDE_SUGGESTIONS..SIDE_EXTENSIONS) {
            if (page != c.moving && page != c.base && page != c.shown) continue
            val z = when {
                page == c.moving -> 2f
                c.moving != NO_PAGE && page == c.base -> 1f
                c.moving == NO_PAGE && page == c.shown -> 1f
                else -> 0f
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(z)
                    .then(
                        when {
                            // RK: a round bloom out of the icon: the page fades up and settles from slightly smaller
                            // as a circle opens from the icon, instead of a hard rectangle stretching across the screen.
                            page == c.moving && c.motion == PageMotion.Reveal -> Modifier.graphicsLayer {
                                val p = c.currentProgress().coerceIn(0f, 1f)
                                val originX = size.width - DriftRailWidth.toPx() / 2f
                                val originY = (c.originY - hostTop).coerceIn(0f, size.height)
                                shape = BloomReveal(p, originX, originY)
                                clip = true
                                transformOrigin = TransformOrigin(originX / size.width.coerceAtLeast(1f), originY / size.height.coerceAtLeast(1f))
                                val settle = 0.9f + 0.1f * p
                                scaleX = settle
                                scaleY = settle
                                alpha = (p * 2.4f).coerceIn(0f, 1f)
                            }
                            page == c.moving -> Modifier.graphicsLayer {
                                translationX = size.width * (1f - c.currentProgress())
                            }
                            c.moving != NO_PAGE && page == c.base && c.motion == PageMotion.Slide -> Modifier.graphicsLayer {
                                translationX = -size.width * 0.22f * c.currentProgress()
                            }
                            else -> Modifier
                        },
                    ),
            ) {
                content(page) { c.go(-1) }
            }
        }
    }
}

/**
 * A rounded rectangle that starts as the size of a rail icon's pill at [originY] on the right edge and grows left, up
 * and down until it fills the area, losing its rounding on the way.
 */
private class RevealShape(private val progress: Float, private val originY: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val buttonHeight = with(density) { 48.dp.toPx() }
        val buttonWidth = with(density) { DriftRailWidth.toPx() }
        val centre = originY.coerceIn(buttonHeight / 2f, (size.height - buttonHeight / 2f).coerceAtLeast(buttonHeight / 2f))
        val p = progress.coerceIn(0f, 1f)
        val radius = with(density) { 26.dp.toPx() } * (1f - p)
        return Outline.Rounded(
            RoundRect(
                left = (size.width - buttonWidth) * (1f - p),
                top = (centre - buttonHeight / 2f) * (1f - p),
                right = size.width,
                bottom = (centre + buttonHeight / 2f) + (size.height - centre - buttonHeight / 2f) * p,
                cornerRadius = CornerRadius(radius, radius),
            ),
        )
    }
}

/**
 * A circle centred on the rail icon that grows until it covers the whole area: it starts as the icon's own round
 * button and ends past the farthest corner, so the page opens like a ripple and folds back into the icon the same way.
 */
private class BloomReveal(private val progress: Float, private val cx: Float, private val cy: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val start = with(density) { 24.dp.toPx() }
        val reach = maxOf(
            hypot(cx, cy),
            hypot(size.width - cx, cy),
            hypot(cx, size.height - cy),
            hypot(size.width - cx, size.height - cy),
        )
        val p = progress.coerceIn(0f, 1f)
        val r = start + (reach - start) * p
        return Outline.Generic(Path().apply { addOval(Rect(cx - r, cy - r, cx + r, cy + r)) })
    }
}

/** The platform's animator scale is 0 when the user turned animations off. */
internal fun animationsDisabled(resolver: android.content.ContentResolver): Boolean =
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
