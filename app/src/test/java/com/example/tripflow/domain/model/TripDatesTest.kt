package com.example.tripflow.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TripDatesTest {
    private val trip = Trip(
        id = "test", name = "Test", country = "FR", timezone = "Europe/Paris",
        nearbyServices = emptyList(), transportModes = emptyList(),
        days = listOf(
            TripDay("a", "2026-12-30", "A", emptyList()),
            TripDay("b", "2026-12-31", "B", emptyList()),
            TripDay("c", "2027-01-02", "C", emptyList()),
        ),
    )

    @Test
    fun reschedulingOneDayCanKeepTwoDaysOnTheSameDate() {
        val updated = requireNotNull(trip.changeDayDate("a", LocalDate.of(2026, 12, 31), false))
        assertEquals(listOf("2026-12-31", "2026-12-31", "2027-01-02"), updated.days.map { it.date })
        assertEquals(listOf("a", "b", "c"), updated.days.map { it.id })
    }

    @Test
    fun shiftsOnlyFollowingDaysWithoutChangingTheGaps() {
        val updated = requireNotNull(trip.changeDayDate("b", LocalDate.of(2027, 1, 2), true))
        assertEquals(listOf("2026-12-30", "2027-01-02", "2027-01-04"), updated.days.map { it.date })
    }

    @Test
    fun anOverrideForOneModeDoesNotChangeTheOthers() {
        val settings = ReminderSettings(waypointRadii = mapOf(RoadMode.DRIVING to 5_000))
        val point = TripActivity("point", "Point", emptyList(), type = EntryType.WAYPOINT)
        assertEquals(5_000, settings.waypointRadius(point, RoadMode.DRIVING))
        assertEquals(200, settings.waypointRadius(point, RoadMode.CYCLING))
    }
}
