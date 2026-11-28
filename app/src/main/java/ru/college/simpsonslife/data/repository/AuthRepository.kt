package ru.college.simpsonslife.data.repository

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import ru.college.simpsonslife.api.AuthResponse
import ru.college.simpsonslife.api.CasinoAccessRequest
import ru.college.simpsonslife.api.ChangePasswordRequest
import ru.college.simpsonslife.api.ChangePasswordResponse
import ru.college.simpsonslife.api.CredentialsRequest
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.api.GrantRequest
import ru.college.simpsonslife.api.PlayerDto
import ru.college.simpsonslife.api.UserDto
import ru.college.simpsonslife.data.GameStore
import ru.college.simpsonslife.data.SessionManager
import ru.college.simpsonslife.data.remote.ApiClient
import ru.college.simpsonslife.data.remote.ApiException
import ru.college.simpsonslife.data.remote.NetworkException

// Итог входа/регистрации
sealed interface AuthOutcome {
    data class Success(val user: UserDto) : AuthOutcome
    object WrongCredentials : AuthOutcome
    data class Locked(val seconds: Int) : AuthOutcome
    object EmailTaken : AuthOutcome
    object InvalidFormat : AuthOutcome
    object TooManyRequests : AuthOutcome
    object Network : AuthOutcome
    object ServerError : AuthOutcome
}

// Проверка сохранённой сессии при запуске
sealed interface RestoreOutcome {
    data class LoggedIn(val user: UserDto) : RestoreOutcome
    object LoggedOut : RestoreOutcome
    object Network : RestoreOutcome
}

enum class PasswordChangeStatus { SUCCESS, WRONG_CURRENT, TOO_SHORT, SAME_AS_OLD, NETWORK, ERROR }

enum class GrantOutcome { SUCCESS, LIMIT, NOT_FOUND, NETWORK, ERROR }

// Вход, регистрация, сессия, смена пароля и функции администратора — через сервер
class AuthRepository(
    private val api: ApiClient,
    private val session: SessionManager,
    private val store: GameStore
) {
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val user: StateFlow<UserDto?> = store.user

    suspend fun register(email: String, password: String): AuthOutcome =
        authenticate("/api/auth/register", CredentialsRequest(email, password))

    suspend fun login(email: String, password: String): AuthOutcome =
        authenticate("/api/auth/login", CredentialsRequest(email, password))

    private suspend fun authenticate(path: String, request: CredentialsRequest): AuthOutcome = try {
        val response: AuthResponse = api.post(path, request, authorized = false)
        session.save(response.token, response.user)
        store.clear()
        store.updateUser(response.user)
        AuthOutcome.Success(response.user)
    } catch (e: ApiException) {
        when (e.code) {
            ErrorCode.WRONG_CREDENTIALS -> AuthOutcome.WrongCredentials
            ErrorCode.LOCKED -> AuthOutcome.Locked(e.retryAfterSeconds ?: 30)
            ErrorCode.EMAIL_TAKEN -> AuthOutcome.EmailTaken
            ErrorCode.INVALID_CREDENTIALS_FORMAT -> AuthOutcome.InvalidFormat
            ErrorCode.TOO_MANY_REQUESTS -> AuthOutcome.TooManyRequests
            else -> AuthOutcome.ServerError
        }
    } catch (e: NetworkException) {
        Log.w(TAG, "Нет связи с сервером", e)
        AuthOutcome.Network
    }

    suspend fun restore(): RestoreOutcome {
        if (!session.hasToken) return RestoreOutcome.LoggedOut
        return try {
            val me: UserDto = api.get("/api/me")
            session.activate(me)
            store.updateUser(me)
            RestoreOutcome.LoggedIn(me)
        } catch (e: ApiException) {
            if (e.status == 401) RestoreOutcome.LoggedOut else RestoreOutcome.Network
        } catch (e: NetworkException) {
            RestoreOutcome.Network
        }
    }

    suspend fun refreshMe() {
        runCatching { api.get<UserDto>("/api/me") }.getOrNull()?.let {
            session.activate(it)
            store.updateUser(it)
        }
    }

    // Выход: токен на устройстве стирается сразу, сервер закрывает сессию в фоне
    fun logout() {
        val token = session.token
        session.clear()
        store.clear()
        if (token != null) {
            backgroundScope.launch {
                runCatching { api.execute("POST", "/api/auth/logout", token = token) }
            }
        }
    }

    suspend fun changePassword(current: String, new: String): PasswordChangeStatus = try {
        val response: ChangePasswordResponse = api.post("/api/auth/password", ChangePasswordRequest(current, new))
        session.updateToken(response.token)
        refreshMe()
        PasswordChangeStatus.SUCCESS
    } catch (e: ApiException) {
        when (e.code) {
            ErrorCode.WRONG_CURRENT_PASSWORD -> PasswordChangeStatus.WRONG_CURRENT
            ErrorCode.PASSWORD_TOO_SHORT -> PasswordChangeStatus.TOO_SHORT
            ErrorCode.PASSWORD_SAME -> PasswordChangeStatus.SAME_AS_OLD
            else -> PasswordChangeStatus.ERROR
        }
    } catch (e: NetworkException) {
        PasswordChangeStatus.NETWORK
    }

    // --- Администратор (права проверяет сервер) ---

    suspend fun players(): List<PlayerDto>? = try {
        api.get("/api/admin/players")
    } catch (e: Exception) {
        if (e is ApiException || e is NetworkException) null else throw e
    }

    suspend fun setCasinoAccess(userId: Long, access: Boolean): Boolean = try {
        api.postNoContent("/api/admin/players/$userId/casino", CasinoAccessRequest(access))
        true
    } catch (e: Exception) {
        if (e is ApiException || e is NetworkException) false else throw e
    }

    suspend fun grantMoney(userId: Long, amount: Int): GrantOutcome = try {
        api.postNoContent("/api/admin/players/$userId/grant", GrantRequest(amount))
        GrantOutcome.SUCCESS
    } catch (e: ApiException) {
        when (e.code) {
            ErrorCode.LIMIT -> GrantOutcome.LIMIT
            ErrorCode.NOT_FOUND -> GrantOutcome.NOT_FOUND
            else -> GrantOutcome.ERROR
        }
    } catch (e: NetworkException) {
        GrantOutcome.NETWORK
    }

    companion object {
        private const val TAG = "APP_TEST_TAG"
    }
}
