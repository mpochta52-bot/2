package com.example.twelvewatchtracker

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Entity(tableName = "watches")
data class WatchEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val caliber: String,
    val frequencyBph: Int = 21600,
    val powerReserveHours: Int = 70,
    val lastServiceDate: String = "Не указан",
    val coscTarget: Boolean = false,
    val notes: String = "",
    val reminderEnabled: Boolean = false,
    val reminderIntervalValue: Int = 24,
    val reminderUnit: String = "HOURS",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "checkpoints",
    foreignKeys = [
        ForeignKey(
            entity = WatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["watchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("watchId")]
)
data class CheckpointEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val watchId: String,
    val referenceTimeMillis: Long,
    val watchDisplayedMillis: Long,
    val positionTag: String,
    val markerHour: Int = 12,
    val isReset: Boolean = false,
    val photoPath: String? = null
) {
    val offsetSeconds: Double
        get() = (watchDisplayedMillis - referenceTimeMillis) / 1000.0
}

@Dao
interface WatchDao {
    @Query("SELECT * FROM watches ORDER BY createdAtMillis ASC")
    fun observeWatches(): Flow<List<WatchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatch(watch: WatchEntity)

    @Update
    suspend fun updateWatch(watch: WatchEntity)

    @Delete
    suspend fun deleteWatch(watch: WatchEntity)

    @Query("SELECT * FROM checkpoints WHERE watchId = :watchId ORDER BY referenceTimeMillis ASC")
    fun observeCheckpointsForWatch(watchId: String): Flow<List<CheckpointEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheckpoint(checkpoint: CheckpointEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCheckpoints(checkpoints: List<CheckpointEntity>)

    @Update
    suspend fun updateCheckpoint(checkpoint: CheckpointEntity)

    @Delete
    suspend fun deleteCheckpoint(checkpoint: CheckpointEntity)
}

@Database(
    entities = [WatchEntity::class, CheckpointEntity::class],
    version = 5,
    exportSchema = false
)
abstract class WatchDatabase : RoomDatabase() {
    abstract fun watchDao(): WatchDao

    companion object {
        @Volatile
        private var INSTANCE: WatchDatabase? = null

        fun getInstance(context: Context): WatchDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WatchDatabase::class.java,
                    "twelve_watch_tracker.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
