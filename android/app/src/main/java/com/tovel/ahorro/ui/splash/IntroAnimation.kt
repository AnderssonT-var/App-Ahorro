package com.tovel.ahorro.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tovel.ahorro.R
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/**
 * Animación al abrir la app (~1,8 s): aparece un círculo lima, cae una moneda, sube «Ahorro»
 * y la firma «Desarrollado por A.T.». Se salta tocando la pantalla y no corre si el sistema
 * pide reducir animaciones. Siempre en la marca (lima), sin importar el acento elegido.
 */
@Composable
fun IntroAnimation(onFinished: () -> Unit) {
    val Lime = com.tovel.ahorro.ui.theme.LocalAhorroColors.current.lime
    val Night = com.tovel.ahorro.ui.theme.LocalAhorroColors.current.ink
    val reduce = LocalReduceMotion.current
    val circle = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val coin = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val sign = remember { Animatable(0f) }
    val out = remember { Animatable(0f) }
    val description = stringResource(R.string.intro_a11y)
    LaunchedEffect(Unit) {
        if (reduce) {
            onFinished()
            return@LaunchedEffect
        }
        val bounce = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1.2f)
        val a = async { circle.animateTo(1f, tween(550, easing = bounce)) }
        val b = async {
            delay(350)
            coin.animateTo(1f, tween(900, easing = CubicBezierEasing(0.3f, 0.7f, 0.3f, 1f)))
        }
        val c = async {
            delay(550)
            ring.animateTo(1f, tween(1400))
        }
        val d = async {
            delay(750)
            word.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        }
        val e = async {
            delay(1100)
            sign.animateTo(1f, tween(500))
        }
        a.await()
        b.await()
        d.await()
        e.await()
        delay(250)
        out.animateTo(1f, tween(380))
        c.cancel()
        onFinished()
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                alpha = 1f - out.value
                scaleX = 1f + 0.04f * out.value
                scaleY = 1f + 0.04f * out.value
            }
            .background(Night)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onFinished)
            .semantics { contentDescription = description }
            .testTag("intro_animation"),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    // Onda que se expande.
                    drawCircle(
                        Lime.copy(alpha = 0.8f * (1 - ring.value)),
                        radius = r * (0.6f + 1.2f * ring.value),
                        style = Stroke(2.dp.toPx()),
                    )
                    // Círculo lima que crece con rebote.
                    drawCircle(
                        Brush.radialGradient(
                            listOf(
                                androidx.compose.ui.graphics.lerp(Lime, Color.White, 0.35f),
                                Lime,
                                androidx.compose.ui.graphics.lerp(Lime, Color.Black, 0.2f),
                            ),
                            center = Offset(r * 0.7f, r * 0.6f),
                            radius = r,
                        ),
                        radius = (r - 14.dp.toPx()) * circle.value,
                    )
                }
                // Moneda que cae y rebota.
                Canvas(
                    Modifier.size(78.dp).graphicsLayer {
                        translationY = (1f - coin.value) * -120.dp.toPx()
                        rotationZ = (1f - coin.value) * -30f
                        alpha = (coin.value * 3f).coerceAtMost(1f)
                    },
                ) {
                    val r = size.minDimension / 2
                    drawCircle(Night, radius = r * 0.8f)
                    val w = 3.dp.toPx()
                    drawLine(Lime, Offset(r, r * 0.45f), Offset(r, r * 1.55f), w, StrokeCap.Round)
                    drawArc(
                        Lime,
                        200f,
                        230f,
                        false,
                        topLeft = Offset(r * 0.6f, r * 0.62f),
                        size = androidx.compose.ui.geometry.Size(
                            r * 0.8f,
                            r * 0.42f,
                        ),
                        style = Stroke(w, cap = StrokeCap.Round),
                    )
                    drawArc(
                        Lime,
                        20f,
                        230f,
                        false,
                        topLeft = Offset(r * 0.6f, r * 0.96f),
                        size = androidx.compose.ui.geometry.Size(
                            r * 0.8f,
                            r * 0.42f,
                        ),
                        style = Stroke(w, cap = StrokeCap.Round),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                stringResource(R.string.app_name),
                color = Color(0xFFF1F5EF),
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = MaterialTheme.typography.displaySmall.fontFamily,
                letterSpacing = (6f - 7.6f * word.value).sp,
                modifier = Modifier.graphicsLayer {
                    alpha = word.value
                    translationY = (1f - word.value) * 18.dp.toPx()
                },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.about_signature).uppercase(),
                color = Color(0xFFBFCBBE),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                modifier = Modifier.graphicsLayer { alpha = sign.value },
            )
        }
    }
}
