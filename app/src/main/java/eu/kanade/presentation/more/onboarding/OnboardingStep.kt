package eu.kanade.presentation.more.onboarding

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/** An extra button a step puts in the bottom bar beside Next / Get started. */
internal class StepAction(
    val label: String,
    val enabled: Boolean = true,
    val tonal: Boolean = false,
    val onClick: () -> Unit,
)

internal interface OnboardingStep {

    /** Extra buttons for the bottom bar, shown before Next / Get started. */
    val actions: List<StepAction> get() = emptyList()


    val isComplete: Boolean

    /** What the toast says when the person taps Next while [isComplete] is false. */
    val incompleteMessage: StringResource get() = MR.strings.onboarding_storage_selection_required

    @Composable
    fun Content()
}
