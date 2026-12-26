package eu.kanade.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.R

/** Only for titles. It has no letters besides the Latin ones, so other scripts use the font of the phone. */
@OptIn(ExperimentalTextApi::class)
private val TitleFont = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.gabarito,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

private fun TextStyle.asTitle(weight: FontWeight) = copy(fontFamily = TitleFont, fontWeight = weight)

internal val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.asTitle(FontWeight.Bold),
        displayMedium = displayMedium.asTitle(FontWeight.Bold),
        displaySmall = displaySmall.asTitle(FontWeight.Bold),
        headlineLarge = headlineLarge.asTitle(FontWeight.Bold),
        headlineMedium = headlineMedium.asTitle(FontWeight.Bold),
        headlineSmall = headlineSmall.asTitle(FontWeight.SemiBold),
        titleLarge = titleLarge.asTitle(FontWeight.SemiBold),
        titleMedium = titleMedium.asTitle(FontWeight.SemiBold),
    )
}

internal val AppShapes = Shapes(
    // Covers and menus
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
