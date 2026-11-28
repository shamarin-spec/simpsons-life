package ru.college.simpsonslife.ui.start

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.data.repository.AuthRepository
import ru.college.simpsonslife.data.repository.RestoreOutcome
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.SkyBlueLight

// Проверка сохранённой сессии на сервере. Бесплатный сервер может «просыпаться» до минуты —
// поэтому показываем экран ожидания, а не замираем.
class StartViewModel(private val authRepository: AuthRepository) : ViewModel() {

    var outcome by mutableStateOf<RestoreOutcome?>(null)
        private set

    init {
        retry()
    }

    fun retry() {
        outcome = null
        viewModelScope.launch { outcome = authRepository.restore() }
    }

    fun logout() = authRepository.logout()
}

@Composable
fun StartScreen(onLoggedIn: (isAdmin: Boolean) -> Unit, onLoggedOut: () -> Unit) {
    val viewModel = appViewModel { StartViewModel(it.authRepository) }
    val outcome = viewModel.outcome

    LaunchedEffect(outcome) {
        when (outcome) {
            is RestoreOutcome.LoggedIn -> onLoggedIn(outcome.user.isAdmin)
            RestoreOutcome.LoggedOut -> onLoggedOut()
            else -> Unit
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkyBlueLight)
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(Res.string.login_logo), fontSize = 64.sp)
        if (outcome == RestoreOutcome.Network) {
            Text(
                stringResource(Res.string.error_network),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.error
            )
            Button(onClick = viewModel::retry) { Text(stringResource(Res.string.btn_retry)) }
            TextButton(onClick = {
                viewModel.logout()
                onLoggedOut()
            }) { Text(stringResource(Res.string.btn_logout)) }
        } else {
            CircularProgressIndicator(color = DeepBlue)
            Text(
                stringResource(Res.string.start_connecting),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = DeepBlue
            )
        }
    }
}
