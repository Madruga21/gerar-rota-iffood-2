package com.rotasalerta.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Noite = Color(0xFF0E1B2C)
private val Sinal = Color(0xFFFFB020)
private val Aceito = Color(0xFF2FBF8F)
private val Nevoa = Color(0xFFF4F1EA)
private val Grafite = Color(0xFF4A5A6E)

private val RotasColors = lightColorScheme(
    primary = Noite,
    onPrimary = Nevoa,
    secondary = Sinal,
    onSecondary = Noite,
    tertiary = Aceito,
    onTertiary = Noite,
    background = Nevoa,
    onBackground = Noite,
    surface = Nevoa,
    onSurface = Noite,
    onSurfaceVariant = Grafite,
)

@Composable
fun RotasTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RotasColors, content = content)
}
