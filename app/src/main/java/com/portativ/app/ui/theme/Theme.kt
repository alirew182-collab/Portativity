package com.portativ.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.portativ.app.R

// «Витрина магазина игрушек»: сочные цвета корпусов + жёлтый ценник-стикер.
object Toy {
    val Red = Color(0xFFE8412C); val Coral = Color(0xFFFF6B57); val Sky = Color(0xFF1976D2); val Cyan = Color(0xFF4DD0E1)
    val Sun = Color(0xFFFFC531); val SunDark = Color(0xFFFFD54F); val Mint = Color(0xFF2EB67D); val Grape = Color(0xFF7C4DFF)
    val Cream = Color(0xFFFFF8EE); val Ink = Color(0xFF12131A); val InkSurface = Color(0xFF1C1E28)
    val Shells = listOf(Color(0xFFE8412C), Color(0xFF1E88E5), Color(0xFF2EB67D), Color(0xFF7C4DFF), Color(0xFFFF8F00), Color(0xFF00ACC1), Color(0xFFD81B60), Color(0xFF546E7A), Color(0xFF43A047), Color(0xFFF4511E))
}

private val Light = lightColorScheme(
    primary = Toy.Red, onPrimary = Color.White, primaryContainer = Color(0xFFFFDAD3), onPrimaryContainer = Color(0xFF3E0500),
    secondary = Toy.Sky, onSecondary = Color.White, secondaryContainer = Color(0xFFD4E5FF), onSecondaryContainer = Color(0xFF001C3A),
    tertiary = Color(0xFF7A5900), onTertiary = Color.White, tertiaryContainer = Toy.Sun, onTertiaryContainer = Color(0xFF261A00),
    background = Toy.Cream, onBackground = Toy.Ink, surface = Toy.Cream, onSurface = Toy.Ink,
    surfaceVariant = Color(0xFFF3E9DC), onSurfaceVariant = Color(0xFF4F4539), surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFCF7), surfaceContainerHigh = Color(0xFFF7EDE1), outline = Color(0xFF8A7F72), outlineVariant = Color(0xFFDCCFBF),
)
private val Dark = darkColorScheme(
    primary = Toy.Coral, onPrimary = Color(0xFF3E0500), primaryContainer = Color(0xFF7F1D10), onPrimaryContainer = Color(0xFFFFDAD3),
    secondary = Toy.Cyan, onSecondary = Color(0xFF00363D), secondaryContainer = Color(0xFF004F58), onSecondaryContainer = Color(0xFF97F0FF),
    tertiary = Toy.SunDark, onTertiary = Color(0xFF3F2E00), tertiaryContainer = Toy.SunDark, onTertiaryContainer = Color(0xFF261A00),
    background = Toy.Ink, onBackground = Color(0xFFECE6F0), surface = Toy.Ink, onSurface = Color(0xFFECE6F0),
    surfaceVariant = Color(0xFF2A2C38), onSurfaceVariant = Color(0xFFC9C5D0), surfaceContainer = Toy.InkSurface,
    surfaceContainerLow = Color(0xFF181A22), surfaceContainerHigh = Color(0xFF252733), outline = Color(0xFF938F99), outlineVariant = Color(0xFF3B3D4A),
)

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) = Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Display = FontFamily(variable(R.font.unbounded, 500), variable(R.font.unbounded, 700), variable(R.font.unbounded, 800))
val Body = FontFamily(variable(R.font.manrope, 400), variable(R.font.manrope, 600), variable(R.font.manrope, 800))

private val Base = Typography()
val AppTypography = Typography(
    displayLarge = Base.displayLarge.copy(fontFamily = Display, fontWeight = FontWeight(800)),
    displayMedium = Base.displayMedium.copy(fontFamily = Display, fontWeight = FontWeight(800)),
    displaySmall = Base.displaySmall.copy(fontFamily = Display, fontWeight = FontWeight(700)),
    headlineLarge = Base.headlineLarge.copy(fontFamily = Display, fontWeight = FontWeight(700)),
    headlineMedium = Base.headlineMedium.copy(fontFamily = Display, fontWeight = FontWeight(700)),
    headlineSmall = Base.headlineSmall.copy(fontFamily = Display, fontWeight = FontWeight(700), fontSize = 22.sp),
    titleLarge = Base.titleLarge.copy(fontFamily = Display, fontWeight = FontWeight(700), fontSize = 20.sp),
    titleMedium = Base.titleMedium.copy(fontFamily = Display, fontWeight = FontWeight(500), fontSize = 15.sp),
    titleSmall = Base.titleSmall.copy(fontFamily = Body, fontWeight = FontWeight(800)),
    bodyLarge = Base.bodyLarge.copy(fontFamily = Body), bodyMedium = Base.bodyMedium.copy(fontFamily = Body), bodySmall = Base.bodySmall.copy(fontFamily = Body),
    labelLarge = Base.labelLarge.copy(fontFamily = Body, fontWeight = FontWeight(800)), labelMedium = Base.labelMedium.copy(fontFamily = Body, fontWeight = FontWeight(600)),
    labelSmall = Base.labelSmall.copy(fontFamily = Body, fontWeight = FontWeight(600)),
)
val StickerText = TextStyle(fontFamily = Display, fontWeight = FontWeight(800), fontSize = 15.sp)

/** Системная настройка «уменьшить движение» (масштаб анимаций = 0). */
val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun PortativTheme(theme: String = "system", dynamic: Boolean = false, content: @Composable () -> Unit) {
    val dark = when (theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val ctx = LocalContext.current
    val scheme = when {
        dynamic && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = Shapes(
        small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)), content = content)
}
