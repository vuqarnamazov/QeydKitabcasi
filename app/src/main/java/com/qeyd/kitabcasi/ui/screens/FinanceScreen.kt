package com.qeyd.kitabcasi.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.qeyd.kitabcasi.domain.VoiceParser
import com.qeyd.kitabcasi.ui.CategoryPalette
import com.qeyd.kitabcasi.ui.Donut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Settings
import com.qeyd.kitabcasi.data.Txn
import com.qeyd.kitabcasi.data.TxnType
import com.qeyd.kitabcasi.domain.DateRange
import com.qeyd.kitabcasi.domain.Period
import com.qeyd.kitabcasi.domain.amountToInput
import com.qeyd.kitabcasi.domain.range
import com.qeyd.kitabcasi.ui.cardBorder
import com.qeyd.kitabcasi.ui.ChipRow
import com.qeyd.kitabcasi.ui.EmptyState
import com.qeyd.kitabcasi.ui.Loading
import com.qeyd.kitabcasi.ui.LocalMoneyColors
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.PhotoSource
import com.qeyd.kitabcasi.ui.ScanButtons
import com.qeyd.kitabcasi.ui.SectionTitle
import com.qeyd.kitabcasi.ui.TxnRow
import com.qeyd.kitabcasi.ui.categoryName
import com.qeyd.kitabcasi.ui.dateText
import com.qeyd.kitabcasi.ui.money
import com.qeyd.kitabcasi.ui.rememberVoiceInput
import com.qeyd.kitabcasi.ui.tabular

/** Ödənişlər: dövr, növ, kateqoriya və axtarış üzrə süzülmüş siyahı, toplamlar və diaqram. */
@Composable
fun FinanceScreen(vm: MainViewModel, settings: Settings, scanner: PhotoSource, onEdit: (Long) -> Unit) {
    val all = vm.txns.collectAsStateWithLifecycle().value ?: return Loading()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val voice = rememberVoiceInput(vm) { text, _ -> vm.voiceTxn(text) }
    var period by rememberSaveable { mutableStateOf(Period.MONTH) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var type by rememberSaveable { mutableStateOf<TxnType?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    if (all.isEmpty()) return Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScanButtons(scanner, !busy, voice)
        VoicePreview(vm)
        EmptyState(
            Icons.Outlined.Payments, stringResource(R.string.empty_finance), stringResource(R.string.empty_finance_hint),
            action = stringResource(R.string.new_txn), onAction = { onEdit(0) },
        )
    }

    val categories = remember(all) { all.map { it.category }.distinct().sorted() }
    // Seçilmiş kateqoriyanın son əməliyyatı silinibsə, filtr ilişib qalmasın
    LaunchedEffect(categories) { if (category !in categories) category = null }
    val names = categories.associateWith { categoryName(it) }
    val now = System.currentTimeMillis()
    val range = remember(period, offset, all) { period.range(now, offset) }
    val shown = remember(all, range, type, category, query, names) {
        all.filter {
            it.time in range && (type == null || it.type == type) && (category == null || it.category == category) &&
                (query.isBlank() || it.matches(query.trim(), names[it.category].orEmpty()))
        }
    }
    val days = remember(shown) { shown.groupBy { Period.DAY.range(it.time).start }.toList() }
    val monthSpent = remember(all) {
        Period.MONTH.range(now).let { r -> all.filter { it.time in r }.total(TxnType.EXPENSE) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
        item { ScanButtons(scanner, !busy, voice) }
        item { VoicePreview(vm) }
        item { SearchField(query) { query = it } }
        item {
            ChipRow(Period.entries, period, { periodName(it) }, Modifier.padding(top = 8.dp)) { period = it; offset = 0 }
        }
        if (period != Period.ALL) item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ offset-- }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.previous))
                }
                Text(rangeText(period, range), Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
                IconButton({ offset++ }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.next))
                }
            }
        }
        item {
            ChipRow(
                listOf(null, TxnType.INCOME, TxnType.EXPENSE), type,
                {
                    stringResource(
                        when (it) {
                            null -> R.string.all
                            TxnType.INCOME -> R.string.income
                            TxnType.EXPENSE -> R.string.expense
                        },
                    )
                },
            ) { type = it }
        }
        if (categories.size > 1) item {
            ChipRow(
                listOf<String?>(null) + categories, category,
                { if (it == null) stringResource(R.string.all_categories) else names[it].orEmpty() },
            ) { category = it }
        }
        item { TotalsCard(shown.total(TxnType.INCOME), shown.total(TxnType.EXPENSE)) }
        if (settings.budget > 0 && period == Period.MONTH && offset == 0) item { BudgetCard(monthSpent, settings.budget) }

        val byCategory = shown.filter { it.type == TxnType.EXPENSE }.groupBy { it.category }
            .mapValues { it.value.total(TxnType.EXPENSE) }.toList().sortedByDescending { it.second }
        if (byCategory.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.by_category)) }
            item { CategoryChart(byCategory) }
        }
        if (shown.isEmpty()) item { NothingFound() }
        days.forEach { (day, list) ->
            item(key = "d$day") { SectionTitle(dateText(day, "EEEEdMMMM"), Modifier.animateItem()) }
            items(list, key = { it.id }) { TxnRow(it, Modifier.animateItem()) { onEdit(it.id) } }
        }
    }
}

