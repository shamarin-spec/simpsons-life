package ru.college.simpsonslife

import android.app.Application
import ru.college.simpsonslife.platform.androidPlatform

// Класс приложения: создаётся раньше всех Activity и хранит контейнер зависимостей
class SimpsonsApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(androidPlatform(this, BuildConfig.SERVER_URL, BuildConfig.DEBUG))
    }
}
