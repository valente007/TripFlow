package com.example.tripflow.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.net.URI
import kotlinx.serialization.Serializable

enum class DayStatus { UPCOMING, IN_PROGRESS, PAUSED, FINISHED }

enum class ActivityStatus { UPCOMING, IN_PROGRESS, PAUSED, COMPLETED, SKIPPED }

enum class ProgramAction { START, PAUSE, FINISH, MARK_COMPLETE, SKIP, RESET, EARLIER, LATER, UP, DOWN }

@Serializable
data class ActivityEdit(
    val title: String,
    val comment: String,
    val startTime: String?,
    val endTime: String?,
    val place: String,
    val details: TripActivity? = null,
    val addedTile: Boolean = false,
    val standalone: Boolean = false,
) {
    fun isValid(): Boolean {
        val time = Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]")
        return title.isNotBlank() && listOfNotNull(startTime, endTime).all(time::matches) &&
            (startTime == null || endTime == null || startTime <= endTime) &&
            (details == null || details.validEditDetails())
    }
}

private fun TripActivity.validEditDetails(): Boolean =
    listOfNotNull(location, departure).all {
        it.name.isNotBlank() && ((it.latitude == null && it.longitude == null) ||
            (it.latitude != null && it.longitude != null && it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0))
    } && (roadMode == null || type == EntryType.ROUTE) && (type != EntryType.WAYPOINT || (routeId != null && location?.latitude != null)) &&
        (type != EntryType.ROUTE || routeId == null) &&
    (if (type == EntryType.TRANSFER) {
        transferMode != null && departure != null && location != null && startTime != null && endTime != null
    } else transferMode == null && serviceNumber == null) &&
    (gpsTracking == null || type == EntryType.ROUTE) &&
    (distanceMeters == null || (type == EntryType.ROUTE && distanceMeters > 0)) &&
        (alertMeters == null || (type == EntryType.WAYPOINT && alertMeters in 1..5000)) &&
        (image == null || image.isAssetPath("images", setOf("jpg", "jpeg", "png", "webp"))) &&
        actions.count { it.primary } <= 1 && actions.all { it.validEditAction() }

private fun TripAction.validEditAction(): Boolean {
    if (label.isBlank() || (url != null && !runCatching {
            val parsed = URI(url)
            parsed.scheme == "https" && parsed.host != null && parsed.userInfo == null
        }.getOrDefault(false))
    ) return false
    return when (type) {
        ActionType.GPX_NAVIGATION -> file?.isAssetPath("routes", setOf("gpx")) == true
        ActionType.DOCUMENT -> file?.isAssetPath("documents", setOf("pdf", "txt")) ?: (url != null)
        ActionType.WEBSITE -> url != null && file == null
        else -> file == null
    }
}

private fun String.isAssetPath(folder: String, extensions: Set<String>): Boolean =
    startsWith("$folder/") && split('/').none { it.isBlank() || it == "." || it == ".." } &&
        none { it == '\\' || it == ':' || it.isISOControl() } &&
        substringAfterLast('.', "").lowercase(Locale.ROOT) in extensions

data class ActivityProgress(
    val activityId: String,
    val position: Int,
    val status: ActivityStatus = ActivityStatus.UPCOMING,
    val shiftMinutes: Int = 0,
    val addedPause: Boolean = false,
    val edit: ActivityEdit? = null,
    val deleted: Boolean = false,
    val addedTransfer: Boolean = false,
)

data class ProgramEntry(val activity: TripActivity, val progress: ActivityProgress) {
    val type get() = when {
        progress.edit?.details != null -> activity.type
        progress.addedTransfer -> EntryType.ROUTE
        progress.addedPause -> EntryType.PAUSE
        else -> activity.type
    }
    val startTime = shiftedTime(if (progress.edit == null) activity.startTime else progress.edit.startTime, progress.shiftMinutes)
    val endTime = shiftedTime(if (progress.edit == null) activity.endTime else progress.edit.endTime, progress.shiftMinutes)

