package ru.college.simpsonslife

import android.app.Application

// Класс приложения: создаётся раньше всех Activity и хранит контейнер зависимостей
class SimpsonsApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
