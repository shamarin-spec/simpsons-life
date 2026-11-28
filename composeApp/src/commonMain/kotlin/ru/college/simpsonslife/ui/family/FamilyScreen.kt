package ru.college.simpsonslife.ui.family

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.launch
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.title
import ru.college.simpsonslife.ui.house.HouseScene
import ru.college.simpsonslife.ui.house.HouseView
import ru.college.simpsonslife.ui.theme.SimpsonsYellowLight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import org.jetbrains.compose.resources.getString
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.mood
import ru.college.simpsonslife.data.model.urgentWarning
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.ui.components.SoundToggle
import ru.college.simpsonslife.ui.components.CharacterAvatar
import ru.college.simpsonslife.ui.components.CharacterFormDialog
import ru.college.simpsonslife.ui.components.ConfirmDialog
import ru.college.simpsonslife.ui.components.MiniNeedBar
import ru.college.simpsonslife.ui.components.NeedIcons
import ru.college.simpsonslife.ui.components.StudentDialog
import ru.college.simpsonslife.ui.components.roleAndAgeText
import ru.college.simpsonslife.ui.theme.Cream
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.DonutPink
import ru.college.simpsonslife.ui.theme.NeedBad
import ru.college.simpsonslife.ui.theme.SimpsonsYellow
import ru.college.simpsonslife.ui.theme.SkyBlueLight
import ru.college.simpsonslife.ui.theme.White

// Главный экран: дом семьи и список жителей
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyScreen(
    onOpenCharacter: (Long) -> Unit,
    onOpenCasino: () -> Unit,
    onOpenBank: () -> Unit,
    onLogout: () -> Unit,
    onOpenPlant: (Long) -> Unit = {}
) {
    val viewModel = appViewModel {
        FamilyViewModel(it.gameRepository, it.gameClock, it.authRepository, it.audio)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(getString(it)) }
    }
    val hasCasinoAccess by viewModel.hasCasinoAccess.collectAsState()
    val family by viewModel.family.collectAsState()
    val characters by viewModel.characters.collectAsState()
    val isPaused by viewModel.isPaused.collectAsState()

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showStudentDialog by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var characterToDelete by remember { mutableStateOf<CharacterDto?>(null) }

    // Дом в 2D: сцена с жителями живёт, пока открыт экран
    var showHouse by rememberSaveable { mutableStateOf(true) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = characters.firstOrNull { it.id == selectedId }
    val uiScope = rememberCoroutineScope()
    val scene = remember { HouseScene(uiScope) }
    LaunchedEffect(characters.map { it.id }) { scene.sync(characters.map { it.id }) }

    Scaffold(
        containerColor = Cream,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(family?.familyName ?: stringResource(Res.string.app_name)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SimpsonsYellow),
                actions = {
                    SoundToggle()
                    // Банк доступен всем игрокам
                    IconButton(onClick = onOpenBank) {
                        Text(stringResource(Res.string.bank_icon), style = MaterialTheme.typography.titleLarge)
                    }
                    // Кнопка казино появляется только после подтверждения администратором
                    if (hasCasinoAccess) {
                        IconButton(onClick = onOpenCasino) {
                            Text(stringResource(Res.string.casino_icon), style = MaterialTheme.typography.titleLarge)
                        }
                    }
                    IconButton(onClick = { showStudentDialog = true }) {
                        Icon(Icons.Default.Info, contentDescription = stringResource(Res.string.cd_about))
                    }
                    IconButton(onClick = { showLogoutDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = stringResource(Res.string.cd_logout))
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }, containerColor = DonutPink, contentColor = White) {
                Icon(Icons.Default.Add, contentDescription = stringResource(Res.string.cd_add_character))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                HouseholdCard(
                    family = family,
                    alerts = characters.count { it.urgentWarning != null },
                    isPaused = isPaused,
                    onTogglePause = viewModel::togglePause
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = showHouse, onClick = { showHouse = true }, label = { Text(stringResource(Res.string.view_house)) })
                    FilterChip(selected = !showHouse, onClick = { showHouse = false }, label = { Text(stringResource(Res.string.view_list)) })
                }
            }
            if (showHouse) {
                item {
                    HouseView(
                        scene = scene,
                        characters = characters,
                        selectedId = selected?.id,
                        onSelect = { selectedId = if (selectedId == it) null else it }
                    )
                }
                item {
                    val current = selected
                    if (current == null) {
                        Text(
                            text = stringResource(Res.string.house_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        SelectedResidentPanel(
                            character = current,
                            busy = scene.walkers[current.id]?.busy == true,
                            onAction = { action ->
                                val walker = scene.walkers[current.id]
                                if (walker?.busy == true) {
                                    uiScope.launch { snackbarHostState.showSnackbar(getString(Res.string.house_busy, current.name)) }
                                } else if (action == SimAction.WORK) {
                                    scene.perform(current.id, action, current.age, onArrive = { true }, onLeftHouse = { onOpenPlant(current.id) })
                                } else {
                                    scene.perform(current.id, action, current.age, onArrive = { viewModel.perform(current.id, action) })
                                }
                            },
                            onDetails = { onOpenCharacter(current.id) }
                        )
                    }
                }
                return@LazyColumn
            }
            if (characters.isEmpty()) {
                item {
                    Text(
                        text = stringResource(Res.string.family_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    )
                }
            }
            items(characters, key = { it.id }) { character ->
                CharacterCard(
                    character = character,
                    onClick = { onOpenCharacter(character.id) },
                    onDelete = { characterToDelete = character }
                )
            }
        }
    }

    if (showAddDialog) {
        CharacterFormDialog(
            title = Res.string.dialog_add_title,
            initialName = "",
            initialAge = null,
            initialRole = Role.OTHER,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, age, role ->
                viewModel.addCharacter(name, age, role)
                showAddDialog = false
            }
        )
    }

    characterToDelete?.let { character ->
        ConfirmDialog(
            title = stringResource(Res.string.dialog_delete_title),
            text = stringResource(Res.string.dialog_delete_text, character.name),
            confirmLabel = stringResource(Res.string.btn_delete),
            onDismiss = { characterToDelete = null },
            onConfirm = {
                viewModel.deleteCharacter(character)
                characterToDelete = null
            }
        )
    }

    if (showLogoutDialog) {
        ConfirmDialog(
            title = stringResource(Res.string.dialog_logout_title),
            text = stringResource(Res.string.dialog_logout_text),
            confirmLabel = stringResource(Res.string.btn_logout),
            onDismiss = { showLogoutDialog = false },
            onConfirm = {
                showLogoutDialog = false
                viewModel.logout()
                onLogout()
            }
        )
    }

    if (showStudentDialog) {
        StudentDialog(onDismiss = { showStudentDialog = false })
    }
}

