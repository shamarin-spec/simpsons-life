package ru.college.simpsonslife

import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.data.GameClock
import ru.college.simpsonslife.data.GameStore
import ru.college.simpsonslife.data.ServerSettings
import ru.college.simpsonslife.data.SessionManager
import ru.college.simpsonslife.data.remote.ApiClient
import ru.college.simpsonslife.data.repository.AuthRepository
import ru.college.simpsonslife.data.repository.GameRepository
import ru.college.simpsonslife.platform.Platform

// Ручное внедрение зависимостей: все общие объекты создаются один раз здесь.
// Данные игры хранятся на сервере; в приложении — только токен сессии и адрес сервера.
// Platform даёт то, что на Android и iOS устроено по-разному (хранилище, звук, адрес сервера).
class AppContainer(platform: Platform) {
    val serverSettings = ServerSettings(
        platform.openStore(ServerSettings.PREFS_NAME), platform.defaultServerUrl, platform.isDebug
    )
    val sessionManager = SessionManager(platform.openStore(SessionManager.PREFS_NAME))
    val gameStore = GameStore()
    val api = ApiClient(serverSettings, sessionManager)

    val authRepository = AuthRepository(api, sessionManager, gameStore)
    val gameRepository = GameRepository(api, gameStore)
    val gameClock = GameClock(gameRepository)
    val audio = GameAudio(platform.openStore(GameAudio.PREFS_NAME), platform.pcmPlayer)

    // Приложение ушло в фон / вернулось: время игры и звук останавливаются
    fun setForeground(value: Boolean) {
        gameClock.isForeground = value
        audio.setForeground(value)
    }
}
