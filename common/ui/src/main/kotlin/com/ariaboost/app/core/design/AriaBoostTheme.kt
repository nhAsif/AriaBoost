package com.ariaboost.app.common.ui

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalReducedMotion = staticCompositionLocalOf { false }

@Immutable
data class AriaBoostExtendedColors(
    val success: Color = Color(0xFF15803D),
    val successContainer: Color = Color(0xFFDCFCE7),
    val onSuccessContainer: Color = Color(0xFF14532D),
    val monoPrimary: Color = Color(0xFF3925D0),
)

val LocalAriaBoostColors = staticCompositionLocalOf { AriaBoostExtendedColors() }

object AriaBoostSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 24.dp
    val Xxl = 32.dp
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF3925D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF5346E8),
    onPrimaryContainer = Color(0xFFDDDAFF),
    secondary = Color(0xFF59569D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB5B1FE),
    onSecondaryContainer = Color(0xFF444185),
    tertiary = Color(0xFF803000),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFA74100),
    onTertiaryContainer = Color(0xFFFFD4C2),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    background = Color(0xFFFCF8FF),
    onBackground = Color(0xFF1B1B24),
    surface = Color(0xFFFCF8FF),
    onSurface = Color(0xFF1B1B24),
    surfaceDim = Color(0xFFDCD8E5),
    surfaceBright = Color(0xFFFCF8FF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F2FF),
    surfaceContainer = Color(0xFFF0ECF9),
    surfaceContainerHigh = Color(0xFFEAE6F4),
    surfaceContainerHighest = Color(0xFFE4E1EE),
    surfaceVariant = Color(0xFFE4E0F4),
    onSurfaceVariant = Color(0xFF464555),
    outline = Color(0xFF777587),
    outlineVariant = Color(0xFFC7C4D8),
    inverseSurface = Color(0xFF302F39),
    inverseOnSurface = Color(0xFFF3EFFC),
    inversePrimary = Color(0xFFC4C0FF),
    scrim = Color(0xFF000000),
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFC4C0FF),
    onPrimary = Color(0xFF2100A4),
    primaryContainer = Color(0xFF5346E8),
    onPrimaryContainer = Color(0xFFDDDAFF),
    secondary = Color(0xFFC4C0FF),
    onSecondary = Color(0xFF2B276B),
    secondaryContainer = Color(0xFF413E83),
    onSecondaryContainer = Color(0xFFB1ADFA),
    tertiary = Color(0xFFFFB595),
    onTertiary = Color(0xFF571E00),
    tertiaryContainer = Color(0xFFA74100),
    onTertiaryContainer = Color(0xFFFFD4C2),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF13121B),
    onBackground = Color(0xFFE4E1EE),
    surface = Color(0xFF13121B),
    onSurface = Color(0xFFE4E1EE),
    surfaceDim = Color(0xFF13121B),
    surfaceBright = Color(0xFF393842),
    surfaceContainerLowest = Color(0xFF0E0D16),
    surfaceContainerLow = Color(0xFF1B1B24),
    surfaceContainer = Color(0xFF1F1F28),
    surfaceContainerHigh = Color(0xFF2A2933),
    surfaceContainerHighest = Color(0xFF35343E),
    surfaceVariant = Color(0xFF464555),
    onSurfaceVariant = Color(0xFFC7C4D8),
    outline = Color(0xFF918FA1),
    outlineVariant = Color(0xFF464555),
    inverseSurface = Color(0xFFE4E1EE),
    inverseOnSurface = Color(0xFF302F39),
    inversePrimary = Color(0xFF5042E5),
    scrim = Color(0xFF000000),
)

private val DisplayFontFamily = FontFamily.SansSerif
private val BodyFontFamily = FontFamily.SansSerif
val AriaBoostMonoFamily = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
    Font(R.font.ibm_plex_mono_semibold, FontWeight.SemiBold),
)

// Expressive typography matching ariaboost_design_system.md
private val AriaBoostTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.75).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

// Expressive shape tokens matching ariaboost_design_system.md
val AriaBoostShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object AriaBoostCornerRadius {
    val Sm = RoundedCornerShape(8.dp)
    val Default = RoundedCornerShape(12.dp)
    val Md = RoundedCornerShape(16.dp)
    val Lg = RoundedCornerShape(20.dp)
    val Xl = RoundedCornerShape(24.dp)
    val Xxl = RoundedCornerShape(28.dp)
    val Full = RoundedCornerShape(percent = 50)
}

object AriaBoostMonoStyle {
    val Md = TextStyle(
        fontFamily = AriaBoostMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
    val Sm = TextStyle(
        fontFamily = AriaBoostMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum",
    )
}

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
    dynamicColor: Boolean = false,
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

    val extendedColors = remember(darkTheme, colorScheme.primary) {
        AriaBoostExtendedColors(
            success = Color(0xFF15803D),
            successContainer = Color(0xFFDCFCE7),
            onSuccessContainer = Color(0xFF14532D),
            monoPrimary = colorScheme.primary,
        )
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalAriaBoostColors provides extendedColors,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = AriaBoostTypography,
            shapes = AriaBoostShapes,
            content = content,
        )
    }
}
