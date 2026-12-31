package io.github.man0s.kaimaki.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.man0s.kaimaki.R

/** Porcelain by day */
private val Porcelain = lightColorScheme(
    primary = Color(0xFF0B6E78),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF14262B),
    onPrimaryContainer = Color(0xFFEEF2F1),
    secondaryContainer = Color(0xFF14262B),
    onSecondaryContainer = Color(0xFFEEF2F1),
    tertiary = Color(0xFF1B8560),
    onTertiary = Color.White,
    background = Color(0xFFEEF2F1),
    onBackground = Color(0xFF14262B),
    surface = Color(0xFFEEF2F1),
    onSurface = Color(0xFF14262B),
    surfaceVariant = Color.White,
    onSurfaceVariant = Color(0xFF495F66),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEEF2F1),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF7F9F8),
    surfaceContainerHighest = Color(0xFFDFE6E5),
    outline = Color(0xFF8A9DA2),
    outlineVariant = Color(0xFFC9D6D6),
    inverseSurface = Color(0xFF14262B),
    inverseOnSurface = Color(0xFFEEF2F1)
)

/** Freddo by night */
private val Freddo = darkColorScheme(
    primary = Color(0xFFFF9468),
    onPrimary = Color(0xFF14262B),
    primaryContainer = Color(0xFFEEF3F4),
    onPrimaryContainer = Color(0xFF0B1B20),
    secondaryContainer = Color(0xFFEEF3F4),
    onSecondaryContainer = Color(0xFF0B1B20),
    tertiary = Color(0xFF5FD0A5),
    onTertiary = Color(0xFF0B1B20),
    background = Color(0xFF0B1B20),
    onBackground = Color(0xFFEEF3F4),
    surface = Color(0xFF0B1B20),
    onSurface = Color(0xFFEEF3F4),
    surfaceVariant = Color(0xFF162A30),
    onSurfaceVariant = Color(0xFFA7BDC2),
    surfaceContainerLowest = Color(0xFF162A30),
    surfaceContainerLow = Color(0xFF10232A),
    surfaceContainer = Color(0xFF162A30),
    surfaceContainerHigh = Color(0xFF1B3239),
    surfaceContainerHighest = Color(0xFF2A4249),
    outline = Color(0xFF6F878D),
    outlineVariant = Color(0xFF2E474E),
    inverseSurface = Color(0xFFEEF3F4),
    inverseOnSurface = Color(0xFF0B1B20)
)

/** White cards and fields on the coloured background */
val ColorScheme.card: Color get() = surfaceContainerLowest

/** Balanced, and dialled in */
val ColorScheme.good: Color get() = tertiary

/** Tracks and quiet buttons on top of a picture */
val ColorScheme.glass: Color get() = onSurface.copy(alpha = 0.09f)

@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: Int) =
    Font(R.font.manrope, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))
private val Manrope = FontFamily(listOf(300, 450, 500, 600, 650, 700, 750).map(::manrope))

private fun style(size: TextUnit, line: TextUnit, weight: Int, spacing: TextUnit = 0.em) =
    TextStyle(fontFamily = Manrope, fontSize = size, lineHeight = line, fontWeight = FontWeight(weight), letterSpacing = spacing)

private val KaimakiTypography = Typography(
    displayLarge = style(68.sp, 72.sp, 300, (-0.06).em),
    displayMedium = style(56.sp, 60.sp, 650, (-0.03).em),
    headlineLarge = style(28.sp, 33.sp, 650, (-0.035).em),
    headlineMedium = style(25.sp, 31.sp, 700, (-0.02).em),
    headlineSmall = style(24.sp, 30.sp, 600, (-0.03).em),
    titleLarge = style(20.sp, 26.sp, 650, (-0.02).em),
    titleMedium = style(17.sp, 23.sp, 650),
    titleSmall = style(15.sp, 21.sp, 650),
    bodyLarge = style(16.sp, 23.5.sp, 450),
    bodyMedium = style(15.sp, 21.sp, 450),
    bodySmall = style(13.5.sp, 18.sp, 500),
    labelLarge = style(16.sp, 21.sp, 650),
    labelMedium = style(14.sp, 18.sp, 600),
    labelSmall = style(12.sp, 15.sp, 650)
)

private val KaimakiShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** The movement of everything you touch: quick, with a hint of a bounce */
fun <T> snappy() = spring<T>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)

/** Arabic letters are joined, so nothing may push them together or apart. */
private val JoinedTypography = with(KaimakiTypography) {
    fun TextStyle.joined() = copy(letterSpacing = 0.sp)
    copy(
        displayMedium = displayMedium.joined(), displaySmall = displaySmall.joined(),
        headlineLarge = headlineLarge.joined(), headlineMedium = headlineMedium.joined(), headlineSmall = headlineSmall.joined(),
        titleLarge = titleLarge.joined(), titleMedium = titleMedium.joined(), titleSmall = titleSmall.joined(),
        bodyLarge = bodyLarge.joined(), bodyMedium = bodyMedium.joined(), bodySmall = bodySmall.joined(),
        labelLarge = labelLarge.joined(), labelMedium = labelMedium.joined(), labelSmall = labelSmall.joined()
    )
}

@Composable
fun KaimakiTheme(dark: Boolean, content: @Composable () -> Unit) {
    val typography = if (LocalLayoutDirection.current == LayoutDirection.Rtl) JoinedTypography else KaimakiTypography
    MaterialTheme(if (dark) Freddo else Porcelain, KaimakiShapes, typography, content)
}
