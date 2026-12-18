package com.mindy.app.tools

/**
 * محرك حسابي محلي بسيط (بدون مكتبات خارجية).
 * يدعم + - * / % والأقواس والكسور والأرقام السالبة.
 */
object Calculator {

    fun evaluate(expression: String): Double? {
        val normalized = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", ".")
            .replace(" ", "")
        if (normalized.isBlank()) return null
        return try {
            val parser = Parser(normalized)
            val value = parser.parseExpression()
            if (parser.hasMore()) return null
            if (value.isNaN() || value.isInfinite()) null else value
        } catch (e: Exception) {
            null
        }
    }

    fun format(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "خطأ"
        val rounded = Math.round(value * 1_000_000.0) / 1_000_000.0
        return if (rounded == Math.floor(rounded) && Math.abs(rounded) < 1e15) {
            rounded.toLong().toString()
        } else {
            val text = String.format(java.util.Locale.US, "%.6f", rounded)
            text.trimEnd('0').trimEnd('.')
        }
    }

    private class Parser(private val text: String) {
        var index = 0
        val length = text.length

        fun hasMore(): Boolean = index < length

        private fun peek(): Char? = if (index < length) text[index] else null

        fun parseExpression(): Double {
            var value = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> { index++; value += parseTerm() }
                    '-' -> { index++; value -= parseTerm() }
                    else -> return value
                }
            }
        }

        private fun parseTerm(): Double {
            var value = parseFactor()
            while (true) {
                when (peek()) {
                    '*' -> { index++; value *= parseFactor() }
                    '/' -> { index++; value /= parseFactor() }
                    '%' -> { index++; value %= parseFactor() }
                    else -> return value
                }
            }
        }

        private fun parseFactor(): Double {
            when (peek()) {
                '+' -> { index++; return parseFactor() }
                '-' -> { index++; return -parseFactor() }
                '(' -> {
                    index++
                    val value = parseExpression()
                    if (peek() == ')') index++
                    return value
                }
            }
            return parseNumber()
        }

        private fun parseNumber(): Double {
            val start = index
            while (index < length && (text[index].isDigit() || text[index] == '.')) index++
            if (start == index) throw IllegalArgumentException("رقم غير صالح")
            return text.substring(start, index).toDouble()
        }
    }
}
