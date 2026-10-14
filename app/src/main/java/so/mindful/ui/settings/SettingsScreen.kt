package so.mindful.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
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
import so.mindful.prayer.Hijri
import so.mindful.prayer.HighLatRule
import so.mindful.prayer.Madhhab
import so.mindful.ui.components.DropdownRow
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.RowDivider
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SettingsRow
import so.mindful.ui.components.SettingsSection
import so.mindful.ui.components.SwitchRow
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

data class SettingsCallbacks(
    val update: ((AppSettings) -> AppSettings) -> Unit = {},
    val search: suspend (String) -> List<Place> = { emptyList() },
    val pick: (Place) -> Unit = {},
    val useLocation: () -> Unit = {},
    val openReminders: () -> Unit = {},
    val openTheme: () -> Unit = {},
    val setLanguage: (String) -> Unit = {},
    val turnOnNotifications: () -> Unit = {},
    val export: () -> Unit = {},
    val import: () -> Unit = {},
    val undo: () -> Unit = {},
    val reset: () -> Unit = {},
    val addWidget: (() -> Unit)? = null,
)

private fun notificationsOn(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun hasLocationPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
fun SettingsScreen(onOpenReminders: () -> Unit, onOpenTheme: () -> Unit = {}, onBack: (() -> Unit)? = null, vm: SettingsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var notificationsEnabled by remember { mutableStateOf(notificationsOn(context)) }
    var locating by remember { mutableStateOf(false) }
    var lastBackup by remember { mutableStateOf(readLastBackup(context)) }
    var pendingImport by remember { mutableStateOf<BackupFile?>(null) }
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = notificationsOn(context)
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
            if (!ok) say("located_fail")
        }
    }
    // The app asks for location only when you tap "Use current location".
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else say("located_fail")
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsEnabled = notificationsOn(context)
    }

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
            notificationsOff = !notificationsEnabled,
            locating = locating,
            onBack = onBack,
            cb = SettingsCallbacks(
                update = vm::launchUpdate,
                search = vm::search,
                pick = { scope.launch { vm.pickPlace(it) } },
                useLocation = {
                    if (hasLocationPermission(context)) locate()
                    else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                },
                openReminders = onOpenReminders,
                openTheme = onOpenTheme,
                setLanguage = { code ->
                    vm.launchUpdate { it.copy(language = code) }
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
                },
                turnOnNotifications = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                export = { exportLauncher.launch("mindful-backup-${LocalDate.now()}.json") },
                import = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                undo = { scope.launch { if (vm.undo()) say("undone") } },
                reset = { scope.launch { vm.reset(); say("reset") } },
                addWidget = requestWidgetPin(context),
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

/** Offers the system "Add to home screen" dialog for the habits widget, when the launcher supports it. */
private fun requestWidgetPin(context: Context): (() -> Unit)? {
    val manager = android.appwidget.AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return null
    return { manager.requestPinAppWidget(android.content.ComponentName(context, so.mindful.widget.HabitsWidgetReceiver::class.java), null, null) }
}

private fun readLastBackup(context: Context): java.time.Instant? =
    context.getSharedPreferences(so.mindful.data.backup.MindfulBackupAgent.PREFS, Context.MODE_PRIVATE)
        .getLong(so.mindful.data.backup.MindfulBackupAgent.KEY_LAST, 0L)
        .takeIf { it > 0 }?.let(java.time.Instant::ofEpochMilli)

private val METHOD_SHORT = mapOf(
    CalcMethod.MWL to "MWL", CalcMethod.ISNA to "ISNA", CalcMethod.EGYPTIAN to "Egypt", CalcMethod.KARACHI to "Karachi",
    CalcMethod.UMM_AL_QURA to "Umm al-Qura", CalcMethod.DUBAI to "Dubai", CalcMethod.MOONSIGHTING to "Moonsighting",
    CalcMethod.KUWAIT to "Kuwait", CalcMethod.QATAR to "Qatar", CalcMethod.SINGAPORE to "Singapore",
)

private val METHOD_LABELS = listOf(
    CalcMethod.MWL to "Muslim World League (MWL)",
    CalcMethod.ISNA to "ISNA (North America)",
    CalcMethod.EGYPTIAN to "Egyptian Authority",
    CalcMethod.KARACHI to "Karachi",
    CalcMethod.UMM_AL_QURA to "Umm al-Qura (Makkah)",
    CalcMethod.DUBAI to "Dubai",
    CalcMethod.MOONSIGHTING to "Moonsighting Committee",
    CalcMethod.KUWAIT to "Kuwait",
    CalcMethod.QATAR to "Qatar",
    CalcMethod.SINGAPORE to "Singapore",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(ui: SettingsUi, notificationsOff: Boolean, locating: Boolean, cb: SettingsCallbacks, onBack: (() -> Unit)? = null) {
    val s = ui.settings
    var pickCity by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val today = LocalDate.now(runCatching { s.zone }.getOrDefault(ZoneId.systemDefault()))
    val hijriMonths = stringArrayResource(R.array.hijri_months)

    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.settings_title), stringResource(R.string.settings_subtitle)) {
            if (onBack != null) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                    modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onBack).padding(6.dp),
                )
            }
        }
        LazyColumn(contentPadding = so.mindful.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            item {
                SettingsSection(stringResource(R.string.settings_section_location)) {
                    val coords = if (s.latitude != null && s.longitude != null) {
                        "%.2f°%s · %.2f°%s".format(abs(s.latitude), if (s.latitude >= 0) "N" else "S", abs(s.longitude), if (s.longitude >= 0) "E" else "W")
                    } else null
                    SettingsRow(
                        label = stringResource(R.string.settings_city),
                        value = s.city.ifBlank { stringResource(R.string.settings_city_not_set) },
                        supporting = coords,
                        icon = Icons.Outlined.LocationCity,
                        onClick = { pickCity = true },
                    )
                    RowDivider()
                    SettingsRow(
                        label = stringResource(if (locating) R.string.settings_locating else R.string.settings_use_location),
                        icon = Icons.Outlined.MyLocation,
                        onClick = if (locating) null else cb.useLocation,
                        trailing = null,
                    )
                    RowDivider()
                    SettingsRow(label = stringResource(R.string.settings_timezone), value = s.timezone, icon = Icons.Outlined.Public)
                }
            }
            item {
                SettingsSection(stringResource(R.string.settings_prayer_times)) {
                    DropdownRow(
                        label = stringResource(R.string.settings_method),
                        selected = s.method,
                        options = METHOD_LABELS,
                        display = { METHOD_SHORT.getValue(it) },
                        onSelect = { m -> cb.update { it.copy(method = m) } },
                        icon = Icons.Outlined.Tune,
                    )
                    RowDivider()
                    DropdownRow(
                        label = stringResource(R.string.settings_madhhab),
                        supporting = stringResource(R.string.settings_madhhab_note),
                        selected = s.madhhab,
                        options = listOf(
                            Madhhab.HANAFI to stringResource(R.string.settings_hanafi),
                            Madhhab.SHAFII to stringResource(R.string.settings_shafii),
                        ),
                        onSelect = { m -> cb.update { it.copy(madhhab = m) } },
                        icon = Icons.Outlined.WbSunny,
                    )
                    RowDivider()
                    DropdownRow(
                        label = stringResource(R.string.settings_high_lat),
                        selected = s.highLatRule,
                        options = listOf(
                            HighLatRule.MIDDLE_OF_NIGHT to stringResource(R.string.settings_high_lat_middle),
                            HighLatRule.SEVENTH_OF_NIGHT to stringResource(R.string.settings_high_lat_seventh),
                            HighLatRule.ANGLE_BASED to stringResource(R.string.settings_high_lat_angle),
                        ),
                        onSelect = { r -> cb.update { it.copy(highLatRule = r) } },
                        icon = Icons.Outlined.WbTwilight,
                    )
                    RowDivider()
                    val shown = Hijri.of(today, s.hijriOffset)
                    DropdownRow(
                        label = stringResource(R.string.settings_hijri_adjust),
                        supporting = stringResource(R.string.settings_hijri_today, "${shown.day} ${hijriMonths[shown.month - 1]}"),
                        selected = s.hijriOffset,
                        display = { o -> if (o > 0) "+$o" else "$o" },
                        options = (-2..2).map { o ->
                            val h = Hijri.of(today, o)
                            o to "${if (o > 0) "+$o" else "$o"} · ${h.day} ${hijriMonths[h.month - 1]}"
                        },
                        onSelect = { o -> cb.update { it.copy(hijriOffset = o) } },
                        icon = Icons.Outlined.CalendarMonth,
                    )
                }
            }
            item {
                SettingsSection(stringResource(R.string.settings_reminders)) {
                    if (notificationsOff) {
                        SettingsRow(
                            label = stringResource(R.string.settings_notifications_off),
                            icon = Icons.Outlined.NotificationsOff,
                            labelColor = Tokens.Now,
                            onClick = cb.turnOnNotifications,
                            trailing = { Text(stringResource(R.string.settings_turn_on), style = Type.Body.copy(color = Tokens.Accent, fontSize = 15.sp)) },
                        )
                        RowDivider()
                    }
                    SettingsRow(
                        label = stringResource(R.string.settings_prayer_reminders),
                        value = if (ui.prayersOn == 0) stringResource(R.string.settings_all_silent) else "${ui.prayersOn}/5",
                        icon = Icons.Outlined.NotificationsNone,
                        onClick = cb.openReminders,
                    )
                    RowDivider()
                    SwitchRow(
                        label = stringResource(R.string.settings_task_reminders),
                        supporting = stringResource(R.string.settings_task_reminders_note),
                        checked = s.taskRemindersEnabled,
                        onChange = { v -> cb.update { it.copy(taskRemindersEnabled = v) } },
                        icon = Icons.Outlined.Schedule,
                    )
                }
            }
            item {
                SettingsSection(stringResource(R.string.settings_section_app)) {
                    DropdownRow(
                        label = stringResource(R.string.settings_language),
                        selected = s.language,
                        options = listOf("en" to "English", "uz" to "Oʻzbekcha"),
                        onSelect = cb.setLanguage,
                        icon = Icons.Outlined.Language,
                    )
                    RowDivider()
                    val themeName = stringResource(so.mindful.ui.theme.ThemeCatalog.byKey(s.theme).name)
                    val appearanceName = when (s.appearance) {
                        so.mindful.data.settings.Appearance.SYSTEM -> stringResource(R.string.theme_appearance_system)
                        so.mindful.data.settings.Appearance.LIGHT -> stringResource(R.string.theme_appearance_light)
                        so.mindful.data.settings.Appearance.DARK -> stringResource(R.string.theme_appearance_dark)
                    }
                    SettingsRow(
                        label = stringResource(R.string.settings_theme),
                        value = "$themeName · $appearanceName",
                        icon = Icons.Outlined.Palette,
                        onClick = cb.openTheme,
                    )
                    RowDivider()
                    DropdownRow(
                        label = stringResource(R.string.settings_week_start),
                        selected = s.weekStart,
                        options = listOf(
                            so.mindful.data.settings.WeekStart.MONDAY to stringResource(R.string.week_start_monday),
                            so.mindful.data.settings.WeekStart.SATURDAY to stringResource(R.string.week_start_saturday),
                            so.mindful.data.settings.WeekStart.SUNDAY to stringResource(R.string.week_start_sunday),
                        ),
                        onSelect = { ws -> cb.update { it.copy(weekStart = ws) } },
                        supporting = stringResource(R.string.settings_week_start_hint),
                        icon = Icons.Outlined.CalendarViewWeek,
                    )
                    RowDivider()
                    SwitchRow(
                        label = stringResource(R.string.settings_completion_sound),
                        supporting = stringResource(R.string.settings_completion_sound_note),
                        checked = s.completionSound,
                        onChange = { v -> cb.update { it.copy(completionSound = v) } },
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    )
                    cb.addWidget?.let { add ->
                        RowDivider()
                        SettingsRow(stringResource(R.string.settings_add_widget), icon = Icons.Outlined.Widgets, onClick = add)
                    }
                }
            }
            item {
                SettingsSection(stringResource(R.string.settings_backup)) {
                    Text(
                        s.lastAutoBackupAt?.let { stringResource(R.string.settings_backup_auto, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(it.atZone(ZoneId.systemDefault()))) }
                            ?: stringResource(R.string.settings_backup_auto_unknown),
                        style = Type.Secondary.copy(fontSize = 13.sp),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                    )
                    SettingsRow(stringResource(R.string.settings_export_row), icon = Icons.Outlined.Upload, onClick = cb.export)
                    RowDivider()
                    SettingsRow(stringResource(R.string.settings_import_row), icon = Icons.Outlined.Download, onClick = cb.import)
                    if (ui.canUndo) {
                        RowDivider()
                        SettingsRow(stringResource(R.string.settings_undo_import), icon = Icons.Outlined.Restore, onClick = cb.undo)
                    }
                }
            }
            item {
                SettingsSection(null) {
                    SettingsRow(
                        label = stringResource(R.string.settings_reset),
                        icon = Icons.Outlined.DeleteForever,
                        labelColor = Tokens.Danger,
                        onClick = { confirmReset = true },
                        trailing = null,
                    )
                }
            }
        }
    }

    if (pickCity) {
        ModalBottomSheet(onDismissRequest = { pickCity = false }, containerColor = Tokens.Card) {
            CityPicker(search = cb.search, onPick = { cb.pick(it); pickCity = false }, onUseLocation = { cb.useLocation(); pickCity = false })
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.settings_reset)) },
            text = {
                Column {
                    Text(stringResource(R.string.settings_reset_body), style = Type.Secondary)
                    Box(Modifier.padding(top = 16.dp)) { HoldToConfirm(stringResource(R.string.settings_reset_hold)) { confirmReset = false; cb.reset() } }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel), color = Tokens.Ink) } },
            containerColor = Tokens.Card,
        )
    }
}

