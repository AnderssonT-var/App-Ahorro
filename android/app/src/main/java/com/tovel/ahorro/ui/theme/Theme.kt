package com.tovel.ahorro.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tovel.ahorro.data.settings.ThemeMode
import com.tovel.ahorro.domain.GoalTheme

/** Paleta de la app de iPhone (ajustada para contraste AA en Android). */
@Immutable
data class AhorroColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentStrong: Color,
    val danger: Color,
    val isDark: Boolean,
)

val LightAhorro = AhorroColors(
    bg = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFECEFF2),
    border = Color(0x14000000),
    text = Color(0xFF1B1C1D),
    muted = Color(0xFF63666A),
    accent = Color(0xFF5E7056),
    accentStrong = Color(0xFF4D6246),
    danger = Color(0xFFB0473F),
    isDark = false,
)

val DarkAhorro = AhorroColors(
    bg = Color(0xFF131313),
    surface = Color(0xFF1B1B1A),
    surface2 = Color(0xFF232322),
    border = Color(0x17FFFFFF),
    text = Color(0xFFEDEDEA),
    muted = Color(0xFFA3A29A),
    accent = Color(0xFF9CA890),
    accentStrong = Color(0xFFB7C2AC),
    danger = Color(0xFFD08A80),
    isDark = true,
)

/**
 * Colores de cada tema de meta. [tint] para barras y textos en modo claro (≥ 4,5:1 sobre blanco y
 * sobre el gris de las tarjetas), [deep] para fondos con texto blanco, [tintDark] para modo oscuro.
 */
@Immutable
data class GoalPalette(val tint: Color, val deep: Color, val tintDark: Color) {
    fun accent(dark: Boolean) = if (dark) tintDark else tint
    fun gradient(): Brush = Brush.linearGradient(listOf(tint, deep))

    companion object {
        fun of(theme: GoalTheme): GoalPalette = when (theme) {
            GoalTheme.SAGE -> GoalPalette(Color(0xFF5E7056), Color(0xFF3F5239), Color(0xFF9CA890))
            GoalTheme.OCEAN -> GoalPalette(Color(0xFF447085), Color(0xFF2B556C), Color(0xFF8DB6CB))
            GoalTheme.SUNRISE -> GoalPalette(Color(0xFF985C40), Color(0xFF7E4129), Color(0xFFE0A486))
            GoalTheme.BERRY -> GoalPalette(Color(0xFF925975), Color(0xFF6B3352), Color(0xFFCF9AB4))
            GoalTheme.AMBER -> GoalPalette(Color(0xFF87652C), Color(0xFF6E4E18), Color(0xFFD9B26B))
            GoalTheme.GRAPHITE -> GoalPalette(Color(0xFF686A6F), Color(0xFF45474B), Color(0xFFB0B2B6))
        }
    }
}

val LocalAhorroColors = staticCompositionLocalOf { LightAhorro }

/** true si el usuario pidió quitar o reducir animaciones en el sistema. */
val LocalReduceMotion = staticCompositionLocalOf { false }

private fun scheme(c: AhorroColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.accentStrong.takeIf { !c.isDark } ?: c.accent,
        onPrimary = if (c.isDark) Color(0xFF14180F) else Color.White,
        primaryContainer = c.surface2,
        onPrimaryContainer = c.text,
        secondary = c.accent,
        onSecondary = if (c.isDark) Color(0xFF14180F) else Color.White,
        secondaryContainer = c.surface2,
        onSecondaryContainer = c.text,
        background = c.bg,
        onBackground = c.text,
        surface = c.surface,
        onSurface = c.text,
        surfaceVariant = c.surface2,
        onSurfaceVariant = c.muted,
        surfaceContainer = c.surface,
        surfaceContainerLow = c.surface,
        surfaceContainerHigh = c.surface2,
        surfaceContainerHighest = c.surface2,
        surfaceContainerLowest = c.bg,
        outline = c.muted,
        outlineVariant = c.border,
        error = c.danger,
        onError = Color.White,
        inverseSurface = c.text,
        inverseOnSurface = c.bg,
        inversePrimary = c.accent,
    )
}

private val AppTypography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelSmall = t.labelSmall.copy(letterSpacing = 1.1.sp, fontWeight = FontWeight.Medium),
    )
}

/** Texto en mayúsculas pequeñas usado como título de sección (como en iPhone). */
val SectionLabelStyle = TextStyle(fontSize = 12.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Medium)

private val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

@Composable
fun AhorroTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkAhorro else LightAhorro
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        val resolver = context.contentResolver
        val animator = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val transition = Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
        animator == 0f || transition == 0f
    }
    CompositionLocalProvider(LocalAhorroColors provides colors, LocalReduceMotion provides reduceMotion) {
        MaterialTheme(colorScheme = scheme(colors), typography = AppTypography, shapes = AppShapes, content = content)
    }
}

object Motion {
    const val SHORT = 150
    const val MEDIUM = 220
    const val LONG = 300
}
