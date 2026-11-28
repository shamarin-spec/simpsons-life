package ru.college.simpsonslife.server

import java.net.URI
import java.net.URLDecoder

// Настройки сервера из переменных окружения (на Render задаются в Dashboard → Environment).
//   PORT            — порт (Render задаёт сам), по умолчанию 8080
//   DATABASE_URL    — строка подключения Neon: postgresql://user:pass@host/db?sslmode=require
//                     (если не задана — локальная H2-база в папке server/data)
//   ADMIN_EMAIL     — почта администратора (по умолчанию admin@springfield.ru)
//   ADMIN_PASSWORD  — стартовый пароль админа; если не задан, сервер сгенерирует случайный,
//                     один раз выведет в лог и потребует сменить при первом входе
//   TRUST_PROXY     — true, если сервер стоит за прокси (Render): IP клиента берётся из X-Forwarded-For
data class ServerConfig(
    val port: Int,
    val db: DbConfig,
    val adminEmail: String,
    val adminPassword: String?,
    val trustProxy: Boolean
) {
    companion object {
        fun fromEnv(env: Map<String, String> = System.getenv()): ServerConfig = ServerConfig(
            port = env["PORT"]?.toIntOrNull() ?: 8080,
            db = env["DATABASE_URL"]?.trim()?.takeIf { it.isNotBlank() }?.let(DbConfig::fromUrl)
                ?: run {
                    // В Docker-образе (Render) локальная H2 недопустима: данные пропали бы при перезапуске
                    check(!env["REQUIRE_DATABASE_URL"].toBoolean()) {
                        "Не задана переменная DATABASE_URL. В Render: сервис → Environment → " +
                            "DATABASE_URL = строка подключения из Neon (postgresql://...)."
                    }
                    DbConfig.localH2("./data/simpsons_life")
                },
            adminEmail = (env["ADMIN_EMAIL"]?.takeIf { it.isNotBlank() } ?: "admin@springfield.ru").trim().lowercase(),
            adminPassword = env["ADMIN_PASSWORD"]?.takeIf { it.isNotBlank() },
            trustProxy = env["TRUST_PROXY"].toBoolean()
        )
    }
}

data class DbConfig(val jdbcUrl: String, val user: String?, val password: String?) {
    // Пароль БД в логи не попадает
    override fun toString() = "DbConfig(url=${jdbcUrl.substringBefore('?')})"

    companion object {
        fun localH2(path: String) = DbConfig(
            "jdbc:h2:file:$path;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
            "sa", ""
        )

        fun inMemoryH2(name: String) = DbConfig(
            "jdbc:h2:mem:$name;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
            "sa", ""
        )

        // Принимает и JDBC-строку, и формат Neon/Render: postgresql://user:pass@host[:port]/db?sslmode=require
        // Значение может быть вставлено «как есть» из Neon: в кавычках, в виде psql '...'
        // или целиком «DATABASE_URL=...» — берём из него только сам адрес postgresql://...
        fun fromUrl(raw: String): DbConfig {
            val value = raw.trim()
            Regex("jdbc:postgresql://[^\\s'\"]+").find(value)?.let { return DbConfig(it.value, null, null) }
            val url = Regex("postgres(?:ql)?://[^\\s'\"]+").find(value)?.value
                ?: error("DATABASE_URL должен содержать строку вида postgresql://user:password@host/db?sslmode=require (Neon → Connect)")
            val uri = try {
                URI(url.replaceFirst(Regex("^postgres(ql)?://"), "http://"))
            } catch (e: java.net.URISyntaxException) {
                error("DATABASE_URL: не удалось разобрать адрес базы — скопируйте строку из Neon заново")
            }
            if (uri.host == null) error("DATABASE_URL: в строке нет адреса сервера базы (host) — скопируйте строку из Neon заново")
            val (user, password) = (uri.rawUserInfo ?: "").split(":", limit = 2)
                .map { URLDecoder.decode(it, Charsets.UTF_8) }
                .let { (it.getOrNull(0)?.ifBlank { null }) to it.getOrNull(1) }
            // Из параметров оставляем sslmode (остальные, вроде channel_binding, драйверу не нужны)
            val sslMode = uri.rawQuery?.split('&')?.firstOrNull { it.startsWith("sslmode=") } ?: "sslmode=require"
            val port = if (uri.port > 0) ":${uri.port}" else ""
            // Адрес Neon с «-pooler» идёт через PgBouncer: серверные prepared statements отключаем,
            // иначе возможна ошибка «prepared statement already exists»
            val pooler = if (uri.host.contains("-pooler")) "&prepareThreshold=0" else ""
            return DbConfig("jdbc:postgresql://${uri.host}$port${uri.path}?$sslMode$pooler", user, password)
        }
    }
}
