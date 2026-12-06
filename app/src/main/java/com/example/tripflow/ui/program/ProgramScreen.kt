package com.example.tripflow.ui.program

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.ProgramAction
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.ui.ProgressError
import com.example.tripflow.ui.TripActionButton
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.theme.TripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripSurfaceCard
import java.io.File

@Composable
fun ProgramScreen(viewModel: TripFlowViewModel, onTripAction: (String, TripAction, TripLocation?) -> Unit) {
    val state by viewModel.program.collectAsState()
    val library by viewModel.library.collectAsState()
    val days = state.trip.days.sortedBy { it.date }
    val day = state.day
    val entries = state.entries
    val enabled = !library.busy && !state.saving && !state.loading && state.error != ProgressError.LOAD

    key(state.trip.id, day?.id) {
        LazyColumn(
            contentPadding = PaddingValues(TripSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
        ) {
            item { ProgramBanner(state.trip, days, viewModel::findTripFile) }
            if (day != null) {
                item { ProgramDaySelector(days, day, viewModel::selectDay) }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    val showProgress = entries.isNotEmpty() && !state.loading && state.error != ProgressError.LOAD
                    if (!showProgress && day != null) {
                        Text(day.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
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
                    if (showProgress) {
                        val completed = entries.count { it.progress.status == ActivityStatus.COMPLETED }
                        val skipped = entries.count { it.progress.status == ActivityStatus.SKIPPED }
                        ProgramProgress(day?.title, completed, skipped, entries.size)
                    }
                }
            }
            if (!state.loading && state.error != ProgressError.LOAD) {
                if (entries.isEmpty()) item { Text(stringResource(R.string.no_activities)) }
                itemsIndexed(entries, key = { _, entry -> entry.activity.id }) { position, entry ->
                    TimelineActivity(
                        entry = entry,
                        tripId = state.trip.id,
                        findFile = viewModel::findTripFile,
                        first = position == 0,
                        last = position == entries.lastIndex,
                        enabled = enabled,
                        canMoveUp = entries.getOrNull(position - 1)?.activity?.fixed == false,
                        canMoveDown = entries.getOrNull(position + 1)?.activity?.fixed == false,
                        onAction = { viewModel.act(entry.activity.id, it) },
                        onTripAction = { onTripAction(state.trip.id, it, entry.activity.location) },
                    )
                }
                if (day != null) item {
                    Button(onClick = viewModel::addPause, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.add_pause)) }
                }
            }
        }
    }
}

