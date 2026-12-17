package com.startech.safexguard

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object SmsSender {
    private var counter = 0

    @Suppress("DEPRECATION")
    private fun manager(ctx: Context, subId: Int): SmsManager =
        if (subId < 0) {
            if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
        } else if (Build.VERSION.SDK_INT >= 31) {
            ctx.getSystemService(SmsManager::class.java).createForSubscriptionId(subId)
        } else SmsManager.getSmsManagerForSubscriptionId(subId)

    private fun errorText(ctx: Context, code: Int) = when (code) {
        SmsManager.RESULT_ERROR_NO_SERVICE, SmsManager.RESULT_ERROR_RADIO_OFF,
        SmsManager.RESULT_ERROR_NULL_PDU -> ctx.getString(R.string.cannot_send)
        else -> ctx.getString(R.string.send_failed)
    }

    /** Sends the exact text. Results (sent / failed / delivered) are written to the message log. */
    fun send(ctx: Context, number: String, text: String, subId: Int, onError: (String) -> Unit) {
        val app = ctx.applicationContext
        val id = ++counter
        val sentAction = "${app.packageName}.SENT.$id"
        val delAction = "${app.packageName}.DELIVERED.$id"
        fun log(kind: String, msg: String) {
            CoroutineScope(Dispatchers.IO).launch { app.addLog(kind, msg) }
        }

        val sentRx = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                runCatching { app.unregisterReceiver(this) }
                if (resultCode == Activity.RESULT_OK) log("SENT", "$text - SMS sent")
                else { val m = errorText(app, resultCode); log("FAILED", "$text - $m"); onError(m) }
            }
        }
        val delRx = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                runCatching { app.unregisterReceiver(this) }
                log("DELIVERED", "$text - delivery report: " + if (resultCode == Activity.RESULT_OK) "delivered" else "not delivered")
            }
        }
        ContextCompat.registerReceiver(app, sentRx, IntentFilter(sentAction), ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(app, delRx, IntentFilter(delAction), ContextCompat.RECEIVER_NOT_EXPORTED)

        val flags = PendingIntent.FLAG_IMMUTABLE
        val sentPi = PendingIntent.getBroadcast(app, id, Intent(sentAction).setPackage(app.packageName), flags)
        val delPi = PendingIntent.getBroadcast(app, id, Intent(delAction).setPackage(app.packageName), flags)
        try {
            manager(app, subId).sendTextMessage(number, null, text, sentPi, delPi)
        } catch (e: Exception) {
            runCatching { app.unregisterReceiver(sentRx) }
            runCatching { app.unregisterReceiver(delRx) }
            val m = app.getString(R.string.cannot_send)
            log("FAILED", "$text - $m")
            onError(m)
        }
    }
}
