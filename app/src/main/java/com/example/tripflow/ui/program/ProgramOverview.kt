package com.example.tripflow.ui.program

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripDay
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.tripflow.ui.theme.TripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripSurfaceCard

@Composable
internal fun ProgramBanner(
    trip: Trip,
    days: List<TripDay>,
    day: TripDay?,
    onSelect: (TripDay) -> Unit,
    cover: ImageBitmap?,
) {
    val colors = MaterialTheme.colorScheme
    val photoHeight = if (trip.coverImage == null) 150.dp else 202.dp
    Box(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val inset = TripSpacing.screen.roundToPx()
            val fullWidth = constraints.maxWidth + 2 * inset
            val content = measurable.measure(constraints.copy(minWidth = fullWidth, maxWidth = fullWidth))
            layout(constraints.maxWidth, content.height) { content.placeRelative(-inset, 0) }
        },
    ) {
        Box(Modifier.fillMaxWidth().height(photoHeight)) {
            TripPhoto(cover, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to Color(0x8C102E2B), 0.28f to Color.Transparent,
                0.51f to colors.background.copy(alpha = 0.18f),
                0.75f to colors.background.copy(alpha = 0.91f), 1f to colors.background,
            )))
            Text(
                stringResource(R.string.app_name),
                Modifier.padding(start = TripSpacing.screen, top = TripSpacing.medium),
                color = Color(0xFFFFF4DC),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(
                start = TripSpacing.screen, end = TripSpacing.screen, top = photoHeight - 50.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                trip.name, Modifier.fillMaxWidth().semantics { heading() },
                color = colors.onBackground,
                style = MaterialTheme.typography.headlineLarge.copy(fontStyle = FontStyle.Italic),
            )
            HorizontalDivider(color = colors.outlineVariant)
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
