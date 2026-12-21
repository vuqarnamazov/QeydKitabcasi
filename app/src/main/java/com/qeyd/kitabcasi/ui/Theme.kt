package com.qeyd.kitabcasi.ui

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.qeyd.kitabcasi.data.Settings
import com.qeyd.kitabcasi.data.ThemeMode

/** "Təmiz Neon": qaranlıqda antrasit fon, açıqda fil sümüyü. Vurğu: göy-firuzəyi və bənövşəyi. */
val NeonCyan = Color(0xFF38BDF8)
val NeonViolet = Color(0xFF818CF8)

private val Light = lightColorScheme(
    primary = Color(0xFF0284C7), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF2FD), onPrimaryContainer = Color(0xFF08344F),
    secondary = Color(0xFF6366F1), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E7FD), onSecondaryContainer = Color(0xFF26286B),
    background = Color(0xFFFAF8F3), onBackground = Color(0xFF1A1C21),
    surface = Color(0xFFFAF8F3), onSurface = Color(0xFF1A1C21),
    surfaceVariant = Color(0xFFEDE9E0), onSurfaceVariant = Color(0xFF5E6270),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF3F0E8), surfaceContainerHigh = Color(0xFFEDE9E0),
    surfaceContainerHighest = Color(0xFFE7E2D8),
    outline = Color(0xFF8A8F9C), outlineVariant = Color(0xFFE7E2D8),
    error = Color(0xFFE11D48), onError = Color.White,
)

private val Dark = darkColorScheme(
    primary = NeonCyan, onPrimary = Color(0xFF0F1115),
    primaryContainer = Color(0xFF0E3A52), onPrimaryContainer = Color(0xFFD6F1FE),
    secondary = NeonViolet, onSecondary = Color(0xFF0F1115),
    secondaryContainer = Color(0xFF2A2D5C), onSecondaryContainer = Color(0xFFE2E4FF),
    background = Color(0xFF0F1115), onBackground = Color(0xFFE6E8EE),
    surface = Color(0xFF0F1115), onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF252A34), onSurfaceVariant = Color(0xFF9AA1B0),
    surfaceContainerLowest = Color(0xFF0B0D10), surfaceContainerLow = Color(0xFF171A21),
    surfaceContainer = Color(0xFF13161C), surfaceContainerHigh = Color(0xFF1E222B),
    surfaceContainerHighest = Color(0xFF262B36),
    outline = Color(0xFF5C6372), outlineVariant = Color(0xFF252A34),
    error = Color(0xFFF43F5E), onError = Color(0xFF0F1115),
)

/** Donut diaqramın kateqoriya rəngləri. */
val CategoryPalette = listOf(
    NeonCyan, NeonViolet, Color(0xFFF59E0B), Color(0xFF22C55E), Color(0xFFF43F5E),
    Color(0xFF2DD4BF), Color(0xFFE879F9), Color(0xFFFB923C), Color(0xFF94A3B8),
)

/** Azərbaycan hərfləri (ə, ğ, ş, ç) sıxılmasın deyə sətir aralığı bir az geniş. */
private val AppTypography = Typography().let {
    it.copy(
        titleLarge = it.titleLarge.copy(lineHeight = 30.sp),
        titleMedium = it.titleMedium.copy(lineHeight = 24.sp),
        bodyLarge = it.bodyLarge.copy(lineHeight = 25.sp),
        bodyMedium = it.bodyMedium.copy(lineHeight = 21.sp),
        bodySmall = it.bodySmall.copy(lineHeight = 18.sp),
        labelLarge = it.labelLarge.copy(lineHeight = 20.sp),
    )
}

/** Kartların nazik haşiyəsi. */
@Composable
fun cardBorder() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

/** Gəlir və xərc üçün ayrıca rənglər (Material sxemində yoxdur). */
@Immutable
data class MoneyColors(val income: Color, val expense: Color, val warning: Color)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(Color.Green, Color.Red, Color.Yellow) }
val LocalCurrency = staticCompositionLocalOf { "₼" }

@Composable
fun QeydTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    SideEffect {
        // Status sətrindəki ikonlar seçilmiş rejimə uyğun rəngdə olsun
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val money = if (dark) MoneyColors(Color(0xFF22C55E), Color(0xFFF43F5E), Color(0xFFF59E0B))
    else MoneyColors(Color(0xFF15803D), Color(0xFFE11D48), Color(0xFFB45309))
    CompositionLocalProvider(LocalMoneyColors provides money, LocalCurrency provides settings.currency) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            shapes = Shapes(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(24.dp),
            ),
            typography = AppTypography,
            content = content,
        )
    }
}
