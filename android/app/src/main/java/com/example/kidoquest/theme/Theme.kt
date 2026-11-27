package com.example.kidoquest.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KidoColorScheme = lightColorScheme(
    primary = KidoBlue,
    onPrimary = Color.White,
    primaryContainer = KidoBlueLight,
    onPrimaryContainer = KidoInk,
    secondary = KidoOrange,
    onSecondary = KidoInk,
    secondaryContainer = KidoOrangeLight,
    onSecondaryContainer = KidoInk,
    tertiary = KidoGreen,
    onTertiary = Color.White,
    tertiaryContainer = KidoGreenLight,
    onTertiaryContainer = KidoInk,
    background = KidoCream,
    onBackground = KidoInk,
    surface = KidoCream,
    onSurface = KidoInk,
    surfaceVariant = KidoCreamDark,
    onSurfaceVariant = KidoInkSoft,
    outline = KidoOutlineMuted,
    error = KidoError,
    onError = Color.White,
    errorContainer = KidoErrorLight,
    onErrorContainer = KidoError
)

val KidoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KidoQuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KidoColorScheme,
        typography = KidoTypography,
        shapes = KidoShapes,
        content = content
    )
}
