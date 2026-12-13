package com.example.tripflow.ui.program

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import com.example.tripflow.R
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.ActivityEdit
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.routeParents
import com.example.tripflow.domain.model.DayStatus
import com.example.tripflow.domain.model.dayDistance
import com.example.tripflow.domain.model.usesGpsTracking
import com.example.tripflow.domain.model.NavigationMode
import com.example.tripflow.domain.model.ProgramAction
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.TripAction
import com.example.tripflow.domain.model.TripActivity
import com.example.tripflow.domain.model.TransferMode
import com.example.tripflow.domain.model.TileDirection
import com.example.tripflow.domain.model.moveTile
import com.example.tripflow.domain.model.ReminderSettings
import com.example.tripflow.domain.model.routeRoadMode
import com.example.tripflow.domain.model.waypointRadius
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.mapLabel
import com.example.tripflow.domain.model.overlaps
import com.example.tripflow.domain.model.program
import com.example.tripflow.ui.ProgressError
import com.example.tripflow.ui.TripActionButton
import com.example.tripflow.ui.TripFlowViewModel
import com.example.tripflow.ui.theme.TripPhoto
import com.example.tripflow.ui.theme.TripSpacing
import com.example.tripflow.ui.theme.TripSurfaceCard
import com.example.tripflow.ui.info.RoutePreview
import java.io.File
import java.text.NumberFormat

