package ru.college.simpsonslife

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.college.simpsonslife.data.model.LOAN_LIMIT
import ru.college.simpsonslife.data.model.MAX_OPERATION
import ru.college.simpsonslife.data.model.availableCredit
import ru.college.simpsonslife.data.model.depositInterest
import ru.college.simpsonslife.data.model.isValidAmount
import ru.college.simpsonslife.data.model.loanInterest

// Правила банка: проценты, лимит кредита, допустимые суммы
class BankModelTest {

    @Test
    fun depositInterest_roundsDown() {
        assertEquals(0, depositInterest(0))
        assertEquals(0, depositInterest(19))
        assertEquals(5, depositInterest(100))
        assertEquals(51, depositInterest(1030))
    }

    @Test
    fun loanInterest_roundsUp() {
        assertEquals(0, loanInterest(0))
        assertEquals(1, loanInterest(1))
        assertEquals(10, loanInterest(100))
        assertEquals(11, loanInterest(101))
    }

    @Test
    fun availableCredit_neverNegative() {
        assertEquals(LOAN_LIMIT, availableCredit(0))
        assertEquals(LOAN_LIMIT - 300, availableCredit(300))
        assertEquals(0, availableCredit(LOAN_LIMIT + 50)) // долг вырос из-за процентов
    }

    @Test
    fun amountValidation() {
        assertFalse(isValidAmount(0))
        assertFalse(isValidAmount(-5))
        assertTrue(isValidAmount(1))
        assertTrue(isValidAmount(MAX_OPERATION))
        assertFalse(isValidAmount(MAX_OPERATION + 1))
    }
}
