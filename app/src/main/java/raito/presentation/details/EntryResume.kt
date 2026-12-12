package raito.presentation.details

import tachiyomi.presentation.core.theme.themeDecor
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** What the details screen's primary action does; Drift draws it inside the page, not as a floating FAB. */
class EntryResume(val visible: Boolean, val isResume: Boolean, val onClick: () -> Unit)

val LocalEntryResume = compositionLocalOf<EntryResume?> { null }

/** Drift's primary action: the accent pill from its details sheet, full width, rounded by the roundness dial. */
@Composable
fun DriftContinueButton(resume: EntryResume, modifier: Modifier = Modifier) {
    // RK: Browse's primary pills are filled with the text colour (white on dark) and carry dark text
    val shape = androidx.compose.foundation.shape.CircleShape
    val fill = MaterialTheme.colorScheme.onSurface
    val ink = MaterialTheme.colorScheme.surface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .themeDecor("button") // RK
            .clip(shape)
            .background(fill)
            .clickable(onClick = resume.onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = MaterialSymbols.RoundedFilled.PlayArrow,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(if (resume.isResume) MR.strings.action_resume else MR.strings.action_start),
            style = MaterialTheme.typography.titleMedium,
            color = ink,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
