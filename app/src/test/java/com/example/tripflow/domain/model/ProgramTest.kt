package com.example.tripflow.domain.model

import com.example.tripflow.data.local.DemoTripRepository
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

class ProgramTest {
    private val first = TripActivity("first", "Départ", emptyList(), startTime = "00:05")
    private val second = TripActivity("second", "Visite", emptyList(), startTime = "10:00", endTime = "11:00")
    private val fixed = TripActivity("fixed", "Réservation", emptyList(), startTime = "14:00", fixed = true)
    private val day = TripDay("day", "2027-06-01", "Programme", listOf(first, second, fixed))

    @Test
    fun startingAnotherActivityPausesThePreviousOne() {
        val started = day.program(emptyList()).applyAction("first", ProgramAction.START)!!
        val continued = day.program(started).applyAction("second", ProgramAction.START)!!
        assertEquals(ActivityStatus.PAUSED, continued.first().status)
        assertEquals(ActivityStatus.IN_PROGRESS, continued[1].status)
    }

    @Test
    fun skippedAndCompletedAreDistinctAndCanBeReactivated() {
        val completed = day.program(emptyList()).applyAction("first", ProgramAction.FINISH)!!
        val skipped = day.program(completed).applyAction("second", ProgramAction.SKIP)!!
        assertEquals(ActivityStatus.COMPLETED, skipped.first().status)
        assertEquals(ActivityStatus.SKIPPED, skipped[1].status)
        val restored = day.program(skipped).applyAction("second", ProgramAction.RESET)!!
        assertEquals(ActivityStatus.UPCOMING, restored[1].status)
    }

    @Test
    fun fixedReservationsAndDayBoundariesAreProtected() {
        val original = day.program(emptyList())
        assertNull(original.applyAction("fixed", ProgramAction.LATER))
        assertNull(original.applyAction("second", ProgramAction.DOWN))
        assertNull(original.applyAction("first", ProgramAction.EARLIER))
        val moved = original.applyAction("second", ProgramAction.UP)!!
        assertEquals(listOf("second", "first", "fixed"), day.program(moved).map { it.activity.id })
        val shifted = day.program(moved).applyAction("second", ProgramAction.LATER)!!
        assertEquals("10:15", day.program(shifted).first().startTime)
        assertEquals("11:15", day.program(shifted).first().endTime)
    }

    @Test
    fun savedPauseAppearsWithoutAnImportedActivity() {
        val program = day.program(listOf(ActivityProgress("pause", 3, addedPause = true)))
        assertTrue(program.last().progress.addedPause)
        assertNull(program.last().startTime)
    }

    @Test
    fun initialDayUsesTripTimeZoneAndFallsBackToNextOrLastDay() {
        val trip = DemoTripRepository.getActiveTrip().copy(timezone = "Pacific/Kiritimati")
        assertEquals(trip.days.first(), trip.initialDay(Date(0)))
        val juneFirstUtcAtNoon = 1811851200000L
        assertEquals(trip.days.last(), trip.initialDay(Date(juneFirstUtcAtNoon)))
        assertEquals(trip.days.last(), trip.initialDay(Date(2000000000000L)))
    }
}
