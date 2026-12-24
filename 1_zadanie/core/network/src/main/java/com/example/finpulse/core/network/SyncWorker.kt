package com.example.finpulse.core.network

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.example.finpulse.core.database.TransactionDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val transactionDao: TransactionDao,
    private val syncApiService: SyncApiService
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val unsynced = transactionDao.getUnsynced()
            if (unsynced.isNotEmpty()) {
                val dtos = unsynced.map {
                    TransactionDto(
                        id = it.id,
                        accountId = it.accountId,
                        categoryId = it.categoryId,
                        amount = it.amount,
                        type = it.type,
                        timestamp = it.timestamp,
                        note = it.note,
                        syncStatus = it.syncStatus
                    )
                }
                val syncedIds = syncApiService.pushTransactions(dtos)
                transactionDao.markAsSynced(syncedIds)
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "finpulse_cloud_sync"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}