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
data class AttendanceStatusColors(
    val safe: Color,
    val safeContainer: Color,
    val onSafeContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val cardBorder: Color,
)

private val LightAttendanceColors = AttendanceStatusColors(
    safe = SafeGreen,
    safeContainer = SafeGreenContainer,
    onSafeContainer = OnSafeGreenContainer,
    warning = WarningAmber,
    warningContainer = WarningAmberContainer,
    onWarningContainer = OnWarningAmberContainer,
    danger = DangerCrimson,
    dangerContainer = DangerCrimsonContainer,
    onDangerContainer = OnDangerCrimsonContainer,
    cardBorder = OutlineLight,
)

private val DarkAttendanceColors = AttendanceStatusColors(
    safe = SafeGreenDark,
    safeContainer = SafeGreenContainerDark,
    onSafeContainer = OnSafeGreenContainerDark,
    warning = WarningAmberDark,
    warningContainer = WarningAmberContainerDark,
    onWarningContainer = OnWarningAmberContainerDark,
    danger = DangerCrimsonDark,
    dangerContainer = DangerCrimsonContainerDark,
    onDangerContainer = OnDangerCrimsonContainerDark,
    cardBorder = OutlineDark,
)

val LocalAttendanceColors = staticCompositionLocalOf { LightAttendanceColors }

private val LightColorScheme = lightColorScheme(
    primary = AcademicNavy,
    onPrimary = Color.White,
    primaryContainer = AcademicIndigoContainer,
    onPrimaryContainer = AcademicOnIndigoContainer,
    secondary = AcademicCobalt,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = SafeGreen,
    onTertiary = Color.White,
    background = CanvasLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    error = DangerCrimson,
    onError = Color.White,
    errorContainer = DangerCrimsonContainer,
    onErrorContainer = OnDangerCrimsonContainer,
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyCobalt,
    onPrimary = Color(0xFF0B1120),
    primaryContainer = DeepNavyPrimary,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF93C5FD),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = SafeGreenDark,
    onTertiary = Color(0xFF064E3B),
    background = CanvasDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    error = DangerCrimsonDark,
    onError = Color(0xFF450A0A),
    errorContainer = DangerCrimsonContainerDark,
    onErrorContainer = OnDangerCrimsonContainerDark,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun Attend75Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkAttendanceColors else LightAttendanceColors

    CompositionLocalProvider(LocalAttendanceColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
