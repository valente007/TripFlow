package com.example.tripflow.ui.program

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.ProgramAction
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.ui.ProgressError
import com.example.tripflow.ui.TripFlowViewModel
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key

@Composable
fun ProgramScreen(viewModel: TripFlowViewModel) {
    val state by viewModel.program.collectAsState()
    val days = viewModel.days
    val day = state.day
    val index = days.indexOf(day)
    val entries = state.entries
    val enabled = !state.saving && !state.loading && state.error != ProgressError.LOAD
    var chooseDay by rememberSaveable { mutableStateOf(false) }

    key(day?.id) {
        LazyColumn(contentPadding = PaddingValues(20.dp)) {
            item {
                Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(viewModel.trip.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                    if (viewModel.trip.demo) Text(stringResource(R.string.demo_program))
                    if (day != null) {
                        Text(stringResource(R.string.program_day, index + 1, days.size))
                        Text(day.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                        Text(day.date.displayDate())
                        if (days.size > 1) {
                            FlowRow {
                                TextButton(onClick = { days.getOrNull(index - 1)?.let(viewModel::selectDay) }, enabled = index > 0) {
                                    Text(stringResource(R.string.previous_day))
                                }
                                TextButton(onClick = { days.getOrNull(index + 1)?.let(viewModel::selectDay) }, enabled = index < days.lastIndex) {
                                    Text(stringResource(R.string.next_day))
                                }
                            }
                            TextButton(onClick = { chooseDay = true }) { Text(stringResource(R.string.choose_day)) }
                            DropdownMenu(expanded = chooseDay, onDismissRequest = { chooseDay = false }) {
                                days.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.date.displayDate() + " · " + option.title) },
                                        onClick = {
                                            chooseDay = false
                                            viewModel.selectDay(option)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    when {
                        state.loading -> Text(stringResource(R.string.progress_loading))
                        state.error == ProgressError.LOAD -> {
                            Text(stringResource(R.string.progress_load_error))
                            TextButton(onClick = viewModel::reloadProgress) { Text(stringResource(R.string.retry)) }
                        }
                        state.error == ProgressError.SAVE -> Text(stringResource(R.string.progress_save_error))
                        state.saving -> Text(stringResource(R.string.progress_saving))
                    }
                    if (entries.isNotEmpty() && !state.loading && state.error != ProgressError.LOAD) {
                        val completed = entries.count { it.progress.status == ActivityStatus.COMPLETED }
                        val skipped = entries.count { it.progress.status == ActivityStatus.SKIPPED }
                        Text(stringResource(R.string.progress_count, completed, entries.size))
                        LinearProgressIndicator(
                            progress = { completed.toFloat() / entries.size },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(stringResource(R.string.skipped_count, skipped))
                    }
                }
            }
            if (!state.loading && state.error != ProgressError.LOAD) {
                if (entries.isEmpty()) item { Text(stringResource(R.string.no_activities)) }
                itemsIndexed(entries, key = { _, entry -> entry.activity.id }) { position, entry ->
                    TimelineActivity(
                        entry = entry,
                        first = position == 0,
                        last = position == entries.lastIndex,
                        enabled = enabled,
                        canMoveUp = entries.getOrNull(position - 1)?.activity?.fixed == false,
                        canMoveDown = entries.getOrNull(position + 1)?.activity?.fixed == false,
                        onAction = { viewModel.act(entry.activity.id, it) },
                    )
                }
                if (day != null) item {
                    TextButton(onClick = viewModel::addPause, enabled = enabled) { Text(stringResource(R.string.add_pause)) }
                }
            }
        }
    }
}

private fun String.displayDate(): String = split('-').reversed().joinToString("/")

@Composable
private fun TimelineActivity(
    entry: ProgramEntry,
    first: Boolean,
    last: Boolean,
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onAction: (ProgramAction) -> Unit,
) {
    val activity = entry.activity
    val status = entry.progress.status
    var expanded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val showDetails = expanded ?: (status == ActivityStatus.IN_PROGRESS)
    val colors = MaterialTheme.colorScheme
    val markerColor = if (status == ActivityStatus.UPCOMING || status == ActivityStatus.SKIPPED) colors.outline else colors.primary
    val lineColor = colors.outlineVariant
    Card(
        modifier = Modifier.fillMaxWidth().drawBehind {
            val marker = Offset(8.dp.toPx(), 24.dp.toPx())
            val stroke = 2.dp.toPx()
            if (!first) drawLine(lineColor, Offset(marker.x, 0f), marker, stroke)
            if (!last) drawLine(lineColor, marker, Offset(marker.x, size.height), stroke)
            drawCircle(markerColor, radius = 5.dp.toPx(), center = marker)
        }.padding(start = 24.dp, bottom = 12.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val start = entry.startTime
            val end = entry.endTime
            val time = when {
                start != null && end != null -> stringResource(R.string.time_range, start, end)
                start != null -> start
                end != null -> stringResource(R.string.end_time, end)
                else -> stringResource(R.string.no_time)
            }
            Text(time, style = MaterialTheme.typography.labelLarge)
            Text(
                if (entry.progress.addedPause) stringResource(R.string.added_pause) else activity.title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Text(stringResource(when (status) {
                ActivityStatus.UPCOMING -> R.string.status_upcoming
                ActivityStatus.IN_PROGRESS -> R.string.status_started
                ActivityStatus.PAUSED -> R.string.status_paused
                ActivityStatus.COMPLETED -> R.string.status_completed
                ActivityStatus.SKIPPED -> R.string.status_skipped
            }))
            if (activity.fixed) Text(stringResource(R.string.fixed_activity))
            TextButton(onClick = { expanded = !showDetails }) {
                Text(stringResource(if (showDetails) R.string.hide_details else R.string.show_details))
            }
            if (showDetails) {
                activity.description?.let { Text(it) }
                activity.location?.let { Text(it.name) }
                activity.actions.sortedByDescending { it.primary }.forEach { action ->
                    Text(stringResource(R.string.action_unavailable, action.label))
                }
                val mainAction = when (status) {
                    ActivityStatus.UPCOMING -> ProgramAction.START to R.string.start_activity
                    ActivityStatus.PAUSED -> ProgramAction.START to R.string.resume_activity
                    ActivityStatus.IN_PROGRESS -> ProgramAction.PAUSE to R.string.pause_activity
                    ActivityStatus.COMPLETED, ActivityStatus.SKIPPED -> ProgramAction.RESET to R.string.reset_activity
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = enabled, onClick = { onAction(mainAction.first) }) {
                        Text(stringResource(mainAction.second))
                    }
                    if (mainAction.first != ProgramAction.RESET) {
                        TextButton(enabled = enabled, onClick = { onAction(ProgramAction.FINISH) }) {
                            Text(stringResource(R.string.finish_activity))
                        }
                        TextButton(enabled = enabled, onClick = { onAction(ProgramAction.SKIP) }) {
                            Text(stringResource(R.string.skip_activity))
                        }
                    }
                }
                if (!activity.fixed) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canMoveUp) TextButton(enabled = enabled, onClick = { onAction(ProgramAction.UP) }) {
                            Text(stringResource(R.string.move_up))
                        }
                        if (canMoveDown) TextButton(enabled = enabled, onClick = { onAction(ProgramAction.DOWN) }) {
                            Text(stringResource(R.string.move_down))
                        }
                        if (entry.canShift(-15)) TextButton(enabled = enabled, onClick = { onAction(ProgramAction.EARLIER) }) {
                            Text(stringResource(R.string.shift_earlier))
                        }
                        if (entry.canShift(15)) TextButton(enabled = enabled, onClick = { onAction(ProgramAction.LATER) }) {
                            Text(stringResource(R.string.shift_later))
                        }
                    }
                }
            }
        }
    }
}
