package com.deadzone.core.data.db

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FactDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFact(fact: FactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFacts(facts: List<FactEntity>)

    @Query("SELECT * FROM facts WHERE tripId = :tripId")
    suspend fun getFactsForTrip(tripId: String): List<FactEntity>

    @Query("SELECT * FROM facts WHERE tripId = :tripId")
    fun observeFactsForTrip(tripId: String): Flow<List<FactEntity>>

    @Query("SELECT * FROM facts WHERE id = :id")
    suspend fun getFactById(id: String): FactEntity?

    @Query("DELETE FROM facts WHERE id = :id")
    suspend fun deleteFact(id: String)
}

@Dao
interface QueueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItem(item: QueuedQuestionEntity)

    @Query("SELECT * FROM queue WHERE tripId = :tripId ORDER BY createdAt ASC")
    suspend fun getQueueForTrip(tripId: String): List<QueuedQuestionEntity>

    @Query("SELECT * FROM queue WHERE tripId = :tripId ORDER BY createdAt ASC")
    fun observeQueueForTrip(tripId: String): Flow<List<QueuedQuestionEntity>>

    @Query("SELECT * FROM queue ORDER BY createdAt ASC")
    fun observeAllQueue(): Flow<List<QueuedQuestionEntity>>

    @Query("SELECT * FROM queue WHERE status = 'QUEUED' OR status = 'PENDING' ORDER BY createdAt ASC")
    suspend fun getPendingQueue(): List<QueuedQuestionEntity>

    @Update
    suspend fun updateQueueItem(item: QueuedQuestionEntity)

    @Query("DELETE FROM queue WHERE status = 'RESOLVED' OR status = 'ANSWERED'")
    suspend fun clearResolved()
}

@Dao
interface LogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: RunLogEntity)

    @Query("SELECT * FROM logs WHERE tripId = :tripId ORDER BY timestamp DESC")
    suspend fun getLogsForTrip(tripId: String): List<RunLogEntity>

    @Query("SELECT * FROM logs ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentLogs(limit: Int = 100): List<RunLogEntity>
}

@Database(
    entities = [FactEntity::class, QueuedQuestionEntity::class, RunLogEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun factDao(): FactDao
    abstract fun queueDao(): QueueDao
    abstract fun logDao(): LogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "deadzone_copilot.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
