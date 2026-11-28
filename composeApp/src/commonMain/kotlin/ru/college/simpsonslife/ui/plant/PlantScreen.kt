package ru.college.simpsonslife.ui.plant

import org.jetbrains.compose.resources.StringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.data.model.PLANT_BONUS_PER_ROD
import ru.college.simpsonslife.data.model.PLANT_MIN_GOOD_HITS
import ru.college.simpsonslife.data.model.PLANT_RODS
import ru.college.simpsonslife.data.model.PLANT_ROUNDS
import ru.college.simpsonslife.data.model.SimAction
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.ui.components.SoundToggle
import ru.college.simpsonslife.ui.theme.SimpsonsYellow

// Цвета пульта управления реактором
private val PanelDark = Color(0xFF14211B)
private val PanelMid = Color(0xFF223A2F)
private val RodCool = Color(0xFF7CDB3A)
private val RodHot = Color(0xFFFF4A2E)
private val RodMiss = Color(0xFF8A8A8A)
private val PanelText = Color(0xFFE8F5E0)

// Миниигра «Смена на АЭС»: охлаждение перегревающихся стержней реактора
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlantScreen(characterId: Long, onBack: () -> Unit) {
    val viewModel = appViewModel { PlantViewModel(characterId, it.gameRepository, it.audio) }
    val character by viewModel.character.collectAsState()

    Scaffold(
        containerColor = PanelDark,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.plant_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SimpsonsYellow),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.cd_back))
                    }
                },
                actions = { SoundToggle() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(Res.string.plant_worker, character?.name.orEmpty(), character?.energy ?: 0),
                color = PanelText,
                style = MaterialTheme.typography.titleMedium
            )
            when (val phase = viewModel.phase) {
                PlantPhase.Intro -> Intro(onStart = viewModel::start)
                PlantPhase.Loading -> Waiting(stringResource(Res.string.plant_get_ready))
                is PlantPhase.Playing -> Reactor(phase, onTap = viewModel::tap)
                PlantPhase.Sending -> Waiting(stringResource(Res.string.plant_sending))
                is PlantPhase.Done -> Result(phase, onAgain = viewModel::reset, onBack = onBack)
                is PlantPhase.Failed -> Failed(phase.message, onAgain = viewModel::reset, onBack = onBack)
            }
        }
    }
}

@Composable
private fun Intro(onStart: () -> Unit) {
    Panel {
        Text("☢️", style = MaterialTheme.typography.displayMedium)
        Text(
            stringResource(Res.string.plant_rules, PLANT_ROUNDS),
            color = PanelText, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge
        )
        Text(
            stringResource(Res.string.plant_pay_rules, SimAction.WORK.income, PLANT_BONUS_PER_ROD, PLANT_MIN_GOOD_HITS),
            color = SimpsonsYellow, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().testTag("plant_start"),
            colors = ButtonDefaults.buttonColors(containerColor = SimpsonsYellow, contentColor = Color.Black)
        ) { Text(stringResource(Res.string.plant_start)) }
    }
}

@Composable
private fun Waiting(text: String) {
    Panel {
        CircularProgressIndicator(color = RodCool)
        Text(text, color = PanelText, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Reactor(phase: PlantPhase.Playing, onTap: (Int) -> Unit) {
    // Полоска времени раунда: сбрасывается в начале каждого раунда
    val timeLeft = remember(phase.round) { Animatable(1f) }
    LaunchedEffect(phase.round) {
        timeLeft.animateTo(0f, tween(phase.roundMs.toInt(), easing = LinearEasing))
    }
    Row(Modifier.fillMaxWidth()) {
        Text(
            stringResource(Res.string.plant_round, phase.round + 1, PLANT_ROUNDS),
            color = PanelText, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(Res.string.plant_hits, phase.hits + if (phase.tapped == phase.hotRod) 1 else 0),
            color = RodCool, style = MaterialTheme.typography.titleMedium
        )
    }
    LinearProgressIndicator(
        progress = { timeLeft.value },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        color = RodHot,
        trackColor = PanelMid
    )
    Column(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PanelMid)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        (0 until PLANT_RODS).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { rod ->
                    Rod(
                        hot = rod == phase.hotRod && phase.tapped == null,
                        cooled = rod == phase.hotRod && phase.tapped == rod,
                        wrong = phase.tapped == rod && rod != phase.hotRod,
                        onClick = { onTap(rod) },
                        modifier = Modifier.weight(1f).testTag("rod_$rod")
                    )
                }
            }
        }
    }
    Text(stringResource(Res.string.plant_hint), color = PanelText, textAlign = TextAlign.Center)
}

@Composable
private fun Rod(hot: Boolean, cooled: Boolean, wrong: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.92f, targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "scale"
    )
    val color by animateColorAsState(
        targetValue = when {
            hot -> RodHot
            wrong -> RodMiss
            else -> RodCool
        },
        animationSpec = tween(120), label = "rod"
    )
    Box(
        modifier = modifier
            .aspectRatio(0.8f)
            .scale(if (hot) pulse else 1f)
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = if (hot) 1f else 0.75f))
            .border(3.dp, if (cooled) Color.White else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = when {
                cooled -> "❄️"
                hot -> "🔥"
                wrong -> "✖"
                else -> ""
            },
            style = MaterialTheme.typography.headlineMedium
        )
    }
}

@Composable
private fun Result(phase: PlantPhase.Done, onAgain: () -> Unit, onBack: () -> Unit) {
    val good = phase.hits >= PLANT_MIN_GOOD_HITS
    Panel {
        Text(if (good) "💵" else "😠", style = MaterialTheme.typography.displayMedium)
        Text(
            stringResource(Res.string.plant_result, phase.hits, PLANT_ROUNDS),
            color = PanelText, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center
        )
        Text(
            stringResource(Res.string.plant_pay, phase.pay),
            color = SimpsonsYellow, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
        )
        Text(
            stringResource(
                when {
                    phase.hits == PLANT_ROUNDS -> Res.string.plant_burns_perfect
                    good -> Res.string.plant_burns_ok
                    else -> Res.string.plant_burns_angry
                }
            ),
            color = PanelText, textAlign = TextAlign.Center
        )
        Buttons(onAgain, onBack)
    }
}

@Composable
private fun Failed(message: StringResource, onAgain: () -> Unit, onBack: () -> Unit) {
    Panel {
        Text("⚠️", style = MaterialTheme.typography.displayMedium)
        Text(stringResource(message), color = PanelText, textAlign = TextAlign.Center)
        Buttons(onAgain, onBack)
    }
}

@Composable
private fun Buttons(onAgain: () -> Unit, onBack: () -> Unit) {
    Button(
        onClick = onAgain,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = SimpsonsYellow, contentColor = Color.Black)
    ) { Text(stringResource(Res.string.plant_again)) }
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.plant_back), color = PanelText)
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PanelMid)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
        Spacer(Modifier.height(0.dp))
    }
}
