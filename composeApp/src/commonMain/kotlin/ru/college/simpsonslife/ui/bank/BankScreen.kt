package ru.college.simpsonslife.ui.bank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.college.simpsonslife.resources.*
import ru.college.simpsonslife.api.FamilyDto
import ru.college.simpsonslife.data.model.BankOperation
import ru.college.simpsonslife.data.model.BankResult
import ru.college.simpsonslife.data.model.DEPOSIT_RATE_PERCENT
import ru.college.simpsonslife.data.model.LOAN_LIMIT
import ru.college.simpsonslife.data.model.LOAN_RATE_PERCENT
import ru.college.simpsonslife.data.model.QUICK_AMOUNTS
import ru.college.simpsonslife.data.model.availableCredit
import ru.college.simpsonslife.data.model.depositInterest
import ru.college.simpsonslife.data.model.loanInterest
import ru.college.simpsonslife.ui.appViewModel
import ru.college.simpsonslife.ui.theme.Cream
import ru.college.simpsonslife.ui.theme.DeepBlue
import ru.college.simpsonslife.ui.theme.DonutPink
import ru.college.simpsonslife.ui.theme.NeedBad
import ru.college.simpsonslife.ui.theme.NeedGood
import ru.college.simpsonslife.ui.theme.SimpsonsYellow
import ru.college.simpsonslife.ui.theme.SkyBlueLight
import ru.college.simpsonslife.ui.theme.White

// Экран Банка Спрингфилда: вклад (инвестиции) и кредит
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { BankViewModel(it.gameRepository, it.audio) }
    val family by viewModel.family.collectAsState()

    Scaffold(
        containerColor = Cream,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.bank_title)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SimpsonsYellow),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.cd_back))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val current = family ?: FamilyDto(0, "", 0, 1, 0)
            BalanceCard(current)
            BankMessageText(viewModel.lastMessage)

            OperationCard(
                title = stringResource(Res.string.bank_invest_title),
                description = stringResource(Res.string.bank_invest_text, DEPOSIT_RATE_PERCENT),
                primaryLabel = stringResource(Res.string.bank_invest),
                secondaryLabel = stringResource(Res.string.bank_withdraw),
                enabled = !viewModel.isBusy && family != null,
                onPrimary = { viewModel.perform(BankOperation.INVEST, it) },
                onSecondary = { viewModel.perform(BankOperation.WITHDRAW, it) }
            )

            OperationCard(
                title = stringResource(Res.string.bank_loan_title),
                description = stringResource(
                    Res.string.bank_loan_text, LOAN_RATE_PERCENT, LOAN_LIMIT, availableCredit(current.loan)
                ),
                primaryLabel = stringResource(Res.string.bank_borrow),
                secondaryLabel = stringResource(Res.string.bank_repay),
                enabled = !viewModel.isBusy && family != null,
                onPrimary = { viewModel.perform(BankOperation.BORROW, it) },
                onSecondary = { viewModel.perform(BankOperation.REPAY, it) }
            )

            Text(
                text = stringResource(Res.string.bank_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// Наличные, вклад и долг + прогноз процентов на следующую полночь
@Composable
private fun BalanceCard(family: FamilyDto) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SkyBlueLight)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.bank_balance_title), style = MaterialTheme.typography.titleMedium)
            BalanceRow(stringResource(Res.string.bank_cash), stringResource(Res.string.casino_bet_value, family.money), DeepBlue)
            BalanceRow(
                stringResource(Res.string.bank_deposit),
                stringResource(Res.string.bank_amount_with_change, family.deposit, "+", depositInterest(family.deposit)),
                NeedGood
            )
            BalanceRow(
                stringResource(Res.string.bank_loan),
                stringResource(Res.string.bank_amount_with_change, family.loan, "+", if (family.loan > 0) loanInterest(family.loan) else 0),
                if (family.loan > 0) NeedBad else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(Res.string.bank_interest_hint),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BalanceRow(label: String, value: String, color: Color) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

// Карточка операции: поле суммы, быстрые суммы и две кнопки (вложить/снять или взять/погасить)
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun OperationCard(
    title: String,
    description: String,
    primaryLabel: String,
    secondaryLabel: String,
    enabled: Boolean,
    onPrimary: (String) -> Unit,
    onSecondary: (String) -> Unit
) {
    var amountText by rememberSaveable(title) { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = amountText,
                onValueChange = { input -> amountText = input.filter { it.isDigit() }.take(7) },
                label = { Text(stringResource(Res.string.field_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QUICK_AMOUNTS.forEach { value ->
                    FilterChip(
                        selected = amountText == value.toString(),
                        onClick = { amountText = value.toString() },
                        label = { Text(stringResource(Res.string.casino_bet_value, value)) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onPrimary(amountText) },
                    enabled = enabled,
                    colors = ButtonDefaults.buttonColors(containerColor = DonutPink, contentColor = White),
                    modifier = Modifier.weight(1f)
                ) { Text(primaryLabel) }
                OutlinedButton(
                    onClick = { onSecondary(amountText) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) { Text(secondaryLabel) }
            }
        }
    }
}

@Composable
private fun BankMessageText(message: BankMessage?) {
    if (message == null) return
    val text = when (message.result) {
        BankResult.SUCCESS -> when (message.operation) {
            BankOperation.INVEST -> stringResource(Res.string.bank_done_invest, message.amount)
            BankOperation.WITHDRAW -> stringResource(Res.string.bank_done_withdraw, message.amount)
            BankOperation.BORROW -> stringResource(Res.string.bank_done_borrow, message.amount)
            BankOperation.REPAY -> stringResource(Res.string.bank_done_repay)
        }
        BankResult.INVALID_AMOUNT -> stringResource(Res.string.bank_err_amount)
        BankResult.NOT_ENOUGH_MONEY -> stringResource(Res.string.bank_err_money)
        BankResult.NOT_ENOUGH_DEPOSIT -> stringResource(Res.string.bank_err_deposit)
        BankResult.LOAN_LIMIT -> stringResource(Res.string.bank_err_limit)
        BankResult.NO_LOAN -> stringResource(Res.string.bank_err_no_loan)
        BankResult.NOT_FOUND -> stringResource(Res.string.bank_err_not_found)
        null -> stringResource(Res.string.error_network)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = if (message.result == BankResult.SUCCESS) NeedGood else NeedBad,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}
