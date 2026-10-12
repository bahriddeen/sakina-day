package so.mindful.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import so.mindful.R
import so.mindful.data.backup.BackupError
import so.mindful.data.backup.BackupFile
import so.mindful.data.backup.BackupParseResult
import so.mindful.data.settings.AppSettings
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.HighLatRule
import so.mindful.prayer.Madhhab
import so.mindful.ui.components.DangerButton
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.Pill
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

data class Permissions(val notifications: Boolean, val exactAlarms: Boolean, val battery: Boolean, val location: Boolean)

fun readPermissions(context: Context): Permissions {
    val alarms = context.getSystemService(AlarmManager::class.java)
    val power = context.getSystemService(PowerManager::class.java)
    return Permissions(
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
        exactAlarms = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms(),
        battery = power.isIgnoringBatteryOptimizations(context.packageName),
        location = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED,
    )
}

data class SettingsCallbacks(
    val update: ((AppSettings) -> AppSettings) -> Unit = {},
    val search: suspend (String) -> List<Place> = { emptyList() },
    val pick: (Place) -> Unit = {},
    val useLocation: () -> Unit = {},
    val openReminders: () -> Unit = {},
    val setLanguage: (String) -> Unit = {},
    val fix: (String) -> Unit = {},
    val export: () -> Unit = {},
    val import: () -> Unit = {},
    val undo: () -> Unit = {},
    val reset: () -> Unit = {},
)

@Composable
fun SettingsScreen(onOpenReminders: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var permissions by remember { mutableStateOf(readPermissions(context)) }
    var lastBackup by remember { mutableStateOf(readLastBackup(context)) }
    var locating by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<BackupFile?>(null) }
    LifecycleResumeEffect(Unit) {
        permissions = readPermissions(context)
        lastBackup = readLastBackup(context)
        onPauseOrDispose { }
    }

    val msg = mapOf(
        "located_fail" to stringResource(R.string.settings_location_failed),
        "exported" to stringResource(R.string.settings_export_done),
        "imported" to stringResource(R.string.settings_import_done),
        "invalid" to stringResource(R.string.settings_import_invalid),
        "newer" to stringResource(R.string.settings_import_newer),
        "corrupt" to stringResource(R.string.settings_import_corrupt),
        "undone" to stringResource(R.string.settings_undo_done),
        "reset" to stringResource(R.string.settings_reset_done),
    )
    fun say(key: String) { scope.launch { snackbar.showSnackbar(msg.getValue(key)) } }

    fun locate() {
        locating = true
        scope.launch {
            val ok = vm.useCurrentLocation()
            locating = false
            permissions = readPermissions(context)
            if (!ok) say("located_fail")
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else say("located_fail")
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permissions = readPermissions(context) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val json = vm.exportJson()
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }
            say("exported")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            when (val r = vm.parseBackup(text.orEmpty())) {
                is BackupParseResult.Valid -> pendingImport = r.file
                is BackupParseResult.Invalid -> say(
                    when (r.error) {
                        BackupError.NOT_A_BACKUP -> "invalid"
                        BackupError.NEWER_VERSION -> "newer"
                        BackupError.CORRUPT_DATA -> "corrupt"
                    },
                )
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        SettingsContent(
            ui = (ui ?: return).let { it.copy(settings = it.settings.copy(lastAutoBackupAt = lastBackup)) },
            permissions = permissions,
            locating = locating,
            cb = SettingsCallbacks(
                update = vm::launchUpdate,
                search = vm::search,
                pick = { scope.launch { vm.pickPlace(it) } },
                useLocation = {
                    if (permissions.location) locate()
                    else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                },
                openReminders = onOpenReminders,
                setLanguage = { code ->
                    vm.launchUpdate { it.copy(language = code) }
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
                },
                fix = { what -> fixPermission(context, what) { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) } },
                export = { exportLauncher.launch("mindful-backup-${java.time.LocalDate.now()}.json") },
                import = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                undo = { scope.launch { if (vm.undo()) say("undone") } },
                reset = { scope.launch { vm.reset(); say("reset") } },
            ),
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
    }

    pendingImport?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            text = {
                Text(
                    stringResource(
                        R.string.settings_import_confirm,
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(file.exportedAt.atZone(ZoneId.systemDefault())),
                        file.activities.size,
                        file.books.size,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch { vm.import(file); say("imported") }
                }) { Text(stringResource(R.string.confirm), color = Tokens.Ink) }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.cancel), color = Tokens.Ink) } },
            containerColor = Tokens.Card,
        )
    }
}

