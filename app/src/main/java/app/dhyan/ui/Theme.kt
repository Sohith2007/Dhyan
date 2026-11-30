package app.dhyan.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dhyan.core.Palette
import app.dhyan.core.ThemeChoice
import app.dhyan.core.paletteFor

private val LocalPalette = staticCompositionLocalOf { paletteFor(ThemeChoice.MIDNIGHT) }

object DhyanTheme {
    val colors: Palette
        @Composable @ReadOnlyComposable get() = LocalPalette.current
}

val Accent: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.accent)
val OnAccent: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.onAccent)
val Good: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.good)
val Warn: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.warn)
val Bad: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.bad)
val Bg: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.bg)
val Surface1: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.surface1)
val Surface2: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.surface2)
val Outline1: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.outline)
val Muted: Color
    @Composable @ReadOnlyComposable get() = Color(DhyanTheme.colors.muted)

private val type = Typography(
    displaySmall = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun DhyanTheme(
    theme: ThemeChoice = ThemeChoice.MIDNIGHT,
    content: @Composable () -> Unit,
) {
    val p = paletteFor(theme)
    val colors = darkColorScheme(
        primary = Color(p.accent),
        onPrimary = Color(p.onAccent),
        primaryContainer = Color(p.surface2),
        onPrimaryContainer = Color(p.accentSoft),
        secondary = Color(p.good),
        onSecondary = Color(p.bg),
        background = Color(p.bg),
        onBackground = Color(0xFFF2F4F8),
        surface = Color(p.surface1),
        onSurface = Color(0xFFF2F4F8),
        surfaceVariant = Color(p.surface2),
        onSurfaceVariant = Color(p.muted),
        outline = Color(p.outline),
        error = Color(p.bad),
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = colors, typography = type, shapes = shapes, content = content)
    }
}

private val shapes = androidx.compose.material3.Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
