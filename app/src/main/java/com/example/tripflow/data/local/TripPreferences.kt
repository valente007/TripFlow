package com.example.tripflow.data.local

import android.content.Context
import android.graphics.BitmapFactory
import com.example.tripflow.data.repository.ImportedTripSummary
import com.example.tripflow.domain.model.Trip
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class TripPreferences(context: Context) {
    private val dates = context.getSharedPreferences("trip_dates", Context.MODE_PRIVATE)
    private val presentation = context.getSharedPreferences("trip_presentation", Context.MODE_PRIVATE)
    private val dayTracking = context.getSharedPreferences("trip_day_tracking", Context.MODE_PRIVATE)
    private val covers = context.filesDir.resolve("trip-covers")

    fun apply(trip: Trip): Trip {
        val raw = dates.getString(trip.id, null)
        val overrides = raw?.let { runCatching { Json.decodeFromString<Map<String, String>>(it) }.getOrNull() }.orEmpty()
        return trip.copy(
            name = presentation.getString(nameKey(trip.id), null) ?: trip.name,
            coverImage = coverPath(trip.id) ?: trip.coverImage,
            days = trip.days.map { day -> overrides[day.id]?.let { day.copy(date = it) } ?: day },
        )
    }

    fun apply(summary: ImportedTripSummary): ImportedTripSummary = summary.copy(
        name = presentation.getString(nameKey(summary.id), null) ?: summary.name,
        coverImage = coverPath(summary.id) ?: summary.coverImage,
    )

    suspend fun saveDates(trip: Trip) = withContext(Dispatchers.IO) {
        check(dates.edit().putString(trip.id, Json.encodeToString(trip.days.associate { it.id to it.date })).commit())
    }

    suspend fun rename(tripId: String, name: String) = withContext(Dispatchers.IO) {
        check(presentation.edit().putString(nameKey(tripId), name).commit())
    }

    suspend fun saveCover(tripId: String, open: () -> InputStream?): String = withContext(Dispatchers.IO) {
        check(covers.isDirectory || covers.mkdirs())
        val newName = "${UUID.randomUUID()}.image"
        val file = covers.resolve(newName)
        var published = false
        try {
            checkNotNull(open()).use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var size = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        size += count
                        check(size <= 20L * 1024 * 1024)
                        output.write(buffer, 0, count)
                    }
                }
            }
            val image = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, image)
            check(image.outWidth > 0 && image.outHeight > 0 && image.outMimeType in setOf("image/jpeg", "image/png", "image/webp"))
            val previous = coverFile(tripId)
            check(presentation.edit().putString(coverKey(tripId), newName).commit())
            published = true
            previous?.delete()
            "$COVER_PREFIX$newName"
        } finally {
            if (!published) file.delete()
        }
    }

    fun findCover(tripId: String, path: String): File? =
        coverFile(tripId)?.takeIf { path == "$COVER_PREFIX${it.name}" && it.isFile }

    internal fun followedDay(tripId: String): String? = dayTracking.getString(tripId, null)

    internal fun followDay(tripId: String, dayId: String?) {
        dayTracking.edit().putString(tripId, dayId).apply()
    }

    fun clear(tripId: String) {
        followDay(tripId, null)
        coverFile(tripId)?.delete()
        dates.edit().remove(tripId).apply()
        presentation.edit().remove(nameKey(tripId)).remove(coverKey(tripId)).apply()
    }

    private fun coverPath(tripId: String): String? =
        coverFile(tripId)?.takeIf(File::isFile)?.let { "$COVER_PREFIX${it.name}" }

    private fun coverFile(tripId: String): File? = presentation.getString(coverKey(tripId), null)
        ?.takeIf { COVER_FILE.matches(it) }?.let(covers::resolve)

    private fun nameKey(tripId: String) = "name:$tripId"
    private fun coverKey(tripId: String) = "cover:$tripId"

    private companion object {
        const val COVER_PREFIX = "local-cover/"
        val COVER_FILE = Regex("[0-9a-f-]{36}\\.image")
    }
}
