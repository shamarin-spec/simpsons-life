package ru.college.simpsonslife.data

import android.content.Context
import androidx.core.content.edit
import ru.college.simpsonslife.BuildConfig

// Адрес игрового сервера. По умолчанию — из сборки (local.properties → server.url),
// но его можно поменять на экране входа. В релизной сборке разрешён только https://,
// чтобы пароли и токены не уходили в сеть открытым текстом.
class ServerSettings(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val baseUrl: String
        get() = prefs.getString(KEY_URL, null) ?: BuildConfig.SERVER_URL.trimEnd('/')

    // false — адрес не подходит (не http(s) или http в релизной сборке)
    fun set(url: String): Boolean {
        val clean = url.trim().trimEnd('/')
        if (!isAllowed(clean)) return false
        prefs.edit { putString(KEY_URL, clean) }
        return true
    }

    fun reset() = prefs.edit { remove(KEY_URL) }

    companion object {
        private const val PREFS_NAME = "server"
        private const val KEY_URL = "url"

        fun isAllowed(url: String, debug: Boolean = BuildConfig.DEBUG): Boolean {
            val ok = Regex("^https?://[A-Za-z0-9.-]+(:\\d{1,5})?(/.*)?$").matches(url)
            return ok && (url.startsWith("https://") || debug)
        }
    }
}
