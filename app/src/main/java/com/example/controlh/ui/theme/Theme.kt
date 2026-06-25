package com.example.controlh.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary                = IosAccent,
    onPrimary              = Color(0xFF000000),
    primaryContainer       = IosAccentMuted,
    onPrimaryContainer     = IosAccent,

    secondary              = IosSuccess,
    onSecondary            = Color(0xFF000000),
    secondaryContainer     = Color(0xFF1A3D2B),
    onSecondaryContainer   = IosSuccess,

    tertiary               = IosWarning,
    onTertiary             = Color(0xFF000000),
    tertiaryContainer      = Color(0xFF3D2E00),
    onTertiaryContainer    = IosWarning,

    background             = IosBackground,
    onBackground           = IosForeground,

    surface                = IosSurface,
    onSurface              = IosForeground,
    surfaceVariant         = IosSurfaceHigh,
    onSurfaceVariant       = IosFgMuted,

    outline                = IosBorderLight,
    outlineVariant         = IosBorder,

    error                  = IosDanger,
    onError                = Color.White,
    errorContainer         = Color(0xFF3D0000),
    onErrorContainer       = IosDanger,

    surfaceContainer       = IosSurface,
    surfaceContainerHigh   = IosSurfaceHigh,
    surfaceContainerLow    = IosBackground,

    inverseSurface         = IosForeground,
    inverseOnSurface       = IosBackground,
    inversePrimary         = IosAccentMuted,

    scrim                  = Color(0x99000000),
)

@Composable
fun ControlHTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography  = Typography,
        content     = content
    )
}
