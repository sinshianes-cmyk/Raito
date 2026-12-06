package raito.presentation.browse.extension

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import raito.data.extension.SandboxMigrator
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The confirmation, the progress and the summary of "Uninstall and migrate". The progress dialog stays
 * up for the whole run so the queue is visible, and it can be stopped between two extensions.
 */
@Composable
fun SandboxMigrationDialogs(
    confirming: Boolean,
    state: SandboxMigrator.State?,
    onConfirm: () -> Unit,
    onDismissConfirm: () -> Unit,
    onCancel: () -> Unit,
    onDismissResult: () -> Unit,
) {
    if (confirming && state == null) {
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            title = { Text(text = stringResource(MR.strings.ext_migrate_sandbox_title)) },
            text = { Text(text = stringResource(MR.strings.ext_migrate_sandbox_message)) },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissConfirm()
                        onConfirm()
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_ok))
                }
            },
        )
    }
    if (state == null) return

    if (!state.finished) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(text = stringResource(MR.strings.action_uninstall_and_migrate)) },
            text = {
                Column {
                    Text(
                        text = stringResource(
                            MR.strings.ext_migrate_sandbox_progress,
                            (state.done + 1).coerceAtMost(state.total.coerceAtLeast(1)),
                            state.total,
                        ),
                    )
                    state.current?.let { name ->
                        Text(
                            text = when (state.phase) {
                                SandboxMigrator.Phase.Uninstalling ->
                                    stringResource(MR.strings.ext_migrate_sandbox_uninstalling, name)
                                else -> stringResource(MR.strings.ext_migrate_sandbox_installing, name)
                            },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (state.total == 0) 0f else state.done.toFloat() / state.total
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onCancel) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismissResult,
            title = { Text(text = stringResource(MR.strings.ext_migrate_sandbox_done)) },
            text = {
                Column {
                    if (state.failed.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                MR.strings.ext_migrate_sandbox_failed,
                                state.failed.joinToString(),
                            ),
                        )
                    }
                    if (state.skipped.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                MR.strings.ext_migrate_sandbox_skipped,
                                state.skipped.joinToString(),
                            ),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissResult) {
                    Text(text = stringResource(MR.strings.action_ok))
                }
            },
        )
    }
}
