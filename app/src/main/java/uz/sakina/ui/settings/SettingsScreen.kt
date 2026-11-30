package uz.sakina.ui.settings

import androidx.compose.foundation.layout.navigationBarsPadding
import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.icons.Cupertino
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import uz.sakina.R
import uz.sakina.alarm.ui.AlarmHealth
import uz.sakina.prayer.DuhaReminder
import uz.sakina.prayer.TahajjudReminder
import uz.sakina.data.backup.BackupError
import uz.sakina.data.backup.BackupFile
import uz.sakina.data.backup.BackupParseResult
import uz.sakina.data.settings.AppSettings
import uz.sakina.prayer.AdhanPrayerTimesSource
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.CivilPrayerTimes
import uz.sakina.prayer.Hijri
import uz.sakina.prayer.HighLatRule
import uz.sakina.prayer.Madhhab
import uz.sakina.prayer.Prayer
import uz.sakina.ui.clock
import uz.sakina.ui.prayerName
import uz.sakina.ui.components.ChoiceRow
import uz.sakina.ui.components.Option
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.PrimaryButton
import uz.sakina.ui.components.RowDivider
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SettingsRow
import uz.sakina.ui.components.SettingsSection
import uz.sakina.ui.components.SwitchRow
import uz.sakina.ui.formatUi
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

data class SettingsCallbacks(
    val update: ((AppSettings) -> AppSettings) -> Unit = {},
    val search: suspend (String) -> List<Place> = { emptyList() },
    val pick: (Place) -> Unit = {},
    val useLocation: () -> Unit = {},
    val openReminders: () -> Unit = {},
    val openNafl: () -> Unit = {},
    val openTheme: () -> Unit = {},
    val openAppIcon: () -> Unit = {},
    val setLanguage: (String) -> Unit = {},
    val turnOnNotifications: () -> Unit = {},
    val export: () -> Unit = {},
    val import: () -> Unit = {},
    val undo: () -> Unit = {},
    val reset: () -> Unit = {},
    val openWidgets: () -> Unit = {},
    val openBackground: () -> Unit = {},
)

/** Writes an export into the document the user picked; false when it couldn't be (the provider refused it, or the phone is full). */
internal suspend fun writeBackup(resolver: android.content.ContentResolver, uri: android.net.Uri, json: String): Boolean =
    withContext(Dispatchers.IO) {
        try {
            resolver.openOutputStream(uri)?.use { it.write(json.toByteArray()); true } ?: false
        } catch (e: java.io.IOException) {
            false
        } catch (e: SecurityException) {
            false
        }
    }

private fun notificationsOn(context: Context) = NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun hasLocationPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
fun SettingsScreen(
    onOpenReminders: () -> Unit,
    onOpenNafl: () -> Unit = {},
    onOpenTheme: () -> Unit = {},
    onOpenAppIcon: () -> Unit = {},
    onOpenWidgets: () -> Unit = {},
    onOpenBackground: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var notificationsEnabled by remember { mutableStateOf(notificationsOn(context)) }
    var remindersBlocked by remember { mutableStateOf(AlarmHealth.remindersBlocked(AlarmHealth.read(context))) }
    var locating by remember { mutableStateOf(false) }
    var lastBackup by remember { mutableStateOf(readLastBackup(context)) }
    var pendingImport by remember { mutableStateOf<BackupFile?>(null) }
    LifecycleResumeEffect(Unit) {
        notificationsEnabled = notificationsOn(context)
        remindersBlocked = AlarmHealth.remindersBlocked(AlarmHealth.read(context))
        lastBackup = readLastBackup(context)
        onPauseOrDispose { }
    }

    val msg = mapOf(
        "located_fail" to stringResource(R.string.settings_location_failed),
        "exported" to stringResource(R.string.settings_export_done),
        "export_failed" to stringResource(R.string.settings_export_failed),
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
            say(if (writeBackup(context.contentResolver, uri, vm.exportJson())) "exported" else "export_failed")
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
            remindersBlocked = remindersBlocked,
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
                openNafl = onOpenNafl,
                openTheme = onOpenTheme,
                openAppIcon = onOpenAppIcon,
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
                export = { exportLauncher.launch("sakina-backup-${LocalDate.now(ui?.settings?.zone ?: ZoneId.systemDefault())}.json") },
                import = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                undo = { scope.launch { if (vm.undo()) say("undone") } },
                reset = { scope.launch { vm.reset(); say("reset") } },
                openWidgets = onOpenWidgets,
                openBackground = onOpenBackground,
            ),
        )
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp))
    }

    pendingImport?.let { file ->
        ImportConfirmDialog(
            file = file,
            zone = ui?.settings?.zone ?: ZoneId.systemDefault(),
            onCancel = { pendingImport = null },
            onReplace = {
                pendingImport = null
                scope.launch { say(if (vm.import(file)) "imported" else "corrupt") }
            },
        )
    }
}

