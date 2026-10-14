package so.mindful.ui.stats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.cos
import kotlin.math.sin
import so.mindful.R
import so.mindful.planner.Category
import so.mindful.planner.CategoryStats
import so.mindful.planner.StatsWindow
import so.mindful.ui.categoryName
import so.mindful.ui.components.Badge
import so.mindful.ui.components.CategoryDot
import so.mindful.ui.components.MCard
import so.mindful.ui.components.Pill
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.durationText
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.readable
import so.mindful.ui.theme.Type
import so.mindful.ui.theme.color

@Composable
fun StatsScreen(vm: StatsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    StatsContent(ui ?: return, vm::setWindow, vm::selectCategory)
}

@Composable
private fun axisName(c: Category): String = stringResource(
    when (c) {
        Category.PHYSICAL -> R.string.stats_axis_physical
        Category.SOCIAL -> R.string.stats_axis_social
        Category.FINANCIAL -> R.string.stats_axis_financial
        Category.EDUCATIONAL -> R.string.stats_axis_educational
        Category.SPIRITUAL -> R.string.stats_axis_spiritual
    },
)

@Composable
fun StatsContent(ui: StatsUi, onWindow: (StatsWindow) -> Unit, onSelect: (Category) -> Unit) {
    val s = ui.summary
    val days = s.window.days
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.stats_title), stringResource(R.string.stats_subtitle)) {
            Pill(stringResource(R.string.stats_7d), s.window == StatsWindow.WEEK, { onWindow(StatsWindow.WEEK) })
            Pill(stringResource(R.string.stats_30d), s.window == StatsWindow.MONTH, { onWindow(StatsWindow.MONTH) })
            Pill(stringResource(R.string.stats_90d), s.window == StatsWindow.QUARTER, { onWindow(StatsWindow.QUARTER) })
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile(stringResource(R.string.stats_sessions), "${s.sessions}", stringResource(R.string.stats_sessions_sub, days), Modifier.weight(1f))
                    Tile(stringResource(R.string.stats_minutes), compactMinutes(s.minutes), stringResource(R.string.stats_minutes_sub, days), Modifier.weight(1f))
                    Tile(stringResource(R.string.stats_daily_avg), compactMinutes(s.dailyAverage), stringResource(R.string.stats_daily_avg_sub), Modifier.weight(1f))
                }
            }
            item {
                MCard {
                    Text(stringResource(R.string.stats_radar_title, days), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                    Text(stringResource(R.string.stats_radar_sub), style = Type.Secondary)
                    Radar(s.categories, Modifier.fillMaxWidth().aspectRatio(1.15f).padding(vertical = 8.dp))
                    SectionLabel(stringResource(R.string.stats_shifts), Modifier.padding(top = 6.dp, bottom = 8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.shifts.take(4).forEach { c -> ShiftRow(c, days) }
                    }
                }
            }
            for (c in s.categories) {
                item(key = c.category) { CategoryCard(c, selected = ui.selected == c.category, top = if (ui.selected == c.category) ui.top else emptyList(), onClick = { onSelect(c.category) }) }
            }
        }
    }
}

/** Fits a tile: 45m, 2h5m, 25h. */
private fun compactMinutes(m: Int): String = when {
    m < 60 -> "${m}m"
    m < 600 -> if (m % 60 == 0) "${m / 60}h" else "${m / 60}h${m % 60}m"
    else -> "${(m + 30) / 60}h" // rounded to the nearest hour
}

@Composable
private fun Tile(label: String, value: String, sub: String, modifier: Modifier) {
    MCard(modifier, padding = 14.dp) {
        SectionLabel(label)
        Text(value, style = Type.Number, maxLines = 1, modifier = Modifier.padding(vertical = 4.dp))
        Text(sub, style = Type.Secondary.copy(fontSize = 13.sp))
    }
}

@Composable
private fun deltaText(c: CategoryStats): String? = c.changePercent?.let { (if (it >= 0) "+" else "") + "$it%" }

