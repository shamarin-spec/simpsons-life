package ru.college.simpsonslife.data

import kotlin.concurrent.Volatile
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import ru.college.simpsonslife.api.UserDto
import ru.college.simpsonslife.platform.KeyValueStore

// Сессия на устройстве: только токен, который выдал сервер.
// Роль (админ/игрок) здесь не хранится — её каждый раз сообщает сервер (/api/me),
// поэтому правка файла настроек ничего не даёт. Сервер хранит лишь SHA-256 токена.
class SessionManager(private val prefs: KeyValueStore) {

    // Пользователь, подтверждённый сервером в этом запуске
    @Volatile
    var user: UserDto? = null
        private set

    val token: String?
        get() = prefs.getString(KEY_TOKEN)

    val hasToken: Boolean
        get() = token != null

    val isAdmin: Boolean
        get() = user?.isAdmin == true

    // Сервер ответил 401: токен недействителен (выход на другом устройстве, смена пароля, истёк срок)
    private val _expired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val expired: SharedFlow<Unit> = _expired.asSharedFlow()

    fun save(token: String, user: UserDto) {
        prefs.putString(KEY_TOKEN, token)
        OLD_KEYS.forEach(prefs::remove)
        this.user = user
    }

    fun updateToken(token: String) = prefs.putString(KEY_TOKEN, token)

    fun activate(user: UserDto) {
        this.user = user
    }

    fun clear() {
        prefs.remove(KEY_TOKEN)
        OLD_KEYS.forEach(prefs::remove)
        user = null
    }

    fun expire() {
        if (!hasToken) return
        clear()
        _expired.tryEmit(Unit)
    }

    companion object {
        const val PREFS_NAME = "session"
        private const val KEY_TOKEN = "server_token"
        private val OLD_KEYS = listOf("user_id", "token", "is_admin") // от версий с локальной БД
    }
}
