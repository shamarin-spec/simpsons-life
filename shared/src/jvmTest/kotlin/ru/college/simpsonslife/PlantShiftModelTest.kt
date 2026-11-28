package ru.college.simpsonslife

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.college.simpsonslife.data.model.PLANT_ROUNDS
import ru.college.simpsonslife.data.model.plantHits
import ru.college.simpsonslife.data.model.plantPay

// Правила миниигры «Смена на АЭС»
class PlantShiftModelTest {

    @Test
    fun hits_countOnlyMatchingRounds() {
        val targets = listOf(1, 4, 7, 2)
        assertEquals(4, plantHits(targets, listOf(1, 4, 7, 2)))
        assertEquals(2, plantHits(targets, listOf(1, null, 7, 3)))
        assertEquals(1, plantHits(targets, listOf(1)))               // не досыграл — остальные раунды мимо
        assertEquals(0, plantHits(targets, listOf(4, 7, 2, 1)))      // нажимал «на один раунд позже»
    }

    @Test
    fun pay_baseRatePlusBonus_halfIfTooFewHits() {
        assertEquals(40, plantPay(0))
        assertEquals(40, plantPay(3))
        assertEquals(100, plantPay(4))
        assertEquals(140, plantPay(PLANT_ROUNDS))
        assertEquals(140, plantPay(1_000))   // больше раундов, чем есть, не засчитывается
    }
}
