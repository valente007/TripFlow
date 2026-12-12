package com.example.tripflow.domain.model

import org.junit.Assert.*
import org.junit.Test

class RoadMotionTest {
    private fun fix(meters: Double) = TripLocation("", latitude = meters / 111_195, longitude = 0.0)

    @Test
    fun stationaryDriftPausesAndTwoFixesConfirmResumption() {
        val motion = RoadMotion(RoadMode.WALKING)
        assertTrue(motion.observe(fix(0.0), 5f, 0))
        for (now in 12_000L..60_000L step 12_000L) {
            assertFalse(motion.observe(fix(4.0), 5f, now))
        }
        assertTrue(motion.paused)
        assertFalse(motion.observe(fix(50.0), 5f, 72_000))
        assertFalse(motion.observe(fix(1.0), 5f, 84_000))
        assertFalse(motion.observe(fix(20.0), 5f, 96_000))
        assertTrue(motion.observe(fix(28.0), 5f, 108_000))
        assertFalse(motion.paused)
    }

    @Test
    fun looseFixesAndTimeAwayDoNotStartAnAutomaticPause() {
        val motion = RoadMotion(RoadMode.DRIVING)
        assertTrue(motion.observe(fix(0.0), 8f, 0))
        assertFalse(motion.observe(fix(70.0), 50f, 12_000))
        motion.interrupt()
        assertFalse(motion.observe(fix(3.0), 8f, 90_000))
        assertFalse(motion.paused)
    }

    @Test
    fun destinationNeedsTwoAccurateFixesAndTheEndOfTheTrace() {
        val arrival = RouteArrival()
        assertFalse(arrival.observe(20.0, 5f, 0.0, 1_000.0))
        assertFalse(arrival.observe(20.0, 5f, 940.0, 1_000.0))
        assertFalse(arrival.observe(null, null, null, 1_000.0))
        assertFalse(arrival.observe(20.0, 5f, 950.0, 1_000.0))
        assertTrue(arrival.observe(20.0, 5f, 965.0, 1_000.0))
    }

    @Test
    fun routeModeAndLiveOverrideTakePriorityWhereDefined() {
        val route = TripActivity("route", "Vélo", emptyList(), type = EntryType.ROUTE, roadMode = RoadMode.CYCLING)
        val point = TripActivity("point", "Étape", emptyList(), type = EntryType.WAYPOINT)
        assertEquals(RoadMode.CYCLING, route.routeRoadMode(RoadMode.DRIVING))
        assertEquals(2_000, ReminderSettings().waypointRadius(point, RoadMode.DRIVING))
        assertEquals(1_000, ReminderSettings(waypointRadii = mapOf(RoadMode.DRIVING to 1_000)).waypointRadius(point, RoadMode.DRIVING))
    }
}
