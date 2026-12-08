package com.example.tripflow.ui.program

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.ActivityEdit
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.routeParents
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.ProgramAction
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.mapLabel
import com.example.tripflow.domain.model.overlaps
import com.example.tripflow.domain.model.program
import com.example.tripflow.ui.ProgressError
import com.example.tripflow.ui.TripActionButton
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.theme.TripPhoto
import com.example.tripflow.ui.theme.rememberTripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripSurfaceCard
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ProgramScreen(
    viewModel: TripFlowViewModel,
    onTripAction: (String, TripAction, TripLocation?) -> Unit,
    onWaypoint: suspend (String, String, String) -> Unit,
) {
    val state by viewModel.program.collectAsState()
    val library by viewModel.library.collectAsState()
    val days = state.trip.days.sortedBy { it.date }
    val day = state.day
    val entries = state.entries
    val parents = entries.routeParents()
    val roots = entries.filter { it.activity.id !in parents }
    val children = entries.filter { it.activity.id in parents }.groupBy { parents[it.activity.id] }
    val routeTitles = roots.filter { it.type == EntryType.ROUTE }.associate { it.activity.id to it.activity.title }
    val firstRoute = roots.firstOrNull { it.type == EntryType.ROUTE }
    val dayStarted = roots.any { it.type == EntryType.ROUTE && it.progress.status != ActivityStatus.UPCOMING }
    val enabled = !library.busy && !state.saving && !state.loading && state.error != ProgressError.LOAD

    val activeDay = state.activeDay
    val context = LocalContext.current
    var locationAllowed by remember { mutableStateOf(context.hasPreciseLocation()) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        locationAllowed = context.hasPreciseLocation()
    }
    val requestLocation = {
        locationAllowed = context.hasPreciseLocation()
        if (!locationAllowed) locationPermission.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
        ))
    }
    val trackingEntries = activeDay?.program(state.progress[activeDay.id].orEmpty()) ?: entries
    val tracking = rememberRoadTracking(
        state.trip.id, trackingEntries, activeDay != null && locationAllowed && !state.loading && !library.busy,
        viewModel::findTripFile, onWaypoint,
        recordVisits = { ids -> activeDay?.let { viewModel.recordVisits(state.trip.id, it.id, ids) } },
    ).takeIf { activeDay == null || activeDay.id == day?.id }

    val cover = rememberTripPhoto(state.trip.id, state.trip.coverImage, viewModel::findTripFile)
    key(state.trip.id, day?.id) {
        val preferences = remember(context) { context.getSharedPreferences("cycling", Context.MODE_PRIVATE) }
        var speed by remember { mutableStateOf(preferences.getInt("average_kmh", 18)) }
        var speedInput by rememberSaveable { mutableStateOf<String?>(null) }
        var confirmReset by rememberSaveable { mutableStateOf(false) }
        val cycle = state.trip.roadMode == RoadMode.CYCLING
        var launchedRoute by rememberSaveable { mutableStateOf<String?>(null) }
        var launchedAt by rememberSaveable { mutableStateOf(0L) }
        val startTracking = { id: String, promptPermission: Boolean ->
            launchedRoute = id
            launchedAt = System.currentTimeMillis()
            locationAllowed = context.hasPreciseLocation()
            if (promptPermission && !locationAllowed) requestLocation()
        }
        var newSlot by rememberSaveable { mutableStateOf<String?>(null) }
        val launchDay: (() -> Unit)? = if (state.roadTrip && firstRoute != null && !dayStarted) {
            {
                viewModel.act(firstRoute.activity.id, ProgramAction.START)
                startTracking(firstRoute.activity.id, true)
            }
        } else null
        LazyColumn(
            contentPadding = PaddingValues(
                start = TripSpacing.screen, end = TripSpacing.screen, bottom = TripSpacing.screen,
            ),
            verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
        ) {
            item {
                ProgramBanner(
                    state.trip, days, day, enabled, viewModel::selectDay, launchDay, cover,
                )
            }
            if (day != null) {
                val showDistance = state.roadTrip && firstRoute != null
                val thisDayActive = activeDay?.id == day.id
                if (thisDayActive || showDistance) item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(TripSpacing.medium),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (thisDayActive) {
                            Text(stringResource(R.string.day_in_progress), style = MaterialTheme.typography.labelLarge)
                        }
                        if (showDistance) {
                            val done = tracking?.done
                            val total = tracking?.total
                            val distanceLabel = if (done != null && total != null) {
                                stringResource(R.string.day_distance, km(done), km(total))
                            } else stringResource(R.string.distance_unavailable)
                            Text(distanceLabel, style = MaterialTheme.typography.bodyMedium)
                            if (cycle) {
                                TextButton(onClick = { speedInput = speed.toString() }) {
                                    Text(stringResource(R.string.cycling_speed_value, speed))
                                }
                            }
                        }
                    }
                }
                if (activeDay?.id == day.id && !locationAllowed) item {
                    TextButton(onClick = requestLocation, enabled = enabled) {
                        Text(stringResource(R.string.enable_route_location))
                    }
                }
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
                        val routes = entries.filter { it.type == EntryType.ROUTE }
                        val completedRoutes = routes.count { it.progress.status == ActivityStatus.COMPLETED }
                        val completedSteps = entries.count {
                            it.type != EntryType.ROUTE && it.progress.status == ActivityStatus.COMPLETED
                        }
                        val skipped = entries.count { it.progress.status == ActivityStatus.SKIPPED }
                        ProgramProgress(day?.title, completedSteps, entries.size - routes.size,
                            completedRoutes, routes.size, skipped)
                    }
                }
            }
            if (!state.loading && state.error != ProgressError.LOAD) {
                if (entries.isEmpty()) item { Text(stringResource(R.string.no_activities)) }
                itemsIndexed(roots, key = { _, entry -> entry.activity.id }) { position, root ->
                    val stops = children[root.activity.id].orEmpty()
                    var groupExpanded by rememberSaveable { mutableStateOf(true) }
                    val showStops = stops.isNotEmpty() && groupExpanded
                    val tile: @Composable (ProgramEntry, Boolean) -> Unit = { entry, nested ->
                        val id = entry.activity.id
                        val distance = tracking?.distances?.get(id)
                        val startEstimate = entry.activity.routeId != null && entry.activity.routeId == launchedRoute
                        val estimateDistance = distance ?: if (startEstimate) tracking?.routeOffsets?.get(id) else null
                        TimelineActivity(
                        entry = entry,
                        tripId = state.trip.id,
                        findFile = viewModel::findTripFile,
                        first = !nested && position == 0,
                        last = position == roots.lastIndex && if (nested) entry == stops.lastOrNull() else !showStops,
                        nested = nested,
                        lastStop = nested && entry == stops.lastOrNull(),
                        groupExpanded = groupExpanded.takeIf { !nested && stops.isNotEmpty() },
                        onToggleGroup = { groupExpanded = !groupExpanded },
                        enabled = enabled,
                        saving = state.saving,
                        saveError = state.error == ProgressError.SAVE,
                        editTypes = if (entry.progress.status == ActivityStatus.IN_PROGRESS || id in children) {
                            listOf(entry.type)
                        } else EntryType.entries.filter {
                            it != EntryType.WAYPOINT || (state.roadTrip && routeTitles.keys.any { routeId -> routeId != id })
                        },
                        editRoutes = routeTitles - id,
                        overlaps = !state.roadTrip && !nested && roots.overlaps(entry),
                        mode = state.trip.roadMode?.navigation,
                        distance = distance,
                        estimatedTime = estimateDistance?.takeIf { cycle }?.let {
                            val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
                                timeZone = TimeZone.getTimeZone(state.trip.timezone)
                            }
                            val estimateFrom = if (distance == null) launchedAt else System.currentTimeMillis()
                            clock.format(Date(estimateFrom + (it * 3600 / speed).toLong()))
                        },
                        onAction = {
                            viewModel.act(entry.activity.id, it)
                            if (entry.type == EntryType.ROUTE && it == ProgramAction.START) {
                                startTracking(entry.activity.id, false)
                            }
                        },
                        onEdit = { edit, saved -> viewModel.editActivity(entry.activity.id, edit, saved) },
                        onDelete = { viewModel.deleteActivity(entry.activity.id) },
                        onTripAction = { onTripAction(state.trip.id, it, entry.activity.location) },
                        )
                    }
                    Box(Modifier.fillMaxWidth()) {
                        if (showStops) TripSurfaceCard(
                            Modifier.matchParentSize()
                                .padding(start = TripSpacing.screen)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
                            containerColor = routeContainerColor(root.progress.status),
                        ) {}
                        Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.medium)) {
                            tile(root, false)
                            if (showStops) {
                                stops.forEach { child -> key(child.activity.id) { tile(child, true) } }
                            }
                        }
                    }
                }
                if (day != null) item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                        Button(onClick = { newSlot = "pause" }, enabled = enabled) { Text(stringResource(R.string.add_pause)) }
                        Button(onClick = { newSlot = "transfer" }, enabled = enabled) { Text(stringResource(R.string.add_transfer)) }
                    }
                }
                if (day != null) item {
                    TextButton(
                        enabled = enabled && entries.any { it.progress.status != ActivityStatus.UPCOMING },
                        onClick = { confirmReset = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.reset_day)) }
                }
            }
        }
        if (confirmReset) AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_day)) },
            text = { Text(stringResource(R.string.reset_day_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    viewModel.resetDay()
                    launchedRoute = null
                }) { Text(stringResource(R.string.reset_day)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.entry_cancel)) }
            },
        )
        speedInput?.let { input ->
            val value = input.toIntOrNull()?.takeIf { it in 1..80 }
            AlertDialog(
                onDismissRequest = { speedInput = null },
                title = { Text(stringResource(R.string.cycling_speed)) },
                text = { OutlinedTextField(input, { speedInput = it }, singleLine = true,
                    label = { Text(stringResource(R.string.speed_unit)) }) },
                confirmButton = {
                    TextButton(enabled = value != null, onClick = {
                        if (value != null) {
                            speed = value
                            preferences.edit().putInt("average_kmh", value).apply()
                            speedInput = null
                        }
                    }) { Text(stringResource(R.string.entry_save)) }
                },
                dismissButton = { TextButton(onClick = { speedInput = null }) { Text(stringResource(R.string.entry_cancel)) } },
            )
        }
        newSlot?.let { slot ->
            val transfer = slot == "transfer"
            ProgramEditor(
                initial = ActivityEdit(
                    stringResource(if (transfer) R.string.added_transfer else R.string.added_pause),
                    "", null, null, "",
                ),
                title = stringResource(if (transfer) R.string.add_transfer else R.string.add_pause),
                fixed = false,
                onDismiss = { newSlot = null },
                onSave = {
                    if (transfer) viewModel.addTransfer(it) else viewModel.addPause(it)
                    newSlot = null
                },
            )
        }
    }
}

