package com.qeyd.kitabcasi.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** İşıqlı düymələrin rəngləri: ağ yazı hər iki rejimdə aydın oxunur. */
val GlowColor = Color(0xFF4F74FF)
val GlowBrush = Brush.linearGradient(listOf(Color(0xFF3949AB), Color(0xFF3D63E8)))

/** Elementin ətrafına yumşaq işıq çəkir (bütün Android versiyalarında eyni görünür). */
fun Modifier.glow(strength: Float = 1f, radius: Dp = 12.dp, corner: Dp = 100.dp, color: Color = GlowColor) = drawBehind {
    val steps = 10
    for (i in 1..steps) {
        val grow = radius.toPx() * i / steps
        val r = (corner.toPx() + grow).coerceAtMost(size.minDimension / 2 + grow)
        drawRoundRect(
            color.copy(alpha = (0.075f * strength).coerceIn(0f, 1f)),
            Offset(-grow, -grow), Size(size.width + 2 * grow, size.height + 2 * grow), CornerRadius(r),
        )
    }
}

/** Əsas işıqlı düymə. Basanda işıq güclənir. */
@Composable
fun GlowButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val strength by animateFloatAsState(if (!enabled) 0f else if (pressed) 2f else 1f, label = "glow")
    val scheme = MaterialTheme.colorScheme
    val shape = CircleShape
    CompositionLocalProvider(LocalContentColor provides if (enabled) Color.White else scheme.onSurfaceVariant) {
        Row(
            modifier.glow(strength).clip(shape)
                .then(if (enabled) Modifier.background(GlowBrush) else Modifier.background(scheme.surfaceVariant))
                .clickable(source, androidx.compose.material3.ripple(), enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(20.dp))
            Text(
                text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
