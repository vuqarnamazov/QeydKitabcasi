package com.qeyd.kitabcasi.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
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
import androidx.core.view.WindowCompat
import com.qeyd.kitabcasi.data.Settings
import com.qeyd.kitabcasi.data.ThemeMode

/** Rəng palitrası: köhnə ikonun göy-bənövşəyi "mürəkkəb" rəngi əsas götürülüb. */
private val Light = lightColorScheme(
    primary = Color(0xFF3949AB), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E3FA), onPrimaryContainer = Color(0xFF1B2566),
    secondary = Color(0xFF515A7A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E5F3), onSecondaryContainer = Color(0xFF252C47),
    background = Color(0xFFF5F6FB), onBackground = Color(0xFF191C28),
    surface = Color(0xFFF5F6FB), onSurface = Color(0xFF191C28),
    surfaceVariant = Color(0xFFE6E8F1), onSurfaceVariant = Color(0xFF555B70),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFECEEF6), surfaceContainerHigh = Color(0xFFE8EAF3),
    surfaceContainerHighest = Color(0xFFE2E5EF),
    outline = Color(0xFF7C8299), outlineVariant = Color(0xFFD3D7E5),
    error = Color(0xFFBA2D3E), onError = Color.White,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB4BEFF), onPrimary = Color(0xFF1B2566),
    primaryContainer = Color(0xFF303C8C), onPrimaryContainer = Color(0xFFE0E3FA),
    secondary = Color(0xFFBEC4DE), onSecondary = Color(0xFF282E45),
    secondaryContainer = Color(0xFF333A56), onSecondaryContainer = Color(0xFFDDE1F5),
    background = Color(0xFF11131C), onBackground = Color(0xFFE5E7F2),
    surface = Color(0xFF11131C), onSurface = Color(0xFFE5E7F2),
    surfaceVariant = Color(0xFF2A2E3E), onSurfaceVariant = Color(0xFFB0B5CA),
    surfaceContainerLowest = Color(0xFF0C0E15), surfaceContainerLow = Color(0xFF1A1D29),
    surfaceContainer = Color(0xFF1D202D), surfaceContainerHigh = Color(0xFF262A39),
    surfaceContainerHighest = Color(0xFF313546),
    outline = Color(0xFF888EA5), outlineVariant = Color(0xFF363B4E),
    error = Color(0xFFFF9AA2), onError = Color(0xFF5B0D18),
)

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
    val money = if (dark) MoneyColors(Color(0xFF6FD6A0), Color(0xFFFF9AA2), Color(0xFFFFC76B))
    else MoneyColors(Color(0xFF14774A), Color(0xFFBA2D3E), Color(0xFF9A5B00))
    CompositionLocalProvider(LocalMoneyColors provides money, LocalCurrency provides settings.currency) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            shapes = Shapes(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(24.dp),
            ),
            content = content,
        )
    }
}