private fun km(meters: Double): String = NumberFormat.getNumberInstance().apply {
    maximumFractionDigits = 1
}.format(meters / 1000)

@Composable
private fun TimelineActivity(
    entry: ProgramEntry,
    tripId: String,
    findFile: suspend (String, String) -> File?,
    first: Boolean,
    last: Boolean,
    nested: Boolean,
    lastStop: Boolean,
    groupExpanded: Boolean?,
    onToggleGroup: () -> Unit,
    enabled: Boolean,
    saving: Boolean,
    saveError: Boolean,
    editTypes: List<EntryType>,
    editRoutes: Map<String, String>,
    overlaps: Boolean,
    mode: NavigationMode?,
    distance: Double?,
    estimatedTime: String?,
    onAction: (ProgramAction) -> Unit,
    onEdit: (ActivityEdit, () -> Unit) -> Unit,
    onDelete: () -> Unit,
    onTripAction: (TripAction) -> Unit,
) {
    val activity = entry.activity
    val route = entry.type == EntryType.ROUTE
    val status = when {
        !route && entry.progress.status in listOf(ActivityStatus.IN_PROGRESS, ActivityStatus.PAUSED) ->
            ActivityStatus.UPCOMING
        else -> entry.progress.status
    }
    val visited = !route && status == ActivityStatus.COMPLETED
    val muted = visited || status == ActivityStatus.SKIPPED
    var expanded by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val showDetails = groupExpanded ?: expanded ?: (status == ActivityStatus.IN_PROGRESS)
    val toggleDetails = { if (groupExpanded != null) onToggleGroup() else expanded = !showDetails }
    val activityName = if (entry.progress.addedPause && activity.title.isBlank()) {
        stringResource(R.string.added_pause)
    } else activity.title
    val optionsLabel = stringResource(R.string.entry_options)
    val navigation = if (route) {
        activity.actions.firstOrNull { it.type == ActionType.NAVIGATION }?.copy(
            label = stringResource(R.string.entry_map),
        ) ?: activity.location?.let {
            TripAction(ActionType.NAVIGATION, stringResource(R.string.entry_map), mode = mode)
        }
    } else null
    val gpx = if (route) activity.actions.firstOrNull { it.type == ActionType.GPX_NAVIGATION } else null
    val routeActions = listOfNotNull(gpx, navigation)
    val canLaunch = route && (status == ActivityStatus.UPCOMING || status == ActivityStatus.PAUSED)
    val links = activity.actions.filter { action ->
        action.type == ActionType.DOCUMENT || action.type == ActionType.WEBSITE ||
            (action.type == ActionType.MESSAGE && action.url != null)
    }.sortedByDescending { it.primary }
    val shortcuts = activity.actions.filter {
        it.type in listOf(ActionType.PHONE, ActionType.MESSAGE, ActionType.COPY_ADDRESS,
            ActionType.RIDE_HAILING, ActionType.NEARBY_SEARCH) && it !in links
    }
    when (dialog) {
        "pause_nearby" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.pause_nearby)) },
            text = {
                Column {
                    listOf(R.string.pause_restaurant, R.string.pause_bakery, R.string.pause_supermarket).forEach { label ->
                        val category = stringResource(label)
                        TextButton(onClick = {
                            dialog = null
                            onTripAction(TripAction(ActionType.NEARBY_SEARCH, category, category = category))
                        }) { Text(category) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.trip_action_close)) }
            },
        )
        "route_navigation" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.entry_map)) },
            text = {
                Column {
                    routeActions.forEach { action ->
                        val label = if (action.type == ActionType.GPX_NAVIGATION) R.string.open_route_gpx
                        else R.string.route_to_destination
                        TextButton(onClick = {
                            dialog = null
                            onTripAction(action)
                        }) { Text(stringResource(label)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.trip_action_close)) }
            },
        )
        "links" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.useful_links)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    links.forEach { action ->
                        TextButton(onClick = {
                            dialog = null
                            onTripAction(action)
                        }) { Text(action.label) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.trip_action_close)) }
            },
        )
        "options" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(activityName) },
            text = {
                Column {
                    TextButton(onClick = { dialog = "edit" }) { Text(stringResource(R.string.entry_edit)) }
                    if (status != ActivityStatus.SKIPPED && status != ActivityStatus.COMPLETED) {
                        TextButton(onClick = {
                            dialog = null
                            onAction(ProgramAction.SKIP)
                        }) { Text(stringResource(R.string.skip_activity)) }
                    }
                    TextButton(onClick = { dialog = "delete" }) { Text(stringResource(R.string.entry_delete)) }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.entry_cancel)) }
            },
        )
        "edit" -> ProgramEditor(
            initial = ActivityEdit(
                activityName, entry.progress.edit?.comment.orEmpty(), entry.startTime, entry.endTime,
                activity.location?.mapLabel().orEmpty(),
                activity.copy(type = entry.type),
            ),
            title = stringResource(R.string.entry_edit),
            fixed = activity.fixed,
            types = editTypes,
            routes = editRoutes,
            saving = saving,
            saveError = saveError,
            onDismiss = { dialog = null },
            onSave = { edit -> onEdit(edit) { dialog = null } },
        )
        "delete" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.entry_delete_title)) },
            text = { Text(if (activity.fixed) stringResource(R.string.entry_delete_fixed) else activityName) },
            confirmButton = {
                TextButton(onClick = {
                    dialog = null
                    onDelete()
                }) { Text(stringResource(R.string.entry_delete)) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.entry_cancel)) } },
        )
    }
    val colors = MaterialTheme.colorScheme
    val badge = when (status) {
        ActivityStatus.UPCOMING -> Triple(R.string.status_upcoming, colors.surfaceVariant, colors.onSurfaceVariant)
        ActivityStatus.IN_PROGRESS -> Triple(R.string.status_started, colors.primary, colors.onPrimary)
        ActivityStatus.PAUSED -> Triple(R.string.status_paused, colors.tertiaryContainer, colors.onTertiaryContainer)
        ActivityStatus.COMPLETED -> if (visited) {
            val label = if (entry.type == EntryType.WAYPOINT) R.string.waypoint_visited else R.string.activity_done
            Triple(label, colors.surfaceContainerHighest, colors.onSurfaceVariant)
        } else Triple(R.string.status_completed, colors.primaryContainer, colors.onPrimaryContainer)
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
    val coastalHeader = route && !muted
    val inlinePhoto = nested && activity.image != null &&
        LocalConfiguration.current.screenWidthDp >= 360 && LocalDensity.current.fontScale <= 1.25f
    val tileTextColor = when {
        muted -> colors.onSurfaceVariant
        coastalHeader -> Color(0xFFFFF4DC)
        else -> colors.onSurface
    }
    TripSurfaceCard(
        modifier = Modifier.fillMaxWidth().drawBehind {
            val marker = Offset(8.dp.toPx(), 26.dp.toPx())
            val stroke = 2.dp.toPx()
            val gap = TripSpacing.medium.toPx() / 2
            if (!first) drawLine(lineColor, Offset(marker.x, -gap), marker, stroke)
            if (!last) drawLine(lineColor, marker, Offset(marker.x, size.height + gap), stroke)
            val radius = if (route) 6.dp.toPx() else 5.dp.toPx()
            val filled = status == ActivityStatus.COMPLETED || status == ActivityStatus.IN_PROGRESS
            if (entry.type == EntryType.WAYPOINT) {
                val diamond = Path().apply {
                    moveTo(marker.x, marker.y - radius)
                    lineTo(marker.x + radius, marker.y)
                    lineTo(marker.x, marker.y + radius)
                    lineTo(marker.x - radius, marker.y)
                    close()
                }
                drawPath(diamond, if (filled) markerColor else background)
                if (!filled) drawPath(diamond, markerColor, style = Stroke(stroke))
            } else {
                drawCircle(if (filled) markerColor else background, radius, marker)
                if (!filled) {
                    drawCircle(markerColor, radius, marker, style = Stroke(stroke))
                }
            }
            if (status == ActivityStatus.COMPLETED) {
                val joint = marker + Offset(-1.dp.toPx(), 2.dp.toPx())
                drawLine(tickColor, marker + Offset(-3.dp.toPx(), 0f), joint, 1.4.dp.toPx())
                drawLine(tickColor, joint, marker + Offset(3.dp.toPx(), -2.dp.toPx()), 1.4.dp.toPx())
            }
        }.padding(
            start = TripSpacing.screen + if (nested) TripSpacing.medium else 0.dp,
            end = if (nested) TripSpacing.small else 0.dp,
            bottom = if (lastStop) TripSpacing.small else 0.dp,
        ),
        containerColor = when {
            groupExpanded == true -> Color.Transparent
            muted -> colors.surfaceContainerHighest
            route -> routeContainerColor(status)
            status == ActivityStatus.IN_PROGRESS -> colors.primaryContainer
            else -> colors.surface
        },
        contentColor = tileTextColor,
        elevation = if (groupExpanded == true) 0.dp else 2.dp,
    ) {
        val tileContent: @Composable () -> Unit = {
            Column(
                Modifier.fillMaxWidth().combinedClickable(
                    onClick = toggleDetails,
                    onLongClick = if (enabled) ({ dialog = "options" }) else null,
                    onLongClickLabel = optionsLabel,
                ).padding(if (nested) TripSpacing.small else TripSpacing.card),
                verticalArrangement = Arrangement.spacedBy(TripSpacing.small),
            ) {
                val start = entry.startTime
                val end = entry.endTime
                val time = when {
                    start != null && end != null -> stringResource(R.string.time_range, start, end)
                    start != null -> start
                    end != null -> stringResource(R.string.end_time, end)
                    else -> stringResource(R.string.no_time)
                }
                val detailsLabel = stringResource(
                    when {
                        groupExpanded != null && showDetails -> R.string.hide_route_stops
                        groupExpanded != null -> R.string.show_route_stops
                        showDetails -> R.string.hide_activity_details
                        else -> R.string.show_activity_details
                    },
                    activityName,
                )
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                    if (inlinePhoto) {
                        TripPhoto(
                            tripId, activity.image, findFile,
                            Modifier.size(width = 64.dp, height = 60.dp).clip(MaterialTheme.shapes.small),
                            maxSide = 400,
                        )
                    }
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                            Box(
                                Modifier.size(32.dp).background(
                                    if (muted) colors.surfaceVariant else colors.secondaryContainer,
                                    CircleShape,
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(entry.activityIcon(mode)),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (muted) colors.onSurfaceVariant else colors.onSecondaryContainer,
                                )
                            }
                            Text(time, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        }
                        Text(
                            activityName,
                            Modifier.semantics { heading() },
                            color = tileTextColor,
                            textDecoration = if (muted) TextDecoration.LineThrough else null,
                            style = if (route) MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif)
                            else MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            when {
                                distance != null && status == ActivityStatus.UPCOMING ->
                                    stringResource(R.string.waypoint_distance, km(distance))
                                else -> stringResource(badge.first)
                            },
                            modifier = Modifier.background(badge.second, CircleShape)
                                .padding(horizontal = TripSpacing.small, vertical = 4.dp),
                            color = badge.third,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        if (estimatedTime != null && status == ActivityStatus.UPCOMING) {
                            Text(stringResource(R.string.waypoint_estimate, estimatedTime))
                        }
                    }
                    IconButton(onClick = toggleDetails, modifier = Modifier.size(TripSpacing.touchTarget)) {
                        Icon(
                            painterResource(R.drawable.ic_day_next),
                            contentDescription = detailsLabel,
                            modifier = Modifier.rotate(if (showDetails) -90f else 90f),
                        )
                    }
                }
                if (activity.fixed) Text(stringResource(R.string.fixed_activity), style = MaterialTheme.typography.bodyMedium)
                if (overlaps) {
                    Text(stringResource(R.string.entry_overlap), color = if (coastalHeader) Color(0xFFFFD8C9) else colors.error)
                }
                if (activity.image != null && !inlinePhoto) {
                    TripPhoto(
                        tripId, activity.image, findFile,
                        Modifier.size(width = 96.dp, height = 68.dp).clip(MaterialTheme.shapes.small),
                        maxSide = 400,
                    )
                }
                if (!route && activity.location != null) {
                    val map = TripAction(ActionType.MAP_POINT, stringResource(R.string.show_point_map))
                    TripActionButton(map, enabled) { onTripAction(map) }
                }
                if (entry.type == EntryType.PAUSE) {
                    TextButton(enabled = enabled, onClick = { dialog = "pause_nearby" }) {
                        Text(stringResource(R.string.pause_nearby))
                    }
                }
                if (canLaunch || routeActions.isNotEmpty()) {
                    Column {
                        if (canLaunch) {
                            Button(enabled = enabled, onClick = {
                                onAction(ProgramAction.START)
                                if (routeActions.isNotEmpty()) dialog = "route_navigation"
                            }) {
                                Text(stringResource(if (status == ActivityStatus.PAUSED) R.string.resume_activity else R.string.launch_route))
                            }
                        }
                        if (routeActions.isNotEmpty()) {
                            TextButton(enabled = enabled, onClick = { dialog = "route_navigation" }) {
                                Text(stringResource(R.string.entry_map))
                            }
                        }
                    }
                }
                if (showDetails) {
                    activity.description?.let { Text(it) }
                    entry.progress.edit?.comment?.takeIf(String::isNotBlank)?.let { Text(it) }
                    activity.location?.let { Text(it.name) }
                    activity.practicalInfo?.let { Text(it) }
                    activity.alertMeters?.let { Text(stringResource(R.string.waypoint_alert_distance, it)) }
                    if (links.isNotEmpty() || shortcuts.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                            if (links.isNotEmpty()) {
                                TextButton(enabled = enabled, onClick = { dialog = "links" }) {
                                    Text(stringResource(R.string.useful_links))
                                }
                            }
                            shortcuts.forEach { action -> TripActionButton(action, enabled) { onTripAction(action) } }
                        }
                    }
                    if (route && status == ActivityStatus.IN_PROGRESS) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = enabled, onClick = { onAction(ProgramAction.PAUSE) }) {
                                Text(stringResource(R.string.pause_activity))
                            }
                            TextButton(enabled = enabled, onClick = { onAction(ProgramAction.FINISH) }) {
                                Text(stringResource(R.string.finish_activity))
                            }
                        }
                    }
                    if (status == ActivityStatus.COMPLETED || status == ActivityStatus.SKIPPED) {
                        Button(enabled = enabled, onClick = { onAction(ProgramAction.RESET) }) {
                            Text(stringResource(R.string.reset_activity))
                        }
                    }
                }
            }
        }
        if (coastalHeader) {
            MaterialTheme(colorScheme = colors.copy(primary = tileTextColor, onPrimary = Color(0xFF16362E))) {
                tileContent()
            }
        } else tileContent()
    }
}

