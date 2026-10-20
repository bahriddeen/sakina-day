package uz.sakina.ui.onboarding

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.prayer.DaySchedule
import uz.sakina.prayer.Prayer
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.prayerName
import uz.sakina.ui.settings.APP_LANGUAGES
import uz.sakina.ui.settings.Place
import uz.sakina.ui.settings.UZBEK_NEW_ALPHABET
import uz.sakina.ui.theme.LocalMindfulColors
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type
import uz.sakina.ui.today.PrayerDial

private enum class Step { WELCOME, LOCATE, CITY, PERMISSIONS }

// The scene's own palette: the launcher icon's night blue and gold, whatever theme the app later uses.
private val Night = Color(0xFF16223D)
private val NightMid = Color(0xFF2E4778)
private val Dusk = Color(0xFF7D6B8E)
private val Glow = Color(0xFFE6A87A)
private val Silhouette = Color(0xFF0D1730)
private val Gold = Color(0xFFF2B84B)
private val OnGold = Color(0xFF1A2846)
private val Ink = Color(0xFF1C1B19)
private val Allowed = Color(0xFF2E8B57)

/**
 * First-run setup for new installs: welcome (with the language), location, city, permissions. Each step can be
 * skipped; finishing or skipping through to the end marks it done ([OnboardingViewModel.finish]).
 */
@Composable
fun OnboardingScreen(vm: OnboardingViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf(Step.WELCOME) }
    var cameFromCity by rememberSaveable { mutableStateOf(false) }
    var locateFailed by rememberSaveable { mutableStateOf(false) }
    val city by vm.city.collectAsStateWithLifecycle()

    fun go(next: Step) { step = next }
    BackHandler(enabled = step != Step.WELCOME) {
        step = when (step) {
            Step.PERMISSIONS -> if (cameFromCity) Step.CITY else Step.LOCATE
            Step.CITY -> Step.LOCATE
            else -> Step.WELCOME
        }
    }
    LightStatusIcons(step == Step.WELCOME)

    fun finish() {
        // The setup asked for notifications and battery itself; the app's own first-launch prompts mustn't follow.
        context.getSharedPreferences("first_run", Context.MODE_PRIVATE).edit()
            .putBoolean("asked_notifications", true).putBoolean("asked_battery", true).apply()
        scope.launch { vm.finish() }
    }

    AnimatedContent(
        step,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            (slideInHorizontally(tween(380, easing = FastOutSlowInEasing)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(380)))
                .togetherWith(slideOutHorizontally(tween(380, easing = FastOutSlowInEasing)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(260)))
        },
        label = "onboarding",
    ) { s ->
        when (s) {
            Step.WELCOME -> WelcomePage(onLanguage = { code -> scope.launch { vm.setLanguage(code) }; AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code)) }, onStart = { go(Step.LOCATE) })
            Step.LOCATE -> LocatePage(
                locate = vm::locate,
                onLocated = { cameFromCity = false; go(Step.PERMISSIONS) },
                onFailed = { locateFailed = true; go(Step.CITY) },
                onSkip = { locateFailed = false; go(Step.CITY) },
            )
            Step.CITY -> CityPage(
                failed = locateFailed,
                search = vm::search,
                locate = vm::locate,
                onPicked = { place -> scope.launch { vm.pick(place) }; cameFromCity = true; go(Step.PERMISSIONS) },
                onLocated = { cameFromCity = true; go(Step.PERMISSIONS) },
                onSkip = { cameFromCity = true; go(Step.PERMISSIONS) },
            )
            Step.PERMISSIONS -> PermissionsPage(city = city, onContinue = ::finish)
        }
    }
}

/** Dark status-bar icons on the light welcome page, light ones over the night scene; the app's own afterwards. */
@Composable
private fun LightStatusIcons(lightPage: Boolean) {
    val view = LocalView.current
    val appDark = LocalMindfulColors.current.isDark
    DisposableEffect(lightPage, appDark) {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = lightPage && !appDark
        onDispose { if (window != null) WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !appDark }
    }
}

// ---- 1. Welcome ----

