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
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tovel.ahorro.R
import com.tovel.ahorro.data.settings.ThemeMode
import com.tovel.ahorro.domain.GoalTheme

/**
 * Diseño 1.0.3 «natural» (regla 60-30-10 con tonos suaves, como las apps de finanzas líderes):
 * 60 % papel cálido (fondo), 30 % verde pino (contador, hoja del detalle, barra de abajo) y
 * 10 % arena dorada (botón principal, casillas marcadas, anillos).
 * [lime] es el color de acento de relleno; [onLime] el texto sobre él.
 * [accent] es la versión del acento legible como texto sobre el fondo de esta paleta.
 * [accentOnInk] es la versión legible sobre el verde pino (la usa [inkAhorro]).
 */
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
    val lime: Color = Color(0xFFD8B878),
    val onLime: Color = Color(0xFF1E2420),
    val chip: Color = Color(0xFFEAE6DC),
    val accentOnInk: Color = Color(0xFFD8B878),
)

/**
 * Colores de acento, todos en tonos naturales. Arena es gratis; los demás son de Ahorro Pro.
 * [main] rellena botones y casillas, [deep] es el tono para texto sobre papel, [onDark] para texto
 * sobre verde pino u oscuro y [onMain] el texto sobre [main]. El orden guarda los índices ya elegidos.
 */
enum class AccentColor(val main: Color, val deep: Color, val onDark: Color, val onMain: Color) {
    SAND(Color(0xFFD8B878), Color(0xFF85652A), Color(0xFFDCC08A), Color(0xFF1E2420)),
    SKY(Color(0xFF8FB3CC), Color(0xFF2F5A78), Color(0xFFA9C5D8), Color(0xFF1E2420)),
    TANGERINE(Color(0xFFD6946F), Color(0xFF94502E), Color(0xFFE0AA8B), Color(0xFF1E2420)),
    ORCHID(Color(0xFFCDA1AA), Color(0xFF7D4552), Color(0xFFD9B5BC), Color(0xFF1E2420)),
    GOLD(Color(0xFFB9C08A), Color(0xFF5C6630), Color(0xFFC8CEA0), Color(0xFF1E2420)),
    LIME(Color(0xFFA3C293), Color(0xFF3E6B33), Color(0xFFB7D0AA), Color(0xFF1E2420)),
    ;

    companion object {
        fun of(index: Int): AccentColor = entries.getOrElse(index) { SAND }
    }
}

/** Verde pino y papel cálido de la marca. */
val Abeto = Color(0xFF23443A)
val Cream = Color(0xFFF4F1EA)
val Ink = Abeto

fun lightAhorro(accent: AccentColor = AccentColor.SAND) = AhorroColors(
    bg = Cream,
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEAE6DC),
    border = Color(0x1423443A),
    text = Color(0xFF1E2420),
    muted = Color(0xFF666B63),
    accent = accent.deep,
    accentStrong = accent.deep,
    danger = Color(0xFFA6473F),
    isDark = false,
    lime = accent.main,
    onLime = accent.onMain,
    chip = Color(0xFFEFEBE2),
    accentOnInk = accent.onDark,
)

fun darkAhorro(accent: AccentColor = AccentColor.SAND) = AhorroColors(
    bg = Color(0xFF121714),
    surface = Color(0xFF1A211D),
    surface2 = Color(0xFF232C27),
    border = Color(0x14F3EFE6),
    text = Color(0xFFF3EFE6),
    muted = Color(0xFFA7AFA8),
    accent = accent.onDark,
    accentStrong = accent.onDark,
    danger = Color(0xFFE8998F),
    isDark = true,
    lime = accent.main,
    onLime = accent.onMain,
    chip = Color(0xFF26302A),
    accentOnInk = accent.onDark,
)

/** El verde pino (30 %): hoja del detalle, contador del inicio y barra de abajo, en modo claro u oscuro. */
fun inkAhorro(base: AhorroColors) = AhorroColors(
    bg = Abeto,
    surface = Color(0xFF2B4E43),
    surface2 = Color(0xFF355A4E),
    border = Color(0x1AF3EFE6),
    text = Color(0xFFF3EFE6),
    muted = Color(0xFFBCC8C0),
    accent = base.accentOnInk,
    accentStrong = base.accentOnInk,
    danger = Color(0xFFF0A99F),
    isDark = true,
    lime = base.lime,
    onLime = base.onLime,
    chip = Color(0xFF31574B),
    accentOnInk = base.accentOnInk,
)

