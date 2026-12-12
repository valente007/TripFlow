package com.example.tripflow.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.tripflow.data.repository.ProgressRepository
import com.example.tripflow.data.importer.TripJson
import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ActivityStatus
import com.example.tripflow.domain.model.DayStatus
import com.example.tripflow.domain.model.ActivityEdit
import com.example.tripflow.domain.model.EntryType
import kotlinx.serialization.json.Json

@Entity(tableName = "activity_progress", primaryKeys = ["tripId", "dayId", "activityId"])
data class ProgressRow(
    val tripId: String,
    val dayId: String,
    val activityId: String,
    val position: Int,
    val status: String,
    val shiftMinutes: Int,
    val addedPause: Boolean,
    val editJson: String? = null,
    @ColumnInfo(defaultValue = "0") val deleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val addedTransfer: Boolean = false,
)

@Entity(tableName = "day_modes", primaryKeys = ["tripId", "dayId"])
data class DayModeRow(val tripId: String, val dayId: String, val mode: String)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM activity_progress WHERE tripId = :tripId")
    suspend fun load(tripId: String): List<ProgressRow>

    @Query("UPDATE activity_progress SET status = 'UPCOMING' WHERE tripId = :tripId")
    suspend fun resetStatuses(tripId: String)

    @Transaction
    suspend fun resetTrip(tripId: String): List<ProgressRow> {
        resetStatuses(tripId)
        deleteTripModes(tripId)
        return load(tripId)
    }

    @Query("DELETE FROM activity_progress WHERE tripId = :tripId AND dayId = :dayId")
    suspend fun deleteDay(tripId: String, dayId: String)

    @Query("DELETE FROM activity_progress WHERE tripId = :tripId")
    suspend fun deleteTripProgress(tripId: String)

    @Query("DELETE FROM day_modes WHERE tripId = :tripId")
    suspend fun deleteTripModes(tripId: String)

    @Transaction
    suspend fun deleteTrip(tripId: String) {
        deleteTripProgress(tripId)
        deleteTripModes(tripId)
    }

    @Insert
    suspend fun insert(rows: List<ProgressRow>)

    @Transaction
    suspend fun replaceDay(tripId: String, dayId: String, rows: List<ProgressRow>) {
        deleteDay(tripId, dayId)
        insert(rows)
    }

    @Query("SELECT * FROM day_modes WHERE tripId = :tripId")
    suspend fun loadDayModes(tripId: String): List<DayModeRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun writeDayModes(rows: List<DayModeRow>)

    @Transaction
    suspend fun saveProgram(tripId: String, days: List<String>, rows: List<ProgressRow>, modes: List<DayModeRow>) {
        days.forEach { deleteDay(tripId, it) }
        insert(rows)
        writeDayModes(modes)
    }
    @Query("SELECT * FROM activity_progress WHERE status = 'IN_PROGRESS' AND (tripId != :tripId OR dayId != :dayId)")
    suspend fun runningOnOtherDays(tripId: String, dayId: String): List<ProgressRow>

    @Query("SELECT tripJson FROM imported_trips WHERE tripId = :tripId")
    suspend fun tripJson(tripId: String): String?

    @Query("UPDATE activity_progress SET status = :status WHERE tripId = :tripId AND dayId = :dayId AND activityId = :activityId")
    suspend fun updateStatus(tripId: String, dayId: String, activityId: String, status: String)

    @Transaction
    suspend fun startRoute(tripId: String, dayId: String, rows: List<ProgressRow>): List<ProgressRow> {
        runningOnOtherDays(tripId, dayId).groupBy { it.tripId }.forEach { (previousTripId, running) ->
            val routeIds = tripJson(previousTripId)?.let { TripJson.trip(it) }?.days.orEmpty()
                .flatMap { day -> day.activities.filter { it.type == EntryType.ROUTE }.map { it.id } }
                .toSet()
            running.forEach { previous ->
                val editedType = previous.editJson?.let { Json.decodeFromString<ActivityEdit>(it) }?.details?.type
                val isRoute = editedType?.let { it == EntryType.ROUTE }
                    ?: (previous.addedTransfer || previous.activityId in routeIds)
                val status = if (isRoute) {
                    ActivityStatus.COMPLETED
                } else ActivityStatus.PAUSED
                updateStatus(previousTripId, previous.dayId, previous.activityId, status.name)
            }
        }
        replaceDay(tripId, dayId, rows)
        return load(tripId)
    }
}

