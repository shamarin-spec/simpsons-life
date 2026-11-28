package ru.college.simpsonslife.server

import io.ktor.client.call.body
import org.junit.Test
import ru.college.simpsonslife.api.AuthResponse
import ru.college.simpsonslife.api.ChangePasswordRequest
import ru.college.simpsonslife.api.ChangePasswordResponse
import ru.college.simpsonslife.api.CredentialsRequest
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.api.UserDto
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

// Регистрация, вход, сессии, смена пароля, защита от подбора
class AuthApiTest : ServerTestBase() {

    @Test
    fun register_createsSimpsonsFamily() = serverTest { client ->
        val reg = client.register("Homer@Mail.ru ")
        assertEquals("homer@mail.ru", reg.user.email) // почта приводится к нижнему регистру
        assertFalse(reg.user.isAdmin)
        val state = client.state(reg.token)
        assertEquals(300, state.family!!.money)
        assertEquals(listOf("Гомер", "Мардж", "Барт", "Лиза", "Мэгги"), state.characters.map { it.name })
    }

    @Test
    fun register_rejectsDuplicateAndBadFormat() = serverTest { client ->
        client.register("homer@mail.ru")
        val dup = client.postJson("/api/auth/register", CredentialsRequest("homer@mail.ru", "another1"))
        assertEquals(409, dup.status.value)
        assertEquals(ErrorCode.EMAIL_TAKEN, dup.error().code)

        listOf(
            CredentialsRequest("homer@mail", "password1"),
            CredentialsRequest("bart@mail.ru", "123"),
            CredentialsRequest("bart@mail.ru", "x".repeat(500))
        ).forEach {
            val r = client.postJson("/api/auth/register", it)
            assertEquals(400, r.status.value, it.email)
            assertEquals(ErrorCode.INVALID_CREDENTIALS_FORMAT, r.error().code)
        }
    }

    @Test
    fun passwords_storedOnlyAsSaltedHash() = serverTest { client ->
        client.register("homer@mail.ru", "donuts-forever")
        client.register("bart@mail.ru", "donuts-forever")
        val hashes = db.transaction { query("SELECT password_hash FROM users WHERE is_admin = FALSE ORDER BY id") { it.getString(1) } }
        hashes.forEach {
            assertTrue(it.startsWith("pbkdf2:120000:"))
            assertFalse(it.contains("donuts"))
        }
        assertNotEquals(hashes[0], hashes[1]) // одинаковый пароль — разная соль
    }

    @Test
    fun login_checksPassword() = serverTest { client ->
        client.register("homer@mail.ru", "donuts-forever")
        val ok = client.login("HOMER@mail.ru", "donuts-forever")
        assertEquals(200, ok.status.value)
        assertEquals("homer@mail.ru", ok.body<AuthResponse>().user.email)

        val wrong = client.login("homer@mail.ru", "wrong-password")
        assertEquals(401, wrong.status.value)
        assertEquals(ErrorCode.WRONG_CREDENTIALS, wrong.error().code)
        // Несуществующая почта — тот же ответ (нельзя узнать, кто зарегистрирован)
        assertEquals(ErrorCode.WRONG_CREDENTIALS, client.login("nobody@mail.ru", "whatever1").error().code)
    }

    @Test
    fun bruteForce_locksEmailTemporarily() = serverTest { client ->
        client.register("homer@mail.ru", "donuts-forever")
        repeat(LoginLimiter.MAX_FAILURES - 1) {
            assertEquals(401, client.login("homer@mail.ru", "guess$it").status.value)
        }
        val locked = client.login("homer@mail.ru", "last-guess")
        assertEquals(429, locked.status.value)
        assertEquals(ErrorCode.LOCKED, locked.error().code)
        assertNotNull(locked.error().retryAfterSeconds)
        // Во время блокировки не пускает даже с верным паролем
        assertEquals(429, client.login("homer@mail.ru", "donuts-forever").status.value)

        clock += LoginLimiter.LOCK_MS
        assertEquals(200, client.login("homer@mail.ru", "donuts-forever").status.value)
    }

    @Test
    fun api_requiresValidToken() = serverTest { client ->
        val reg = client.register("homer@mail.ru")
        assertEquals(401, client.getAuth("/api/state", null).status.value)
        assertEquals(401, client.getAuth("/api/state", "0".repeat(64)).status.value)
        assertEquals(401, client.getAuth("/api/state", "garbage").status.value)
        assertEquals(200, client.getAuth("/api/state", reg.token).status.value)

        // В БД лежит только хэш токена
        val stored = db.transaction { query("SELECT token_hash FROM sessions") { it.getString(1) } }
        assertFalse(stored.contains(reg.token))
    }

    @Test
    fun session_expires() = serverTest { client ->
        val reg = client.register("homer@mail.ru")
        clock += AuthService.SESSION_TTL_MS + 1
        assertEquals(401, client.getAuth("/api/me", reg.token).status.value)
    }

    @Test
    fun logout_invalidatesToken() = serverTest { client ->
        val reg = client.register("homer@mail.ru")
        assertEquals(204, client.postJson("/api/auth/logout", "", reg.token).status.value)
        assertEquals(401, client.getAuth("/api/me", reg.token).status.value)
    }

    @Test
    fun changePassword_validatesAndClosesOtherSessions() = serverTest { client ->
        val reg = client.register("homer@mail.ru", "donuts-forever")
        val otherDevice = client.login("homer@mail.ru", "donuts-forever").body<AuthResponse>().token

        fun req(cur: String, new: String) = ChangePasswordRequest(cur, new)
        assertEquals(ErrorCode.WRONG_CURRENT_PASSWORD, client.postJson("/api/auth/password", req("wrong!!", "newpassword"), reg.token).error().code)
        assertEquals(ErrorCode.PASSWORD_TOO_SHORT, client.postJson("/api/auth/password", req("donuts-forever", "short"), reg.token).error().code)
        assertEquals(ErrorCode.PASSWORD_SAME, client.postJson("/api/auth/password", req("donuts-forever", "donuts-forever"), reg.token).error().code)

        val ok = client.postJson("/api/auth/password", req("donuts-forever", "duff-beer-42"), reg.token)
        assertEquals(200, ok.status.value)
        val newToken = ok.body<ChangePasswordResponse>().token

        assertEquals(401, client.getAuth("/api/me", reg.token).status.value)
        assertEquals(401, client.getAuth("/api/me", otherDevice).status.value)
        assertEquals("homer@mail.ru", client.getAuth("/api/me", newToken).body<UserDto>().email)
        assertEquals(401, client.login("homer@mail.ru", "donuts-forever").status.value)
        assertEquals(200, client.login("homer@mail.ru", "duff-beer-42").status.value)
    }

    @Test
    fun malformedJson_isBadRequest() = serverTest { client ->
        val r = client.postJson("/api/auth/login", mapOf("unexpected" to "x"))
        assertEquals(400, r.status.value)
    }
}
