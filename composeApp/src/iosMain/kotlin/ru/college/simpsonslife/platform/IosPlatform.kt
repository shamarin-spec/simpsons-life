package ru.college.simpsonslife.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.Foundation.NSData
import platform.Foundation.NSLog
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import ru.college.simpsonslife.audio.wavBytes

actual fun appLog(message: String, error: Throwable?) {
    NSLog("APP_TEST_TAG: %@", if (error != null) "$message: ${error.message}" else message)
}

// Платформа iOS: NSUserDefaults (в «песочнице» приложения) и AVAudioPlayer
fun iosPlatform(serverUrl: String): Platform = Platform(
    openStore = { name -> DefaultsStore(name) },
    pcmPlayer = AvPlayer,
    defaultServerUrl = serverUrl,
    isDebug = false // на iOS — только https
)

private class DefaultsStore(private val prefix: String) : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private fun k(key: String) = "$prefix.$key"

    override fun getString(key: String): String? = defaults.stringForKey(k(key))
    override fun putString(key: String, value: String) = defaults.setObject(value, forKey = k(key))
    override fun getBoolean(key: String, default: Boolean): Boolean =
        if (defaults.objectForKey(k(key)) == null) default else defaults.boolForKey(k(key))
    override fun putBoolean(key: String, value: Boolean) = defaults.setBool(value, forKey = k(key))
    override fun remove(key: String) = defaults.removeObjectForKey(k(key))
}

@OptIn(ExperimentalForeignApi::class)
private object AvPlayer : PcmPlayer {
    init {
        // «Фоновый» звук игры: не глушит музыку других приложений и молчит при беззвучном режиме
        runCatching { AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, error = null) }
    }

    override fun load(pcm: ShortArray, sampleRate: Int, loop: Boolean, volume: Float): PcmSound {
        val bytes = wavBytes(pcm, sampleRate)
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        val player = AVAudioPlayer(data = data, error = null)
        player.numberOfLoops = if (loop) -1 else 0
        player.volume = volume
        player.prepareToPlay()
        return object : PcmSound {
            override fun play() {
                if (!loop) player.currentTime = 0.0
                player.play()
            }

            override fun pause() = player.pause()
        }
    }
}