private fun readLastBackup(context: Context): java.time.Instant? =
    context.getSharedPreferences(uz.sakina.data.backup.MindfulBackupAgent.PREFS, Context.MODE_PRIVATE)
        .getLong(uz.sakina.data.backup.MindfulBackupAgent.KEY_LAST, 0L)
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
fun SettingsContent(ui: SettingsUi, notificationsOff: Boolean, locating: Boolean, cb: SettingsCallbacks, onBack: (() -> Unit)? = null, remindersBlocked: Boolean = false) {
    val s = ui.settings
    var pickCity by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val today = LocalDate.now(runCatching { s.zone }.getOrDefault(ZoneId.systemDefault()))
    val hijriMonths = stringArrayResource(R.array.hijri_months)

    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.settings_title), onBack = onBack)
        LazyColumn(contentPadding = uz.sakina.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            item {
                SettingsSection(stringResource(R.string.settings_section_location)) {
                    val coords = if (s.latitude != null && s.longitude != null) {
                        "%.2f°%s · %.2f°%s".format(abs(s.latitude), if (s.latitude >= 0) "N" else "S", abs(s.longitude), if (s.longitude >= 0) "E" else "W")
                    } else null
                    SettingsRow(
                        label = stringResource(R.string.settings_city),
                        value = s.city.ifBlank { stringResource(R.string.settings_city_not_set) },
                        supporting = coords,
                        icon = Cupertino.Building2Fill,
                        onClick = { pickCity = true },
                    )
                    RowDivider()
                    SettingsRow(
                        label = stringResource(if (locating) R.string.settings_locating else R.string.settings_use_location),
                        icon = Cupertino.Location,
                        onClick = if (locating) null else cb.useLocation,
                        trailing = null,
                    )
                    RowDivider()
                    SettingsRow(label = stringResource(R.string.settings_timezone), value = s.timezone, icon = Cupertino.Globe)
                }
            }
            item {
                SettingsSection(stringResource(R.string.settings_prayer_times)) {
                    ChoiceRow(
                        title = stringResource(R.string.settings_method),
                        selected = s.method,
                        options = METHOD_LABELS.map { (m, label) -> Option(m, label) },
                        display = { METHOD_SHORT.getValue(it) },
                        onSelect = { m -> cb.update { it.copy(method = m) } },
                        leadingIcon = Cupertino.SliderHorizontal3,
                        preview = { m -> FajrIshaPreview(s, today) { it.copy(method = m) } },
                    )
                    RowDivider()
                    ChoiceRow(
                        title = stringResource(R.string.settings_madhhab),
                        supporting = stringResource(R.string.settings_madhhab_note),
                        selected = s.madhhab,
                        options = listOf(
                            Madhhab.HANAFI to stringResource(R.string.settings_hanafi),
                            Madhhab.SHAFII to stringResource(R.string.settings_shafii),
                        ).map { (m, label) ->
                            Option(m, label, trailing = timesWith(s, today) { it.copy(madhhab = m) }?.let { t -> clock(t.asr, s.zone) })
                        },
                        onSelect = { m -> cb.update { it.copy(madhhab = m) } },
                        leadingIcon = Cupertino.SunMax,
                    )
                    RowDivider()
                    ChoiceRow(
                        title = stringResource(R.string.settings_high_lat),
                        selected = s.effectiveHighLatRule,
                        options = listOf(
                            Option(HighLatRule.MIDDLE_OF_NIGHT, stringResource(R.string.settings_high_lat_middle)),
                            Option(HighLatRule.SEVENTH_OF_NIGHT, stringResource(R.string.settings_high_lat_seventh)),
                            Option(HighLatRule.ANGLE_BASED, stringResource(R.string.settings_high_lat_angle)),
                        ),
                        onSelect = { r -> cb.update { it.choosingHighLatRule(r) } },
                        leadingIcon = Cupertino.Sunrise,
                        preview = { r -> FajrIshaPreview(s, today) { it.choosingHighLatRule(r) } },
                    )
                    RowDivider()
                    val shown = Hijri.of(today, s.hijriOffset)
                    ChoiceRow(
                        title = stringResource(R.string.settings_hijri_adjust),
                        supporting = stringResource(R.string.settings_hijri_today, "${shown.day} ${hijriMonths[shown.month - 1]}"),
                        sheetSubtitle = stringResource(R.string.settings_hijri_note),
                        selected = s.hijriOffset,
                        display = { o -> if (o > 0) "+$o" else "$o" },
                        options = (-2..2).map { o ->
                            val h = Hijri.of(today, o)
                            Option(o, "${h.day} ${hijriMonths[h.month - 1]}", trailing = if (o > 0) "+$o" else "$o")
                        },
                        onSelect = { o -> cb.update { it.copy(hijriOffset = o) } },
                        leadingIcon = Cupertino.Calendar,
                    )
                }
            }
            item {
                SettingsSection(stringResource(R.string.settings_reminders)) {
                    if (notificationsOff) {
                        SettingsRow(
                            label = stringResource(R.string.settings_notifications_off),
                            icon = Cupertino.BellSlash,
                            labelColor = Tokens.Now,
                            onClick = cb.turnOnNotifications,
                            trailing = { Text(stringResource(R.string.settings_turn_on), style = Type.Body.copy(color = Tokens.Accent, fontSize = 15.sp)) },
                        )
                        RowDivider()
                    }
                    if (remindersBlocked) {
                        SettingsRow(
                            label = stringResource(R.string.settings_background_blocked),
                            icon = Cupertino.BoltFill,
                            labelColor = Tokens.Now,
                            onClick = cb.openBackground,
                            trailing = { Text(stringResource(R.string.alarm_fix), style = Type.Body.copy(color = Tokens.Accent, fontSize = 15.sp)) },
                        )
                        RowDivider()
                    }
                    SettingsRow(
                        label = stringResource(R.string.settings_prayer_reminders),
                        value = if (ui.prayersOn == 0) stringResource(R.string.settings_all_silent) else "${ui.prayersOn}/5",
                        icon = Cupertino.Bell,
                        onClick = cb.openReminders,
                    )
                    RowDivider()
                    val naflOn = listOf(s.duha != DuhaReminder.OFF, s.tahajjud != TahajjudReminder.OFF).count { it }
                    SettingsRow(
                        label = stringResource(R.string.nafl_title),
                        value = if (naflOn == 0) stringResource(R.string.reminders_off) else "$naflOn/2",
                        icon = Cupertino.MoonStars,
                        onClick = cb.openNafl,
                    )
                    RowDivider()
                    SwitchRow(
                        label = stringResource(R.string.settings_task_reminders),
                        checked = s.taskRemindersEnabled,
                        onChange = { v -> cb.update { it.copy(taskRemindersEnabled = v) } },
                        icon = Cupertino.Clock,
                    )
                }
            }
            item {
                SettingsSection(stringResource(R.string.settings_section_app)) {
                    ChoiceRow(
                        title = stringResource(R.string.settings_language),
                        selected = appLanguage(AppCompatDelegate.getApplicationLocales().toLanguageTags(), LocalConfiguration.current.locales[0].language),
                        options = APP_LANGUAGES.map { (code, name) -> Option(code, name) },
                        onSelect = cb.setLanguage,
                        leadingIcon = Cupertino.BubbleLeftBubbleRight,
                        sheetSubtitle = stringResource(R.string.settings_language_note),
                    )
                    RowDivider()
                    val themeName = stringResource(uz.sakina.ui.theme.ThemeCatalog.byKey(s.theme).name)
                    val appearanceName = when (s.appearance) {
                        uz.sakina.data.settings.Appearance.SYSTEM -> stringResource(R.string.theme_appearance_system)
                        uz.sakina.data.settings.Appearance.LIGHT -> stringResource(R.string.theme_appearance_light)
                        uz.sakina.data.settings.Appearance.DARK -> stringResource(R.string.theme_appearance_dark)
                    }
                    SettingsRow(
                        label = stringResource(R.string.settings_theme),
                        value = "$themeName · $appearanceName",
                        icon = Cupertino.Paintbrush,
                        onClick = cb.openTheme,
                    )
                    RowDivider()
                    val icon = uz.sakina.appicon.AppIcons.byKey(s.appIcon)
                    val iconName = stringResource(uz.sakina.ui.theme.ThemeCatalog.byKey(icon.theme).name)
                    SettingsRow(
                        label = stringResource(R.string.settings_app_icon),
                        value = if (icon.light) "$iconName · ${stringResource(R.string.theme_appearance_light)}" else iconName,
                        icon = Cupertino.MoonStars,
                        onClick = cb.openAppIcon,
                    )
                    RowDivider()
                    ChoiceRow(
                        title = stringResource(R.string.settings_week_start),
                        selected = s.weekStart,
                        options = listOf(
                            Option(uz.sakina.data.settings.WeekStart.MONDAY, stringResource(R.string.week_start_monday)),
                            Option(uz.sakina.data.settings.WeekStart.SATURDAY, stringResource(R.string.week_start_saturday)),
                            Option(uz.sakina.data.settings.WeekStart.SUNDAY, stringResource(R.string.week_start_sunday)),
                        ),
                        onSelect = { ws -> cb.update { it.copy(weekStart = ws) } },
                        leadingIcon = Cupertino.Calendar,
                    )
                    RowDivider()
                    SwitchRow(
                        label = stringResource(R.string.settings_completion_sound),
                        checked = s.completionSound,
                        onChange = { v -> cb.update { it.copy(completionSound = v) } },
                        icon = Cupertino.Speaker2,
                    )
                    RowDivider()
                    SwitchRow(
                        label = stringResource(R.string.settings_today_shortcuts),
                        checked = s.todayShortcuts,
                        onChange = { v -> cb.update { it.copy(todayShortcuts = v) } },
                        supporting = stringResource(R.string.settings_today_shortcuts_sub),
                        icon = Cupertino.SquarePencil,
                    )
                    RowDivider()
                    SettingsRow(stringResource(R.string.settings_add_widget), icon = Cupertino.SquareGrid2x2, onClick = cb.openWidgets)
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
                    SettingsRow(stringResource(R.string.settings_export_row), icon = Cupertino.SquareArrowUp, onClick = cb.export)
                    RowDivider()
                    SettingsRow(stringResource(R.string.settings_import_row), icon = Cupertino.SquareArrowDown, onClick = cb.import)
                    if (ui.canUndo) {
                        RowDivider()
                        SettingsRow(stringResource(R.string.settings_undo_import), icon = Cupertino.ArrowCounterclockwise, onClick = cb.undo)
                    }
                }
            }
            item {
                SettingsSection(null) {
                    SettingsRow(
                        label = stringResource(R.string.settings_reset),
                        icon = Cupertino.Trash,
                        labelColor = Tokens.Now,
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

/** What the chosen backup holds, and a last chance to back out: importing replaces everything on the phone. */
@Composable
internal fun ImportConfirmDialog(file: BackupFile, zone: ZoneId, onCancel: () -> Unit, onReplace: () -> Unit) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val parts = buildList {
        add(pluralStringResource(R.plurals.settings_import_tasks, file.activities.size, file.activities.size))
        add(pluralStringResource(R.plurals.settings_import_books, file.books.size, file.books.size))
        if (file.notes.isNotEmpty()) add(pluralStringResource(R.plurals.settings_import_notes, file.notes.size, file.notes.size))
        file.notesInNotes().takeIf { it > 0 }?.let { add(pluralStringResource(R.plurals.settings_import_notebook, it, it)) }
        if (file.hasQazoCounts()) add(stringResource(R.string.settings_import_qazo))
    }
    val date = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm").formatUi(file.exportedAt.atZone(zone), locale)
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.settings_import_title), style = Type.Body.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)) },
        text = {
            Column {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tokens.Inset).padding(16.dp)) {
                    Text(date, style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold))
                    Text(parts.joinToString(" · ") { it.replace(' ', '\u00A0') }, style = Type.Secondary.copy(fontSize = 16.sp), modifier = Modifier.padding(top = 4.dp))
                }
                Text(stringResource(R.string.settings_import_body), style = Type.Body.copy(fontSize = 17.sp, lineHeight = 24.sp), modifier = Modifier.padding(top = 20.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onReplace) { Text(stringResource(R.string.settings_import_replace), style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel), style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Tokens.TextSecondary)) }
        },
        containerColor = Tokens.Card,
    )
}

