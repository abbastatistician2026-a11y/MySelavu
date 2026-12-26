package com.myselavu.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.myselavu.app.R
import com.myselavu.app.ui.components.MoneyField
import com.myselavu.app.ui.components.display
import com.myselavu.app.ui.components.formatDate
import com.myselavu.app.ui.components.parseMoneyOrZero
import com.myselavu.app.ui.components.toInputText
import com.myselavu.core.budget.CategoryTransfer
import com.myselavu.core.money.Money

@Composable
fun SalaryButton(onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text("💰 " + stringResource(R.string.salary_credited))
    }
}

@Composable
fun SalaryCreditedDialog(state: DashboardState, onDismiss: () -> Unit, onConfirm: (Money) -> Unit) {
    var text by remember { mutableStateOf(if (state.salary.isPositive) state.salary.toInputText() else "") }
    val amount = parseMoneyOrZero(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.salary_credited)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.salary_credited_text, formatDate(state.today, "d MMM")))
                MoneyField(text, { text = it }, stringResource(R.string.salary_amount))
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(amount) }, enabled = amount.isPositive) { Text(stringResource(R.string.start_month)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun MonthUsedUpCard(potBalance: Money, hidden: Boolean, onTake: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.month_used_up), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.pot_has, potBalance.display(hidden)), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onTake, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.take_from_pot)) }
        }
    }
}

private data class Source(val id: Long, val name: String, val available: Money)

/** Where the money comes from: the Savings pot, or (for a category) another category with money left. */
@Composable
fun CoverDialog(
    state: DashboardState,
    targetId: Long,
    potBalance: Money,
    onDismiss: () -> Unit,
    onConfirm: (fromId: Long, amount: Money) -> Unit,
) {
    val target = state.cards.firstOrNull { it.category.id == targetId }
    val potName = stringResource(R.string.savings_pot_name)
    val sources = buildList {
        if (potBalance.isPositive) add(Source(CategoryTransfer.POT, potName, potBalance))
        if (target != null) {
            state.cards.filter { it.category.id != targetId && it.remaining.isPositive }
                .forEach { add(Source(it.category.id, it.category.emoji + " " + it.category.name, it.remaining)) }
        }
    }
    val short = target?.let { -it.remaining.paise } ?: -state.moneyLeft.paise
    var chosen by remember { mutableStateOf(sources.firstOrNull()?.id) }
    var text by remember { mutableStateOf(if (short > 0) Money(short).toInputText() else "") }
    val source = sources.firstOrNull { it.id == chosen }
    val amount = parseMoneyOrZero(text)
    val tooMuch = source != null && amount.paise > source.available.paise
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (target == null) R.string.take_from_pot else R.string.cover_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (sources.isEmpty()) Text(stringResource(R.string.nothing_to_cover_with))
                sources.forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected = s.id == chosen, role = Role.RadioButton, onClick = { chosen = s.id }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = s.id == chosen, onClick = null)
                        Text(s.name, Modifier.weight(1f).padding(horizontal = 8.dp))
                        Text(s.available.display(false))
                    }
                }
                if (sources.isNotEmpty()) MoneyField(text, { text = it }, stringResource(R.string.amount_to_move), isError = tooMuch)
                if (tooMuch) Text(stringResource(R.string.more_than_there), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { source?.let { onConfirm(it.id, amount) } },
                enabled = source != null && amount.isPositive && !tooMuch,
            ) { Text(stringResource(R.string.move)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
