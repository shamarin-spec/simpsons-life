package ru.college.simpsonslife.ui.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.college.simpsonslife.api.PlayerDto
import ru.college.simpsonslife.data.repository.AuthRepository
import ru.college.simpsonslife.data.repository.GrantOutcome
import ru.college.simpsonslife.data.repository.PasswordChangeStatus

// Итог последней выдачи денег — для сообщения внизу экрана
data class GrantResult(val email: String, val amount: Int, val outcome: GrantOutcome)

// ViewModel панели администратора: список игроков, доступ к казино, выдача денег и смена пароля.
// Права проверяет сервер при каждом запросе.
class AdminViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _players = MutableStateFlow<List<PlayerDto>>(emptyList())
    val players: StateFlow<List<PlayerDto>> = _players.asStateFlow()

    // true — стартовый пароль ещё не сменён: панель заблокирована до смены
    val mustChangePassword: StateFlow<Boolean?> = authRepository.user
        .map { it?.mustChangePassword }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var networkError by mutableStateOf(false)
        private set
    var lastGrant by mutableStateOf<GrantResult?>(null)
        private set
    var passwordStatus by mutableStateOf<PasswordChangeStatus?>(null)
        private set
    var isChangingPassword by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            authRepository.refreshMe()
            // Список игроков обновляется каждые 5 секунд (новые регистрации, бюджеты)
            while (isActive) {
                if (mustChangePassword.value == false) loadPlayers()
                delay(POLL_MS)
            }
        }
    }

    private suspend fun loadPlayers() {
        val list = authRepository.players()
        networkError = list == null
        if (list != null) _players.value = list
    }

    fun setCasinoAccess(userId: Long, access: Boolean) {
        // Сразу показываем новое положение переключателя, затем сверяемся с сервером
        _players.value = _players.value.map { if (it.id == userId) it.copy(casinoAccess = access) else it }
        viewModelScope.launch {
            networkError = !authRepository.setCasinoAccess(userId, access)
            loadPlayers()
        }
    }

    fun grantMoney(player: PlayerDto, amount: Int) {
        viewModelScope.launch {
            lastGrant = GrantResult(player.email, amount, authRepository.grantMoney(player.id, amount))
            loadPlayers()
        }
    }

    fun consumeGrantResult() {
        lastGrant = null
    }

    fun changePassword(current: String, new: String) {
        if (isChangingPassword) return
        isChangingPassword = true
        viewModelScope.launch {
            passwordStatus = authRepository.changePassword(current, new)
            isChangingPassword = false
            if (passwordStatus == PasswordChangeStatus.SUCCESS) loadPlayers()
        }
    }

    fun consumePasswordStatus() {
        passwordStatus = null
    }

    fun logout() = authRepository.logout()

    companion object {
        private const val POLL_MS = 5_000L
    }
}
