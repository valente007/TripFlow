package com.example.tripflow.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
internal fun TripHero(
    tripId: String,
    path: String?,
    findFile: suspend (String, String) -> File?,
    title: String,
    minHeight: Dp,
    details: @Composable ColumnScope.() -> Unit = {},
) {
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).heightIn(min = minHeight)) {
        TripPhoto(tripId, path, findFile, Modifier.matchParentSize())
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))),
            ),
        )
        Column(
            modifier = Modifier.align(Alignment.BottomStart)
                .padding(start = TripSpacing.screen, end = TripSpacing.screen, bottom = TripSpacing.screen, top = 72.dp)
                .background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.medium)
                .padding(TripSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
                details()
            }
        }
    }
}
