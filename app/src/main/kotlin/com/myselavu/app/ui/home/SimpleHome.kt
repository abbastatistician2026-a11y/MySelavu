@file:OptIn(ExperimentalLayoutApi::class)

package com.myselavu.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.myselavu.app.R
import com.myselavu.app.ui.components.AnimatedMoneyText
import com.myselavu.app.ui.components.MoneyField
import com.myselavu.app.ui.components.display
import com.myselavu.app.ui.components.parseMoneyOrZero
import com.myselavu.app.ui.theme.LocalStatusColors
import com.myselavu.app.ui.theme.MoneyHero
import com.myselavu.core.budget.DailyGuide
import com.myselavu.core.budget.GuideBase
import com.myselavu.core.money.Money

/** The one number that matters: what is left this month. */
@Composable
fun MoneyLeftCard(state: DashboardState, hidden: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.clickable(role = Role.Button, onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.left_this_month), style = MaterialTheme.typography.titleMedium)
            AnimatedMoneyText(state.moneyLeft, MoneyHero, hidden = hidden,
                color = if (state.moneyLeft.isNegative) LocalStatusColors.current.danger else MaterialTheme.colorScheme.onPrimaryContainer)
            Text(stringResource(R.string.spent_so_far, state.totalSpent.display(hidden)), style = MaterialTheme.typography.bodyLarge)
            Text(pluralStringResource(R.plurals.days_left, state.daysLeft, state.daysLeft), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** A daily guide; the person picks what it is based on. It never blocks anything. */
@Composable
fun SuggestionCard(state: DashboardState, savings: Money, hidden: Boolean, onBase: (GuideBase) -> Unit) {
    val base = state.guideBase
    val perDay = DailyGuide.perDay(
        base, state.moneyLeft, savings, state.salary + state.extraIncome - state.totalFixed,
        state.daysLeft, state.period.lengthInDays,
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("💡 " + stringResource(R.string.suggestion), style = MaterialTheme.typography.titleMedium)
            val text = when {
                !perDay.isPositive -> stringResource(R.string.guide_nothing)
                base == GuideBase.INCOME -> stringResource(R.string.guide_income, perDay.display(hidden))
                else -> stringResource(R.string.guide_days, perDay.display(hidden))
            }
            Text(text, style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.based_on), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    GuideBase.MONEY_LEFT to R.string.base_left,
                    GuideBase.WITH_SAVINGS to R.string.base_savings,
                    GuideBase.INCOME to R.string.base_income,
                ).forEach { (value, label) ->
                    FilterChip(selected = base == value, onClick = { onBase(value) }, label = { Text(stringResource(label)) })
                }
            }
        }
    }
}

/** Borrow for this month from the next salary, or take it out of savings. */
@Composable
fun BorrowDialog(
    state: DashboardState,
    savings: Money,
    onDismiss: () -> Unit,
    onConfirm: (fromSavings: Boolean, amount: Money) -> Unit,
) {
    var fromSavings by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    val amount = parseMoneyOrZero(text)
    val limit = if (fromSavings) savings else state.salary
    // With no salary entered there is nothing to compare with, so any amount is allowed.
    val tooMuch = (fromSavings || limit.isPositive) && amount.paise > limit.paise
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.borrow_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(false to stringResource(R.string.from_next_salary), true to stringResource(R.string.from_savings, savings.display(false)))
                    .forEach { (value, label) ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = fromSavings == value, role = Role.RadioButton, onClick = { fromSavings = value }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = fromSavings == value, onClick = null)
                            Text(label, Modifier.padding(start = 8.dp))
                        }
                    }
                MoneyField(text, { text = it }, stringResource(R.string.amount_to_move), isError = tooMuch)
                if (tooMuch) Text(stringResource(R.string.more_than_there), color = MaterialTheme.colorScheme.error)
                if (!fromSavings) Text(stringResource(R.string.borrow_hint), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(fromSavings, amount) }, enabled = amount.isPositive && !tooMuch) {
                Text(stringResource(R.string.borrow))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
