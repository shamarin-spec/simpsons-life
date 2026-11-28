package ru.college.simpsonslife.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.bearer
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.slf4j.event.Level
import ru.college.simpsonslife.api.ActionRequest
import ru.college.simpsonslife.api.ActionResponse
import ru.college.simpsonslife.api.ApiError
import ru.college.simpsonslife.api.BankRequest
import ru.college.simpsonslife.api.BankResponse
import ru.college.simpsonslife.api.CasinoAccessRequest
import ru.college.simpsonslife.api.ChangePasswordRequest
import ru.college.simpsonslife.api.ChangePasswordResponse
import ru.college.simpsonslife.api.CharacterRequest
import ru.college.simpsonslife.api.CredentialsRequest
import ru.college.simpsonslife.api.ErrorCode
import ru.college.simpsonslife.api.GrantRequest
import ru.college.simpsonslife.api.ShiftFinishRequest
import ru.college.simpsonslife.api.SpinRequest
import kotlin.time.Duration.Companion.minutes

val ApiJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

private val AUTH_LIMIT = RateLimitName("auth")
private val API_LIMIT = RateLimitName("api")

// HTTP API игры. Все пути под /api, кроме входа и регистрации, требуют заголовок
// Authorization: Bearer <token>.
fun Application.gameApi(auth: AuthService, game: GameService, trustProxy: Boolean) {
    val log = LoggerFactory.getLogger("Api")

    // За прокси Render настоящий IP клиента приходит в X-Forwarded-For
    if (trustProxy) install(XForwardedHeaders)

    install(ContentNegotiation) { json(ApiJson) }

    // В логах только метод, путь и статус — без тел запросов (там пароли)
    install(CallLogging) {
        level = Level.INFO
        format { call -> "${call.request.httpMethod.value} ${call.request.path()} -> ${call.response.status()?.value}" }
    }

    install(RateLimit) {
        // Вход/регистрация: не больше 20 попыток в минуту с одного IP (вдобавок к блокировке по почте)
        register(AUTH_LIMIT) {
            rateLimiter(limit = 20, refillPeriod = 1.minutes)
            requestKey { it.request.origin.remoteAddress }
        }
        // Остальное API: 600 запросов в минуту с IP (тик раз в 10 секунд + действия — с большим запасом)
        register(API_LIMIT) {
            rateLimiter(limit = 600, refillPeriod = 1.minutes)
            requestKey { it.request.origin.remoteAddress }
        }
    }

    install(Authentication) {
        bearer("session") {
            authenticate { credential -> auth.authenticate(credential.token) }
        }
    }

    install(StatusPages) {
        exception<ApiException> { call, e ->
            call.respond(e.status, ApiError(e.code, e.retryAfterSeconds))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ApiError(ErrorCode.BAD_REQUEST))
        }
        exception<Throwable> { call, e ->
            log.error("Ошибка обработки ${call.request.path()}", e)
            call.respond(HttpStatusCode.InternalServerError, ApiError(ErrorCode.INTERNAL))
        }
        // 401 без тела (неверный/просроченный токен) и 429 без тела (RateLimit)
        // приложение распознаёт по самому HTTP-статусу
    }

    routing {
        // Проверка, что сервер жив (Render пингует этот путь)
        get("/health") { call.respondText("ok") }

        route("/api") {
            rateLimit(AUTH_LIMIT) {
                post("/auth/register") {
                    val r = call.receive<CredentialsRequest>()
                    call.respond(auth.register(r.email, r.password))
                }
                post("/auth/login") {
                    val r = call.receive<CredentialsRequest>()
                    call.respond(auth.login(r.email, r.password))
                }
            }

            authenticate("session") {
                rateLimit(API_LIMIT) {
                    playerRoutes(auth, game)
                    route("/admin") { adminRoutes(game) }
                }
            }
        }
    }
}

private fun Route.playerRoutes(auth: AuthService, game: GameService) {
    get("/me") { call.respond(call.user().toDto()) }

    post("/auth/logout") {
        auth.logout(call.user())
        call.respond(HttpStatusCode.NoContent)
    }

    post("/auth/password") {
        val r = call.receive<ChangePasswordRequest>()
        call.respond(ChangePasswordResponse(auth.changePassword(call.user(), r.currentPassword, r.newPassword)))
    }

    get("/state") { call.respond(game.state(call.user())) }
    post("/tick") { call.respond(game.tick(call.user())) }

    post("/characters") {
        call.respond(game.addCharacter(call.user(), call.receive<CharacterRequest>()))
    }
    put("/characters/{id}") {
        call.respond(game.updateCharacter(call.user(), call.idParam(), call.receive<CharacterRequest>()))
    }
    delete("/characters/{id}") {
        call.respond(game.deleteCharacter(call.user(), call.idParam()))
    }
    post("/characters/{id}/action") {
        val (result, state) = game.performAction(call.user(), call.idParam(), call.receive<ActionRequest>().action)
        call.respond(ActionResponse(result, state))
    }

    // Миниигра «Смена на АЭС»
    post("/characters/{id}/shift/start") {
        call.respond(game.startShift(call.user(), call.idParam()))
    }
    post("/shift/finish") {
        val r = call.receive<ShiftFinishRequest>()
        call.respond(game.finishShift(call.user(), r.shiftId, r.taps))
    }

    post("/bank") {
        val r = call.receive<BankRequest>()
        val (result, state) = game.bank(call.user(), r.operation, r.amount)
        call.respond(BankResponse(result, state))
    }

    post("/casino/spin") {
        call.respond(game.spin(call.user(), call.receive<SpinRequest>().bet))
    }
}

// Функции админа — только для администратора, уже сменившего стартовый пароль
private fun Route.adminRoutes(game: GameService) {
    get("/players") {
        call.admin()
        call.respond(game.players())
    }
    post("/players/{id}/casino") {
        val admin = call.admin()
        game.setCasinoAccess(admin, call.idParam(), call.receive<CasinoAccessRequest>().access)
        call.respond(HttpStatusCode.NoContent)
    }
    post("/players/{id}/grant") {
        val admin = call.admin()
        game.grantMoney(admin, call.idParam(), call.receive<GrantRequest>().amount)
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun ApplicationCall.user(): SessionUser =
    principal<SessionUser>() ?: throw ApiException(HttpStatusCode.Unauthorized, ErrorCode.UNAUTHORIZED)

private fun ApplicationCall.admin(): SessionUser {
    val user = user()
    if (!user.isAdmin) throw ApiException(HttpStatusCode.Forbidden, ErrorCode.FORBIDDEN)
    if (user.mustChangePassword) throw ApiException(HttpStatusCode.Forbidden, ErrorCode.PASSWORD_CHANGE_REQUIRED)
    return user
}

private fun ApplicationCall.idParam(): Long =
    parameters["id"]?.toLongOrNull() ?: throw ApiException(HttpStatusCode.BadRequest, ErrorCode.BAD_REQUEST)
