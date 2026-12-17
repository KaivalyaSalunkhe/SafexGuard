package com.startech.safexguard

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.ds by preferencesDataStore("safex_prefs")
private val PANEL = stringPreferencesKey("panel_number")
private val SUB = intPreferencesKey("sim_subscription_id")
private val LOG = stringPreferencesKey("message_log")

/** kind: SENT, DELIVERED, FAILED, REPLY */
data class LogEntry(val time: Long, val kind: String, val text: String)

fun Context.panelFlow(): Flow<String> = ds.data.map { it[PANEL] ?: "" }
fun Context.subFlow(): Flow<Int> = ds.data.map { it[SUB] ?: -1 }
fun Context.logFlow(): Flow<List<LogEntry>> = ds.data.map { p ->
    val arr = JSONArray(p[LOG] ?: "[]")
    (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        LogEntry(o.getLong("t"), o.getString("k"), o.getString("m"))
    }
}

suspend fun Context.savePanel(n: String) { ds.edit { it[PANEL] = n } }
suspend fun Context.saveSub(id: Int) { ds.edit { it[SUB] = id } }
suspend fun Context.resetAll() { ds.edit { it.clear() } }

suspend fun Context.addLog(kind: String, text: String) {
    ds.edit { p ->
        val old = JSONArray(p[LOG] ?: "[]")
        val out = JSONArray()
        out.put(JSONObject().put("t", System.currentTimeMillis()).put("k", kind).put("m", text))
        for (i in 0 until minOf(old.length(), 49)) out.put(old.get(i))   // keep last 50, newest first
        p[LOG] = out.toString()
    }
}
