package ru.college.simpsonslife.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import ru.college.simpsonslife.api.ApiError
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.data.ServerSettings
import ru.college.simpsonslife.data.SessionManager
import java.io.IOException
import java.util.concurrent.TimeUnit

// Ошибка, которую вернул сервер (HTTP-статус + код из ApiError)
class ApiException(val status: Int, val code: String, val retryAfterSeconds: Int? = null) : Exception(code)

// Нет связи с сервером (нет интернета, сервер не отвечает)
class NetworkException(cause: Throwable) : Exception(cause)

// HTTP-клиент игрового API. Токен сессии передаётся в заголовке Authorization: Bearer.
// Бесплатный сервер на Render «засыпает», и первый запрос может идти до минуты — отсюда большие таймауты.
class ApiClient(private val settings: ServerSettings, private val session: SessionManager) {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(75, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    // Возвращает тело ответа (или null для 204). token — явный токен (для выхода), иначе из сессии.
    suspend fun execute(
        method: String,
        path: String,
        bodyJson: String? = null,
        authorized: Boolean = true,
        token: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val bearer = token ?: session.token
        val request = Request.Builder()
            .url(settings.baseUrl + path)
            .method(method, bodyJson?.toRequestBody(JSON) ?: if (method == "GET" || method == "DELETE") null else "".toRequestBody(JSON))
            .apply { if (authorized && bearer != null) header("Authorization", "Bearer $bearer") }
            .header("Accept", "application/json")
            .build()

        val response = try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw NetworkException(e)
        }
        response.use { r ->
            val text = r.body?.string()
            if (r.isSuccessful) return@withContext text?.takeIf { it.isNotEmpty() }

            val error = text?.let { runCatching { json.decodeFromString<ApiError>(it) }.getOrNull() }
            val code = error?.code ?: when (r.code) {
                401 -> ErrorCode.UNAUTHORIZED
                403 -> ErrorCode.FORBIDDEN
                404 -> ErrorCode.NOT_FOUND
                429 -> ErrorCode.TOO_MANY_REQUESTS
                else -> ErrorCode.INTERNAL
            }
            // Токен больше не действует — выходим из аккаунта на этом устройстве
            if (r.code == 401 && authorized && token == null) session.expire()
            throw ApiException(r.code, code, error?.retryAfterSeconds)
        }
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

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