/** Notes in the Notes app's section, as its All Notes counts them (Recently Deleted left out); `notes` are day notes. */
private fun BackupFile.notesInNotes(): Int {
    val data = extras["notes"] ?: return 0
    val d = runCatching { uz.sakina.util.MindfulJson.decodeFromJsonElement(uz.sakina.notes.NotesBackupData.serializer(), data) }.getOrNull() ?: return 0
    return d.notes.count { it.deletedAt == null }
}

/** The Qazo section of a backup has counts or history in it (it is present, but empty, when the tracker was never used). */
private fun BackupFile.hasQazoCounts(): Boolean {
    val data = extras["qazo"] ?: return false
    val d = runCatching { uz.sakina.util.MindfulJson.decodeFromJsonElement(uz.sakina.qazo.QazoBackupData.serializer(), data) }.getOrNull() ?: return false
    return d.counters.isNotEmpty() || d.log.isNotEmpty()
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
            Icon(Cupertino.Location, null, tint = Tokens.Ink, modifier = Modifier.padding(end = 10.dp))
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

/** A destructive action that only fires after a 1.5 s press, with a fill that shows progress. Red (`Now`), not the brown `Danger`. */
@Composable
private fun HoldToConfirm(label: String, onConfirm: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxWidth().height(46.dp).clip(shape).background(Tokens.Now.copy(alpha = 0.12f))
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
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.value).background(Tokens.Now))
        Text(label, style = Type.Body.copy(color = if (progress.value > 0.5f) Tokens.OnNow else Tokens.Now), modifier = Modifier.align(Alignment.Center))
    }
}

