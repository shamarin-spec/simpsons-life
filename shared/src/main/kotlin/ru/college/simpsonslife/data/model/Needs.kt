package ru.college.simpsonslife.data.model

import ru.college.simpsonslife.api.CharacterDto

// Ниже этого значения потребность считается критической (граница красного цвета шкалы)
const val CRITICAL_NEED = 30

// Настроение — среднее по четырём потребностям. Подпись задаётся в приложении.
enum class Mood(val emoji: String) {
    GREAT("😄"),
    OK("🙂"),
    BAD("😟"),
    AWFUL("😫");

    companion object {
        fun from(value: Int): Mood = when {
            value >= 70 -> GREAT
            value >= 45 -> OK
            value >= 25 -> BAD
            else -> AWFUL
        }
    }
}

enum class Need { HUNGER, ENERGY, HYGIENE, JOY }

val CharacterDto.moodValue: Int
    get() = (hunger + energy + joy + hygiene) / 4

val CharacterDto.mood: Mood
    get() = Mood.from(moodValue)

// Самая «горящая» потребность (или null, если всё в порядке)
val CharacterDto.urgentNeed: Need?
    get() {
        val needs = listOf(
            hunger to Need.HUNGER,
            energy to Need.ENERGY,
            hygiene to Need.HYGIENE,
            joy to Need.JOY
        )
        val lowest = needs.minBy { it.first }
        return if (lowest.first < CRITICAL_NEED) lowest.second else null
    }

fun clampNeed(value: Int): Int = value.coerceIn(0, 100)
