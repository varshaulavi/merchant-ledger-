package com.example

import com.example.data.util.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyFormatterTest {

    @Test
    fun formatInr_formatsIndianGroupingAndDecimals() {
        assertEquals("₹0", MoneyFormatter.formatInr(0L))
        assertEquals("₹1,250", MoneyFormatter.formatInr(125000L))
        assertEquals("₹1,25,000", MoneyFormatter.formatInr(12500000L))
        assertEquals("₹245.50", MoneyFormatter.formatInr(24550L))
    }

    @Test
    fun parseRupeesToPaise_parsesValidAndRejectsInvalid() {
        assertEquals(24550L, MoneyFormatter.parseRupeesToPaise("245.50"))
        assertEquals(24550L, MoneyFormatter.parseRupeesToPaise("₹245.5"))
        assertEquals(125000L, MoneyFormatter.parseRupeesToPaise("1,250"))
        assertNull(MoneyFormatter.parseRupeesToPaise("-50"))
        assertNull(MoneyFormatter.parseRupeesToPaise("12.345"))
        assertNull(MoneyFormatter.parseRupeesToPaise(""))
    }

    @Test
    fun computeOutstandingBalancePaise_clampsNonNegative() {
        assertEquals(
            75000L,
            MoneyFormatter.computeOutstandingBalancePaise(
                openingPaise = 50000L,
                creditPaise = 50000L,
                adjustmentPaise = 0L,
                paymentPaise = 25000L
            )
        )
        assertEquals(
            0L,
            MoneyFormatter.computeOutstandingBalancePaise(
                openingPaise = 10000L,
                creditPaise = 0L,
                adjustmentPaise = 0L,
                paymentPaise = 20000L
            )
        )
    }
}