/** Today's prayer times as they would be after [change], for the choice sheets; null until a city is set. */
private fun timesWith(s: AppSettings, today: LocalDate, change: (AppSettings) -> AppSettings): CivilPrayerTimes? =
    change(s).prayerSettings()?.let { AdhanPrayerTimesSource(it).timesOn(today) }

/** "Today: Fajr 05:06 · Isha 18:46" for the setting being considered: the times the method and night rule move. */
@Composable
private fun FajrIshaPreview(s: AppSettings, today: LocalDate, change: (AppSettings) -> AppSettings) {
    val t = timesWith(s, today, change) ?: return
    val times = "${prayerName(Prayer.FAJR)} ${clock(t.fajr, s.zone)} · ${prayerName(Prayer.ISHA)} ${clock(t.isha, s.zone)}"
    Text(
        stringResource(R.string.settings_hijri_today, times),
        style = MaterialTheme.typography.bodyMedium
            .copy(color = MaterialTheme.colorScheme.onSurfaceVariant, fontFeatureSettings = "tnum"),
    )
}

/**
 * The language the app is showing: the one picked in the app ([appLocales], AppCompat's tags, which it keeps itself),
 * else the [phone]'s when the app has it, else English. `AppSettings.language` is only a copy, written on a pick.
 */
internal fun appLanguage(appLocales: String, phone: String): String = when {
    appLocales.startsWith("uz") -> "uz"
    appLocales.startsWith("ru") -> "ru"
    appLocales.isNotEmpty() -> "en"
    phone == "uz" || phone == "ru" -> phone
    else -> "en"
}

/** The app's languages, as (code, name in that language), for Settings and the first-run setup. */
val APP_LANGUAGES = listOf("en" to "English", "uz" to "Özbekça", "ru" to "Русский")
