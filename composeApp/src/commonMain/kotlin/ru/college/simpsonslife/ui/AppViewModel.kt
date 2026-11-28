package ru.college.simpsonslife.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.college.simpsonslife.AppContainer

// Контейнер зависимостей доступен любому экрану (задаётся в App)
val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer не задан") }

// Создаёт ViewModel с зависимостями из AppContainer.
// ViewModel привязывается к текущему экрану навигации и переживает поворот экрана.
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = LocalAppContainer.current
    return viewModel(factory = viewModelFactory { initializer { create(container) } })
}
