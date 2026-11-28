package ru.college.simpsonslife.api

import kotlinx.serialization.Serializable
import ru.college.simpsonslife.data.model.ActionResult
import ru.college.simpsonslife.data.model.BankOperation
import ru.college.simpsonslife.data.model.BankResult
import ru.college.simpsonslife.data.model.ShiftResult
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.SlotSymbol
import ru.college.simpsonslife.data.model.SpinOutcome

// Формат обмена данными между приложением и сервером (JSON через kotlinx.serialization).
// Пароли и токены передаются только в запросах по HTTPS и никогда не возвращаются обратно.

// --- Состояние игры ---

@Serializable
data class UserDto(
    val id: Long,
    val email: String,
    val isAdmin: Boolean,
    val casinoAccess: Boolean,
    val mustChangePassword: Boolean
)

@Serializable
data class FamilyDto(
    val userId: Long,
    val familyName: String,
    val money: Int,
    val day: Int,
    val hour: Int,
    val deposit: Int = 0,
    val loan: Int = 0
)

@Serializable
data class CharacterDto(
    val id: Long = 0,
    val userId: Long = 0,
    val name: String,
    val role: String,
    val age: Int,
    val hunger: Int = 80,
    val energy: Int = 80,
    val joy: Int = 80,
    val hygiene: Int = 80,
    val skill: Int = 0
)

// Всё, что нужно экранам игрока, одним ответом
@Serializable
data class GameStateDto(
    val user: UserDto,
    val family: FamilyDto?,
    val characters: List<CharacterDto>
)

// Строка списка игроков в панели администратора
@Serializable
data class PlayerDto(
    val id: Long,
    val email: String,
    val casinoAccess: Boolean,
    val money: Int?,
    val deposit: Int?,
    val loan: Int?,
    val members: Int
)

// --- Авторизация ---

@Serializable
data class CredentialsRequest(val email: String, val password: String)

// token — секрет сессии: приложение хранит его у себя, сервер — только его SHA-256
@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
data class ChangePasswordResponse(val token: String)

// --- Игра ---

@Serializable
data class CharacterRequest(val name: String, val age: Int, val role: String)

@Serializable
data class ActionRequest(val action: SimAction)

@Serializable
data class ActionResponse(val result: ActionResult, val state: GameStateDto)

@Serializable
data class BankRequest(val operation: BankOperation, val amount: Int)

@Serializable
data class BankResponse(val result: BankResult, val state: GameStateDto)

// Миниигра на АЭС: начало смены — сервер выдаёт номер смены и перегревающиеся стержни по раундам
@Serializable
data class ShiftStartResponse(
    val result: ShiftResult,
    val shiftId: String? = null,
    val targets: List<Int> = emptyList(),
    val roundMs: Long = 0
)

// Конец смены: какой стержень нажат в каждом раунде (null — не успел)
@Serializable
data class ShiftFinishRequest(val shiftId: String, val taps: List<Int?>)

@Serializable
data class ShiftFinishResponse(
    val result: ShiftResult,
    val hits: Int = 0,
    val pay: Int = 0,
    val state: GameStateDto? = null
)

@Serializable
data class SpinRequest(val bet: Int)

@Serializable
data class SpinResponse(
    val outcome: SpinOutcome,
    val reels: List<SlotSymbol> = emptyList(),
    val payout: Int = 0,
    val state: GameStateDto? = null
)

// --- Администратор ---

@Serializable
data class CasinoAccessRequest(val access: Boolean)

@Serializable
data class GrantRequest(val amount: Int)

// --- Ошибки ---

// Коды ошибок API: приложение показывает по ним понятный текст
object ErrorCode {
    const val BAD_REQUEST = "bad_request"
    const val INVALID_CREDENTIALS_FORMAT = "invalid_credentials_format"
    const val WRONG_CREDENTIALS = "wrong_credentials"
    const val LOCKED = "locked"
    const val EMAIL_TAKEN = "email_taken"
    const val UNAUTHORIZED = "unauthorized"
    const val FORBIDDEN = "forbidden"
    const val PASSWORD_CHANGE_REQUIRED = "password_change_required"
    const val WRONG_CURRENT_PASSWORD = "wrong_current_password"
    const val PASSWORD_TOO_SHORT = "password_too_short"
    const val PASSWORD_SAME = "password_same"
    const val NOT_FOUND = "not_found"
    const val TOO_MANY_REQUESTS = "too_many_requests"
    const val LIMIT = "limit"
    const val INTERNAL = "internal"
}

@Serializable
data class ApiError(val code: String, val retryAfterSeconds: Int? = null)
