package com.mindy.app

import com.mindy.app.tools.Calculator
import com.mindy.app.tools.PercentTools
import com.mindy.app.tools.TimeTools
import com.mindy.app.tools.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculatorTest {

    @Test
    fun addsNumbers() {
        assertEquals(7.0, Calculator.evaluate("3+4")!!, 0.0001)
    }

    @Test
    fun respectsPrecedence() {
        assertEquals(14.0, Calculator.evaluate("2+3*4")!!, 0.0001)
    }

    @Test
    fun handlesParentheses() {
        assertEquals(20.0, Calculator.evaluate("(2+3)*4")!!, 0.0001)
    }

    @Test
    fun handlesDecimalAndDivision() {
        assertEquals(2.5, Calculator.evaluate("5/2")!!, 0.0001)
    }

    @Test
    fun handlesUnaryMinus() {
        assertEquals(-5.0, Calculator.evaluate("-5")!!, 0.0001)
        assertEquals(1.0, Calculator.evaluate("3-2")!!, 0.0001)
    }

    @Test
    fun handlesArabicSymbols() {
        assertEquals(12.0, Calculator.evaluate("3×4")!!, 0.0001)
        assertEquals(3.0, Calculator.evaluate("9÷3")!!, 0.0001)
    }

    @Test
    fun rejectsInvalidExpression() {
        assertNull(Calculator.evaluate("3+"))
        assertNull(Calculator.evaluate("abc"))
        assertNull(Calculator.evaluate(""))
        assertNull(Calculator.evaluate("3/0"))
    }

    @Test
    fun formatsWholeNumbers() {
        assertEquals("7", Calculator.format(7.0))
        assertEquals("2.5", Calculator.format(2.5))
    }

    @Test
    fun percentTools() {
        assertEquals(25.0, PercentTools.percentOf(10.0, 250.0)!!, 0.0001)
        assertEquals(25.0, PercentTools.ratio(50.0, 200.0)!!, 0.0001)
        assertEquals(20.0, PercentTools.change(100.0, 120.0)!!, 0.0001)
        assertNull(PercentTools.ratio(1.0, 0.0))
        assertEquals(750.0, PercentTools.afterDiscount(1000.0, 25.0), 0.0001)
    }

    @Test
    fun unitConverterLengthAndTemperature() {
        assertEquals(1000.0, UnitConverter.convert("الطول", 1.0, "متر", "مليمتر")!!, 0.001)
        assertEquals(32.0, UnitConverter.convert("الحرارة", 0.0, "سيلزيوس", "فهرنهايت")!!, 0.001)
        assertEquals(100.0, UnitConverter.convert("الحرارة", 212.0, "فهرنهايت", "سيلزيوس")!!, 0.001)
        assertNull(UnitConverter.convert("الطول", 1.0, "متر", "غير موجود"))
    }

    @Test
    fun timeTools() {
        val a = TimeTools.toSeconds(1, 30, 0)
        val b = TimeTools.toSeconds(0, 45, 30)
        assertEquals("2:15:30", TimeTools.format(TimeTools.add(a, b)))
        assertEquals("0:44:30", TimeTools.format(TimeTools.subtract(a, b)))
        assertEquals("-0:44:30", TimeTools.format(TimeTools.subtract(b, a)))
    }
}
