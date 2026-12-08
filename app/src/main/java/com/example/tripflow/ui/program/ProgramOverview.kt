package com.example.tripflow.ui.program

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.layout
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
import androidx.compose.foundation.shape.CircleShape
import com.example.tripflow.ui.theme.TripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripSurfaceCard

@Composable
internal fun ProgramBanner(
    trip: Trip,
    days: List<TripDay>,
    day: TripDay?,
    enabled: Boolean,
    onSelect: (TripDay) -> Unit,
    onLaunch: (() -> Unit)?,
    cover: ImageBitmap?,
) {
    val ink = Color(0xFF102E2B)
    val ivory = Color(0xFFFFF4DC)
    val paper = MaterialTheme.colorScheme.background
    Box(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val inset = TripSpacing.screen.roundToPx()
            val fullWidth = constraints.maxWidth + 2 * inset
            val content = measurable.measure(constraints.copy(minWidth = fullWidth, maxWidth = fullWidth))
            layout(constraints.maxWidth, content.height) { content.placeRelative(-inset, 0) }
        }.heightIn(min = if (trip.coverImage == null) 208.dp else 278.dp),
    ) {
        TripPhoto(cover, Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    0f to ink.copy(alpha = 0.18f),
                    0.42f to ink.copy(alpha = 0.78f),
                    0.84f to ink.copy(alpha = 0.91f),
                    1f to paper,
                ),
            ),
        )
        CompositionLocalProvider(LocalContentColor provides ivory) {
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .padding(start = TripSpacing.screen, end = TripSpacing.screen, top = 60.dp, bottom = TripSpacing.card),
                verticalArrangement = Arrangement.spacedBy(TripSpacing.small),
            ) {
                Text(trip.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                if (trip.demo) Text(stringResource(R.string.demo_program))
                if (days.isNotEmpty()) {
                    val first = days.first().date.displayDate()
                    val last = days.last().date.displayDate()
                    Text(if (first == last) first else stringResource(R.string.program_date_range, first, last))
                }
                if (day != null) ProgramDaySelector(days, day, onSelect)
                onLaunch?.let { launch ->
                    Button(
                        onClick = launch,
                        enabled = enabled,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF245744), contentColor = ivory),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.launch_day)) }
                }
            }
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
                        containerColor = Color(0xFFFFF4DC),
                        contentColor = Color(0xFF16362E),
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
internal fun ProgramProgress(
    title: String?,
    completedSteps: Int,
    totalSteps: Int,
    completedRoutes: Int,
    totalRoutes: Int,
    skipped: Int,
) {
    TripSurfaceCard(Modifier.fillMaxWidth(), elevation = 0.dp) {
        Row(
            Modifier.padding(horizontal = TripSpacing.medium, vertical = TripSpacing.small),
            horizontalArrangement = Arrangement.spacedBy(TripSpacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.clearAndSetSemantics {}) {
                val count = if (totalSteps > 0) completedSteps else completedRoutes
                val total = if (totalSteps > 0) totalSteps else totalRoutes
                CircularProgressIndicator(progress = { count.toFloat() / total }, modifier = Modifier.size(44.dp), strokeWidth = 3.dp)
                Text(
                    stringResource(R.string.program_progress_percent, count.toLong() * 100 / total),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (title != null) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
                }
                if (totalSteps > 0) Text(
                    stringResource(R.string.progress_steps, completedSteps, totalSteps),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (totalRoutes > 0) Text(
                    stringResource(R.string.progress_routes, completedRoutes, totalRoutes),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(stringResource(R.string.skipped_count, skipped), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun String.displayDate(): String = split('-').reversed().joinToString("/")
