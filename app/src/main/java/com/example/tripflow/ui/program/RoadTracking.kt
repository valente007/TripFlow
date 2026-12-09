package com.example.tripflow.ui.program

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
import com.example.tripflow.domain.model.ProgramEntry
import com.example.tripflow.domain.model.RoadMode
import com.example.tripflow.domain.model.TripLocation
import com.example.tripflow.domain.model.VisitDetection
import com.example.tripflow.domain.model.canRecordVisit
import com.example.tripflow.domain.model.distanceTo
import com.example.tripflow.domain.model.routeParents
import com.example.tripflow.domain.model.waypointAlertMeters
import com.example.tripflow.integration.location.AndroidTripLocationProvider
import com.example.tripflow.integration.location.PositionResult
import com.example.tripflow.integration.location.RoadTrace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal data class RoadTracking(
    val distances: Map<String, Double>,
    val routeOffsets: Map<String, Double>,
    val done: Double?,
    val total: Double?,
)

internal fun Context.hasPreciseLocation(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
internal fun rememberRoadTracking(
    tripId: String,
    entries: List<ProgramEntry>,
    allowed: Boolean,
    roadMode: RoadMode?,
    loadFile: suspend (String, String) -> File?,
    alert: suspend (String, String, String) -> Unit,
    recordVisits: (Set<String>) -> Unit,
): RoadTracking {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val provider = remember(context) { AndroidTripLocationProvider(context.applicationContext, requireAccurateFix = true) }
    val routes = entries.filter { it.type == EntryType.ROUTE }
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
    val active = routes.firstOrNull { it.progress.status == ActivityStatus.IN_PROGRESS }?.activity?.id
    val parents = entries.routeParents()
    val visitLocations by rememberUpdatedState(entries.mapNotNull { entry ->
        val id = entry.activity.id
        val parent = parents[id]
        if (entry.canRecordVisit && (parent == null || parent == active)) {
            entry.activity.location?.let { id to it }
        } else null
    }.toMap())
    val reportVisits by rememberUpdatedState(recordVisits)
    val points = entries.filter {
        it.type == EntryType.WAYPOINT && it.activity.routeId == active && it.progress.status == ActivityStatus.UPCOMING
    }
    val trace = traces[active]
    val offsets = remember(trace, points) {
        points.mapNotNull { point ->
            point.activity.location?.let { trace?.offsetOf(it) }?.let { point.activity.id to it }
        }.toMap()
    }
    var traveled by remember(tripId, active) { mutableStateOf<Double?>(null) }
    val waypointAlerts by rememberUpdatedState(points)
    val waypointOffsets by rememberUpdatedState(offsets)
    LaunchedEffect(tripId, allowed, trace, active, roadMode) {
        if (!allowed) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val notified = mutableSetOf<String>()
            val visits = mutableMapOf<Pair<String, TripLocation>, VisitDetection>()
            while (true) {
                val location = (provider.currentPosition() as? PositionResult.Found)?.location
                var nearestVisit = Double.POSITIVE_INFINITY
                if (location != null) {
                    val eligible = visitLocations
                    visits.keys.retainAll { (id, place) -> eligible[id] == place }
                    val completed = eligible.mapNotNullTo(hashSetOf()) { (id, place) ->
                        val distance = location.distanceTo(place) ?: return@mapNotNullTo null
                        nearestVisit = minOf(nearestVisit, distance)
                        id.takeIf { visits.getOrPut(id to place, ::VisitDetection).observe(distance) }
                    }
                    if (completed.isNotEmpty()) reportVisits(completed)
                }
                val offset = location?.let { trace?.offsetOf(it) }
                var nearestAlert = Double.POSITIVE_INFINITY
                if (offset != null) {
                    traveled = maxOf(traveled ?: 0.0, offset)
                    for (point in waypointAlerts) {
                        val id = point.activity.id
                        val limit = point.activity.waypointAlertMeters(roadMode) ?: continue
                        val distance = waypointOffsets[id]?.minus(offset) ?: continue
                        if (distance > 0 && id !in notified) {
                            nearestAlert = minOf(nearestAlert, distance - limit)
                            if (distance <= limit && notified.add(id)) alert(tripId, id, point.activity.title)
                        }
                    }
                }
                delay(positionDelayMillis(location != null, minOf(nearestVisit, nearestAlert)))
            }
        }
    }
    val total = if (routes.isNotEmpty() && traces.size == routes.size) traces.values.sumOf { it.length } else null
    val done = total?.let {
        routes.filter { it.progress.status == ActivityStatus.COMPLETED }
            .sumOf { traces[it.activity.id]?.length ?: 0.0 } + (traveled ?: 0.0)
    }
    val position = traveled
    val distances = if (position == null) emptyMap() else offsets.mapNotNull { (id, offset) ->
        val remaining = offset - position
        if (remaining > 0) id to remaining else null
    }.toMap()
    return RoadTracking(distances, if (position == null) offsets else emptyMap(), done, total)
}

internal fun positionDelayMillis(hasFix: Boolean, distanceToNextDetectionMeters: Double): Long =
    if (!hasFix || distanceToNextDetectionMeters <= 1_500.0) 3_000L else 12_000L
