package ru.college.simpsonslife.ui.family

import org.jetbrains.compose.resources.StringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.audio.Sfx
import ru.college.simpsonslife.data.GameClock
import ru.college.simpsonslife.data.model.ActionResult
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.resultMessage
import ru.college.simpsonslife.data.repository.AuthRepository
import ru.college.simpsonslife.data.repository.GameRepository

// ViewModel главного экрана: дом семьи и список жителей (состояние приходит с сервера)
class FamilyViewModel(
    private val repository: GameRepository,
    private val clock: GameClock,
    private val authRepository: AuthRepository,
    private val audio: GameAudio
) : ViewModel() {

    // Подтвердил ли администратор доступ к казино (обновляется с каждым тиком)
    val hasCasinoAccess: StateFlow<Boolean> = authRepository.user
        .map { it?.casinoAccess == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val family: StateFlow<FamilyDto?> = repository.family
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val characters: StateFlow<List<CharacterDto>> = repository.characters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isPaused: StateFlow<Boolean> = clock.paused

    // Сообщения об ошибках связи (id строки)
    private val _messages = MutableSharedFlow<StringResource>(extraBufferCapacity = 4)
    val messages: SharedFlow<StringResource> = _messages.asSharedFlow()

    init {
        clock.start()
    }

    fun togglePause() = clock.togglePause()

    fun addCharacter(name: String, age: Int, role: Role) {
        viewModelScope.launch {
            if (!repository.addCharacter(name, age, role)) _messages.emit(Res.string.error_request)
        }
    }

    fun deleteCharacter(character: CharacterDto) {
        viewModelScope.launch {
            if (!repository.deleteCharacter(character.id)) _messages.emit(Res.string.error_request)
        }
    }

    // Действие из дома: житель уже дошёл до места, теперь сервер решает, получилось ли
    suspend fun perform(characterId: Long, action: SimAction): Boolean {
        val result = repository.performAction(characterId, action)
        audio.play(
            when {
                result != ActionResult.SUCCESS -> Sfx.MISS
                action == SimAction.EAT -> Sfx.EAT
                action.income > action.cost -> Sfx.COIN
                else -> Sfx.POP
            }
        )
        _messages.emit(
            when (result) {
                ActionResult.SUCCESS -> action.resultMessage
                ActionResult.NOT_ENOUGH_MONEY -> Res.string.result_no_money
                ActionResult.TOO_TIRED -> Res.string.result_too_tired
                ActionResult.NOT_ALLOWED -> Res.string.result_not_allowed
                ActionResult.NOT_FOUND -> Res.string.result_not_found
                null -> Res.string.error_request
            }
        )
        return result == ActionResult.SUCCESS
    }

    fun logout() {
        clock.stop()
        authRepository.logout()
    }
}
