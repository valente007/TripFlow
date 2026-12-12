package com.example.tripflow.integration.maps

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.tan

internal data class MapPoint(val x: Double, val y: Double) {
    fun moved(dx: Float, dy: Float) = MapPoint((x + dx).mod(1.0), (y + dy).coerceIn(0.0, 1.0))

    companion object {
        fun fromCoordinates(longitude: Double, latitude: Double): MapPoint {
            val radians = Math.toRadians(latitude.coerceIn(-85.05112878, 85.05112878))
            return MapPoint((longitude + 180) / 360, (1 - ln(tan(PI / 4 + radians / 2)) / PI) / 2)
        }
    }
}
internal data class PlacedTile(val tile: MapTile, val x: Int, val y: Int)

internal class PreviewViewport(points: List<Pair<Double, Double>>, width: Int, height: Int) {
    private val reference = points.first().first
    private val projected = points.map(::project)
    private val xMin = projected.minOf { it.x }
    private val xMax = projected.maxOf { it.x }
    private val yMin = projected.minOf { it.y }
    private val yMax = projected.maxOf { it.y }
    val scale = minOf(
        (width * 0.84) / (xMax - xMin).coerceAtLeast(1e-8),
        (height * 0.72) / (yMax - yMin).coerceAtLeast(1e-8),
        256.0 * (1 shl 17),
    )
    val left = (xMin + xMax) / 2 - width / (2 * scale)
    val top = (yMin + yMax) / 2 - height / (2 * scale)
    val zoom = floor(log2(scale / 256)).toInt().coerceIn(0, 17)
    val tilesPerSide = 1 shl zoom

    val tiles = StreetViewport(MapPoint((xMin + xMax) / 2, (yMin + yMax) / 2),
        width / (2 * scale), height / (2 * scale), zoom).tiles

    fun project(point: Pair<Double, Double>): MapPoint {
        val longitude = reference + ((point.first - reference + 540.0) % 360.0 - 180.0)
        return MapPoint.fromCoordinates(longitude, point.second)
    }
}

internal class StreetViewport(
    private val center: MapPoint,
    halfWidth: Double,
    halfHeight: Double,
    zoom: Int,
) {
    val left = center.x - halfWidth
    val top = center.y - halfHeight
    val tilesPerSide = 1 shl zoom

    val tiles = if (halfWidth <= 0 || halfHeight <= 0) emptyList() else buildList {
        val xStart = floor(left * tilesPerSide).toInt()
        val xEnd = floor((center.x + halfWidth) * tilesPerSide).toInt()
        val yStart = floor(top * tilesPerSide).toInt().coerceAtLeast(0)
        val yEnd = floor((center.y + halfHeight) * tilesPerSide).toInt().coerceAtMost(tilesPerSide - 1)
        for (y in yStart..yEnd) for (x in xStart..xEnd) {
            add(PlacedTile(MapTile(zoom, Math.floorMod(x, tilesPerSide), y), x, y))
        }
    }

    fun horizontalDistance(point: MapPoint): Double = (point.x - center.x + 0.5).mod(1.0) - 0.5
}