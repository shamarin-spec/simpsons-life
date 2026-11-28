package ru.college.simpsonslife.server

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import org.junit.After
import ru.college.simpsonslife.api.ApiError
import ru.college.simpsonslife.api.AuthResponse
import ru.college.simpsonslife.api.CredentialsRequest
import ru.college.simpsonslife.api.GameStateDto
import java.util.UUID
import kotlin.random.Random
import kotlin.test.assertEquals

// Общая подготовка: сервер с отдельной H2-базой в памяти на каждый тест и управляемыми часами
abstract class ServerTestBase {

    protected var clock = 1_000_000_000L
    protected val adminEmail = "admin@springfield.ru"
    private val databases = mutableListOf<Database>()

    protected lateinit var db: Database
    protected lateinit var auth: AuthService
    protected lateinit var game: GameService

    // Временный пароль админа (генерируется сервером, ADMIN_PASSWORD не задан)
    protected var adminTempPassword: String = ""

    @After
    fun closeDatabases() = databases.forEach { it.close() }

    protected fun serverTest(seed: Int = 42, block: suspend ApplicationTestBuilder.(HttpClient) -> Unit) = testApplication {
        db = Database(DbConfig.inMemoryH2("test-" + UUID.randomUUID())).also { databases += it }
        auth = AuthService(db, now = { clock })
        game = GameService(db, now = { clock }, random = Random(seed))
        adminTempPassword = auth.seedAdmin(adminEmail, null)!!
        application { gameApi(auth, game, trustProxy = false) }
        val client = createClient { install(ContentNegotiation) { json(ApiJson) } }
        block(client)
    }

    // --- Короткие помощники для запросов ---

    protected suspend fun HttpClient.postJson(path: String, body: Any, token: String? = null): HttpResponse =
        post(path) {
            token?.let { bearerAuth(it) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    protected suspend fun HttpClient.putJson(path: String, body: Any, token: String): HttpResponse =
        put(path) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    protected suspend fun HttpClient.getAuth(path: String, token: String?): HttpResponse =
        get(path) { token?.let { bearerAuth(it) } }

    protected suspend fun HttpClient.deleteAuth(path: String, token: String): HttpResponse =
        delete(path) { bearerAuth(token) }

    protected suspend fun HttpClient.register(email: String, password: String = "password1"): AuthResponse {
        val response = postJson("/api/auth/register", CredentialsRequest(email, password))
        assertEquals(200, response.status.value, "регистрация $email")
        return response.body()
    }

    protected suspend fun HttpClient.login(email: String, password: String): HttpResponse =
        postJson("/api/auth/login", CredentialsRequest(email, password))

    protected suspend fun HttpClient.state(token: String): GameStateDto = getAuth("/api/state", token).body()

    protected suspend fun HttpResponse.error(): ApiError = body()
}
