package com.example.tripflow.ui.program

import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.material3.Surface
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripDay
import com.example.tripflow.domain.model.DayDistance
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.tripflow.ui.theme.TripHero
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripSurfaceCard

@Composable
internal fun ProgramBanner(
    trip: Trip,
    days: List<TripDay>,
    day: TripDay?,
    onSelect: (TripDay) -> Unit,
    cover: ImageBitmap?,
    scrollState: LazyListState,
) {
    TripHero(trip.name, cover, trip.coverImage != null, scrollState) {
        val colors = MaterialTheme.colorScheme
        if (trip.demo) Text(stringResource(R.string.demo_program), style = MaterialTheme.typography.bodySmall)
        if (day != null) ProgramDaySelector(days, day, onSelect)
        if (days.isNotEmpty()) {
            val first = days.first().date.displayDate()
            val last = days.last().date.displayDate()
            Text(
                if (first == last) first else stringResource(R.string.program_date_range, first, last),
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ProgramDaySelector(days: List<TripDay>, day: TripDay, onSelect: (TripDay) -> Unit) {
    val index = days.indexOf(day)
    var choosing by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DayArrow(R.drawable.ic_day_previous, stringResource(R.string.previous_day), days.getOrNull(index - 1), onSelect)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (days.size > 1) {
                TextButton(
                    onClick = { choosing = true },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                ) { DayLabel(index, days.size, day) }
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    days.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.date.displayDate() + " · " + option.title) },
                            onClick = {
                                choosing = false
                                onSelect(option)
                            },
                        )
                    }
                }
            } else {
                DayLabel(index, days.size, day)
            }
        }
        DayArrow(R.drawable.ic_day_next, stringResource(R.string.next_day), days.getOrNull(index + 1), onSelect)
    }
}

@Composable
private fun DayArrow(@DrawableRes icon: Int, label: String, day: TripDay?, onSelect: (TripDay) -> Unit) {
    IconButton(
        onClick = { day?.let(onSelect) },
        modifier = Modifier.size(TripSpacing.touchTarget),
        enabled = day != null,
    ) {
        Icon(painterResource(icon), contentDescription = label)
    }
}

@Composable
private fun DayLabel(index: Int, total: Int, day: TripDay) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(TripSpacing.small, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.program_day, index + 1, total),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
        Text(day.date.displayDate(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun ProgramProgress(
    title: String?,
    completedSteps: Int,
    totalSteps: Int,
    completedRoutes: Int,
    totalRoutes: Int,
    skipped: Int,
    status: @Composable () -> Unit,
    details: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    TripSurfaceCard(
        Modifier.fillMaxWidth().border(1.dp, colors.outlineVariant, shape),
        shape = shape,
        containerColor = colors.surface,
        elevation = 0.dp,
    ) {
        Column(Modifier.padding(TripSpacing.medium), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
            status()
            if (title != null) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(TripSpacing.medium)) {
                if (totalSteps > 0) ProgressBar(
                    stringResource(R.string.program_steps_summary, completedSteps, totalSteps),
                    completedSteps.toFloat() / totalSteps, Modifier.weight(1f),
                )
                if (totalRoutes > 0) ProgressBar(
                    stringResource(R.string.program_routes_summary, completedRoutes, totalRoutes),
                    completedRoutes.toFloat() / totalRoutes, Modifier.weight(1f),
                )
            }
            Text(stringResource(R.string.skipped_count, skipped), color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
            details()
        }
    }
}

@Composable
internal fun ProgramDayStatus(
    label: Int, routeTitle: String?, @DrawableRes routeIcon: Int?, enabled: Boolean, onClick: () -> Unit,
) {
    val paused = label == R.string.program_day_paused
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        color = if (paused) colors.tertiaryContainer else colors.secondaryContainer,
        contentColor = if (paused) colors.onTertiaryContainer else colors.onSecondaryContainer,
        shape = RoundedCornerShape(8.dp),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (label == R.string.day_finished) {
                    Icon(painterResource(R.drawable.ic_info_check), null, Modifier.size(16.dp))
                } else {
                    Box(Modifier.size(8.dp).background(if (paused) colors.tertiary else colors.primary, RoundedCornerShape(50)))
                }
                Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
            }
            if (routeTitle != null && routeIcon != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(routeIcon), null, Modifier.size(16.dp))
                    Text(routeTitle, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
internal fun ProgramDayDistance(distance: DayDistance) {
    val total = distance.knownTotalMeters
    if (total != null) {
        Text(
            if (distance.unknownRoutes == 0) stringResource(R.string.day_distance, km(distance.creditedMeters), km(total))
            else stringResource(R.string.day_distance_counted, km(distance.creditedMeters)),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    if (distance.unknownRoutes > 0) {
        Text(
            pluralStringResource(R.plurals.day_routes_without_distance, distance.unknownRoutes, distance.unknownRoutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ProgressBar(label: String, fraction: Float, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
internal fun ProgramLaunchDay(enabled: Boolean, onLaunch: () -> Unit) {
    Button(
        onClick = onLaunch, enabled = enabled, shape = RoundedCornerShape(6.dp),
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.launch_day)) }
}

private fun String.displayDate(): String = split('-').reversed().joinToString("/")
