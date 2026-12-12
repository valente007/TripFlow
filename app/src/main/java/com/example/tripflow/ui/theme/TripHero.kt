package com.example.tripflow.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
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
    val photoHeight = if (hasCover) 246.dp else 150.dp
    val titleOverlap = if (hasCover) 14.dp else 50.dp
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
            val photoGradient = if (hasCover) {
                Brush.verticalGradient(
                    0f to Color(0x8C102E2B), 0.22f to Color.Transparent,
                    0.72f to Color.Transparent, 0.87f to colors.background.copy(alpha = 0.46f),
                    1f to colors.background,
                )
            } else {
                Brush.verticalGradient(
                    0f to Color(0x8C102E2B), 0.28f to Color.Transparent,
                    0.51f to colors.background.copy(alpha = 0.18f),
                    0.75f to colors.background.copy(alpha = 0.91f), 1f to colors.background,
                )
            }
            Box(Modifier.matchParentSize().background(photoGradient))
            TripWordmark(Modifier.padding(start = TripSpacing.screen, top = TripSpacing.medium))
        }
        Column(
            Modifier.fillMaxWidth().padding(
                start = TripSpacing.screen, end = TripSpacing.screen, top = photoHeight - titleOverlap,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                title, Modifier.fillMaxWidth().semantics { heading() },
                color = colors.onBackground,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = TripDisplayFont,
                    fontWeight = FontWeight.Bold,
                ),
            )
            HorizontalDivider(color = colors.outlineVariant)
            details()
        }
    }
}

@Composable
private fun TripWordmark(modifier: Modifier) {
    val cream = Color(0xFFFBF3DB)
    val badge = RoundedCornerShape(10.dp)
    val wordmark = buildAnnotatedString {
        append("Trip")
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append("Flow") }
    }
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).background(Color(0xFF06494D), badge).border(1.dp, cream, badge),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(36.dp).graphicsLayer {
                    scaleX = 1.35f
                    scaleY = 1.35f
                },
            )
        }
        Text(
            wordmark,
            color = cream,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = TripDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 26.sp,
                lineHeight = 32.sp,
            ),
        )
    }
}
private fun LazyListState.heroScrollOffset(): Float =
    if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.POSITIVE_INFINITY
