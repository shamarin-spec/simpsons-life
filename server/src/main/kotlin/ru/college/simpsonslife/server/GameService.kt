package ru.college.simpsonslife.server

import io.ktor.http.HttpStatusCode
import org.slf4j.LoggerFactory
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.api.CharacterRequest
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.api.GameStateDto
import ru.college.simpsonslife.api.PlayerDto
import ru.college.simpsonslife.api.ShiftFinishResponse
import ru.college.simpsonslife.api.ShiftStartResponse
import ru.college.simpsonslife.api.SpinResponse
import ru.college.simpsonslife.data.model.ActionResult
import ru.college.simpsonslife.data.model.BankOperation
import ru.college.simpsonslife.data.model.BankResult
import ru.college.simpsonslife.data.model.CASINO_BETS
import ru.college.simpsonslife.data.model.DEPOSIT_RATE_PERCENT
import ru.college.simpsonslife.data.model.HUNGER_PER_HOUR
import ru.college.simpsonslife.data.model.LOAN_RATE_PERCENT
import ru.college.simpsonslife.data.model.MAX_BALANCE
import ru.college.simpsonslife.data.model.MAX_CHARACTERS
import ru.college.simpsonslife.data.model.OTHER_PER_HOUR
import ru.college.simpsonslife.data.model.PLANT_MIN_DURATION_MS
import ru.college.simpsonslife.data.model.PLANT_RODS
import ru.college.simpsonslife.data.model.PLANT_ROUNDS
import ru.college.simpsonslife.data.model.PLANT_ROUND_MS
import ru.college.simpsonslife.data.model.PLANT_SHIFT_TTL_MS
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.ShiftResult
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.SlotSymbol
import ru.college.simpsonslife.data.model.SpinOutcome
import ru.college.simpsonslife.data.model.TICK_MS
import ru.college.simpsonslife.data.model.availableCredit
import ru.college.simpsonslife.data.model.clampNeed
import ru.college.simpsonslife.data.model.isValidAmount
import ru.college.simpsonslife.data.model.isValidCharacter
import ru.college.simpsonslife.data.model.payoutFor
import ru.college.simpsonslife.data.model.plantHits
import ru.college.simpsonslife.data.model.plantPay
import java.security.SecureRandom
import java.sql.Connection
import java.sql.ResultSet
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random
import kotlin.random.asKotlinRandom

