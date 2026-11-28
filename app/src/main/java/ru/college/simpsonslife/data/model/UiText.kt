package ru.college.simpsonslife.data.model

import androidx.annotation.StringRes
import ru.college.simpsonslife.R
import ru.college.simpsonslife.api.CharacterDto

// Подписи к правилам игры из модуля shared (там нет Android-ресурсов, поэтому строки — здесь)

@get:StringRes
val Role.title: Int
    get() = when (this) {
        Role.FATHER -> R.string.role_father
        Role.MOTHER -> R.string.role_mother
        Role.SON -> R.string.role_son
        Role.DAUGHTER -> R.string.role_daughter
        Role.BABY -> R.string.role_baby
        Role.GRANDPA -> R.string.role_grandpa
        Role.OTHER -> R.string.role_other
    }

@get:StringRes
val Mood.title: Int
    get() = when (this) {
        Mood.GREAT -> R.string.mood_great
        Mood.OK -> R.string.mood_ok
        Mood.BAD -> R.string.mood_bad
        Mood.AWFUL -> R.string.mood_awful
    }

@get:StringRes
val SimAction.title: Int
    get() = when (this) {
        SimAction.EAT -> R.string.action_eat
        SimAction.SLEEP -> R.string.action_sleep
        SimAction.TV -> R.string.action_tv
        SimAction.SHOWER -> R.string.action_shower
        SimAction.PLAY -> R.string.action_play
        SimAction.WORK -> R.string.action_work
        SimAction.SCHOOL -> R.string.action_school
    }

@get:StringRes
val SimAction.resultMessage: Int
    get() = when (this) {
        SimAction.EAT -> R.string.result_eat
        SimAction.SLEEP -> R.string.result_sleep
        SimAction.TV -> R.string.result_tv
        SimAction.SHOWER -> R.string.result_shower
        SimAction.PLAY -> R.string.result_play
        SimAction.WORK -> R.string.result_work
        SimAction.SCHOOL -> R.string.result_school
    }

// Текст предупреждения о самой «горящей» потребности (или null)
@get:StringRes
val CharacterDto.urgentWarning: Int?
    get() = when (urgentNeed) {
        Need.HUNGER -> R.string.warning_hunger
        Need.ENERGY -> R.string.warning_energy
        Need.HYGIENE -> R.string.warning_hygiene
        Need.JOY -> R.string.warning_joy
        null -> null
    }
