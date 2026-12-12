package com.example.tripflow.integration.maps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewViewportTest {
    @Test
    fun fitsBothEndsAndWrapsTilesAcrossAntimeridian() {
        val points = listOf(179.9 to 49.0, -179.9 to 49.0)
        val frame = PreviewViewport(points, 360, 180)

        assertTrue(frame.zoom > 8)
        assertTrue(frame.tiles.any { it.tile.x == 0 })
        assertTrue(frame.tiles.any { it.tile.x == frame.tilesPerSide - 1 })
        points.forEach {
            val point = frame.project(it)
            assertTrue((point.x - frame.left) * frame.scale in 0.0..360.0)
            assertEquals(90.0, (point.y - frame.top) * frame.scale, 0.01)
        }
    }

    @Test
    fun singlePointDoesNotRequireUnboundedZoomOrTiles() {
        val frame = PreviewViewport(listOf(0.0 to 90.0), 360, 180)

        assertEquals(17, frame.zoom)
        assertTrue(frame.tiles.isNotEmpty())
        assertTrue(frame.tiles.size <= 6)
        assertTrue(frame.tiles.all { it.tile.y in 0 until frame.tilesPerSide })
    }
}
