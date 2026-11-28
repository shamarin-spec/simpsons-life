package ru.college.simpsonslife

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.college.simpsonslife.ui.navigation.AppNavigation
import ru.college.simpsonslife.ui.navigation.startRoute
import ru.college.simpsonslife.ui.theme.SimpsonsTheme

// Единственная Activity: запускает Compose-интерфейс и навигацию
class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as SimpsonsApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val session = container.sessionManager
        // Если токен есть — экран Start проверит его на сервере (сеть не блокирует главный поток)
        val start = startRoute(session.hasToken)
        Log.d(TAG, "onCreate, стартовый экран: $start, сервер: ${container.serverSettings.baseUrl}")

        setContent {
            SimpsonsTheme {
                AppNavigation(startDestination = start, sessionExpired = session.expired)
            }
        }
    }

    // Пока приложение свёрнуто, игровое время не идёт
    override fun onStart() {
        super.onStart()
        container.gameClock.isForeground = true
        container.audio.setForeground(true)
    }

    override fun onStop() {
        super.onStop()
        container.gameClock.isForeground = false
        container.audio.setForeground(false)
    }

    companion object {
        private const val TAG = "APP_TEST_TAG"
    }
}
