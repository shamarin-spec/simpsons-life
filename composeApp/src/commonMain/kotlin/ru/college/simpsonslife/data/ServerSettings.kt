package ru.college.simpsonslife.data

import ru.college.simpsonslife.platform.KeyValueStore

// Адрес игрового сервера. По умолчанию — из сборки (Android: local.properties → server.url),
// но его можно поменять на экране входа. В релизной сборке разрешён только https://,
// чтобы пароли и токены не уходили в сеть открытым текстом.
class ServerSettings(
    private val prefs: KeyValueStore,
    private val defaultUrl: String,
    private val debug: Boolean
) {

    val baseUrl: String
        get() = prefs.getString(KEY_URL) ?: defaultUrl.trimEnd('/')

    // false — адрес не подходит (не http(s) или http в релизной сборке)
    fun set(url: String): Boolean {
        val clean = url.trim().trimEnd('/')
        if (!isAllowed(clean, debug)) return false
        prefs.putString(KEY_URL, clean)
        return true
    }

    fun reset() = prefs.remove(KEY_URL)

    companion object {
        const val PREFS_NAME = "server"
        private const val KEY_URL = "url"

        fun isAllowed(url: String, debug: Boolean): Boolean {
            val ok = Regex("^https?://[A-Za-z0-9.-]+(:\\d{1,5})?(/.*)?$").matches(url)
            return ok && (url.startsWith("https://") || debug)
        }
    }
}
