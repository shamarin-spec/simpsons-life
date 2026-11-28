package ru.college.simpsonslife.ui.casino

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.audio.Sfx
import ru.college.simpsonslife.data.model.SpinOutcome
import ru.college.simpsonslife.data.model.CASINO_BETS
import ru.college.simpsonslife.data.model.SlotSymbol
import ru.college.simpsonslife.data.model.SpinResult
import ru.college.simpsonslife.data.repository.AuthRepository
import ru.college.simpsonslife.data.repository.GameRepository

// ViewModel казино: ставка, прокрутка барабанов (результат выбирает сервер), итог
class CasinoViewModel(
    private val repository: GameRepository,
    authRepository: AuthRepository,
    private val audio: GameAudio
) : ViewModel() {

    val family: StateFlow<FamilyDto?> = repository.family
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val hasAccess: StateFlow<Boolean?> = authRepository.user
        .map { it?.casinoAccess }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var bet by mutableIntStateOf(CASINO_BETS.first())
        private set
    var reels by mutableStateOf(listOf(SlotSymbol.DONUT, SlotSymbol.STAR, SlotSymbol.DIAMOND))
        private set
    var isSpinning by mutableStateOf(false)
        private set
    var lastResult by mutableStateOf<SpinResult?>(null)
        private set
    var networkError by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch { repository.refresh() }
    }

    fun selectBet(value: Int) {
        if (!isSpinning) bet = value
    }

    fun spin() {
        if (isSpinning) return
        isSpinning = true
        lastResult = null
        networkError = false
        audio.play(Sfx.SPIN)
        viewModelScope.launch {
            val started = kotlin.time.TimeSource.Monotonic.markNow()
            val result = repository.spin(bet)
            // Барабаны крутятся не меньше секунды, даже если сервер ответил мгновенно
            delay((SPIN_ANIMATION_MS - started.elapsedNow().inWholeMilliseconds).coerceAtLeast(0))
            if (result != null && result.reels.isNotEmpty()) reels = result.reels
            lastResult = result
            networkError = result == null
            isSpinning = false
            when (result?.outcome) {
                SpinOutcome.JACKPOT -> audio.play(Sfx.JACKPOT)
                SpinOutcome.PAIR -> audio.play(Sfx.COIN)
                SpinOutcome.LOSS -> audio.play(Sfx.FAIL)
                else -> audio.play(Sfx.MISS)
            }
        }
    }

    companion object {
        const val SPIN_ANIMATION_MS = 1_000L
    }
}
