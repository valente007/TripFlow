package com.example.tripflow.ui.program

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.tripflow.domain.model.ActionType
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.TripType
import com.example.tripflow.domain.model.usesGpsTracking
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.VisitDetection
import com.example.tripflow.domain.model.canRecordVisit
import com.example.tripflow.domain.model.dayDestination
import com.example.tripflow.domain.model.DayDistance
import com.example.tripflow.domain.model.dayDistance
import com.example.tripflow.domain.model.distanceTo
import com.example.tripflow.domain.model.routeParents
import com.example.tripflow.domain.model.ReminderSettings
import com.example.tripflow.domain.model.RoadMotion
import com.example.tripflow.domain.model.RouteArrival
import com.example.tripflow.domain.model.routeRoadMode
import com.example.tripflow.domain.model.waypointRadius
import com.example.tripflow.integration.location.AndroidTripLocationProvider
import com.example.tripflow.integration.location.PositionResult
import com.example.tripflow.integration.location.RoadTrace
import com.example.tripflow.integration.location.RoadLocationService
import com.example.tripflow.integration.location.ROAD_FIX_INTERVAL
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext

internal data class RoadTracking(
    val distances: Map<String, Double>,
    val routeOffsets: Map<String, Double>,
    val dayDistance: DayDistance,
    val activeRouteId: String?,
    val routePosition: Double?,
    val routeLength: Double?,
    val paused: Boolean,
    val plannedStop: Boolean,
    val positionResult: PositionResult? = null,
    val manualResult: ManualProgress? = null,
    val watchingDayDestination: Boolean = false,
)

internal enum class ManualProgress { LOCATING, UPDATED, OFF_TRACE, GPS_DISABLED, UNAVAILABLE }

