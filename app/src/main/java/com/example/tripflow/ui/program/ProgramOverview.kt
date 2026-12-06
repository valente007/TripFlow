package com.example.tripflow.ui.program

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripDay
import com.example.tripflow.ui.theme.TripHero
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripSurfaceCard
import java.io.File

@Composable
internal fun ProgramBanner(
    trip: Trip,
    days: List<TripDay>,
    findFile: suspend (String, String) -> File?,
) {
    TripHero(trip.id, trip.coverImage, findFile, trip.name, minHeight = 192.dp) {
        if (trip.demo) Text(stringResource(R.string.demo_program))
        if (days.isNotEmpty()) {
            val first = days.first().date.displayDate()
            val last = days.last().date.displayDate()
            Text(if (first == last) first else stringResource(R.string.program_date_range, first, last))
        }
    }
}

@Composable
internal fun ProgramDaySelector(days: List<TripDay>, day: TripDay, onSelect: (TripDay) -> Unit) {
    val index = days.indexOf(day)
    var choosing by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        DayArrow(R.drawable.ic_day_previous, stringResource(R.string.previous_day), days.getOrNull(index - 1), onSelect)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (days.size > 1) {
                TextButton(onClick = { choosing = true }) { DayLabel(index, days.size, day) }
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
    FilledTonalIconButton(
        onClick = { day?.let(onSelect) },
        modifier = Modifier.size(TripSpacing.touchTarget),
        enabled = day != null,
    ) {
        Icon(painterResource(icon), contentDescription = label)
    }
}

@Composable
private fun DayLabel(index: Int, total: Int, day: TripDay) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.program_day, index + 1, total),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(day.date.displayDate(), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun ProgramProgress(title: String?, completed: Int, skipped: Int, total: Int) {
    val fraction = completed.toFloat() / total
    TripSurfaceCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(TripSpacing.card),
            horizontalArrangement = Arrangement.spacedBy(TripSpacing.card),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.clearAndSetSemantics {}) {
                CircularProgressIndicator(progress = { fraction }, modifier = Modifier.size(64.dp), strokeWidth = 5.dp)
                Text(
                    stringResource(R.string.program_progress_percent, completed.toLong() * 100 / total),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (title != null) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                }
                Text(stringResource(R.string.progress_count, completed, total))
                Text(stringResource(R.string.skipped_count, skipped), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun String.displayDate(): String = split('-').reversed().joinToString("/")
