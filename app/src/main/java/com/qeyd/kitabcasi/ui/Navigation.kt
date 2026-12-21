package com.qeyd.kitabcasi.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.qeyd.kitabcasi.R
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Alt menyu: işıqlı nişan ekranla birlikdə sürüşür.
 * Düyməyə toxunmaq da, nişanı barmaqla sağa-sola çəkmək də olar.
 */
@Composable
fun SlidingNavBar(pager: PagerState) {
    val scope = rememberCoroutineScope()
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        BoxWithConstraints(Modifier.navigationBarsPadding().fillMaxWidth().height(80.dp)) {
            val itemWidth = maxWidth / Tab.entries.size
            val itemPx = with(LocalDensity.current) { itemWidth.toPx() }
            val drag = rememberDraggableState { delta ->
                // Nişanın 1 addımı = 1 tam ekran
                pager.dispatchRawDelta(delta * pager.layoutInfo.pageSize / itemPx)
            }
            Box(
                Modifier.offset { IntOffset(((pager.currentPage + pager.currentPageOffsetFraction) * itemPx).roundToInt(), 0) }
                    .size(itemWidth, 80.dp),
                Alignment.BottomCenter,
            ) {
                // Aktiv bölmənin altında neon xətt
                Box(Modifier.padding(bottom = 8.dp).size(32.dp, 3.dp).glow(1f, 6.dp).background(GlowBrush, CircleShape))
            }
            Row(
                Modifier.selectableGroup().draggable(
                    drag, Orientation.Horizontal,
                    onDragStopped = { pager.animateScrollToPage(pager.currentPage) },
                ),
            ) {
                Tab.entries.forEach { tab ->
                    val selected = pager.currentPage == tab.ordinal
                    val scheme = MaterialTheme.colorScheme
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .selectable(selected, remember { MutableInteractionSource() }, null, role = Role.Tab) {
                                scope.launch { pager.animateScrollToPage(tab.ordinal) }
                            }.padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            Modifier.size(32.dp).then(if (selected) Modifier.glow(0.5f, 8.dp, 16.dp) else Modifier),
                            Alignment.Center,
                        ) {
                            Icon(tab.icon, null, tint = if (selected) scheme.primary else scheme.onSurfaceVariant)
                        }
                        Text(
                            stringResource(tab.title), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

/** İşıqlı "+" düyməsi. Məbləğin üstünü örtəndə barmaqla başqa yerə çəkmək olar. */
@Composable
fun AddButton(tab: Tab, onReminder: () -> Unit, onTxn: () -> Unit, onNote: () -> Unit, onScan: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var x by rememberSaveable { mutableFloatStateOf(0f) }
    var y by rememberSaveable { mutableFloatStateOf(0f) }
    val screen = LocalConfiguration.current
    val density = LocalDensity.current
    // Ekrandan kənara çıxmasın
    val minX = -with(density) { (screen.screenWidthDp - 88).dp.toPx() }
    val minY = -with(density) { (screen.screenHeightDp - 260).coerceAtLeast(0).dp.toPx() }
    // Buraxılanda ən yaxın kənara (sol və ya sağ) yumşaq yapışır
    var dragging by remember { mutableStateOf(false) }
    val shownX by animateFloatAsState(
        x.coerceIn(minX, 0f), if (dragging) snap() else spring(dampingRatio = 0.7f, stiffness = 400f), label = "fabX",
    )
    Box(Modifier.offset { IntOffset(shownX.roundToInt(), y.coerceIn(minY, 0f).roundToInt()) }) {
        Box(
            Modifier.size(60.dp).glow(1.2f, 14.dp).clip(CircleShape).background(GlowBrush)
                .pointerInput(minX, minY) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false; x = if (x < minX / 2) minX else 0f },
                        onDragCancel = { dragging = false; x = if (x < minX / 2) minX else 0f },
                    ) { change, delta ->
                        change.consume()
                        x = (x + delta.x).coerceIn(minX, 0f)
                        y = (y + delta.y).coerceIn(minY, 0f)
                    }
                }
                .clickable(role = Role.Button) {
                    when (tab) {
                        Tab.REMINDERS -> onReminder()
                        Tab.NOTES -> onNote()
                        Tab.FINANCE -> onTxn()
                        else -> menu = true
                    }
                },
            Alignment.Center,
        ) { Icon(Icons.Filled.Add, stringResource(R.string.add), Modifier.size(28.dp), OnGlow) }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem(
                { Text(stringResource(R.string.scan_receipt)) }, { menu = false; onScan() },
                leadingIcon = { Icon(Icons.Outlined.DocumentScanner, null) },
            )
            DropdownMenuItem(
                { Text(stringResource(R.string.new_txn)) }, { menu = false; onTxn() },
                leadingIcon = { Icon(Tab.FINANCE.icon, null) },
            )
            DropdownMenuItem(
                { Text(stringResource(R.string.new_note)) }, { menu = false; onNote() },
                leadingIcon = { Icon(Tab.NOTES.icon, null) },
            )
            DropdownMenuItem(
                { Text(stringResource(R.string.new_reminder)) }, { menu = false; onReminder() },
                leadingIcon = { Icon(Tab.REMINDERS.icon, null) },
            )
        }
    }
}
