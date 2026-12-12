package com.example.tripflow.data.local

import android.database.sqlite.SQLiteException
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.withTransaction
import com.example.tripflow.data.importer.ImportProblem
import com.example.tripflow.data.importer.TripArchive
import com.example.tripflow.data.importer.TripImportException
import com.example.tripflow.data.importer.TripJson
import com.example.tripflow.data.repository.ImportedTripSummary
import com.example.tripflow.data.repository.TripLibrary
import com.example.tripflow.data.repository.TripLibrarySnapshot
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Entity(tableName = "imported_trips")
data class ImportedTripRow(
    @PrimaryKey val tripId: String,
    val name: String,
    val folder: String,
    val tripJson: String,
    val active: Boolean,
)

data class ImportedTripPreview(val id: String, val name: String, val tripJson: String)

@Dao
interface ImportedTripDao {
    @Query("SELECT tripId AS id, name, tripJson FROM imported_trips ORDER BY name COLLATE NOCASE, tripId")
    suspend fun previews(): List<ImportedTripPreview>

    @Query("SELECT * FROM imported_trips WHERE active = 1 LIMIT 1")
    suspend fun active(): ImportedTripRow?

    @Query("SELECT folder FROM imported_trips WHERE tripId = :id")
    suspend fun folder(id: String): String?

    @Query("UPDATE imported_trips SET active = 0 WHERE active = 1")
    suspend fun clearActive()

    @Query("UPDATE imported_trips SET active = 1 WHERE tripId = :id")
    suspend fun setActive(id: String): Int

    @Insert
    suspend fun insert(row: ImportedTripRow)

    @Query("DELETE FROM imported_trips WHERE tripId = :id")
    suspend fun delete(id: String)

    @Query("SELECT folder FROM imported_trips")
    suspend fun folders(): List<String>
}

class RoomTripLibrary(
    private val database: ProgressDatabase,
    private val root: File,
    private val reservedTripId: String = "demo-weekend",
) : TripLibrary {
    private val dao = database.importedTripDao()

    override suspend fun load(): TripLibrarySnapshot = withContext(Dispatchers.IO) {
        val folders = dao.folders().toSet()
        root.listFiles()?.filter { it.name !in folders }?.forEach { it.deleteRecursively() }
        database.withTransaction { snapshot(selectFallback = true) }
    }

    override suspend fun importTrip(open: () -> InputStream?): TripLibrarySnapshot = withContext(Dispatchers.IO) {
        if (!root.isDirectory && !root.mkdirs()) throw TripImportException(ImportProblem.READ)
        val token = UUID.randomUUID().toString()
        val staging = File(root, "pending-$token")
        val published = File(root, token)
        if (!staging.mkdir()) throw TripImportException(ImportProblem.READ)
        var committed = false
        try {
            val files = File(staging, "files")
            if (!files.mkdir()) throw TripImportException(ImportProblem.READ)
            val validated = open()?.use {
                TripArchive().unpack(it, File(staging, "archive.zip"), files) { coroutineContext.ensureActive() }
            } ?: throw TripImportException(ImportProblem.READ)
            withContext(NonCancellable) {
                val result = database.withTransaction {
                    val trip = validated.trip
                    if (trip.id == reservedTripId || dao.folder(trip.id) != null) {
                        throw TripImportException(ImportProblem.DUPLICATE)
                    }
                    if (!files.renameTo(published)) throw TripImportException(ImportProblem.READ)
                    dao.clearActive()
                    dao.insert(ImportedTripRow(trip.id, trip.name, token, validated.json, active = true))
                    TripLibrarySnapshot(summaries(), trip)
                }
                committed = true
                result
            }
        } finally {
            staging.deleteRecursively()
            if (!committed) published.deleteRecursively()
        }
    }

    override suspend fun exportTrip(tripId: String, open: () -> OutputStream?): Unit = withContext(Dispatchers.IO) {
        val folder = dao.folder(tripId) ?: throw TripImportException(ImportProblem.READ)
        val archive = File.createTempFile("export-", ".trip", root)
        try {
            TripArchive().pack(File(root, folder), archive.outputStream()) { coroutineContext.ensureActive() }
            val target = open() ?: throw TripImportException(ImportProblem.READ)
            target.use { output ->
                archive.inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            }
        } finally {
            archive.delete()
        }
    }

    override suspend fun select(tripId: String?): TripLibrarySnapshot = withContext(Dispatchers.IO) {
        database.withTransaction {
            dao.clearActive()
            if (tripId != null && dao.setActive(tripId) == 0) throw TripImportException(ImportProblem.READ)
            snapshot()
        }
    }

    override suspend fun delete(tripId: String): TripLibrarySnapshot = withContext(Dispatchers.IO + NonCancellable) {
        val (folder, remaining) = database.withTransaction {
            val existing = dao.folder(tripId) ?: throw TripImportException(ImportProblem.READ)
            database.progressDao().deleteTrip(tripId)
            dao.delete(tripId)
            existing to snapshot(selectFallback = true)
        }
        File(root, folder).deleteRecursively()
        remaining
    }

    override suspend fun findFile(tripId: String, path: String): File? = withContext(Dispatchers.IO) {
        try {
            val folder = dao.folder(tripId) ?: return@withContext null
            val base = root.resolve(folder).canonicalFile
            val file = base.resolve(path).canonicalFile
            file.takeIf { it.path.startsWith(base.path + File.separator) && it.isFile }
        } catch (_: IOException) {
            null
        } catch (_: SQLiteException) {
            null
        }
    }

    private suspend fun snapshot(selectFallback: Boolean = false): TripLibrarySnapshot {
        val imported = summaries()
        var active = activeTrip()
        if (active == null && selectFallback) {
            imported.firstOrNull()?.let { candidate ->
                dao.setActive(candidate.id)
                active = activeTrip()
            }
        }
        return TripLibrarySnapshot(imported, active)
    }

    private suspend fun summaries(): List<ImportedTripSummary> = dao.previews().map { preview ->
        ImportedTripSummary(preview.id, preview.name, TripJson.coverImage(preview.tripJson))
    }

    internal suspend fun activeTrip() = dao.active()?.let { TripJson.trip(it.tripJson) }
}
