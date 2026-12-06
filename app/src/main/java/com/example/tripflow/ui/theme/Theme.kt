package com.example.tripflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8ECDD),
    onPrimaryContainer = Color(0xFF143722),
    secondaryContainer = Color(0xFFD8ECDD),
    onSecondaryContainer = Color(0xFF143722),
    background = Cream,
    surface = Cream,
    onBackground = Color(0xFF15241A),
    onSurface = Color(0xFF15241A),
    surfaceVariant = Color(0xFFE2ECE3),
    onSurfaceVariant = Color(0xFF374B3E),
)

private val DarkColors = darkColorScheme(
    primary = PaleForest,
    onPrimary = Color(0xFF113820),
    primaryContainer = Color(0xFF294D37),
    onPrimaryContainer = Color(0xFFD2F1DA),
    secondaryContainer = Color(0xFF294D37),
    onSecondaryContainer = Color(0xFFD2F1DA),
    background = DarkForest,
    surface = DarkForest,
    onBackground = Color(0xFFE3EEE5),
    onSurface = Color(0xFFE3EEE5),
    surfaceVariant = Color(0xFF304135),
    onSurfaceVariant = Color(0xFFCADBCF),
)

@Composable
fun TripFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
