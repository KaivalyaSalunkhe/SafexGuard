package com.startech.safexguard

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SubscriptionManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------ shared pieces

@Composable
private fun PanelNumberEditor(initial: String, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val clean = cleanNumber(text)
    val valid = isValidNumber(clean)
    OutlinedTextField(
        value = text,
        onValueChange = { text = cleanNumber(it) },     // strips spaces / dashes automatically
        label = { Text(stringResource(R.string.panel_number_label)) },
        placeholder = { Text(stringResource(R.string.panel_number_hint)) },
        isError = text.isNotEmpty() && !valid,
        supportingText = { if (text.isNotEmpty() && !valid) Text(stringResource(R.string.panel_number_error)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = { onSave(clean) }, enabled = valid,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    ) { Text(stringResource(R.string.save)) }
}

@Composable
private fun SectionCard(@androidx.annotation.StringRes title: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

private fun fmt(t: Long) = SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()).format(Date(t))

// ------------------------------------------------------------------ Setup

@Composable
fun SetupScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.setup_instruction))
        Spacer(Modifier.height(24.dp))
        PanelNumberEditor("") { n -> scope.launch { ctx.savePanel(n) } }
    }
}

// ------------------------------------------------------------------ Control

@Composable
fun ControlScreen(panel: String, onSettings: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val subId by remember { ctx.subFlow() }.collectAsState(initial = -1)
    val log by remember { ctx.logFlow() }.collectAsState(initial = emptyList())

    var busy by remember { mutableStateOf(false) }
    var confirmText by remember { mutableStateOf<String?>(null) }
    var pendingText by remember { mutableStateOf<String?>(null) }
    var showRationale by remember { mutableStateOf(false) }
    var showDenied by remember { mutableStateOf(false) }
    var sirenText by remember { mutableStateOf("") }
    var zoneText by remember { mutableStateOf("") }

    fun doSend(text: String) {
        busy = true
        scope.launch { delay(2000); busy = false }          // prevent double-sending
        Toast.makeText(ctx, ctx.getString(R.string.sending, text), Toast.LENGTH_SHORT).show()
        SmsSender.send(ctx, panel, text, subId) { err -> Toast.makeText(ctx, err, Toast.LENGTH_LONG).show() }
    }

    fun openSmsApp(text: String) {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$panel")).putExtra("sms_body", text)
        runCatching { ctx.startActivity(i) }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.SEND_SMS] == true) pendingText?.let { doSend(it) }
        else showDenied = true
    }

    fun sendWithPermission(text: String) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) doSend(text)
        else { pendingText = text; showRationale = true }
    }

    fun trigger(cmd: Cmd, value: Int? = null) {
        val text = cmd.build(value)
        if (cmd.confirm) confirmText = text else sendWithPermission(text)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
                        Text(panel, style = MaterialTheme.typography.bodySmall)
                    }
                },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
                    }
                }
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Security
            SectionCard(R.string.group_security) {
                COMMANDS.filter { it.group == Group.SECURITY }.forEach { c ->
                    val danger = c.template == "DARMABCD"
                    Button(
                        onClick = { trigger(c) }, enabled = !busy,
                        colors = if (danger) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = androidx.compose.ui.graphics.Color.White) else ButtonDefaults.buttonColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = if (danger) 64.dp else 52.dp)
                    ) { Text(stringResource(c.label), style = if (danger) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium) }
                }
            }
            // Information
            SectionCard(R.string.group_info) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COMMANDS.filter { it.group == Group.INFO }.forEach { c ->
                        OutlinedButton(onClick = { trigger(c) }, enabled = !busy,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(c.label)) }
                    }
                }
            }
            // Siren + Zone 2 (numeric parameter commands)
            ParamCard(R.string.group_siren, R.string.siren_helper, COMMANDS.first { it.group == Group.SIREN },
                sirenText, { sirenText = it }, busy) { v -> trigger(COMMANDS.first { it.group == Group.SIREN }, v) }
            ParamCard(R.string.group_zone2, R.string.zone2_helper, COMMANDS.first { it.group == Group.ZONE2 },
                zoneText, { zoneText = it }, busy) { v -> trigger(COMMANDS.first { it.group == Group.ZONE2 }, v) }
            // Call on disarm
            SectionCard(R.string.group_call) {
                Text("CLDARM / NCLDARM", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COMMANDS.filter { it.group == Group.CALL }.forEach { c ->
                        OutlinedButton(onClick = { trigger(c) }, enabled = !busy,
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(c.label)) }
                    }
                }
            }
            // Message log
            SectionCard(R.string.group_log) {
                log.firstOrNull { it.kind == "REPLY" }?.let { r ->
                    Text(stringResource(R.string.latest_reply) + " (" + fmt(r.time) + ")", fontWeight = FontWeight.SemiBold)
                    Text(r.text)
                    HorizontalDivider()
                }
                if (log.isEmpty()) Text(stringResource(R.string.log_empty))
                log.forEach { e ->
                    val color = if (e.kind == "FAILED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    Text("${fmt(e.time)}  [${e.kind}]", style = MaterialTheme.typography.labelSmall, color = color)
                    Text(e.text, color = color)
                }
                if (log.isNotEmpty() && log.none { it.kind == "REPLY" })
                    Text(stringResource(R.string.no_reply_hint), style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    confirmText?.let { text ->
        AlertDialog(
            onDismissRequest = { confirmText = null },
            title = { Text(stringResource(R.string.confirm_title)) },
            text = { Text(stringResource(R.string.confirm_body, text)) },
            confirmButton = { TextButton(onClick = { confirmText = null; sendWithPermission(text) }) { Text(stringResource(R.string.send)) } },
            dismissButton = { TextButton(onClick = { confirmText = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showRationale) AlertDialog(
        onDismissRequest = { showRationale = false },
        title = { Text(stringResource(R.string.perm_title)) },
        text = { Text(stringResource(R.string.perm_body)) },
        confirmButton = {
            TextButton(onClick = {
                showRationale = false
                permLauncher.launch(arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS))
            }) { Text(stringResource(R.string.perm_continue)) }
        }
    )
    if (showDenied) AlertDialog(
        onDismissRequest = { showDenied = false },
        title = { Text(stringResource(R.string.perm_denied_title)) },
        text = { Text(stringResource(R.string.perm_denied_body)) },
        confirmButton = { TextButton(onClick = { showDenied = false; pendingText?.let { openSmsApp(it) } }) { Text(stringResource(R.string.open_sms_app)) } },
        dismissButton = { TextButton(onClick = { showDenied = false; pendingText?.let { sendWithPermission(it) } }) { Text(stringResource(R.string.retry)) } }
    )
}

@Composable
private fun ParamCard(
    @androidx.annotation.StringRes title: Int, @androidx.annotation.StringRes helper: Int, cmd: Cmd,
    value: String, onValue: (String) -> Unit, busy: Boolean, onSend: (Int) -> Unit
) {
    val parsed = parseMinutes(value)
    SectionCard(title) {
        OutlinedTextField(
            value = value, onValueChange = onValue, singleLine = true,
            label = { Text(stringResource(R.string.minutes_label)) },
            isError = value.isNotEmpty() && parsed == null,
            supportingText = { Text(if (value.isNotEmpty() && parsed == null) stringResource(R.string.range_error) else stringResource(helper)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { parsed?.let(onSend) }, enabled = !busy && parsed != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) { Text(stringResource(cmd.label)) }
    }
}

// ------------------------------------------------------------------ Settings

@SuppressLint("MissingPermission")
private fun listSims(ctx: Context): List<Pair<Int, String>> = runCatching {
    ctx.getSystemService(SubscriptionManager::class.java).activeSubscriptionInfoList.orEmpty()
        .map { it.subscriptionId to "SIM ${it.simSlotIndex + 1} - ${it.displayName}" }
}.getOrDefault(emptyList())

@Composable
fun SettingsScreen(panel: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val subId by remember { ctx.subFlow() }.collectAsState(initial = -1)
    var showReset by remember { mutableStateOf(false) }
    var hasPhoneState by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED)
    }
    val phoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPhoneState = it }
    BackHandler(onBack = onBack)

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.settings)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
        )
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionCard(R.string.change_number) {
                PanelNumberEditor(panel) { n ->
                    scope.launch { ctx.savePanel(n) }
                    Toast.makeText(ctx, ctx.getString(R.string.saved), Toast.LENGTH_SHORT).show()
                }
            }
            SectionCard(R.string.sim_selection) {
                @Composable fun option(id: Int, label: String) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = subId == id, onClick = { scope.launch { ctx.saveSub(id) } })
                        Text(label)
                    }
                }
                option(-1, stringResource(R.string.sim_default))
                if (hasPhoneState) listSims(ctx).forEach { (id, name) -> option(id, name) }
                else OutlinedButton(onClick = { phoneLauncher.launch(Manifest.permission.READ_PHONE_STATE) }) {
                    Text(stringResource(R.string.sim_allow))
                }
            }
            SectionCard(R.string.about) {
                val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
                Text(stringResource(R.string.about_text, version))
            }
            Button(
                onClick = { showReset = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = androidx.compose.ui.graphics.Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text(stringResource(R.string.reset_setup)) }
        }
    }

    if (showReset) AlertDialog(
        onDismissRequest = { showReset = false },
        text = { Text(stringResource(R.string.reset_confirm)) },
        confirmButton = {
            TextButton(onClick = { showReset = false; scope.launch { ctx.resetAll() } }) { Text(stringResource(R.string.continue_)) }
        },
        dismissButton = { TextButton(onClick = { showReset = false }) { Text(stringResource(R.string.cancel)) } }
    )
}
