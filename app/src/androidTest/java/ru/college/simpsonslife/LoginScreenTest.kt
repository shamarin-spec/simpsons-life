package ru.college.simpsonslife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import ru.college.simpsonslife.resources.*
import org.junit.runner.RunWith
import ru.college.simpsonslife.ui.auth.LoginScreen
import ru.college.simpsonslife.ui.theme.SimpsonsTheme
import java.util.concurrent.TimeUnit

// UI-тесты экрана входа. Вместо настоящего сервера — MockWebServer:
// проверяем, что приложение отправляет и как показывает ответы сервера.
@RunWith(AndroidJUnit4::class)
class LoginScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val container get() = (context.applicationContext as SimpsonsApp).container
    private lateinit var server: MockWebServer

    private fun str(res: StringResource) = runBlocking { getString(res) }

    @Before
    fun startServer() {
        server = MockWebServer().apply { start() }
        container.sessionManager.clear()
        assertTrue(container.serverSettings.set(server.url("/").toString()))
    }

    @After
    fun stopServer() {
        container.serverSettings.reset()
        container.sessionManager.clear()
        runCatching { server.shutdown() }
    }

    private fun showLogin(onSuccess: (isAdmin: Boolean) -> Unit = {}) {
        compose.setContent { SimpsonsTheme { LoginScreen(onLoginSuccess = onSuccess) } }
    }

    private fun fill(email: String, password: String) {
        compose.onNodeWithText(str(Res.string.field_email)).performTextInput(email)
        compose.onNodeWithText(str(Res.string.field_password)).performTextInput(password)
    }

    private fun click(textRes: StringResource) = compose.onNodeWithText(str(textRes)).performScrollTo().performClick()

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
    }

    private fun json(code: Int, body: String) =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    private fun authJson(isAdmin: Boolean) =
        """{"token":"${"a".repeat(64)}","user":{"id":7,"email":"homer@mail.ru","isAdmin":$isAdmin,"casinoAccess":false,"mustChangePassword":false}}"""

    @Test
    fun emptyFields_showError_withoutRequest() {
        showLogin()
        click(Res.string.btn_login)
        waitForText(str(Res.string.error_empty_fields))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun invalidEmail_showError() {
        showLogin()
        fill("homer@mail", "123456")
        click(Res.string.btn_login)
        waitForText(str(Res.string.error_invalid_email))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun shortPassword_showError() {
        showLogin()
        fill("homer@mail.ru", "123")
        click(Res.string.btn_login)
        waitForText(str(Res.string.error_short_password))
    }

    @Test
    fun wrongCredentials_fromServer() {
        server.enqueue(json(401, """{"code":"wrong_credentials"}"""))
        showLogin()
        fill("homer@mail.ru", "123456")
        click(Res.string.btn_login)
        waitForText(str(Res.string.error_wrong_credentials))

        // Пароль уходит только в теле POST-запроса, не в адресе
        val request = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("POST", request.method)
        assertEquals("/api/auth/login", request.path)
        assertTrue(request.body.readUtf8().contains("\"password\":\"123456\""))
        assertFalse(container.sessionManager.hasToken)
    }

    @Test
    fun locked_showsSecondsLeft() {
        server.enqueue(json(429, """{"code":"locked","retryAfterSeconds":25}"""))
        showLogin()
        fill("homer@mail.ru", "123456")
        click(Res.string.btn_login)
        waitForText(runBlocking { getString(Res.string.error_locked, 25) })
    }

    @Test
    fun register_savesTokenAndCallsSuccess() {
        server.enqueue(json(200, authJson(isAdmin = false)))
        var result: Boolean? = null
        showLogin { result = it }
        click(Res.string.switch_to_register)
        fill("homer@mail.ru", "123456")
        click(Res.string.btn_register)
        compose.waitUntil(10_000) { result != null }

        assertEquals(false, result)
        assertEquals("/api/auth/register", server.takeRequest(5, TimeUnit.SECONDS)!!.path)
        assertTrue(container.sessionManager.hasToken)
    }

    @Test
    fun adminLogin_reportsAdmin() {
        server.enqueue(json(200, authJson(isAdmin = true)))
        var result: Boolean? = null
        showLogin { result = it }
        fill("admin@springfield.ru", "secret-password")
        click(Res.string.btn_login)
        compose.waitUntil(10_000) { result != null }
        assertEquals(true, result)
    }

    @Test
    fun serverDown_showsNetworkError() {
        server.shutdown()
        showLogin()
        fill("homer@mail.ru", "123456")
        click(Res.string.btn_login)
        waitForText(str(Res.string.error_network))
    }
}