@Composable
internal fun ProgramScreen(
    viewModel: TripFlowViewModel,
    cover: ImageBitmap?,
    onTripAction: (String, TripAction, TripLocation?) -> Unit,
    locationAllowed: Boolean,
    refreshLocationPermission: () -> Unit,
    tracking: RoadTracking?,
    reminderSettings: ReminderSettings,
    automaticTracking: Boolean,
    onAutomaticTrackingChange: (Boolean) -> Unit,
    onManualTracking: () -> Unit,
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
    val routes = roots.filter { it.type == EntryType.ROUTE }
    val trackedRoutes = routes.filter { it.activity.usesGpsTracking(state.trip.type) }
    val activeRoute = routes.firstOrNull { it.progress.status == ActivityStatus.IN_PROGRESS }
    val dayDistance = tracking?.dayDistance ?: run {
        val traces = rememberRouteTraces(state.trip.id, trackedRoutes, viewModel::findTripFile)
        trackedRoutes.dayDistance(traces.mapValues { it.value.length })
    }
    val dayStatus = day?.let(state::dayStatus) ?: DayStatus.UPCOMING
    val otherOpenDay = state.openDay?.takeIf { it.id != day?.id }
    val allowRouteStart = otherOpenDay == null && dayStatus !in listOf(DayStatus.PAUSED, DayStatus.FINISHED)
    val enabled = !library.busy && !state.saving && !state.loading && state.error != ProgressError.LOAD

    val context = LocalContext.current

    var manualAfterPermission by remember(state.trip.id, day?.id) { mutableStateOf(false) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshLocationPermission()
        if (manualAfterPermission && !automaticTracking && context.hasPreciseLocation()) onManualTracking()
        manualAfterPermission = false
    }
    val requestLocation = {
        refreshLocationPermission()
        if (!context.hasPreciseLocation()) locationPermission.launch(arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
        ))
    }
    val dayIndex = days.indexOf(day)
    var previousDayIndex by remember(state.trip.id) { mutableIntStateOf(dayIndex) }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val slide = remember(state.trip.id, day?.id) {
        val offset = if (dayIndex < 0 || previousDayIndex < 0) 0 else dayIndex.compareTo(previousDayIndex)
        Animatable((offset * direction).toFloat())
    }
    SideEffect { previousDayIndex = dayIndex }
    LaunchedEffect(slide) {
        if (slide.value != 0f) {
            slide.animateTo(0f, tween(durationMillis = 210, easing = CubicBezierEasing(.2f, .7f, .25f, 1f)))
        }
    }
    key(state.trip.id, day?.id) {
        var confirmReset by rememberSaveable { mutableStateOf(false) }
        val startTracking = { promptPermission: Boolean ->
            refreshLocationPermission()
            if (promptPermission && automaticTracking && !locationAllowed) requestLocation()
        }
        var editingDay by rememberSaveable { mutableStateOf(false) }
        var selectedTile by rememberSaveable { mutableStateOf<String?>(null) }
        var addingTile by rememberSaveable { mutableStateOf(false) }
        val selectTile: (String) -> Unit = { id -> selectedTile = id.takeUnless { it == selectedTile } }
        val moveTile: (TileDirection) -> Unit = { direction ->
            selectedTile?.let { viewModel.moveTile(it, direction) }
        }
        val canMoveUp = editingDay && selectedTile?.let { entries.moveTile(it, TileDirection.UP) != null } == true
        val canMoveDown = editingDay && selectedTile?.let { entries.moveTile(it, TileDirection.DOWN) != null } == true
        var showDayNavigation by rememberSaveable { mutableStateOf(false) }
        var dayMenu by rememberSaveable { mutableStateOf<DayMenu?>(null) }
        val firstTileRoute = roots.firstOrNull { it.progress.status != ActivityStatus.SKIPPED }
            ?.takeIf { it.type == EntryType.ROUTE }
        val dayRouteActions = firstTileRoute?.let {
            routeNavigationActions(it.activity, it.activity.routeRoadMode(state.trip.roadMode)?.navigation)
        }.orEmpty()
        val launchDay: (Pair<String, DayStatus>?) -> Unit = { previous ->
            viewModel.startDay(previous) {
                if (firstTileRoute != null) {
                    if (firstTileRoute.activity.usesGpsTracking(state.trip.type)) startTracking(dayRouteActions.isEmpty())
                    showDayNavigation = dayRouteActions.isNotEmpty()
                }
            }
        }
        val showDayAction: () -> Unit = {
            when (dayStatus) {
                DayStatus.UPCOMING -> if (otherOpenDay == null) launchDay(null) else dayMenu = DayMenu.SWITCH
                DayStatus.IN_PROGRESS -> dayMenu = DayMenu.RUNNING
                DayStatus.PAUSED -> dayMenu = DayMenu.PAUSED
                DayStatus.FINISHED -> Unit
            }
        }
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = TripSpacing.screen, end = TripSpacing.screen, bottom = TripSpacing.screen,
            ),
            verticalArrangement = Arrangement.spacedBy(TripSpacing.medium),
        ) {
            item {
                ProgramBanner(
                    state.trip, days, day, viewModel::selectDay, cover, listState,
                )
            }
            val recapDetails: @Composable () -> Unit = {
                if (day != null) {
                    if (trackedRoutes.isNotEmpty()) {
                        ProgramDayDistance(dayDistance)
                        ProgramGpsControls(
                            automaticTracking, locationAllowed, tracking, enabled,
                            onAutomaticTrackingChange,
                            requestLocation,
                            dayPaused = dayStatus == DayStatus.PAUSED,
                            onCalculate = {
                                if (locationAllowed) onManualTracking() else {
                                    manualAfterPermission = true
                                    requestLocation()
                                }
                            },
                        )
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

                        val completedRoutes = routes.count { it.progress.status == ActivityStatus.COMPLETED }
                        val completedSteps = entries.count {
                            it.type != EntryType.ROUTE && it.progress.status == ActivityStatus.COMPLETED
                        }
                        val skipped = entries.count { it.progress.status == ActivityStatus.SKIPPED }
                        ProgramProgress(
                            day?.title, completedSteps, entries.size - routes.size,
                            completedRoutes, routes.size, skipped,
                            status = {
                                if (dayStatus == DayStatus.UPCOMING) {
                                    ProgramLaunchDay(enabled && !editingDay, showDayAction)
                                } else {
                                    val statusLabel = when (dayStatus) {
                                        DayStatus.PAUSED -> R.string.program_day_paused
                                        DayStatus.FINISHED -> R.string.day_finished
                                        else -> R.string.day_in_progress
                                    }
                                    ProgramDayStatus(
                                        statusLabel,
                                        activeRoute?.activity?.title,
                                        activeRoute?.let { it.activityIcon(it.activity.routeRoadMode(state.trip.roadMode)?.navigation) },
                                        enabled && !editingDay && dayStatus != DayStatus.FINISHED,
                                        showDayAction,
                                    )
                                }
                            },
                            details = recapDetails,
                        )
                    }
                }
            }
            if (!state.loading && state.error != ProgressError.LOAD) {
                if (entries.isEmpty()) item { Text(stringResource(R.string.no_activities)) }
                itemsIndexed(roots, key = { _, entry -> entry.activity.id }) { position, root ->
                    val stops = children[root.activity.id].orEmpty()
                    if (editingDay) {
                        EditableDayGroup(
                            root, stops, selectedTile, enabled, canMoveUp, canMoveDown, selectTile, moveTile,
                        )
                        return@itemsIndexed
                    }
                    var groupChoice by rememberSaveable(root.progress.status) { mutableStateOf<Boolean?>(null) }
                    val groupExpanded = groupChoice ?: (root.progress.status == ActivityStatus.IN_PROGRESS)
                    val showStops = stops.isNotEmpty() && groupExpanded
                    val marker = tracking?.markerFor(root.activity.id, if (showStops) stops.map { it.activity.id } else emptyList())
                    val routeMode = root.activity.routeRoadMode(state.trip.roadMode)
                    val markerIcon = if (marker != null) root.activityIcon(routeMode?.navigation) else null
                    val tile: @Composable (ProgramEntry, Boolean) -> Unit = { entry, nested ->
                        val id = entry.activity.id
                        val distance = tracking?.distances?.get(id)
                        TimelineActivity(
                        entry = entry,
                        tripId = state.trip.id,
                        findFile = viewModel::findTripFile,
                        first = !nested && position == 0,
                        last = position == roots.lastIndex && if (nested) entry == stops.lastOrNull() else !showStops,
                        nested = nested,
                        lastStop = nested && entry == stops.lastOrNull(),
                        groupExpanded = groupExpanded.takeIf { !nested && stops.isNotEmpty() },
                        hiddenStops = if (!nested && !showStops) stops else emptyList(),
                        onToggleGroup = { groupChoice = !groupExpanded },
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
                        roadMode = routeMode,
                        alertRadius = reminderSettings.waypointRadius(entry.activity, routeMode).takeIf { entry.type == EntryType.WAYPOINT },
                        progressMarker = if (marker?.first == id && markerIcon != null) markerIcon to marker.second else null,
                        configuredGps = entry.activity.usesGpsTracking(state.trip.type),
                        temporaryStop = tracking?.activeRouteId == id && tracking.paused,
                        allowRouteStart = allowRouteStart,
                        dayPaused = dayStatus == DayStatus.PAUSED,
                        dayClosed = dayStatus == DayStatus.FINISHED,
                        canReopenDay = otherOpenDay == null,
                        plannedStop = tracking?.plannedStop == true,
                        distance = distance,
                        onAction = {
                            viewModel.act(entry.activity.id, it)
                            if (entry.activity.usesGpsTracking(state.trip.type) && it == ProgramAction.START) {
                                startTracking(false)
                            }
                        },
                        onEdit = { edit, saved -> viewModel.editActivity(entry.activity.id, edit, saved) },
                        onDelete = { viewModel.deleteActivity(entry.activity.id) },
                        onTripAction = { action ->
                            val location = if (entry.type == EntryType.TRANSFER && action.type == ActionType.MAP_POINT) {
                                entry.activity.departure
                            } else entry.activity.location
                            onTripAction(state.trip.id, action, location)
                        },
                        )
                    }
                    Box(Modifier.fillMaxWidth().graphicsLayer {
                        translationX = 20.dp.toPx() * slide.value
                    }) {
                        if (showStops) TripSurfaceCard(
                            Modifier.matchParentSize()
                                .padding(start = TripSpacing.screen)
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f), RoundedCornerShape(12.dp)),
                            containerColor = routeContainerColor(root.progress.status),
                            elevation = 0.dp,
                            shape = RoundedCornerShape(12.dp),
                        ) {}
                        Column(verticalArrangement = Arrangement.spacedBy(TripSpacing.medium)) {
                            tile(root, false)
                            if (showStops) {
                                stops.forEach { child -> key(child.activity.id) { tile(child, true) } }
                            }
                        }
                    }
                }
                if (day != null) {
                    if (editingDay) item {
                        Button(
                            onClick = { addingTile = true }, enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.add_day_tile)) }
                    }
                    item {
                        Button(
                            onClick = {
                                editingDay = !editingDay
                                selectedTile = null
                            },
                            enabled = enabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(if (editingDay) R.string.finish_day_edit else R.string.edit_day))
                        }
                    }
                    if (!editingDay) item {
                        TextButton(
                            enabled = enabled && entries.any { it.progress.status != ActivityStatus.UPCOMING },
                            onClick = { confirmReset = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.reset_day)) }
                    }
                }
            }
        }
        DayLifecycleDialog(
            menu = dayMenu,
            previousTitle = otherOpenDay?.title,
            onDismiss = { dayMenu = null },
            onChange = { status ->
                dayMenu = null
                viewModel.changeDayStatus(status)
            },
            onSwitch = { resolution ->
                dayMenu = null
                otherOpenDay?.let { launchDay(it.id to resolution) }
            },
        )
        if (showDayNavigation && firstTileRoute != null) {
            RouteNavigationDialog(dayRouteActions, { showDayNavigation = false }) {
                onTripAction(state.trip.id, it, firstTileRoute.activity.location)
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
                }) { Text(stringResource(R.string.reset_day)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.entry_cancel)) }
            },
        )
        if (addingTile) {
            AddDayTileDialog(
                roadTrip = state.roadTrip,
                saving = state.saving,
                saveError = state.error == ProgressError.SAVE,
                onDismiss = { addingTile = false },
                onAdd = { type, title ->
                    viewModel.addTile(type, title) { id ->
                        selectedTile = id
                        addingTile = false
                    }
                },
            )
        }
    }
}

