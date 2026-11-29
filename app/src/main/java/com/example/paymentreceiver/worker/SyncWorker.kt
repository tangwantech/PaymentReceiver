package com.example.paymentreceiver.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.paymentreceiver.data.AppDatabase
import com.example.paymentreceiver.repositories.RestRepository

class SyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val dao = AppDatabase.getDatabase(applicationContext).paymentMessageDao()
        val unsyncedMessages = dao.getUnsyncedMessages()

        if (unsyncedMessages.isEmpty()) {
            return Result.success()
        }

        val restRepository = RestRepository()
        val isSuccess = restRepository.sendMessagesDirectSync(unsyncedMessages)

        return if (isSuccess) {
            val syncedIds = unsyncedMessages.map { it.id }
            dao.markAsSynced(syncedIds)
            SyncNotificationManager.showSyncSuccessNotification(applicationContext, syncedIds.size)
            Result.success()
        } else {
            Result.retry()
        }
    }
}
