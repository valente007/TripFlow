package com.example.tripflow.ui.info

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.tripflow.R
import com.example.tripflow.domain.model.Trip
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TripDatesButton(
    trip: Trip,
    busy: Boolean,
    saveError: Boolean,
    onSave: (String, LocalDate, Boolean, () -> Unit) -> Unit,
) {
    var open by rememberSaveable(trip.id) { mutableStateOf(false) }
    var dayId by rememberSaveable(trip.id) { mutableStateOf<String?>(null) }
    var proposedDate by rememberSaveable(trip.id) { mutableStateOf<Long?>(null) }
    val day = trip.days.firstOrNull { it.id == dayId }
    val pending = proposedDate

    InformationLink(R.drawable.ic_tab_program, stringResource(R.string.trip_edit_dates)) { open = true }
    if (!open) return
    if (day == null) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.trip_edit_dates)) },
            text = {
                if (trip.days.isEmpty()) Text(stringResource(R.string.info_no_days))
                else LazyColumn {
                    items(trip.days, key = { it.id }) { scheduled ->
                        val label = LocalDate.parse(scheduled.date).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                        InformationLink(R.drawable.ic_tab_program, "$label · ${scheduled.title}") {
                            dayId = scheduled.id
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.trip_action_close)) } },
        )
        return
    }
    val initial = LocalDate.parse(day.date).toEpochDay() * MILLIS_PER_DAY
    val hasFollowing = trip.days.lastOrNull()?.id != day.id
    if (pending == null) {
        key(day.id, initial) {
            val picker = rememberDatePickerState(initialSelectedDateMillis = initial, initialDisplayedMonthMillis = initial)
            DatePickerDialog(
                onDismissRequest = { dayId = null },
                confirmButton = {
                    Row {
                        val selected = picker.selectedDateMillis
                        if (selected != null && selected != initial) {
                            TextButton(
                                onClick = {
                                    if (hasFollowing) proposedDate = selected
                                    else onSave(day.id, LocalDate.ofEpochDay(selected / MILLIS_PER_DAY), false) { dayId = null }
                                },
                                enabled = !busy,
                            ) {
                                Text(stringResource(R.string.trip_validate_date))
                            }
                        }
                        TextButton(onClick = { dayId = null }) { Text(stringResource(R.string.entry_cancel)) }
                    }
                },
            ) {
                androidx.compose.foundation.layout.Column {
                    DatePicker(state = picker)
                    if (saveError) Text(stringResource(R.string.progress_save_error))
                }
            }
        }
        return
    }
    val newDate = LocalDate.ofEpochDay(pending / MILLIS_PER_DAY)
    val commit: (Boolean) -> Unit = { following ->
        onSave(day.id, newDate, following) {
            proposedDate = null
            dayId = null
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) proposedDate = null },
        title = { Text(stringResource(R.string.trip_shift_following)) },
        text = {
            Text(stringResource(if (saveError) R.string.progress_save_error
                else R.string.trip_shift_following_help))
        },
        confirmButton = {
            TextButton(onClick = { commit(true) }, enabled = !busy) {
                Text(stringResource(R.string.trip_shift_yes))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { proposedDate = null }, enabled = !busy) { Text(stringResource(R.string.entry_cancel)) }
                TextButton(onClick = { commit(false) }, enabled = !busy) {
                    Text(stringResource(R.string.trip_shift_no))
                }
            }
        },
    )
}

private const val MILLIS_PER_DAY = 86_400_000L
