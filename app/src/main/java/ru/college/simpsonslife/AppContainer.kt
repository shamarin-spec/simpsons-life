package ru.college.simpsonslife

import android.content.Context
import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.data.GameClock
import ru.college.simpsonslife.data.GameStore
import ru.college.simpsonslife.data.ServerSettings
import ru.college.simpsonslife.data.SessionManager
import ru.college.simpsonslife.data.remote.ApiClient
import ru.college.simpsonslife.data.repository.AuthRepository
import ru.college.simpsonslife.data.repository.GameRepository

// Ручное внедрение зависимостей: все общие объекты создаются один раз здесь.
// Данные игры хранятся на сервере; в приложении — только токен сессии и адрес сервера.
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val serverSettings = ServerSettings(appContext)
    val sessionManager = SessionManager(appContext)
    val gameStore = GameStore()
    val api = ApiClient(serverSettings, sessionManager)

    val authRepository = AuthRepository(api, sessionManager, gameStore)
    val gameRepository = GameRepository(api, gameStore)
    val gameClock = GameClock(gameRepository)
    val audio = GameAudio(appContext)
}
