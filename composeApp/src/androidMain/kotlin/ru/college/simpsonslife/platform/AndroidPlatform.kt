package ru.college.simpsonslife.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import androidx.core.content.edit

private const val TAG = "APP_TEST_TAG"

actual fun appLog(message: String, error: Throwable?) {
    if (error != null) Log.w(TAG, message, error) else Log.w(TAG, message)
}

// Платформа Android: SharedPreferences (только для этого приложения) и AudioTrack
fun androidPlatform(context: Context, serverUrl: String, debug: Boolean): Platform {
    val app = context.applicationContext
    return Platform(
        openStore = { name -> PrefsStore(app.getSharedPreferences(name, Context.MODE_PRIVATE)) },
        pcmPlayer = AudioTrackPlayer,
        defaultServerUrl = serverUrl,
        isDebug = debug
    )
}

private class PrefsStore(private val prefs: android.content.SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) = prefs.edit { putString(key, value) }
    override fun getBoolean(key: String, default: Boolean) = prefs.getBoolean(key, default)
    override fun putBoolean(key: String, value: Boolean) = prefs.edit { putBoolean(key, value) }
    override fun remove(key: String) = prefs.edit { remove(key) }
}

// AudioTrack в режиме MODE_STATIC: звук целиком в памяти, музыка — по кругу
private object AudioTrackPlayer : PcmPlayer {
    override fun load(pcm: ShortArray, sampleRate: Int, loop: Boolean, volume: Float): PcmSound {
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
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        track.write(pcm, 0, pcm.size)
        if (loop) track.setLoopPoints(0, pcm.size, -1)
        track.setVolume(volume)
        return object : PcmSound {
            override fun play() {
                if (!loop) {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                    track.reloadStaticData()
                }
                track.play()
            }

            override fun pause() = track.pause()
        }
    }
}
