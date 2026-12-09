package com.example.tripflow.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ActivityStatus
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProgressDatabaseTest {
    @Test
    fun startingARouteFinishesActiveRoutesInOtherDaysAndTrips() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "progress-test-${UUID.randomUUID()}.db"
        val running = ActivityProgress("route", 0, ActivityStatus.IN_PROGRESS, addedTransfer = true)
        try {
            withDatabase(context, name) { repository ->
                repository.startRoute("other", "day", listOf(running))
                repository.startRoute("trip", "first", listOf(running))
                val saved = repository.startRoute("trip", "second", listOf(running))
                assertEquals(ActivityStatus.COMPLETED, saved["first"]?.single()?.status)
                assertEquals(ActivityStatus.IN_PROGRESS, saved["second"]?.single()?.status)
                assertEquals(ActivityStatus.COMPLETED, repository.load("other")["day"]?.single()?.status)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun reopeningDatabaseRestoresProgressAndKeepsDaysIndependent() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "progress-test-${UUID.randomUUID()}.db"
        val completed = ActivityProgress("visit", 0, ActivityStatus.COMPLETED, shiftMinutes = 15)
        val pause = ActivityProgress("pause", 1, addedPause = true)
        val skipped = ActivityProgress("walk", 0, ActivityStatus.SKIPPED)
        try {
            withDatabase(context, name) { repository ->
                repository.saveDay("trip", "first", listOf(completed, pause))
                repository.saveDay("trip", "second", listOf(skipped))
            }
            withDatabase(context, name) { repository ->
                val saved = repository.load("trip")
                assertEquals(listOf(completed, pause), saved["first"]?.sortedBy { it.position })
                assertEquals(listOf(skipped), saved["second"])
                assertEquals(emptyMap<String, List<ActivityProgress>>(), repository.load("other"))
                repository.saveDay("trip", "first", listOf(completed))
                assertEquals(mapOf("first" to listOf(completed), "second" to listOf(skipped)), repository.load("trip"))
            }
        } finally {
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun resettingATripPreservesEditsAndLeavesOtherTripsAlone() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "progress-test-${UUID.randomUUID()}.db"
        val completed = ActivityProgress("visit", 1, ActivityStatus.COMPLETED, shiftMinutes = 15)
        val active = ActivityProgress("route", 0, ActivityStatus.IN_PROGRESS, addedTransfer = true)
        val deleted = ActivityProgress("old", 2, ActivityStatus.SKIPPED, deleted = true)
        try {
            withDatabase(context, name) { repository ->
                repository.saveDay("trip", "first", listOf(completed, deleted))
                repository.saveDay("trip", "second", listOf(active))
                repository.saveDay("other", "day", listOf(completed))
                repository.resetTrip("trip")
            }
            withDatabase(context, name) { repository ->
                val saved = repository.load("trip")
                assertEquals(
                    listOf(completed, deleted).map { it.copy(status = ActivityStatus.UPCOMING) },
                    saved["first"]?.sortedBy { it.position },
                )
                assertEquals(listOf(active.copy(status = ActivityStatus.UPCOMING)), saved["second"])
                assertEquals(listOf(completed), repository.load("other")["day"])
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    private suspend fun withDatabase(
        context: Context,
        name: String,
        block: suspend (RoomProgressRepository) -> Unit,
    ) {
        val database = Room.databaseBuilder(context, ProgressDatabase::class.java, name).build()
        try {
            block(RoomProgressRepository(database.progressDao()))
        } finally {
            database.close()
        }
    }
}
