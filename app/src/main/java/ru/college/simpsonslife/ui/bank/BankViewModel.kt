package ru.college.simpsonslife.ui.bank

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.audio.Sfx
import ru.college.simpsonslife.data.model.BankOperation
import ru.college.simpsonslife.data.model.BankResult
import ru.college.simpsonslife.data.repository.GameRepository

// Последняя операция и её результат — для сообщения на экране (result = null — нет связи)
data class BankMessage(val operation: BankOperation, val amount: Int, val result: BankResult?)

// ViewModel банка: бюджет семьи и операции со вкладом и кредитом (выполняет сервер)
class BankViewModel(private val repository: GameRepository, private val audio: GameAudio) : ViewModel() {

    val family: StateFlow<FamilyDto?> = repository.family
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var lastMessage by mutableStateOf<BankMessage?>(null)
        private set
    var isBusy by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch { repository.refresh() }
    }

    // amountText приходит из поля ввода; нечисловое значение -> INVALID_AMOUNT
    fun perform(operation: BankOperation, amountText: String) {
        if (isBusy) return
        val amount = amountText.toIntOrNull() ?: 0
        isBusy = true
        viewModelScope.launch {
            val result = repository.bank(operation, amount)
            lastMessage = BankMessage(operation, amount, result)
            isBusy = false
            audio.play(if (result == BankResult.SUCCESS) Sfx.COIN else Sfx.MISS)
        }
    }
}
