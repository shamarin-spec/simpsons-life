package ru.college.simpsonslife.ui.components

import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import ru.college.simpsonslife.R
import ru.college.simpsonslife.SimpsonsApp
import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.audio.Music

@Composable
fun rememberAudio(): GameAudio = (LocalContext.current.applicationContext as SimpsonsApp).container.audio

// Музыка экрана: включается, когда экран открыт
@Composable
fun ScreenMusic(music: Music) {
    val audio = rememberAudio()
    LaunchedEffect(music) { audio.setMusic(music) }
}

// Кнопка 🔊/🔇 для верхней панели
@Composable
fun SoundToggle() {
    val audio = rememberAudio()
    val enabled by audio.enabled.collectAsState()
    val description = stringResource(if (enabled) R.string.cd_sound_off else R.string.cd_sound_on)
    IconButton(onClick = audio::toggle, modifier = Modifier.semantics { contentDescription = description }) {
        Text(if (enabled) "🔊" else "🔇", style = MaterialTheme.typography.titleLarge)
    }
}
