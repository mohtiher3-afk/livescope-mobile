package com.livescope.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

/**
 * LiveScope's M3 Expressive foundation: high-contrast color roles, deliberately varied
 * container shapes, and emphatic typography. The theme remains compatible with standard
 * Material 3 components, so it can adopt additional Expressive APIs as they stabilize.
 */
private val LiveScopeDarkColors = darkColorScheme(
    primary = Color(0xFF78E8FF),
    onPrimary = Color(0xFF003640),
    primaryContainer = Color(0xFF075563),
    onPrimaryContainer = Color(0xFFB5F3FF),
    secondary = Color(0xFFD4BBFF),
    onSecondary = Color(0xFF392064),
    secondaryContainer = Color(0xFF503A7A),
    onSecondaryContainer = Color(0xFFEEDFFF),
    tertiary = Color(0xFFB8F36B),
    onTertiary = Color(0xFF203700),
    tertiaryContainer = Color(0xFF3A5700),
    onTertiaryContainer = Color(0xFFD3FF91),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF080D14),
    onBackground = Color(0xFFE4F1F5),
    surface = Color(0xFF0D151E),
    onSurface = Color(0xFFE4F1F5),
    surfaceVariant = Color(0xFF1B2A35),
    onSurfaceVariant = Color(0xFFB8CBD2),
    outline = Color(0xFF8299A3)
)

private val LiveScopeLightColors = lightColorScheme(
    primary = Color(0xFF006879),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB5F3FF),
    onPrimaryContainer = Color(0xFF001F27),
    secondary = Color(0xFF68508F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEEDFFF),
    onSecondaryContainer = Color(0xFF24113F),
    tertiary = Color(0xFF537500),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3FF91),
    onTertiaryContainer = Color(0xFF172100),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF5FAFC),
    onBackground = Color(0xFF101D22),
    surface = Color(0xFFF5FAFC),
    onSurface = Color(0xFF101D22),
    surfaceVariant = Color(0xFFDCECF1),
    onSurfaceVariant = Color(0xFF3F4D52),
    outline = Color(0xFF6F7E83)
)

private val LiveScopeTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 39.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )
)

private val LiveScopeShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(42.dp)
)

@Composable
fun LiveScopeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isRtl: Boolean = false,
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme -> dynamicDarkColorScheme(context)
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> dynamicLightColorScheme(context)
        darkTheme -> LiveScopeDarkColors
        else -> LiveScopeLightColors
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LiveScopeTypography,
            shapes = LiveScopeShapes,
            content = content
        )
    }
}
