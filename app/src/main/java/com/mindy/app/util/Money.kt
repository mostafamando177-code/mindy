package com.mindy.app.util

import java.util.Locale
import kotlin.math.abs

object Money {
    @Volatile
    var defaultCurrency: String = "ج.م"

    fun format(amount: Double, currency: String = defaultCurrency): String {
        val rounded = Math.round(amount * 100.0) / 100.0
        val whole = rounded.toLong()
        val frac = Math.round(abs(rounded - whole) * 100).toInt()
        val grouped = groupThousands(abs(whole))
        val sign = if (rounded < 0) "-" else ""
        val text = if (frac == 0) "$sign$grouped" else String.format(Locale.US, "%s%s.%02d", sign, grouped, frac)
        return "$text $currency"
    }

    fun plain(amount: Double): String {
        val rounded = Math.round(amount * 100.0) / 100.0
        return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
        else String.format(Locale.US, "%.2f", rounded)
    }

    private fun groupThousands(value: Long): String {
        val s = value.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in s.length - 1 downTo 0) {
            sb.append(s[i])
            count++
            if (count % 3 == 0 && i != 0) sb.append(',')
        }
        return sb.reverse().toString()
    }

    fun parse(text: String): Double? {
        val cleaned = text.trim().replace(',', '.').replace(" ", "")
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }
}
