package com.example.tripflow.domain.model

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

internal data class ReminderSettings(
    val enabled: Boolean = false,
    val bookings: Boolean = true,
    val departures: Boolean = true,
    val nearby: Boolean = false,
    val radiusMeters: Int = 500,
    val waypointRadiusMeters: Int? = null,
    val waypointRadii: Map<RoadMode, Int> = emptyMap(),
)

internal fun ReminderSettings.waypointRadius(point: TripActivity, mode: RoadMode?): Int? =
    if (mode == null) waypointRadiusMeters ?: point.waypointAlertMeters(null)
    else waypointRadii[mode] ?: point.waypointAlertMeters(mode)

internal enum class ReminderKind { BOOKING, DEPARTURE }

internal data class TimedReminder(
    val id: String,
    val kind: ReminderKind,
    val activity: String,
    val localTime: String,
    val startsAt: Long,
) {
    val remindAt: Long get() = startsAt - if (kind == ReminderKind.BOOKING) 30 * 60_000L else 15 * 60_000L
}

internal data class ReminderPlan(val due: List<TimedReminder>, val nextAt: Long?)

internal fun Trip.reminderPlan(
    progress: Map<String, List<ActivityProgress>>,
    settings: ReminderSettings,
    now: Long,
    delivered: Set<String>,
): ReminderPlan {
    if (!settings.enabled || (!settings.bookings && !settings.departures)) return ReminderPlan(emptyList(), null)
    val parser = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone(timezone)
        isLenient = false
    }
    val reminders = days.flatMap { day ->
        val entries = day.program(progress[day.id].orEmpty()).filter {
            it.startTime != null && !it.progress.addedPause
        }
        val departure = entries.filterNot { it.activity.optional }.minByOrNull { it.startTime.orEmpty() }
        entries.mapNotNull { entry ->
            if (entry.progress.status != ActivityStatus.UPCOMING) return@mapNotNull null
            val kind = when {
                settings.bookings && entry.activity.fixed -> ReminderKind.BOOKING
                settings.departures && entry == departure -> ReminderKind.DEPARTURE
                else -> return@mapNotNull null
            }
            val time = entry.startTime ?: return@mapNotNull null
            val startsAt = runCatching { parser.parse("${day.date} $time")?.time }.getOrNull()
                ?: return@mapNotNull null
            if (startsAt <= now) return@mapNotNull null
            val reminderId = "${id.length}:$id:${entry.activity.id.length}:${entry.activity.id}:${day.date}"
            TimedReminder(reminderId, kind, entry.activity.title, time, startsAt)
                .takeUnless { reminderId in delivered }
        }
    }
    return ReminderPlan(
        reminders.filter { it.remindAt <= now }.sortedBy { it.startsAt },
        reminders.filter { it.remindAt > now }.minOfOrNull { it.remindAt },
    )
}

internal data class DayArrivalReminder(
    val id: String,
    val dayId: String,
    val dayTitle: String,
    val localTime: String,
    val at: Long,
)

internal fun Trip.dayArrivalReminder(
    progress: Map<String, List<ActivityProgress>>,
    statuses: Map<String, DayStatus>,
    followedDayId: String?,
    now: Long,
): DayArrivalReminder? {
    val day = days.firstOrNull {
        it.currentStatus(progress[it.id].orEmpty(), statuses[it.id], it.id == followedDayId) in
            listOf(DayStatus.IN_PROGRESS, DayStatus.PAUSED)
    } ?: return null
    val saved = progress[day.id].orEmpty()
    if (day.currentStatus(saved, statuses[day.id], day.id == followedDayId) != DayStatus.IN_PROGRESS) return null
    val destination = day.program(saved).dayDestination() ?: return null
    val localTime = if (destination.type == EntryType.ROUTE) destination.endTime
        else destination.startTime ?: destination.endTime
    if (localTime == null) return null
    val parser = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone(timezone)
        isLenient = false
    }
    val at = runCatching { parser.parse("${day.date} $localTime")?.time }.getOrNull() ?: return null
    if (now - at >= 6 * 60 * 60_000L) return null
    val reminderId = "day-arrival:${id.length}:$id:${day.id.length}:${day.id}:$at"
    return DayArrivalReminder(reminderId, day.id, day.title, localTime, at)
}
internal fun Trip.nearbyReminder(
    position: TripLocation,
    settings: ReminderSettings,
    now: Long,
    lastDelivered: Long,
): NearbyResult? {
    if (!settings.enabled || !settings.nearby || now - lastDelivered < 60 * 60_000L) return null
    return nearbyResults(null, position).firstOrNull {
        it.distanceMeters != null && it.distanceMeters <= settings.radiusMeters
    }
}
