package com.tovel.ahorro.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MoneyParser
import com.tovel.ahorro.ui.theme.GoalPalette
import com.tovel.ahorro.ui.theme.LocalAhorroColors
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import com.tovel.ahorro.ui.theme.Motion
import com.tovel.ahorro.ui.theme.SectionLabelStyle
import java.util.Currency

@DrawableRes
fun iconRes(icon: GoalIcon): Int = when (icon) {
    GoalIcon.SAVINGS -> R.drawable.ic_savings
    GoalIcon.TARGET -> R.drawable.ic_target
    GoalIcon.FLAG -> R.drawable.ic_flag
    GoalIcon.CAR -> R.drawable.ic_directions_car
    GoalIcon.FLIGHT -> R.drawable.ic_flight
    GoalIcon.HOME -> R.drawable.ic_home
    GoalIcon.MOTORCYCLE -> R.drawable.ic_two_wheeler
    GoalIcon.SCHOOL -> R.drawable.ic_school
    GoalIcon.HEALTH -> R.drawable.ic_medical_services
    GoalIcon.GIFT -> R.drawable.ic_redeem
    GoalIcon.FAVORITE -> R.drawable.ic_favorite
    GoalIcon.WORK -> R.drawable.ic_work
    GoalIcon.AUTO_AWESOME -> R.drawable.ic_auto_awesome
    GoalIcon.BEACH -> R.drawable.ic_beach_access
    GoalIcon.PHONE -> R.drawable.ic_smartphone
    GoalIcon.PETS -> R.drawable.ic_pets
    GoalIcon.ECO -> R.drawable.ic_eco
    GoalIcon.WATER -> R.drawable.ic_water
    GoalIcon.SUNNY -> R.drawable.ic_sunny
}

fun themeNameRes(theme: GoalTheme): Int = when (theme) {
    GoalTheme.SAGE -> R.string.theme_sage
    GoalTheme.OCEAN -> R.string.theme_ocean
    GoalTheme.SUNRISE -> R.string.theme_sunrise
    GoalTheme.BERRY -> R.string.theme_berry
    GoalTheme.AMBER -> R.string.theme_amber
    GoalTheme.GRAPHITE -> R.string.theme_graphite
}

@Composable
fun AppIcon(
    @DrawableRes res: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalAhorroColors.current.text,
) {
    Icon(painterResource(res), contentDescription = contentDescription, modifier = modifier, tint = tint)
}

/** Insignia circular con el ícono de la meta en el color de su tema. */
@Composable
fun GoalBadge(icon: GoalIcon, theme: GoalTheme, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val palette = GoalPalette.of(theme)
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(palette.gradient()),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(iconRes(icon), contentDescription = null, modifier = Modifier.size(size * 0.5f), tint = Color.White)
    }
}

/** Tarjeta base: superficie con esquinas de 24 dp. */
@Composable
fun AhorroCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(18.dp), content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalAhorroColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colors.surface,
        // En oscuro las tarjetas no llevan borde (como el prototipo); en claro, uno muy fino.
        border = if (colors.isDark) null else BorderStroke(1.dp, colors.border),
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = SectionLabelStyle.copy(fontFamily = MaterialTheme.typography.labelSmall.fontFamily),
        color = LocalAhorroColors.current.accent,
        modifier = modifier.semantics { heading() },
    )
}

/** Barra de progreso animada (respeta "reducir animaciones"). */
@Composable
fun GoalProgressBar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 10.dp, label: String? = null) {
    val reduce = LocalReduceMotion.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(if (reduce) 0 else Motion.LONG),
        label = "progress",
    )
    val track = LocalAhorroColors.current.surface2
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
            .background(track)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
                if (label != null) contentDescription = label
            },
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = LocalAhorroColors.current
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(colors.surface2), contentAlignment = Alignment.Center) {
            AppIcon(icon, contentDescription = null, modifier = Modifier.size(34.dp), tint = colors.accent)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, color = colors.text)
        Text(body, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = colors.muted)
        if (action != null) {
            Spacer(Modifier.height(6.dp))
            action()
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Campo de monto: acepta coma o punto y valida con [MoneyParser] (sin Float). */
@Composable
fun MoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    currency: AppCurrency,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    testTag: String? = null,
) {
    val symbol = remember(currency) { Currency.getInstance(currency.code).symbol }
    OutlinedTextField(
        value = value,
        onValueChange = { new -> if (new.length <= 18 && new.all { it.isDigit() || it == '.' || it == ',' }) onValueChange(new) },
        label = { Text(label) },
        prefix = { Text("$symbol ") },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        modifier = modifier.fillMaxWidth().let { if (testTag != null) it.testTag(testTag) else it },
    )
}

fun parseMoney(text: String, currency: AppCurrency): Long? = MoneyParser.parse(text, currency)

/** Ancho máximo de contenido para tablets: el contenido queda centrado y legible. */
fun Modifier.contentWidth(): Modifier = this.widthIn(max = 720.dp)

/** Oculta un elemento decorativo para TalkBack. */
fun Modifier.decorative(): Modifier = this.clearAndSetSemantics { }

fun currencyNameRes(currency: AppCurrency): Int = when (currency) {
    AppCurrency.USD -> R.string.currency_usd
    AppCurrency.MXN -> R.string.currency_mxn
    AppCurrency.EUR -> R.string.currency_eur
    AppCurrency.COP -> R.string.currency_cop
    AppCurrency.PEN -> R.string.currency_pen
    AppCurrency.ARS -> R.string.currency_ars
    AppCurrency.CLP -> R.string.currency_clp
    AppCurrency.GTQ -> R.string.currency_gtq
}

/**
 * Ancho fijo para diálogos con campos de texto: con el ancho por defecto de la
 * plataforma, un campo a todo el ancho puede entrar en un ciclo de medida.
 */
fun Modifier.dialogWidth(): Modifier = this.padding(horizontal = 24.dp).widthIn(max = 520.dp).fillMaxWidth()
