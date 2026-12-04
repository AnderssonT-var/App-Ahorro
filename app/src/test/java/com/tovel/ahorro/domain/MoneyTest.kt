package com.tovel.ahorro.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {
    private val usd = AppCurrency.USD

    @Test
    fun parse_variousFormats() {
        assertEquals(150_000L, MoneyParser.parse("1500", usd))
        assertEquals(150_000L, MoneyParser.parse("1.500", usd))
        assertEquals(150_000L, MoneyParser.parse("1,500", usd))
        assertEquals(150_050L, MoneyParser.parse("1,500.50", usd))
        assertEquals(150_050L, MoneyParser.parse("1.500,50", usd))
        assertEquals(1_250L, MoneyParser.parse("12,5", usd))
        assertEquals(1_205L, MoneyParser.parse("$ 12.05", usd))
        assertEquals(0L, MoneyParser.parse("0", usd))
    }

    @Test
    fun parse_rejectsGarbageAndHugeValues() {
        assertNull(MoneyParser.parse("", usd))
        assertNull(MoneyParser.parse("abc", usd))
        assertEquals(1_234_500L, MoneyParser.parse("12.345", usd))
        assertEquals(123_400L, MoneyParser.parse("1.234", usd))
        assertNull(MoneyParser.parse("999999999999999999", usd))
        assertNull(MoneyParser.parse("1.2.3,456", usd))
    }

    @Test
    fun parse_zeroDecimalCurrency_dropsCents() {
        assertEquals(150_000_00L, MoneyParser.parse("150.000", AppCurrency.CLP))
        assertEquals(1_200L, MoneyParser.parse("12", AppCurrency.COP))
    }

    @Test
    fun format_usesCurrencyAndLocale() {
        assertEquals("$1,500.50", MoneyFormatter.format(150_050, usd, Locale.US))
        val es = MoneyFormatter.format(150_050, AppCurrency.EUR, Locale.forLanguageTag("es-ES"))
        assertTrue(es, es.contains("1500,50") || es.contains("1.500,50"))
        val clp = MoneyFormatter.format(1_000_000_00, AppCurrency.CLP, Locale.forLanguageTag("es-CL"))
        assertTrue(clp, !clp.contains(","))
    }

    @Test
    fun format_hugeAmountsDoNotOverflow() {
        val text = MoneyFormatter.format(MAX_AMOUNT_CENTS, usd, Locale.US)
        assertEquals("$100,000,000,000.00", text)
        assertEquals("$12.3K", MoneyFormatter.formatShort(1_234_567, usd, Locale.US))
        assertEquals("$999", MoneyFormatter.formatShort(99_900, usd, Locale.US))
        assertEquals("$12.50", MoneyFormatter.formatCompact(1_250, usd, Locale.US))
        assertEquals("$5", MoneyFormatter.formatCompact(500, usd, Locale.US))
    }

    @Test
    fun toInput_roundTrips() {
        for (cents in listOf(0L, 5L, 50L, 1_00L, 1_50L, 123_456L)) {
            assertEquals(cents, MoneyParser.parse(MoneyFormatter.toInput(cents, usd), usd))
        }
    }

    @Test
    fun quickDeposits_scaleByCurrency() {
        assertEquals(listOf(500L, 1_000L, 2_000L), usd.quickDepositsCents)
        assertEquals(listOf(5_000_00L, 10_000_00L, 20_000_00L), AppCurrency.COP.quickDepositsCents)
    }
}
