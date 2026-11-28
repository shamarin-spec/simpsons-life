package ru.college.simpsonslife

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.data.model.CredentialsError
import ru.college.simpsonslife.data.model.Mood
import ru.college.simpsonslife.data.model.Need
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.clampNeed
import ru.college.simpsonslife.data.model.isValidCharacter
import ru.college.simpsonslife.data.model.mood
import ru.college.simpsonslife.data.model.urgentNeed
import ru.college.simpsonslife.data.model.validateCredentials

// Unit-тесты игровой модели: возрастные ограничения, настроение, предупреждения, проверка ввода
class GameModelTest {

    private fun sim(age: Int, h: Int = 80, e: Int = 80, j: Int = 80, hy: Int = 80) =
        CharacterDto(userId = 1, name = "Test", role = Role.OTHER.name, age = age, hunger = h, energy = e, joy = j, hygiene = hy)

    @Test
    fun workOnlyForAdults() {
        assertFalse(SimAction.WORK.isAvailableFor(17))
        assertTrue(SimAction.WORK.isAvailableFor(18))
    }

    @Test
    fun schoolFrom6To17() {
        assertFalse(SimAction.SCHOOL.isAvailableFor(5))
        assertTrue(SimAction.SCHOOL.isAvailableFor(6))
        assertTrue(SimAction.SCHOOL.isAvailableFor(17))
        assertFalse(SimAction.SCHOOL.isAvailableFor(18))
    }

    @Test
    fun babyActions() {
        val baby = SimAction.entries.filter { it.isAvailableFor(1) }
        assertEquals(listOf(SimAction.EAT, SimAction.SLEEP, SimAction.SHOWER, SimAction.PLAY), baby)
    }

    @Test
    fun everyAgeHasActions() {
        (0..120).forEach { age -> assertTrue(SimAction.entries.any { it.isAvailableFor(age) }) }
    }

    @Test
    fun moodThresholds() {
        assertEquals(Mood.GREAT, sim(30).mood)
        assertEquals(Mood.OK, sim(30, 50, 50, 50, 50).mood)
        assertEquals(Mood.BAD, sim(30, 30, 30, 30, 30).mood)
        assertEquals(Mood.AWFUL, sim(30, 0, 0, 0, 0).mood)
    }

    @Test
    fun urgentNeedPicksLowest() {
        assertNull(sim(30).urgentNeed)
        assertEquals(Need.HUNGER, sim(30, h = 10).urgentNeed)
        assertEquals(Need.HYGIENE, sim(30, h = 20, hy = 5).urgentNeed)
    }

    @Test
    fun clampKeepsRange() {
        assertEquals(0, clampNeed(-15))
        assertEquals(100, clampNeed(140))
        assertEquals(42, clampNeed(42))
    }

    @Test
    fun unknownRoleFallsBackToOther() {
        assertEquals(Role.OTHER, Role.fromName("ALIEN"))
        assertEquals(Role.BABY, Role.fromName("BABY"))
    }

    @Test
    fun credentialsValidation() {
        assertEquals(CredentialsError.EMPTY, validateCredentials("", "123456"))
        assertEquals(CredentialsError.BAD_EMAIL, validateCredentials("homer@mail", "123456"))
        assertEquals(CredentialsError.SHORT_PASSWORD, validateCredentials("homer@mail.ru", "123"))
        assertEquals(CredentialsError.TOO_LONG, validateCredentials("homer@mail.ru", "x".repeat(500)))
        assertNull(validateCredentials("homer@mail.ru", "123456"))
    }

    @Test
    fun characterValidation() {
        assertTrue(isValidCharacter("Гомер", 39))
        assertFalse(isValidCharacter("   ", 39))
        assertFalse(isValidCharacter("x".repeat(41), 39))
        assertFalse(isValidCharacter("Гомер", -1))
        assertFalse(isValidCharacter("Гомер", 121))
    }
}
