package ru.college.simpsonslife.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import ru.college.simpsonslife.api.ApiError
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.data.ServerSettings
import ru.college.simpsonslife.data.SessionManager

// Ошибка, которую вернул сервер (HTTP-статус + код из ApiError)
class ApiException(val status: Int, val code: String, val retryAfterSeconds: Int? = null) : Exception(code)

// Нет связи с сервером (нет интернета, сервер не отвечает)
class NetworkException(cause: Throwable) : Exception(cause)

// HTTP-клиент игрового API (Ktor: OkHttp на Android, NSURLSession на iOS).
// Токен сессии передаётся в заголовке Authorization: Bearer.
// Бесплатный сервер на Render «засыпает», и первый запрос может идти до минуты — отсюда большие таймауты.
class ApiClient(private val settings: ServerSettings, private val session: SessionManager) {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val http = HttpClient {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = 75_000
            requestTimeoutMillis = 90_000
        }
    }

    // Возвращает тело ответа (или null для 204). token — явный токен (для выхода), иначе из сессии.
    suspend fun execute(
        method: String,
        path: String,
        bodyJson: String? = null,
        authorized: Boolean = true,
        token: String? = null
    ): String? {
        val bearer = token ?: session.token
        val response = try {
            http.request(settings.baseUrl + path) {
                this.method = HttpMethod.parse(method)
                if (authorized && bearer != null) header(HttpHeaders.Authorization, "Bearer $bearer")
                header(HttpHeaders.Accept, "application/json")
                when {
                    bodyJson != null -> setBody(TextContent(bodyJson, ContentType.Application.Json))
                    method != "GET" && method != "DELETE" -> setBody(TextContent("", ContentType.Application.Json))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw NetworkException(e)
        }

        val status = response.status.value
        val text = try {
            response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw NetworkException(e)
        }
        if (status in 200..299) return text.takeIf { it.isNotEmpty() }

        val error = runCatching { json.decodeFromString<ApiError>(text) }.getOrNull()
        val code = error?.code ?: when (status) {
            401 -> ErrorCode.UNAUTHORIZED
            403 -> ErrorCode.FORBIDDEN
            404 -> ErrorCode.NOT_FOUND
            429 -> ErrorCode.TOO_MANY_REQUESTS
            else -> ErrorCode.INTERNAL
        }
        // Токен больше не действует — выходим из аккаунта на этом устройстве
        if (status == 401 && authorized && token == null) session.expire()
        throw ApiException(status, code, error?.retryAfterSeconds)
    }

    suspend inline fun <reified T> get(path: String): T =
        json.decodeFromString(execute("GET", path) ?: error("Пустой ответ"))

    suspend inline fun <reified Req, reified Res> post(path: String, body: Req, authorized: Boolean = true): Res =
        json.decodeFromString(execute("POST", path, json.encodeToString(body), authorized) ?: error("Пустой ответ"))

    suspend inline fun <reified Req> postNoContent(path: String, body: Req) {
        execute("POST", path, json.encodeToString(body))
    }

    suspend inline fun <reified Req, reified Res> put(path: String, body: Req): Res =
        json.decodeFromString(execute("PUT", path, json.encodeToString(body)) ?: error("Пустой ответ"))

    suspend inline fun <reified Res> delete(path: String): Res =
        json.decodeFromString(execute("DELETE", path) ?: error("Пустой ответ"))
}
