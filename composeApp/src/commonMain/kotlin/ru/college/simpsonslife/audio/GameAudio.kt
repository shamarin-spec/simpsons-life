package ru.college.simpsonslife.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.college.simpsonslife.platform.KeyValueStore
import ru.college.simpsonslife.platform.PcmPlayer
import ru.college.simpsonslife.platform.PcmSound
import ru.college.simpsonslife.platform.appLog

// Проигрыватель музыки и звуков. Всё генерируется при первом использовании в фоновом потоке,
// играет через платформенный PcmPlayer (Android — AudioTrack, iOS — AVAudioPlayer).
// Звук можно выключить (кнопка 🔊 на экранах), настройка сохраняется. Свёрнутое приложение молчит.
@OptIn(ExperimentalCoroutinesApi::class)
class GameAudio(private val prefs: KeyValueStore, private val player: PcmPlayer) {

    // Один поток: состояние ниже меняется только в нём
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val musicTracks = mutableMapOf<Music, PcmSound>()
    private val sfxTracks = mutableMapOf<Sfx, PcmSound>()
    private var wantedMusic: Music? = null
    private var playingMusic: Music? = null
    private var foreground = false

    fun toggle() {
        val value = !_enabled.value
        _enabled.value = value
        prefs.putBoolean(KEY_ENABLED, value)
        post { updateMusic() }
    }

    // Какая музыка должна играть на текущем экране
    fun setMusic(music: Music) = post {
        wantedMusic = music
        updateMusic()
    }

    fun setForeground(value: Boolean) = post {
        foreground = value
        updateMusic()
    }

    fun play(sfx: Sfx) {
        if (!_enabled.value) return
        post {
            if (!foreground) return@post
            sfxTracks.getOrPut(sfx) { player.load(SoundBank.sfx(sfx), SAMPLE_RATE, loop = false, volume = SFX_VOLUME) }.play()
        }
    }

    private fun updateMusic() {
        val target = wantedMusic.takeIf { _enabled.value && foreground }
        if (target == playingMusic) return
        playingMusic?.let { musicTracks[it]?.pause() }
        playingMusic = target
        if (target != null) {
            musicTracks.getOrPut(target) { player.load(SoundBank.music(target), SAMPLE_RATE, loop = true, volume = MUSIC_VOLUME) }.play()
        }
    }

    private fun post(block: () -> Unit) {
        scope.launch {
            // Ошибка звука не должна ронять игру
            try {
                block()
            } catch (e: Exception) {
                appLog("Ошибка звука", e)
            }
        }
    }

    companion object {
        const val PREFS_NAME = "audio"
        private const val KEY_ENABLED = "enabled"
        private const val MUSIC_VOLUME = 0.35f
        private const val SFX_VOLUME = 0.9f
    }
}

// WAV-файл из отсчётов (для платформ, которые играют звук из файла/данных, — iOS)
fun wavBytes(pcm: ShortArray, sampleRate: Int): ByteArray {
    val dataSize = pcm.size * 2
    val out = ByteArray(44 + dataSize)
    fun int(at: Int, v: Int) { for (i in 0..3) out[at + i] = (v shr (8 * i)).toByte() }
    fun short(at: Int, v: Int) { for (i in 0..1) out[at + i] = (v shr (8 * i)).toByte() }
    "RIFF".encodeToByteArray().copyInto(out, 0)
    int(4, 36 + dataSize)
    "WAVEfmt ".encodeToByteArray().copyInto(out, 8)
    int(16, 16); short(20, 1); short(22, 1)
    int(24, sampleRate); int(28, sampleRate * 2)
    short(32, 2); short(34, 16)
    "data".encodeToByteArray().copyInto(out, 36)
    int(40, dataSize)
    pcm.forEachIndexed { i, s -> short(44 + i * 2, s.toInt()) }
    return out
}
