package com.artisha.engineer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.artisha.engineer.R

object Ab {
    val bg = Color(0xFF07111F)
    val bg2 = Color(0xFF09172A)
    val surface = Color(0xFF0D1F35)
    val surfaceHigh = Color(0xFF112B44)
    val line = Color(0xFF1B3B59)
    val lineBright = Color(0xFF2A5B83)
    val ink = Color(0xFFF2F8FF)
    val soft = Color(0xFFB3C7DC)
    val muted = Color(0xFF839AB3)
    val dim = Color(0xFF5D7793)
    val accent = Color(0xFF63D2FF)
    val accent2 = Color(0xFF7087FF)
    val blue = Color(0xFF3B9EFF)
    val green = Color(0xFF58E3A2)
    val violet = Color(0xFFA797FF)
    val amber = Color(0xFFFFC66D)
    val red = Color(0xFFFF7B8A)
    val teal = Color(0xFF55D6D0)

    val mixBlue = Color(0xFF102D4B)
    val mixViolet = Color(0xFF1B1C49)
    val mixGreen = Color(0xFF0D2C2A)
    val mixAmber = Color(0xFF33281A)
    val mixRed = Color(0xFF331D29)
}

val ArtishaFont = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
)

val ArtishaTypography = Typography(
    displayLarge = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 39.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 33.sp, letterSpacing = (-0.7).sp),
    displaySmall = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 27.sp, letterSpacing = (-0.3).sp),
    headlineLarge = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    headlineMedium = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleLarge = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    bodyLarge = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Normal, fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = ArtishaFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 14.sp, letterSpacing = 0.9.sp),
)

val MonoStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp)

@Composable
fun ArtishaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Ab.accent, onPrimary = Color(0xFF031322),
            secondary = Ab.green, onSecondary = Color(0xFF05201A),
            background = Ab.bg, onBackground = Ab.ink,
            surface = Ab.surface, onSurface = Ab.ink,
            surfaceVariant = Ab.surfaceHigh, onSurfaceVariant = Ab.soft,
            outline = Ab.line, error = Ab.red,
        ),
        typography = ArtishaTypography,
    ) {
        CompositionLocalProvider(LocalContentColor provides Ab.ink) { content() }
    }
}
