package com.example.tripflow.domain.model

internal class VisitDetection {
    private var nearReadings = 0
    private var farReadings = 0

    fun observe(distanceMeters: Double): Boolean {
        if (nearReadings < 2) {
            nearReadings = if (distanceMeters <= 100) nearReadings + 1 else 0
        } else {
            farReadings = if (distanceMeters >= 200) farReadings + 1 else 0
        }
        return farReadings >= 2
    }
}

internal val ProgramEntry.canRecordVisit: Boolean
    get() = type != EntryType.ROUTE && type != EntryType.TRANSFER && activity.location?.latitude != null &&
        activity.location.longitude != null &&
        progress.status in listOf(ActivityStatus.UPCOMING, ActivityStatus.IN_PROGRESS, ActivityStatus.PAUSED)
