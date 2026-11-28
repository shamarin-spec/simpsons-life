package ru.college.simpsonslife.data.model

// Миниигра «Смена на АЭС: охлаждение реактора».
// Поле — 3×3 топливных стержня. Каждый раунд один стержень перегревается (его выбирает сервер),
// Гомер должен нажать на него, пока раунд не кончился. Сервер сверяет нажатия со своим списком
// и сам считает зарплату: обычная ставка смены + премия за каждый охлаждённый стержень.

const val PLANT_RODS = 9
const val PLANT_ROUNDS = 12
const val PLANT_ROUND_MS = 1_100L

// Быстрее этого смену не сыграть: защита от «мгновенной» отправки результата
const val PLANT_MIN_DURATION_MS = PLANT_ROUNDS * PLANT_ROUND_MS * 3 / 4

// Смена, которую начали и не закончили, сгорает
const val PLANT_SHIFT_TTL_MS = 5 * 60_000L

const val PLANT_BONUS_PER_ROD = 5

// Охладил слишком мало — мистер Бёрнс платит половину ставки
const val PLANT_MIN_GOOD_HITS = 4

// Сколько стержней охлаждено: совпадение нажатия с перегретым стержнем в том же раунде
fun plantHits(targets: List<Int>, taps: List<Int?>): Int =
    targets.indices.count { i -> taps.getOrNull(i) == targets[i] }

// Зарплата за смену по числу охлаждённых стержней
fun plantPay(hits: Int): Int {
    val h = hits.coerceIn(0, PLANT_ROUNDS)
    return if (h < PLANT_MIN_GOOD_HITS) SimAction.WORK.income / 2
    else SimAction.WORK.income + h * PLANT_BONUS_PER_ROD
}

// Итог отправки результата смены
enum class ShiftResult {
    SUCCESS, NOT_FOUND, NOT_ALLOWED, TOO_TIRED, INVALID
}
