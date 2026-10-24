package uz.sakina.qazo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/** The Qazo screens' section: a bold sentence-case title over a bordered card. */
@Composable
fun QazoSection(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) Text(title, style = QazoTitle, modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
        val shape = RoundedCornerShape(16.dp)
        Column(Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape), content = content)
    }
}

/** Titles of Qazo sections and cards ("About you", "Prayers", "Last 7 days"). */
val QazoTitle @Composable get() = Type.Body.copy(fontWeight = FontWeight.SemiBold)

/** "+ Add a period you prayed" with its hint underneath. */
@Composable
fun QazoAddRow(label: String, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Cupertino.Plus, null, tint = Tokens.Ink, modifier = Modifier.size(18.dp))
        Column(Modifier.padding(start = 14.dp)) {
            Text(label, style = Type.Body.copy(fontWeight = FontWeight.Medium))
            Text(hint, style = Type.Secondary.copy(fontSize = 12.sp))
        }
    }
}

/** Two or more choices in a pill-shaped track; the chosen one is a raised card-coloured chip. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.clip(CircleShape).background(Tokens.Inset).padding(3.dp).selectableGroup()) {
        for ((value, label) in options) {
            val on = value == selected
            Box(
                Modifier
                    .then(if (on) Modifier.shadow(1.dp, CircleShape) else Modifier)
                    .clip(CircleShape)
                    .background(if (on) Tokens.Card else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = Type.Body.copy(
                        fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) Tokens.Ink else Tokens.TextSecondary,
                    ),
                )
            }
        }
    }
}
