package com.qvacell.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.qvacell.app.data.SettingsDataStore
import com.qvacell.app.service.AutoEventNotificationScheduler
import com.qvacell.app.service.DashboardDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/** Live incoming-SMS capture. Mirrors BootCompletedReceiver's goAsync()+CoroutineScope idiom. */
class EtecsaSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (!SettingsDataStore(context).smsCaptureEnabled.first()) return@launch
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                val first = messages.firstOrNull() ?: return@launch
                val sender = first.originatingAddress ?: return@launch
                if (messages.any { it.originatingAddress != sender || it.messageBody == null }) return@launch
                val sub = intent.getIntExtra("android.telephony.extra.SUBSCRIPTION_INDEX",
                    intent.getIntExtra("subscription", -1))
                DashboardDataRepository(context).recordSmsBody(
                    sender, messages.joinToString("") { it.messageBody.orEmpty() }, first.timestampMillis, sub
                )
                runCatching { AutoEventNotificationScheduler.sync(context) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
