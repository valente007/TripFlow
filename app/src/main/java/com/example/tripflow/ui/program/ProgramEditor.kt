package com.example.tripflow.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActivityEdit
import com.example.tripflow.ui.theme.TripSpacing

@Composable
internal fun ProgramEditor(
    initial: ActivityEdit,
    title: String,
    fixed: Boolean,
    onDismiss: () -> Unit,
    onSave: (ActivityEdit) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial.title) }
    var comment by rememberSaveable { mutableStateOf(initial.comment) }
    var start by rememberSaveable { mutableStateOf(initial.startTime.orEmpty()) }
    var end by rememberSaveable { mutableStateOf(initial.endTime.orEmpty()) }
    var place by rememberSaveable { mutableStateOf(initial.place) }
    val edit = ActivityEdit(
        name.trim(), comment.trim(), start.trim().ifEmpty { null }, end.trim().ifEmpty { null }, place.trim(),
    )
    val changesFixedTime = fixed && (edit.startTime != initial.startTime || edit.endTime != initial.endTime)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TripSpacing.small),
            ) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_name)) }, singleLine = true)
                OutlinedTextField(start, { start = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_start)) }, singleLine = true)
                OutlinedTextField(end, { end = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_end)) }, singleLine = true)
                OutlinedTextField(place, { place = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_place)) }, singleLine = true)
                OutlinedTextField(comment, { comment = it }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.entry_comment)) }, minLines = 2)
                if (!edit.isValid()) Text(stringResource(R.string.entry_invalid))
                if (changesFixedTime) Text(stringResource(R.string.entry_fixed_change))
            }
        },
        confirmButton = {
            TextButton(enabled = edit.isValid(), onClick = { onSave(edit) }) {
                Text(stringResource(if (changesFixedTime) R.string.entry_confirm_time else R.string.entry_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.entry_cancel)) } },
    )
}
