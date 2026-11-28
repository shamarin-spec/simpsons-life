package ru.college.simpsonslife.server

import io.ktor.http.HttpStatusCode
import org.slf4j.LoggerFactory
import ru.college.simpsonslife.api.AuthResponse
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.api.UserDto
import ru.college.simpsonslife.data.model.MAX_PASSWORD_LENGTH
import ru.college.simpsonslife.data.model.MIN_NEW_PASSWORD_LENGTH
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.START_HOUR
import ru.college.simpsonslife.data.model.START_MONEY
import ru.college.simpsonslife.data.model.validateCredentials
import java.sql.Connection
import java.sql.ResultSet
import java.sql.SQLException

// Ошибка API: превращается в ответ с HTTP-статусом и кодом (см. Api.kt)
class ApiException(val status: HttpStatusCode, val code: String, val retryAfterSeconds: Int? = null) : RuntimeException(code)

// Пользователь, прошедший проверку токена (principal в Ktor)
data class SessionUser(
    val id: Long,
    val email: String,
    val isAdmin: Boolean,
    val casinoAccess: Boolean,
    val mustChangePassword: Boolean,
    val tokenHash: String
) {
    fun toDto() = UserDto(id, email, isAdmin, casinoAccess, mustChangePassword)
}

// Регистрация, вход, сессии и смена пароля
class AuthService(
    private val db: Database,
    private val now: () -> Long = System::currentTimeMillis,
    private val limiter: LoginLimiter = LoginLimiter(now)
) {
    private val log = LoggerFactory.getLogger(AuthService::class.java)

    // Хэш-«пустышка»: для несуществующей почты тоже считаем PBKDF2,
    // чтобы по времени ответа нельзя было понять, зарегистрирована ли почта
    private val dummyHash by lazy { PasswordHasher.hash("dummy-password-for-timing") }

    suspend fun register(rawEmail: String, password: String): AuthResponse {
        val email = normalize(rawEmail)
        if (validateCredentials(email, password) != null) badRequest(ErrorCode.INVALID_CREDENTIALS_FORMAT)
        val hash = PasswordHasher.hash(password) // медленно — считаем до транзакции
        val token = PasswordHasher.newToken()
        return try {
            db.tx {
                if (queryOne("SELECT id FROM users WHERE email = ?", email) { it.getLong(1) } != null) {
                    throw ApiException(HttpStatusCode.Conflict, ErrorCode.EMAIL_TAKEN)
                }
                val userId = insert(
                    "INSERT INTO users (email, password_hash, created_at) VALUES (?, ?, ?)",
                    email, hash, now()
                )
                createFamily(userId)
                createSession(userId, token)
                log.info("Зарегистрирован пользователь id={}", userId)
                AuthResponse(token, userById(userId)!!.toDto())
            }
        } catch (e: SQLException) {
            // Две регистрации одной почты одновременно: вторую отклонит уникальный индекс
            if (e.isUniqueViolation()) throw ApiException(HttpStatusCode.Conflict, ErrorCode.EMAIL_TAKEN) else throw e
        }
    }

    suspend fun login(rawEmail: String, password: String): AuthResponse {
        val email = normalize(rawEmail)
        limiter.lockedSeconds(email)?.let { locked(it) }
        if (email.isBlank() || password.isEmpty() || password.length > MAX_PASSWORD_LENGTH) {
            throw ApiException(HttpStatusCode.Unauthorized, ErrorCode.WRONG_CREDENTIALS)
        }

        val row = db.tx {
            queryOne("SELECT id, password_hash FROM users WHERE email = ?", email) { it.getLong(1) to it.getString(2) }
        }
        val passwordOk = PasswordHasher.verify(password, row?.second ?: dummyHash)
        if (row == null || !passwordOk) {
            limiter.failure(email)
            log.info("Неудачный вход")
            limiter.lockedSeconds(email)?.let { locked(it) }
            throw ApiException(HttpStatusCode.Unauthorized, ErrorCode.WRONG_CREDENTIALS)
        }
        limiter.success(email)

        val (userId, storedHash) = row
        val newHash = if (PasswordHasher.needsRehash(storedHash)) PasswordHasher.hash(password) else null
        val token = PasswordHasher.newToken()
        return db.tx {
            newHash?.let { update("UPDATE users SET password_hash = ? WHERE id = ?", it, userId) }
            update("DELETE FROM sessions WHERE expires_at < ?", now()) // уборка просроченных
            createSession(userId, token)
            AuthResponse(token, userById(userId)!!.toDto())
        }
    }

    // Проверка токена из заголовка Authorization: Bearer <token>
    suspend fun authenticate(token: String): SessionUser? {
        if (token.length != 64) return null
        val tokenHash = PasswordHasher.hashToken(token)
        return db.tx {
            queryOne(
                "SELECT u.id, u.email, u.is_admin, u.casino_access, u.must_change_password FROM sessions s " +
                    "JOIN users u ON u.id = s.user_id WHERE s.token_hash = ? AND s.expires_at > ?",
                tokenHash, now()
            ) { SessionUser(it.getLong(1), it.getString(2), it.getBoolean(3), it.getBoolean(4), it.getBoolean(5), tokenHash) }
        }
    }

    suspend fun logout(user: SessionUser) {
        db.tx { update("DELETE FROM sessions WHERE token_hash = ?", user.tokenHash) }
    }

    // Смена пароля: нужен текущий. Все сессии аккаунта (на других устройствах) закрываются,
    // этому устройству выдаётся новый токен.
    suspend fun changePassword(user: SessionUser, current: String, new: String): String {
        if (current.length > MAX_PASSWORD_LENGTH || new.length > MAX_PASSWORD_LENGTH) badRequest(ErrorCode.BAD_REQUEST)
        val stored = db.tx { queryOne("SELECT password_hash FROM users WHERE id = ?", user.id) { it.getString(1) } }
            ?: throw ApiException(HttpStatusCode.Unauthorized, ErrorCode.UNAUTHORIZED)
        if (!PasswordHasher.verify(current, stored)) badRequest(ErrorCode.WRONG_CURRENT_PASSWORD)
        if (new.length < MIN_NEW_PASSWORD_LENGTH) badRequest(ErrorCode.PASSWORD_TOO_SHORT)
        if (new == current) badRequest(ErrorCode.PASSWORD_SAME)

        val hash = PasswordHasher.hash(new)
        val token = PasswordHasher.newToken()
        db.tx {
            update("UPDATE users SET password_hash = ?, must_change_password = FALSE WHERE id = ?", hash, user.id)
            update("DELETE FROM sessions WHERE user_id = ?", user.id)
            createSession(user.id, token)
        }
        log.info("Пароль id={} изменён", user.id)
        return token
    }

    // Создаёт администратора при первом запуске. Существующего админа не трогает:
    // пароль, сменённый в приложении, не перезаписывается при перезапуске сервера.
    // Возвращает сгенерированный временный пароль (если ADMIN_PASSWORD не задан и админ создан).
    fun seedAdmin(email: String, password: String?): String? {
        val exists = db.transaction { queryOne("SELECT id FROM users WHERE is_admin = TRUE", map = { it.getLong(1) }) }
        if (exists != null) return null
        val taken = db.transaction { queryOne("SELECT id FROM users WHERE email = ?", email) { it.getLong(1) } }
        if (taken != null) {
            log.error("Почта администратора {} уже занята игроком — админ не создан. Задайте другую ADMIN_EMAIL.", email)
            return null
        }
        val initial = password ?: PasswordHasher.randomPassword()
        db.transaction {
            update(
                "INSERT INTO users (email, password_hash, is_admin, casino_access, must_change_password, created_at) " +
                    "VALUES (?, ?, TRUE, TRUE, ?, ?)",
                email, PasswordHasher.hash(initial), password == null, now()
            )
        }
        if (password == null) {
            // Выводится один раз; при первом входе пароль обязательно нужно сменить
            log.warn("Создан администратор {}. Временный пароль: {} — смените его при первом входе!", email, initial)
            return initial
        }
        log.info("Создан администратор {} (пароль из ADMIN_PASSWORD)", email)
        return null
    }

    private fun Connection.createSession(userId: Long, token: String) {
        update(
            "INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)",
            PasswordHasher.hashToken(token), userId, now(), now() + SESSION_TTL_MS
        )
    }

    private fun Connection.createFamily(userId: Long) {
        update(
            "INSERT INTO families (user_id, family_name, money, game_day, game_hour, last_tick_at) VALUES (?, ?, ?, 1, ?, 0)",
            userId, "Семья Симпсонов", START_MONEY, START_HOUR
        )
        DEFAULT_FAMILY.forEach { c ->
            update(
                "INSERT INTO characters (user_id, name, role, age, hunger, energy, joy, hygiene, skill) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                userId, c.name, c.role.name, c.age, c.hunger, c.energy, c.joy, c.hygiene, c.skill
            )
        }
    }

    private fun Connection.userById(id: Long): SessionUser? =
        queryOne("SELECT id, email, is_admin, casino_access, must_change_password FROM users WHERE id = ?", id) { rs: ResultSet ->
            SessionUser(rs.getLong(1), rs.getString(2), rs.getBoolean(3), rs.getBoolean(4), rs.getBoolean(5), "")
        }

    private fun normalize(email: String) = email.trim().lowercase()

    private fun locked(seconds: Int): Nothing =
        throw ApiException(HttpStatusCode.TooManyRequests, ErrorCode.LOCKED, seconds)

    private class Starter(val name: String, val role: Role, val age: Int, val hunger: Int, val energy: Int, val joy: Int, val hygiene: Int, val skill: Int)

    companion object {
        const val SESSION_TTL_MS = 30L * 24 * 60 * 60 * 1000 // 30 дней

        // Основная семья — Симпсоны
        private val DEFAULT_FAMILY = listOf(
            Starter("Гомер", Role.FATHER, 39, 45, 60, 70, 50, 10),
            Starter("Мардж", Role.MOTHER, 36, 75, 65, 60, 90, 30),
            Starter("Барт", Role.SON, 10, 70, 90, 55, 40, 5),
            Starter("Лиза", Role.DAUGHTER, 8, 80, 75, 50, 85, 60),
            Starter("Мэгги", Role.BABY, 1, 60, 70, 80, 70, 0)
        )
    }
}

fun badRequest(code: String): Nothing = throw ApiException(HttpStatusCode.BadRequest, code)