val LightAhorro = lightAhorro()
val DarkAhorro = darkAhorro()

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

internal fun scheme(c: AhorroColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = if (c.isDark) c.lime else c.text,
        onPrimary = if (c.isDark) c.onLime else Color.White,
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

/** Letras: Moderna (Plus Jakarta Sans, gratis), Redondeada (Nunito) y Editorial (Fraunces), todas con licencia OFL. */
enum class AppFont(val res: Int) {
    MODERN(R.font.plus_jakarta_sans),
    ROUNDED(R.font.nunito),
    EDITORIAL(R.font.fraunces),
    ;

    @OptIn(ExperimentalTextApi::class)
    val family: FontFamily by lazy {
        FontFamily(
            listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { w ->
                Font(res, weight = w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
            },
        )
    }

    companion object {
        fun of(index: Int): AppFont = entries.getOrElse(index) { MODERN }
    }
}

/** Fuente activa (para dibujos que no usan MaterialTheme.typography). */
val LocalAppFont = staticCompositionLocalOf { AppFont.MODERN }

private fun typographyFor(font: AppFont): Typography {
    val f = font.family
    val t = Typography()
    fun TextStyle.j(weight: FontWeight, spacing: Float = 0f) = copy(fontFamily = f, fontWeight = weight, letterSpacing = spacing.sp)
    return t.copy(
        displayLarge = t.displayLarge.j(FontWeight.ExtraBold, -2f),
        displayMedium = t.displayMedium.j(FontWeight.ExtraBold, -1.6f),
        displaySmall = t.displaySmall.j(FontWeight.ExtraBold, -1.2f),
        headlineLarge = t.headlineLarge.j(FontWeight.ExtraBold, -1f),
        headlineMedium = t.headlineMedium.j(FontWeight.ExtraBold, -0.8f),
        headlineSmall = t.headlineSmall.j(FontWeight.ExtraBold, -0.6f),
        titleLarge = t.titleLarge.j(FontWeight.ExtraBold, -0.4f),
        titleMedium = t.titleMedium.j(FontWeight.Bold, -0.2f),
        titleSmall = t.titleSmall.j(FontWeight.Bold),
        bodyLarge = t.bodyLarge.j(FontWeight.Normal),
        bodyMedium = t.bodyMedium.j(FontWeight.Normal),
        bodySmall = t.bodySmall.j(FontWeight.Normal),
        labelLarge = t.labelLarge.j(FontWeight.Bold),
        labelMedium = t.labelMedium.j(FontWeight.SemiBold),
        labelSmall = t.labelSmall.j(FontWeight.ExtraBold, 1.2f),
    )
}

/** Texto en mayúsculas pequeñas usado como título de sección. */
val SectionLabelStyle = TextStyle(fontSize = 11.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.ExtraBold)

private val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
)

@Composable
fun AhorroTheme(mode: ThemeMode = ThemeMode.LIGHT, accent: Int = 0, font: Int = 0, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val accentColor = AccentColor.of(accent)
    val appFont = AppFont.of(font)
    val colors = remember(dark, accentColor) { if (dark) darkAhorro(accentColor) else lightAhorro(accentColor) }
    val typography = remember(appFont) { typographyFor(appFont) }
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        val resolver = context.contentResolver
        val animator = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        val transition = Settings.Global.getFloat(resolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
        animator == 0f || transition == 0f
    }
    CompositionLocalProvider(LocalAhorroColors provides colors, LocalReduceMotion provides reduceMotion, LocalAppFont provides appFont) {
        MaterialTheme(colorScheme = scheme(colors), typography = typography, shapes = AppShapes, content = content)
    }
}

/** Cambia la paleta para una zona (la hoja oscura del detalle o la cabecera crema), con su propio MaterialTheme. */
@Composable
fun ProvideColors(colors: AhorroColors, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAhorroColors provides colors) {
        MaterialTheme(colorScheme = scheme(colors), typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
    }
}

object Motion {
    const val SHORT = 150
    const val MEDIUM = 220
    const val LONG = 300
}
