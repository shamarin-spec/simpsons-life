package ru.college.simpsonslife

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import ru.college.simpsonslife.ui.LocalAppContainer
import ru.college.simpsonslife.ui.navigation.AppNavigation
import ru.college.simpsonslife.ui.navigation.startRoute
import ru.college.simpsonslife.ui.theme.SimpsonsTheme

// Корень интерфейса — одинаковый для Android (MainActivity) и iOS (MainViewController)
@Composable
fun App(container: AppContainer) {
    // Если токен есть — экран Start проверит его на сервере
    val start = remember { startRoute(container.sessionManager.hasToken) }
    CompositionLocalProvider(LocalAppContainer provides container) {
        SimpsonsTheme {
            AppNavigation(startDestination = start, sessionExpired = container.sessionManager.expired)
        }
    }
}
