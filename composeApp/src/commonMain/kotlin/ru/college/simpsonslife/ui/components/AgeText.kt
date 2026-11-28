package ru.college.simpsonslife.ui.components

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.title

// «Папа · 40 лет», «Малыш · 1 год», «Сын · 3 года» — склонение через plurals
@Composable
fun roleAndAgeText(role: Role, age: Int): String =
    stringResource(
        Res.string.age_format,
        stringResource(role.title),
        pluralStringResource(Res.plurals.age_years, age, age)
    )
