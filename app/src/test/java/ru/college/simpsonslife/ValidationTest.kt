package ru.college.simpsonslife

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.data.ServerSettings
import ru.college.simpsonslife.ui.auth.AuthViewModel
import ru.college.simpsonslife.ui.navigation.Screen
import ru.college.simpsonslife.ui.navigation.startRoute

// Unit-тесты клиентской валидации экрана входа
class ValidationTest {

    @Test
    fun emptyFields_returnEmptyError() {
        assertEquals(Res.string.error_empty_fields, AuthViewModel.validate("", ""))
        assertEquals(Res.string.error_empty_fields, AuthViewModel.validate("a@b.ru", ""))
        assertEquals(Res.string.error_empty_fields, AuthViewModel.validate("   ", "123456"))
    }

    @Test
    fun badEmail_returnEmailError() {
        listOf("homer", "homer@", "homer@mail", "@mail.ru", "ho mer@mail.ru", "homer@mail.r").forEach {
            assertEquals("email=$it", Res.string.error_invalid_email, AuthViewModel.validate(it, "123456"))
        }
    }

    @Test
    fun shortPassword_returnPasswordError() {
        assertEquals(Res.string.error_short_password, AuthViewModel.validate("homer@mail.ru", "12345"))
    }

    @Test
    fun validData_returnNull() {
        assertNull(AuthViewModel.validate("homer@mail.ru", "123456"))
        assertNull(AuthViewModel.validate("lisa.simpson+1@springfield.edu", "saxophone"))
    }

    @Test
    fun tooLong_returnsError() {
        assertEquals(Res.string.error_too_long, AuthViewModel.validate("homer@mail.ru", "x".repeat(200)))
    }

    // В релизной сборке пароли уходят только по https
    @Test
    fun serverUrl_httpsOnlyInRelease() {
        assertTrue(ServerSettings.isAllowed("https://simpsons-life.onrender.com", debug = false))
        assertFalse(ServerSettings.isAllowed("http://192.168.1.10:8080", debug = false))
        assertTrue(ServerSettings.isAllowed("http://192.168.1.10:8080", debug = true))
        assertFalse(ServerSettings.isAllowed("ftp://server", debug = true))
        assertFalse(ServerSettings.isAllowed("https://", debug = true))
    }

    @Test
    fun startScreen_dependsOnSavedToken() {
        assertEquals(Screen.Start.route, startRoute(hasToken = true))
        assertEquals(Screen.Login.route, startRoute(hasToken = false))
    }
}
