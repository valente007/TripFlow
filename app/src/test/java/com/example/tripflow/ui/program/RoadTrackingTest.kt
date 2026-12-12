package com.example.tripflow.ui.program

import com.example.tripflow.integration.location.ROAD_FIX_INTERVAL
import com.example.tripflow.domain.model.DayDistance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoadTrackingTest {
    @Test
    fun keepsTwelveSecondsBetweenRequests() {
        assertEquals(12_000L, ROAD_FIX_INTERVAL)
    }

    @Test
    fun mapsTheSameOffsetOntoCollapsedAndExpandedRoutes() {
        val tracking = RoadTracking(emptyMap(), mapOf("a" to 250.0, "b" to 750.0),
            DayDistance(500.0, 1_000.0, 0), "route", 500.0, 1000.0, paused = false, plannedStop = false)
        assertEquals("route" to 0.5f, tracking.markerFor("route", emptyList()))
        assertEquals("a" to 0.5f, tracking.markerFor("route", listOf("a", "b")))
        assertNull(tracking.markerFor("other", emptyList()))
    }
}
