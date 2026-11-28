package ru.college.simpsonslife.ui.character

import org.jetbrains.compose.resources.StringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.audio.Sfx
import ru.college.simpsonslife.data.model.ActionResult
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.resultMessage
import ru.college.simpsonslife.data.repository.GameRepository

// ViewModel экрана жителя: потребности, действия, редактирование и удаление
class CharacterViewModel(
    private val characterId: Long,
    private val repository: GameRepository,
    private val audio: GameAudio
) : ViewModel() {

    val character: StateFlow<CharacterDto?> = repository.character(characterId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val family: StateFlow<FamilyDto?> = repository.family
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Пока ждём ответ сервера, действие повторно не отправляется
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    // Одноразовые сообщения для Snackbar (id строкового ресурса)
    private val _messages = MutableSharedFlow<StringResource>(extraBufferCapacity = 4)
    val messages: SharedFlow<StringResource> = _messages.asSharedFlow()

    init {
        // Экран мог открыться раньше первого ответа сервера
        viewModelScope.launch { repository.refresh() }
    }

    fun perform(action: SimAction) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            val result = repository.performAction(characterId, action)
            audio.play(
                when {
                    result != ActionResult.SUCCESS -> Sfx.MISS
                    action == SimAction.EAT -> Sfx.EAT
                    else -> Sfx.POP
                }
            )
            val message = when (result) {
                ActionResult.SUCCESS -> action.resultMessage
                ActionResult.NOT_ENOUGH_MONEY -> Res.string.result_no_money
                ActionResult.TOO_TIRED -> Res.string.result_too_tired
                ActionResult.NOT_ALLOWED -> Res.string.result_not_allowed
                ActionResult.NOT_FOUND -> Res.string.result_not_found
                null -> Res.string.error_request
            }
            _busy.value = false
            _messages.emit(message)
        }
    }

    fun update(name: String, age: Int, role: Role) {
        viewModelScope.launch {
            if (!repository.updateCharacter(characterId, name, age, role)) _messages.emit(Res.string.error_request)
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            if (repository.deleteCharacter(characterId)) onDeleted() else _messages.emit(Res.string.error_request)
        }
    }
}