@Composable
private fun WelcomePage(onLanguage: (String) -> Unit, onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tokens.Page).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) { LanguagePicker(onLanguage) }
        Spacer(Modifier.height(12.dp))
        AppIcon(Modifier.size(96.dp))
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.onb_welcome), style = Type.Body.copy(color = Tokens.Selected, fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.onb_title), textAlign = TextAlign.Center,
            style = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold, color = Tokens.Ink),
        )
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.onb_body), style = Type.Secondary.copy(fontSize = 16.sp, lineHeight = 22.sp), textAlign = TextAlign.Center)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { DialPreview(Modifier.widthIn(max = 380.dp).fillMaxWidth()) }
        Box(
            Modifier.fillMaxWidth().padding(bottom = 16.dp).height(56.dp).clip(RoundedCornerShape(28.dp)).background(Tokens.Selected)
                .clickable(role = Role.Button, onClick = onStart),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.onb_start), style = Type.Body.copy(color = Tokens.OnSelected, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)) }
    }
}

/** The launcher icon's two layers, cropped to a circle the way launchers show it. */
@Composable
private fun AppIcon(modifier: Modifier) {
    Box(modifier.shadow(14.dp, CircleShape).clip(CircleShape), contentAlignment = Alignment.Center) {
        // An adaptive icon is 108 units with the middle 72 visible.
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(144.dp))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(144.dp))
    }
}

/** English, Oʻzbekcha or Özbekça; picking one restarts the screen in that language, on this same page. */
@Composable
private fun LanguagePicker(onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    val systemUz = LocalConfiguration.current.locales[0].language == "uz"
    val current = when {
        tags.startsWith(UZBEK_NEW_ALPHABET) -> UZBEK_NEW_ALPHABET
        tags.startsWith("uz") -> "uz"
        tags.isNotEmpty() -> "en"
        systemUz -> "uz"
        else -> "en"
    }
    Box {
        Row(
            Modifier.clip(RoundedCornerShape(20.dp)).background(Tokens.Card).border(1.dp, Tokens.PillBorder, RoundedCornerShape(20.dp))
                .clickable(role = Role.Button) { open = true }.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Cupertino.Globe, stringResource(R.string.onb_language), tint = Tokens.Ink, modifier = Modifier.size(18.dp))
            Text(APP_LANGUAGES.first { it.first == current }.second, style = Type.Body.copy(fontSize = 15.sp), modifier = Modifier.padding(horizontal = 8.dp))
            Icon(Cupertino.ChevronDown, null, tint = Tokens.TextSecondary, modifier = Modifier.size(13.dp))
        }
        DropdownMenu(open, { open = false }) {
            for ((code, name) in APP_LANGUAGES) {
                DropdownMenuItem(
                    text = { Text(name, style = Type.Body.copy(fontWeight = if (code == current) FontWeight.SemiBold else FontWeight.Normal)) },
                    onClick = { open = false; if (code != current) onPick(code) },
                    trailingIcon = if (code == current) ({ Icon(Cupertino.Checkmark, null, tint = Tokens.Selected, modifier = Modifier.size(16.dp)) }) else null,
                )
            }
        }
    }
}

/** The app's prayer dial on a sample day, mid-afternoon with Asr next, so newcomers see what Today looks like. */
@Composable
private fun DialPreview(modifier: Modifier) {
    val zone = ZoneId.systemDefault()
    val day = remember { LocalDate.now(zone) }
    fun at(h: Int, m: Int): Instant = day.atTime(LocalTime.of(h, m)).atZone(zone).toInstant()
    val schedule = remember(day) {
        DaySchedule(
            day, day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant(),
            mapOf(
                Prayer.FAJR to at(5, 10), Prayer.SUNRISE to at(6, 35), Prayer.DHUHR to at(12, 15),
                Prayer.ASR to at(15, 40), Prayer.MAGHRIB to at(17, 55), Prayer.ISHA to at(19, 20),
            ),
        )
    }
    PrayerDial(
        schedule = schedule,
        now = at(14, 20),
        nextLabel = stringResource(R.string.today_next, prayerName(Prayer.ASR).uppercase()),
        countdown = stringResource(R.string.today_countdown, 1, 20),
        atLabel = stringResource(R.string.today_at, "15:40"),
        modifier = modifier,
    )
}

