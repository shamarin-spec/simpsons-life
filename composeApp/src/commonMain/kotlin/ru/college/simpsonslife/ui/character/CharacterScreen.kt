package ru.college.simpsonslife.ui.character

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.CharacterDto
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.data.model.Role
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.data.model.mood
import ru.college.simpsonslife.data.model.title
import ru.college.simpsonslife.data.model.urgentWarning
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.ui.components.CharacterAvatar
import ru.college.simpsonslife.ui.components.CharacterFormDialog
import ru.college.simpsonslife.ui.components.ConfirmDialog
import ru.college.simpsonslife.ui.components.NeedBar
import ru.college.simpsonslife.ui.components.NeedIcons
import ru.college.simpsonslife.ui.components.roleAndAgeText
import ru.college.simpsonslife.ui.theme.Cream
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.NeedBad
import ru.college.simpsonslife.ui.theme.SimpsonsYellow
import ru.college.simpsonslife.ui.theme.SimpsonsYellowLight
import ru.college.simpsonslife.ui.theme.SkyBlueLight
import ru.college.simpsonslife.ui.theme.White

// Экран жителя: потребности и действия, как в симуляторе жизни
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterScreen(characterId: Long, onBack: () -> Unit, onOpenPlant: () -> Unit = {}) {
    val viewModel = appViewModel { CharacterViewModel(characterId, it.gameRepository, it.audio) }
    val character by viewModel.character.collectAsState()
    val family by viewModel.family.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    var showEditDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    // Показываем результат каждого действия во всплывающей плашке
    LaunchedEffect(Unit) {
        viewModel.messages.collect { messageRes ->
            snackbarHostState.currentSnackbarData?.dismiss()
            launch { snackbarHostState.showSnackbar(getString(messageRes)) }
        }
    }

    Scaffold(
        containerColor = Cream,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(character?.name.orEmpty()) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SimpsonsYellow),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = { showEditDialog = true }, enabled = character != null) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(Res.string.cd_edit))
                    }
                    IconButton(onClick = { showDeleteDialog = true }, enabled = character != null) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(Res.string.cd_delete))
                    }
                }
            )
        }
    ) { innerPadding ->
        val current = character
        if (current == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ProfileHeader(current)
                FamilyStatus(family)
                NeedsCard(current)
                Text(text = stringResource(Res.string.actions_title), style = MaterialTheme.typography.titleLarge)
                // Смена на АЭС — миниигра на отдельном экране, остальные действия выполняются сразу
                ActionsGrid(age = current.age, role = Role.fromName(current.role), onAction = { action ->
                    if (action == SimAction.WORK) onOpenPlant() else viewModel.perform(action)
                })
                // Запас снизу, чтобы всплывающее сообщение не закрывало последнюю карточку
                Spacer(Modifier.height(72.dp))
            }
        }
    }

    val current = character
    if (showEditDialog && current != null) {
        CharacterFormDialog(
            title = Res.string.dialog_edit_title,
            initialName = current.name,
            initialAge = current.age,
            initialRole = Role.fromName(current.role),
            onDismiss = { showEditDialog = false },
            onConfirm = { name, age, role ->
                viewModel.update(name, age, role)
                showEditDialog = false
            }
        )
    }
    if (showDeleteDialog && current != null) {
        ConfirmDialog(
            title = stringResource(Res.string.dialog_delete_title),
            text = stringResource(Res.string.dialog_delete_text, current.name),
            confirmLabel = stringResource(Res.string.btn_delete),
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                viewModel.delete(onDeleted = onBack)
            }
        )
    }
}

@Composable
private fun ProfileHeader(character: CharacterDto) {
    val role = Role.fromName(character.role)
    val mood = character.mood
    val warning = character.urgentWarning

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        CharacterAvatar(role = role, size = 112.dp)
        Spacer(Modifier.height(8.dp))
        Text(text = character.name, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = roleAndAgeText(role, character.age),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${stringResource(Res.string.mood_title)}: ${mood.emoji} ${stringResource(mood.title)}",
            style = MaterialTheme.typography.titleMedium,
            color = DeepBlue
        )
        if (warning != null) {
            Text(text = "⚠ " + stringResource(warning), style = MaterialTheme.typography.labelLarge, color = NeedBad)
        }
    }
}

@Composable
private fun FamilyStatus(family: FamilyDto?) {
    if (family == null) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SkyBlueLight)
    ) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(Res.string.time_format, family.day, family.hour.toString().padStart(2, '0')),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Text(text = stringResource(Res.string.money_format, family.money), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun NeedsCard(character: CharacterDto) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NeedBar(NeedIcons.HUNGER, stringResource(Res.string.need_hunger), character.hunger)
            NeedBar(NeedIcons.ENERGY, stringResource(Res.string.need_energy), character.energy)
            NeedBar(NeedIcons.JOY, stringResource(Res.string.need_joy), character.joy)
            NeedBar(NeedIcons.HYGIENE, stringResource(Res.string.need_hygiene), character.hygiene)
            NeedBar(NeedIcons.SKILL, stringResource(Res.string.need_skill), character.skill, color = DeepBlue)
        }
    }
}

// Сетка доступных действий (2 колонки); набор зависит от возраста жителя
@Composable
private fun ActionsGrid(age: Int, role: Role, onAction: (SimAction) -> Unit) {
    val actions = SimAction.entries.filter { it.isAvailableFor(age, role) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        actions.chunked(2).forEach { rowActions ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowActions.forEach { action ->
                    ActionCard(action = action, onClick = { onAction(action) }, modifier = Modifier.weight(1f))
                }
                if (rowActions.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ActionCard(action: SimAction, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SimpsonsYellowLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = action.emoji, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = stringResource(action.title),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = effectsText(action),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

// Краткое описание эффектов действия, например «🍔+40 🧼-5 💵-10 ⏱1ч»
@Composable
private fun effectsText(action: SimAction): String {
    val hours = stringResource(Res.string.hours_short, action.hours)
    return buildList {
        if (action.hunger != 0) add(NeedIcons.HUNGER + signed(action.hunger))
        if (action.energy != 0) add(NeedIcons.ENERGY + signed(action.energy))
        if (action.joy != 0) add(NeedIcons.JOY + signed(action.joy))
        if (action.hygiene != 0) add(NeedIcons.HYGIENE + signed(action.hygiene))
        if (action.skill != 0) add(NeedIcons.SKILL + signed(action.skill))
        val money = action.income - action.cost
        if (money != 0) add(NeedIcons.MONEY + signed(money))
        add(hours)
    }.joinToString(" ")
}

private fun signed(value: Int): String = if (value > 0) "+$value" else value.toString()
