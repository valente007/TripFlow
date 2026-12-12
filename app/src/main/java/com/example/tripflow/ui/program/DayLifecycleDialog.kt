package com.example.tripflow.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.tripflow.R
import com.example.tripflow.domain.model.DayStatus
import com.example.tripflow.ui.theme.TripSpacing

internal enum class DayMenu { RUNNING, PAUSED, SWITCH }

@Composable
internal fun DayLifecycleDialog(
    menu: DayMenu?,
    previousTitle: String?,
    onDismiss: () -> Unit,
    onChange: (DayStatus) -> Unit,
    onSwitch: (DayStatus) -> Unit,
) {
    val cancel: @Composable () -> Unit = {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.entry_cancel)) }
    }
    when (menu) {
        DayMenu.RUNNING -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.day_in_progress)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Button(onClick = { onChange(DayStatus.PAUSED) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.program_pause_day))
                    }
                    OutlinedButton(onClick = { onChange(DayStatus.FINISHED) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.program_finish_day))
                    }
                }
            },
            confirmButton = cancel,
        )
        DayMenu.PAUSED -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.program_resume_day)) },
            text = { Text(stringResource(R.string.program_resume_day_message)) },
            confirmButton = {
                TextButton(onClick = { onChange(DayStatus.IN_PROGRESS) }) {
                    Text(stringResource(R.string.program_resume_day))
                }
            },
            dismissButton = cancel,
        )
        DayMenu.SWITCH -> if (previousTitle != null) AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.program_switch_day)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Text(stringResource(R.string.program_switch_day_message, previousTitle))
                    Button(onClick = { onSwitch(DayStatus.FINISHED) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.program_finish_previous_day))
                    }
                    OutlinedButton(onClick = { onSwitch(DayStatus.UPCOMING) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.program_reset_previous_day))
                    }
                }
            },
            confirmButton = cancel,
        )
        null -> Unit
    }
}
