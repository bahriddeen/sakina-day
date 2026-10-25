package uz.sakina.more

import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.compose.foundation.shape.CircleShape
import uz.sakina.R
import uz.sakina.ui.components.CardShape
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.ProgressRing
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SectionLabel
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type
import kotlin.math.roundToInt

data class MoreCard(val app: MiniApp, val status: MiniAppStatus?)

@HiltViewModel
class MoreViewModel @Inject constructor(apps: Set<@JvmSuppressWildcards MiniApp>) : ViewModel() {
    private val sorted = apps.sortedWith(compareBy({ it.section }, { it.order }))

    val cards: StateFlow<List<MoreCard>> = combine(sorted.map { app -> app.status().map { MoreCard(app, it) } }) { it.toList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), sorted.map { MoreCard(it, null) })
}

@Composable
fun MoreScreen(onOpen: (MiniApp) -> Unit, onOpenSettings: () -> Unit = {}, vm: MoreViewModel = hiltViewModel()) {
    val cards by vm.cards.collectAsStateWithLifecycle()
    MoreContent(cards, onOpen, onOpenSettings)
}

/** The mini-apps as cards; the app's settings are the gear at the top right. */
@Composable
fun MoreContent(cards: List<MoreCard>, onOpen: (MiniApp) -> Unit, onOpenSettings: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.more_title)) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) { Icon(Cupertino.GearAlt, stringResource(R.string.settings_title), tint = Tokens.Ink, modifier = Modifier.size(24.dp)) }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (section in MiniAppSection.entries) {
                val inSection = cards.filter { it.app.section == section }
                if (inSection.isEmpty()) continue
                item(key = "label-$section") {
                    SectionLabel(
                        stringResource(if (section == MiniAppSection.TOOLS) R.string.more_section_tools else R.string.more_section_app),
                        Modifier.padding(start = 4.dp, top = if (section == MiniAppSection.TOOLS) 0.dp else 8.dp),
                    )
                }
                items(inSection, key = { it.app.id }) { MiniAppCard(it, onClick = { onOpen(it.app) }) }
            }
        }
    }
}

/** Icon tile, title and live status; a ring when the mini-app has progress to show. (No description line: the owner wanted the cards clean.) */
@Composable
fun MiniAppCard(card: MoreCard, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, label = "press")
    val status = card.status
    MCard(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CardShape)
            .clickable(interaction, ripple(), role = Role.Button, onClick = onClick),
        padding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Tokens.Inset),
                contentAlignment = Alignment.Center,
            ) { Icon(card.app.icon, null, tint = Tokens.Ink, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(card.app.title), style = Type.CardTitle.copy(fontWeight = FontWeight.Medium, fontSize = 17.sp))
                if (status != null) {
                    Text(
                        stringResource(status.text, *status.args.toTypedArray()),
                        style = Type.Figures.copy(fontSize = 13.sp),
                        modifier = Modifier.padding(top = 3.dp),
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            val progress = status?.progress
            if (progress != null) {
                ProgressRing(
                    progress = progress,
                    size = 42.dp,
                    stroke = 4.dp,
                    center = {
                        Text(
                            "${(progress.coerceIn(0f, 1f) * 100).roundToInt()}%",
                            style = Type.Label.copy(fontSize = 10.sp, color = Tokens.Ink, letterSpacing = 0.sp),
                        )
                    },
                )
            } else {
                Icon(Cupertino.ChevronForward, null, tint = Tokens.Label, modifier = Modifier.size(22.dp))
            }
        }
    }
}
