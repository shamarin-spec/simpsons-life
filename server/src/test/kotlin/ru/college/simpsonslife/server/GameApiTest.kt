package ru.college.simpsonslife.server

import io.ktor.client.call.body
import org.junit.Test
import ru.college.simpsonslife.api.ActionRequest
import ru.college.simpsonslife.api.ActionResponse
import ru.college.simpsonslife.api.BankRequest
import ru.college.simpsonslife.api.BankResponse
import ru.college.simpsonslife.api.CharacterRequest
import ru.college.simpsonslife.api.GameStateDto
import ru.college.simpsonslife.api.ShiftFinishRequest
import ru.college.simpsonslife.api.ShiftFinishResponse
import ru.college.simpsonslife.api.ShiftStartResponse
import ru.college.simpsonslife.api.SpinRequest
import ru.college.simpsonslife.api.SpinResponse
import ru.college.simpsonslife.data.model.ActionResult
import ru.college.simpsonslife.data.model.BankOperation
import ru.college.simpsonslife.data.model.BankResult
import ru.college.simpsonslife.data.model.LOAN_LIMIT
import ru.college.simpsonslife.data.model.MAX_CHARACTERS
import ru.college.simpsonslife.data.model.PLANT_ROUNDS
import ru.college.simpsonslife.data.model.PLANT_ROUND_MS
import ru.college.simpsonslife.data.model.ShiftResult
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.SpinOutcome
import ru.college.simpsonslife.data.model.TICK_MS
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Игровая логика через API: действия, время, жители, банк, казино и изоляция игроков
class GameApiTest : ServerTestBase() {

    private fun GameStateDto.id(name: String) = characters.first { it.name == name }.id

    private suspend fun io.ktor.client.HttpClient.act(token: String, id: Long, action: SimAction): ActionResponse =
        postJson("/api/characters/$id/action", ActionRequest(action), token).body()

    @Test
    fun eatDonut_costsMoneyAndFeeds() = serverTest { client ->
        val homer = client.register("homer@mail.ru")
        val before = client.state(homer.token)
        val r = client.act(homer.token, before.id("Гомер"), SimAction.EAT)
        assertEquals(ActionResult.SUCCESS, r.result)
        assertEquals(290, r.state.family!!.money)
        assertEquals(85, r.state.characters.first { it.name == "Гомер" }.hunger)
        assertEquals(9, r.state.family!!.hour)
    }

    @Test
    fun actionRules_checkedOnServer() = serverTest { client ->
        val p = client.register("homer@mail.ru")
        val s = client.state(p.token)
        assertEquals(ActionResult.NOT_ALLOWED, client.act(p.token, s.id("Барт"), SimAction.WORK).result)
        assertEquals(ActionResult.NOT_ALLOWED, client.act(p.token, s.id("Мэгги"), SimAction.TV).result)

        val work = client.act(p.token, s.id("Гомер"), SimAction.WORK)
        assertEquals(ActionResult.SUCCESS, work.result)
        assertEquals(380, work.state.family!!.money)

        // Занятия по ролям: готовит только мама, на скейте — только сын, это проверяет сервер
        assertEquals(ActionResult.NOT_ALLOWED, client.act(p.token, s.id("Гомер"), SimAction.COOK).result)
        assertEquals(ActionResult.NOT_ALLOWED, client.act(p.token, s.id("Лиза"), SimAction.SKATE).result)
        assertEquals(ActionResult.SUCCESS, client.act(p.token, s.id("Мардж"), SimAction.COOK).result)
        val lemonade = client.act(p.token, s.id("Барт"), SimAction.LEMONADE)
        assertEquals(ActionResult.SUCCESS, lemonade.result)
        assertEquals(380 - 15 + 20, lemonade.state.family!!.money) // ужин -15, лимонад +25-5

        db.transaction { update("UPDATE families SET money = 5 WHERE user_id = ?", p.user.id) }
        assertEquals(ActionResult.NOT_ENOUGH_MONEY, client.act(p.token, s.id("Лиза"), SimAction.EAT).result)
    }