@Composable
private fun TimelineActivity(
    entry: ProgramEntry,
    tripId: String,
    findFile: suspend (String, String) -> File?,
    first: Boolean,
    last: Boolean,
    enabled: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onAction: (ProgramAction) -> Unit,
    onTripAction: (TripAction) -> Unit,
) {
    val activity = entry.activity
    val status = entry.progress.status
    var expanded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val showDetails = expanded ?: (status == ActivityStatus.IN_PROGRESS)
    val colors = MaterialTheme.colorScheme
    val badge = when (status) {
        ActivityStatus.UPCOMING -> Triple(R.string.status_upcoming, colors.surfaceVariant, colors.onSurfaceVariant)
        ActivityStatus.IN_PROGRESS -> Triple(R.string.status_started, colors.primary, colors.onPrimary)
        ActivityStatus.PAUSED -> Triple(R.string.status_paused, colors.tertiaryContainer, colors.onTertiaryContainer)
        ActivityStatus.COMPLETED -> Triple(R.string.status_completed, colors.primaryContainer, colors.onPrimaryContainer)
        ActivityStatus.SKIPPED -> Triple(R.string.status_skipped, colors.surfaceContainer, colors.onSurfaceVariant)
    }
    val markerColor = when (status) {
        ActivityStatus.UPCOMING, ActivityStatus.SKIPPED -> colors.outline
        ActivityStatus.PAUSED -> colors.tertiary
        else -> colors.primary
    }
    val lineColor = colors.outlineVariant
    val background = colors.background
    val tickColor = colors.onPrimary
    TripSurfaceCard(
        modifier = Modifier.fillMaxWidth().drawBehind {
            val marker = Offset(8.dp.toPx(), 26.dp.toPx())
            val stroke = 2.dp.toPx()
            val gap = TripSpacing.medium.toPx() / 2
            if (!first) drawLine(lineColor, Offset(marker.x, -gap), marker, stroke)
            if (!last) drawLine(lineColor, marker, Offset(marker.x, size.height + gap), stroke)
            val radius = 6.dp.toPx()
            when (status) {
                ActivityStatus.COMPLETED -> {
                    drawCircle(markerColor, radius, marker)
                    val joint = marker + Offset(-1.dp.toPx(), 2.dp.toPx())
                    drawLine(tickColor, marker + Offset(-3.dp.toPx(), 0f), joint, 1.4.dp.toPx())
                    drawLine(tickColor, joint, marker + Offset(3.dp.toPx(), -2.dp.toPx()), 1.4.dp.toPx())
                }
                ActivityStatus.IN_PROGRESS -> drawCircle(markerColor, radius, marker)
                else -> {
                    drawCircle(background, radius, marker)
                    drawCircle(markerColor, radius, marker, style = Stroke(stroke))
                }
            }
        }.padding(start = TripSpacing.screen),
        containerColor = if (status == ActivityStatus.IN_PROGRESS) colors.primaryContainer else colors.surface,
    ) {
        Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
            val start = entry.startTime
            val end = entry.endTime
            val time = when {
                start != null && end != null -> stringResource(R.string.time_range, start, end)
                start != null -> start
                end != null -> stringResource(R.string.end_time, end)
                else -> stringResource(R.string.no_time)
            }
            val activityName = if (entry.progress.addedPause) stringResource(R.string.added_pause) else activity.title
            val detailsLabel = stringResource(
                if (showDetails) R.string.hide_activity_details else R.string.show_activity_details,
                activityName,
            )
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                        Box(
                            Modifier.size(32.dp).background(colors.secondaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(entry.activityIcon()),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = colors.onSecondaryContainer,
                            )
                        }
                        Text(time, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    }
                    Text(activityName, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(badge.first),
                        modifier = Modifier.background(badge.second, CircleShape)
                            .padding(horizontal = TripSpacing.small, vertical = 4.dp),
                        color = badge.third,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                IconButton(onClick = { expanded = !showDetails }, modifier = Modifier.size(TripSpacing.touchTarget)) {
                    Icon(
                        painterResource(R.drawable.ic_day_next),
                        contentDescription = detailsLabel,
                        modifier = Modifier.rotate(if (showDetails) -90f else 90f),
                    )
                }
            }
            if (activity.fixed) Text(stringResource(R.string.fixed_activity), style = MaterialTheme.typography.bodyMedium)
            if (activity.image != null) {
                TripPhoto(
                    tripId, activity.image, findFile,
                    Modifier.size(width = 96.dp, height = 68.dp).clip(MaterialTheme.shapes.small),
                    maxSide = 400,
                )
            }
            if (activity.actions.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    activity.actions.sortedByDescending { it.primary }.forEach { action ->
                        TripActionButton(action, enabled) { onTripAction(action) }
                    }
                }
            }
            if (showDetails) {
                activity.description?.let { Text(it) }
                activity.location?.let { Text(it.name) }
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

private fun ProgramEntry.activityIcon(): Int = when {
    progress.addedPause -> R.drawable.ic_activity_pause
    activity.actions.any { it.type == ActionType.GPX_NAVIGATION || it.mode == NavigationMode.CYCLING } -> R.drawable.ic_activity_bike
    activity.actions.any { it.type == ActionType.RIDE_HAILING || it.mode == NavigationMode.DRIVING } -> R.drawable.ic_activity_ride
    activity.actions.any { it.type == ActionType.DOCUMENT } || activity.fixed -> R.drawable.ic_activity_ticket
    activity.location != null -> R.drawable.ic_tab_nearby
    else -> R.drawable.ic_activity_visit
}
