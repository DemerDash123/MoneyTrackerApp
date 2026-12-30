package com.moneytracker.app.ui.recurring

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.moneytracker.app.AppContainer
import com.moneytracker.app.Notice
import com.moneytracker.app.core.AmountParse
import com.moneytracker.app.core.Dates
import com.moneytracker.app.data.FinanceSnapshot
import com.moneytracker.app.data.db.MoneyTransaction
import com.moneytracker.app.data.db.RecurringRule
import com.moneytracker.app.data.db.RepeatEvery
import com.moneytracker.app.data.db.TxType
import com.moneytracker.app.domain.FinanceException
import com.moneytracker.app.i18n.S
import com.moneytracker.app.ui.AppViewModelProvider
import com.moneytracker.app.ui.LocalMoney
import com.moneytracker.app.ui.Routes
import com.moneytracker.app.ui.components.*
import com.moneytracker.app.ui.goBack
import com.moneytracker.app.ui.open
import com.moneytracker.app.ui.theme.FinanceTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** The rule as a transaction, so titles and subtitles read the same everywhere. Never stored. */
fun RecurringRule.toPreview() = MoneyTransaction(
    type = type, amount = amount, categoryId = categoryId, toCategoryId = toCategoryId,
    description = description, note = note, timestamp = 0,
)

class RecurringViewModel(private val container: AppContainer) : ViewModel() {
    val snapshot: StateFlow<FinanceSnapshot?> =
        container.finance.snapshot.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun run(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: FinanceException) {
                container.notices.show(Notice(e.message ?: S.recurringNotExists))
            }
        }
    }

    fun setActive(id: Long, active: Boolean) = run {
        container.finance.setRecurringActive(id, active)
        if (active) container.applyDueRecurring()
    }

    fun setAmount(id: Long, amount: Long) = run {
        container.finance.setRecurringAmount(id, amount)
        container.applyDueRecurring()
    }

    fun skip(id: Long) = run { container.finance.skipRecurring(id) }
    fun delete(id: Long) = run { container.finance.deleteRecurring(id) }
}

@Composable
fun RecurringScreen(nav: NavController, vm: RecurringViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    var changing by remember { mutableStateOf<RecurringRule?>(null) }
    var deleting by remember { mutableStateOf<RecurringRule?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(S.recurring) },
                navigationIcon = {
                    IconButton(onClick = { nav.goBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = S.back)
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.open(Routes.add(TxType.EXPENSE, repeat = RepeatEvery.MONTHLY)) },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text(S.newRecurring) },
                modifier = Modifier.testTag("newRecurringFab"),
            )
        },
    ) { padding ->
        val s = snap
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).testTag("recurringList"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (s.recurring.isEmpty()) {
                item { AppCard { EmptyState(Icons.Rounded.EventRepeat, S.noRecurring, S.recurringSub) } }
            } else {
                item {
                    Text(S.recurringListHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(s.recurring, key = { it.id }) { r ->
                RuleCard(
                    r, s,
                    onActive = { vm.setActive(r.id, it) },
                    onSkip = { vm.skip(r.id) },
                    onChange = { changing = r },
                    onDelete = { deleting = r },
                )
            }
        }
    }

    changing?.let { r ->
        AmountDialog(r, onDismiss = { changing = null }) {
            changing = null
            vm.setAmount(r.id, it)
        }
    }
    deleting?.let { r ->
        ConfirmDialog(
            title = S.deleteRecurringTitle,
            message = S.deleteRecurringMessage,
            confirmLabel = S.delete,
            onConfirm = {
                deleting = null
                vm.delete(r.id)
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun RuleCard(
    r: RecurringRule,
    s: FinanceSnapshot,
    onActive: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onChange: () -> Unit,
    onDelete: () -> Unit,
) {
    val money = LocalMoney.current
    val fc = FinanceTheme.colors
    val preview = r.toPreview()
    val waiting = r.active && r.nextDate <= LocalDate.now().toEpochDay()
    val date = LocalDate.ofEpochDay(r.nextDate).format(Dates.mediumDate)
    AppCard(Modifier.testTag("rule_${r.description}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(typeIcon(r.type), typeColor(r.type))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(transactionTitle(preview, s), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(transactionSubtitle(preview, s), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = r.active, onCheckedChange = onActive, modifier = Modifier.testTag("ruleActive_${r.description}"))
        }
        Spacer(Modifier.height(10.dp))
        FitText(money.format(r.amount), style = MaterialTheme.typography.titleLarge, color = typeColor(r.type))
        Text(
            S.every(r.frequency) + " · " + when {
                !r.active -> S.paused
                waiting -> S.dueOn(date)
                else -> S.nextOn(date)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (waiting) fc.warning else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (waiting) {
            Text(S.waitingForMoney, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onChange, modifier = Modifier.testTag("ruleAmount_${r.description}")) { Text(S.changeAmount) }
            if (r.active) {
                TextButton(onClick = onSkip, modifier = Modifier.testTag("ruleSkip_${r.description}")) { Text(S.skipOnce) }
            }
            TextButton(onClick = onDelete, modifier = Modifier.testTag("ruleDelete_${r.description}")) {
                Text(S.delete, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun AmountDialog(r: RecurringRule, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    val money = LocalMoney.current
    var text by remember { mutableStateOf(money.input(r.amount)) }
    val parse = money.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(S.changeAmount) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 18) text = it },
                label = { Text(S.amount) },
                suffix = { Text(money.currency) },
                isError = parse is AmountParse.Error,
                supportingText = { if (parse is AmountParse.Error) Text(parse.message) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.testTag("ruleAmountField"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { (parse as? AmountParse.Ok)?.let { onSave(it.milli) } },
                enabled = parse is AmountParse.Ok,
                modifier = Modifier.testTag("ruleAmountSave"),
            ) { Text(S.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(S.cancel) } },
    )
}
