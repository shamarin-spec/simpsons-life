package ru.college.simpsonslife.ui.auth

import org.jetbrains.compose.resources.StringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.data.ServerSettings
import ru.college.simpsonslife.data.model.CredentialsError
import ru.college.simpsonslife.data.model.validateCredentials
import ru.college.simpsonslife.data.repository.AuthOutcome
import ru.college.simpsonslife.data.repository.AuthRepository

// ViewModel экрана входа/регистрации: введённые данные, проверка и запрос к серверу
class AuthViewModel(
    private val authRepository: AuthRepository,
    private val serverSettings: ServerSettings
) : ViewModel() {

    var email by mutableStateOf("")
        private set
    var password by mutableStateOf("")
        private set
    var isRegisterMode by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(false)
        private set

    // id строкового ресурса с текстом ошибки (null — ошибки нет)
    var errorRes by mutableStateOf<StringResource?>(null)
        private set

    // Сколько секунд осталось до снятия блокировки (для текста error_locked)
    var lockSeconds by mutableIntStateOf(0)
        private set

    var serverUrl by mutableStateOf(serverSettings.baseUrl)
        private set

    fun onEmailChange(value: String) {
        email = value
        errorRes = null
    }

    fun onPasswordChange(value: String) {
        password = value
        errorRes = null
    }

    fun toggleMode() {
        isRegisterMode = !isRegisterMode
        errorRes = null
    }

    // false — адрес не подходит (в релизной сборке разрешён только https)
    fun changeServer(url: String): Boolean {
        val ok = serverSettings.set(url)
        if (ok) serverUrl = serverSettings.baseUrl
        return ok
    }

    // onSuccess получает true, если вошёл администратор
    fun submit(onSuccess: (isAdmin: Boolean) -> Unit) {
        if (isLoading) return
        val cleanEmail = email.trim().lowercase()

        // Проверка до отправки на сервер (сервер всё равно проверит ещё раз)
        val validationError = validate(cleanEmail, password)
        if (validationError != null) {
            errorRes = validationError
            return
        }

        isLoading = true
        viewModelScope.launch {
            // Регистрируется всегда обычный игрок; админ только входит
            val outcome = if (isRegisterMode) authRepository.register(cleanEmail, password)
            else authRepository.login(cleanEmail, password)
            isLoading = false
            when (outcome) {
                is AuthOutcome.Success -> {
                    password = "" // не держим пароль в памяти дольше нужного
                    onSuccess(outcome.user.isAdmin)
                }
                AuthOutcome.WrongCredentials -> errorRes = Res.string.error_wrong_credentials
                is AuthOutcome.Locked -> {
                    lockSeconds = outcome.seconds
                    errorRes = Res.string.error_locked
                }
                AuthOutcome.EmailTaken -> errorRes = Res.string.error_user_exists
                AuthOutcome.InvalidFormat -> errorRes = Res.string.error_invalid_email
                AuthOutcome.TooManyRequests -> errorRes = Res.string.error_too_many
                AuthOutcome.Network -> errorRes = Res.string.error_network
                AuthOutcome.ServerError -> errorRes = Res.string.error_server
            }
        }
    }

    companion object {
        
        fun validate(email: String, password: String): StringResource? = when (validateCredentials(email, password)) {
            CredentialsError.EMPTY -> Res.string.error_empty_fields
            CredentialsError.BAD_EMAIL -> Res.string.error_invalid_email
            CredentialsError.SHORT_PASSWORD -> Res.string.error_short_password
            CredentialsError.TOO_LONG -> Res.string.error_too_long
            null -> null
        }
    }
}
