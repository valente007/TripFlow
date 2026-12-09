package com.example.tripflow.domain.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayTilesTest {
    private val firstRoute = tile("first", EntryType.ROUTE).copy(startTime = "09:00", endTime = "12:00")
    private val secondRoute = tile("second", EntryType.ROUTE)
    private val morning = tile("morning").copy(startTime = "10:00", endTime = "10:30")
    private val stop = tile("stop", routeId = "first")
    private val breakTile = tile("break", EntryType.PAUSE)
    private val day = TripDay("day", "2026-12-10", "Journée", listOf(firstRoute, morning, stop, secondRoute, breakTile))

    @Test
    fun leavingAGroupInsertsTheTileBetweenConsecutiveRoutes() {
        val moved = day.move(day.program(emptyList()), "stop", TileDirection.DOWN)
        assertEquals(listOf("first", "morning", "stop", "second", "break"), moved.ids())
        assertEquals(mapOf("morning" to "first"), moved.routeParents())
        val attached = day.move(moved, "stop", TileDirection.DOWN)
        assertEquals(mapOf("morning" to "first", "stop" to "second"), attached.routeParents())
    }

    @Test
    fun detachingAnInferredStopKeepsItOutsideItsRouteAfterReload() {
        val entries = day.program(emptyList())
        val moved = day.move(entries, "morning", TileDirection.UP)
        assertEquals(listOf("morning", "first", "stop", "second", "break"), moved.ids())
        assertEquals(mapOf("stop" to "first"), moved.routeParents())
        assertEquals("10:00", moved.first().startTime)
        assertNull(moved.moveTile("morning", TileDirection.UP))
    }

    @Test
    fun swapsStopsWithinTheGroupAndMovesTheGroupAsOneTile() {
        val swapped = day.move(day.program(emptyList()), "stop", TileDirection.UP)
        assertEquals(listOf("first", "stop", "morning", "second", "break"), swapped.ids())
        val moved = day.move(swapped, "first", TileDirection.DOWN)
        assertEquals(listOf("second", "first", "stop", "morning", "break"), moved.ids())
        assertEquals(mapOf("stop" to "first", "morning" to "first"), moved.routeParents())
    }

    @Test
    fun movingUpIntoAPrecedingRouteAppendsTheTileToItsStops() {
        val withPause = day.copy(activities = listOf(firstRoute, morning, stop, breakTile, secondRoute))
        val moved = withPause.move(withPause.program(emptyList()), "break", TileDirection.UP)
        assertEquals(listOf("first", "morning", "stop", "break", "second"), moved.ids())
        assertEquals("first", moved.routeParents()["break"])
    }

    @Test
    fun newTitleOnlyTilesAreRestoredAtTheEndWithTheirType() {
        val titleOnlyTiles = EntryType.entries.mapIndexed { index, type ->
            val activity = tile("new-${type.name}", type)
            val edit = ActivityEdit(activity.title, "", null, null, "", activity, addedTile = true)
            ActivityProgress(activity.id, day.activities.size + index, edit = Json.decodeFromString(Json.encodeToString(edit)))
        }
        val entries = day.program(titleOnlyTiles)
        assertEquals(EntryType.entries, entries.takeLast(titleOnlyTiles.size).map { it.type })
        assertEquals(day.activities.map { it.id }, entries.take(day.activities.size).ids())
    }

    private fun TripDay.move(entries: List<ProgramEntry>, id: String, direction: TileDirection): List<ProgramEntry> =
        program(requireNotNull(entries.moveTile(id, direction)).map { progress ->
            progress.copy(edit = progress.edit?.let { Json.decodeFromString(Json.encodeToString(it)) })
        })

    private fun List<ProgramEntry>.ids() = map { it.activity.id }

    private fun tile(id: String, type: EntryType = EntryType.ACTIVITY, routeId: String? = null) =
        TripActivity(id, id, emptyList(), type = type, routeId = routeId)
}
