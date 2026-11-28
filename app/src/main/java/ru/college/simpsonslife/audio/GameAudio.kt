package ru.college.simpsonslife.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

// Проигрыватель музыки и звуков. Всё генерируется при первом использовании в отдельном потоке,
// играет через AudioTrack (MODE_STATIC: звук целиком в памяти, музыка — по кругу).
// Звук можно выключить (кнопка 🔊 на экранах), настройка сохраняется. Свёрнутое приложение молчит.
class GameAudio(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "game-audio").apply { isDaemon = true } }

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    // Состояние ниже меняется только в потоке worker
    private val musicTracks = mutableMapOf<Music, AudioTrack>()
    private val sfxTracks = mutableMapOf<Sfx, AudioTrack>()
    private var wantedMusic: Music? = null
    private var playingMusic: Music? = null
    private var foreground = false

    fun toggle() {
        val value = !_enabled.value
        _enabled.value = value
        prefs.edit { putBoolean(KEY_ENABLED, value) }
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
            val track = sfxTracks.getOrPut(sfx) { createTrack(SoundBank.sfx(sfx), loop = false) }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    private fun updateMusic() {
        val target = wantedMusic.takeIf { _enabled.value && foreground }
        if (target == playingMusic) return
        playingMusic?.let { musicTracks[it]?.pause() }
        playingMusic = target
        if (target != null) {
            val track = musicTracks.getOrPut(target) { createTrack(SoundBank.music(target), loop = true) }
            track.play()
        }
    }

    private fun createTrack(pcm: ShortArray, loop: Boolean): AudioTrack {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(if (loop) AudioAttributes.CONTENT_TYPE_MUSIC else AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        track.write(pcm, 0, pcm.size)
        if (loop) {
            track.setLoopPoints(0, pcm.size, -1)
            track.setVolume(MUSIC_VOLUME)
        } else {
            track.setVolume(SFX_VOLUME)
        }
        return track
    }

    private fun post(block: () -> Unit) {
        worker.execute {
            // Ошибка звука не должна ронять игру
            try {
                block()
            } catch (e: Exception) {
                Log.w(TAG, "Ошибка звука", e)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "audio"
        private const val KEY_ENABLED = "enabled"
        private const val MUSIC_VOLUME = 0.35f
        private const val SFX_VOLUME = 0.9f
        private const val TAG = "APP_TEST_TAG"
    }
}
