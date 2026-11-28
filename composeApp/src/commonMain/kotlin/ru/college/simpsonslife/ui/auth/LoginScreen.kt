package ru.college.simpsonslife.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.SimpsonsYellow
import ru.college.simpsonslife.ui.theme.SkyBlue
import ru.college.simpsonslife.ui.theme.SkyBlueLight
import ru.college.simpsonslife.ui.theme.White

// Экран авторизации: вход и регистрация с валидацией
@Composable
fun LoginScreen(onLoginSuccess: (isAdmin: Boolean) -> Unit) {
    val viewModel = appViewModel { AuthViewModel(it.authRepository, it.serverSettings) }
    var showServerDialog by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(SkyBlue, SkyBlueLight)))
    ) {
        Clouds()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Text(text = stringResource(Res.string.login_logo), fontSize = 64.sp)
            LogoTitle()
            Text(
                text = stringResource(Res.string.login_subtitle),
                style = MaterialTheme.typography.titleMedium,
                color = DeepBlue,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            AuthForm(viewModel = viewModel, onLoginSuccess = onLoginSuccess)
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(Res.string.student_caption),
                style = MaterialTheme.typography.labelMedium,
                color = DeepBlue
            )
            // Адрес игрового сервера (по умолчанию — из сборки)
            TextButton(onClick = { showServerDialog = true }) {
                Text(
                    text = stringResource(Res.string.server_button, viewModel.serverUrl.substringAfter("://")),
                    style = MaterialTheme.typography.labelMedium,
                    color = DeepBlue
                )
            }
        }
    }

    if (showServerDialog) {
        ServerDialog(
            current = viewModel.serverUrl,
            onDismiss = { showServerDialog = false },
            onSave = { url -> viewModel.changeServer(url).also { if (it) showServerDialog = false } }
        )
    }
}

// Смена адреса сервера. onSave возвращает false, если адрес не подходит.
@Composable
private fun ServerDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Boolean) {
    var url by rememberSaveable { mutableStateOf(current) }
    var error by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.server_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.server_hint), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; error = false },
                    label = { Text(stringResource(Res.string.field_server_url)) },
                    isError = error,
                    supportingText = if (error) {
                        { Text(stringResource(Res.string.error_server_url)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { error = !onSave(url) }) { Text(stringResource(Res.string.btn_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.btn_cancel)) }
        }
    )
}

// Крупный жёлтый заголовок с «мультяшной» тенью
@Composable
private fun LogoTitle() {
    Text(
        text = stringResource(Res.string.login_title),
        style = MaterialTheme.typography.headlineLarge.copy(
            color = SimpsonsYellow,
            shadow = Shadow(color = DeepBlue, offset = Offset(5f, 5f), blurRadius = 0f)
        )
    )
}

@Composable
private fun AuthForm(viewModel: AuthViewModel, onLoginSuccess: (isAdmin: Boolean) -> Unit) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val error = viewModel.errorRes

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(if (viewModel.isRegisterMode) Res.string.register_header else Res.string.login_header),
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = viewModel.email,
                onValueChange = viewModel::onEmailChange,
                label = { Text(stringResource(Res.string.field_email)) },
                singleLine = true,
                isError = error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = viewModel.password,
                onValueChange = viewModel::onPasswordChange,
                label = { Text(stringResource(Res.string.field_password)) },
                singleLine = true,
                isError = error != null,
                // Маскирование пароля точками
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { viewModel.submit(onLoginSuccess) }),
                trailingIcon = {
                    TextButton(onClick = { passwordVisible = !passwordVisible }) {
                        Text(if (passwordVisible) "🙈" else "👁")
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (error != null) {
                Text(
                    text = if (error == Res.string.error_locked) stringResource(error, viewModel.lockSeconds) else stringResource(error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = { viewModel.submit(onLoginSuccess) },
                enabled = !viewModel.isLoading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (viewModel.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = White, strokeWidth = 2.dp)
                } else {
                    Text(stringResource(if (viewModel.isRegisterMode) Res.string.btn_register else Res.string.btn_login))
                }
            }

            TextButton(onClick = viewModel::toggleMode, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(if (viewModel.isRegisterMode) Res.string.switch_to_login else Res.string.switch_to_register))
            }
        }
    }
}

// Декоративные облака на фоне неба
@Composable
private fun BoxScope.Clouds() {
    Cloud(Modifier.align(Alignment.TopStart).offset(x = (-30).dp, y = 70.dp), width = 160)
    Cloud(Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = 150.dp), width = 190)
    Cloud(Modifier.align(Alignment.BottomStart).offset(x = 20.dp, y = (-90).dp), width = 140)
}

@Composable
private fun Cloud(modifier: Modifier, width: Int) {
    Box(
        modifier = modifier
            .size(width = width.dp, height = (width * 0.38f).dp)
            .background(White.copy(alpha = 0.75f), RoundedCornerShape(50))
    )
}
