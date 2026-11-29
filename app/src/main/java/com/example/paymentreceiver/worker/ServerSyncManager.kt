package com.example.paymentreceiver.worker

import android.content.Context
import android.util.Log
import com.example.paymentreceiver.data.AppDatabase
import com.example.paymentreceiver.repositories.RestRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object ServerSyncManager {

    private const val TAG = "ServerSyncManager"
    private var syncJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private val restRepo = RestRepository()

    fun startSyncLoop(context: Context) {
        if (syncJob?.isActive == true) return

        val appContext = context.applicationContext
        val dao = AppDatabase.getDatabase(appContext).paymentMessageDao()

        syncJob = scope.launch {
            Log.d(TAG, "Starting 5-second server sync loop")
            while (isActive) {
                try {
                    val pendingMessages = dao.getUnsyncedMessages()
                    if (pendingMessages.isNotEmpty()) {
                        Log.d(TAG, "Found ${pendingMessages.size} pending messages to sync")
                        val isSuccess = restRepo.sendMessagesDirectSync(pendingMessages)
                        if (isSuccess) {
                            val ids = pendingMessages.map { it.id }
                            dao.markAsSynced(ids)
                            SyncNotificationManager.showSyncSuccessNotification(appContext, ids.size)
                            Log.d(TAG, "Successfully synced ${ids.size} messages")
                        } else {
                            Log.w(TAG, "Failed to sync pending messages with server. Will retry in 5 seconds.")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error during server sync loop", e)
                }
                delay(5000)
            }
        }
    }

    fun stopSyncLoop() {
        syncJob?.cancel()
        syncJob = null
    }
}
