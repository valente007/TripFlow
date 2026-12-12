package com.example.tripflow.ui.info

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.selection.SelectionContainer
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.EntryType
import java.io.File
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.program
import com.example.tripflow.ui.ProgramState
import com.example.tripflow.ui.TripActionButton
import com.example.tripflow.ui.program.editorLabel
import com.example.tripflow.ui.theme.TripHero
import com.example.tripflow.ui.theme.TripOutlinedCard
import com.example.tripflow.ui.theme.TripSpacing

private data class TileResource(val title: String, val date: String, val action: TripAction, val location: TripLocation?)

@Composable
internal fun InformationScreen(
    state: ProgramState,
    cover: ImageBitmap?,
    findFile: suspend (String, String) -> File?,
    onTripAction: (String, TripAction, TripLocation?) -> Unit,
) {
    val trip = state.trip
    var openDay by rememberSaveable(trip.id) { mutableStateOf<String?>(null) }
    val days = remember(trip, state.progress) {
        trip.days.sortedBy { it.date }.associateWith { it.program(state.progress[it.id].orEmpty()) }
    }
    val listState = rememberLazyListState()
    val summaryDay = days.keys.firstOrNull { it.id == openDay }
    if (summaryDay != null) {
        BackHandler { openDay = null }
        val entries = days.getValue(summaryDay)
        val routes = entries.filter { it.type == EntryType.ROUTE }
        SelectionContainer {
            LazyColumn(
                contentPadding = PaddingValues(TripSpacing.screen),
                verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
            ) {
                item {
                    TextButton(onClick = { openDay = null }) { Text(stringResource(R.string.info_back_to_list)) }
                    Text(summaryDay.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                    Text(summaryDay.date.displayDate(), style = MaterialTheme.typography.titleMedium)
                }
                if (routes.isNotEmpty()) item {
                    DayRoutePreview(trip.id, stringResource(R.string.info_day_route_overview), routes, findFile)
                }
                if (entries.isEmpty()) item { Text(stringResource(R.string.no_activities)) }
                itemsIndexed(entries, key = { _, entry -> entry.activity.id }) { _, entry ->
                    SummaryEntry(entry)
                }
            }
        }
        return
    }
    val resources = remember(days) {
        days.flatMap { (day, entries) ->
            entries.flatMap { entry ->
                entry.activity.actions.map { action ->
                    TileResource(entry.activity.title, day.date.displayDate(), action, entry.activity.location)
                }
            }
        }
    }
    val tracks = resources.filter { it.action.type == ActionType.GPX_NAVIGATION }
    val links = resources.filter { it.action.type == ActionType.DOCUMENT || it.action.url != null }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = TripSpacing.screen, end = TripSpacing.screen, bottom = TripSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
    ) {
        item {
            TripHero(
                stringResource(R.string.tab_information),
                cover,
                trip.coverImage != null,
                listState,
            )
        }
        val previewDay = state.activeDay ?: state.day
        val previewRoutes = days[previewDay].orEmpty().filter { it.type == EntryType.ROUTE }
        if (previewDay != null && previewRoutes.isNotEmpty()) item {
            InformationHeading(R.string.info_day_route_overview)
            DayRoutePreview(trip.id, previewDay.title, previewRoutes, findFile)
        }
        item { InformationHeading(R.string.info_day_summaries) }
        if (days.isEmpty()) item { Text(stringResource(R.string.info_no_days)) }
        for (day in days.keys) {
            item(key = "summary-${day.id}") {
                TripOutlinedCard(Modifier.fillMaxWidth()) {
                    InformationLink(
                        R.drawable.ic_info_document,
                        stringResource(R.string.info_summary_label, day.date.displayDate(), day.title),
                    ) { openDay = day.id }
                }
            }
        }
        item { InformationHeading(R.string.info_gpx_list) }
        if (tracks.isEmpty()) item { Text(stringResource(R.string.info_no_gpx)) }
        itemsIndexed(tracks) { _, resource ->
            ResourceCard(
                resource,
                preview = { GpxPreview(trip.id, resource.action.file, findFile) },
            ) { onTripAction(trip.id, resource.action, resource.location) }
        }
        item { InformationHeading(R.string.info_tile_links) }
        if (links.isEmpty()) item { Text(stringResource(R.string.info_no_tile_links)) }
        itemsIndexed(links) { _, resource ->
            ResourceCard(resource) { onTripAction(trip.id, resource.action, resource.location) }
        }
        if (trip.information.isNotEmpty()) item { InformationHeading(R.string.info_extra_trip_details) }
        itemsIndexed(trip.information) { _, entry ->
            TripOutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(TripSpacing.card), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium)
                    Text(entry.text)
                    entry.actions.sortedByDescending { it.primary }.forEach { action ->
                        TripActionButton(action, enabled = !state.loading) { onTripAction(trip.id, action, null) }
                    }
                }
            }
        }
    }


}

@Composable
private fun InformationHeading(label: Int) {
    Text(stringResource(label), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
}

@Composable
private fun ResourceCard(
    resource: TileResource,
    preview: (@Composable () -> Unit)? = null,
    onOpen: () -> Unit,
) {
    TripOutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TripSpacing.medium), verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
            Text(resource.title, style = MaterialTheme.typography.titleMedium)
            Text(resource.date, style = MaterialTheme.typography.bodySmall)
            preview?.invoke()
            TripActionButton(resource.action, enabled = true, onClick = onOpen)
        }
    }
}

@Composable
private fun SummaryEntry(entry: ProgramEntry) {
    val activity = entry.activity
    val start = entry.startTime
    val end = entry.endTime
    Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
        HorizontalDivider()
        val time = when {
            start != null && end != null -> stringResource(R.string.time_range, start, end)
            start != null -> start
            end != null -> stringResource(R.string.end_time, end)
            else -> null
        }
        val type = stringResource(entry.type.editorLabel())
        Text(if (time == null) type else "$type · $time", style = MaterialTheme.typography.labelLarge)
        val title = if (activity.title.isBlank() && entry.progress.addedPause) stringResource(R.string.added_pause) else activity.title
        Text(title, style = MaterialTheme.typography.titleMedium)
        listOfNotNull(activity.departure?.name, activity.location?.name, activity.description,
            activity.practicalInfo, entry.progress.edit?.comment?.takeIf(String::isNotBlank))
            .distinct().forEach { Text(it) }
    }
}

private fun String.displayDate(): String = split('-').reversed().joinToString("/")
