package ru.college.simpsonslife.data.model

// Действия, которые можно поручить жителю. Правила проверяет и применяет сервер.
// Числа — изменение потребностей, деньги и сколько игровых часов занимает действие.
// Названия и сообщения (строковые ресурсы) задаются в приложении.
enum class SimAction(
    val emoji: String,
    val hunger: Int = 0,
    val energy: Int = 0,
    val joy: Int = 0,
    val hygiene: Int = 0,
    val skill: Int = 0,
    val cost: Int = 0,
    val income: Int = 0,
    val hours: Int = 1,
    val requiredEnergy: Int = 0,
    val minAge: Int = 0,
    val maxAge: Int = 200
) {
    EAT("🍩", hunger = 40, hygiene = -5, cost = 10, hours = 1),
    SLEEP("😴", hunger = -10, energy = 60, hours = 4),
    TV("📺", hunger = -5, energy = -5, joy = 30, hours = 2, minAge = 3),
    SHOWER("🛁", joy = -5, hygiene = 50, hours = 1),
    PLAY("🧸", hunger = -5, energy = -10, joy = 25, hygiene = -10, hours = 1, maxAge = 12),
    WORK(
        "☢️",
        hunger = -20, energy = -30, joy = -20, hygiene = -15, skill = 5,
        income = 80, hours = 8, requiredEnergy = 30, minAge = 18
    ),
    SCHOOL(
        "📚",
        hunger = -15, energy = -20, joy = -15, skill = 8,
        hours = 6, requiredEnergy = 20, minAge = 6, maxAge = 17
    );

    fun isAvailableFor(age: Int): Boolean = age in minAge..maxAge
}

// Результат попытки выполнить действие
enum class ActionResult {
    SUCCESS, NOT_ENOUGH_MONEY, TOO_TIRED, NOT_ALLOWED, NOT_FOUND
}
