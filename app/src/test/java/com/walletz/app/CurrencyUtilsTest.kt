package com.walletz.app

import com.walletz.app.util.CurrencyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyUtilsTest {

    @Test
    fun formatRupiah_handlesPositiveZeroAndNegative() {
        assertEquals("Rp 0", CurrencyUtils.formatRupiah(0L))
        assertEquals("Rp 150.000", CurrencyUtils.formatRupiah(150_000L))
        assertEquals("-Rp 25.000", CurrencyUtils.formatRupiah(-25_000L))
    }

    @Test
    fun parseAmountDetailed_handlesThousandsAndDecimalsProperly() {
        val grouped = CurrencyUtils.parseAmountDetailed("150.000", allowNegative = false)
        assertEquals(CurrencyUtils.ParseResult.Success(150_000L), grouped)

        val decimalDot = CurrencyUtils.parseAmountDetailed("10.5", allowNegative = false)
        assertEquals(CurrencyUtils.ParseResult.Success(10L), decimalDot)

        val decimalComma = CurrencyUtils.parseAmountDetailed("25.000,75", allowNegative = false)
        assertEquals(CurrencyUtils.ParseResult.Success(25_000L), decimalComma)
    }

    @Test
    fun parseAmountDetailed_handlesNegativeAndOverflow() {
        val negAllowed = CurrencyUtils.parseAmountDetailed("-50.000", allowNegative = true)
        assertEquals(CurrencyUtils.ParseResult.Success(-50_000L), negAllowed)

        val negDisallowed = CurrencyUtils.parseAmountDetailed("-50.000", allowNegative = false)
        assertTrue(negDisallowed is CurrencyUtils.ParseResult.Invalid)

        val overflow = CurrencyUtils.parseAmountDetailed("99999999999999999999", allowNegative = false)
        assertTrue(overflow is CurrencyUtils.ParseResult.Overflow)
    }
}
