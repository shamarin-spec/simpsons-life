package ru.college.simpsonslife.ui.plant

import org.jetbrains.compose.resources.StringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.audio.GameAudio
import ru.college.simpsonslife.audio.Sfx
import ru.college.simpsonslife.data.model.PLANT_MIN_GOOD_HITS
import ru.college.simpsonslife.data.model.PLANT_ROUNDS
import ru.college.simpsonslife.data.model.ShiftResult
import ru.college.simpsonslife.data.repository.GameRepository

// Этапы миниигры
sealed interface PlantPhase {
    data object Intro : PlantPhase
    data object Loading : PlantPhase
    data class Playing(
        val round: Int,
        val hotRod: Int,
        val tapped: Int?,       // что нажато в этом раунде (засчитывается первое нажатие)
        val hits: Int,          // охлаждено по мнению клиента (окончательно считает сервер)
        val roundMs: Long
    ) : PlantPhase
    data object Sending : PlantPhase
    data class Done(val hits: Int, val pay: Int) : PlantPhase
    data class Failed(val message: StringResource) : PlantPhase
}

// ViewModel миниигры «Смена на АЭС»: раунды идут по таймеру, нажатия копятся и уходят на сервер
class PlantViewModel(
    private val characterId: Long,
    private val repository: GameRepository,
    private val audio: GameAudio
) : ViewModel() {

    val character: StateFlow<CharacterDto?> = repository.character(characterId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var phase by mutableStateOf<PlantPhase>(PlantPhase.Intro)
        private set

    private var taps = MutableList<Int?>(PLANT_ROUNDS) { null }
    private var game: Job? = null

    fun start() {
        if (game?.isActive == true) return
        phase = PlantPhase.Loading
        game = viewModelScope.launch {
            val shift = repository.startShift(characterId)
            val shiftId = shift?.shiftId
            if (shift == null || shift.result != ShiftResult.SUCCESS || shiftId == null) {
                phase = PlantPhase.Failed(messageFor(shift?.result))
                audio.play(Sfx.MISS)
                return@launch
            }
            taps = MutableList(shift.targets.size) { null }
            var hits = 0
            delay(COUNTDOWN_MS)
            shift.targets.forEachIndexed { round, rod ->
                phase = PlantPhase.Playing(round, rod, tapped = null, hits = hits, roundMs = shift.roundMs)
                audio.play(Sfx.ALARM)
                delay(shift.roundMs)
                if (taps[round] == rod) hits++
            }
            phase = PlantPhase.Sending
            val result = repository.finishShift(shiftId, taps)
            if (result != null && result.result == ShiftResult.SUCCESS) {
                phase = PlantPhase.Done(result.hits, result.pay)
                audio.play(if (result.hits >= PLANT_MIN_GOOD_HITS) Sfx.WIN else Sfx.FAIL)
            } else {
                phase = PlantPhase.Failed(messageFor(result?.result))
                audio.play(Sfx.MISS)
            }
        }
    }

    fun tap(rod: Int) {
        val current = phase as? PlantPhase.Playing ?: return
        if (current.tapped != null) return
        taps[current.round] = rod
        phase = current.copy(tapped = rod)
        audio.play(if (rod == current.hotRod) Sfx.COOL else Sfx.MISS)
    }

    fun reset() {
        if (game?.isActive != true) phase = PlantPhase.Intro
    }

    private fun messageFor(result: ShiftResult?): StringResource = when (result) {
        ShiftResult.TOO_TIRED -> Res.string.result_too_tired
        ShiftResult.NOT_ALLOWED -> Res.string.result_not_allowed
        ShiftResult.NOT_FOUND -> Res.string.plant_shift_lost
        ShiftResult.INVALID -> Res.string.plant_shift_invalid
        ShiftResult.SUCCESS, null -> Res.string.error_request
    }

    companion object {
        const val COUNTDOWN_MS = 1_200L
    }
}
