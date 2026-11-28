package com.example.paymentreceiver.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.paymentreceiver.data.SmsRepository
import com.example.paymentreceiver.worker.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isNullOrEmpty()) return

            val repository = SmsRepository(context)
            val messagesBySender = messages.groupBy { it.displayOriginatingAddress ?: it.originatingAddress }

            val pendingResult = goAsync()

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    var insertedAny = false
                    for ((sender, partList) in messagesBySender) {
                        if (sender != null && repository.isValidSender(sender)) {
                            val fullBody = partList.joinToString("") { it.messageBody ?: "" }
                            val timestamp = partList.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
                            repository.insertMessage(sender, fullBody, timestamp)
                            insertedAny = true
                        }
                    }

                    if (insertedAny) {
                        SyncScheduler.scheduleImmediateSync(context)
                        SyncScheduler.schedulePeriodicSync(context)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
