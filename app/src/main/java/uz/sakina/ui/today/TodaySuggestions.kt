package uz.sakina.ui.today

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.prayer.Prayer
import uz.sakina.ui.categoryName
import uz.sakina.ui.components.CategoryDot
import uz.sakina.ui.durationText
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.prayerName
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/** A one-time task offered on an empty day; a tap adds it to that day after its prayer. */
enum class TodaySuggestion(@StringRes val title: Int, val prayer: Prayer, val durationMin: Int, val category: Category) {
    ADHKAR(R.string.habit_suggest_adhkar_title, Prayer.FAJR, 10, Category.SPIRITUAL),
    QURAN(R.string.habit_suggest_quran_title, Prayer.MAGHRIB, 15, Category.SPIRITUAL),
    PLAN_TOMORROW(R.string.today_suggest_plan, Prayer.ISHA, 5, Category.FINANCIAL),
}

/** Shown instead of an empty list on a day with nothing planned: how to plan, and three tasks to start with. */
@Composable
fun PlanDayCard(onPick: (TodaySuggestion, String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)) {
            Text(stringResource(R.string.today_plan_title), style = Type.BodyStrong.copy(fontWeight = FontWeight.SemiBold))
            Text(stringResource(R.string.today_plan_body), style = Type.Secondary, modifier = Modifier.padding(top = 4.dp))
        }
        TodaySuggestion.entries.forEach { s ->
            val title = stringResource(s.title)
            val addLabel = stringResource(R.string.today_suggest_add, title)
            HorizontalDivider(color = Tokens.Hairline)
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(s, title) }
                    .semantics { contentDescription = addLabel }
                    .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = Type.TaskTitle.copy(fontSize = 16.sp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        val meta = Type.Secondary.copy(fontSize = 13.5.sp)
                        Text("${stringResource(R.string.habit_after_prayer, prayerName(s.prayer))} · ${durationText(s.durationMin)} · ", style = meta)
                        CategoryDot(s.category, size = 7.dp)
                        Text(categoryName(s.category), style = meta, modifier = Modifier.padding(start = 5.dp))
                    }
                }
                Box(Modifier.size(44.dp).clip(CircleShape).background(Tokens.Inset), contentAlignment = Alignment.Center) {
                    Icon(Cupertino.Plus, null, tint = Tokens.Ink, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