    fun canShift(delta: Int): Boolean {
        val times = listOfNotNull(startTime, endTime)
        return !activity.fixed && times.isNotEmpty() &&
            times.all { minutes(it) + delta in 0 until 24 * 60 }
    }
}

fun List<ProgramEntry>.routeParents(): Map<String, String> {
    val routes = filter { it.type == EntryType.ROUTE }
    val routeIds = routes.mapTo(hashSetOf()) { it.activity.id }
    return filter { it.type != EntryType.ROUTE }.mapNotNull { entry ->
        val explicit = entry.activity.routeId
        val parent = if (explicit != null || entry.progress.edit?.standalone == true) {
            explicit?.takeIf { it in routeIds }
        } else {
            val start = entry.startTime
            val end = entry.endTime ?: start
            routes.singleOrNull { route ->
                start != null && end != null && route.startTime != null && route.endTime != null &&
                    start >= route.startTime && start < route.endTime && end <= route.endTime
            }?.activity?.id
        }
        parent?.let { entry.activity.id to it }
    }.toMap()
}

internal fun List<ProgramEntry>.dayDestination(): ProgramEntry? {
    val nested = routeParents()
    return lastOrNull { it.progress.status != ActivityStatus.SKIPPED && it.activity.id !in nested }
}
internal fun TripDay.currentStatus(
    progress: List<ActivityProgress>,
    explicit: DayStatus?,
    followed: Boolean,
): DayStatus {
    if (explicit == DayStatus.PAUSED || explicit == DayStatus.FINISHED) return explicit
    val entries = program(progress)
    if (entries.any { it.type == EntryType.ROUTE && it.progress.status == ActivityStatus.IN_PROGRESS }) {
        return DayStatus.IN_PROGRESS
    }
    val destination = entries.dayDestination()
    if (destination?.progress?.status == ActivityStatus.COMPLETED) return DayStatus.FINISHED
    if (explicit != null) return explicit
    if (followed && destination != null &&
        entries.any { it.type == EntryType.ROUTE && it.progress.status == ActivityStatus.COMPLETED }
    ) return DayStatus.IN_PROGRESS
    return DayStatus.UPCOMING
}
internal fun Trip.localDate(now: Date = Date()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone(timezone)
    }.format(now)

fun Trip.initialDay(now: Date = Date()): TripDay? {
    val today = localDate(now)
    return days.firstOrNull { it.date == today }
        ?: days.filter { it.date > today }.minByOrNull { it.date }
        ?: days.maxByOrNull { it.date }
}

fun TripDay.program(saved: List<ActivityProgress>): List<ProgramEntry> {
    val byId = saved.associateBy { it.activityId }
    val original = activities.mapIndexed { index, activity ->
        val progress = byId[activity.id] ?: ActivityProgress(activity.id, index)
        val edit = progress.edit
        val location = activity.location
        ProgramEntry(
            if (edit?.details != null) edit.details.copy(id = activity.id, title = edit.title)
            else if (edit == null) activity else activity.copy(
                title = edit.title,
                location = when {
                    edit.place == location?.mapLabel().orEmpty() -> location
                    edit.place.isBlank() -> null
                    else -> TripLocation(name = edit.place, address = edit.place)
                },
            ),
            progress,
        )
    }
    val originalIds = activities.mapTo(hashSetOf()) { it.id }
    val added = saved.filter { (it.addedPause || it.addedTransfer || it.edit?.addedTile == true) && it.activityId !in originalIds }
        .map {
            val place = it.edit?.place.orEmpty()
            ProgramEntry(
                it.edit?.details?.copy(id = it.activityId, title = it.edit.title)
                    ?: TripActivity(it.activityId, it.edit?.title.orEmpty(), emptyList(),
                    location = place.takeIf(String::isNotBlank)?.let { TripLocation(it, address = it) }),
                it,
            )
        }
    return (original + added).filterNot { it.progress.deleted }.sortedBy { it.progress.position }
}

