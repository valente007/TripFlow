package com.example.tripflow.integration.location

import android.util.Xml
import com.example.tripflow.domain.model.TripLocation
import java.io.File
import kotlin.math.cos
import kotlin.math.hypot
import org.xmlpull.v1.XmlPullParser

internal class RoadTrace private constructor(private val segments: List<Segment>) {
    val length = segments.last().offset + segments.last().length
    val destination get() = segments.last().to.let { TripLocation("", latitude = it.lat, longitude = it.lon) }

    fun previewSegments(): List<List<Pair<Double, Double>>> {
        val stride = (segments.size / 1000).coerceAtLeast(1)
        val lines = mutableListOf<MutableList<Pair<Double, Double>>>()
        var last: Point? = null
        segments.forEachIndexed { index, segment ->
            if (last != segment.from) {
                last?.let { lines.last().add(it.lon to it.lat) }
                lines += mutableListOf(segment.from.lon to segment.from.lat)
            }
            if (index % stride == 0) lines.last().add(segment.to.lon to segment.to.lat)
            last = segment.to
        }
        last?.let { lines.last().add(it.lon to it.lat) }
        return lines
    }

    fun offsetOf(location: TripLocation): Double? {
        val lat = location.latitude ?: return null
        val lon = location.longitude ?: return null
        val longitudeScale = cos(Math.toRadians(lat)) * METERS_PER_DEGREE
        var bestDistance = SNAP_RADIUS
        var result: Double? = null
        for (segment in segments) {
            val x = (segment.from.lon - lon) * longitudeScale
            val y = (segment.from.lat - lat) * METERS_PER_DEGREE
            val dx = (segment.to.lon - segment.from.lon) * longitudeScale
            val dy = (segment.to.lat - segment.from.lat) * METERS_PER_DEGREE
            val square = dx * dx + dy * dy
            if (square == 0.0) continue
            val fraction = (-(x * dx + y * dy) / square).coerceIn(0.0, 1.0)
            val distance = hypot(x + fraction * dx, y + fraction * dy)
            if (distance < bestDistance) {
                bestDistance = distance
                result = segment.offset + fraction * segment.length
            }
        }
        return result
    }

    private data class Point(val lat: Double, val lon: Double)
    private data class Segment(val from: Point, val to: Point, val offset: Double, val length: Double)

    companion object {
        private const val METERS_PER_DEGREE = 111_195.0
        private const val SNAP_RADIUS = 150.0
        private const val MAX_POINTS = 100_000

        fun read(file: File): RoadTrace? = runCatching {
            val segments = mutableListOf<Segment>()
            var previous: Point? = null
            var offset = 0.0
            var count = 0
            file.inputStream().buffered().use { input ->
                val parser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
                parser.setInput(input, null)
                var segmentDepth = 0
                while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType == XmlPullParser.DOCDECL) return null
                    if (parser.eventType == XmlPullParser.START_TAG) {
                        if (parser.name == "trkseg" || parser.name == "rte") {
                            previous = null
                            segmentDepth = parser.depth
                        } else if (segmentDepth > 0 && parser.depth == segmentDepth + 1 &&
                            (parser.name == "trkpt" || parser.name == "rtept")
                        ) {
                            if (++count > MAX_POINTS) return null
                            val lat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                            val lon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                            if (lat == null || lon == null || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
                            val point = Point(lat, lon)
                            previous?.let { from ->
                                val scale = cos(Math.toRadians((lat + from.lat) / 2))
                                val length = hypot(lat - from.lat, (lon - from.lon) * scale) * METERS_PER_DEGREE
                                if (length > 0) {
                                    segments += Segment(from, point, offset, length)
                                    offset += length
                                }
                            }
                            previous = point
                        }
                    } else if (parser.eventType == XmlPullParser.END_TAG && segmentDepth == parser.depth) {
                        segmentDepth = 0
                    }
                    parser.nextToken()
                }
            }
            segments.takeIf { it.isNotEmpty() }?.let(::RoadTrace)
        }.getOrNull()
    }
}
