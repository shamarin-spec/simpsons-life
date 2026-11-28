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
        assertFalse(SimAction.WORK.isAvailableFor(17, Role.OTHER))
        assertTrue(SimAction.WORK.isAvailableFor(18, Role.OTHER))
    }

    @Test
    fun schoolFrom6To17() {
        assertFalse(SimAction.SCHOOL.isAvailableFor(5, Role.OTHER))
        assertTrue(SimAction.SCHOOL.isAvailableFor(6, Role.OTHER))
        assertTrue(SimAction.SCHOOL.isAvailableFor(17, Role.OTHER))
        assertFalse(SimAction.SCHOOL.isAvailableFor(18, Role.OTHER))
    }

    @Test
    fun babyActions() {
        val baby = SimAction.entries.filter { it.isAvailableFor(1, Role.BABY) }
        assertEquals(listOf(SimAction.EAT, SimAction.SLEEP, SimAction.SHOWER, SimAction.PLAY, SimAction.PACIFIER), baby)
    }

    @Test
    fun roleActions_onlyForTheirRole() {
        assertTrue(SimAction.COOK.isAvailableFor(36, Role.MOTHER))
        assertFalse(SimAction.COOK.isAvailableFor(39, Role.FATHER))
        assertTrue(SimAction.SKATE.isAvailableFor(10, Role.SON))
        assertFalse(SimAction.SKATE.isAvailableFor(8, Role.DAUGHTER))
        assertTrue(SimAction.SAX.isAvailableFor(8, Role.DAUGHTER))
        assertFalse(SimAction.SAX.isAvailableFor(10, Role.SON))
        assertTrue(SimAction.STORY.isAvailableFor(83, Role.GRANDPA))
    }

    @Test
    fun everyCharacterHasOwnActivity() {
        // У каждого из стартовой семьи есть хотя бы одно «своё» занятие (с ограничением по роли или возрасту)
        val family = listOf(39 to Role.FATHER, 36 to Role.MOTHER, 10 to Role.SON, 8 to Role.DAUGHTER, 1 to Role.BABY, 83 to Role.GRANDPA)
        val common = setOf(SimAction.EAT, SimAction.SLEEP, SimAction.SHOWER)
        family.forEach { (age, role) ->
            val own = SimAction.entries.filter { it.isAvailableFor(age, role) } - common
            assertTrue("$role", own.size >= 2)
        }
    }

    @Test
    fun everyAgeHasActions() {
        (0..120).forEach { age -> Role.entries.forEach { role -> assertTrue(SimAction.entries.any { it.isAvailableFor(age, role) }) } }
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
