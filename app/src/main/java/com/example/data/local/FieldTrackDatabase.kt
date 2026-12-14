package com.example.data.local

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "queued_location_points")
data class QueuedLocationPointEntity(
    @PrimaryKey val clientPointId: String,
    val timestamp: String,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val speedKmh: Double,
    val batteryLevel: Int?,
    val isMock: Boolean,
    val source: String = "gps",
    val dateKey: String,
    val syncStatus: String = SYNC_PENDING,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val SYNC_PENDING = "PENDING"
        const val SYNC_SYNCED = "SYNCED"
    }
}

@Entity(tableName = "queued_events")
data class QueuedEventEntity(
    @PrimaryKey val id: String,
    val eventType: String,
    val priority: Int,
    val title: String,
    val payloadJson: String,
    val fileMapJson: String = "{}",
    val syncStatus: String = STATUS_PENDING,
    val lastError: String? = null,
    val retryCount: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_FAILED = "FAILED"

        const val TYPE_ATTENDANCE_IN = "ATTENDANCE_IN"
        const val TYPE_ATTENDANCE_OUT = "ATTENDANCE_OUT"
        const val TYPE_VISIT_CHECKIN = "VISIT_CHECKIN"
        const val TYPE_VISIT_CHECKOUT = "VISIT_CHECKOUT"
        const val TYPE_TASK_CREATE = "TASK_CREATE"
        const val TYPE_TASK_START = "TASK_START"
        const val TYPE_TASK_COMPLETE = "TASK_COMPLETE"
        const val TYPE_CUSTOMER_CREATE = "CUSTOMER_CREATE"
        const val TYPE_LEAVE_APPLY = "LEAVE_APPLY"
        const val TYPE_LEAVE_CANCEL = "LEAVE_CANCEL"
        const val TYPE_REIMBURSEMENT_SUBMIT = "REIMBURSEMENT_SUBMIT"
        const val TYPE_FORM_SUBMIT = "FORM_SUBMIT"

        const val PRIORITY_ATTENDANCE_IN = 1
        const val PRIORITY_VISIT = 15
        const val PRIORITY_PHASE2 = 30
        const val PRIORITY_ATTENDANCE_OUT = 90
    }
}

@Entity(tableName = "local_gap_events")
data class LocalGapEventEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val startTimeIso: String,
    val endTimeIso: String? = null,
    val durationMinutes: Int = 0,
    val reason: String = "GPS signal lost"
)

@Dao
interface LocationPointDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(point: QueuedLocationPointEntity)

    @Query("SELECT * FROM queued_location_points WHERE syncStatus = 'PENDING' ORDER BY createdAtMillis ASC LIMIT :limit")
    suspend fun getPendingBatch(limit: Int = 500): List<QueuedLocationPointEntity>

    @Query("UPDATE queued_location_points SET syncStatus = 'SYNCED' WHERE clientPointId IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("DELETE FROM queued_location_points WHERE syncStatus = 'SYNCED' AND dateKey != :keepDateKey")
    suspend fun pruneOldSynced(keepDateKey: String)

    @Query("SELECT COUNT(*) FROM queued_location_points WHERE syncStatus = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM queued_location_points WHERE syncStatus = 'PENDING'")
    suspend fun getPendingCount(): Int

    @Query("SELECT * FROM queued_location_points WHERE dateKey = :dateKey ORDER BY createdAtMillis ASC")
    fun observePointsForDate(dateKey: String): Flow<List<QueuedLocationPointEntity>>

    @Query("SELECT * FROM queued_location_points WHERE dateKey = :dateKey ORDER BY createdAtMillis DESC LIMIT 1")
    suspend fun getLatestPointForDate(dateKey: String): QueuedLocationPointEntity?

    @Query("DELETE FROM queued_location_points")
    suspend fun clearAll()
}

@Dao
interface QueuedEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: QueuedEventEntity)

    @Query("SELECT * FROM queued_events WHERE syncStatus IN ('PENDING', 'FAILED') ORDER BY priority ASC, createdAtMillis ASC")
    suspend fun getAllPendingOrdered(): List<QueuedEventEntity>

    @Query("SELECT * FROM queued_events ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<QueuedEventEntity>>

    @Query("SELECT COUNT(*) FROM queued_events")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM queued_events")
    suspend fun getPendingCount(): Int

    @Query("DELETE FROM queued_events WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE queued_events SET syncStatus = :status, lastError = :error, retryCount = retryCount + 1 WHERE id = :id")
    suspend fun markError(id: String, status: String, error: String?)

    @Query("DELETE FROM queued_events")
    suspend fun clearAll()
}

@Dao
interface LocalGapDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(gap: LocalGapEventEntity)

    @Query("SELECT * FROM local_gap_events WHERE dateKey = :dateKey ORDER BY startTimeIso DESC")
    fun observeGapsForDate(dateKey: String): Flow<List<LocalGapEventEntity>>

    @Query("SELECT * FROM local_gap_events WHERE dateKey = :dateKey AND endTimeIso IS NULL LIMIT 1")
    suspend fun getOpenGap(dateKey: String): LocalGapEventEntity?

    @Query("DELETE FROM local_gap_events")
    suspend fun clearAll()
}

@Database(
    entities = [
        QueuedLocationPointEntity::class,
        QueuedEventEntity::class,
        LocalGapEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FieldTrackDatabase : RoomDatabase() {
    abstract fun locationPointDao(): LocationPointDao
    abstract fun queuedEventDao(): QueuedEventDao
    abstract fun localGapDao(): LocalGapDao

    companion object {
        @Volatile
        private var INSTANCE: FieldTrackDatabase? = null

        fun getInstance(context: Context): FieldTrackDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FieldTrackDatabase::class.java,
                    "fieldtrack_offline.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
