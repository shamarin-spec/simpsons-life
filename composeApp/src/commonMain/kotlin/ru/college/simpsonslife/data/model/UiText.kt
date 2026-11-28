package ru.college.simpsonslife.data.model

import org.jetbrains.compose.resources.StringResource
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.CharacterDto

// Подписи к правилам игры из модуля shared (там нет Android-ресурсов, поэтому строки — здесь)


val Role.title: StringResource
    get() = when (this) {
        Role.FATHER -> Res.string.role_father
        Role.MOTHER -> Res.string.role_mother
        Role.SON -> Res.string.role_son
        Role.DAUGHTER -> Res.string.role_daughter
        Role.BABY -> Res.string.role_baby
        Role.GRANDPA -> Res.string.role_grandpa
        Role.OTHER -> Res.string.role_other
    }


val Mood.title: StringResource
    get() = when (this) {
        Mood.GREAT -> Res.string.mood_great
        Mood.OK -> Res.string.mood_ok
        Mood.BAD -> Res.string.mood_bad
        Mood.AWFUL -> Res.string.mood_awful
    }


val SimAction.title: StringResource
    get() = when (this) {
        SimAction.EAT -> Res.string.action_eat
        SimAction.SLEEP -> Res.string.action_sleep
        SimAction.TV -> Res.string.action_tv
        SimAction.SHOWER -> Res.string.action_shower
        SimAction.PLAY -> Res.string.action_play
        SimAction.WORK -> Res.string.action_work
        SimAction.SCHOOL -> Res.string.action_school
        SimAction.COOK -> Res.string.action_cook
        SimAction.HAIR -> Res.string.action_hair
        SimAction.CLEAN -> Res.string.action_clean
        SimAction.BOWLING -> Res.string.action_bowling
        SimAction.SKATE -> Res.string.action_skate
        SimAction.PRANK -> Res.string.action_prank
        SimAction.LEMONADE -> Res.string.action_lemonade
        SimAction.HOMEWORK -> Res.string.action_homework
        SimAction.SAX -> Res.string.action_sax
        SimAction.BOOK -> Res.string.action_book
        SimAction.PACIFIER -> Res.string.action_pacifier
        SimAction.STORY -> Res.string.action_story
    }


val SimAction.resultMessage: StringResource
    get() = when (this) {
        SimAction.EAT -> Res.string.result_eat
        SimAction.SLEEP -> Res.string.result_sleep
        SimAction.TV -> Res.string.result_tv
        SimAction.SHOWER -> Res.string.result_shower
        SimAction.PLAY -> Res.string.result_play
        SimAction.WORK -> Res.string.result_work
        SimAction.SCHOOL -> Res.string.result_school
        SimAction.COOK -> Res.string.result_cook
        SimAction.HAIR -> Res.string.result_hair
        SimAction.CLEAN -> Res.string.result_clean
        SimAction.BOWLING -> Res.string.result_bowling
        SimAction.SKATE -> Res.string.result_skate
        SimAction.PRANK -> Res.string.result_prank
        SimAction.LEMONADE -> Res.string.result_lemonade
        SimAction.HOMEWORK -> Res.string.result_homework
        SimAction.SAX -> Res.string.result_sax
        SimAction.BOOK -> Res.string.result_book
        SimAction.PACIFIER -> Res.string.result_pacifier
        SimAction.STORY -> Res.string.result_story
    }

// Текст предупреждения о самой «горящей» потребности (или null)

val CharacterDto.urgentWarning: StringResource?
    get() = when (urgentNeed) {
        Need.HUNGER -> Res.string.warning_hunger
        Need.ENERGY -> Res.string.warning_energy
        Need.HYGIENE -> Res.string.warning_hygiene
        Need.JOY -> Res.string.warning_joy
        null -> null
    }
