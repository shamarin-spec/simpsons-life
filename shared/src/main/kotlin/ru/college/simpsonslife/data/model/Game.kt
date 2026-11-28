package ru.college.simpsonslife.data.model

// Общие константы игры и учётных записей (одинаковые на сервере и в приложении)

const val TICK_MS = 10_000L          // 1 игровой час = 10 секунд реального времени
const val HUNGER_PER_HOUR = 2        // сколько сытости теряется за игровой час
const val OTHER_PER_HOUR = 1         // и остальных потребностей

const val START_MONEY = 300
const val START_HOUR = 8

const val MIN_PASSWORD_LENGTH = 6      // при регистрации
const val MIN_NEW_PASSWORD_LENGTH = 8  // при смене пароля
const val MAX_EMAIL_LENGTH = 254
const val MAX_PASSWORD_LENGTH = 128    // ограничение сверху: PBKDF2 от огромной строки — нагрузка на сервер
const val MAX_NAME_LENGTH = 40
const val MAX_AGE = 120
const val MAX_CHARACTERS = 20          // жителей в одной семье

val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

enum class CredentialsError { EMPTY, BAD_EMAIL, SHORT_PASSWORD, TOO_LONG }

// Проверка почты и пароля: в приложении — до отправки, на сервере — обязательно повторно
fun validateCredentials(email: String, password: String): CredentialsError? = when {
    email.isBlank() || password.isBlank() -> CredentialsError.EMPTY
    email.length > MAX_EMAIL_LENGTH || password.length > MAX_PASSWORD_LENGTH -> CredentialsError.TOO_LONG
    !EMAIL_REGEX.matches(email) -> CredentialsError.BAD_EMAIL
    password.length < MIN_PASSWORD_LENGTH -> CredentialsError.SHORT_PASSWORD
    else -> null
}

fun isValidCharacter(name: String, age: Int): Boolean =
    name.isNotBlank() && name.trim().length <= MAX_NAME_LENGTH && age in 0..MAX_AGE
