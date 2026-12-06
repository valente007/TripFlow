package com.example.tripflow.domain.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ActivityStatus { UPCOMING, IN_PROGRESS, PAUSED, COMPLETED, SKIPPED }

enum class ProgramAction { START, PAUSE, FINISH, SKIP, RESET, EARLIER, LATER, UP, DOWN }

data class ActivityProgress(
    val activityId: String,
    val position: Int,
    val status: ActivityStatus = ActivityStatus.UPCOMING,
    val shiftMinutes: Int = 0,
    val addedPause: Boolean = false,
)

data class ProgramEntry(val activity: TripActivity, val progress: ActivityProgress) {
    val startTime = shiftedTime(activity.startTime, progress.shiftMinutes)
    val endTime = shiftedTime(activity.endTime, progress.shiftMinutes)

    fun canShift(delta: Int): Boolean {
        val times = listOfNotNull(startTime, endTime)
        return !activity.fixed && times.isNotEmpty() &&
            times.all { minutes(it) + delta in 0 until 24 * 60 }
    }
}

fun Trip.initialDay(now: Date = Date()): TripDay? {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone(timezone)
    }.format(now)
    return days.firstOrNull { it.date == today }
        ?: days.filter { it.date > today }.minByOrNull { it.date }
        ?: days.maxByOrNull { it.date }
}

fun TripDay.program(saved: List<ActivityProgress>): List<ProgramEntry> {
    val byId = saved.associateBy { it.activityId }
    val original = activities.mapIndexed { index, activity ->
        ProgramEntry(activity, byId[activity.id] ?: ActivityProgress(activity.id, index))
    }
    val pauses = saved.filter { it.addedPause && original.none { entry -> entry.activity.id == it.activityId } }
        .map { ProgramEntry(TripActivity(it.activityId, "", emptyList()), it) }
    return (original + pauses).sortedBy { it.progress.position }
}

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
        ProgramAction.FINISH, ProgramAction.SKIP -> {
            if (current.status == ActivityStatus.COMPLETED || current.status == ActivityStatus.SKIPPED) return null
            current.copy(status = if (action == ProgramAction.FINISH) ActivityStatus.COMPLETED else ActivityStatus.SKIPPED)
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
    return mapIndexed { position, item ->
        val progress = if (position == index) updated else item.progress
        val status = if (action == ProgramAction.START && position != index &&
            progress.status == ActivityStatus.IN_PROGRESS
        ) ActivityStatus.PAUSED else progress.status
        progress.copy(position = position, status = status)
    }
}

private fun minutes(time: String): Int = time.substring(0, 2).toInt() * 60 + time.substring(3).toInt()

private fun shiftedTime(time: String?, delta: Int): String? = time?.let {
    val result = minutes(it) + delta
    String.format(Locale.ROOT, "%02d:%02d", result / 60, result % 60)
}
