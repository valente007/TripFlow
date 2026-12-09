package com.example.tripflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WaypointAlertTest {
    private val waypoint = TripActivity("stop", "Étape", emptyList(), type = EntryType.WAYPOINT)

    @Test
    fun usesRoadModeDefaultWhenThePackOmitsTheDistance() {
        assertEquals(100, waypoint.waypointAlertMeters(RoadMode.WALKING))
        assertEquals(200, waypoint.waypointAlertMeters(RoadMode.CYCLING))
        assertEquals(1_500, waypoint.waypointAlertMeters(RoadMode.MOTORCYCLE))
        assertEquals(2_000, waypoint.waypointAlertMeters(RoadMode.DRIVING))
    }

    @Test
    fun keepsExplicitDistanceAndOnlyAppliesDefaultsToRoadTripWaypoints() {
        assertEquals(5_000, waypoint.copy(alertMeters = 5_000).waypointAlertMeters(RoadMode.DRIVING))
        assertEquals(200, waypoint.copy(alertMeters = 200).waypointAlertMeters(RoadMode.DRIVING))
        assertNull(waypoint.waypointAlertMeters(null))
        assertNull(waypoint.copy(type = EntryType.ACTIVITY).waypointAlertMeters(RoadMode.CYCLING))
    }
}
