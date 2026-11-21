package com.deadzone.core.sync

import android.content.Context
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.deadzone.core.ai.FirebaseAIManager
import com.deadzone.core.data.db.AppDatabase

class BatchFlushWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val tripId = inputData.getString("TRIP_ID") ?: return Result.failure()

        val db = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "deadzone_copilot.db"
        ).build()

        val aiManager = FirebaseAIManager(applicationContext)
        val syncManager = SyncManager(applicationContext, db, aiManager)

        return try {
            syncManager.flushQueue(tripId)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        } finally {
            db.close()
        }
    }
}
