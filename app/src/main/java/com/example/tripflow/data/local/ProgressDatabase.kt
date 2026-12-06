package com.example.tripflow.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.tripflow.data.repository.ProgressRepository
import com.example.tripflow.domain.model.ActivityProgress
import com.example.tripflow.domain.model.ActivityStatus

@Entity(tableName = "activity_progress", primaryKeys = ["tripId", "dayId", "activityId"])
data class ProgressRow(
    val tripId: String,
    val dayId: String,
    val activityId: String,
    val position: Int,
    val status: String,
    val shiftMinutes: Int,
    val addedPause: Boolean,
)

@Dao
interface ProgressDao {
    @Query("SELECT * FROM activity_progress WHERE tripId = :tripId")
    suspend fun load(tripId: String): List<ProgressRow>

    @Query("DELETE FROM activity_progress WHERE tripId = :tripId AND dayId = :dayId")
    suspend fun deleteDay(tripId: String, dayId: String)

    @Insert
    suspend fun insert(rows: List<ProgressRow>)

    @Transaction
    suspend fun replaceDay(tripId: String, dayId: String, rows: List<ProgressRow>) {
        deleteDay(tripId, dayId)
        insert(rows)
    }
}

@Database(entities = [ProgressRow::class], version = 1, exportSchema = false)
abstract class ProgressDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao

    companion object {
        private var instance: ProgressDatabase? = null

        @Synchronized
        fun get(context: Context): ProgressDatabase = instance ?: Room.databaseBuilder(
            context.applicationContext, ProgressDatabase::class.java, "tripflow-progress.db",
        ).build().also { instance = it }
    }
}

class RoomProgressRepository(private val dao: ProgressDao) : ProgressRepository {
    override suspend fun load(tripId: String): Map<String, List<ActivityProgress>> =
        dao.load(tripId).groupBy({ it.dayId }) {
            ActivityProgress(it.activityId, it.position, ActivityStatus.valueOf(it.status), it.shiftMinutes, it.addedPause)
        }

    override suspend fun saveDay(tripId: String, dayId: String, progress: List<ActivityProgress>) {
        dao.replaceDay(tripId, dayId, progress.map {
            ProgressRow(tripId, dayId, it.activityId, it.position, it.status.name, it.shiftMinutes, it.addedPause)
        })
    }
}
