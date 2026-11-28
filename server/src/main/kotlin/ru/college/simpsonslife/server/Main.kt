package ru.college.simpsonslife.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import org.slf4j.LoggerFactory

// Точка входа сервера. Локально: .\gradlew :server:run  (H2-база в server/data)
// На Render: запускается из Docker-образа, настройки — из переменных окружения (см. Config.kt)
fun main() {
    val log = LoggerFactory.getLogger("Main")
    val config = ServerConfig.fromEnv()
    log.info("Запуск сервера: порт {}, {}", config.port, config.db)

    val database = Database(config.db)
    val auth = AuthService(database)
    val game = GameService(database)
    auth.seedAdmin(config.adminEmail, config.adminPassword)

    Runtime.getRuntime().addShutdownHook(Thread { database.close() })

    embeddedServer(Netty, port = config.port, host = "0.0.0.0") {
        gameApi(auth, game, config.trustProxy)
    }.start(wait = true)
}