/** Search the offline list (and the phone's geocoder); or use the current location. */
@Composable
private fun CityPicker(search: suspend (String) -> List<Place>, onPick: (Place) -> Unit, onUseLocation: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Place>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(query) {
        if (query.isBlank()) { results = emptyList(); searched = false; return@LaunchedEffect }
        delay(300)
        results = search(query)
        searched = true
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).imePadding()) {
        Text(stringResource(R.string.settings_choose_city), style = Type.CardTitle, modifier = Modifier.padding(bottom = 12.dp))
        Field(query, { query = it }, stringResource(R.string.settings_city_placeholder), Modifier.focusRequester(focus))
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onUseLocation).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.MyLocation, null, tint = Tokens.Ink, modifier = Modifier.padding(end = 10.dp))
            Text(stringResource(R.string.settings_use_location), style = Type.Body)
        }
        results.take(8).forEach { p ->
            RowDivider()
            Column(Modifier.fillMaxWidth().clickable { onPick(p) }.padding(vertical = 12.dp)) {
                Text(p.city, style = Type.Body)
                Text(listOf(p.country, p.timezone.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "), style = Type.Secondary.copy(fontSize = 13.sp))
            }
        }
        if (searched && results.isEmpty()) Text(stringResource(R.string.settings_city_not_found), style = Type.Secondary, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun Field(value: String, onValue: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        textStyle = Type.Body.copy(fontSize = 17.sp),
        cursorBrush = SolidColor(Tokens.Ink),
        modifier = modifier,
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(shape).background(Tokens.Inset).border(1.dp, Tokens.Border, shape).padding(14.dp)) {
                if (value.isEmpty()) Text(placeholder, style = Type.Body.copy(color = Tokens.Label, fontSize = 17.sp))
                inner()
            }
        },
    )
}

/** A destructive action that only fires after a 1.5 s press, with a fill that shows progress. */
@Composable
private fun HoldToConfirm(label: String, onConfirm: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxWidth().height(46.dp).clip(shape).background(Tokens.Danger.copy(alpha = 0.12f))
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
        Text(label, style = Type.Body.copy(color = if (progress.value > 0.5f) Tokens.OnDanger else Tokens.Danger), modifier = Modifier.align(Alignment.Center))
    }
}
