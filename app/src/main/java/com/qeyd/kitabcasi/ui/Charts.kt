package com.qeyd.kitabcasi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Açılanda 0-dan dəyərə qədər dolan animasiya. */
@Composable
private fun grow(key: Any?): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(key) { a.animateTo(1f, tween(700)) }
    return a.value
}

/**
 * Büdcə halqası: dolu hissə xərclənən paydır, 80% (kəhrəba) və 100% (qırmızı) nişanları var.
 * 100%-i keçəndə halqa qırmızı olur və yanır.
 */
@Composable
fun BudgetRing(fraction: Float, size: Dp = 148.dp, center: @Composable () -> Unit) {
    val colors = LocalMoneyColors.current
    val track = MaterialTheme.colorScheme.outlineVariant
    val p = grow(fraction)
    val color = when {
        fraction > 1f -> colors.expense
        fraction >= 0.8f -> colors.warning
        else -> NeonCyan
    }
    Box(
        Modifier.size(size).then(if (fraction > 1f) Modifier.glow(0.8f, 10.dp, color = colors.expense) else Modifier),
        Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2 + 4.dp.toPx()
            val arcSize = Size(this.size.width - 2 * inset, this.size.height - 2 * inset)
            val topLeft = Offset(inset, inset)
            drawArc(track, -90f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                color, -90f, 360f * (fraction.coerceIn(0f, 1f) * p), false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            // Nişanlar: 80% və 100% (yuxarı)
            val r = arcSize.width / 2
            val c = Offset(this.size.width / 2, this.size.height / 2)
            listOf(0.8f to colors.warning, 1f to colors.expense).forEach { (at, tick) ->
                val angle = Math.toRadians((-90 + 360 * at).toDouble())
                val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                drawLine(tick, c + dir * (r - stroke), c + dir * (r + stroke), 3.dp.toPx(), StrokeCap.Round)
            }
        }
        center()
    }
}

/** Donut diaqram: [parts] dəyər və rəng cütləri. */
@Composable
fun Donut(parts: List<Pair<Long, Color>>, size: Dp = 132.dp, center: @Composable () -> Unit = {}) {
    val total = parts.sumOf { it.first }.coerceAtLeast(1).toFloat()
    val p = grow(parts)
    Box(Modifier.size(size), Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            var start = 0f
            rotate(-90f) {
                parts.forEach { (value, color) ->
                    val sweep = 360f * value / total * p
                    // Hissələr arasında nazik boşluq
                    drawArc(color, start, (sweep - 2f).coerceAtLeast(0.5f), false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    start += sweep
                }
            }
        }
        center()
    }
}

/** Səsli qeydin dalğa görünüşü. Hündürlüklər qeydə görə sabitdir. */
@Composable
fun Waveform(seed: Long, modifier: Modifier = Modifier, color: Color = NeonViolet) = Canvas(modifier) {
    val bars = 28
    val gap = 2.dp.toPx()
    val w = (size.width - gap * (bars - 1)) / bars
    var x = seed * 2654435761L
    for (i in 0 until bars) {
        x = x * 6364136223846793005L + 1442695040888963407L
        val h = (0.25f + ((x ushr 33) % 1000) / 1000f * 0.75f) * size.height
        val left = i * (w + gap)
        drawLine(color, Offset(left + w / 2, (size.height - h) / 2), Offset(left + w / 2, (size.height + h) / 2), w, StrokeCap.Round)
    }
}

/** Halqanın ortasındakı faiz yazısı. */
@Composable
fun RingLabel(top: String, bottom: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(top, style = MaterialTheme.typography.headlineSmall.tabular, fontWeight = FontWeight.Bold)
    Text(bottom, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
