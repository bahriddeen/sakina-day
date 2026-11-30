package uz.sakina.alarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.serialization.Serializable
import uz.sakina.R
import uz.sakina.ui.icons.Cupertino

@Serializable object AlarmHealthRoute

@Composable
fun AlarmHealthScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var blocks by remember { mutableStateOf(AlarmHealth.blocks(AlarmHealth.read(context))) }
    fun read() { blocks = AlarmHealth.blocks(AlarmHealth.read(context)) }
    // Coming back from the phone's settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { read() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) AlarmHealth.fix(context, AlarmBlock.NOTIFICATIONS) // Android has stopped asking, or asked and was refused
        read()
    }
    AlarmHealthContent(
        blocks, onBack,
        onFix = {
            if (it == AlarmBlock.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            else AlarmHealth.fix(context, it)
        },
        onDone = { AlarmHealth.done(context, it); read() },
    )
}

@Composable
fun AlarmHealthContent(blocks: List<AlarmBlock>, onBack: () -> Unit, onFix: (AlarmBlock) -> Unit, onDone: (AlarmBlock) -> Unit) {
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(stringResource(R.string.alarm_blocked), left = { AlarmBarIcon(Cupertino.ChevronBack, stringResource(R.string.cd_back), onClick = onBack) })
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp).navigationBarsPadding()) {
            if (blocks.isEmpty()) {
                AlarmGroup { Text(stringResource(R.string.alarm_block_none), style = AlarmType.Body, color = AlarmColors.Ink, modifier = Modifier.padding(16.dp)) }
            }
            for (block in blocks) {
                val (title, text) = when (block) {
                    AlarmBlock.NOTIFICATIONS -> R.string.alarm_block_notifications to R.string.alarm_block_notifications_text
                    AlarmBlock.FULL_SCREEN -> R.string.alarm_block_screen to R.string.alarm_block_screen_text
                    AlarmBlock.EXACT -> R.string.alarm_block_exact to R.string.alarm_block_exact_text
                    AlarmBlock.BATTERY -> R.string.alarm_block_battery to R.string.alarm_block_battery_text
                    AlarmBlock.SILENCE -> R.string.alarm_block_silence to R.string.alarm_block_silence_text
                    AlarmBlock.XIAOMI -> R.string.alarm_block_xiaomi to R.string.alarm_block_xiaomi_text
                    AlarmBlock.AUTOSTART -> R.string.alarm_block_autostart to R.string.alarm_block_autostart_text
                }
                AlarmGroup(Modifier.padding(bottom = 14.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(title), style = AlarmType.Headline, color = AlarmColors.Ink, modifier = Modifier.semantics { heading() })
                        Text(stringResource(text), style = AlarmType.Subhead, color = AlarmColors.Secondary, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                        // Nothing tells the app whether these were allowed, so someone has to say so.
                        val ask = block == AlarmBlock.XIAOMI || block == AlarmBlock.AUTOSTART
                        AlarmWideButton(stringResource(if (ask) R.string.alarm_camera_settings else R.string.alarm_fix)) { onFix(block) }
                        if (ask) AlarmWideButton(stringResource(R.string.alarm_block_xiaomi_done), Modifier.padding(top = 10.dp), filled = false) { onDone(block) }
                    }
                }
            }
        }
    }
}
