package com.example.kidoquest.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
    tertiaryContainer = KidoGreenLight,
    background = KidoCream,
    onBackground = KidoInk,
    surface = KidoCream,
    onSurface = KidoInk,
    surfaceVariant = KidoCreamDark,
    onSurfaceVariant = KidoInkSoft,
    error = KidoError
)

@Composable
fun KidoQuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KidoColorScheme,
        typography = KidoTypography,
        content = content
    )
}
