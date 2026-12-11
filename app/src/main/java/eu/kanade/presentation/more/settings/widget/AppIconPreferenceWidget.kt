package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.tachiyomi.util.system.AppIconManager
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.ScreenHorizontalPadding
import tachiyomi.presentation.core.i18n.stringResource

/** DropSauce's launcher icon picker: one tile per icon, drawn from the launcher's own resources. */
@Composable
internal fun AppIconPreferenceWidget(
    value: AppIcon,
    theme: AppTheme,
    look: AppIconManager.Look,
    onItemClick: (AppIcon) -> Unit,
) {
    val context = LocalContext.current
    BasePreferenceWidget(
        title = stringResource(MR.strings.pref_app_icon),
        subcomponent = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = ScreenHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppIcon.entries.forEach { icon ->
                    val res = AppIconManager.iconRes(icon, theme, look)
                    val bitmap = remember(res) {
                        ContextCompat.getDrawable(context, res)!!.toBitmap(192, 192).asImageBitmap()
                    }
                    val selected = icon == value
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .selectable(selected = selected, role = Role.RadioButton) { onItemClick(icon) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = null,
                            modifier = Modifier
                                .size(56.dp)
                                .border(
                                    width = 2.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .padding(4.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Text(
                            text = stringResource(icon.titleRes),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        },
    )
}
