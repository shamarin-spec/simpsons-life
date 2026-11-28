package ru.college.simpsonslife.ui.casino

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.data.model.CASINO_BETS
import ru.college.simpsonslife.data.model.SlotSymbol
import ru.college.simpsonslife.data.model.SpinOutcome
import ru.college.simpsonslife.data.model.SpinResult
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.ui.components.SoundToggle
import ru.college.simpsonslife.ui.theme.CasinoBackground
import ru.college.simpsonslife.ui.theme.CasinoPanel
import ru.college.simpsonslife.ui.theme.DonutPink
import ru.college.simpsonslife.ui.theme.NeedBad
import ru.college.simpsonslife.ui.theme.NeedGood
import ru.college.simpsonslife.ui.theme.SimpsonsYellow
import ru.college.simpsonslife.ui.theme.TextDark
import ru.college.simpsonslife.ui.theme.White

// Экран казино: игровой автомат на внутриигровые деньги семьи
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CasinoScreen(onBack: () -> Unit) {
    val viewModel = appViewModel {
        CasinoViewModel(it.gameRepository, it.authRepository, it.audio)
    }
    val family by viewModel.family.collectAsState()
    val hasAccess by viewModel.hasAccess.collectAsState()

    Scaffold(
        containerColor = CasinoBackground,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.casino_title)) },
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (hasAccess) {
                null -> CircularProgressIndicator(modifier = Modifier.padding(32.dp), color = SimpsonsYellow)
                false -> Text(
                    text = stringResource(Res.string.casino_no_access),
                    color = White,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
                true -> SlotMachine(viewModel = viewModel, money = family?.money ?: 0)
            }
        }
    }
}

@Composable
private fun SlotMachine(viewModel: CasinoViewModel, money: Int) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(stringResource(Res.string.casino_subtitle), color = White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
        Text(
            text = stringResource(Res.string.casino_balance, money),
            color = SimpsonsYellow,
            style = MaterialTheme.typography.headlineSmall
        )

        Reels(reels = viewModel.reels, spinning = viewModel.isSpinning)
        if (viewModel.networkError) {
            Text(stringResource(Res.string.error_network), color = NeedBad, textAlign = TextAlign.Center)
        } else {
            ResultText(viewModel.lastResult, viewModel.bet)
        }

        Text(stringResource(Res.string.casino_bet), color = White, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CASINO_BETS.forEach { value ->
                FilterChip(
                    selected = viewModel.bet == value,
                    onClick = { viewModel.selectBet(value) },
                    label = { Text(stringResource(Res.string.casino_bet_value, value)) },
                    enabled = !viewModel.isSpinning,
                    // Светлый текст и рамка — чтобы невыбранные ставки читались на тёмном фоне
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = White,
                        selectedContainerColor = SimpsonsYellow,
                        selectedLabelColor = TextDark,
                        disabledLabelColor = White.copy(alpha = 0.5f),
                        disabledSelectedContainerColor = SimpsonsYellow.copy(alpha = 0.6f)
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = !viewModel.isSpinning,
                        selected = viewModel.bet == value,
                        borderColor = White.copy(alpha = 0.7f)
                    )
                )
            }
        }

        Button(
            onClick = viewModel::spin,
            enabled = !viewModel.isSpinning,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DonutPink, contentColor = White),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(
                text = stringResource(if (viewModel.isSpinning) Res.string.casino_spinning else Res.string.casino_spin),
                style = MaterialTheme.typography.titleLarge
            )
        }

        PayTable()
        Text(
            text = stringResource(Res.string.casino_hint),
            color = White.copy(alpha = 0.7f),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center
        )
    }
}

// Три барабана; во время прокрутки символы быстро меняются
@Composable
private fun Reels(reels: List<SlotSymbol>, spinning: Boolean) {
    var shown by remember { mutableStateOf(reels) }
    LaunchedEffect(spinning, reels) {
        if (spinning) {
            while (true) {
                shown = List(3) { SlotSymbol.entries.random() }
                delay(80)
            }
        } else {
            shown = reels
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CasinoPanel, RoundedCornerShape(24.dp))
            .border(4.dp, SimpsonsYellow, RoundedCornerShape(24.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        shown.forEach { symbol ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .background(White, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = symbol.emoji, fontSize = 48.sp)
            }
        }
    }
}

@Composable
private fun ResultText(result: SpinResult?, bet: Int) {
    val (text, color) = when (result?.outcome) {
        null -> " " to White
        SpinOutcome.JACKPOT -> stringResource(Res.string.casino_jackpot, result.payout) to SimpsonsYellow
        SpinOutcome.PAIR -> stringResource(Res.string.casino_pair) to White
        SpinOutcome.LOSS -> stringResource(Res.string.casino_loss, bet) to NeedBad
        SpinOutcome.NO_ACCESS -> stringResource(Res.string.casino_no_access) to NeedBad
        SpinOutcome.NOT_ENOUGH_MONEY -> stringResource(Res.string.casino_no_money) to NeedBad
        SpinOutcome.INVALID_BET -> stringResource(Res.string.casino_invalid_bet) to NeedBad
    }
    Text(text = text, color = color, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
}

@Composable
private fun PayTable() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CasinoPanel)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.casino_paytable), color = SimpsonsYellow, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            SlotSymbol.entries.reversed().forEach { symbol ->
                Text(
                    text = stringResource(Res.string.casino_paytable_row, symbol.emoji, symbol.tripleMultiplier),
                    color = White,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            Text(stringResource(Res.string.casino_paytable_pair), color = NeedGood, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