// ---- The night scene behind the other steps ----

@Composable
private fun NightScene(moon: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { drawScene(moon) }
        Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), content = content)
    }
}

/** A dusk sky over a mosque: night blue fading to a warm horizon, stars, a crescent, and a dark silhouette. */
private fun DrawScope.drawScene(moon: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(0f to Night, 0.42f to NightMid, 0.74f to Dusk, 1f to Glow))
    // Stars in the upper sky, fixed so they don't jump between steps.
    val rnd = Random(7)
    repeat(46) {
        val x = rnd.nextFloat() * w
        val y = rnd.nextFloat() * h * 0.52f
        val r = (0.6f + rnd.nextFloat() * 1.4f) * density
        drawCircle(Color.White.copy(alpha = 0.25f + rnd.nextFloat() * 0.55f * (1f - y / (h * 0.52f))), r, Offset(x, y))
    }
    // Crescent: a disc with an offset disc taken out.
    // The crescent, top-right, only where the text leaves room for it (the location step).
    if (moon) {
        val mc = Offset(w * 0.86f, h * 0.06f)
        val mr = w * 0.052f
        val disc = Path().apply { addOval(Rect(mc, mr)) }
        val bite = Path().apply { addOval(Rect(Offset(mc.x + mr * 0.45f, mc.y - mr * 0.25f), mr * 0.9f)) }
        drawCircle(Gold.copy(alpha = 0.1f), mr * 1.7f, mc)
        drawPath(Path().apply { op(disc, bite, PathOperation.Difference) }, Color(0xFFFFE7B0))
    }

    val ground = h * 0.9f
    val p = Path().apply {
        // Hall and ground.
        addRect(Rect(0f, ground, w, h))
        addRect(Rect(w * 0.16f, h * 0.76f, w * 0.84f, ground))
        // Side domes.
        addOval(Rect(Offset(w * 0.26f, h * 0.765f), w * 0.07f))
        addOval(Rect(Offset(w * 0.74f, h * 0.765f), w * 0.07f))
        // Drum and main dome.
        addRect(Rect(w * 0.34f, h * 0.705f, w * 0.66f, h * 0.765f))
        moveTo(w * 0.33f, h * 0.71f)
        cubicTo(w * 0.31f, h * 0.62f, w * 0.43f, h * 0.575f, w * 0.5f, h * 0.555f)
        cubicTo(w * 0.57f, h * 0.575f, w * 0.69f, h * 0.62f, w * 0.67f, h * 0.71f)
        close()
        addRect(Rect(w * 0.496f, h * 0.515f, w * 0.504f, h * 0.56f))
        // Two minarets with balconies and pointed caps.
        for (cx in listOf(w * 0.085f, w * 0.915f)) {
            addRect(Rect(cx - w * 0.024f, h * 0.53f, cx + w * 0.024f, ground))
            addRect(Rect(cx - w * 0.036f, h * 0.6f, cx + w * 0.036f, h * 0.612f))
            addRect(Rect(cx - w * 0.032f, h * 0.53f, cx + w * 0.032f, h * 0.54f))
            moveTo(cx - w * 0.026f, h * 0.53f); lineTo(cx, h * 0.465f); lineTo(cx + w * 0.026f, h * 0.53f); close()
        }
    }
    drawPath(p, Silhouette)
    // The finial's small crescent and warm lit windows.
    drawCircle(Gold, w * 0.012f, Offset(w * 0.5f, h * 0.508f))
    for (i in 0 until 5) {
        val x = w * (0.27f + i * 0.115f)
        drawRoundRect(Gold.copy(alpha = 0.55f), topLeft = Offset(x - w * 0.018f, h * 0.805f), size = androidx.compose.ui.geometry.Size(w * 0.036f, h * 0.05f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.018f))
    }
}

@Composable
private fun SkipButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.onb_skip), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.85f), letterSpacing = 0.5.sp),
        modifier = modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun GoldButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(Gold).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = OnGold)) }
}

