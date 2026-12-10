package com.tovel.ahorro.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.ui.theme.GoalPalette
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.LocalReduceMotion

/** Miniatura cuadrada redondeada con el degradado del tema y un brillo, o la foto de portada. */
@Composable
fun GoalArt(icon: GoalIcon, theme: GoalTheme, coverPath: String?, size: Dp, modifier: Modifier = Modifier, circle: Boolean = false) {
    val palette = GoalPalette.of(theme)
    val cover = rememberCoverBitmap(coverPath)
    val shape = if (circle) CircleShape else RoundedCornerShape(size * 0.3f)
    Box(
        modifier.size(size).clip(shape)
            .background(Brush.linearGradient(listOf(palette.tint, palette.deep)))
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(this.size.width * 0.3f, this.size.height * 0.25f),
                        radius = this.size.minDimension * 0.6f,
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        if (cover != null) {
            Image(cover.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            AppIcon(iconRes(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.44f))
        }
    }
}

/** Anillo de avance con el porcentaje en el centro. */
@Composable
fun ProgressRing(progress: Float, size: Dp, modifier: Modifier = Modifier, stroke: Dp = 5.dp, label: String? = null) {
    val colors = LocalAhorroColors.current
    val reduce = LocalReduceMotion.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(progress) { anim.animateTo(progress.coerceIn(0f, 1f), tween(if (reduce) 0 else 900, easing = FastOutSlowInEasing)) }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.toPx()
            drawCircle(colors.surface2, radius = this.size.minDimension / 2 - w / 2, style = Stroke(w))
            drawArc(colors.lime, -90f, 360f * anim.value, false, style = Stroke(w, cap = StrokeCap.Round))
        }
        if (label != null) Text(label, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = colors.text)
    }
}

/** Botón redondo (negro sobre crema, gris sobre oscuro). */
@Composable
fun RoundButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = LocalAhorroColors.current.surface2,
    tint: Color = LocalAhorroColors.current.text,
    size: Dp = 46.dp,
) {
    Box(
        modifier.size(size).clip(CircleShape).background(container).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { AppIcon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp)) }
}

/** Píldora flotante del color de acento, como el botón «View cart» del video. */
@Composable
fun LimePill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = LocalAhorroColors.current
    Row(
        modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(31.dp)).background(colors.lime)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Text(
            text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = colors.onLime,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = if (leading == null) 14.dp else 0.dp),
        )
        trailing?.invoke()
    }
}

/** Círculo oscuro dentro de la píldora (contador o flecha). */
@Composable
fun PillBubble(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.heightIn(
            min = 46.dp,
        ).widthIn(min = 46.dp).clip(RoundedCornerShape(23.dp)).background(Color(0xFF0C100E)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

/** Punto que late (indicador «en vivo»). */
@Composable
fun LiveDot(modifier: Modifier = Modifier) {
    val colors = LocalAhorroColors.current
    val reduce = LocalReduceMotion.current
    val t = rememberInfiniteTransition(label = "live")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "p")
    Box(
        modifier.size(18.dp).drawBehind {
            if (!reduce) drawCircle(colors.lime.copy(alpha = 0.6f * (1 - p)), radius = 4.dp.toPx() + 6.dp.toPx() * p)
            drawCircle(colors.lime, radius = 4.dp.toPx())
        },
    )
}

/** Latido suave para la tarjeta del contador. */
@Composable
fun Modifier.heartbeat(): Modifier {
    if (LocalReduceMotion.current) return this
    val t = rememberInfiniteTransition(label = "beat")
    val s by t.animateFloat(
        1f,
        1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 2600
                1f at 0
                1.018f at 210
                1f at 420
                1.01f at 620
                1f at 900
            },
            RepeatMode.Restart,
        ),
        label = "s",
    )
    return this.scale(s)
}

/** Flotación lenta (moneda del contador). */
@Composable
fun Modifier.bobbing(): Modifier {
    if (LocalReduceMotion.current) return this
    val t = rememberInfiniteTransition(label = "bob")
    val y by t.animateFloat(0f, -6f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "y")
    return this.graphicsLayer { translationY = y.dp.toPx() }
}

/** Número que cuenta desde 0 hasta [cents] cada vez que aparece (en unidades enteras mientras cuenta). */
@Composable
fun CountUpMoney(cents: Long, currency: AppCurrency, modifier: Modifier = Modifier, fontSize: Int = 46) {
    val colors = LocalAhorroColors.current
    val reduce = LocalReduceMotion.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(cents) { anim.animateTo(1f, tween(if (reduce) 0 else 1500, easing = FastOutSlowInEasing)) }
    val shown = if (anim.value >= 1f) cents else ((cents * anim.value).toLong() / 100) * 100
    Text(
        MoneyFormatter.formatCompact(shown, currency),
        modifier = modifier,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-2).sp,
        color = colors.text,
        fontFamily = MaterialTheme.typography.displaySmall.fontFamily,
        maxLines = 1,
    )
}

/** Fila de pestañas subrayadas (Casillas · Avance · Plan · Historial). */
@Composable
fun UnderlineTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAhorroColors.current
    Row(modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).testTag("tab_index_$i").clickable(role = Role.Tab) { onSelect(i) }
                    .drawBehind {
                        val h = 2.5.dp.toPx()
                        drawRect(
                            if (on) colors.lime else Color.Transparent,
                            topLeft = Offset(0f, size.height - h),
                            size = androidx.compose.ui.geometry.Size(size.width, h),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (on) colors.text else colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}
