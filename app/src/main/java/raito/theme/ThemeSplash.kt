package raito.theme

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// RK --> Branded splash, once per app start: the icon springs in over a glow, the theme's top bar decoration
// drops from the top, the name rises, then everything zooms and fades into the app.
@Composable
fun ThemeSplashOverlay() {
    val theme by RemoteThemeStore.active.collectAsState()
    var playing by remember { mutableStateOf<RemoteTheme?>(null) }
    val pop = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }

    LaunchedEffect(theme?.id) {
        val t = theme
        if (t?.splashPath != null && !RemoteThemeStore.splashShown) {
            RemoteThemeStore.splashShown = true
            playing = t
            launch { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
            launch { delay(220); rise.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
            delay(1500)
            leave.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
            playing = null
        }
    }

    val t = playing ?: return
    val bitmap = remember(t.splashPath) { t.splashPath?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() } }
    val background = t.splash?.background ?: MaterialTheme.colorScheme.background
    val accent = (if (isSystemInDarkTheme()) t.dark else t.light)["primary"] ?: MaterialTheme.colorScheme.primary
    val ink = if (background.luminance() > 0.5f) Color.Black else Color.White
    val size = (t.splash?.size ?: 128).dp
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = 1f - leave.value
                scaleX = 1f + leave.value * 0.12f
                scaleY = scaleX
            }
            // Swallow touches while it plays
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(background)
            drawRect(Brush.radialGradient(listOf(accent.copy(alpha = 0.35f * rise.value), Color.Transparent), center, this.size.width * 0.75f))
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(48.dp)
                .graphicsLayer { translationY = (rise.value - 1f) * 120.dp.toPx(); alpha = rise.value }
                .remoteDecor("topBar"),
        )
        bitmap?.let {
            Image(
                it, contentDescription = null,
                modifier = Modifier.size(size).graphicsLayer {
                    scaleX = 0.4f + 0.6f * pop.value
                    scaleY = scaleX
                    rotationZ = (1f - pop.value) * -18f
                    alpha = pop.value.coerceIn(0f, 1f)
                },
            )
        }
        Text(
            t.name,
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ink,
            modifier = Modifier
                .offset(y = size / 2 + 36.dp)
                .padding(horizontal = 32.dp)
                .graphicsLayer { translationY = (1f - rise.value) * 24.dp.toPx(); alpha = rise.value },
        )
        ThemeEffectsOverlay()
    }
}
// RK <--
