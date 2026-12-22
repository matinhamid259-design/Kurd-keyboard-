package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.data.KeyboardTheme

private val BlackColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    primaryContainer = KeyBlack,
    onPrimaryContainer = PureWhite,
    secondary = PureWhite,
    onSecondary = PureBlack,
    secondaryContainer = CardBlack,
    onSecondaryContainer = PureWhite,
    tertiary = MutedOnBlack,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = SurfaceBlack,
    onSurface = PureWhite,
    surfaceVariant = CardBlack,
    onSurfaceVariant = MutedOnBlack,
    outline = BorderBlack,
    outlineVariant = BorderBlack
)

private val WhiteColorScheme = lightColorScheme(
    primary = PureBlack,
    onPrimary = PureWhite,
    primaryContainer = KeyWhite,
    onPrimaryContainer = PureBlack,
    secondary = PureBlack,
    onSecondary = PureWhite,
    secondaryContainer = CardWhite,
    onSecondaryContainer = PureBlack,
    tertiary = MutedOnWhite,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = PureBlack,
    surface = SurfaceWhite,
    onSurface = PureBlack,
    surfaceVariant = CardWhite,
    onSurfaceVariant = MutedOnWhite,
    outline = BorderWhite,
    outlineVariant = BorderWhite
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

@Composable
fun KurdKeyboardTheme(
    keyboardTheme: KeyboardTheme = KeyboardTheme.BLACK,
    content: @Composable () -> Unit
) {
    val colorScheme = when (keyboardTheme) {
        KeyboardTheme.BLACK -> BlackColorScheme
        KeyboardTheme.WHITE -> WhiteColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
