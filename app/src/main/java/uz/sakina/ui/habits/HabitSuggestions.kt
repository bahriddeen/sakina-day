package uz.sakina.ui.habits

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.planner.HabitKind
import uz.sakina.prayer.Prayer
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/** A ready-made habit offered on an empty Habits tab: one tap adds it with its name, note, prayer, length, icon and colour. */
enum class HabitSuggestion(
    @StringRes val label: Int,
    @StringRes val title: Int,
    @StringRes val description: Int,
    val prayer: Prayer,
    val category: Category,
    val durationMin: Int,
    val iconKey: String,
    val colorKey: String,
    val kind: HabitKind = HabitKind.BUILD,
) {
    ADHKAR(R.string.habit_suggest_adhkar, R.string.habit_suggest_adhkar_title, R.string.habit_suggest_adhkar_note, Prayer.FAJR, Category.SPIRITUAL, 10, "material:dhikr", "teal"),
    QURAN(R.string.habit_suggest_quran, R.string.habit_suggest_quran_title, R.string.habit_suggest_quran_note, Prayer.ISHA, Category.SPIRITUAL, 15, "material:quran", "green"),
    WALK(R.string.habit_suggest_walk, R.string.habit_suggest_walk_title, R.string.habit_suggest_walk_note, Prayer.ASR, Category.PHYSICAL, 20, "material:walk", "orange"),
    NO_PHONE(R.string.habit_suggest_no_phone, R.string.habit_suggest_no_phone_title, R.string.habit_suggest_no_phone_note, Prayer.ISHA, Category.SPIRITUAL, 1, "material:no-phone", "violet", HabitKind.QUIT),
}

/** The only card on an empty Habits tab: start a habit from scratch, or tap a suggestion to add it as is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyHabitsCard(onNewHabit: () -> Unit, onSuggest: (HabitSuggestion, title: String, description: String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val haptics = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape).padding(20.dp)) {
        Text(stringResource(R.string.habits_empty_title), style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold))
        Text(stringResource(R.string.habits_empty_body), style = Type.Secondary.copy(fontSize = 16.sp, lineHeight = 23.sp), modifier = Modifier.padding(top = 6.dp))
        Row(
            Modifier.padding(top = 20.dp).fillMaxWidth().heightIn(min = 54.dp).clip(CircleShape).background(Tokens.Selected)
                .clickable(role = Role.Button, onClick = onNewHabit),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Cupertino.Plus, null, tint = Tokens.OnSelected, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.habit_new_title),
                style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Tokens.OnSelected),
                modifier = Modifier.padding(start = 10.dp),
            )
        }
        Text(
            stringResource(R.string.habits_empty_try),
            style = Type.Secondary.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(top = 20.dp, bottom = 10.dp),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HabitSuggestion.entries.forEach { s ->
                val title = stringResource(s.title)
                val description = stringResource(s.description)
                SuggestionChip(stringResource(s.label)) {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSuggest(s, title, description)
                }
            }
        }
    }
}

/** A dashed pill: an offer, not a choice already made. */
@Composable
private fun SuggestionChip(text: String, onClick: () -> Unit) {
    val dash = Tokens.Label
    Row(
        Modifier.heightIn(min = 48.dp).clip(CircleShape)
            .drawBehind {
                val w = 1.5.dp.toPx()
                drawRoundRect(
                    dash,
                    topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                    cornerRadius = CornerRadius(size.height / 2),
                    style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Cupertino.Plus, null, tint = Tokens.Ink, modifier = Modifier.size(16.dp))
        Text(text, style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 8.dp))
    }
}
