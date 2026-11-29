package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = OnIndigoDark,
    primaryContainer = IndigoContainerDark,
    onPrimaryContainer = OnIndigoContainerDark,
    secondary = CoralSecondaryDark,
    onSecondary = OnCoralDark,
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = OnCoralContainerDark,
    tertiary = MintTertiaryDark,
    onTertiary = OnMintDark,
    tertiaryContainer = MintContainerDark,
    onTertiaryContainer = OnMintContainerDark,
    background = WarmBackgroundDark,
    onBackground = OnWarmSurfaceDark,
    surface = WarmSurfaceDark,
    onSurface = OnWarmSurfaceDark,
    surfaceVariant = WarmContainerHighDark,
    onSurfaceVariant = OnWarmSurfaceVariantDark,
    surfaceContainerLowest = WarmBackgroundDark,
    surfaceContainerLow = WarmContainerLowDark,
    surfaceContainer = WarmContainerDark,
    surfaceContainerHigh = WarmContainerHighDark,
    surfaceContainerHighest = WarmContainerHighestDark,
    outline = WarmOutlineDark,
    outlineVariant = WarmOutlineVariantDark,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = OnIndigoLight,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = OnIndigoContainerLight,
    secondary = CoralSecondaryLight,
    onSecondary = OnCoralLight,
    secondaryContainer = CoralContainerLight,
    onSecondaryContainer = OnCoralContainerLight,
    tertiary = MintTertiaryLight,
    onTertiary = OnMintLight,
    tertiaryContainer = MintContainerLight,
    onTertiaryContainer = OnMintContainerLight,
    background = WarmBackgroundLight,
    onBackground = OnWarmSurfaceLight,
    surface = PureSurfaceLight,
    onSurface = OnWarmSurfaceLight,
    surfaceVariant = WarmContainerLowLight,
    onSurfaceVariant = OnWarmSurfaceVariantLight,
    surfaceContainerLowest = PureSurfaceLight,
    surfaceContainerLow = WarmContainerLowLight,
    surfaceContainer = WarmContainerLight,
    surfaceContainerHigh = WarmContainerHighLight,
    surfaceContainerHighest = WarmContainerHighestLight,
    outline = WarmOutlineLight,
    outlineVariant = WarmOutlineVariantLight,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

val NodeWardenShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(40.dp)
)

@Composable
fun NodeWardenTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = NodeWardenShapes,
        content = content
    )
}
