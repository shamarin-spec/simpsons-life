package ru.college.simpsonslife.platform

// То, что у Android и iOS устроено по-разному. Общий код работает только через эти интерфейсы,
// а реализации лежат в androidMain и iosMain.

// Небольшое хранилище настроек: SharedPreferences на Android, NSUserDefaults на iOS
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun remove(key: String)
}

// Проигрыватель готового звука (16 бит, моно): AudioTrack на Android, AVAudioPlayer на iOS
interface PcmPlayer {
    fun load(pcm: ShortArray, sampleRate: Int, loop: Boolean, volume: Float): PcmSound
}

interface PcmSound {
    fun play()     // звук — с начала; музыка — продолжить
    fun pause()
}

// Всё платформенное, что нужно приложению при запуске
class Platform(
    val openStore: (name: String) -> KeyValueStore,
    val pcmPlayer: PcmPlayer,
    val defaultServerUrl: String,
    val isDebug: Boolean
)

// Лог для отладки (Logcat на Android, консоль Xcode на iOS). Пароли и токены сюда не пишем.
expect fun appLog(message: String, error: Throwable? = null)
