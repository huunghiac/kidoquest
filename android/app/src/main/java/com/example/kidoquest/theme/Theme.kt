package com.example.kidoquest.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KidoQuestTheme(darkTheme: Boolean? = null, fontScale: Float? = null, content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val settings = remember(context) { context.getSharedPreferences("kidoquest_profile_settings", android.content.Context.MODE_PRIVATE) }
    var savedDarkMode by remember(settings) { mutableStateOf(settings.getBoolean("dark_mode", false)) }
    var savedFontScale by remember(settings) { mutableFloatStateOf(settings.getFloat("font_scale", 1f)) }
    DisposableEffect(settings) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            when (key) {
                "dark_mode" -> savedDarkMode = prefs.getBoolean("dark_mode", false)
                "font_scale" -> savedFontScale = prefs.getFloat("font_scale", 1f)
            }
        }
        settings.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settings.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val useDarkTheme = darkTheme ?: savedDarkMode
    val useFontScale = fontScale ?: savedFontScale
    val colorScheme = if (useDarkTheme) darkColorScheme(
        primary = Color(0xFF9CC7DA),
        onPrimary = KidoInk,
        primaryContainer = Color(0xFF294451),
        onPrimaryContainer = Color(0xFFDCEAF0),
        secondary = Color(0xFFF3A45B),
        onSecondary = Color(0xFF2D2115),
        secondaryContainer = Color(0xFF59432E),
        onSecondaryContainer = Color(0xFFFFE1BD),
        tertiary = Color(0xFF8FC7A5),
        onTertiary = Color(0xFF10291B),
        tertiaryContainer = Color(0xFF294B38),
        onTertiaryContainer = Color(0xFFE4EEE5),
        background = Color(0xFF121A20),
        surface = Color(0xFF1B252D),
        onSurface = Color(0xFFEAF0F3),
        onBackground = Color(0xFFEAF0F3),
        surfaceVariant = Color(0xFF293640),
        onSurfaceVariant = Color(0xFFCFD9DF),
        outline = Color(0xFF647580),
    ) else KidoColorScheme
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * useFontScale.coerceIn(0.8f, 1.3f))) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KidoTypography,
            shapes = KidoShapes,
        ) {
            CompositionLocalProvider(LocalRippleConfiguration provides null, content = content)
        }
    }
}

@Composable
fun KidoPageBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    return if (colors.background.luminance() < 0.5f) {
        Brush.verticalGradient(listOf(colors.background, colors.surface))
    } else {
        Brush.verticalGradient(listOf(KidoSkyTop, KidoSkyBottom, colors.background))
    }
}
