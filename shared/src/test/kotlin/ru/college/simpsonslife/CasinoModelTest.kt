package ru.college.simpsonslife

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.college.simpsonslife.data.model.SlotSymbol
import ru.college.simpsonslife.data.model.SlotSymbol.DIAMOND
import ru.college.simpsonslife.data.model.SlotSymbol.DONUT
import ru.college.simpsonslife.data.model.SlotSymbol.STAR
import ru.college.simpsonslife.data.model.SlotSymbol.TV
import ru.college.simpsonslife.data.model.SpinOutcome
import ru.college.simpsonslife.data.model.payoutFor

// Unit-тесты выплат казино
class CasinoModelTest {

    @Test
    fun threeOfAKind_paysMultiplier() {
        assertEquals(SpinOutcome.JACKPOT to 300, payoutFor(listOf(DIAMOND, DIAMOND, DIAMOND), 10))
        assertEquals(SpinOutcome.JACKPOT to 30, payoutFor(listOf(DONUT, DONUT, DONUT), 10))
    }

    @Test
    fun pair_returnsBet() {
        assertEquals(SpinOutcome.PAIR to 50, payoutFor(listOf(TV, STAR, TV), 50))
    }

    @Test
    fun allDifferent_loses() {
        assertEquals(SpinOutcome.LOSS to 0, payoutFor(listOf(TV, STAR, DONUT), 100))
    }

    @Test
    fun houseHasSmallEdge() {
        // Перебираем все 125 комбинаций: средний возврат должен быть чуть меньше ставки
        val all = SlotSymbol.entries
        var total = 0
        for (a in all) for (b in all) for (c in all) total += payoutFor(listOf(a, b, c), 100).second
        val rtp = total / (125.0 * 100)
        assertTrue("RTP=$rtp", rtp in 0.90..0.99)
    }
}
