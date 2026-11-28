package ru.college.simpsonslife.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ru.college.simpsonslife.R
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.title

// «Папа · 40 лет», «Малыш · 1 год», «Сын · 3 года» — склонение через plurals
@Composable
fun roleAndAgeText(role: Role, age: Int): String =
    stringResource(
        R.string.age_format,
        stringResource(role.title),
        pluralStringResource(R.plurals.age_years, age, age)
    )