@Database(entities = [ProgressRow::class, ImportedTripRow::class, DayModeRow::class], version = 3, exportSchema = false)
abstract class ProgressDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao
    abstract fun importedTripDao(): ImportedTripDao

    companion object {
        private var instance: ProgressDatabase? = null

        internal val migration1To2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS imported_trips (" +
                        "tripId TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, folder TEXT NOT NULL, " +
                        "tripJson TEXT NOT NULL, active INTEGER NOT NULL)",
                )
            }
        }

        internal val migration2To3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE activity_progress ADD COLUMN editJson TEXT")
                db.execSQL("ALTER TABLE activity_progress ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE activity_progress ADD COLUMN addedTransfer INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE day_modes (tripId TEXT NOT NULL, dayId TEXT NOT NULL, " +
                        "mode TEXT NOT NULL, PRIMARY KEY(tripId, dayId))",
                )
            }
        }

        @Synchronized
        fun get(context: Context): ProgressDatabase = instance ?: Room.databaseBuilder(
            context.applicationContext, ProgressDatabase::class.java, "tripflow-progress.db",
        ).addMigrations(migration1To2, migration2To3).build().also { instance = it }
    }
}

class RoomProgressRepository(private val dao: ProgressDao) : ProgressRepository {
    override suspend fun load(tripId: String): Map<String, List<ActivityProgress>> =
        dao.load(tripId).toProgress()

    private fun List<ProgressRow>.toProgress(): Map<String, List<ActivityProgress>> =
        groupBy({ it.dayId }) {
            ActivityProgress(
                it.activityId, it.position, ActivityStatus.valueOf(it.status), it.shiftMinutes, it.addedPause,
                it.editJson?.let { json -> Json.decodeFromString<ActivityEdit>(json) }, it.deleted, it.addedTransfer,
            )
        }

    override suspend fun loadDayStatuses(tripId: String): Map<String, DayStatus> =
        dao.loadDayModes(tripId).mapNotNull { row ->
            DayStatus.entries.firstOrNull { it.name == row.mode }?.let { row.dayId to it }
        }.toMap()

    override suspend fun saveProgram(
        tripId: String,
        progress: Map<String, List<ActivityProgress>>,
        statuses: Map<String, DayStatus>,
    ) {
        dao.saveProgram(
            tripId,
            progress.keys.toList(),
            progress.flatMap { (day, rows) -> rows.toRows(tripId, day) },
            statuses.map { (day, status) -> DayModeRow(tripId, day, status.name) },
        )
    }
    override suspend fun resetTrip(tripId: String) = dao.resetTrip(tripId).toProgress()

    override suspend fun saveDay(tripId: String, dayId: String, progress: List<ActivityProgress>) {
        dao.replaceDay(tripId, dayId, progress.toRows(tripId, dayId))
    }

    override suspend fun startRoute(tripId: String, dayId: String, progress: List<ActivityProgress>) =
        dao.startRoute(tripId, dayId, progress.toRows(tripId, dayId)).toProgress()

    private fun List<ActivityProgress>.toRows(tripId: String, dayId: String) = map {
        ProgressRow(
            tripId, dayId, it.activityId, it.position, it.status.name, it.shiftMinutes, it.addedPause,
            it.edit?.let { edit -> Json.encodeToString(edit) }, it.deleted, it.addedTransfer,
        )
    }

}
