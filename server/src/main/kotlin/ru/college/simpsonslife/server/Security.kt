package ru.college.simpsonslife.server

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Хэширование паролей и секретов. В БД никогда не хранится пароль или токен в открытом виде.
//
// Пароли: PBKDF2-HMAC-SHA256, 120 000 итераций, своя случайная соль у каждого пользователя.
// Формат строки в БД: "pbkdf2:<итерации>:<соль hex>:<хэш hex>".
// Медленный хэш с солью защищает от подбора и радужных таблиц, даже если базу украдут.
object PasswordHasher {

    private const val PREFIX = "pbkdf2"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val TOKEN_BYTES = 32

    private val random = SecureRandom()

    fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        return "$PREFIX:$ITERATIONS:${salt.toHex()}:${pbkdf2(password, salt, ITERATIONS).toHex()}"
    }

    // Сравнение за постоянное время — по времени ответа нельзя угадать хэш
    fun verify(password: String, stored: String): Boolean {
        val parts = stored.split(':')
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 1..10_000_000 } ?: return false
        val salt = parts[2].hexToBytesOrNull() ?: return false
        val expected = parts[3].hexToBytesOrNull() ?: return false
        return MessageDigest.isEqual(expected, pbkdf2(password, salt, iterations))
    }

    // true — хэш посчитан с меньшим числом итераций, чем сейчас: пересчитать при входе
    fun needsRehash(stored: String): Boolean {
        val parts = stored.split(':')
        return parts.size != 4 || parts[0] != PREFIX || (parts[1].toIntOrNull() ?: 0) < ITERATIONS
    }

    // Случайный токен сессии (256 бит). В БД хранится только его SHA-256.
    fun newToken(): String = ByteArray(TOKEN_BYTES).also(random::nextBytes).toHex()

    // Токен уже случайный и длинный, поэтому для него достаточно быстрого SHA-256
    fun hashToken(token: String): String = sha256Hex(token)

    // Случайный пароль (для админа, если стартовый не задан в окружении)
    fun randomPassword(length: Int = 20): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        return (1..length).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }

    private fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return ByteArray(length / 2) { i ->
            substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: return null
        }
    }
}

// Защита от подбора пароля: после MAX_FAILURES неверных попыток для почты вход блокируется на LOCK_MS.
// Каждая следующая блокировка подряд в 2 раза длиннее (до 15 минут).
class LoginLimiter(private val now: () -> Long = System::currentTimeMillis) {

    private class State(var failures: Int = 0, var lockedUntil: Long = 0, var locks: Int = 0, var touched: Long = 0)

    private val states = ConcurrentHashMap<String, State>()

    // Сколько секунд ещё заблокирован вход, или null
    fun lockedSeconds(email: String): Int? {
        val left = (states[email]?.lockedUntil ?: 0) - now()
        return if (left > 0) ((left + 999) / 1000).toInt() else null
    }

    fun failure(email: String) {
        if (states.size > MAX_TRACKED) prune()
        val s = states.computeIfAbsent(email) { State() }
        synchronized(s) {
            s.touched = now()
            s.failures++
            if (s.failures >= MAX_FAILURES) {
                s.lockedUntil = now() + (LOCK_MS shl s.locks.coerceAtMost(5)).coerceAtMost(MAX_LOCK_MS)
                s.locks++
                s.failures = 0
            }
        }
    }

    fun success(email: String) {
        states.remove(email)
    }

    private fun prune() {
        val border = now() - MAX_LOCK_MS
        states.entries.removeIf { it.value.touched < border && it.value.lockedUntil < now() }
    }

    companion object {
        const val MAX_FAILURES = 5
        const val LOCK_MS = 30_000L
        const val MAX_LOCK_MS = 15 * 60_000L
        private const val MAX_TRACKED = 50_000
    }
}