// Игровая логика на сервере. Приложение только показывает состояние и присылает намерения игрока —
// все проверки (деньги, возраст, бодрость, владелец жителя) выполняются здесь,
// поэтому изменённый клиент не может «нарисовать» себе деньги или трогать чужую семью.
// Операции с деньгами блокируют строку семьи (SELECT ... FOR UPDATE) — два запроса одновременно
// не потратят одни и те же деньги дважды.
class GameService(
    private val db: Database,
    private val now: () -> Long = System::currentTimeMillis,
    private val random: Random = SecureRandom().asKotlinRandom()
) {
    private val log = LoggerFactory.getLogger(GameService::class.java)

    suspend fun state(user: SessionUser): GameStateDto = db.tx { loadState(user) }

    // Один игровой час. Клиент присылает тик каждые TICK_MS, пока игра открыта и не на паузе;
    // чаще, чем раз в ~TICK_MS, сервер время не двигает (защита от ускорения времени).
    suspend fun tick(user: SessionUser): GameStateDto = db.tx {
        val family = lockFamily(user.id)
        if (family != null && now() - family.lastTickAt >= TICK_MS * 9 / 10) {
            decay(user.id, exceptId = null, hours = 1)
            advanceTime(user.id, family.hour, moneyDelta = 0, hours = 1)
            update("UPDATE families SET last_tick_at = ? WHERE user_id = ?", now(), user.id)
        }
        loadState(user)
    }

    suspend fun performAction(user: SessionUser, characterId: Long, action: SimAction): Pair<ActionResult, GameStateDto> = db.tx {
        val family = lockFamily(user.id)
        val character = characterOf(user.id, characterId)
        val result = when {
            family == null || character == null -> ActionResult.NOT_FOUND
            !action.isAvailableFor(character.age, Role.fromName(character.role)) -> ActionResult.NOT_ALLOWED
            character.energy < action.requiredEnergy -> ActionResult.TOO_TIRED
            family.money < action.cost -> ActionResult.NOT_ENOUGH_MONEY
            else -> {
                applyAction(user.id, family, character, action, income = action.income)
                ActionResult.SUCCESS
            }
        }
        result to loadState(user)
    }

    // --- Миниигра «Смена на АЭС» ---
    // Начатые смены хранятся в памяти сервера: номер смены случайный (128 бит) и привязан к игроку и жителю.
    // Перегревающиеся стержни выбирает сервер; итог считается по его списку, а не по словам клиента.

    private class Shift(val userId: Long, val characterId: Long, val targets: List<Int>, val startedAt: Long)

    private val shifts = ConcurrentHashMap<String, Shift>()
    private val shiftIds = SecureRandom()

    suspend fun startShift(user: SessionUser, characterId: Long): ShiftStartResponse = db.tx {
        val character = characterOf(user.id, characterId)
        val check = shiftCheck(character)
        if (check != null) return@tx ShiftStartResponse(check)

        // Старые смены этого игрока закрываем — одновременно идёт только одна
        shifts.entries.removeIf { it.value.userId == user.id || now() - it.value.startedAt > PLANT_SHIFT_TTL_MS }
        val targets = buildList {
            repeat(PLANT_ROUNDS) {
                // Один и тот же стержень два раунда подряд не перегревается
                var rod = random.nextInt(PLANT_RODS)
                while (rod == lastOrNull()) rod = random.nextInt(PLANT_RODS)
                add(rod)
            }
        }
        val id = ByteArray(16).also(shiftIds::nextBytes).joinToString("") { "%02x".format(it) }
        shifts[id] = Shift(user.id, characterId, targets, now())
        ShiftStartResponse(ShiftResult.SUCCESS, id, targets, PLANT_ROUND_MS)
    }

    suspend fun finishShift(user: SessionUser, shiftId: String, taps: List<Int?>): ShiftFinishResponse = db.tx {
        val shift = shifts[shiftId]?.takeIf { it.userId == user.id }
            ?: return@tx ShiftFinishResponse(ShiftResult.NOT_FOUND)
        val elapsed = now() - shift.startedAt
        when {
            elapsed > PLANT_SHIFT_TTL_MS -> {
                shifts.remove(shiftId)
                return@tx ShiftFinishResponse(ShiftResult.NOT_FOUND)
            }
            // Смену нельзя «сыграть» быстрее, чем идут раунды; бракованный ответ смену не закрывает
            elapsed < PLANT_MIN_DURATION_MS || taps.size > PLANT_ROUNDS || taps.any { it != null && it !in 0 until PLANT_RODS } ->
                return@tx ShiftFinishResponse(ShiftResult.INVALID)
        }
        // Смена засчитывается один раз
        if (shifts.remove(shiftId) == null) return@tx ShiftFinishResponse(ShiftResult.NOT_FOUND)

        val family = lockFamily(user.id)
        val character = characterOf(user.id, shift.characterId)
        val check = if (family == null) ShiftResult.NOT_FOUND else shiftCheck(character)
        if (check != null) return@tx ShiftFinishResponse(check, state = loadState(user))

        val hits = plantHits(shift.targets, taps)
        val pay = plantPay(hits)
        applyAction(user.id, family!!, character!!, SimAction.WORK, income = pay)
        log.info("Смена на АЭС: игрок id={}, охлаждено {}/{}, зарплата {} $", user.id, hits, PLANT_ROUNDS, pay)
        ShiftFinishResponse(ShiftResult.SUCCESS, hits, pay, loadState(user))
    }

    // Те же правила, что у действия WORK: возраст и бодрость проверяются и в начале, и в конце смены
    private fun shiftCheck(character: CharacterDto?): ShiftResult? = when {
        character == null -> ShiftResult.NOT_FOUND
        !SimAction.WORK.isAvailableFor(character.age, Role.fromName(character.role)) -> ShiftResult.NOT_ALLOWED
        character.energy < SimAction.WORK.requiredEnergy -> ShiftResult.TOO_TIRED
        else -> null
    }

    // Применить действие: потребности жителя, ход времени, деньги (income — доход вместо стандартного)
    private fun Connection.applyAction(userId: Long, family: FamilyRow, character: CharacterDto, action: SimAction, income: Int) {
        update(
            "UPDATE characters SET hunger = ?, energy = ?, joy = ?, hygiene = ?, skill = ? WHERE id = ?",
            clampNeed(character.hunger + action.hunger),
            clampNeed(character.energy + action.energy),
            clampNeed(character.joy + action.joy),
            clampNeed(character.hygiene + action.hygiene),
            clampNeed(character.skill + action.skill),
            character.id
        )
        // Пока житель занят, у остальных членов семьи проходят те же часы
        decay(userId, exceptId = character.id, hours = action.hours)
        advanceTime(userId, family.hour, moneyDelta = income - action.cost, hours = action.hours)
    }

    suspend fun addCharacter(user: SessionUser, request: CharacterRequest): GameStateDto = db.tx {
        validate(request)
        if (lockFamily(user.id) == null) throw ApiException(HttpStatusCode.NotFound, ErrorCode.NOT_FOUND)
        val count = queryOne("SELECT COUNT(*) FROM characters WHERE user_id = ?", user.id) { it.getInt(1) } ?: 0
        if (count >= MAX_CHARACTERS) badRequest(ErrorCode.LIMIT)
        update(
            "INSERT INTO characters (user_id, name, role, age, hunger, energy, joy, hygiene, skill) VALUES (?, ?, ?, ?, 80, 80, 80, 80, 0)",
            user.id, request.name.trim(), request.role, request.age
        )
        loadState(user)
    }

    suspend fun updateCharacter(user: SessionUser, id: Long, request: CharacterRequest): GameStateDto = db.tx {
        validate(request)
        val changed = update(
            "UPDATE characters SET name = ?, role = ?, age = ? WHERE id = ? AND user_id = ?",
            request.name.trim(), request.role, request.age, id, user.id
        )
        if (changed == 0) throw ApiException(HttpStatusCode.NotFound, ErrorCode.NOT_FOUND)
        loadState(user)
    }

    suspend fun deleteCharacter(user: SessionUser, id: Long): GameStateDto = db.tx {
        val deleted = update("DELETE FROM characters WHERE id = ? AND user_id = ?", id, user.id)
        if (deleted == 0) throw ApiException(HttpStatusCode.NotFound, ErrorCode.NOT_FOUND)
        loadState(user)
    }

    // --- Банк ---

    suspend fun bank(user: SessionUser, operation: BankOperation, amount: Int): Pair<BankResult, GameStateDto> = db.tx {
        val family = lockFamily(user.id)
        val result = when {
            !isValidAmount(amount) -> BankResult.INVALID_AMOUNT
            family == null -> BankResult.NOT_FOUND
            else -> when (operation) {
                BankOperation.INVEST ->
                    if (family.money < amount) BankResult.NOT_ENOUGH_MONEY
                    else bankChange(user.id, money = -amount, deposit = amount)
                BankOperation.WITHDRAW ->
                    if (family.deposit < amount) BankResult.NOT_ENOUGH_DEPOSIT
                    else bankChange(user.id, money = amount, deposit = -amount)
                BankOperation.BORROW ->
                    if (amount > availableCredit(family.loan)) BankResult.LOAN_LIMIT
                    else bankChange(user.id, money = amount, loan = amount)
                BankOperation.REPAY ->
                    if (family.loan == 0) BankResult.NO_LOAN
                    else {
                        val pay = minOf(amount, family.loan)
                        if (family.money < pay) BankResult.NOT_ENOUGH_MONEY
                        else bankChange(user.id, money = -pay, loan = -pay)
                    }
            }
        }
        result to loadState(user)
    }

    private fun Connection.bankChange(userId: Long, money: Int, deposit: Int = 0, loan: Int = 0): BankResult {
        update(
            "UPDATE families SET money = LEAST(?, money + ?), deposit = LEAST(?, deposit + ?), loan = loan + ? WHERE user_id = ?",
            MAX_BALANCE, money, MAX_BALANCE, deposit, loan, userId
        )
        return BankResult.SUCCESS
    }

    // --- Казино ---

    suspend fun spin(user: SessionUser, bet: Int): SpinResponse = db.tx {
        if (bet !in CASINO_BETS) return@tx SpinResponse(SpinOutcome.INVALID_BET)
        // Доступ проверяется по БД при каждой прокрутке, а не по тому, что прислал клиент
        val access = queryOne("SELECT casino_access FROM users WHERE id = ?", user.id) { it.getBoolean(1) } ?: false
        if (!access) return@tx SpinResponse(SpinOutcome.NO_ACCESS)
        val family = lockFamily(user.id)
        if (family == null || family.money < bet) return@tx SpinResponse(SpinOutcome.NOT_ENOUGH_MONEY)

        val symbols = SlotSymbol.entries
        val reels = List(3) { symbols[random.nextInt(symbols.size)] }
        val (outcome, payout) = payoutFor(reels, bet)
        update("UPDATE families SET money = LEAST(?, money + ?) WHERE user_id = ?", MAX_BALANCE, payout - bet, user.id)
        SpinResponse(outcome, reels, payout, loadState(user))
    }

    // --- Администратор (права проверяются в Api.kt: админ, сменивший стартовый пароль) ---

    suspend fun players(): List<PlayerDto> = db.tx {
        query(
            "SELECT u.id, u.email, u.casino_access, f.money, f.deposit, f.loan, " +
                "(SELECT COUNT(*) FROM characters c WHERE c.user_id = u.id) AS members " +
                "FROM users u LEFT JOIN families f ON f.user_id = u.id WHERE u.is_admin = FALSE ORDER BY u.id"
        ) { rs ->
            PlayerDto(
                id = rs.getLong(1), email = rs.getString(2), casinoAccess = rs.getBoolean(3),
                money = rs.intOrNull(4), deposit = rs.intOrNull(5), loan = rs.intOrNull(6), members = rs.getInt(7)
            )
        }
    }

    suspend fun setCasinoAccess(admin: SessionUser, playerId: Long, access: Boolean) = db.tx {
        val changed = update("UPDATE users SET casino_access = ? WHERE id = ? AND is_admin = FALSE", access, playerId)
        if (changed == 0) throw ApiException(HttpStatusCode.NotFound, ErrorCode.NOT_FOUND)
        log.info("Админ id={}: казино для id={} -> {}", admin.id, playerId, access)
    }

    suspend fun grantMoney(admin: SessionUser, playerId: Long, amount: Int) = db.tx {
        if (!isValidAmount(amount)) badRequest(ErrorCode.BAD_REQUEST)
        val isPlayer = queryOne("SELECT is_admin FROM users WHERE id = ?", playerId) { !it.getBoolean(1) } ?: false
        val family = if (isPlayer) lockFamily(playerId) else null
        if (family == null) throw ApiException(HttpStatusCode.NotFound, ErrorCode.NOT_FOUND)
        if (family.money.toLong() + amount > MAX_BALANCE) badRequest(ErrorCode.LIMIT)
        update("UPDATE families SET money = money + ? WHERE user_id = ?", amount, playerId)
        log.info("Админ id={} выдал {} $ игроку id={}", admin.id, amount, playerId)
    }

    // --- Внутреннее ---

    private class FamilyRow(val money: Int, val hour: Int, val deposit: Int, val loan: Int, val lastTickAt: Long)

    private fun Connection.lockFamily(userId: Long): FamilyRow? =
        queryOne("SELECT money, game_hour, deposit, loan, last_tick_at FROM families WHERE user_id = ? FOR UPDATE", userId) {
            FamilyRow(it.getInt(1), it.getInt(2), it.getInt(3), it.getInt(4), it.getLong(5))
        }

    // Житель ищется только среди жителей этого игрока — чужой id даст NOT_FOUND
    private fun Connection.characterOf(userId: Long, id: Long): CharacterDto? =
        queryOne("SELECT * FROM characters WHERE id = ? AND user_id = ?", id, userId, map = ::character)

    private fun Connection.decay(userId: Long, exceptId: Long?, hours: Int) {
        val sql = "UPDATE characters SET hunger = GREATEST(0, hunger - ?), energy = GREATEST(0, energy - ?), " +
            "joy = GREATEST(0, joy - ?), hygiene = GREATEST(0, hygiene - ?) WHERE user_id = ?"
        val other = OTHER_PER_HOUR * hours
        if (exceptId == null) update(sql, HUNGER_PER_HOUR * hours, other, other, other, userId)
        else update("$sql AND id <> ?", HUNGER_PER_HOUR * hours, other, other, other, userId, exceptId)
    }

    // Сдвиг времени + начисление банковских процентов за каждую пройденную полночь
    private fun Connection.advanceTime(userId: Long, oldHour: Int, moneyDelta: Int, hours: Int) {
        update(
            "UPDATE families SET money = LEAST(?, money + ?), game_day = game_day + (game_hour + ?) / 24, game_hour = MOD(game_hour + ?, 24) WHERE user_id = ?",
            MAX_BALANCE, moneyDelta, hours, hours, userId
        )
        repeat((oldHour + hours) / 24) {
            // Формулы совпадают с depositInterest/loanInterest; потолок — защита от переполнения
            update(
                "UPDATE families SET deposit = LEAST(?, deposit + CAST(deposit AS BIGINT) * ? / 100), " +
                    "loan = LEAST(?, loan + (CAST(loan AS BIGINT) * ? + 99) / 100) WHERE user_id = ?",
                MAX_BALANCE, DEPOSIT_RATE_PERCENT, MAX_BALANCE, LOAN_RATE_PERCENT, userId
            )
        }
    }

    private fun Connection.loadState(user: SessionUser): GameStateDto {
        val fresh = queryOne("SELECT casino_access, must_change_password FROM users WHERE id = ?", user.id) {
            user.copy(casinoAccess = it.getBoolean(1), mustChangePassword = it.getBoolean(2))
        } ?: user
        val family = queryOne("SELECT * FROM families WHERE user_id = ?", user.id) { rs ->
            FamilyDto(
                userId = rs.getLong("user_id"), familyName = rs.getString("family_name"), money = rs.getInt("money"),
                day = rs.getInt("game_day"), hour = rs.getInt("game_hour"), deposit = rs.getInt("deposit"), loan = rs.getInt("loan")
            )
        }
        val characters = query("SELECT * FROM characters WHERE user_id = ? ORDER BY id", user.id, map = ::character)
        return GameStateDto(fresh.toDto(), family, characters)
    }

    private fun validate(request: CharacterRequest) {
        val roleOk = Role.entries.any { it.name == request.role }
        if (!roleOk || !isValidCharacter(request.name, request.age)) badRequest(ErrorCode.BAD_REQUEST)
    }

    private fun character(rs: ResultSet) = CharacterDto(
        id = rs.getLong("id"), userId = rs.getLong("user_id"), name = rs.getString("name"), role = rs.getString("role"),
        age = rs.getInt("age"), hunger = rs.getInt("hunger"), energy = rs.getInt("energy"), joy = rs.getInt("joy"),
        hygiene = rs.getInt("hygiene"), skill = rs.getInt("skill")
    )

    private fun ResultSet.intOrNull(i: Int): Int? = getInt(i).takeUnless { wasNull() }
}