private fun readLastBackup(context: Context): java.time.Instant? =
    context.getSharedPreferences(so.mindful.data.backup.MindfulBackupAgent.PREFS, Context.MODE_PRIVATE)
        .getLong(so.mindful.data.backup.MindfulBackupAgent.KEY_LAST, 0L)
        .takeIf { it > 0 }?.let(java.time.Instant::ofEpochMilli)

@SuppressLint("BatteryLife")
private fun fixPermission(context: Context, what: String, requestNotifications: () -> Unit) {
    val pkg = Uri.parse("package:${context.packageName}")
    val intent = when (what) {
        "notifications" -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) { requestNotifications(); return }
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        "alarms" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg) else return
        "battery" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
        else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private val METHOD_LABELS = listOf(
    CalcMethod.MWL to "MWL", CalcMethod.ISNA to "ISNA", CalcMethod.EGYPTIAN to "Egyptian", CalcMethod.KARACHI to "Karachi",
    CalcMethod.UMM_AL_QURA to "UmmAlQura", CalcMethod.DUBAI to "Dubai", CalcMethod.MOONSIGHTING to "Moonsighting",
    CalcMethod.KUWAIT to "Kuwait", CalcMethod.QATAR to "Qatar", CalcMethod.SINGAPORE to "Singapore",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsContent(ui: SettingsUi, permissions: Permissions, locating: Boolean, cb: SettingsCallbacks) {
    val s = ui.settings
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.settings_title), stringResource(R.string.settings_subtitle))
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                MCard {
                    Title(stringResource(R.string.settings_profile))
                    SectionLabel(stringResource(R.string.settings_display_name), Modifier.padding(bottom = 6.dp))
                    InputField(s.displayName, { v -> cb.update { it.copy(displayName = v) } }, "")
                }
            }
            item { LocationCard(s, locating, cb) }
            item {
                MCard {
                    Title(stringResource(R.string.settings_language))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("English", s.language == "en", { cb.setLanguage("en") })
                        Pill("Oʻzbekcha", s.language == "uz", { cb.setLanguage("uz") })
                    }
                    Note(stringResource(R.string.settings_language_note))
                }
            }
            item {
                MCard {
                    Title(stringResource(R.string.settings_reminders))
                    Row(Modifier.fillMaxWidth().clickable(onClick = cb.openReminders).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.NotificationsNone, null, tint = Tokens.Ink)
                        Column(Modifier.padding(start = 12.dp).weight(1f)) {
                            Text(stringResource(R.string.settings_prayer_times), style = Type.Body.copy(fontWeight = FontWeight.Medium))
                            Text(
                                if (ui.prayersOn == 0) stringResource(R.string.settings_all_silent) else stringResource(R.string.settings_prayers_on, ui.prayersOn, 5),
                                style = Type.Mono,
                            )
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Tokens.TextSecondary)
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_task_reminders), style = Type.Body.copy(fontWeight = FontWeight.Medium))
                            Text(stringResource(R.string.settings_task_reminders_note), style = Type.Secondary)
                        }
                        Switch(
                            checked = s.taskRemindersEnabled,
                            onCheckedChange = { v -> cb.update { it.copy(taskRemindersEnabled = v) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = Tokens.Selected, checkedThumbColor = Tokens.Card),
                        )
                    }
                }
            }
            item {
                MCard {
                    Title(stringResource(R.string.settings_permissions))
                    PermissionRow(stringResource(R.string.settings_perm_notifications), permissions.notifications) { cb.fix("notifications") }
                    PermissionRow(stringResource(R.string.settings_perm_alarms), permissions.exactAlarms) { cb.fix("alarms") }
                    PermissionRow(stringResource(R.string.settings_perm_battery), permissions.battery) { cb.fix("battery") }
                    PermissionRow(stringResource(R.string.settings_perm_location), permissions.location) { cb.fix("location") }
                }
            }
            item {
                MCard {
                    Title(stringResource(R.string.settings_backup))
                    Text(
                        s.lastAutoBackupAt?.let { stringResource(R.string.settings_backup_auto, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(it.atZone(ZoneId.systemDefault()))) }
                            ?: stringResource(R.string.settings_backup_auto_unknown),
                        style = Type.Secondary,
                    )
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineButton(stringResource(R.string.settings_export), onClick = cb.export)
                        OutlineButton(stringResource(R.string.settings_import), onClick = cb.import)
                    }
                    if (ui.canUndo) {
                        Text(
                            stringResource(R.string.settings_undo_import),
                            style = Type.Body.copy(color = Tokens.Danger),
                            modifier = Modifier.padding(top = 12.dp).clickable(onClick = cb.undo),
                        )
                    }
                }
            }
            item {
                MCard(Modifier.border(1.dp, Tokens.Danger.copy(alpha = 0.35f), RoundedCornerShape(12.dp))) {
                    Text("• " + stringResource(R.string.settings_reset), style = Type.BodyStrong.copy(color = Tokens.Ink))
                    Text(stringResource(R.string.settings_reset_body), style = Type.Mono, modifier = Modifier.padding(vertical = 8.dp))
                    HoldToConfirm(stringResource(R.string.settings_reset_hold), onConfirm = cb.reset)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationCard(s: AppSettings, locating: Boolean, cb: SettingsCallbacks) {
    var query by remember(s.city) { mutableStateOf(s.city) }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    LaunchedEffect(query) {
        if (query == s.city) { results = emptyList(); searched = false; return@LaunchedEffect }
        delay(350)
        results = cb.search(query)
        searched = true
    }
    MCard {
        Title(stringResource(R.string.settings_location_title))
        SectionLabel(stringResource(R.string.settings_city), Modifier.padding(bottom = 6.dp))
        InputField(query, { query = it }, stringResource(R.string.settings_city_placeholder))
        if (results.isNotEmpty()) {
            Column(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, Tokens.Border, RoundedCornerShape(8.dp))) {
                results.take(6).forEach { p ->
                    Text(
                        "${p.city}, ${p.country}",
                        style = Type.Body,
                        modifier = Modifier.fillMaxWidth().clickable { cb.pick(p); results = emptyList() }.padding(12.dp),
                    )
                }
            }
        } else if (searched && query.length >= 3) {
            Note(stringResource(R.string.settings_city_not_found))
        }
        Row(
            Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).clickable(enabled = !locating, onClick = cb.useLocation).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.MyLocation, null, tint = Tokens.Ink, modifier = Modifier.padding(end = 8.dp))
            Text(stringResource(if (locating) R.string.settings_locating else R.string.settings_use_location), style = Type.Body)
        }
        if (s.latitude != null && s.longitude != null) {
            val lat = "%.2f°%s".format(abs(s.latitude), if (s.latitude >= 0) "N" else "S")
            val lng = "%.2f°%s".format(abs(s.longitude), if (s.longitude >= 0) "E" else "W")
            val place = listOf(s.city, s.country).filter { it.isNotBlank() }.joinToString(", ")
            Text(stringResource(R.string.settings_coordinates, place, lat, lng), style = Type.Mono, modifier = Modifier.padding(top = 6.dp))
        }

        SectionLabel(stringResource(R.string.settings_timezone), Modifier.padding(top = 16.dp, bottom = 6.dp))
        Text(
            s.timezone,
            style = Type.MonoStrong,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Tokens.Inset).border(1.dp, Tokens.Border, RoundedCornerShape(8.dp)).padding(14.dp),
        )

        SectionLabel(stringResource(R.string.settings_method), Modifier.padding(top = 16.dp, bottom = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            METHOD_LABELS.forEach { (m, label) -> Pill(label, s.method == m, { cb.update { it.copy(method = m) } }) }
        }

        SectionLabel(stringResource(R.string.settings_high_lat), Modifier.padding(top = 16.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(stringResource(R.string.settings_high_lat_middle), s.highLatRule == HighLatRule.MIDDLE_OF_NIGHT, { cb.update { it.copy(highLatRule = HighLatRule.MIDDLE_OF_NIGHT) } })
            Pill(stringResource(R.string.settings_high_lat_seventh), s.highLatRule == HighLatRule.SEVENTH_OF_NIGHT, { cb.update { it.copy(highLatRule = HighLatRule.SEVENTH_OF_NIGHT) } })
            Pill(stringResource(R.string.settings_high_lat_angle), s.highLatRule == HighLatRule.ANGLE_BASED, { cb.update { it.copy(highLatRule = HighLatRule.ANGLE_BASED) } })
        }

        SectionLabel(stringResource(R.string.settings_madhhab), Modifier.padding(top = 16.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(stringResource(R.string.settings_hanafi), s.madhhab == Madhhab.HANAFI, { cb.update { it.copy(madhhab = Madhhab.HANAFI) } })
            Pill(stringResource(R.string.settings_shafii), s.madhhab == Madhhab.SHAFII, { cb.update { it.copy(madhhab = Madhhab.SHAFII) } })
        }
        Note(stringResource(R.string.settings_madhhab_note))

        SectionLabel(stringResource(R.string.settings_hijri_adjust), Modifier.padding(top = 16.dp, bottom = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (o in -2..2) Pill(if (o > 0) "+$o" else "$o", s.hijriOffset == o, { cb.update { it.copy(hijriOffset = o) } }, mono = true)
        }
        Note(stringResource(R.string.settings_hijri_note))
    }
}

@Composable
private fun Title(text: String) = Text(text, style = Type.CardTitle.copy(fontWeight = FontWeight.Normal), modifier = Modifier.padding(bottom = 12.dp))

@Composable
private fun Note(text: String) = Text(text, style = Type.Secondary, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun InputField(value: String, onValue: (String) -> Unit, placeholder: String) {
    val shape = RoundedCornerShape(8.dp)
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        textStyle = Type.Body.copy(fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp)),
        cursorBrush = SolidColor(Tokens.Ink),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(shape).border(1.dp, Tokens.PillBorder, shape).padding(14.dp)) {
                if (value.isEmpty()) Text(placeholder, style = Type.Body.copy(color = Tokens.Label))
                inner()
            }
        },
    )
}

