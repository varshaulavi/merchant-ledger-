package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object MoneyUtils {
    private val indianLocale = Locale("en", "IN")

    fun parseRupeesToPaise(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "")
        if (cleaned.isBlank()) return null
        return try {
            val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
            if (bd < BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100)).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun paiseToInputString(paise: Long): String {
        val rupees = paise / 100
        val rem = abs(paise % 100)
        return if (rem == 0L) rupees.toString() else "$rupees.${rem.toString().padStart(2, '0')}"
    }

    fun formatInr(paise: Long, showSign: Boolean = false): String {
        val absPaise = abs(paise)
        val whole = absPaise / 100
        val frac = absPaise % 100
        val formattedWhole = formatIndianInteger(whole)
        val prefix = when {
            paise < 0 -> "-₹"
            showSign && paise > 0 -> "+₹"
            else -> "₹"
        }
        return if (frac == 0L) {
            "$prefix$formattedWhole"
        } else {
            "$prefix$formattedWhole.${frac.toString().padStart(2, '0')}"
        }
    }

    fun formatInrExact(paise: Long): String {
        val absPaise = abs(paise)
        val whole = absPaise / 100
        val frac = absPaise % 100
        val formattedWhole = formatIndianInteger(whole)
        val prefix = if (paise < 0) "-₹" else "₹"
        return "$prefix$formattedWhole.${frac.toString().padStart(2, '0')}"
    }

    fun formatCompactInr(paise: Long): String {
        val rupees = paise / 100.0
        val absR = abs(rupees)
        val sign = if (paise < 0) "-" else ""
        return when {
            absR >= 1_00_00_000 -> "${sign}₹${String.format(indianLocale, "%.2f", absR / 1_00_00_000)}Cr"
            absR >= 1_00_000 -> "${sign}₹${String.format(indianLocale, "%.2f", absR / 1_00_000)}L"
            absR >= 1_000 -> "${sign}₹${String.format(indianLocale, "%.1f", absR / 1_000)}K"
            else -> formatInr(paise)
        }
    }

    private fun formatIndianInteger(value: Long): String {
        if (value < 1000L) return value.toString()
        val str = value.toString()
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }
}

object IndianDateUtils {
    private val indianLocale = Locale("en", "IN")

    fun formatDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", indianLocale)
        return sdf.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yy", indianLocale)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", indianLocale)
        return sdf.format(Date(millis))
    }

    fun formatTime(millis: Long): String {
        val sdf = SimpleDateFormat("hh:mm a", indianLocale)
        return sdf.format(Date(millis))
    }

    fun formatDayLabel(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM", indianLocale)
        return sdf.format(Date(millis))
    }

    fun formatMonthLabel(millis: Long): String {
        val sdf = SimpleDateFormat("MMM yy", indianLocale)
        return sdf.format(Date(millis))
    }

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfDaysAgoMillis(daysAgo: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfTodayMillis(nowMillis)
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMillis(monthsAgo: Int = 0, nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -monthsAgo)
        }
        return cal.timeInMillis
    }

    data class YearMonthValue(val year: Int, val month: Int) : Comparable<YearMonthValue> {
        override fun compareTo(other: YearMonthValue): Int {
            return if (year != other.year) year.compareTo(other.year) else month.compareTo(other.month)
        }

        fun previousMonths(count: Int): YearMonthValue {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -count)
            }
            return YearMonthValue(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }
    }

    fun currentYearMonth(nowMillis: Long = System.currentTimeMillis()): YearMonthValue {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return YearMonthValue(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun yearMonthFromMillis(millis: Long): YearMonthValue {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return YearMonthValue(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatMonthInput(ym: YearMonthValue): String {
        return "${ym.month.toString().padStart(2, '0')}/${ym.year}"
    }

    fun formatMonthDisplay(ym: YearMonthValue): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, ym.year)
            set(Calendar.MONTH, ym.month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return formatMonthLabel(cal.timeInMillis)
    }

    fun parseMonthYear(input: String): YearMonthValue? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        // Support MM/YYYY or M/YYYY or MM-YYYY
        val slashMatch = Regex("^(\\d{1,2})[/\\-](\\d{4})$").matchEntire(trimmed)
        if (slashMatch != null) {
            val m = slashMatch.groupValues[1].toIntOrNull() ?: return null
            val y = slashMatch.groupValues[2].toIntOrNull() ?: return null
            if (m in 1..12 && y in 2000..2100) return YearMonthValue(y, m)
            return null
        }

        // Support YYYY-MM or YYYY/MM
        val isoMatch = Regex("^(\\d{4})[/\\-](\\d{1,2})$").matchEntire(trimmed)
        if (isoMatch != null) {
            val y = isoMatch.groupValues[1].toIntOrNull() ?: return null
            val m = isoMatch.groupValues[2].toIntOrNull() ?: return null
            if (m in 1..12 && y in 2000..2100) return YearMonthValue(y, m)
            return null
        }

        // Support "Dec 2026" or "December 2026" or "Dec-2026"
        val patterns = listOf("MMM yyyy", "MMMM yyyy", "MMM-yyyy", "MMM/yyyy")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
                val date = sdf.parse(trimmed)
                if (date != null) {
                    val cal = Calendar.getInstance().apply { time = date }
                    val y = cal.get(Calendar.YEAR)
                    val m = cal.get(Calendar.MONTH) + 1
                    if (y in 2000..2100 && m in 1..12) return YearMonthValue(y, m)
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun startOfYearMonthMillis(ym: YearMonthValue): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, ym.year)
            set(Calendar.MONTH, ym.month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfYearMonthExclusiveMillis(ym: YearMonthValue): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, ym.year)
            set(Calendar.MONTH, ym.month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }
}

