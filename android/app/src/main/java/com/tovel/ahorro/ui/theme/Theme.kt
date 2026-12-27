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
 * Diseño 1.0.3: regla 60-30-10. 60 % crema clásica (fondo), 30 % verde abeto (contador, hoja del
 * detalle, barra de abajo) y 10 % rojo tomate (botones y casillas marcadas).
 * [lime] es el color de acento de relleno (botones, casillas marcadas, anillos); [onLime] el texto sobre él.
 * [accent] es la versión del acento legible como texto sobre el fondo de esta paleta.
 * [accentOnInk] es la versión legible sobre el verde abeto (la usa [inkAhorro]).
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
    val lime: Color = Color(0xFFEE4129),
    val onLime: Color = Color.White,
    val chip: Color = Color(0xFFE7DCC6),
    val accentOnInk: Color = Color(0xFFFF8F7A),
)

/**
 * Colores de acento: Tomate es gratis; los demás son de Ahorro Pro. [main] rellena botones y casillas,
 * [deep] es el tono para texto sobre crema, [onDark] para texto sobre verde abeto u oscuro y [onMain] el
 * texto sobre [main]. El orden guarda los índices ya elegidos (0 era Lima; Lima pasó al final).
 */
enum class AccentColor(val main: Color, val deep: Color, val onDark: Color, val onMain: Color) {
    TOMATO(Color(0xFFEE4129), Color(0xFFB3301C), Color(0xFFFF8F7A), Color.White),
    SKY(Color(0xFF5EC8F2), Color(0xFF1F5E86), Color(0xFF8FD8F6), Color(0xFF0E1F17)),
    TANGERINE(Color(0xFFFF9F5A), Color(0xFFA3471F), Color(0xFFFFB585), Color(0xFF0E1F17)),
    ORCHID(Color(0xFFE68BD0), Color(0xFF843463), Color(0xFFEFA9DE), Color(0xFF0E1F17)),
    GOLD(Color(0xFFF5C84B), Color(0xFF875F12), Color(0xFFF7D477), Color(0xFF0E1F17)),
    LIME(Color(0xFF8BC270), Color(0xFF23752F), Color(0xFFA9D594), Color(0xFF0E1F17)),
    ;

    companion object {
        fun of(index: Int): AccentColor = entries.getOrElse(index) { TOMATO }
    }
}

/** Verde abeto y crema clásica de la marca. */
val Abeto = Color(0xFF1B4532)
val Cream = Color(0xFFEEE2CB)
val Ink = Abeto

fun lightAhorro(accent: AccentColor = AccentColor.TOMATO) = AhorroColors(
    bg = Cream,
    surface = Color(0xFFF8F1E4),
    surface2 = Color(0xFFE5D7BD),
    border = Color(0x161B4532),
    text = Color(0xFF13261C),
    muted = Color(0xFF5C6157),
    accent = accent.deep,
    accentStrong = accent.deep,
    danger = Color(0xFFB0473F),
    isDark = false,
    lime = accent.main,
    onLime = accent.onMain,
    chip = Color(0xFFE7DCC6),
    accentOnInk = accent.onDark,
)

fun darkAhorro(accent: AccentColor = AccentColor.TOMATO) = AhorroColors(
    bg = Color(0xFF0E1F17),
    surface = Color(0xFF16291F),
    surface2 = Color(0xFF1F3529),
    border = Color(0x14F4ECDB),
    text = Color(0xFFF4ECDB),
    muted = Color(0xFFA9B7AA),
    accent = accent.onDark,
    accentStrong = accent.onDark,
    danger = Color(0xFFF2958A),
    isDark = true,
    lime = accent.main,
    onLime = accent.onMain,
    chip = Color(0xFF23392C),
    accentOnInk = accent.onDark,
)

/** El verde abeto (30 %): hoja del detalle, contador del inicio y barra de abajo, en modo claro u oscuro. */
fun inkAhorro(base: AhorroColors) = AhorroColors(
    bg = Abeto,
    surface = Color(0xFF22503B),
    surface2 = Color(0xFF2C5D46),
    border = Color(0x1AF4ECDB),
    text = Color(0xFFF4ECDB),
    muted = Color(0xFFBFCBBE),
    accent = base.accentOnInk,
    accentStrong = base.accentOnInk,
    danger = Color(0xFFFFA89E),
    isDark = true,
    lime = base.lime,
    onLime = base.onLime,
    chip = Color(0xFF2A5843),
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
