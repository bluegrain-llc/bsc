package com.santacruz.modern.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import com.santacruz.modern.R
import com.santacruz.modern.i18n.LocalAppLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Brand pairs follow the device theme: calmer forest/mint in light mode,
// with the established dark treatment retained.
val BrandSurface: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF063C2D) else Color(0xFF174C3B)
val BrandAccent: Color @Composable get() = if (isSystemInDarkTheme()) Color(0xFF70F58B) else Color(0xFFA4D8AE)
val BrandOnSurface = Color(0xFFFFFFFF)

// Existing screens resolve these semantic roles at composition time.
val Ivory: Color @Composable get() = MaterialTheme.colorScheme.background
val Forest: Color @Composable get() = MaterialTheme.colorScheme.onSurface
val Teal: Color @Composable get() = MaterialTheme.colorScheme.primary
val Lime: Color @Composable get() = MaterialTheme.colorScheme.primaryContainer
val Muted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Border: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E7052), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDEFE0), onPrimaryContainer = Color(0xFF264D37),
    secondary = Color(0xFF315C50), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4F1EC), onSecondaryContainer = Color(0xFF123D30),
    tertiary = Color(0xFF275ABF), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE5EDFF), onTertiaryContainer = Color(0xFF163E86),
    background = Color(0xFFF2F5F1), onBackground = Color(0xFF263D32),
    surface = Color(0xFFFAFCF9), onSurface = Color(0xFF263D32),
    surfaceVariant = Color(0xFFE9EFE8), onSurfaceVariant = Color(0xFF586A5D),
    surfaceContainerLowest = Color(0xFFFAFCF9), surfaceContainerLow = Color(0xFFF6F8F3),
    surfaceContainer = Color(0xFFEBF0E8), surfaceContainerHigh = Color(0xFFE6EDE3),
    surfaceContainerHighest = Color(0xFFE0E9DC),
    outline = Color(0xFF788A7B), outlineVariant = Color(0xFFDCE5DC),
    error = Color(0xFFB32632), onError = Color.White,
    errorContainer = Color(0xFFFFE9E9), onErrorContainer = Color(0xFF811A25),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF79E6A0), onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF124E32), onPrimaryContainer = Color(0xFFBFF3CF),
    secondary = Color(0xFFA7CDBB), onSecondary = Color(0xFF163C2D),
    secondaryContainer = Color(0xFF2C5141), onSecondaryContainer = Color(0xFFC7EBD9),
    tertiary = Color(0xFFB3C8FF), onTertiary = Color(0xFF092E73),
    tertiaryContainer = Color(0xFF254680), onTertiaryContainer = Color(0xFFDCE5FF),
    background = Color(0xFF0D1813), onBackground = Color(0xFFE0EDE3),
    surface = Color(0xFF15231B), onSurface = Color(0xFFE0EDE3),
    surfaceVariant = Color(0xFF25372C), onSurfaceVariant = Color(0xFFB3C7B9),
    surfaceContainerLowest = Color(0xFF0A130E), surfaceContainerLow = Color(0xFF17281E),
    surfaceContainer = Color(0xFF1B2D22), surfaceContainerHigh = Color(0xFF25372C),
    surfaceContainerHighest = Color(0xFF304336),
    outline = Color(0xFF819A89), outlineVariant = Color(0xFF3C5244),
    error = Color(0xFFFFB4B9), onError = Color(0xFF640F1A),
    errorContainer = Color(0xFF72232D), onErrorContainer = Color(0xFFFFDADC),
)

private val LatinFonts = FontFamily(
    Font(R.font.murecho_400, FontWeight.Normal), Font(R.font.murecho_500, FontWeight.Medium),
    Font(R.font.murecho_600, FontWeight.SemiBold), Font(R.font.murecho_700, FontWeight.Bold),
)
private val CyrillicFonts = FontFamily(
    Font(R.font.noto_sans_400, FontWeight.Normal), Font(R.font.noto_sans_500, FontWeight.Medium),
    Font(R.font.noto_sans_600, FontWeight.SemiBold), Font(R.font.noto_sans_700, FontWeight.Bold),
)

/** Forest task chrome needs light status icons in either theme, including dialog windows. */
@Composable
fun ForestStatusBar(forestNavigationBar: Boolean = false) {
    val view = LocalView.current
    val dark = isSystemInDarkTheme()
    val window = (view.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        ?: generateSequence(view.context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<android.app.Activity>().firstOrNull()?.window
    if (!view.isInEditMode && window != null) {
        DisposableEffect(view, window, dark, forestNavigationBar) {
            val controller = WindowCompat.getInsetsController(window, view)
            val previous = controller.isAppearanceLightStatusBars
            val previousNavigation = controller.isAppearanceLightNavigationBars
            controller.isAppearanceLightStatusBars = false
            if (forestNavigationBar) controller.isAppearanceLightNavigationBars = false
            onDispose {
                controller.isAppearanceLightStatusBars = previous
                if (forestNavigationBar) controller.isAppearanceLightNavigationBars = previousNavigation
            }
        }
        SideEffect {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            if (forestNavigationBar) controller.isAppearanceLightNavigationBars = false
        }
    }
}

@Composable
fun SantaCruzTheme(content: @Composable () -> Unit) {
    val family = if ((LocalAppLocale.current ?: com.santacruz.modern.i18n.DisplayLocale.current).language in setOf("ru", "uk")) CyrillicFonts else LatinFonts
    fun appText(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = family, fontWeight = weight, fontSize = size.sp,
        lineHeight = line.sp, fontFeatureSettings = "tnum",
    )
    val dark = isSystemInDarkTheme()
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        (view.context as? android.app.Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp),
            extraLarge = RoundedCornerShape(24.dp),
        ),
        typography = Typography(
            displaySmall = appText(36, 44, FontWeight.Bold),
            displayMedium = appText(30, 38, FontWeight.Bold),
            headlineLarge = appText(26, 32, FontWeight.Bold),
            headlineMedium = appText(22, 28, FontWeight.Bold),
            headlineSmall = appText(20, 26, FontWeight.SemiBold),
            titleLarge = appText(20, 27, FontWeight.SemiBold),
            titleMedium = appText(16, 23, FontWeight.SemiBold),
            titleSmall = appText(14, 20, FontWeight.SemiBold),
            bodyLarge = appText(16, 24), bodyMedium = appText(14, 21), bodySmall = appText(12, 18),
            labelLarge = appText(14, 20, FontWeight.SemiBold),
            labelMedium = appText(12, 18, FontWeight.SemiBold),
            labelSmall = appText(11, 16, FontWeight.Medium),
        ), content = content,
    )
}
