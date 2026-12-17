package com.startech.safexguard

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Stores replies ONLY from the saved panel number. All other SMS are ignored and never read. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val panel = app.panelFlow().first()
                if (panel.isNotEmpty()) {
                    msgs.filter { sameNumber(it.originatingAddress ?: "", panel) }
                        .groupBy { it.originatingAddress }
                        .forEach { (_, parts) ->
                            app.addLog("REPLY", parts.joinToString("") { it.messageBody ?: "" })
                        }
                }
            } finally { pending.finish() }
        }
    }
}
