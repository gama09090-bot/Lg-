package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val AmoledDarkColorScheme = darkColorScheme(
    primary = PrecisionCrimson,
    onPrimary = TitaniumWhite,
    primaryContainer = PrecisionCrimsonDim,
    onPrimaryContainer = TitaniumWhite,
    secondary = KeyBlue,
    onSecondary = TitaniumWhite,
    secondaryContainer = GraphiteElevated,
    onSecondaryContainer = TitaniumWhite,
    tertiary = StatusGreen,
    onTertiary = AmoledBlack,
    tertiaryContainer = StatusGreenContainer,
    onTertiaryContainer = StatusGreen,
    background = AmoledBlack,
    onBackground = TitaniumWhite,
    surface = AmoledBlack,
    onSurface = TitaniumWhite,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = TitaniumSilver,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = ObsidianBase,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteSurface,
    surfaceContainerHighest = GraphiteElevated,
    outline = MachinedBorder,
    outlineVariant = MachinedBorderSubtle,
    error = StatusRed,
    onError = TitaniumWhite,
    errorContainer = StatusRedContainer,
    onErrorContainer = StatusRed
)

val RemoteShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LgRemoteProTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = AmoledDarkColorScheme,
        typography = RemoteTypography,
        shapes = RemoteShapes,
        content = content
    )
}