@Composable
private fun routeContainerColor(status: ActivityStatus): Color {
    val colors = MaterialTheme.colorScheme
    return when (status) {
        ActivityStatus.IN_PROGRESS -> Color(0xFF2C624D)
        ActivityStatus.SKIPPED -> colors.surfaceContainerHighest
        else -> Color(0xFF214D43)
    }
}

private fun ProgramEntry.activityIcon(mode: NavigationMode?): Int = when (type) {
    EntryType.WAYPOINT -> R.drawable.ic_activity_binoculars
    EntryType.ACTIVITY -> R.drawable.ic_activity_ferris_wheel
    EntryType.PAUSE -> R.drawable.ic_activity_pause
    EntryType.LODGING -> R.drawable.ic_activity_lodging
    EntryType.ROUTE -> when (activity.actions.firstOrNull { it.type == ActionType.NAVIGATION }?.mode ?: mode) {
        NavigationMode.CYCLING -> R.drawable.ic_activity_bike
        NavigationMode.MOTORCYCLE -> R.drawable.ic_activity_motorcycle
        NavigationMode.WALKING -> R.drawable.ic_activity_walk
        NavigationMode.TRANSIT -> R.drawable.ic_activity_transit
        NavigationMode.DRIVING -> R.drawable.ic_activity_ride
        null -> if (activity.actions.any { it.type == ActionType.GPX_NAVIGATION }) R.drawable.ic_activity_bike
            else R.drawable.ic_activity_ride
    }
}
