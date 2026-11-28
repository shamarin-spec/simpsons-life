package ru.college.simpsonslife.data.repository

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.college.simpsonslife.api.ActionRequest
import ru.college.simpsonslife.api.ActionResponse
import ru.college.simpsonslife.api.BankRequest
import ru.college.simpsonslife.api.BankResponse
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.api.CharacterRequest
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.api.GameStateDto
import ru.college.simpsonslife.api.ShiftFinishRequest
import ru.college.simpsonslife.api.ShiftFinishResponse
import ru.college.simpsonslife.api.ShiftStartResponse
import ru.college.simpsonslife.api.SpinRequest
import ru.college.simpsonslife.api.SpinResponse
import ru.college.simpsonslife.data.GameStore
import ru.college.simpsonslife.data.model.ActionResult
import ru.college.simpsonslife.data.model.BankOperation
import ru.college.simpsonslife.data.model.BankResult
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.SpinResult
import ru.college.simpsonslife.data.remote.ApiClient
import ru.college.simpsonslife.data.remote.ApiException
import ru.college.simpsonslife.data.remote.NetworkException

// Игра через сервер: жители, действия, время, банк и казино.
// Все правила проверяет сервер; здесь — только запросы и обновление GameStore.
// null в результате означает «нет связи / ошибка сервера» — экран покажет сообщение.
class GameRepository(private val api: ApiClient, private val store: GameStore) {

    val family: Flow<FamilyDto?> = store.state.map { it?.family }
    val characters: Flow<List<CharacterDto>> = store.state.map { it?.characters.orEmpty() }

    fun character(id: Long): Flow<CharacterDto?> = store.state.map { s -> s?.characters?.firstOrNull { it.id == id } }

    suspend fun refresh(): Boolean = request { api.get<GameStateDto>("/api/state") } != null

    // Игровой час (вызывается GameClock каждые 10 секунд)
    suspend fun tick(): Boolean = request { api.post<String, GameStateDto>("/api/tick", "") } != null

    suspend fun performAction(characterId: Long, action: ru.college.simpsonslife.data.model.SimAction): ActionResult? =
        requestRaw { api.post<ActionRequest, ActionResponse>("/api/characters/$characterId/action", ActionRequest(action)) }
            ?.also { store.update(it.state) }?.result

    suspend fun addCharacter(name: String, age: Int, role: Role): Boolean =
        request { api.post<CharacterRequest, GameStateDto>("/api/characters", CharacterRequest(name, age, role.name)) } != null

    suspend fun updateCharacter(id: Long, name: String, age: Int, role: Role): Boolean =
        request { api.put<CharacterRequest, GameStateDto>("/api/characters/$id", CharacterRequest(name, age, role.name)) } != null

    suspend fun deleteCharacter(id: Long): Boolean =
        request { api.delete<GameStateDto>("/api/characters/$id") } != null

    suspend fun bank(operation: BankOperation, amount: Int): BankResult? =
        requestRaw { api.post<BankRequest, BankResponse>("/api/bank", BankRequest(operation, amount)) }
            ?.also { store.update(it.state) }?.result

    // Миниигра «Смена на АЭС»: сервер выдаёт стержни по раундам, а потом сам считает зарплату
    suspend fun startShift(characterId: Long): ShiftStartResponse? =
        requestRaw { api.post<String, ShiftStartResponse>("/api/characters/$characterId/shift/start", "") }

    suspend fun finishShift(shiftId: String, taps: List<Int?>): ShiftFinishResponse? =
        requestRaw { api.post<ShiftFinishRequest, ShiftFinishResponse>("/api/shift/finish", ShiftFinishRequest(shiftId, taps)) }
            ?.also { r -> r.state?.let(store::update) }

    suspend fun spin(bet: Int): SpinResult? =
        requestRaw { api.post<SpinRequest, SpinResponse>("/api/casino/spin", SpinRequest(bet)) }
            ?.also { r -> r.state?.let(store::update) }
            ?.let { SpinResult(it.outcome, it.reels, it.payout) }

    // Запрос, возвращающий состояние игры: сразу кладём его в GameStore
    private suspend fun request(block: suspend () -> GameStateDto): GameStateDto? =
        requestRaw(block)?.also(store::update)

    private suspend fun <T> requestRaw(block: suspend () -> T): T? = try {
        block()
    } catch (e: ApiException) {
        Log.w(TAG, "Сервер ответил ошибкой: ${e.status} ${e.code}")
        null
    } catch (e: NetworkException) {
        Log.w(TAG, "Нет связи с сервером")
        null
    }

    companion object {
        private const val TAG = "APP_TEST_TAG"
    }
}
