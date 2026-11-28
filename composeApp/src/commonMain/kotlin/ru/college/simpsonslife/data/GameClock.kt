package ru.college.simpsonslife.data

import ru.college.simpsonslife.platform.appLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ru.college.simpsonslife.data.model.TICK_MS
import ru.college.simpsonslife.data.repository.GameRepository

// Игровые часы: пока игра открыта и не на паузе, каждые TICK_MS просим сервер прожить один игровой час.
// Сервер сам следит, чтобы время не шло быстрее (частые тики игнорирует).
// Ответ на тик — свежее состояние, поэтому заодно видно изменения от админа (казино, деньги).
class GameClock(private val repository: GameRepository) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    // false, когда приложение свёрнуто (управляется из MainActivity)
    @kotlin.concurrent.Volatile
    var isForeground: Boolean = true

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            repository.refresh()
            while (isActive) {
                delay(TICK_MS)
                if (isForeground) {
                    try {
                        if (_paused.value) repository.refresh() else repository.tick()
                    } catch (e: Exception) {
                        appLog("Ошибка игрового тика", e)
                    }
                }
            }
        }
        appLog("Часы запущены")
    }

    fun togglePause() {
        _paused.value = !_paused.value
    }

    fun stop() {
        job?.cancel()
        job = null
        _paused.value = false
    }

    companion object {

    }
}
