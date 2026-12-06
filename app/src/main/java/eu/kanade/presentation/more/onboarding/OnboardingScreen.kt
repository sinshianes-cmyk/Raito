package eu.kanade.presentation.more.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import raito.presentation.theme.LocalDrift
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.util.system.toast
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Folder
import mihon.icons.materialsymbols.rounded.Palette
import mihon.icons.materialsymbols.rounded.RocketLaunch
import mihon.icons.materialsymbols.rounded.Security
import soup.compose.material.motion.animation.materialSharedAxisX
import soup.compose.material.motion.animation.rememberSlideDistance
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

private val ScreenPadding = 20.dp

private class StepHeader(
    val icon: ImageVector,
    val title: StringResource,
)

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
) {
    val slideDistance = rememberSlideDistance()
    val context = LocalContext.current

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    val steps = remember {
        listOf(
            ThemeStep(),
            StorageStep(),
            PermissionStep(),
            GuidesStep(),
        )
    }
    val headers = remember {
        listOf(
            StepHeader(MaterialSymbols.Rounded.Palette, MR.strings.onboarding_heading),
            StepHeader(MaterialSymbols.Rounded.Folder, MR.strings.onboarding_title_storage),
            StepHeader(MaterialSymbols.Rounded.Security, MR.strings.onboarding_title_permissions),
            StepHeader(MaterialSymbols.Rounded.RocketLaunch, MR.strings.onboarding_title_guides),
        )
    }
    val isLastStep = currentStep == steps.lastIndex
    val canAccept = steps[currentStep].isComplete

    // Back is held while a restore runs, like the Next button
    BackHandler(enabled = currentStep != 0) {
        if (canAccept) currentStep--
    }

    val drift = LocalDrift.current
    val scheme = MaterialTheme.colorScheme
    val buttonShape = onboardingButtonShape()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        AnimatedContent(
            targetState = currentStep,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 84.dp),
            transitionSpec = {
                materialSharedAxisX(
                    forward = targetState > initialState,
                    slideDistance = slideDistance,
                )
            },
            label = "stepContent",
        ) { index ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 16.dp, start = ScreenPadding, end = ScreenPadding, bottom = 24.dp),
            ) {
                // Same layout and sizes for both themes; Drift only changes the step marker's colour treatment
                Text(
                    text = if (drift) "%02d / %02d".format(index + 1, steps.size) else stringResource(MR.strings.onboarding_step_counter, index + 1, steps.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (drift) scheme.primary else scheme.onSecondaryContainer,
                    modifier = if (drift) {
                        Modifier
                    } else {
                        Modifier
                            .clip(CircleShape)
                            .background(scheme.secondaryContainer)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    },
                )
                Spacer(Modifier.height(12.dp))
                StepProgress(current = index, total = steps.size, drift = drift)
                Spacer(Modifier.height(24.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    OnboardingIconBubble(headers[index].icon, size = 44.dp)
                    Text(
                        text = stringResource(headers[index].title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (index == 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(MR.strings.onboarding_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(20.dp))
                steps[index].Content()
            }
        }

        // Bottom bar: Drift keeps the page background under a hairline; Material 3 lifts a tonal sheet
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .then(
                    if (drift) {
                        Modifier
                            .background(scheme.background)
                            .drawBehind { drawLine(scheme.outlineVariant, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                    } else {
                        Modifier.background(scheme.surfaceContainer, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    },
                )
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = ScreenPadding, end = ScreenPadding, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (currentStep > 0) {
                val backModifier = Modifier.size(48.dp)
                val backIcon: @Composable () -> Unit = {
                    Icon(
                        imageVector = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                        contentDescription = stringResource(MR.strings.onboarding_action_back),
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (drift) {
                    OutlinedButton(
                        onClick = { currentStep-- },
                        enabled = canAccept,
                        shape = buttonShape,
                        border = BorderStroke(1.5.dp, scheme.outlineVariant),
                        contentPadding = PaddingValues(0.dp),
                        modifier = backModifier,
                    ) { backIcon() }
                } else {
                    FilledTonalIconButton(
                        onClick = { currentStep-- },
                        enabled = canAccept,
                        modifier = backModifier,
                    ) { backIcon() }
                }
            }
            // RK: a step's own buttons (Cancel, Restore) beside Next / Get started
            val extraActions = steps[currentStep].actions
            extraActions.forEach { action ->
                val actionModifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .alpha(if (action.enabled) 1f else 0.38f)
                val label: @Composable () -> Unit = {
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
                if (action.tonal) {
                    OutlinedButton(
                        onClick = action.onClick,
                        enabled = action.enabled,
                        shape = buttonShape,
                        border = BorderStroke(1.5.dp, scheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = actionModifier,
                    ) { label() }
                } else {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = action.onClick,
                        enabled = action.enabled,
                        shape = buttonShape,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = actionModifier,
                    ) { label() }
                }
            }
            Button(
                onClick = {
                    if (!canAccept) {
                        // Say why nothing happened: no folder yet, or a restore still running.
                        context.toast(steps[currentStep].incompleteMessage)
                        return@Button
                    }
                    if (isLastStep) onComplete() else currentStep++
                },
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .alpha(if (canAccept) 1f else 0.38f),
            ) {
                Text(
                    text = stringResource(
                        if (isLastStep) MR.strings.onboarding_action_finish else MR.strings.onboarding_action_next,
                    ),
                    maxLines = 1,
                    style = MaterialTheme.typography.labelLarge,
                )
                if (extraActions.isEmpty()) Spacer(Modifier.width(8.dp))
                if (extraActions.isEmpty()) Icon(
                    imageVector = if (isLastStep) {
                        MaterialSymbols.Rounded.Check
                    } else {
                        MaterialSymbols.AutoMirroredRounded.ArrowForward
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * One segment per step; the ones up to the current step fill with the primary colour. Drift draws them
 * as thin bars with a taller current one, Material 3 as rounded segments.
 */
@Composable
private fun StepProgress(current: Int, total: Int, drift: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        repeat(total) { index ->
            val color by animateColorAsState(
                targetValue = when {
                    index == current || (!drift && index < current) -> MaterialTheme.colorScheme.primary
                    drift && index < current -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                },
                label = "segment_$index",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
