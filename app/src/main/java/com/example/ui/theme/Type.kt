package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val KaslierFamily = FontFamily(
    Font(R.font.kaslier, FontWeight.Normal),
    Font(R.font.kaslier, FontWeight.Bold)
)

val ScarbesFamily = FontFamily(
    Font(R.font.scarbes, FontWeight.Normal),
    Font(R.font.scarbes, FontWeight.Bold)
)

val DracutazFamily = FontFamily(
    Font(R.font.dracutaz, FontWeight.Normal),
    Font(R.font.dracutaz, FontWeight.Bold)
)

val ViolanceThrillerFamily = FontFamily(
    Font(R.font.violance_thriller, FontWeight.Normal),
    Font(R.font.violance_thriller, FontWeight.Bold)
)

val NyakareFamily = FontFamily(
    Font(R.font.nyakare, FontWeight.Normal),
    Font(R.font.nyakare, FontWeight.Medium),
    Font(R.font.nyakare, FontWeight.SemiBold),
    Font(R.font.nyakare, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

val CoordinateTextStyle = TextStyle(
    fontFamily = JetBrainsMonoFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 15.sp,
    letterSpacing = 0.4.sp
)

val PahadTypography = Typography(
    // Masthead Blackletter (Kaslier)
    displayLarge = TextStyle(
        fontFamily = KaslierFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = 0.5.sp
    ),
    displaySmall = TextStyle(
        fontFamily = KaslierFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.3.sp
    ),
    // Broadsheet Main Headlines (Scarbes)
    headlineLarge = TextStyle(
        fontFamily = ScarbesFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.2.sp
    ),
    // Dispatch / Folklore Feature Title (Dracutaz)
    headlineMedium = TextStyle(
        fontFamily = DracutazFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = 0.2.sp
    ),
    // Section Headline (Violance Thriller)
    headlineSmall = TextStyle(
        fontFamily = ViolanceThrillerFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.3.sp
    ),
    // Article Card Headline (Scarbes)
    titleLarge = TextStyle(
        fontFamily = ScarbesFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.2.sp
    ),
    // Subheads & Interactive UI Copy (Nyakare)
    titleMedium = TextStyle(
        fontFamily = NyakareFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.2.sp
    ),
    titleSmall = TextStyle(
        fontFamily = NyakareFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.2.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = NyakareFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = NyakareFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    bodySmall = TextStyle(
        fontFamily = NyakareFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.15.sp
    ),
    labelLarge = TextStyle(
        fontFamily = NyakareFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.25.sp
    ),
    labelMedium = TextStyle(
        fontFamily = NyakareFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.35.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    )
)