internal fun Context.hasPreciseLocation(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
internal fun rememberRouteTraces(
    tripId: String,
    routes: List<ProgramEntry>,
    loadFile: suspend (String, String) -> File?,
): Map<String, RoadTrace> {
    val files = routes.associate { route ->
        route.activity.id to route.activity.actions.firstOrNull { it.type == ActionType.GPX_NAVIGATION }?.file
    }
    var traces by remember(tripId, files) { mutableStateOf<Map<String, RoadTrace>>(emptyMap()) }
    LaunchedEffect(tripId, files) {
        traces = withContext(Dispatchers.IO) {
            files.mapNotNull { (id, path) ->
                path?.let { loadFile(tripId, it) }?.let(RoadTrace::read)?.let { id to it }
            }.toMap()
        }
    }
    return traces
}

@Composable
internal fun rememberRoadTracking(
    tripId: String,
    entries: List<ProgramEntry>,
    allowed: Boolean,
    roadMode: RoadMode?,
    tripType: TripType,
    settings: ReminderSettings,
    loadFile: suspend (String, String) -> File?,
    alert: suspend (String, String, String) -> Unit,
    recordVisits: (Set<String>) -> Unit,
    finishRoute: (String) -> Unit,
    manualRequest: Int = 0,
    followDay: Boolean = false,
): RoadTracking {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val provider = remember(context) { AndroidTripLocationProvider(context.applicationContext, requireAccurateFix = true) }
    val routes = entries.filter { it.type == EntryType.ROUTE }
    val trackedRoutes = routes.filter { it.activity.usesGpsTracking(tripType) }
    val traces = rememberRouteTraces(tripId, trackedRoutes, loadFile)
    val runningRoute = routes.firstOrNull { it.progress.status == ActivityStatus.IN_PROGRESS }
    val activeRoute = runningRoute?.takeIf { it.activity.usesGpsTracking(tripType) }
    val lastRoute = routes.lastOrNull { it.progress.status != ActivityStatus.SKIPPED }
    val active = activeRoute?.activity?.id
    val dayDestination = entries.dayDestination()
    val destinationTile = dayDestination?.takeIf {
        followDay && runningRoute == null && lastRoute?.activity?.usesGpsTracking(tripType) == true &&
            it.canRecordVisit && routes.all { route ->
            route.progress.status in listOf(ActivityStatus.COMPLETED, ActivityStatus.SKIPPED)
        }
    }
    val terminalLocation = destinationTile?.activity?.location
    val activeMode = activeRoute?.activity?.routeRoadMode(roadMode)
    val motion = remember(tripId, active, activeMode) { RoadMotion(activeMode) }
    val parents = entries.routeParents()
    val visitLocations by rememberUpdatedState(entries.mapNotNull { entry ->
        val id = entry.activity.id
        val parent = parents[id]
        if (entry.canRecordVisit && id != dayDestination?.activity?.id && (parent == null || parent == active)) {
            entry.activity.location?.let { id to it }
        } else null
    }.toMap())
    val reportVisits by rememberUpdatedState(recordVisits)
    val points = if (active == null) emptyList() else entries.filter {
        it.type == EntryType.WAYPOINT && it.activity.routeId == active && it.progress.status == ActivityStatus.UPCOMING
    }
    val trace = traces[active]
    val routeStops = remember(entries, parents, active) { entries.filter { parents[it.activity.id] == active && active != null } }
    val offsets = remember(trace, routeStops) {
        routeStops.mapNotNull { point ->
            point.activity.location?.let { trace?.offsetOf(it) }?.let { point.activity.id to it }
        }.toMap()
    }
    var traveled by remember(tripId, active) { mutableStateOf<Double?>(null) }
    var lastOffset by remember(tripId, active) { mutableStateOf<Double?>(null) }
    var paused by remember(tripId, active) { mutableStateOf(false) }
    var plannedStop by remember(tripId, active) { mutableStateOf(false) }
    var positionResult by remember(tripId, allowed) { mutableStateOf<PositionResult?>(null) }
    var manualResult by remember(tripId, active, allowed, trace) { mutableStateOf<ManualProgress?>(null) }
    var handledRequest by remember { mutableStateOf(0) }
    LaunchedEffect(tripId, active, allowed, trace, manualRequest) {
        if (manualRequest == handledRequest) return@LaunchedEffect
        handledRequest = manualRequest
        if (allowed || active == null || trace == null) return@LaunchedEffect
        manualResult = ManualProgress.LOCATING
        manualResult = when (val result = provider.currentPosition()) {
            is PositionResult.Found -> {
                val offset = trace.offsetOf(result.location)
                if (offset == null) ManualProgress.OFF_TRACE else {
                    traveled = maxOf(traveled ?: 0.0, offset)
                    ManualProgress.UPDATED
                }
            }
            PositionResult.Disabled -> ManualProgress.GPS_DISABLED
            else -> ManualProgress.UNAVAILABLE
        }
    }
    val visits = remember(tripId, active) { mutableMapOf<Pair<String, TripLocation>, VisitDetection>() }
    val notified = remember(tripId, active) { mutableSetOf<String>() }
    val scheduledLocations by rememberUpdatedState(entries.filter {
        (it.type == EntryType.ACTIVITY || it.type == EntryType.PAUSE || it.type == EntryType.LODGING) &&
            it.progress.status !in listOf(ActivityStatus.COMPLETED, ActivityStatus.SKIPPED) &&
            (parents[it.activity.id] == active || parents[it.activity.id] == null)
    }.mapNotNull { it.activity.location })
    val evaluateAlerts by rememberUpdatedState<suspend (Double) -> Unit>({ offset ->
        if (allowed && settings.enabled) {
            for (point in points) {
                val id = point.activity.id
                val radius = settings.waypointRadius(point.activity, activeMode) ?: continue
                val distance = offsets[id]?.minus(offset) ?: continue
                if (distance > 0 && distance <= radius && notified.add(id)) {
                    alert(tripId, id, point.activity.title)
                }
            }
        }
    })
    val finish by rememberUpdatedState(finishRoute)
    val routeDestination = activeRoute?.activity?.location
    val destination = routeDestination?.takeIf { it.latitude != null && it.longitude != null } ?: trace?.destination
    val currentTrace by rememberUpdatedState(trace)
    val currentMotion by rememberUpdatedState(motion)
    val currentDestination by rememberUpdatedState(destination)
    val trackingTarget = active ?: destinationTile?.activity?.id
    val currentTarget by rememberUpdatedState(trackingTarget)
    val currentActive by rememberUpdatedState(active)
    val currentTerminalLocation by rememberUpdatedState(terminalLocation)
    val serviceScope = trackingTarget?.let { active ?: lastRoute?.activity?.id ?: it }
    LaunchedEffect(tripId, allowed, serviceScope) {
        if (!allowed || trackingTarget == null) return@LaunchedEffect
        var arrival = RouteArrival()
        var previousTarget: String? = null
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        val requestedBackground = RoadLocationService.start(context)
        var lastFixTime = Long.MIN_VALUE
        val consume: suspend (PositionResult) -> Unit = consume@{ result ->
            val target = currentTarget ?: return@consume
            val activeId = currentActive
            if (target != previousTarget) {
                arrival = RouteArrival()
                previousTarget = target
            }
            positionResult = result
            val fix = result as? PositionResult.Found
            if (fix != null) {
                val fixTime = fix.fixTimeNanos
                if (fixTime != null && fixTime <= lastFixTime) return@consume
                if (fixTime != null) lastFixTime = fixTime
                val location = fix.location
                if (activeId == null) {
                    if (arrival.observe(currentTerminalLocation?.let(location::distanceTo), fix.accuracyMeters, null, null)) {
                        reportVisits(setOf(target))
                    }
                    return@consume
                }
                val eligible = visitLocations
                visits.keys.retainAll { (id, place) -> eligible[id] == place }
                val completed = eligible.mapNotNullTo(hashSetOf()) { (id, place) ->
                    val distance = location.distanceTo(place) ?: return@mapNotNullTo null
                    id.takeIf { visits.getOrPut(id to place, ::VisitDetection).observe(distance) }
                }
                if (completed.isNotEmpty()) reportVisits(completed)
                val offset = currentTrace?.offsetOf(location)
                val moving = currentMotion.observe(location, fix.accuracyMeters, SystemClock.elapsedRealtime())
                paused = currentMotion.paused
                plannedStop = paused && scheduledLocations.any { place ->
                    location.distanceTo(place)?.let { it <= 100.0 } == true
                }
                lastOffset = offset
                if (offset != null) evaluateAlerts(offset)
                if (offset != null && (moving || traveled == null)) traveled = maxOf(traveled ?: 0.0, offset)
                if (arrival.observe(currentDestination?.let(location::distanceTo), fix.accuracyMeters, offset, currentTrace?.length)) {
                    finish(activeId)
                }
            } else {
                arrival.observe(null, null, null, currentTrace?.length)
                lastOffset = null
            }
        }
        try {
            val background = requestedBackground &&
                withTimeoutOrNull(5_000) { RoadLocationService.running.first { it } } == true
            if (background) {
                RoadLocationService.fixes.collect(consume)
            } else {
                if (requestedBackground) RoadLocationService.stop(context)
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    try {
                        while (true) {
                            val started = SystemClock.elapsedRealtime()
                            consume(provider.currentPosition())
                            delay((ROAD_FIX_INTERVAL - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(0))
                        }
                    } finally {
                        currentMotion.interrupt()
                        arrival.observe(null, null, null, currentTrace?.length)
                        lastOffset = null
                    }
                }
            }
        } finally {
            if (requestedBackground) RoadLocationService.stop(context)
            currentMotion.interrupt()
            paused = false
            plannedStop = false
            lastOffset = null
        }
    }
    LaunchedEffect(tripId, allowed, active, lastOffset, settings, points, offsets, activeMode) {
        lastOffset?.let { evaluateAlerts(it) }
    }
    val traceLengths = remember(traces) { traces.mapValues { it.value.length } }
    val dayDistance = trackedRoutes.dayDistance(traceLengths, active, traveled)
    val position = traveled
    val distances = if (position == null) emptyMap() else points.mapNotNull { point ->
        val id = point.activity.id
        val offset = offsets[id] ?: return@mapNotNull null
        val remaining = offset - position
        if (remaining > 0) id to remaining else null
    }.toMap()
    return RoadTracking(distances, offsets, dayDistance, active, traveled, trace?.length, paused, plannedStop, positionResult, manualResult, destinationTile != null)
}

internal fun RoadTracking.markerFor(routeId: String, visibleStops: List<String>): Pair<String, Float>? {
    if (activeRouteId != routeId) return null
    val position = routePosition ?: return null
    val end = routeLength ?: return null
    var tile = routeId
    var start = 0.0
    for (stop in visibleStops) {
        val offset = routeOffsets[stop] ?: continue
        if (offset <= start) continue
        if (position < offset) return tile to ((position - start) / (offset - start)).toFloat().coerceIn(0f, 1f)
        tile = stop
        start = offset
    }
    return tile to (if (end <= start) 1f else ((position - start) / (end - start)).toFloat().coerceIn(0f, 1f))
}