// Карточка дома: день, время, бюджет и пауза
@Composable
private fun HouseholdCard(family: FamilyDto?, alerts: Int, isPaused: Boolean, onTogglePause: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SkyBlueLight)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = "🏠 " + stringResource(Res.string.household_title), style = MaterialTheme.typography.titleMedium)
            if (family != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.time_format, family.day, family.hour.toString().padStart(2, '0')),
                        style = MaterialTheme.typography.titleLarge,
                        color = DeepBlue,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(Res.string.money_format, family.money),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (family.deposit > 0 || family.loan > 0) {
                    Text(
                        text = stringResource(Res.string.household_bank, family.deposit, family.loan),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (family.loan > 0) NeedBad else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = if (alerts > 0) stringResource(Res.string.alerts_format, alerts) else stringResource(Res.string.alerts_none),
                style = MaterialTheme.typography.bodyMedium,
                color = if (alerts > 0) NeedBad else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(if (isPaused) Res.string.paused_hint else Res.string.running_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(onClick = onTogglePause) {
                    Text(stringResource(if (isPaused) Res.string.btn_resume else Res.string.btn_pause))
                }
            }
        }
    }
}

// Панель выбранного в доме жителя: потребности и его занятия
@Composable
private fun SelectedResidentPanel(character: CharacterDto, busy: Boolean, onAction: (SimAction) -> Unit, onDetails: () -> Unit) {
    val role = Role.fromName(character.role)
    val warning = character.urgentWarning
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CharacterAvatar(role = role, size = 44.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("${character.name} ${character.mood.emoji}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        roleAndAgeText(role, character.age),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDetails) { Text(stringResource(Res.string.house_details)) }
            }
            if (warning != null) {
                Text("⚠ " + stringResource(warning), style = MaterialTheme.typography.labelLarge, color = NeedBad)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniNeedBar(NeedIcons.HUNGER, character.hunger, Modifier.weight(1f))
                MiniNeedBar(NeedIcons.ENERGY, character.energy, Modifier.weight(1f))
                MiniNeedBar(NeedIcons.JOY, character.joy, Modifier.weight(1f))
                MiniNeedBar(NeedIcons.HYGIENE, character.hygiene, Modifier.weight(1f))
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SimAction.entries.filter { it.isAvailableFor(character.age, role) }) { action ->
                    Card(
                        modifier = Modifier
                            .width(84.dp)
                            .alpha(if (busy) 0.5f else 1f)
                            .clickable(onClick = { onAction(action) }),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SimpsonsYellowLight)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(action.emoji, style = MaterialTheme.typography.titleLarge)
                            Text(
                                stringResource(action.title),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }
}

// Карточка жителя в списке
@Composable
private fun CharacterCard(character: CharacterDto, onClick: () -> Unit, onDelete: () -> Unit) {
    val role = Role.fromName(character.role)
    val warning = character.urgentWarning

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CharacterAvatar(role = role, size = 60.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = character.name,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = character.mood.emoji, style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = roleAndAgeText(role, character.age),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (warning != null) {
                    Text(text = "⚠ " + stringResource(warning), style = MaterialTheme.typography.labelLarge, color = NeedBad)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniNeedBar(NeedIcons.HUNGER, character.hunger, Modifier.weight(1f))
                    MiniNeedBar(NeedIcons.ENERGY, character.energy, Modifier.weight(1f))
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniNeedBar(NeedIcons.JOY, character.joy, Modifier.weight(1f))
                    MiniNeedBar(NeedIcons.HYGIENE, character.hygiene, Modifier.weight(1f))
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = stringResource(Res.string.cd_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
