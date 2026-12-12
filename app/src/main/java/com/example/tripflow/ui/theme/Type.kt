package com.example.tripflow.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import com.example.tripflow.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun frauncesSettings() = FontVariation.Settings(
    FontVariation.weight(720),
    FontVariation.Setting("SOFT", 85f),
    FontVariation.Setting("WONK", 1f),
    FontVariation.Setting("opsz", 24f),
)

@OptIn(ExperimentalTextApi::class)
internal val TripDisplayFont = FontFamily(
    Font(
        R.font.fraunces_regular,
        weight = FontWeight.Bold,
        variationSettings = frauncesSettings(),
    ),
    Font(
        R.font.fraunces_italic,
        weight = FontWeight.Bold,
        style = FontStyle.Italic,
        variationSettings = frauncesSettings(),
    ),
)
internal val Typography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 34.sp,
        lineHeight = 40.sp,
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
)
