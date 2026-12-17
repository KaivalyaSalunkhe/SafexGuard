package com.startech.safexguard

import androidx.annotation.StringRes

enum class Group { SECURITY, INFO, SIREN, ZONE2, CALL }

/**
 * All panel commands live in this single list. To add a new command from Startech,
 * add one line here (plus a label string) and, if it needs a new card, handle it in ControlScreen.
 * Use {XX} in the template for a zero-padded 2-digit number (needsInput = true).
 */
data class Cmd(
    @StringRes val label: Int,
    val template: String,
    val group: Group,
    val needsInput: Boolean = false,
    val confirm: Boolean = false
) {
    fun build(value: Int? = null): String = template.replace("{XX}", "%02d".format(value ?: 0))
}

val COMMANDS = listOf(
    Cmd(R.string.cmd_disarm, "DARMABCD", Group.SECURITY, confirm = true),
    Cmd(R.string.cmd_test, "TEST", Group.SECURITY),
    Cmd(R.string.cmd_status, "STATUS", Group.INFO),
    Cmd(R.string.cmd_signal, "SIGNAL", Group.INFO),
    Cmd(R.string.cmd_siren, "STL_{XX}", Group.SIREN, needsInput = true, confirm = true),
    Cmd(R.string.cmd_zone2, "ZT2_{XX}", Group.ZONE2, needsInput = true, confirm = true),
    Cmd(R.string.cmd_call_on, "CLDARM", Group.CALL, confirm = true),
    Cmd(R.string.cmd_call_off, "NCLDARM", Group.CALL, confirm = true),
)

// ---- Validation ----
fun cleanNumber(s: String) = s.replace(Regex("[\\s-]"), "")
fun isValidNumber(s: String) = Regex("^\\+?\\d{10,15}$").matches(s)

/** Integer 0-99 only; rejects empty, negative, decimal, >99. */
fun parseMinutes(s: String): Int? =
    s.trim().takeIf { Regex("^\\d{1,2}$").matches(it) }?.toInt()

fun sameNumber(a: String, b: String): Boolean {
    val x = a.filter { it.isDigit() }.takeLast(10)
    val y = b.filter { it.isDigit() }.takeLast(10)
    return x.isNotEmpty() && x == y
}
