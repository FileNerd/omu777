package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightNewspaperScheme = lightColorScheme(
    primary = InkBlack,
    onPrimary = NewsprintWhite,
    primaryContainer = NewsprintCream,
    onPrimaryContainer = InkBlack,
    secondary = InkCharcoal,
    onSecondary = NewsprintWhite,
    secondaryContainer = NewsprintPaper,
    onSecondaryContainer = InkBlack,
    tertiary = InkCharcoal,
    onTertiary = NewsprintWhite,
    tertiaryContainer = NewsprintCream,
    onTertiaryContainer = InkBlack,
    background = NewsprintWhite,
    onBackground = InkBlack,
    surface = NewsprintWhite,
    onSurface = InkBlack,
    surfaceVariant = NewsprintPaper,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = NewsprintWhite,
    surfaceContainerLow = NewsprintPaper,
    surfaceContainer = NewsprintCream,
    surfaceContainerHigh = NewsprintBorderLight,
    outline = InkBlack,
    outlineVariant = NewsprintBorderLight,
    error = InkBlack,
    onError = NewsprintWhite
)

private val DarkNewspaperScheme = darkColorScheme(
    primary = DarkInkWhite,
    onPrimary = DarkPaperBg,
    primaryContainer = DarkPaperElevated,
    onPrimaryContainer = DarkInkWhite,
    secondary = DarkInkMuted,
    onSecondary = DarkPaperBg,
    secondaryContainer = DarkPaperCard,
    onSecondaryContainer = DarkInkWhite,
    tertiary = DarkInkMuted,
    onTertiary = DarkPaperBg,
    tertiaryContainer = DarkPaperElevated,
    onTertiaryContainer = DarkInkWhite,
    background = DarkPaperBg,
    onBackground = DarkInkWhite,
    surface = DarkPaperSurface,
    onSurface = DarkInkWhite,
    surfaceVariant = DarkPaperCard,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = DarkPaperBg,
    surfaceContainerLow = DarkPaperSurface,
    surfaceContainer = DarkPaperCard,
    surfaceContainerHigh = DarkPaperElevated,
    outline = DarkInkWhite,
    outlineVariant = DarkPaperElevated,
    error = DarkInkWhite,
    onError = DarkPaperBg
)

val PahadShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(6.dp)
)

@Composable
fun TalesOfPahadTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkNewspaperScheme else LightNewspaperScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = PahadTypography,
        shapes = PahadShapes,
        content = content
    )
}
