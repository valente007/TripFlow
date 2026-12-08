package com.example.tripflow.data.local

import android.database.sqlite.SQLiteDatabase
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.tripflow.data.importer.ImportProblem
import com.example.tripflow.data.importer.TripImportException
import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ActivityStatus
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TripLibraryMigrationTest {
    @Test
    fun importedRouteAndActiveTripSurviveDatabaseReopening() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "trip-reopen-test-${UUID.randomUUID()}.db"
        val root = File(context.cacheDir, name)
        try {
            withDatabase(context, name) { database ->
                val library = RoomTripLibrary(database, root, "demo")
                library.importTrip { sample() }
                RoomProgressRepository(database.progressDao())
                    .saveDay("sample", "day", listOf(ActivityProgress("walk", 0, ActivityStatus.COMPLETED)))
            }
            withDatabase(context, name) { database ->
                val library = RoomTripLibrary(database, root, "demo")
                assertEquals("sample", library.load().active?.id)
                val route = library.findFile("sample", "routes/demo.gpx")
                assertNotNull(route)
                assertEquals(fixtureGpx, route?.readText())
                val inactive = library.select(null)
                assertNull(inactive.active)
                val preview = inactive.imported.single()
                assertEquals("images/cover.png", preview.coverImage)
                val cover = library.findFile(preview.id, checkNotNull(preview.coverImage))
                assertNotNull(cover)
                val bitmap = BitmapFactory.decodeFile(checkNotNull(cover).path)
                assertEquals(2, bitmap?.width)
                bitmap?.recycle()
                assertNull(library.findFile("demo", "routes/demo.gpx"))
                assertEquals(ActivityStatus.COMPLETED,
                    RoomProgressRepository(database.progressDao()).load("sample")["day"]?.single()?.status)
            }
        } finally {
            root.deleteRecursively()
            context.deleteDatabase(name)
        }
        Unit
    }

    @Test
    fun migrationPreservesProgressAndFailedImportPreservesActiveTrip() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "trip-library-test-${UUID.randomUUID()}.db"
        val root = File(context.cacheDir, name)
        val path = context.getDatabasePath(name)
        path.parentFile?.mkdirs()
        try {
            SQLiteDatabase.openOrCreateDatabase(path, null).use { legacy ->
                legacy.execSQL(
                    "CREATE TABLE activity_progress (" +
                        "tripId TEXT NOT NULL, dayId TEXT NOT NULL, activityId TEXT NOT NULL, " +
                        "position INTEGER NOT NULL, status TEXT NOT NULL, shiftMinutes INTEGER NOT NULL, " +
                        "addedPause INTEGER NOT NULL, PRIMARY KEY (tripId, dayId, activityId))",
                )
                legacy.execSQL("INSERT INTO activity_progress VALUES ('demo', 'day', 'walk', 0, 'COMPLETED', 0, 0)")
                legacy.version = 1
            }
            val database = Room.databaseBuilder(context, ProgressDatabase::class.java, name)
                .addMigrations(ProgressDatabase.migration1To2, ProgressDatabase.migration2To3).build()
            try {
                val progress = RoomProgressRepository(database.progressDao())
                val library = RoomTripLibrary(database, root, "demo")
                val completed = ActivityProgress("walk", 0, ActivityStatus.COMPLETED)
                assertEquals(listOf(completed), progress.load("demo")["day"])
                assertEquals("sample", library.importTrip { sample() }.active?.id)
                val failure = runCatching { library.importTrip { byteArrayOf(1).inputStream() } }.exceptionOrNull()
                assertEquals(ImportProblem.ARCHIVE, (failure as TripImportException).problem)
                assertEquals("sample", library.load().active?.id)
                assertNull(library.select(null).active)
                assertEquals("sample", library.select("sample").active?.id)
                progress.saveDay("sample", "day", listOf(completed))
                assertNull(library.delete("sample").active)
                assertEquals(emptyMap<String, List<ActivityProgress>>(), progress.load("sample"))
                assertEquals(listOf(completed), progress.load("demo")["day"])
            } finally {
                database.close()
            }
        } finally {
            root.deleteRecursively()
            context.deleteDatabase(name)
        }
        Unit
    }

    private suspend fun withDatabase(
        context: Context,
        name: String,
        block: suspend (ProgressDatabase) -> Unit,
    ) {
        val database = Room.databaseBuilder(context, ProgressDatabase::class.java, name).build()
        try {
            block(database)
        } finally {
            database.close()
        }
    }

    private fun sample() = ByteArrayOutputStream().let { output ->
        ZipOutputStream(output).use { zip ->
            val trip = """{"id":"sample","name":"Voyage","country":"FR","timezone":"Europe/Paris","days":[],"nearbyServices":[],"transportModes":[],"coverImage":"images/cover.png"}"""
            val files = mapOf(
                "manifest.json" to """{"schemaVersion":1,"tripId":"sample"}""".toByteArray(),
                "trip.json" to trip.toByteArray(),
                "routes/demo.gpx" to fixtureGpx.toByteArray(),
                "images/cover.png" to ByteArrayOutputStream().let { image ->
                    val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
                    try {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, image)
                    } finally {
                        bitmap.recycle()
                    }
                    image.toByteArray()
                },
            )
            files.forEach { (name, data) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(data)
                zip.closeEntry()
            }
        }
        output.toByteArray().inputStream()
    }

    private val fixtureGpx = """<gpx version="1.1" creator="TripFlow" xmlns="http://www.topografix.com/GPX/1/1"/>"""
}
