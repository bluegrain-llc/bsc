package com.santacruz.modern.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Ivory = Color(0xFFF7F7F0)
val Forest = Color(0xFF123B34)
val Teal = Color(0xFF21594B)
val Lime = Color(0xFFD8EDB4)
val Muted = Color(0xFF5D6962)
val Border = Color(0xFFE4E8DE)

@Composable
fun SantaCruzTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Forest, onPrimary = Color.White, primaryContainer = Lime,
            onPrimaryContainer = Forest, secondary = Teal, secondaryContainer = Lime, onSecondaryContainer = Forest,
            tertiary = Teal, tertiaryContainer = Lime, onTertiaryContainer = Forest, background = Ivory, onBackground = Forest,
            surface = Color.White, onSurface = Forest, surfaceVariant = Color(0xFFECF0E5),
            onSurfaceVariant = Muted, outline = Border, error = Color(0xFFAC3638)),
        typography = Typography(
            displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 36.sp, lineHeight = 42.sp),
            headlineLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 36.sp),
            headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 32.sp),
            titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
            titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
            labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        ), content = content,
    )
}