/** Asks for location if needed, then finds the city. */
@Composable
private fun rememberLocate(locate: suspend () -> Boolean, onLocated: () -> Unit, onFailed: () -> Unit): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun run() { busy = true; scope.launch { val ok = locate(); busy = false; if (ok) onLocated() else onFailed() } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> if (r.values.any { it }) run() else onFailed() }
    val start = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) run() else ask.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }
    return busy to start
}

// ---- 2. Location ----

@Composable
private fun LocatePage(locate: suspend () -> Boolean, onLocated: () -> Unit, onFailed: () -> Unit, onSkip: () -> Unit) {
    val (busy, start) = rememberLocate(locate, onLocated = onLocated, onFailed = onFailed)
    NightScene(moon = true) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(top = 96.dp)) {
            val light = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Light, color = Color.White.copy(alpha = 0.78f))
            Text(stringResource(R.string.onb_locate_pre), style = light)
            Text(stringResource(R.string.onb_locate_key), style = light.copy(fontWeight = FontWeight.SemiBold, color = Color.White))
            Text(stringResource(R.string.onb_locate_post), style = light)
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (busy) {
                CircularProgressIndicator(color = Gold, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                Text(stringResource(R.string.onb_locating), style = TextStyle(fontSize = 15.sp, color = Color.White), modifier = Modifier.padding(top = 12.dp))
            } else {
                Row(
                    Modifier.clip(RoundedCornerShape(30.dp)).background(Night.copy(alpha = 0.35f)).border(BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f)), RoundedCornerShape(30.dp))
                        .clickable(role = Role.Button, onClick = start).padding(horizontal = 28.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Cupertino.Location, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.onb_locate_me), style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White, letterSpacing = 0.5.sp), modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
        SkipButton(onSkip, Modifier.align(Alignment.BottomEnd).padding(8.dp))
    }
}

// ---- 3. City ----

@Composable
private fun CityPage(
    failed: Boolean,
    search: suspend (String) -> List<Place>,
    locate: suspend () -> Boolean,
    onPicked: (Place) -> Unit,
    onLocated: () -> Unit,
    onSkip: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember { mutableStateListOf<Place>() }
    LaunchedEffect(query) {
        if (query.isNotBlank()) delay(250)
        val found = search(query)
        results.clear(); results.addAll(found)
    }
    var failedNow by remember { mutableStateOf(failed) }
    val (busy, start) = rememberLocate(locate, onLocated = onLocated, onFailed = { failedNow = true })
    NightScene {
        Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.onb_city_title), style = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = Color.White))
            Text(
                stringResource(if (failedNow) R.string.onb_locate_failed else R.string.onb_city_body),
                style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = if (failedNow) Color(0xFFFFD9A8) else Color.White.copy(alpha = 0.72f)),
                modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
            )
            // Search field.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Cupertino.Search, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                Box(Modifier.padding(start = 10.dp).weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.onb_city_search), style = TextStyle(fontSize = 16.sp, color = Color.White.copy(alpha = 0.55f)))
                    BasicTextField(query, { query = it.take(60) }, singleLine = true, textStyle = TextStyle(fontSize = 16.sp, color = Color.White), cursorBrush = SolidColor(Gold), modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(12.dp))
            FrostedRow(onClick = start) {
                Icon(Cupertino.Location, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Column(Modifier.padding(start = 14.dp).weight(1f)) {
                    Text(stringResource(R.string.onb_current_location), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White))
                    Text(stringResource(if (busy) R.string.onb_locating else R.string.onb_locate_me), style = TextStyle(fontSize = 14.sp, color = Color.White.copy(alpha = 0.65f)))
                }
                if (busy) CircularProgressIndicator(color = Gold, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            }
            Text(
                stringResource(if (query.isBlank()) R.string.onb_suggested else R.string.onb_results).uppercase(),
                style = TextStyle(fontSize = 12.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.6f)),
                modifier = Modifier.padding(top = 22.dp, bottom = 8.dp, start = 4.dp),
            )
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (results.isEmpty() && query.isNotBlank()) {
                    item { Text(stringResource(R.string.onb_no_results), style = TextStyle(fontSize = 15.sp, color = Color.White.copy(alpha = 0.7f)), modifier = Modifier.padding(4.dp)) }
                }
                items(results, key = { "${it.city}|${it.lat}|${it.lng}" }) { place ->
                    FrostedRow(onClick = { onPicked(place) }) {
                        Column(Modifier.weight(1f)) {
                            Text(place.city, style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White))
                            if (place.country.isNotBlank()) Text(place.country, style = TextStyle(fontSize = 14.sp, color = Color.White.copy(alpha = 0.6f)))
                        }
                        Icon(Cupertino.ChevronForward, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { SkipButton(onSkip) }
        }
    }
}

