package com.example.tripflow.domain.model

import com.example.tripflow.data.local.DemoTripRepository
import java.util.Date
import kotlinx.serialization.json.Json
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
    fun startingAnotherRouteFinishesOnlyTheRunningRoute() {
        val routes = listOf(first, second, fixed).map { it.copy(type = EntryType.ROUTE) }
        val itinerary = day.copy(activities = routes)
        val started = itinerary.program(emptyList()).applyAction("first", ProgramAction.START)!!
        val result = itinerary.program(started).applyAction("second", ProgramAction.START)!!
        assertEquals(
            listOf(ActivityStatus.COMPLETED, ActivityStatus.IN_PROGRESS, ActivityStatus.UPCOMING),
            result.map { it.status },
        )
    }

    @Test
    fun skippedAndCompletedAreDistinctAndCanBeReactivated() {
        val original = day.program(emptyList())
        assertNull(original.applyAction("first", ProgramAction.FINISH))
        assertEquals(ActivityStatus.COMPLETED,
            original.applyAction("first", ProgramAction.MARK_COMPLETE)?.first()?.status)
        val ignored = day.program(requireNotNull(original.applyAction("first", ProgramAction.SKIP)))
        assertNull(ignored.applyAction("first", ProgramAction.MARK_COMPLETE))
        val started = original.applyAction("first", ProgramAction.START)!!
        val completed = day.program(started).applyAction("first", ProgramAction.FINISH)!!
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
    fun localEditsAndDeletionsAreReflectedInTheProgram() {
        val edit = ActivityEdit("Visite guidée", "Billets prêts", "10:30", null, "Musée")
        val entries = day.program(listOf(
            ActivityProgress("first", 0, deleted = true),
            ActivityProgress("second", 1, edit = edit),
        ))
        assertEquals(listOf("second", "fixed"), entries.map { it.activity.id })
        assertEquals("Visite guidée", entries.first().activity.title)
        assertEquals("Musée", entries.first().activity.location?.name)
        assertEquals("10:30", entries.first().startTime)
        assertNull(entries.first().endTime)
        assertEquals("11:00", day.activities[1].endTime)
    }

    @Test
    fun detailedEditsRoundTripAndLegacyEditsStillLoad() {
        val legacy = Json.decodeFromString<ActivityEdit>(
            """{"title":"Visite","comment":"","startTime":null,"endTime":null,"place":""}""",
        )
        assertNull(legacy.details)
        val photo = "images/musee.jpg"
        val edited = second.copy(
            description = "Nouveau commentaire de visite",
            location = TripLocation("Musée", address = "Rue du port", latitude = 49.0, longitude = 0.1),
            practicalInfo = "Entrée côté cour",
            image = photo,
            actions = listOf(TripAction(ActionType.WEBSITE, "Réserver", url = "https://example.org/reserver")),
            type = EntryType.PAUSE,
        )
        val edit = legacy.copy(details = edited)
        assertTrue(edit.isValid())
        val restored = Json.decodeFromString<ActivityEdit>(Json.encodeToString(edit))
        val entry = day.program(listOf(ActivityProgress("second", 1, edit = restored)))[1]
        assertEquals(EntryType.PAUSE, entry.type)
        assertEquals(edited.location, entry.activity.location)
        assertEquals(edited.actions, entry.activity.actions)
        assertEquals(photo, entry.activity.image)
        assertFalse(edit.copy(details = edited.copy(image = "images/../outside.jpg")).isValid())
        assertFalse(edit.copy(details = edited.copy(location = TripLocation("Musée", latitude = 49.0))).isValid())
    }

    @Test
    fun transferOverlapsOnlyWhenTimeRangesShareTime() {
        val edit = ActivityEdit("Trajet", "", "11:00", "12:00", "")
        val transfer = ActivityProgress("transfer", 2, edit = edit, addedTransfer = true)
        val touching = day.program(listOf(transfer))
        assertFalse(touching.overlaps(touching.first { it.progress.addedTransfer }))
        val overlapping = day.program(listOf(transfer.copy(edit = edit.copy(startTime = "10:50"))))
        assertTrue(overlapping.overlaps(overlapping.first { it.progress.addedTransfer }))
        assertFalse(edit.copy(startTime = "12:01").isValid())
    }

    @Test
    fun routeIncludesTimeBoundActivityAndExplicitUntimedWaypoint() {
        val route = TripActivity("route", "Trajet", emptyList(), startTime = "09:00", endTime = "12:00",
            type = EntryType.ROUTE)
        val point = TripActivity("point", "Repère", emptyList(), type = EntryType.WAYPOINT, routeId = "route")
        val entries = day.copy(activities = day.activities + route + point).program(emptyList())
        assertEquals(mapOf("second" to "route", "point" to "route"), entries.routeParents())
    }

    @Test
    fun skippingRouteSkipsItsUnfinishedChildrenOnly() {
        val route = TripActivity("route", "Trajet", emptyList(), startTime = "09:00", endTime = "12:00",
            type = EntryType.ROUTE)
        val point = TripActivity("point", "Repère", emptyList(), type = EntryType.WAYPOINT, routeId = "route")
        val completed = TripActivity("done", "Visite terminée", emptyList(), routeId = "route")
        val withRoute = day.copy(activities = day.activities + route + point + completed)
        val entries = withRoute.program(listOf(ActivityProgress("done", 5, ActivityStatus.COMPLETED)))
        val result = entries.applyAction("route", ProgramAction.SKIP)!!.associate { it.activityId to it.status }
        assertEquals(ActivityStatus.SKIPPED, result["route"])
        assertEquals(ActivityStatus.SKIPPED, result["point"])
        assertEquals(ActivityStatus.SKIPPED, result["second"])
        assertEquals(ActivityStatus.COMPLETED, result["done"])
        assertEquals(ActivityStatus.UPCOMING, result["fixed"])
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