    @Test
    fun players_cannotTouchEachOther() = serverTest { client ->
        val homer = client.register("homer@mail.ru")
        val flanders = client.register("flanders@mail.ru")
        val homerChar = client.state(homer.token).id("Гомер")

        assertEquals(ActionResult.NOT_FOUND, client.act(flanders.token, homerChar, SimAction.EAT).result)
        assertEquals(404, client.deleteAuth("/api/characters/$homerChar", flanders.token).status.value)
        assertEquals(404, client.putJson("/api/characters/$homerChar", CharacterRequest("Взломан", 10, "SON"), flanders.token).status.value)

        val after = client.state(homer.token)
        assertEquals(5, after.characters.size)
        assertEquals(300, after.family!!.money)
        assertEquals("Гомер", after.characters.first { it.id == homerChar }.name)
    }

    @Test
    fun characters_crudWithValidation() = serverTest { client ->
        val p = client.register("homer@mail.ru")
        val added = client.postJson("/api/characters", CharacterRequest("  Дедушка Эйб ", 83, "GRANDPA"), p.token).body<GameStateDto>()
        val abe = added.characters.last()
        assertEquals("Дедушка Эйб", abe.name)

        val edited = client.putJson("/api/characters/${abe.id}", CharacterRequest("Эйб", 84, "GRANDPA"), p.token).body<GameStateDto>()
        assertEquals(84, edited.characters.last().age)

        assertEquals(400, client.postJson("/api/characters", CharacterRequest("X", 10, "ALIEN"), p.token).status.value)
        assertEquals(400, client.postJson("/api/characters", CharacterRequest("x".repeat(41), 10, "SON"), p.token).status.value)
        assertEquals(400, client.postJson("/api/characters", CharacterRequest("Ок", 500, "SON"), p.token).status.value)

        val removed = client.deleteAuth("/api/characters/${abe.id}", p.token).body<GameStateDto>()
        assertEquals(5, removed.characters.size)

        repeat(MAX_CHARACTERS - 5) { client.postJson("/api/characters", CharacterRequest("Сосед $it", 30, "OTHER"), p.token) }
        assertEquals(400, client.postJson("/api/characters", CharacterRequest("Лишний", 30, "OTHER"), p.token).status.value)
    }

    @Test
    fun tick_isRateLimitedByServerClock() = serverTest { client ->
        val p = client.register("homer@mail.ru")
        val first = client.postJson("/api/tick", "", p.token).body<GameStateDto>()
        assertEquals(9, first.family!!.hour)
        // Частые тики не ускоряют время
        val spam = client.postJson("/api/tick", "", p.token).body<GameStateDto>()
        assertEquals(9, spam.family!!.hour)
        clock += TICK_MS
        assertEquals(10, client.postJson("/api/tick", "", p.token).body<GameStateDto>().family!!.hour)
    }

    @Test
    fun bank_investBorrowAndInterestAtMidnight() = serverTest { client ->
        val p = client.register("marge@mail.ru")
        fun bank(op: BankOperation, amount: Int) = BankRequest(op, amount)
        suspend fun call(op: BankOperation, amount: Int) =
            client.postJson("/api/bank", bank(op, amount), p.token).body<BankResponse>()

        assertEquals(BankResult.SUCCESS, call(BankOperation.INVEST, 200).result)
        assertEquals(BankResult.NOT_ENOUGH_MONEY, call(BankOperation.INVEST, 101).result)
        assertEquals(BankResult.NOT_ENOUGH_DEPOSIT, call(BankOperation.WITHDRAW, 201).result)
        assertEquals(BankResult.INVALID_AMOUNT, call(BankOperation.BORROW, 0).result)
        assertEquals(BankResult.SUCCESS, call(BankOperation.BORROW, 100).result)
        assertEquals(BankResult.LOAN_LIMIT, call(BankOperation.BORROW, LOAN_LIMIT).result)

        // С 08:00 до полуночи 16 часов
        var state = client.state(p.token)
        repeat(16) {
            clock += TICK_MS
            state = client.postJson("/api/tick", "", p.token).body()
        }
        assertEquals(2, state.family!!.day)
        assertEquals(210, state.family!!.deposit) // +5%
        assertEquals(110, state.family!!.loan)    // +10%

        val repay = call(BankOperation.REPAY, 5_000) // больше долга — списывается только долг
        assertEquals(BankResult.SUCCESS, repay.result)
        assertEquals(0, repay.state.family!!.loan)
        assertEquals(BankResult.NO_LOAN, call(BankOperation.REPAY, 10).result)
    }

