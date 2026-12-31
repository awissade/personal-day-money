package com.personal.daymoney.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.personal.daymoney.domain.model.ThemeMode

data class SemanticFinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val pendingBill: Color,
    val pendingBillContainer: Color,
    val paidBill: Color,
    val paidBillContainer: Color
)

val LocalFinanceColors = staticCompositionLocalOf {
    SemanticFinanceColors(
        income = Color(0xFF157F5F),
        incomeContainer = Color(0xFFDDF5EC),
        expense = Color(0xFFC2412D),
        expenseContainer = Color(0xFFFCE6E2),
        pendingBill = Color(0xFFB4690E),
        pendingBillContainer = Color(0xFFFFF1D6),
        paidBill = Color(0xFF157F5F),
        paidBillContainer = Color(0xFFDDF5EC)
    )
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F5C6E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2EEF5),
    onPrimaryContainer = Color(0xFF052B35),
    secondary = Color(0xFF2B6F63),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5EFE9),
    onSecondaryContainer = Color(0xFF0B2E28),
    tertiary = Color(0xFFB4690E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFECCB),
    onTertiaryContainer = Color(0xFF3A1F00),
    background = Color(0xFFF5F7F9),
    onBackground = Color(0xFF131C21),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF131C21),
    surfaceVariant = Color(0xFFE7EEF2),
    onSurfaceVariant = Color(0xFF475862),
    outline = Color(0xFF8A9CA6),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6CD2E8),
    onPrimary = Color(0xFF003542),
    primaryContainer = Color(0xFF0E4A5A),
    onPrimaryContainer = Color(0xFFC4F0FB),
    secondary = Color(0xFF7FD8C6),
    onSecondary = Color(0xFF00382E),
    secondaryContainer = Color(0xFF174E44),
    onSecondaryContainer = Color(0xFFB8F3E6),
    tertiary = Color(0xFFF5B65B),
    onTertiary = Color(0xFF462A00),
    tertiaryContainer = Color(0xFF623D00),
    onTertiaryContainer = Color(0xFFFFDDB4),
    background = Color(0xFF0D1317),
    onBackground = Color(0xFFE2EBF0),
    surface = Color(0xFF151E24),
    onSurface = Color(0xFFE2EBF0),
    surfaceVariant = Color(0xFF212E36),
    onSurfaceVariant = Color(0xFFA6B8C2),
    outline = Color(0xFF5D707B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val LightFinanceColors = SemanticFinanceColors(
    income = Color(0xFF137A5B),
    incomeContainer = Color(0xFFDDF5EC),
    expense = Color(0xFFC23F2B),
    expenseContainer = Color(0xFFFCE5E1),
    pendingBill = Color(0xFFB36709),
    pendingBillContainer = Color(0xFFFFEFC9),
    paidBill = Color(0xFF137A5B),
    paidBillContainer = Color(0xFFDDF5EC)
)

private val DarkFinanceColors = SemanticFinanceColors(
    income = Color(0xFF58DFB1),
    incomeContainer = Color(0xFF113D30),
    expense = Color(0xFFFF8A75),
    expenseContainer = Color(0xFF451B14),
    pendingBill = Color(0xFFF6BC66),
    pendingBillContainer = Color(0xFF46300C),
    paidBill = Color(0xFF58DFB1),
    paidBillContainer = Color(0xFF113D30)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun DayMoneyTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.FOLLOW_SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDarkTheme) DarkColors else LightColors
    val financeColors = if (useDarkTheme) DarkFinanceColors else LightFinanceColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.surface.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDarkTheme
            controller.isAppearanceLightNavigationBars = !useDarkTheme
        }
    }

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content
        )
    }
}
