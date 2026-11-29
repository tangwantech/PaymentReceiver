package com.example.paymentreceiver

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.paymentreceiver.service.PaymentReceiverService
import com.example.paymentreceiver.worker.ServerSyncManager
import com.example.paymentreceiver.worker.SyncScheduler

class PaymentApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        val hasPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            PaymentReceiverService.startService(this)
            ServerSyncManager.startSyncLoop(this)
            SyncScheduler.schedulePeriodicSync(this)
            SyncScheduler.scheduleImmediateSync(this)
        }
    }
}
