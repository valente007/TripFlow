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
)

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
