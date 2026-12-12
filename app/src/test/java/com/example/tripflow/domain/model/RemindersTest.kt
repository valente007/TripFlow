package com.example.tripflow.domain.model

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val first = TripActivity("first", "Départ", emptyList(), startTime = "08:00")
    private val booking = TripActivity("booking", "Visite", emptyList(), startTime = "10:00", fixed = true)
    private val optional = TripActivity("optional", "Option", emptyList(), startTime = "07:00", optional = true)
    private val day = TripDay("day", "2027-06-01", "Journée", listOf(booking, first, optional))
    private val trip = Trip("id", "Voyage", "TH", "Asia/Bangkok", listOf(day), emptyList(), emptyList())
    private val enabled = ReminderSettings(enabled = true)

    @Test
    fun remindersAreOffUntilTheUserOptsIn() {
        assertEquals(ReminderPlan(emptyList(), null), trip.reminderPlan(emptyMap(), ReminderSettings(), 0, emptySet()))
    }

    @Test
    fun adjustsDepartureTimeInTheTripTimeZoneAndIgnoresEarlierOptionalActivity() {
        val now = ms("2027-06-01T00:50:00Z")
        val progress = mapOf(day.id to listOf(ActivityProgress(first.id, 0, shiftMinutes = 15)))
        assertEquals(ms("2027-06-01T01:00:00Z"), trip.reminderPlan(progress, enabled, now, emptySet()).nextAt)

        val plan = trip.reminderPlan(progress, enabled, ms("2027-06-01T01:05:00Z"), emptySet())
        assertEquals(ReminderKind.DEPARTURE, plan.due.single().kind)
        assertEquals("08:15", plan.due.single().localTime)
        assertEquals(ms("2027-06-01T02:30:00Z"), plan.nextAt)
    }

    @Test
    fun suppressesDeliveredFinishedAndExpiredBookings() {
        val now = ms("2027-06-01T02:40:00Z")
        val reminder = trip.reminderPlan(emptyMap(), enabled, now, emptySet()).due.single()
        assertEquals(ReminderKind.BOOKING, reminder.kind)
        assertTrue(trip.reminderPlan(emptyMap(), enabled, now, setOf(reminder.id)).due.isEmpty())
        val skipped = mapOf(day.id to listOf(ActivityProgress(booking.id, 0, status = ActivityStatus.SKIPPED)))
        assertTrue(trip.reminderPlan(skipped, enabled, now, emptySet()).due.isEmpty())
        assertTrue(trip.reminderPlan(emptyMap(), enabled, reminder.startsAt, emptySet()).due.isEmpty())
    }

    @Test
    fun aFixedFirstActivityGetsOneReminderWhenBothCategoriesAreEnabled() {
        val onlyBooking = trip.copy(days = listOf(day.copy(activities = listOf(booking))))
        val before = ms("2027-06-01T02:50:00Z")
        val plan = onlyBooking.reminderPlan(emptyMap(), enabled, before, emptySet())
        assertEquals(ReminderKind.BOOKING, plan.due.single().kind)
        assertNull(plan.nextAt)
        assertEquals(ReminderKind.DEPARTURE,
            onlyBooking.reminderPlan(emptyMap(), enabled.copy(bookings = false), before, emptySet()).due.single().kind)
    }

    @Test
    fun nearbyUsesConfiguredRadiusAndWaitsAnHourBetweenAlerts() {
        val location = TripLocation("Départ", latitude = 0.0, longitude = 0.0)
        val point = NearbyPoint("Cafés", TripLocation("Café", latitude = 0.0, longitude = 0.003))
        val localTrip = trip.copy(nearbyPoints = listOf(point))
        val now = ms("2027-06-01T02:50:00Z")
        assertNull(localTrip.nearbyReminder(location, enabled, now, 0))
        assertNull(localTrip.nearbyReminder(location, enabled.copy(nearby = true, radiusMeters = 200), now, 0))
        val nearby = enabled.copy(nearby = true)
        assertEquals(point, localTrip.nearbyReminder(location, nearby, now, now - 60 * 60_000L)?.point)
        assertNull(localTrip.nearbyReminder(location, nearby, now, now - 30 * 60_000L))
    }

    @Test
    fun schedulesAtArrivalInTravelTimeZoneAndSkipsIgnoredTrailingTiles() {
        val route = TripActivity("route", "Arrivée", emptyList(), type = EntryType.ROUTE,
            startTime = "15:00", endTime = "17:45")
        val editedDay = day.copy(activities = listOf(route, optional))
        val travel = trip.copy(days = listOf(editedDay))
        val progress = mapOf(day.id to listOf(
            ActivityProgress(route.id, 0, ActivityStatus.IN_PROGRESS, shiftMinutes = 15),
            ActivityProgress(optional.id, 1, ActivityStatus.SKIPPED),
        ))
        val at = ms("2027-06-01T11:00:00Z")

        val reminder = travel.dayArrivalReminder(progress, emptyMap(), null, at - 1)!!
        assertEquals("18:00", reminder.localTime)
        assertEquals(at, reminder.at)
        assertEquals(reminder, travel.dayArrivalReminder(progress, emptyMap(), null, at))
        assertNull(travel.dayArrivalReminder(progress, mapOf(day.id to DayStatus.PAUSED), null, at))
        assertNull(travel.dayArrivalReminder(progress, mapOf(day.id to DayStatus.FINISHED), null, at))
    }

    @Test
    fun usesHotelCheckInStartAndDoesNotRemindForAnUnstartedDay() {
        val hotel = TripActivity("hotel", "Hôtel", emptyList(), type = EntryType.LODGING,
            startTime = "19:00", endTime = "20:00")
        val travel = trip.copy(days = listOf(day.copy(activities = listOf(hotel))))
        val at = ms("2027-06-01T12:00:00Z")
        val started = mapOf(day.id to DayStatus.IN_PROGRESS)

        assertNull(travel.dayArrivalReminder(emptyMap(), emptyMap(), null, at))
        assertEquals(at, travel.dayArrivalReminder(emptyMap(), started, null, at)?.at)
        assertNull(travel.dayArrivalReminder(emptyMap(), started, null, at + 6 * 60 * 60_000L))
    }
    private fun ms(value: String) = Instant.parse(value).toEpochMilli()
}