@Composable
private fun PermissionRow(label: String, on: Boolean, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.Body, modifier = Modifier.weight(1f))
        Text(
            stringResource(if (on) R.string.settings_perm_on else R.string.settings_perm_off),
            style = Type.Mono.copy(color = if (on) Tokens.Positive else Tokens.Now),
            modifier = Modifier.padding(end = 10.dp),
        )
        if (!on) OutlineButton(stringResource(R.string.settings_perm_fix), onClick = onFix)
    }
}

/** A destructive action that only fires after a 1.5 s press, with a fill that shows progress. */
@Composable
private fun HoldToConfirm(label: String, onConfirm: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.height(44.dp).clip(shape).background(Tokens.Danger.copy(alpha = 0.12f))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val job = scope.launch {
                        progress.animateTo(1f, tween(1500, easing = LinearEasing))
                        onConfirm()
                        progress.snapTo(0f)
                    }
                    waitForUpOrCancellation()
                    if (progress.value < 1f) {
                        job.cancel()
                        scope.launch { progress.animateTo(0f, tween(200)) }
                    }
                }
            },
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.value).background(Tokens.Danger))
        Text(label, style = Type.Body.copy(color = if (progress.value > 0.5f) Tokens.Card else Tokens.Danger), modifier = Modifier.align(Alignment.Center).padding(horizontal = 18.dp))
    }
}
