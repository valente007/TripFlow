package com.example.tripflow.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEADF),
    onPrimaryContainer = Forest,
    secondary = Color(0xFF486652),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEADF),
    onSecondaryContainer = Forest,
    tertiary = Color(0xFF795021),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF9E6C7),
    onTertiaryContainer = Color(0xFF4F3213),
    background = Cream,
    surface = Color(0xFFFFFCF6),
    onBackground = Charcoal,
    onSurface = Charcoal,
    surfaceVariant = Color(0xFFE7ECE4),
    onSurfaceVariant = Color(0xFF43544A),
    surfaceContainer = Color(0xFFEEECE3),
    surfaceContainerLow = Color(0xFFFFFCF6),
    outline = Color(0xFF64756A),
    outlineVariant = Sage,
)

private val DarkColors = darkColorScheme(
    primary = PaleForest,
    onPrimary = Color(0xFF173B2C),
    primaryContainer = Color(0xFF294D37),
    onPrimaryContainer = Color(0xFFD2F1DA),
    secondary = Color(0xFFB4CCB8),
    onSecondary = Color(0xFF273F31),
    secondaryContainer = Color(0xFF344A3D),
    onSecondaryContainer = Color(0xFFDAECDD),
    tertiary = Color(0xFFEAC18B),
    onTertiary = Color(0xFF442B0F),
    tertiaryContainer = Color(0xFF583A19),
    onTertiaryContainer = Color(0xFFFFE6C6),
    background = DarkForest,
    surface = Color(0xFF1F2B24),
    onBackground = Color(0xFFE6EEE7),
    onSurface = Color(0xFFE6EEE7),
    surfaceVariant = Color(0xFF304135),
    onSurfaceVariant = Color(0xFFCADBCF),
    surfaceContainer = Color(0xFF253229),
    surfaceContainerLow = Color(0xFF1F2B24),
    outline = Color(0xFF9CAC9F),
    outlineVariant = Sage,
)

internal object TripSpacing {
    val small = 8.dp
    val medium = 12.dp
    val card = 16.dp
    val screen = 20.dp
    val touchTarget = 48.dp
}

private val TripShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TripFlowTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        shapes = TripShapes,
        content = content,
    )
}
