package com.qeyd.kitabcasi.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.qeyd.kitabcasi.ui.BudgetRing
import com.qeyd.kitabcasi.ui.RingLabel
import com.qeyd.kitabcasi.ui.glow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Settings
import com.qeyd.kitabcasi.data.Txn
import com.qeyd.kitabcasi.data.TxnType
import com.qeyd.kitabcasi.domain.Period
import com.qeyd.kitabcasi.domain.range
import com.qeyd.kitabcasi.ui.cardBorder
import com.qeyd.kitabcasi.ui.EmptyState
import com.qeyd.kitabcasi.ui.Loading
import com.qeyd.kitabcasi.ui.LocalMoneyColors
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.SectionTitle
import com.qeyd.kitabcasi.ui.Tab
import com.qeyd.kitabcasi.ui.TxnRow
import com.qeyd.kitabcasi.ui.money
import com.qeyd.kitabcasi.ui.tabular

fun List<Txn>.total(type: TxnType) = sumOf { if (it.type == type) it.amount else 0L }

/** Xülasə: balans, bu ay, büdcə, yaxın xəbərdarlıqlar və son əməliyyatlar. */
@Composable
fun DashboardScreen(
    vm: MainViewModel,
    settings: Settings,
    onReminder: (Int) -> Unit,
    onTxn: (Long) -> Unit,
    onNote: (Long) -> Unit,
    onTab: (Tab) -> Unit,
) {
    val notes = vm.notes.collectAsStateWithLifecycle().value.orEmpty()
    val txns = vm.txns.collectAsStateWithLifecycle().value ?: return Loading()
    val reminders = vm.reminders.collectAsStateWithLifecycle().value ?: return Loading()
    val now = System.currentTimeMillis()
    // Gələcək tarixli əməliyyatlar hələ balansa daxil deyil
    val past = remember(txns) { txns.filter { it.time <= now } }
    val month = remember(past) { Period.MONTH.range(now).let { r -> past.filter { it.time in r } } }
    val upcoming = reminders.filter { it.enabled }.sortedBy { it.time }.take(3)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
    ) {
        item { PermissionBanner(vm) }
        item {
            BudgetOverview(
                spent = month.total(TxnType.EXPENSE), budget = settings.budget,
                balance = past.total(TxnType.INCOME) - past.total(TxnType.EXPENSE),
            ) { onTab(Tab.SETTINGS) }
        }
        item {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val colors = LocalMoneyColors.current
                MoneyCard(stringResource(R.string.income), "+" + money(month.total(TxnType.INCOME)), colors.income, Modifier.weight(1f))
                MoneyCard(stringResource(R.string.expense), "−" + money(month.total(TxnType.EXPENSE)), colors.expense, Modifier.weight(1f))
            }
        }

        if (upcoming.isEmpty() && txns.isEmpty() && notes.isEmpty()) item {
            EmptyState(
                Icons.AutoMirrored.Outlined.MenuBook,
                stringResource(R.string.empty_dashboard), stringResource(R.string.empty_dashboard_hint),
            )
        }
        if (upcoming.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.upcoming)) { onTab(Tab.REMINDERS) } }
            items(upcoming, key = { "r${it.id}" }) {
                ReminderCard(it, Modifier.animateItem().padding(bottom = 8.dp), null) { onReminder(it.id) }
            }
        }
        if (notes.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.recent_notes)) { onTab(Tab.NOTES) } }
            items(notes.take(3), key = { "n${it.id}" }) {
                NoteCard(it, Modifier.animateItem().padding(bottom = 8.dp)) { onNote(it.id) }
            }
        }
        if (txns.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.recent)) { onTab(Tab.FINANCE) } }
            items(past.take(5), key = { "t${it.id}" }) {
                TxnRow(it, Modifier.animateItem(), showDate = true) { onTxn(it.id) }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, onAll: () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    SectionTitle(title, Modifier.weight(1f))
    TextButton(onAll) { Text(stringResource(R.string.see_all)) }
}

/** Büdcə halqası və yanında statuslar. Büdcə yoxdursa, təyin etməyə dəvət edir. */
@Composable
private fun BudgetOverview(spent: Long, budget: Long, balance: Long, onSetup: () -> Unit) = Card(
    Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow), border = cardBorder(),
) {
    val colors = LocalMoneyColors.current
    val fraction = if (budget > 0) spent.toFloat() / budget else 0f
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        BudgetRing(fraction) {
            RingLabel(if (budget > 0) "${(fraction * 100).toInt()}%" else "—", stringResource(R.string.budget_used))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (budget > 0) {
                Stat(stringResource(R.string.budget_month), money(budget))
                Stat(stringResource(R.string.spent), money(spent), if (spent > budget) colors.expense else null)
                StatusPill(
                    stringResource(
                        when {
                            spent > budget -> R.string.status_over
                            fraction >= 0.8f -> R.string.status_near
                            else -> R.string.status_watch
                        },
                    ),
                    when {
                        spent > budget -> colors.expense
                        fraction >= 0.8f -> colors.warning
                        else -> colors.income
                    },
                )
            } else {
                Text(stringResource(R.string.budget_setup_hint), style = MaterialTheme.typography.bodyMedium)
                TextButton(onSetup) { Text(stringResource(R.string.budget_setup)) }
            }
            Stat(stringResource(R.string.balance), (if (balance < 0) "−" else "") + money(kotlin.math.abs(balance)))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color? = null) = Column {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        value, style = MaterialTheme.typography.titleMedium.tabular, fontWeight = FontWeight.SemiBold,
        color = color ?: MaterialTheme.colorScheme.onSurface, maxLines = 1,
    )
}

/** Kiçik status: rəngli nöqtə və mətn. Kritik halda yanır. */
@Composable
private fun StatusPill(text: String, color: Color) = Row(
    Modifier.background(color.copy(alpha = 0.12f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
) {
    Box(Modifier.size(8.dp).glow(0.8f, 4.dp, color = color).background(color, CircleShape))
    Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 2)
}

@Composable
private fun MoneyCard(label: String, value: String, color: Color, modifier: Modifier) = Card(
    modifier, colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow), border = cardBorder(),
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = MaterialTheme.typography.titleLarge.tabular, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}

/** Aylıq büdcənin nə qədəri xərclənib. 80%-dən sonra sarı, aşanda qırmızı. */
@Composable
fun BudgetCard(spent: Long, budget: Long, modifier: Modifier = Modifier) {
    val colors = LocalMoneyColors.current
    val over = spent > budget
    val color = when {
        over -> colors.expense
        spent * 100 >= budget * 80 -> colors.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val progress by animateFloatAsState((spent.toFloat() / budget).coerceIn(0f, 1f), tween(600), label = "budget")
    Card(
        modifier.fillMaxWidth().padding(top = 12.dp),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
        border = cardBorder(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                Text(stringResource(R.string.budget_month), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Text("${money(spent)} / ${money(budget)}", style = MaterialTheme.typography.bodyMedium.tabular)
            }
            LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().height(8.dp), color = color, drawStopIndicator = {})
            Text(
                stringResource(
                    if (over) R.string.budget_over else R.string.budget_left, money(kotlin.math.abs(budget - spent)),
                ),
                style = MaterialTheme.typography.bodySmall, color = color,
            )
        }
    }
}
