package com.example.tripflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayDistanceTest {
    @Test
    fun combinesFinishedPlannedDistanceAndLiveTraceAcrossTravelModes() {
        val entries = listOf(
            route("walk", ActivityStatus.COMPLETED, 2_500, RoadMode.WALKING),
            route("cycle", ActivityStatus.IN_PROGRESS, 10_000, RoadMode.CYCLING),
            route("car", ActivityStatus.UPCOMING, null, RoadMode.DRIVING),
            route("motorcycle", ActivityStatus.SKIPPED, 500, RoadMode.MOTORCYCLE),
        )

        val distance = entries.dayDistance(mapOf("cycle" to 12_000.0), "cycle", 4_000.0)

        assertEquals(6_500.0, distance.creditedMeters, 0.0)
        assertEquals(14_500.0, distance.knownTotalMeters)
        assertEquals(1, distance.unknownRoutes)
    }

    @Test
    fun usesCompletionWithoutGpsAndReportsMissingDistances() {
        val known = route("known", ActivityStatus.UPCOMING, 2_500, RoadMode.DRIVING)
        val unknown = route("unknown", ActivityStatus.COMPLETED, null, RoadMode.WALKING)
        assertEquals(0.0, listOf(known).dayDistance(emptyMap()).creditedMeters, 0.0)
        assertEquals(2_500.0, listOf(known.copy(progress = known.progress.copy(status = ActivityStatus.COMPLETED)))
            .dayDistance(emptyMap()).creditedMeters, 0.0)
        assertNull(listOf(unknown).dayDistance(emptyMap()).knownTotalMeters)
    }

    private fun route(id: String, status: ActivityStatus, meters: Int?, mode: RoadMode) = ProgramEntry(
        TripActivity(id, id, emptyList(), type = EntryType.ROUTE, roadMode = mode, distanceMeters = meters),
        ActivityProgress(id, 0, status),
    )
}
