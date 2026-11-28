package ru.college.simpsonslife.server

import io.ktor.client.call.body
import org.junit.Test
import ru.college.simpsonslife.api.AuthResponse
import ru.college.simpsonslife.api.CasinoAccessRequest
import ru.college.simpsonslife.api.ChangePasswordRequest
import ru.college.simpsonslife.api.ChangePasswordResponse
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.api.GrantRequest
import ru.college.simpsonslife.api.PlayerDto
import ru.college.simpsonslife.data.model.MAX_BALANCE
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Администратор: стартовый пароль, права, выдача денег и доступа к казино
class AdminApiTest : ServerTestBase() {

    private suspend fun io.ktor.client.HttpClient.adminToken(): String {
        val login = login(adminEmail, adminTempPassword).body<AuthResponse>()
        assertTrue(login.user.isAdmin)
        assertTrue(login.user.mustChangePassword)
        val changed = postJson("/api/auth/password", ChangePasswordRequest(adminTempPassword, "Spr1ngf1eld-Nuclear"), login.token)
        return changed.body<ChangePasswordResponse>().token
    }

    @Test
    fun seededAdmin_hasRandomPasswordAndOnlyHashIsStored() = serverTest { client ->
        assertEquals(20, adminTempPassword.length)
        val hash = db.transaction { queryOne("SELECT password_hash FROM users WHERE is_admin = TRUE") { it.getString(1) } }!!
        assertFalse(hash.contains(adminTempPassword))
        // Повторный запуск сервера админа не пересоздаёт и пароль не меняет
        assertNull(auth.seedAdmin(adminEmail, null))
        assertEquals(200, client.login(adminEmail, adminTempPassword).status.value)
    }

    @Test
    fun admin_mustChangeInitialPasswordFirst() = serverTest { client ->
        val token = client.login(adminEmail, adminTempPassword).body<AuthResponse>().token
        val r = client.getAuth("/api/admin/players", token)
        assertEquals(403, r.status.value)
        assertEquals(ErrorCode.PASSWORD_CHANGE_REQUIRED, r.error().code)
    }

    @Test
    fun player_cannotUseAdminApi() = serverTest { client ->
        val bart = client.register("bart@mail.ru")
        val lisa = client.register("lisa@mail.ru")
        assertEquals(403, client.getAuth("/api/admin/players", bart.token).status.value)
        assertEquals(403, client.postJson("/api/admin/players/${bart.user.id}/grant", GrantRequest(1_000), bart.token).status.value)
        assertEquals(403, client.postJson("/api/admin/players/${lisa.user.id}/casino", CasinoAccessRequest(true), bart.token).status.value)
        assertEquals(300, client.state(bart.token).family!!.money)
    }

    @Test
    fun admin_listsPlayersGrantsMoneyAndCasino() = serverTest { client ->
        val bart = client.register("bart@mail.ru")
        client.register("lisa@mail.ru")
        val admin = client.adminToken()

        val players = client.getAuth("/api/admin/players", admin).body<List<PlayerDto>>()
        assertEquals(listOf("bart@mail.ru", "lisa@mail.ru"), players.map { it.email })
        assertEquals(5, players.first().members)
        assertEquals(300, players.first().money)

        assertEquals(204, client.postJson("/api/admin/players/${bart.user.id}/grant", GrantRequest(700), admin).status.value)
        assertEquals(1000, client.state(bart.token).family!!.money)

        assertEquals(204, client.postJson("/api/admin/players/${bart.user.id}/casino", CasinoAccessRequest(true), admin).status.value)
        assertTrue(client.state(bart.token).user.casinoAccess)
    }

    @Test
    fun grant_validatesAmountAndTarget() = serverTest { client ->
        val bart = client.register("bart@mail.ru")
        val admin = client.adminToken()
        val adminId = client.getAuth("/api/me", admin).body<ru.college.simpsonslife.api.UserDto>().id

        assertEquals(400, client.postJson("/api/admin/players/${bart.user.id}/grant", GrantRequest(0), admin).status.value)
        assertEquals(400, client.postJson("/api/admin/players/${bart.user.id}/grant", GrantRequest(-100), admin).status.value)
        assertEquals(404, client.postJson("/api/admin/players/$adminId/grant", GrantRequest(100), admin).status.value)
        assertEquals(404, client.postJson("/api/admin/players/999/grant", GrantRequest(100), admin).status.value)

        db.transaction { update("UPDATE families SET money = ? WHERE user_id = ?", MAX_BALANCE - 10, bart.user.id) }
        val over = client.postJson("/api/admin/players/${bart.user.id}/grant", GrantRequest(100), admin)
        assertEquals(ErrorCode.LIMIT, over.error().code)
    }
}