internal fun km(meters: Double): String = NumberFormat.getNumberInstance().apply {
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
    hiddenStops: List<ProgramEntry>,
    onToggleGroup: () -> Unit,
    enabled: Boolean,
    saving: Boolean,
    saveError: Boolean,
    editTypes: List<EntryType>,
    editRoutes: Map<String, String>,
    overlaps: Boolean,
    roadMode: RoadMode?,
    alertRadius: Int?,
    progressMarker: Pair<Int, Float>?,
    configuredGps: Boolean,
    temporaryStop: Boolean,
    allowRouteStart: Boolean,
    dayPaused: Boolean,
    dayClosed: Boolean,
    canReopenDay: Boolean,
    plannedStop: Boolean,
    distance: Double?,
    onAction: (ProgramAction) -> Unit,
    onEdit: (ActivityEdit, () -> Unit) -> Unit,
    onDelete: () -> Unit,
    onTripAction: (TripAction) -> Unit,
) {
    val activity = entry.activity
    val mode = roadMode?.navigation
    val route = entry.type == EntryType.ROUTE
    val transfer = entry.type == EntryType.TRANSFER
    val status = when {
        dayPaused && entry.type == EntryType.ROUTE && entry.progress.status == ActivityStatus.IN_PROGRESS -> ActivityStatus.PAUSED
        !route && entry.progress.status in listOf(ActivityStatus.IN_PROGRESS, ActivityStatus.PAUSED) ->
            ActivityStatus.UPCOMING
        else -> entry.progress.status
    }
    val canFinishStep = !route && !dayClosed &&
        status != ActivityStatus.SKIPPED && status != ActivityStatus.COMPLETED
    val canReactivateStep = !route && status == ActivityStatus.COMPLETED &&
        (!dayClosed || canReopenDay)
    val visited = !route && status == ActivityStatus.COMPLETED
    val muted = visited || status == ActivityStatus.SKIPPED
    var expanded by rememberSaveable(status) { mutableStateOf<Boolean?>(null) }
    var routeNotesExpanded by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
    val showDetails = groupExpanded ?: expanded ?: (status == ActivityStatus.IN_PROGRESS)
    val toggleDetails = { if (groupExpanded != null) onToggleGroup() else expanded = !showDetails }
    val activityName = if (entry.progress.addedPause && activity.title.isBlank()) {
        stringResource(R.string.added_pause)
    } else activity.title
    val optionsLabel = stringResource(R.string.entry_options)
    val routeActions = if (route) routeNavigationActions(activity, mode) else emptyList()
    val canLaunch = allowRouteStart && route && (status == ActivityStatus.UPCOMING || status == ActivityStatus.PAUSED)
    val links = activity.actions.filter { action ->
        action.type == ActionType.DOCUMENT || action.type == ActionType.WEBSITE ||
            (action.type == ActionType.MESSAGE && action.url != null)
    }.sortedByDescending { it.primary }
    val shortcuts = activity.actions.filter { action ->
        val category = action.category ?: action.label
        val coveredByPauseMenu = entry.type == EntryType.PAUSE && action.type == ActionType.NEARBY_SEARCH &&
            listOf("boulanger", "bakery", "bakeries", "restaurant").any { category.contains(it, ignoreCase = true) }
        action.type in listOf(ActionType.PHONE, ActionType.MESSAGE, ActionType.COPY_ADDRESS,
            ActionType.RIDE_HAILING, ActionType.NEARBY_SEARCH) && action !in links && !coveredByPauseMenu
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
        "route_navigation" -> RouteNavigationDialog(routeActions, { dialog = null }, onTripAction)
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
                        if (route) {
                            TextButton(onClick = {
                                dialog = null
                                onAction(ProgramAction.MARK_COMPLETE)
                            }) { Text(stringResource(R.string.program_finish_tile)) }
                        }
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
    val progressIcon = progressMarker?.let { painterResource(it.first) }
    val badge = if (temporaryStop) {
        Triple(if (plannedStop) R.string.route_planned_paused else R.string.route_auto_paused,
            colors.tertiaryContainer, colors.onTertiaryContainer)
    } else when (status) {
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
    val tileTextColor = if (muted) colors.onSurfaceVariant else colors.onSurface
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
            if (progressIcon != null && progressMarker != null) {
                val y = marker.y + (size.height - marker.y).coerceAtLeast(0f) * progressMarker.second
                val radius = 10.dp.toPx()
                drawCircle(if (temporaryStop) colors.tertiary else colors.primary, radius, Offset(marker.x, y))
                val iconSide = 14.dp.toPx()
                translate(marker.x - iconSide / 2, y - iconSide / 2) {
                    with(progressIcon) { draw(androidx.compose.ui.geometry.Size(iconSide, iconSide),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(if (temporaryStop) colors.onTertiary else colors.onPrimary)) }
                }
            }
        }.padding(
            start = TripSpacing.screen + if (nested) 20.dp else 0.dp,
            end = if (nested) TripSpacing.small else 0.dp,
            bottom = if (lastStop) TripSpacing.small else 0.dp,
        ).then(
            if (groupExpanded == true) Modifier else Modifier.border(
                1.dp,
                if (route) colors.primary.copy(alpha = 0.65f) else colors.outlineVariant,
                RoundedCornerShape(12.dp),
            )
        ),
        containerColor = when {
            groupExpanded == true -> Color.Transparent
            muted -> colors.surfaceContainerHighest
            route -> routeContainerColor(status)
            status == ActivityStatus.IN_PROGRESS -> colors.primaryContainer
            else -> colors.surface
        },
        contentColor = tileTextColor,
        elevation = 0.dp,
        shape = RoundedCornerShape(12.dp),
    ) {
        val tileContent: @Composable () -> Unit = {
            Column(
                Modifier.fillMaxWidth().combinedClickable(
                    onClick = toggleDetails,
                    onLongClick = if (enabled) ({ dialog = "options" }) else null,
                    onLongClickLabel = optionsLabel,
            ).padding(if (nested) TripSpacing.small else TripSpacing.medium),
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(TripSpacing.small),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(time, style = MaterialTheme.typography.labelLarge)
                            if (configuredGps) {
                                Text(stringResource(R.string.route_gps), style = MaterialTheme.typography.labelMedium)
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
                    Text(
                        if (route) {
                            activityName.replace("-", "-\u200B").replace("→ ", "→\u00A0")
                        } else activityName,
                        Modifier.semantics { heading() },
                        color = tileTextColor,
                        textDecoration = if (muted) TextDecoration.LineThrough else null,
                        style = if (route) MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif)
                        else MaterialTheme.typography.titleMedium,
                    )
                    if (transfer && activity.departure != null && activity.location != null) {
                        val endpoints = stringResource(R.string.transfer_endpoints, activity.departure.name, activity.location.name)
                        if (endpoints != activityName) {
                            Text(endpoints, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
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
                    if (hiddenStops.isNotEmpty()) {
                        val waypoints = hiddenStops.count { it.type == EntryType.WAYPOINT }
                        val steps = hiddenStops.size - waypoints
                        val summary = listOfNotNull(
                            if (steps > 0) pluralStringResource(R.plurals.route_hidden_steps, steps, steps) else null,
                            if (waypoints > 0) pluralStringResource(R.plurals.route_hidden_waypoints, waypoints, waypoints) else null,
                        )
                        Text(
                            summary.joinToString(" · "),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                if (activity.fixed) Text(stringResource(R.string.fixed_activity), style = MaterialTheme.typography.bodyMedium)
                if (overlaps) {
                    Text(stringResource(R.string.entry_overlap), color = colors.error)
                }
                if (activity.image != null) {
                    TripPhoto(
                        tripId, activity.image, findFile,
                        Modifier.fillMaxWidth().height(if (route) 120.dp else 88.dp).clip(MaterialTheme.shapes.small),
                        maxSide = 960,
                    )
                }
                val showMap = !route && (if (transfer) activity.departure else activity.location) != null
                val showNearby = entry.type == EntryType.PAUSE
                if (showMap || showNearby || canFinishStep || canReactivateStep) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                        if (showMap) {
                            val map = TripAction(ActionType.MAP_POINT, stringResource(R.string.show_point_map))
                            TripActionButton(map, enabled) { onTripAction(map) }
                        }
                        if (canFinishStep) {
                            TextButton(enabled = enabled, onClick = { onAction(ProgramAction.MARK_COMPLETE) }) {
                                Text(stringResource(R.string.finish_activity))
                            }
                        }
                        if (canReactivateStep) {
                            TextButton(enabled = enabled, onClick = { onAction(ProgramAction.RESET) }) {
                                Text(stringResource(R.string.reset_activity))
                            }
                        }
                        if (showNearby) {
                            TextButton(enabled = enabled, onClick = { dialog = "pause_nearby" }) {
                                Text(stringResource(R.string.pause_nearby))
                            }
                        }
                    }
                }
                val routeInProgress = route && status == ActivityStatus.IN_PROGRESS
                if (canLaunch || routeInProgress || routeActions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(TripSpacing.small)) {
                        if (canLaunch) {
                            Button(shape = RoundedCornerShape(6.dp), enabled = enabled, onClick = {
                                onAction(ProgramAction.START)
                                if (routeActions.isNotEmpty()) dialog = "route_navigation"
                            }) {
                                Text(stringResource(if (status == ActivityStatus.PAUSED) R.string.resume_activity else R.string.launch_route))
                            }
                        }
                        if (routeInProgress) {
                            Button(
                                shape = RoundedCornerShape(6.dp),
                                enabled = enabled,
                                onClick = { onAction(ProgramAction.PAUSE) },
                            ) {
                                Text(stringResource(R.string.pause_activity))
                            }
                            TextButton(enabled = enabled, onClick = { onAction(ProgramAction.FINISH) }) {
                                Text(stringResource(R.string.finish_activity))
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
                    if (transfer) {
                        activity.departure?.let { Text(stringResource(R.string.transfer_departure, it.mapLabel())) }
                        activity.location?.let { Text(stringResource(R.string.transfer_arrival, it.mapLabel())) }
                        activity.serviceNumber?.let { Text(stringResource(R.string.transfer_service, it)) }
                    }
                    val notes = listOfNotNull(
                        activity.description,
                        entry.progress.edit?.comment?.takeIf(String::isNotBlank),
                        activity.location?.name?.takeUnless { transfer },
                        activity.practicalInfo,
                        alertRadius?.let { stringResource(R.string.waypoint_alert_distance, it) },
                    )
                    if (route) {
                        TextButton(onClick = { routeNotesExpanded = !routeNotesExpanded }) {
                            Text(stringResource(if (routeNotesExpanded) R.string.hide_route_notes else R.string.show_route_notes))
                        }
                    }
                    if (!route || routeNotesExpanded) notes.forEach { Text(it) }
                    if (route && routeNotesExpanded) {
                        RoutePreview(tripId, listOf(entry), findFile)
                    }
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
                    if (!dayClosed && !canReactivateStep &&
                        (status == ActivityStatus.COMPLETED || status == ActivityStatus.SKIPPED)
                    ) {
                        Button(enabled = enabled, onClick = { onAction(ProgramAction.RESET) }) {
                            Text(stringResource(R.string.reset_activity))
                        }
                    }
                }
            }
        }
        tileContent()
    }
}

@Composable
private fun routeNavigationActions(activity: TripActivity, mode: NavigationMode?): List<TripAction> {
    val label = stringResource(R.string.entry_map)
    val navigation = activity.actions.firstOrNull { it.type == ActionType.NAVIGATION }?.let { it.copy(label = label, mode = activity.roadMode?.navigation ?: it.mode ?: mode) }
        ?: activity.location?.let { TripAction(ActionType.NAVIGATION, label, mode = mode) }
    val gpx = activity.actions.firstOrNull { it.type == ActionType.GPX_NAVIGATION }
    return listOfNotNull(gpx, navigation)
}

@Composable
private fun RouteNavigationDialog(
    actions: List<TripAction>,
    onDismiss: () -> Unit,
    onOpen: (TripAction) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_map)) },
        text = {
            Column {
                actions.forEach { action ->
                    val label = if (action.type == ActionType.GPX_NAVIGATION) R.string.open_route_gpx
                    else R.string.route_to_destination
                    TextButton(onClick = {
                        onDismiss()
                        onOpen(action)
                    }) { Text(stringResource(label)) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.trip_action_close)) }
        },
    )
}

@Composable
private fun routeContainerColor(status: ActivityStatus): Color {
    val colors = MaterialTheme.colorScheme
    return when (status) {
        ActivityStatus.IN_PROGRESS -> colors.primaryContainer
        ActivityStatus.SKIPPED -> colors.surfaceContainerHighest
        else -> colors.secondaryContainer
    }
}

private fun ProgramEntry.activityIcon(mode: NavigationMode?): Int = when (type) {
    EntryType.WAYPOINT -> R.drawable.ic_activity_binoculars
    EntryType.ACTIVITY -> R.drawable.ic_activity_flag
    EntryType.PAUSE -> R.drawable.ic_activity_pause
    EntryType.LODGING -> R.drawable.ic_activity_lodging
    EntryType.TRANSFER -> when (activity.transferMode) {
        TransferMode.BUS -> R.drawable.ic_transfer_bus
        TransferMode.BOAT -> R.drawable.ic_transfer_boat
        TransferMode.PLANE -> R.drawable.ic_transfer_plane
        TransferMode.TAXI -> R.drawable.ic_transfer_taxi
        TransferMode.TRAIN, null -> R.drawable.ic_activity_transit
    }
    EntryType.ROUTE -> when (activity.roadMode?.navigation ?: activity.actions.firstOrNull { it.type == ActionType.NAVIGATION }?.mode ?: mode) {
        NavigationMode.CYCLING -> R.drawable.ic_activity_bike
        NavigationMode.MOTORCYCLE -> R.drawable.ic_activity_motorcycle
        NavigationMode.WALKING -> R.drawable.ic_activity_walk
        NavigationMode.TRANSIT -> R.drawable.ic_activity_transit
        NavigationMode.DRIVING -> R.drawable.ic_activity_ride
        null -> if (activity.actions.any { it.type == ActionType.GPX_NAVIGATION }) R.drawable.ic_activity_bike
            else R.drawable.ic_activity_ride
    }
}
