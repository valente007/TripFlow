package com.example.tripflow.domain.model

internal data class DayDistance(
    val creditedMeters: Double,
    val knownTotalMeters: Double?,
    val unknownRoutes: Int,
)

internal fun List<ProgramEntry>.dayDistance(
    traceLengths: Map<String, Double>,
    activeRouteId: String? = null,
    routePosition: Double? = null,
): DayDistance {
    var credited = 0.0
    var total: Double? = null
    var unknown = 0
    for (entry in this) {
        if (entry.type != EntryType.ROUTE || entry.progress.status == ActivityStatus.SKIPPED) continue
        val id = entry.activity.id
        val trace = traceLengths[id]
        val length = trace ?: entry.activity.distanceMeters?.toDouble()
        if (length == null) {
            unknown++
            continue
        }
        total = (total ?: 0.0) + length
        if (entry.progress.status == ActivityStatus.COMPLETED) {
            credited += length
        } else if (id == activeRouteId && trace != null && routePosition != null) {
            credited += routePosition.coerceIn(0.0, trace)
        }
    }
    return DayDistance(credited, total, unknown)
}
