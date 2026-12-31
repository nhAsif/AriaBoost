package com.ariaboost.app.common.ui

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

val LocalReducedMotion = staticCompositionLocalOf { false }

object AriaBoostSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 24.dp
    val Xxl = 32.dp
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0B5E6F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBBEAF5),
    onPrimaryContainer = Color(0xFF003540),
    secondary = Color(0xFF3E565E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDE6EE),
    onSecondaryContainer = Color(0xFF142B32),
    tertiary = Color(0xFF7D541B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB5),
    onTertiaryContainer = Color(0xFF2D1700),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF6FAFB),
    onBackground = Color(0xFF171C1E),
    surface = Color(0xFFF6FAFB),
    onSurface = Color(0xFF171C1E),
    surfaceVariant = Color(0xFFDBE4E7),
    onSurfaceVariant = Color(0xFF3F484B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4F6),
    surfaceContainer = Color(0xFFEAEFF1),
    surfaceContainerHigh = Color(0xFFE4EAEC),
    surfaceContainerHighest = Color(0xFFDEE4E6),
    outline = Color(0xFF6F797C),
    outlineVariant = Color(0xFFBFC8CB),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7FD0E2),
    onPrimary = Color(0xFF003641),
    primaryContainer = Color(0xFF0E4C5B),
    onPrimaryContainer = Color(0xFFC0EDF8),
    secondary = Color(0xFFB1CAD2),
    onSecondary = Color(0xFF1B333A),
    secondaryContainer = Color(0xFF304951),
    onSecondaryContainer = Color(0xFFCDE6EE),
    tertiary = Color(0xFFF0BC78),
    onTertiary = Color(0xFF462A00),
    tertiaryContainer = Color(0xFF623F08),
    onTertiaryContainer = Color(0xFFFFDDB5),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    background = Color(0xFF101415),
    onBackground = Color(0xFFDFE3E5),
    surface = Color(0xFF101415),
    onSurface = Color(0xFFDFE3E5),
    surfaceVariant = Color(0xFF3F484B),
    onSurfaceVariant = Color(0xFFBFC8CB),
    surfaceContainerLowest = Color(0xFF0B0F10),
    surfaceContainerLow = Color(0xFF181C1E),
    surfaceContainer = Color(0xFF1C2122),
    surfaceContainerHigh = Color(0xFF262B2D),
    surfaceContainerHighest = Color(0xFF313638),
    outline = Color(0xFF899295),
    outlineVariant = Color(0xFF3F484B),
)

// Explicit FontFamily ensures Material 3 1.5.0 emphasized text styles use heavier weights.
private val AriaBoostTypography = Typography(fontFamily = FontFamily.SansSerif)

private fun isReducedMotionEnabled(context: Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AriaBoostTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = AriaBoostTypography,
            content = content,
        )
    }
}
