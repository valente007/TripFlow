package com.example.tripflow.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.tripflow.R
import androidx.compose.foundation.layout.ColumnScope

@Composable
internal fun TripHero(
    title: String,
    cover: ImageBitmap?,
    hasCover: Boolean,
    scrollState: LazyListState,
    details: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val photoHeight = if (hasCover) 202.dp else 150.dp
    Box(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val inset = TripSpacing.screen.roundToPx()
            val fullWidth = constraints.maxWidth + 2 * inset
            val content = measurable.measure(constraints.copy(minWidth = fullWidth, maxWidth = fullWidth))
            layout(constraints.maxWidth, content.height) { content.placeRelative(-inset, 0) }
        },
    ) {
        Box(Modifier.fillMaxWidth().height(photoHeight)) {
            TripPhoto(
                cover,
                Modifier.matchParentSize()
                    .graphicsLayer { translationY = scrollState.heroScrollOffset().coerceAtMost(size.height) }
                    .drawWithContent {
                        val visibleHeight = (size.height - scrollState.heroScrollOffset()).coerceAtLeast(0f)
                        if (visibleHeight > 0) clipRect(bottom = visibleHeight) { this@drawWithContent.drawContent() }
                    },
            )
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                0f to Color(0x8C102E2B), 0.28f to Color.Transparent,
                0.51f to colors.background.copy(alpha = 0.18f),
                0.75f to colors.background.copy(alpha = 0.91f), 1f to colors.background,
            )))
            Text(
                stringResource(R.string.app_name),
                Modifier.padding(start = TripSpacing.screen, top = TripSpacing.medium),
                color = Color(0xFFFFF4DC),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize),
            )
        }
        Column(
            Modifier.fillMaxWidth().padding(
                start = TripSpacing.screen, end = TripSpacing.screen, top = photoHeight - 50.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title, Modifier.fillMaxWidth().semantics { heading() },
                color = colors.onBackground,
                style = MaterialTheme.typography.headlineLarge.copy(fontStyle = FontStyle.Italic),
            )
            HorizontalDivider(color = colors.outlineVariant)
            details()
        }
    }
}

private fun LazyListState.heroScrollOffset(): Float =
    if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.POSITIVE_INFINITY
