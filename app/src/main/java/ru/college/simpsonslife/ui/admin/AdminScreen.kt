package ru.college.simpsonslife.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.college.simpsonslife.R
import ru.college.simpsonslife.api.PlayerDto
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.data.model.MIN_NEW_PASSWORD_LENGTH
import ru.college.simpsonslife.data.repository.GrantOutcome
import ru.college.simpsonslife.data.repository.PasswordChangeStatus
import ru.college.simpsonslife.ui.components.AmountDialog
import ru.college.simpsonslife.ui.components.ChangePasswordDialog
import ru.college.simpsonslife.ui.components.ConfirmDialog
import ru.college.simpsonslife.ui.theme.Cream
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.NeedGood
import ru.college.simpsonslife.ui.theme.SimpsonsYellow
import ru.college.simpsonslife.ui.theme.SkyBlueLight
import ru.college.simpsonslife.ui.theme.TextDark
import ru.college.simpsonslife.ui.theme.White

// Панель администратора: список игроков, доступ к казино и выдача денег
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(onLogout: () -> Unit) {
    val viewModel = appViewModel { AdminViewModel(it.authRepository) }
    val players by viewModel.players.collectAsState()
    val mustChangePassword by viewModel.mustChangePassword.collectAsState()
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var showPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var grantTarget by remember { mutableStateOf<PlayerDto?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Сообщение о результате выдачи денег
    LaunchedEffect(viewModel.lastGrant) {
        val grant = viewModel.lastGrant ?: return@LaunchedEffect
        val message = when (grant.outcome) {
            GrantOutcome.SUCCESS -> context.getString(R.string.admin_grant_done, grant.amount, grant.email)
            GrantOutcome.LIMIT -> context.getString(R.string.admin_grant_limit)
            GrantOutcome.NETWORK -> context.getString(R.string.error_network)
            GrantOutcome.NOT_FOUND, GrantOutcome.ERROR -> context.getString(R.string.admin_grant_failed)
        }
        // Сначала показываем, потом сбрасываем: смена ключа раньше времени отменила бы показ
        snackbarHostState.showSnackbar(message)
        viewModel.consumeGrantResult()
    }

    // Пароль успешно сменён — закрываем окно и сообщаем
    LaunchedEffect(viewModel.passwordStatus) {
        if (viewModel.passwordStatus == PasswordChangeStatus.SUCCESS) {
            showPasswordDialog = false
            viewModel.consumePasswordStatus()
            snackbarHostState.showSnackbar(context.getString(R.string.password_changed))
        }
    }

    Scaffold(
        containerColor = Cream,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.admin_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SkyBlueLight),
                actions = {
                    IconButton(onClick = { showPasswordDialog = true }) {
                        Icon(Icons.Default.Lock, contentDescription = stringResource(R.string.password_change_title))
                    }
                    IconButton(onClick = { showLogoutDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = stringResource(R.string.cd_logout))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.admin_badge) + " · " + stringResource(R.string.admin_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (viewModel.networkError) {
                item {
                    Text(stringResource(R.string.error_network), color = MaterialTheme.colorScheme.error)
                }
            }
            if (players.isEmpty() && mustChangePassword == false) {
                item {
                    Text(
                        text = stringResource(R.string.admin_players_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    )
                }
            }
            // Пока стартовый пароль не сменён, список игроков не показываем
            if (mustChangePassword != false) return@LazyColumn
            items(players, key = { it.id }) { player ->
                PlayerCard(
                    player = player,
                    onAccessChange = { viewModel.setCasinoAccess(player.id, it) },
                    onGrantMoney = { grantTarget = player }
                )
            }
        }
    }

    if (mustChangePassword == true || showPasswordDialog) {
        val status = viewModel.passwordStatus
        ChangePasswordDialog(
            forced = mustChangePassword == true,
            minLength = MIN_NEW_PASSWORD_LENGTH,
            errorText = when (status) {
                PasswordChangeStatus.WRONG_CURRENT -> stringResource(R.string.error_current_password)
                PasswordChangeStatus.SAME_AS_OLD -> stringResource(R.string.error_password_same)
                PasswordChangeStatus.TOO_SHORT ->
                    stringResource(R.string.error_new_password_short, MIN_NEW_PASSWORD_LENGTH)
                PasswordChangeStatus.NETWORK -> stringResource(R.string.error_network)
                PasswordChangeStatus.ERROR -> stringResource(R.string.error_server)
                PasswordChangeStatus.SUCCESS, null -> null
            },
            isBusy = viewModel.isChangingPassword,
            onDismiss = {
                showPasswordDialog = false
                viewModel.consumePasswordStatus()
            },
            onConfirm = { current, new -> viewModel.changePassword(current, new) }
        )
    }

    grantTarget?.let { player ->
        AmountDialog(
            title = stringResource(R.string.admin_grant_title),
            text = stringResource(R.string.admin_grant_text, player.email),
            confirmLabel = stringResource(R.string.admin_grant_confirm),
            onDismiss = { grantTarget = null },
            onConfirm = { amount ->
                viewModel.grantMoney(player, amount)
                grantTarget = null
            }
        )
    }

    if (showLogoutDialog) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_logout_title),
            text = stringResource(R.string.admin_logout_text),
            confirmLabel = stringResource(R.string.btn_logout),
            onDismiss = { showLogoutDialog = false },
            onConfirm = {
                showLogoutDialog = false
                viewModel.logout()
                onLogout()
            }
        )
    }
}

@Composable
private fun PlayerCard(player: PlayerDto, onAccessChange: (Boolean) -> Unit, onGrantMoney: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = player.email,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.admin_player_info,
                            player.members,
                            player.money?.let { stringResource(R.string.casino_bet_value, it) }
                                ?: stringResource(R.string.admin_no_family)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (player.money != null) {
                        Text(
                            text = stringResource(R.string.admin_player_bank, player.deposit ?: 0, player.loan ?: 0),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = stringResource(if (player.casinoAccess) R.string.admin_verified else R.string.admin_not_verified),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (player.casinoAccess) NeedGood else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.admin_casino_switch), style = MaterialTheme.typography.labelMedium)
                    Switch(
                        checked = player.casinoAccess,
                        onCheckedChange = onAccessChange,
                        colors = SwitchDefaults.colors(checkedTrackColor = DeepBlue)
                    )
                }
            }
            // Выдать деньги можно только игроку, у которого есть семья
            if (player.money != null) {
                FilledTonalButton(
                    onClick = onGrantMoney,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = SimpsonsYellow, contentColor = TextDark),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.admin_grant_button))
                }
            }
        }
    }
}
