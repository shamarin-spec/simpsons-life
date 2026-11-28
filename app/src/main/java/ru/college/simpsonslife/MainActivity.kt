package ru.college.simpsonslife

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

// Единственная Activity: показывает общий интерфейс игры (модуль composeApp)
class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as SimpsonsApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Log.d(TAG, "onCreate, сервер: ${container.serverSettings.baseUrl}")
        setContent { App(container) }
    }

    // Пока приложение свёрнуто, игровое время не идёт и звук молчит
    override fun onStart() {
        super.onStart()
        container.setForeground(true)
    }

    override fun onStop() {
        super.onStop()
        container.setForeground(false)
    }

    companion object {
        private const val TAG = "APP_TEST_TAG"
    }
}
