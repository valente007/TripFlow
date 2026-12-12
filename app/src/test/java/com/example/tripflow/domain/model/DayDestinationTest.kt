package com.example.tripflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayDestinationTest {
    @Test
    fun ignoresTrailingSkippedTileAndKeepsRouteChildrenInsideTheirRoute() {
        val route = TripActivity("route", "Trajet", emptyList(), type = EntryType.ROUTE)
        val waypoint = TripActivity("waypoint", "Passage", emptyList(), type = EntryType.WAYPOINT, routeId = "route")
        val hotel = TripActivity("hotel", "Hôtel", emptyList(), type = EntryType.LODGING)
        val entries = listOf(
            ProgramEntry(route, ActivityProgress("route", 0)),
            ProgramEntry(waypoint, ActivityProgress("waypoint", 1)),
            ProgramEntry(hotel, ActivityProgress("hotel", 2)),
        )

        assertEquals("hotel", entries.dayDestination()?.activity?.id)
        val skipped = requireNotNull(entries.applyAction("hotel", ProgramAction.SKIP))
        assertEquals("route", TripDay("day", "2026-12-12", "Jour", listOf(route, waypoint, hotel))
            .program(skipped).dayDestination()?.activity?.id)
        assertNull(entries.map { it.copy(progress = it.progress.copy(status = ActivityStatus.SKIPPED)) }
            .dayDestination())
    }
}