@Composable
private fun ShiftRow(c: CategoryStats, days: Int) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Tokens.Inset).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryDot(c.category, size = 7.dp)
        Text(categoryName(c.category), style = Type.Body, modifier = Modifier.padding(start = 8.dp))
        Text(stringResource(R.string.stats_vs_prior, days), style = Type.Secondary, modifier = Modifier.weight(1f))
        val d = deltaText(c)
        if (d == null) Badge(stringResource(R.string.stats_new), Tokens.NewBadgeBg, Tokens.Positive)
        else Text(d, style = Type.Body.copy(color = if ((c.changePercent ?: 0) < 0) Tokens.Now else Tokens.Positive, fontSize = 15.sp))
    }
}

@Composable
private fun Radar(categories: List<CategoryStats>, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val names = Category.entries.associateWith { axisName(it) }
    val current = categories.map { c -> animateFloatAsState(c.score.toFloat(), tween(450), label = "r${c.category}").value }
    val previous = categories.map { c -> animateFloatAsState(c.previousScore.toFloat(), tween(450), label = "p${c.category}").value }
    val grid = Tokens.Hairline
    val ink = Tokens.Ink
    val faded = Tokens.TextSecondary
    val labelColors = Category.entries.associateWith { it.color.readable }
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height / 2 + 6.dp.toPx())
        val r = size.minDimension * 0.36f
        fun at(i: Int, frac: Float): Offset {
            val a = Math.toRadians(-90.0 + i * 72.0)
            return Offset(center.x + (r * frac * cos(a)).toFloat(), center.y + (r * frac * sin(a)).toFloat())
        }
        fun polygon(values: List<Float>) = Path().apply {
            values.forEachIndexed { i, v -> val p = at(i, (v / 10f).coerceIn(0f, 1f)); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        for (level in 1..4) {
            val path = Path().apply { for (i in 0 until 5) { val p = at(i, level / 4f); if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }
            drawPath(path, grid, style = Stroke(1.dp.toPx()))
        }
        for (i in 0 until 5) drawLine(grid, center, at(i, 1f), 1.dp.toPx())
        drawPath(polygon(previous), faded, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)), join = StrokeJoin.Round))
        drawPath(polygon(current), ink.copy(alpha = 0.06f))
        drawPath(polygon(current), ink, style = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round))
        Category.entries.forEachIndexed { i, c ->
            val tip = at(i, 1f)
            drawCircle(c.color, 3.5.dp.toPx(), tip)
            val label = measurer.measure(names.getValue(c), TextStyle(fontSize = 12.sp, color = if (c == Category.SPIRITUAL) ink else labelColors.getValue(c)))
            val out = at(i, 1.16f)
            val dx = when {
                out.x < center.x - 4 -> -label.size.width.toFloat()
                out.x > center.x + 4 -> 0f
                else -> -label.size.width / 2f
            }
            val dy = if (i == 0) -label.size.height.toFloat() else -label.size.height / 2f
            drawText(label, topLeft = Offset(out.x + dx, out.y + dy))
        }
    }
}

@Composable
private fun CategoryCard(c: CategoryStats, selected: Boolean, top: List<Pair<so.mindful.planner.Activity, Int>>, onClick: () -> Unit) {
    MCard(Modifier.clickable(onClick = onClick)) {
        Text(categoryName(c.category), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
        Text(durationText(c.minutes), style = Type.Secondary)
        Sparkline(c.daily, c.category.color, Modifier.fillMaxWidth().height(90.dp).padding(vertical = 10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.stats_score, "%.1f".format(c.score)), style = Type.Secondary, modifier = Modifier.weight(1f))
            val d = deltaText(c)
            if (d == null) Badge(stringResource(R.string.stats_new), Tokens.NewBadgeBg, Tokens.Positive)
            else Text(d, style = Type.Secondary.copy(color = if ((c.changePercent ?: 0) < 0) Tokens.Now else Tokens.Positive))
        }
        if (selected && top.isNotEmpty()) {
            SectionLabel(stringResource(R.string.stats_top_activities), Modifier.padding(top = 14.dp, bottom = 6.dp))
            top.forEach { (a, minutes) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(a.title, style = Type.Body, modifier = Modifier.weight(1f))
                    Text(durationText(minutes), style = Type.Mono)
                }
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Int>, color: Color, modifier: Modifier) {
    val ink = Tokens.Ink
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            if (values.isEmpty()) return@Canvas
            val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
            val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width
            val path = Path()
            values.forEachIndexed { i, v ->
                val x = i * stepX
                val y = size.height - (v.toFloat() / max) * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, if (values.all { it == 0 }) color else ink, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}
