pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "SimpsonsLife"

// shared — правила игры и формат обмена данными (общие для сервера и приложения)
// server — игровой сервер (Ktor + PostgreSQL), выкладывается на Render
// app    — Android-клиент
include(":shared", ":server")

// composeApp — общий интерфейс игры для Android и iOS (Compose Multiplatform)
// При сборке сервера в Docker (Render) Android SDK нет — модули приложения не подключаем
if (System.getenv("SERVER_ONLY") == null) {
    include(":composeApp", ":app")
}
