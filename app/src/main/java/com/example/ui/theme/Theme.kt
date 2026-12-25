package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FinanceColors(
    val profit: Color,
    val profitBg: Color,
    val due: Color,
    val dueBg: Color,
    val info: Color,
    val infoBg: Color,
    val subtleBorder: Color,
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceColors(
        profit = ProfitGreen,
        profitBg = ProfitGreenBg,
        due = DueCoral,
        dueBg = DueCoralBg,
        info = PriceDropTeal,
        infoBg = PriceDropTealBg,
        subtleBorder = OutlineSubtle,
    )
}

private val LightColors = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = GoldSecondary,
    onSecondary = Color.White,
    secondaryContainer = GoldContainer,
    onSecondaryContainer = OnGoldContainer,
    tertiary = SlateTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = OnSlateContainer,
    background = MintIvoryBg,
    onBackground = TextInk,
    surface = CardWhite,
    onSurface = TextInk,
    surfaceVariant = SoftSurface,
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = CardWhite,
    surfaceContainerLow = Color(0xFFF9FBFA),
    surfaceContainer = SoftSurface,
    surfaceContainerHigh = SoftSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD9E4DF),
    outline = OutlineSage,
    outlineVariant = OutlineSubtle,
    error = DueCoral,
    onError = Color.White,
    errorContainer = DueCoralBg,
    onErrorContainer = Color(0xFF6B1E16),
)

private val DarkColors = darkColorScheme(
    primary = EmeraldDarkPrimary,
    onPrimary = OnEmeraldDarkPrimary,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = OnEmeraldDarkContainer,
    secondary = GoldDarkSecondary,
    onSecondary = OnGoldDarkSecondary,
    secondaryContainer = GoldDarkContainer,
    onSecondaryContainer = OnGoldDarkContainer,
    tertiary = Color(0xFF7FD1DC),
    onTertiary = Color(0xFF00363D),
    tertiaryContainer = Color(0xFF104952),
    onTertiaryContainer = Color(0xFFC2F0F6),
    background = DarkPineBg,
    onBackground = DarkInk,
    surface = DarkPineSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkPineSurfaceHigh,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = Color(0xFF0F1B1A),
    surfaceContainerLow = DarkPineSurface,
    surfaceContainer = DarkPineSurfaceHigh,
    surfaceContainerHigh = Color(0xFF213734),
    surfaceContainerHighest = Color(0xFF2A4440),
    outline = DarkOutline,
    outlineVariant = Color(0xFF213633),
    error = DueCoralDark,
    onError = Color(0xFF690005),
    errorContainer = DueCoralDarkBg,
    onErrorContainer = Color(0xFFFFDAD6),
)

val DealerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DealerKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val financeColors = if (darkTheme) {
        FinanceColors(
            profit = ProfitGreenDark,
            profitBg = ProfitGreenDarkBg,
            due = DueCoralDark,
            dueBg = DueCoralDarkBg,
            info = Color(0xFF7FD1DC),
            infoBg = Color(0xFF103F47),
            subtleBorder = Color(0xFF243B37),
        )
    } else {
        FinanceColors(
            profit = ProfitGreen,
            profitBg = ProfitGreenBg,
            due = DueCoral,
            dueBg = DueCoralBg,
            info = PriceDropTeal,
            infoBg = PriceDropTealBg,
            subtleBorder = OutlineSubtle,
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = DealerTypography,
            shapes = DealerShapes,
            content = content,
        )
    }
}

object DealerTheme {
    val finance: FinanceColors
        @Composable get() = LocalFinanceColors.current
}
