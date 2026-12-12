package com.example.tripflow.ui

import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.DayStatus
import com.example.tripflow.domain.model.EntryType
import com.example.tripflow.domain.model.Trip
import com.example.tripflow.domain.model.TripActivity
import com.example.tripflow.domain.model.TripDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgramDayStatusTest {
    private val route = TripActivity("route", "Trajet", emptyList(), type = EntryType.ROUTE)
    private val first = TripDay("a", "2026-12-12", "Jour 1", listOf(route))
    private val second = TripDay("b", "2026-12-13", "Jour 2", listOf(route))
    private val trip = Trip("test", "Voyage", "FR", "Europe/Paris", listOf(first, second), emptyList(), emptyList())

    @Test
    fun aPausedDayReservesItsPlaceWithoutRemainingActiveForGps() {
        val state = ProgramState(
            trip, second,
            progress = mapOf(first.id to listOf(ActivityProgress(route.id, 0, ActivityStatus.IN_PROGRESS))),
            dayStatuses = mapOf(first.id to DayStatus.PAUSED),
        )

        assertEquals(first, state.openDay)
        assertNull(state.activeDay)
        assertEquals(DayStatus.UPCOMING, state.dayStatus(second))
        assertEquals(first, state.copy(dayStatuses = mapOf(first.id to DayStatus.IN_PROGRESS)).activeDay)
    }

    @Test
    fun reachingTheFinalTileClosesAnExplicitlyStartedDay() {
        val state = ProgramState(
            trip, first,
            progress = mapOf(first.id to listOf(ActivityProgress(route.id, 0, ActivityStatus.COMPLETED))),
            dayStatuses = mapOf(first.id to DayStatus.IN_PROGRESS),
        )

        assertEquals(DayStatus.FINISHED, state.dayStatus(first))
        assertNull(state.openDay)
    }

    @Test
    fun closingADayCompletesSkippedAndUpcomingTilesAndPreservesDeletions() {
        val stop = TripActivity("stop", "Étape", emptyList())
        val removed = TripActivity("removed", "Supprimée", emptyList())
        val day = first.copy(activities = listOf(route, stop, removed))
        val deleted = ActivityProgress(removed.id, 2, deleted = true)
        val state = ProgramState(
            trip.copy(days = listOf(day)), day,
            progress = mapOf(day.id to listOf(ActivityProgress(route.id, 0, ActivityStatus.SKIPPED), deleted)),
        )

        val completed = state.completedDayRows(day)
        assertEquals(listOf(ActivityStatus.COMPLETED, ActivityStatus.COMPLETED),
            completed.filterNot { it.deleted }.map { it.status })
        assertEquals(deleted, completed.single { it.deleted })
    }
}
