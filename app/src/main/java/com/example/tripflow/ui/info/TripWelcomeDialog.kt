package com.example.tripflow.ui.info

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.tripflow.R
import kotlin.math.sin
import kotlin.random.Random

@Composable
internal fun TripWelcomeDialog(tripName: String, message: String, onOpen: () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            WelcomeConfetti()
            Surface(
                modifier = Modifier.padding(24.dp).widthIn(max = 440.dp).fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        tripName,
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                    Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.trip_welcome_open))
                    }
                }
            }
        }
    }
}

private data class Confetti(
    val x: Float,
    val start: Float,
    val fall: Float,
    val drift: Float,
    val angle: Float,
    val color: Color,
)

@Composable
private fun WelcomeConfetti() {
    val progress = remember { Animatable(0f) }
    val colors = listOf(Color(0xFFEAC369), Color(0xFFDE8173), Color(0xFF8DC9AD), Color(0xFF77ABC6))
    val pieces = remember {
        val random = Random(42)
        List(84) {
            Confetti(
                x = random.nextFloat(),
                start = -random.nextFloat() * 0.5f,
                fall = 0.85f + random.nextFloat() * 0.9f,
                drift = (random.nextFloat() - 0.5f) * 0.22f,
                angle = random.nextFloat() * 540f,
                color = colors[it % colors.size],
            )
        }
    }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2_400, easing = LinearEasing)) }
    Canvas(Modifier.fillMaxSize()) {
        val time = progress.value
        if (time >= 1f) return@Canvas
        val opacity = ((1f - time) * 5).coerceIn(0f, 1f)
        for (piece in pieces) {
            val x = (piece.x + piece.drift * sin(time * 5f)) * size.width
            val y = (piece.start + piece.fall * time) * size.height
            if (y < 0 || y > size.height) continue
            val center = Offset(x, y)
            rotate(piece.angle * time, center) {
                drawRect(piece.color.copy(alpha = opacity), center, Size(6.dp.toPx(), 10.dp.toPx()))
            }
        }
    }
}
