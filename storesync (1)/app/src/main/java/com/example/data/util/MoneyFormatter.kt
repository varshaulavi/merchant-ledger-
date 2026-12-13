package com.example.data.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object MoneyFormatter {

    fun formatInr(paise: Long, showZeroDecimals: Boolean = false): String {
        val sign = if (paise < 0) "-" else ""
        val absPaise = abs(paise)
        val rupees = absPaise / 100L
        val remPaise = (absPaise % 100L).toInt()
        val formattedRupees = formatIndianGrouping(rupees)
        return if (remPaise == 0 && !showZeroDecimals) {
            "$sign₹$formattedRupees"
        } else {
            val paiseStr = remPaise.toString().padStart(2, '0')
            "$sign₹$formattedRupees.$paiseStr"
        }
    }

    fun formatIndianGrouping(value: Long): String {
        val raw = value.toString()
        if (raw.length <= 3) return raw
        val lastThree = raw.takeLast(3)
        val rest = raw.dropLast(3)
        val sb = StringBuilder()
        var i = rest.length
        while (i > 0) {
            val start = maxOf(0, i - 2)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, rest.substring(start, i))
            i -= 2
        }
        return "$sb,$lastThree"
    }

    fun formatEditableRupees(paise: Long): String {
        val rupees = paise / 100L
        val rem = (paise % 100L).toInt()
        return if (rem == 0) {
            rupees.toString()
        } else {
            val symbols = DecimalFormatSymbols(Locale.US)
            DecimalFormat("0.00", symbols).format(paise / 100.0)
        }
    }

    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "")
        if (cleaned.isEmpty()) return null
        if (!Regex("""^\d+(\.\d{1,2})?$""").matches(cleaned)) return null
        val parts = cleaned.split('.')
        val rupees = parts[0].toLongOrNull() ?: return null
        val paisePart = when (parts.getOrNull(1)?.length) {
            null -> 0L
            1 -> (parts[1].toLongOrNull() ?: return null) * 10L
            2 -> parts[1].toLongOrNull() ?: return null
            else -> return null
        }
        return rupees * 100L + paisePart
    }

    fun computeOutstandingBalancePaise(
        openingPaise: Long,
        creditPaise: Long,
        adjustmentPaise: Long,
        paymentPaise: Long
    ): Long {
        val net = openingPaise + creditPaise + adjustmentPaise - paymentPaise
        return maxOf(0L, net)
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Just now"
        val formatter = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        return formatter.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "Today"
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return formatter.format(Date(millis))
    }
}
