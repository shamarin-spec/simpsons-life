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
    val maxAge: Int = 200,
    val roles: Set<Role> = emptySet() // пусто — подходит любой роли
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
    ),

    // --- Занятия по ролям и возрасту ---

    // Мама: ужин дешевле пончиков и сытнее, причёска, уборка
    COOK("🍲", hunger = 45, joy = 10, hygiene = -5, cost = 15, hours = 2, requiredEnergy = 15, minAge = 14, roles = setOf(Role.MOTHER)),
    HAIR("💇", joy = 25, hygiene = 15, cost = 5, hours = 1, minAge = 14, roles = setOf(Role.MOTHER)),
    CLEAN("🧹", hunger = -5, energy = -15, joy = -5, hygiene = 25, skill = 2, hours = 2, requiredEnergy = 15, minAge = 8),

    // Взрослые: боулинг с друзьями
    BOWLING("🎳", hunger = -10, energy = -10, joy = 40, cost = 20, hours = 2, requiredEnergy = 10, minAge = 18),

    // Сын: скейт и розыгрыш по телефону
    SKATE("🛹", hunger = -10, energy = -15, joy = 35, hygiene = -15, hours = 1, requiredEnergy = 15, minAge = 6, maxAge = 17, roles = setOf(Role.SON)),
    PRANK("📞", joy = 30, skill = 1, hours = 1, minAge = 6, maxAge = 17, roles = setOf(Role.SON)),

    // Дети: лимонад на продажу — первые свои деньги
    LEMONADE("🍋", hunger = -5, energy = -15, joy = 10, cost = 5, income = 25, hours = 3, requiredEnergy = 20, minAge = 6, maxAge = 13),
    HOMEWORK("📝", energy = -10, joy = -10, skill = 7, hours = 2, requiredEnergy = 10, minAge = 6, maxAge = 17),

    // Дочь: саксофон; книги — всем, кто умеет читать
    SAX("🎷", energy = -10, joy = 20, skill = 6, hours = 1, requiredEnergy = 10, minAge = 6, roles = setOf(Role.DAUGHTER)),
    BOOK("📖", energy = -5, joy = 10, skill = 4, hours = 1, minAge = 5),

    // Малыш: соска
    PACIFIER("🍼", hunger = 10, joy = 25, hours = 1, maxAge = 3),

    // Дедушка: долгая история «как было в наше время»
    STORY("🗣️", energy = -5, joy = 25, hours = 1, minAge = 60);

    // Подходит ли действие жителю: возраст и (если задано) роль. Проверяется и на сервере, и в приложении
    fun isAvailableFor(age: Int, role: Role): Boolean =
        age in minAge..maxAge && (roles.isEmpty() || role in roles)
}

// Результат попытки выполнить действие
enum class ActionResult {
    SUCCESS, NOT_ENOUGH_MONEY, TOO_TIRED, NOT_ALLOWED, NOT_FOUND
}