@Composable
private fun FrostedRow(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(16.dp)).background(Night.copy(alpha = 0.78f))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

// ---- 4. Permissions ----

private fun notificationsAllowed(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryFree(context: Context) = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

@android.annotation.SuppressLint("BatteryLife")
@Composable
private fun PermissionsPage(city: String?, onContinue: () -> Unit) {
    val context = LocalContext.current
    var notifications by remember { mutableStateOf(notificationsAllowed(context)) }
    var battery by remember { mutableStateOf(batteryFree(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    // Back from a system screen: read both again.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) { notifications = notificationsAllowed(context); battery = batteryFree(context) } }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> notifications = ok; asked = true }
    val activity = context as? android.app.Activity
    // After a refusal Android may stop showing its prompt; then the button opens the app's notification settings.
    val blocked = asked && !notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false

    NightScene {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(28.dp))
            if (city != null) {
                Row(
                    Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Cupertino.MapPin, null, tint = Gold, modifier = Modifier.size(14.dp))
                    Text(city, style = TextStyle(fontSize = 14.sp, color = Color.White), modifier = Modifier.padding(start = 6.dp))
                }
                Spacer(Modifier.height(14.dp))
            }
            Text(stringResource(R.string.onb_perm_title), style = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold, color = Color.White))
            Text(stringResource(R.string.onb_perm_body), style = TextStyle(fontSize = 15.sp, color = Color.White.copy(alpha = 0.72f)), modifier = Modifier.padding(top = 8.dp, bottom = 22.dp))
            PermissionCard(
                icon = Cupertino.Bell, iconTint = Color(0xFF3D7BE0),
                title = stringResource(R.string.onb_notif_title), body = stringResource(R.string.onb_notif_body),
                done = notifications, doneText = stringResource(R.string.onb_allowed),
                action = stringResource(if (blocked) R.string.onb_open_settings else R.string.onb_allow),
                onAction = {
                    if (blocked) context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                    else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
            )
            Spacer(Modifier.height(12.dp))
            PermissionCard(
                icon = Cupertino.BoltFill, iconTint = Allowed,
                title = stringResource(R.string.onb_battery_title), body = stringResource(R.string.onb_battery_body),
                done = battery, doneText = stringResource(R.string.onb_done), action = stringResource(R.string.onb_turn_off),
                onAction = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).setData(Uri.parse("package:${context.packageName}")))
                    }.onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
                },
            )
            Spacer(Modifier.weight(1f))
            GoldButton(stringResource(R.string.onb_continue), onContinue, Modifier.padding(bottom = 16.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    body: String,
    done: Boolean,
    doneText: String,
    action: String,
    onAction: () -> Unit,
) {
    val bg by androidx.compose.animation.animateColorAsState(if (done) Color(0xFFEAF6EE) else Color.White.copy(alpha = 0.94f), label = "permCard")
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(iconTint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(19.dp))
            }
            Text(title, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ink), modifier = Modifier.padding(start = 12.dp))
        }
        Text(body, style = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, color = Ink.copy(alpha = 0.72f)), modifier = Modifier.padding(top = 10.dp, start = 46.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
            if (done) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Icon(Cupertino.CheckmarkCircleFill, null, tint = Allowed, modifier = Modifier.size(18.dp))
                    Text(doneText, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Allowed), modifier = Modifier.padding(start = 6.dp))
                }
            } else {
                Text(
                    action, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).border(1.5.dp, Ink, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onAction).padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}