fun List<ProgramEntry>.overlaps(entry: ProgramEntry): Boolean {
    val start = entry.startTime ?: return false
    val end = entry.endTime ?: return false
    return start < end && any { other ->
        other.activity.id != entry.activity.id && other.startTime != null && other.endTime != null &&
            other.startTime < other.endTime && other.startTime < end && start < other.endTime
    }
}

fun TripLocation.mapLabel(): String = address?.takeIf(String::isNotBlank) ?: name

fun List<ProgramEntry>.applyAction(activityId: String, action: ProgramAction): List<ActivityProgress>? {
    val index = indexOfFirst { it.activity.id == activityId }
    if (index < 0) return null
    val entry = this[index]
    val current = entry.progress
    if (action == ProgramAction.UP || action == ProgramAction.DOWN) {
        val target = index + if (action == ProgramAction.UP) -1 else 1
        val neighbor = getOrNull(target) ?: return null
        if (entry.activity.fixed || neighbor.activity.fixed) return null
        val reordered = toMutableList()
        reordered[index] = neighbor
        reordered[target] = entry
        return reordered.mapIndexed { position, item -> item.progress.copy(position = position) }
    }
    val updated = when (action) {
        ProgramAction.START -> {
            if (current.status !in listOf(ActivityStatus.UPCOMING, ActivityStatus.PAUSED)) return null
            current.copy(status = ActivityStatus.IN_PROGRESS)
        }
        ProgramAction.PAUSE -> {
            if (current.status != ActivityStatus.IN_PROGRESS) return null
            current.copy(status = ActivityStatus.PAUSED)
        }
        ProgramAction.FINISH -> {
            if (current.status != ActivityStatus.IN_PROGRESS) return null
            current.copy(status = ActivityStatus.COMPLETED)
        }
        ProgramAction.MARK_COMPLETE -> {
            if (current.status == ActivityStatus.COMPLETED || current.status == ActivityStatus.SKIPPED) return null
            current.copy(status = ActivityStatus.COMPLETED)
        }
        ProgramAction.SKIP -> {
            if (current.status == ActivityStatus.COMPLETED || current.status == ActivityStatus.SKIPPED) return null
            current.copy(status = ActivityStatus.SKIPPED)
        }
        ProgramAction.RESET -> {
            if (current.status != ActivityStatus.COMPLETED && current.status != ActivityStatus.SKIPPED) return null
            current.copy(status = ActivityStatus.UPCOMING)
        }
        ProgramAction.EARLIER, ProgramAction.LATER -> {
            val delta = if (action == ProgramAction.EARLIER) -15 else 15
            if (!entry.canShift(delta)) return null
            current.copy(shiftMinutes = current.shiftMinutes + delta)
        }
        ProgramAction.UP, ProgramAction.DOWN -> return null
    }
    val skippedStops = if (action == ProgramAction.SKIP && entry.type == EntryType.ROUTE) {
        routeParents().filterValues { it == activityId }.keys
    } else emptySet()
    return mapIndexed { position, item ->
        val progress = if (position == index) updated else item.progress
        val status = when {
            progress.activityId in skippedStops && progress.status != ActivityStatus.COMPLETED -> ActivityStatus.SKIPPED
            action == ProgramAction.START && position != index && progress.status == ActivityStatus.IN_PROGRESS &&
                entry.type == EntryType.ROUTE && item.type == EntryType.ROUTE -> ActivityStatus.COMPLETED
            action == ProgramAction.START && position != index &&
                progress.status == ActivityStatus.IN_PROGRESS -> ActivityStatus.PAUSED
            else -> progress.status
        }
        progress.copy(position = position, status = status)
    }
}

private fun minutes(time: String): Int = time.substring(0, 2).toInt() * 60 + time.substring(3).toInt()

private fun shiftedTime(time: String?, delta: Int): String? = time?.let {
    val result = minutes(it) + delta
    String.format(Locale.ROOT, "%02d:%02d", result / 60, result % 60)
}
