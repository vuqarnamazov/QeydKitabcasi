package com.qeyd.kitabcasi.ui

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.app
import com.qeyd.kitabcasi.data.Txn
import com.qeyd.kitabcasi.data.TxnType
import com.qeyd.kitabcasi.domain.Repeat
import com.qeyd.kitabcasi.domain.formatAmount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- Mətn formatları ----------

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** Məbləğ + valyuta, məsələn "1 234,50 ₼". */
@Composable
fun money(minor: Long): String = "${formatAmount(minor, currentLocale())} ${LocalCurrency.current}"

/** Rəqəmlər eyni enlikdə olsun ki, sütunlar düz dursun. */
val TextStyle.tabular: TextStyle get() = copy(fontFeatureSettings = "tnum")

@Composable
fun dateText(time: Long, skeleton: String = "dMMMMyyyy"): String {
    val locale = currentLocale()
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date(time))
}

@Composable
fun timeText(time: Long): String =
    dateText(time, if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hma")

@Composable
fun repeatName(repeat: Repeat): String = stringResource(
    when (repeat) {
        Repeat.NONE -> R.string.repeat_once
        Repeat.DAILY -> R.string.repeat_daily
        Repeat.WEEKLY -> R.string.repeat_weekly
        Repeat.MONTHLY -> R.string.repeat_monthly
        Repeat.YEARLY -> R.string.repeat_yearly
    },
)

@Composable
fun categoryName(key: String): String = when (key) {
    "general" -> R.string.cat_general
    "food" -> R.string.cat_food
    "transport" -> R.string.cat_transport
    "utilities" -> R.string.cat_utilities
    "home" -> R.string.cat_home
    "shopping" -> R.string.cat_shopping
    "fun" -> R.string.cat_fun
    "health" -> R.string.cat_health
    "education" -> R.string.cat_education
    "salary" -> R.string.cat_salary
    "gift" -> R.string.cat_gift
    "other" -> R.string.cat_other
    else -> null
}?.let { stringResource(it) } ?: key

private fun categoryIcon(key: String): ImageVector = when (key) {
    "general" -> Icons.Outlined.Wallet
    "food" -> Icons.Outlined.Restaurant
    "transport" -> Icons.Outlined.DirectionsBus
    "utilities" -> Icons.Outlined.Lightbulb
    "home" -> Icons.Outlined.Home
    "shopping" -> Icons.Outlined.ShoppingBag
    "fun" -> Icons.Outlined.SportsEsports
    "health" -> Icons.Outlined.LocalHospital
    "education" -> Icons.Outlined.School
    "salary" -> Icons.Outlined.Payments
    "gift" -> Icons.Outlined.CardGiftcard
    "other" -> Icons.Outlined.MoreHoriz
    else -> Icons.Outlined.Category
}

// ---------- Ümumi hissələr ----------

@Composable
fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

/** Boş siyahı ekranı: nə etmək lazım olduğunu deyir və düymə təklif edir. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) = Column(
    modifier.fillMaxWidth().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    IconBadge(icon, MaterialTheme.colorScheme.primary, 72)
    Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    Text(
        hint, Modifier.widthIn(max = 300.dp), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (action != null) GlowButton(action, onClick = onAction)
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Int = 44) = Box(
    Modifier.size(size.dp).clip(CircleShape).background(tint.copy(alpha = 0.12f)), Alignment.Center,
) { Icon(icon, null, Modifier.size((size / 2).dp), tint) }

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.padding(top = 20.dp, bottom = 8.dp), style = MaterialTheme.typography.titleMedium,
    fontWeight = FontWeight.SemiBold,
)

/** Yana sürüşən seçim düymələri (kiçik ekranda da sığır). */
@Composable
fun <T> ChipRow(
    items: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
    onSelect: (T) -> Unit,
) = Row(
    modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    items.forEach {
        // İşıqlı seçim: arxa fon parlaq, yazı ağ
        FilterChip(
            it == selected, { onSelect(it) }, { Text(label(it)) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                selectedLabelColor = MaterialTheme.colorScheme.primary,
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true, selected = it == selected,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                selectedBorderColor = MaterialTheme.colorScheme.primary, selectedBorderWidth = 1.5.dp,
            ),
        )
    }
    trailing()
}

/** Bir əməliyyat sətri. İşarə (+/−) da yazılır ki, məna yalnız rəngdən asılı olmasın. */
@Composable
fun TxnRow(item: Txn, modifier: Modifier = Modifier, showDate: Boolean = false, onClick: () -> Unit) {
    val income = item.type == TxnType.INCOME
    val colors = LocalMoneyColors.current
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(categoryIcon(item.category), if (income) colors.income else MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(
                item.note.ifBlank { categoryName(item.category) }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val parts = listOfNotNull(
                    categoryName(item.category).takeIf { item.note.isNotBlank() },
                    if (showDate) dateText(item.time, "dMMM") else timeText(item.time),
                )
                Text(
                    parts.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.repeat != Repeat.NONE) Icon(
                    Icons.Outlined.Repeat, repeatName(item.repeat), Modifier.size(14.dp),
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Skandan gələn əməliyyatda tapılan YEKUN göstərilir
            if (item.receipt.isNotBlank()) Text(
                stringResource(R.string.receipt_total, money(item.amount)), maxLines = 1,
                style = MaterialTheme.typography.labelSmall.tabular, color = LocalMoneyColors.current.expense,
            )
        }
        if (item.receipt.isNotBlank()) ReceiptImage(item.receipt, 120, Modifier.size(40.dp).clip(MaterialTheme.shapes.small))
        Text(
            (if (income) "+" else "−") + money(item.amount), maxLines = 1,
            style = MaterialTheme.typography.bodyLarge.tabular, fontWeight = FontWeight.SemiBold,
            color = if (income) colors.income else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Qəbz şəkli arxa planda açılır ki, siyahı ləngiməsin. */
@Composable
fun ReceiptImage(value: String, maxSize: Int, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop) {
    val files = LocalContext.current.app.files
    val bitmap: Bitmap? by loadBitmap(value) { files.loadReceipt(value, maxSize) }
    bitmap?.let { Image(it.asImageBitmap(), stringResource(R.string.receipt), modifier, contentScale = scale) }
}

@Composable
private fun loadBitmap(key: String, load: () -> Bitmap?): State<Bitmap?> =
    produceState<Bitmap?>(null, key) { value = withContext(Dispatchers.IO) { load() } }
