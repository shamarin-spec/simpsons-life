package ru.college.simpsonslife.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.college.simpsonslife.data.model.CRITICAL_NEED
import ru.college.simpsonslife.ui.theme.NeedBad
import ru.college.simpsonslife.ui.theme.NeedGood
import ru.college.simpsonslife.ui.theme.NeedMedium
import ru.college.simpsonslife.ui.theme.NeedTrack

// Иконки потребностей (одинаковые на всех экранах)
object NeedIcons {
    const val HUNGER = "🍔"
    const val ENERGY = "⚡"
    const val JOY = "🎈"
    const val HYGIENE = "🧼"
    const val SKILL = "🧠"
    const val MONEY = "💵"
}

fun needColor(value: Int): Color = when {
    value >= 60 -> NeedGood
    value >= CRITICAL_NEED -> NeedMedium
    else -> NeedBad
}

// Сплошная скруглённая полоса: серая дорожка и цветное заполнение на value процентов
@Composable
fun SolidBar(value: Int, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(NeedTrack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(value.coerceIn(0, 100) / 100f)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
    }
}

// Полная шкала: иконка, подпись, полоса и число
@Composable
fun NeedBar(icon: String, label: String, value: Int, modifier: Modifier = Modifier, color: Color = needColor(value)) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = icon, style = MaterialTheme.typography.titleMedium)
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(76.dp))
        SolidBar(value = value, color = color, modifier = Modifier.weight(1f).height(12.dp))
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.End,
            modifier = Modifier.width(32.dp)
        )
    }
}

// Компактная шкала для карточки в списке
@Composable
fun MiniNeedBar(icon: String, value: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text = icon, style = MaterialTheme.typography.labelMedium)
        SolidBar(
            value = value,
            color = needColor(value),
            modifier = Modifier
                .padding(start = 4.dp)
                .weight(1f)
                .height(6.dp)
        )
    }
}
