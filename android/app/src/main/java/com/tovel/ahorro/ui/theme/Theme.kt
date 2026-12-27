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
 * Diseño 1.0.3 con temas (regla 60-30-10). Cada tema trae su fondo suave (60 %), su color fuerte
 * para el contador, la hoja del detalle y la barra de abajo ([ink], 30 %) y su acento (10 %) para
 * botones y casillas. El tema «Clásico» (crema, azul marino y rojo ladrillo) es gratis y va por defecto;
 * los demás, al estilo de los temas de Google Messages, son de Ahorro Pro.
 * [lime] es el acento de relleno; [onLime] el texto sobre él; [accent] el acento legible como texto
 * sobre el fondo de esta paleta; [accentOnInk] el legible sobre [ink].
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
    val lime: Color = Color(0xFFC84B31),
    val onLime: Color = Color.White,
    val chip: Color = Color(0xFFF1E5CC),
    val accentOnInk: Color = Color(0xFFF0A08C),
    val ink: Color = Color(0xFF2D4263),
)

/**
 * Temas de la app. El nombre del enum se queda como AccentColor para no romper lo guardado
 * (Ajustes guarda el índice). 0 = Clásico (gratis).
 */
enum class AccentColor(
    val bg: Long,
    val surface: Long,
    val surface2: Long,
    val chipColor: Long,
    val inkColor: Long,
    val mainColor: Long,
    val deepColor: Long,
    val onDarkColor: Long,
) {
    CLASSIC(0xFFECDBBA, 0xFFF7EFDF, 0xFFE3CFA6, 0xFFF1E5CC, 0xFF2D4263, 0xFFC84B31, 0xFFA23A22, 0xFFF0A08C),
    SKY(0xFFE3F2FD, 0xFFF8FCFF, 0xFFD3E8F6, 0xFFDCEEFB, 0xFF0A3546, 0xFF2389AB, 0xFF0F5F7A, 0xFF8FD0E6),
    BLUE(0xFFEDF0FF, 0xFFFBFBFF, 0xFFDCE1F7, 0xFFE3E7FB, 0xFF232F4E, 0xFF52689A, 0xFF3E5385, 0xFFAEBEE8),
    LAVENDER(0xFFF6EBFE, 0xFFFDF9FF, 0xFFE9D9F6, 0xFFF0E3FB, 0xFF342347, 0xFF7A57A8, 0xFF63438F, 0xFFCDB2EC),
    SAGE(0xFFEAF3E0, 0xFFFAFCF7, 0xFFD8E5CB, 0xFFE1EDD5, 0xFF2B3427, 0xFF6F7D64, 0xFF4F5A47, 0xFFC3D1B6),
    PEACH(0xFFFFEDE6, 0xFFFFFAF7, 0xFFF7D9CC, 0xFFFCE3D8, 0xFF461F0E, 0xFFC2440C, 0xFFA23A08, 0xFFF6AE8E),
    ROSE(0xFFFDECEF, 0xFFFFF9FA, 0xFFF3D6DC, 0xFFF9E1E6, 0xFF46202C, 0xFFB0475F, 0xFF92384E, 0xFFEEA9B8),
    GRAPHITE(0xFFEFEFEF, 0xFFFFFFFF, 0xFFDDDDDD, 0xFFE6E6E6, 0xFF202226, 0xFF5A606A, 0xFF3A3F46, 0xFFC4C8CE),
    ;

    val main: Color get() = Color(mainColor)
    val ink: Color get() = Color(inkColor)
    val background: Color get() = Color(bg)

    companion object {
        fun of(index: Int): AccentColor = entries.getOrElse(index) { CLASSIC }
    }
}

/** Colores del tema Clásico (imagen de referencia): crema, azul marino, rojo ladrillo y negro. */
val Abeto = Color(0xFF2D4263)
val Cream = Color(0xFFECDBBA)
val Ink = Abeto

private fun mix(a: Color, b: Color, t: Float) = androidx.compose.ui.graphics.lerp(a, b, t)

fun lightAhorro(accent: AccentColor = AccentColor.CLASSIC) = AhorroColors(
    bg = Color(accent.bg),
    surface = Color(accent.surface),
    surface2 = Color(accent.surface2),
    border = accent.ink.copy(alpha = 0.10f),
    text = Color(0xFF191919),
    muted = mix(Color(0xFF191919), Color(accent.bg), 0.42f),
    accent = Color(accent.deepColor),
    accentStrong = Color(accent.deepColor),
    danger = Color(0xFFA6473F),
    isDark = false,
    lime = accent.main,
    onLime = Color.White,
    chip = Color(accent.chipColor),
    accentOnInk = Color(accent.onDarkColor),
    ink = accent.ink,
)

fun darkAhorro(accent: AccentColor = AccentColor.CLASSIC) = AhorroColors(
    bg = mix(accent.ink, Color.Black, 0.78f),
    surface = mix(accent.ink, Color.Black, 0.64f),
    surface2 = mix(accent.ink, Color.Black, 0.52f),
    border = Color(0x14F5F3EF),
    text = Color(0xFFF5F3EF),
    muted = Color(0xFFA9ACB0),
    accent = Color(accent.onDarkColor),
    accentStrong = Color(accent.onDarkColor),
    danger = Color(0xFFE8998F),
    isDark = true,
    lime = accent.main,
    onLime = Color.White,
    chip = mix(accent.ink, Color.Black, 0.45f),
    accentOnInk = Color(accent.onDarkColor),
    ink = accent.ink,
)

/** El color fuerte del tema (30 %): hoja del detalle, contador del inicio y barra de abajo. */
fun inkAhorro(base: AhorroColors) = AhorroColors(
    bg = base.ink,
    surface = mix(base.ink, Color.White, 0.07f),
    surface2 = mix(base.ink, Color.White, 0.14f),
    border = Color(0x1AF5F3EF),
    text = Color(0xFFF5F3EF),
    muted = mix(base.ink, Color.White, 0.72f),
    accent = base.accentOnInk,
    accentStrong = base.accentOnInk,
    danger = Color(0xFFF0A99F),
    isDark = true,
    lime = base.lime,
    onLime = base.onLime,
    chip = mix(base.ink, Color.White, 0.11f),
    accentOnInk = base.accentOnInk,
    ink = base.ink,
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