private fun Txn.matches(query: String, categoryName: String) =
    note.contains(query, true) || categoryName.contains(query, true) ||
        amountToInput(amount).contains(query.replace(',', '.'))

@Composable
private fun periodName(period: Period) = stringResource(
    when (period) {
        Period.DAY -> R.string.period_day
        Period.WEEK -> R.string.period_week
        Period.MONTH -> R.string.period_month
        Period.YEAR -> R.string.period_year
        Period.ALL -> R.string.all
    },
)

@Composable
private fun rangeText(period: Period, range: DateRange): String = when (period) {
    Period.DAY -> dateText(range.start)
    Period.WEEK -> "${dateText(range.start, "dMMM")} – ${dateText(range.end - 1, "dMMM")}"
    Period.MONTH -> dateText(range.start, "LLLLyyyy")
    else -> dateText(range.start, "yyyy")
}

@Composable
private fun TotalsCard(income: Long, expense: Long) = Card(
    Modifier.fillMaxWidth().padding(top = 8.dp),
    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
        border = cardBorder(),
) {
    val colors = LocalMoneyColors.current
    val balance = income - expense
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TotalLine(stringResource(R.string.income), "+" + money(income), colors.income)
        TotalLine(stringResource(R.string.expense), "−" + money(expense), colors.expense)
        TotalLine(
            stringResource(R.string.difference), (if (balance < 0) "−" else "") + money(kotlin.math.abs(balance)),
            MaterialTheme.colorScheme.onSurface, bold = true,
        )
    }
}

@Composable
private fun TotalLine(label: String, value: String, color: Color, bold: Boolean = false) = Row {
    val weight = if (bold) FontWeight.Bold else FontWeight.Medium
    Text(label, Modifier.weight(1f), fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    Text(value, color = color, style = MaterialTheme.typography.bodyLarge.tabular, fontWeight = weight)
}

/** Kateqoriyalar üzrə üfüqi bar diaqram (ən böyükdən kiçiyə). */
/** Kateqoriyalar: donut diaqram və yanında faiz siyahısı. */
@Composable
private fun CategoryChart(data: List<Pair<String, Long>>) = Card(
    Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow), border = cardBorder(),
) {
    val total = data.sumOf { it.second }.coerceAtLeast(1)
    val shown = if (data.size <= CategoryPalette.size) data
    else data.take(CategoryPalette.size - 1) + ("other" to data.drop(CategoryPalette.size - 1).sumOf { it.second })
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Donut(shown.mapIndexed { i, (_, v) -> v to CategoryPalette[i] }) {
            Text(money(total), style = MaterialTheme.typography.labelMedium.tabular, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            shown.forEachIndexed { i, (key, value) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(CategoryPalette[i]))
                    Text(categoryName(key), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    Text("${value * 100 / total}%", style = MaterialTheme.typography.bodySmall.tabular, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Səsli ödənişin necə başa düşüldüyünü göstərən çip: [50 ₼ · Xərc · Market]. */
@Composable
private fun VoicePreview(vm: MainViewModel) {
    val last by vm.lastVoice.collectAsStateWithLifecycle()
    val example = stringResource(R.string.voice_example)
    val parsed = last ?: remember(example) { VoiceParser.parse(example) }
    val colors = LocalMoneyColors.current
    val type = parsed.type ?: TxnType.EXPENSE
    val color = if (type == TxnType.INCOME) colors.income else colors.expense
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (last == null) "«$example» → " else "", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            listOfNotNull(
                parsed.amount?.let { money(it) } ?: "?",
                stringResource(if (type == TxnType.INCOME) R.string.income else R.string.expense),
                parsed.title.takeIf { it.isNotBlank() },
            ).joinToString(" · "),
            Modifier.border(1.dp, color.copy(alpha = 0.6f), CircleShape).background(color.copy(alpha = 0.1f), CircleShape)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium.tabular, color = color, maxLines = 1,
        )
    }
}
