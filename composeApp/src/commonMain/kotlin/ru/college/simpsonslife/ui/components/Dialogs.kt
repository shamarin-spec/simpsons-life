package ru.college.simpsonslife.ui.components

import org.jetbrains.compose.resources.StringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.data.model.MAX_OPERATION
import ru.college.simpsonslife.data.model.QUICK_AMOUNTS
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.isValidAmount
import ru.college.simpsonslife.data.model.title

// Диалог добавления/редактирования жителя с валидацией полей
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CharacterFormDialog(
    title: StringResource,
    initialName: String,
    initialAge: Int?,
    initialRole: Role,
    onDismiss: () -> Unit,
    onConfirm: (name: String, age: Int, role: Role) -> Unit
) {
    // rememberSaveable — введённые значения не пропадут при повороте экрана
    var name by rememberSaveable { mutableStateOf(initialName) }
    var ageText by rememberSaveable { mutableStateOf(initialAge?.toString() ?: "") }
    var roleName by rememberSaveable { mutableStateOf(initialRole.name) }
    var nameError by rememberSaveable { mutableStateOf(false) }
    var ageError by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            // Прокрутка нужна в альбомной ориентации, где диалог не помещается по высоте
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; nameError = false },
                    label = { Text(stringResource(Res.string.field_name)) },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(Res.string.error_name)) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { input -> ageText = input.filter { it.isDigit() }.take(3); ageError = false },
                    label = { Text(stringResource(Res.string.field_age)) },
                    isError = ageError,
                    supportingText = if (ageError) {
                        { Text(stringResource(Res.string.error_age)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(Res.string.field_role), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Role.entries.forEach { role ->
                        FilterChip(
                            selected = roleName == role.name,
                            onClick = { roleName = role.name },
                            label = { Text("${role.emoji} ${stringResource(role.title)}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val age = ageText.toIntOrNull()
                nameError = name.isBlank()
                ageError = age == null || age !in 0..120
                if (!nameError && !ageError && age != null) {
                    onConfirm(name.trim(), age, Role.fromName(roleName))
                }
            }) { Text(stringResource(Res.string.btn_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.btn_cancel)) }
        }
    )
}

// Универсальный диалог подтверждения (удаление, выход)
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.btn_cancel)) }
        }
    )
}

// Диалог ввода суммы (выдача денег админом). Быстрые кнопки подставляют сумму в поле.
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AmountDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var amountText by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input -> amountText = input.filter { it.isDigit() }.take(7); error = false },
                    label = { Text(stringResource(Res.string.field_amount)) },
                    isError = error,
                    supportingText = if (error) {
                        { Text(stringResource(Res.string.error_amount, MAX_OPERATION)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (QUICK_AMOUNTS + 1_000).forEach { value ->
                        FilterChip(
                            selected = amountText == value.toString(),
                            onClick = { amountText = value.toString(); error = false },
                            label = { Text(stringResource(Res.string.casino_bet_value, value)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = amountText.toIntOrNull()
                if (amount != null && isValidAmount(amount)) onConfirm(amount) else error = true
            }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.btn_cancel)) }
        }
    )
}

// Смена пароля: текущий + новый дважды. forced = true — окно нельзя закрыть (стартовый пароль админа).
// errorText — ошибка от репозитория (неверный текущий пароль и т.п.)
@Composable
fun ChangePasswordDialog(
    forced: Boolean,
    minLength: Int,
    errorText: String?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (current: String, new: String) -> Unit
) {
    // remember, а не rememberSaveable: пароли не должны попадать в сохранённое состояние Activity
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<StringResource?>(null) }

    AlertDialog(
        onDismissRequest = { if (!forced) onDismiss() },
        title = { Text(stringResource(Res.string.password_change_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (forced) Text(stringResource(Res.string.password_change_forced))
                PasswordField(current, { current = it; localError = null }, Res.string.field_current_password)
                PasswordField(new, { new = it; localError = null }, Res.string.field_new_password)
                PasswordField(repeat, { repeat = it; localError = null }, Res.string.field_repeat_password)
                val shown = localError?.let { stringResource(it, minLength) } ?: errorText
                if (shown != null) {
                    Text(shown, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isBusy, onClick = {
                localError = when {
                    new.length < minLength -> Res.string.error_new_password_short
                    new != repeat -> Res.string.error_passwords_differ
                    else -> null
                }
                if (localError == null) onConfirm(current, new)
            }) { Text(stringResource(Res.string.btn_save)) }
        },
        dismissButton = if (forced) null else {
            { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.btn_cancel)) } }
        }
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: StringResource) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth()
    )
}

// Модальное окно с информацией о студенте
@Composable
fun StudentDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.student_title)) },
        text = { Text(stringResource(Res.string.student_info)) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.btn_ok)) }
        }
    )
}
