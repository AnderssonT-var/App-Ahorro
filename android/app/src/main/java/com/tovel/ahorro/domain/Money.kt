package com.tovel.ahorro.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Monedas admitidas. Todo el dinero se guarda en "centavos" (centésimas de la
 * unidad) como Long, también en las monedas sin decimales: así el modelo es
 * uniforme. [fractionDigits] solo decide cómo se muestra y redondea.
 * [unitFactor] escala los montos sugeridos (depósitos rápidos y plantillas)
 * para que tengan sentido en cada moneda.
 */
enum class AppCurrency(val code: String, val fractionDigits: Int, val unitFactor: Long) {
    USD("USD", 2, 1),
    MXN("MXN", 2, 10),
    EUR("EUR", 2, 1),
    COP("COP", 0, 1_000),
    PEN("PEN", 2, 1),
    ARS("ARS", 0, 1_000),
    CLP("CLP", 0, 1_000),
    GTQ("GTQ", 2, 1),
    ;

    /** El paso mínimo en centavos que se usa al generar tablas. */
    val minimumStepCents: Long get() = if (fractionDigits == 0) 100 else 1

    /** Depósitos rápidos (+5, +10, +20 en USD), en centavos. */
    val quickDepositsCents: List<Long> get() = listOf(5L, 10L, 20L).map { it * unitFactor * 100 }

    companion object {
        val DEFAULT = USD
        fun fromCode(code: String?): AppCurrency = entries.firstOrNull { it.code == code } ?: DEFAULT

        /** Sugiere la moneda según el país del teléfono, si está entre las admitidas. */
        fun suggestedFor(locale: Locale): AppCurrency = when (locale.country.uppercase()) {
            "MX" -> MXN
            "CO" -> COP
            "PE" -> PEN
            "AR" -> ARS
            "CL" -> CLP
            "GT" -> GTQ
            "ES", "DE", "FR", "IT", "PT", "NL", "BE", "AT", "IE", "FI", "GR" -> EUR
            else -> USD
        }
    }
}

/** Monto máximo admitido en una entrada: 100 000 millones de unidades. */
const val MAX_AMOUNT_CENTS: Long = 10_000_000_000_000L

object MoneyFormatter {
    fun format(cents: Long, currency: AppCurrency, locale: Locale = Locale.getDefault()): String {
        val format = NumberFormat.getCurrencyInstance(locale).apply {
            this.currency = Currency.getInstance(currency.code)
            minimumFractionDigits = currency.fractionDigits
            maximumFractionDigits = currency.fractionDigits
            roundingMode = RoundingMode.HALF_UP
        }
        return format.format(BigDecimal.valueOf(cents, 2))
    }

    /**
     * Monto sin ",00" cuando es entero ("$5", "$12.50"): para casillas y botones,
     * donde el espacio es poco.
     */
    fun formatCompact(cents: Long, currency: AppCurrency, locale: Locale = Locale.getDefault()): String {
        val format = NumberFormat.getCurrencyInstance(locale).apply {
            this.currency = Currency.getInstance(currency.code)
            val digits = if (cents % 100 == 0L) 0 else currency.fractionDigits
            minimumFractionDigits = digits
            maximumFractionDigits = digits
            roundingMode = RoundingMode.HALF_UP
        }
        return format.format(BigDecimal.valueOf(cents, 2))
    }

    /** Formato corto para casillas, gráficos y el widget ("$1.2K" a partir de 10 000). */
    fun formatShort(cents: Long, currency: AppCurrency, locale: Locale = Locale.getDefault()): String {
        val units = BigDecimal.valueOf(cents, 2)
        if (units.abs() < BigDecimal(10_000)) return formatCompact(cents, currency, locale)
        val symbol = Currency.getInstance(currency.code).getSymbol(locale)
        val (value, suffix) = when {
            units.abs() >= BigDecimal(1_000_000_000) -> units.divide(BigDecimal(1_000_000_000)) to "B"
            units.abs() >= BigDecimal(1_000_000) -> units.divide(BigDecimal(1_000_000)) to "M"
            else -> units.divide(BigDecimal(1_000)) to "K"
        }
        val number = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
        return symbol + number.format(value.setScale(1, RoundingMode.HALF_UP)) + suffix
    }

    /** Texto editable (sin símbolo ni separador de miles) para un campo de monto. */
    fun toInput(cents: Long, currency: AppCurrency): String {
        val value = BigDecimal.valueOf(cents, 2)
        val scaled = if (currency.fractionDigits == 0) value.setScale(0, RoundingMode.HALF_UP) else value.stripTrailingZeros()
        val plain = scaled.toPlainString()
        return if (plain.contains('.') && scaled.scale() == 1) plain + "0" else plain
    }
}

object MoneyParser {
    /**
     * Convierte lo que escribe el usuario en centavos, sin pasar nunca por
     * Float/Double. Acepta "1500", "1.500", "1,500.50", "1.500,50", "12,5"…
     * Devuelve null si el texto no es un monto válido o supera el máximo.
     */
    fun parse(text: String, currency: AppCurrency): Long? {
        val cleaned = text.trim().filter { it.isDigit() || it == '.' || it == ',' }
        if (cleaned.isEmpty() || cleaned.none { it.isDigit() }) return null
        val lastDot = cleaned.lastIndexOf('.')
        val lastComma = cleaned.lastIndexOf(',')
        val decimalIndex: Int = when {
            lastDot >= 0 && lastComma >= 0 -> maxOf(lastDot, lastComma)
            lastDot >= 0 || lastComma >= 0 -> {
                val sep = if (lastDot >= 0) '.' else ','
                val index = maxOf(lastDot, lastComma)
                val occurrences = cleaned.count { it == sep }
                val digitsAfter = cleaned.length - index - 1
                if (occurrences == 1 && digitsAfter in 1..2 && currency.fractionDigits > 0) index else -1
            }
            else -> -1
        }
        val integerPart = (if (decimalIndex >= 0) cleaned.substring(0, decimalIndex) else cleaned).filter { it.isDigit() }
        val fractionPart = if (decimalIndex >= 0) cleaned.substring(decimalIndex + 1).filter { it.isDigit() } else ""
        if (fractionPart.length > 2) return null
        if (integerPart.length > 15) return null
        val number = BigDecimal((integerPart.ifEmpty { "0" }) + "." + fractionPart.ifEmpty { "0" })
        val cents = number.movePointRight(2).setScale(0, RoundingMode.HALF_UP)
        if (cents > BigDecimal.valueOf(MAX_AMOUNT_CENTS)) return null
        val value = cents.toLong()
        return if (currency.fractionDigits == 0) (value / 100) * 100 else value
    }
}