    @Test
    fun plantShift_serverChecksTapsAndPays() = serverTest { client ->
        val p = client.register("homer@mail.ru")
        val s = client.state(p.token)
        val homer = s.id("Гомер")
        suspend fun start(id: Long) = client.postJson("/api/characters/$id/shift/start", "", p.token).body<ShiftStartResponse>()
        suspend fun finish(shiftId: String, taps: List<Int?>, token: String = p.token) =
            client.postJson("/api/shift/finish", ShiftFinishRequest(shiftId, taps), token).body<ShiftFinishResponse>()

        assertEquals(ShiftResult.NOT_ALLOWED, start(s.id("Барт")).result)

        val shift = start(homer)
        assertEquals(ShiftResult.SUCCESS, shift.result)
        assertEquals(PLANT_ROUNDS, shift.targets.size)
        assertTrue(shift.targets.zipWithNext().none { (a, b) -> a == b })
        val id = shift.shiftId!!

        // Мгновенный ответ и мусор в нажатиях не принимаются
        assertEquals(ShiftResult.INVALID, finish(id, shift.targets).result)
        clock += PLANT_ROUNDS * PLANT_ROUND_MS
        assertEquals(ShiftResult.INVALID, finish(id, listOf(99)).result)

        // Чужой игрок закончить смену Гомера не может
        val flanders = client.register("flanders@mail.ru")
        assertEquals(ShiftResult.NOT_FOUND, finish(id, shift.targets, flanders.token).result)

        val done = finish(id, shift.targets)
        assertEquals(ShiftResult.SUCCESS, done.result)
        assertEquals(PLANT_ROUNDS, done.hits)
        assertEquals(140, done.pay)
        assertEquals(440, done.state!!.family!!.money)
        val energyBefore = s.characters.first { it.id == homer }.energy
        assertEquals(energyBefore - 30, done.state!!.characters.first { it.id == homer }.energy)
        assertEquals(16, done.state!!.family!!.hour)

        // Одна смена — одна зарплата
        assertEquals(ShiftResult.NOT_FOUND, finish(id, shift.targets).result)

        // Плохая смена — половина ставки
        val bad = start(homer)
        clock += PLANT_ROUNDS * PLANT_ROUND_MS
        assertEquals(40, finish(bad.shiftId!!, List(PLANT_ROUNDS) { null }).pay)

        // Устал — на смену не пустят
        assertEquals(ShiftResult.TOO_TIRED, start(homer).result)
    }

    @Test
    fun casino_requiresAccessAndKeepsMoneyConsistent() = serverTest(seed = 7) { client ->
        val p = client.register("bart@mail.ru")
        assertEquals(SpinOutcome.NO_ACCESS, client.postJson("/api/casino/spin", SpinRequest(10), p.token).body<SpinResponse>().outcome)

        db.transaction { update("UPDATE users SET casino_access = TRUE WHERE id = ?", p.user.id) }
        assertEquals(SpinOutcome.INVALID_BET, client.postJson("/api/casino/spin", SpinRequest(7), p.token).body<SpinResponse>().outcome)

        var expected = 300
        val seen = mutableSetOf<SpinOutcome>()
        repeat(200) {
            val r = client.postJson("/api/casino/spin", SpinRequest(10), p.token).body<SpinResponse>()
            if (r.outcome == SpinOutcome.NOT_ENOUGH_MONEY) return@repeat
            expected += r.payout - 10
            seen += r.outcome
            assertEquals(expected, r.state!!.family!!.money)
        }
        assertTrue(seen.containsAll(listOf(SpinOutcome.LOSS, SpinOutcome.PAIR)))
    }
}
