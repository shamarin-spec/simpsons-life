package ru.college.simpsonslife.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.SimpsonsYellow

// Круглый «жёлтый» аватар жителя с эмодзи его роли
@Composable
fun CharacterAvatar(role: Role, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .background(SimpsonsYellow, CircleShape)
            .border(3.dp, DeepBlue, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(text = role.emoji, fontSize = (size.value * 0.5f).sp)
    }
}
