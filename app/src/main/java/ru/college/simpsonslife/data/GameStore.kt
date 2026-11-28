package ru.college.simpsonslife.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.college.simpsonslife.api.GameStateDto
import ru.college.simpsonslife.api.UserDto

// Последнее состояние игры, присланное сервером. Экраны подписываются на него;
// каждый ответ сервера (тик, действие, банк, казино) обновляет его целиком.
class GameStore {

    private val _state = MutableStateFlow<GameStateDto?>(null)
    val state: StateFlow<GameStateDto?> = _state.asStateFlow()

    private val _user = MutableStateFlow<UserDto?>(null)
    val user: StateFlow<UserDto?> = _user.asStateFlow()

    fun update(state: GameStateDto) {
        _state.value = state
        _user.value = state.user
    }

    fun updateUser(user: UserDto) {
        _user.value = user
    }

    fun clear() {
        _state.value = null
        _user.value = null
    }
}
