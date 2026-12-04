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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemeMode

private val OffChatDarkColorScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = Color(0xFF00241B),
    primaryContainer = MintContainerDark,
    onPrimaryContainer = MintContainerLight,
    secondary = SkySecondary,
    onSecondary = Color(0xFF00202E),
    secondaryContainer = SkyContainerDark,
    onSecondaryContainer = SkyContainerLight,
    tertiary = VioletTertiary,
    onTertiary = Color(0xFF121540),
    tertiaryContainer = VioletContainerDark,
    onTertiaryContainer = VioletContainerLight,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceElevated,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.5f),
    error = StatusError,
    onError = Color.White
)

private val OffChatLightColorScheme = lightColorScheme(
    primary = MintPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = MintContainerLight,
    onPrimaryContainer = Color(0xFF002D22),
    secondary = Color(0xFF0277BD),
    onSecondary = Color.White,
    secondaryContainer = SkyContainerLight,
    onSecondaryContainer = Color(0xFF00263B),
    tertiary = Color(0xFF4C53B5),
    onTertiary = Color.White,
    tertiaryContainer = VioletContainerLight,
    onTertiaryContainer = Color(0xFF181C4B),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurfaceElevated,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFDCE9F0),
    outline = LightOutline,
    outlineVariant = LightOutline.copy(alpha = 0.6f),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val OffChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun OffChatTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> OffChatDarkColorScheme
        else -> OffChatLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OffChatTypography,
        shapes = OffChatShapes,
        content = content
    )
}
