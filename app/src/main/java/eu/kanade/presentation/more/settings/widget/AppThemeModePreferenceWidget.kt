package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.domain.ui.model.ThemeMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.ScreenHorizontalPadding
import tachiyomi.presentation.core.i18n.stringResource

private val options = mapOf(
    ThemeMode.SYSTEM to MR.strings.theme_system,
    ThemeMode.LIGHT to MR.strings.theme_light,
    ThemeMode.DARK to MR.strings.theme_dark,
)

// RK: DropSauce's fourth choice, Black, is Dark with pure black on

@Composable
internal fun AppThemeModePreferenceWidget(
    value: ThemeMode,
    amoled: Boolean,
    onItemClick: (ThemeMode, amoled: Boolean) -> Unit,
) {
    val choices = options.map { (mode, labelRes) -> Triple(mode, false, labelRes) } +
        Triple(ThemeMode.DARK, true, MR.strings.theme_black)
    BasePreferenceWidget(
        subcomponent = {
            MultiChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenHorizontalPadding),
            ) {
                choices.forEachIndexed { index, (mode, black, labelRes) ->
                    SegmentedButton(
                        // Pure black only shows on Dark, so System and Light ignore a leftover flag
                        checked = mode == value && (mode != ThemeMode.DARK || black == amoled),
                        onCheckedChange = { onItemClick(mode, black) },
                        shape = SegmentedButtonDefaults.itemShape(index, choices.size),
                        icon = {},
                    ) {
                        Text(stringResource(labelRes), maxLines = 1)
                    }
                }
            }
        },
    )
}
