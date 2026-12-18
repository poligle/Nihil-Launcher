package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sqrt

class CalculatorTest {
    private fun eval(expression: String): Double = Calculator.evaluate(expression) ?: error("null for $expression")

    @Test
    fun precedenceAndAssociativity() {
        assertEquals(4.0, eval("2+2"), 0.0)
        assertEquals(14.0, eval("2+3*4"), 0.0)
        assertEquals(20.0, eval("(2+3)*4"), 0.0)
        assertEquals(-4.0, eval("-2^2"), 0.0)
        assertEquals(512.0, eval("2^3^2"), 0.0)
        assertEquals(1.0, eval("10 mod 3"), 0.0)
        assertEquals(2.5, eval("10/4"), 0.0)
    }

    @Test
    fun implicitProductsConstantsAndFunctions() {
        assertEquals(2 * PI, eval("2pi"), 1e-12)
        assertEquals(15.0, eval("3(4+1)"), 0.0)
        assertEquals(E, eval("e"), 1e-12)
        assertEquals(4.0, eval("sqrt(16)"), 0.0)
        assertEquals(sqrt(2.0), eval("sqrt(2)"), 1e-12)
        assertEquals(1.0, eval("sin(pi/2)"), 1e-12)
        assertEquals(3.0, eval("log(1000)"), 1e-12)
        assertEquals(120.0, eval("5!"), 0.0)
        assertEquals(1001.0, eval("1e3+1"), 0.0)
    }

    @Test
    fun localeAndSymbols() {
        assertEquals(3.0, eval("1,5*2"), 0.0)
        assertEquals(1.5, eval("2×3÷4"), 0.0)
        assertEquals(-1.0, eval("2−3"), 0.0)
    }

    @Test
    fun invalidInputIsNull() {
        assertNull(Calculator.evaluate("2+"))
        assertNull(Calculator.evaluate("whatsapp"))
        assertNull(Calculator.evaluate("7-zip"))
        assertNull(Calculator.evaluate("(1+2"))
        assertNull(Calculator.evaluate("0/0"))
        assertNull(Calculator.evaluate("3.5!"))
    }

    @Test
    fun format() {
        assertEquals("0.3", Calculator.format(0.1 + 0.2))
        assertEquals("-2.5", Calculator.format(-2.5))
        assertEquals("0.333333333333", Calculator.format(1 / 3.0))
        assertEquals("1000000", Calculator.format(1e6))
        assertEquals("1e+20", Calculator.format(1e20))
        assertEquals("∞", Calculator.format(eval("1/0")))
        assertEquals("0", Calculator.format(0.0))
    }

    @Test
    fun wholeNumbersUpTo15DigitsAreExact() {
        assertEquals("1099511627776", Calculator.calculate("2^40")?.text)
        assertEquals("35184372088832", Calculator.calculate("2^45")?.text)
        assertEquals("123457159370367", Calculator.calculate("123456789*1000003")?.text)
        assertEquals("281474976710655", Calculator.calculate("0xffffffffffff")?.text)
        assertEquals("999999999999999", Calculator.calculate("999999999999999")?.text)
        assertEquals("-999999999999999", Calculator.format(-999999999999999.0))
    }

    @Test
    fun bigAndTinyNumbersKeepTwelveDigits() {
        assertEquals("1.12589990684e+15", Calculator.calculate("2^50")?.text)
        assertEquals("1e+15", Calculator.format(1e15))
        assertEquals("-1.15292150461e+18", Calculator.format(-1.152921504606847e18))
        assertEquals("1.23456789012e-10", Calculator.format(1.23456789012345e-10))
        assertEquals(2.0.pow(50), eval("1.12589990684e+15"), 1e4)
    }

    @Test
    fun lcmThatOverflowsGivesNothing() {
        assertTrue(Calculator.calculate("lcm(1099511627776; 205891132094649)")?.failed == true)
        assertEquals(205891132094649.0 * 4, eval("lcm(4; 205891132094649)"), 0.0)
    }

    @Test
    fun oddRootsOfNegativesAsRootDoesThem() {
        assertEquals("-2", Calculator.calculate("(-8)^(1/3)")?.text)
        assertEquals(4.0, eval("(-8)^(2/3)"), 1e-12)
        assertEquals(-0.5, eval("(-8)^(-1/3)"), 1e-12)
        assertEquals(-2.0, eval("(-32)^(1/5)"), 1e-12)
        assertNull(Calculator.evaluate("(-8)^0.5"))
    }

    @Test
    fun aTinyPowerOfANegativeIsNoRoot() {
        assertNull(Calculator.evaluate("(-8)^(1e-20)"))
        assertNull(Calculator.evaluate("(-8)^(1e-10)"))
        assertEquals(-1.0, eval("(-1)^(1/999)"), 0.0)
    }

    @Test
    fun deepNestingGivesNothingAndNoCrash() {
        val inputs = listOf(
            "(".repeat(3000) + "1" + ")".repeat(3000),
            "(".repeat(300) + "1" + ")".repeat(300),
            "-".repeat(20000) + "1",
            "-".repeat(999) + "1",
            "diff(" + "(".repeat(3000) + "x" + ")".repeat(3000) + ")",
            "diff(" + List(300) { "x" }.joinToString("/") + ")",
        )
        for (input in inputs) {
            var escaped: Throwable? = null
            val thread = Thread(null, {
                try {
                    Calculator.calculate(input)
                } catch (e: Throwable) {
                    escaped = e
                }
            }, "calc", 1L shl 20)
            thread.start()
            thread.join()
            assertNull("escaped from calculate(${input.take(12)}…)", escaped)
        }
        assertEquals("1", Calculator.calculate("(".repeat(150) + "1" + ")".repeat(150))?.text)
    }

    @Test
    fun aCalculationStopsWhenItsThreadIsInterrupted() {
        var answer: Calculator.Answer? = Calculator.Answer(0.0, "")
        val thread = Thread {
            Thread.currentThread().interrupt()
            answer = Calculator.calculate("sum(i; i; 1; 1000000)")
        }
        thread.start()
        thread.join()
        assertNull(answer)
        assertEquals("500000500000", Calculator.calculate("sum(i; i; 1; 1000000)")?.text)
    }

    @Test
    fun accentedUnitsAndGreekMuConvert() {
        assertEquals("365.25 d", Calculator.calculate("1 año en días")?.text)
        assertEquals("24 h", Calculator.calculate("1 día en horas")?.text)
        assertEquals("30000 m²", Calculator.calculate("3 hectáreas en m2")?.text)
        assertEquals("1000 nm", Calculator.calculate("1 μm to nm")?.text)
        assertEquals("1000 nm", Calculator.calculate("1 µm to nm")?.text)
        assertTrue(Calculator.isConversion("2 años en semanas"))
    }

    @Test
    fun percentagesAsTheDesktopReadsThem() {
        assertEquals(230.0, eval("200 + 15%"), 1e-9)
        assertEquals(170.0, eval("200 - 15%"), 1e-9)
        assertEquals(30.0, eval("200 * 15%"), 1e-9)
        assertEquals(0.15, eval("15%"), 1e-12)
        assertEquals(1.3, eval("(1 + 30%)"), 1e-12)
    }

    @Test
    fun moreFunctionsAndDegrees() {
        assertEquals(0.5, eval("sin(30°)"), 1e-12)
        assertEquals(4.0, eval("max(3; 4)"), 0.0)
        assertEquals(3.0, eval("min(3, 4, 5)"), 0.0)
        assertEquals(3.5, eval("max(3,5; 1)"), 0.0)
        assertEquals(5.0, eval("hypot(3; 4)"), 1e-12)
        assertEquals(6.0, eval("gcd(12; 18)"), 0.0)
        assertEquals(36.0, eval("lcm(12; 18)"), 0.0)
        assertEquals(3.0, eval("root(27; 3)"), 1e-12)
        assertEquals(-3.0, eval("root(-27; 3)"), 1e-12)
        assertEquals(3.0, eval("log(8; 2)"), 1e-12)
        assertEquals(3.0, eval("ceil(2.1)"), 0.0)
        assertEquals(2.0, eval("trunc(2.9)"), 0.0)
        assertEquals(2 * Math.PI, eval("tau"), 1e-12)
    }

    @Test
    fun basesAndConversions() {
        assertEquals(255.0, eval("0xff"), 0.0)
        assertEquals(10.0, eval("0b1010"), 0.0)
        assertEquals("0xff", Calculator.calculate("255 to hex")?.text)
        assertEquals("0b1010", Calculator.calculate("10 a bin")?.text)
        assertEquals("8.04672 km", Calculator.calculate("5 mi to km")?.text)
        assertEquals("212 °F", Calculator.calculate("100 °C to °F")?.text)
        assertEquals("37.7777777778 °C", Calculator.calculate("100 f to c")?.text)
        assertEquals("1.5 h", Calculator.calculate("90 min en h")?.text)
        assertEquals("1000 MB", Calculator.calculate("1 gb to mb")?.text)
        assertEquals("2.2 km", Calculator.calculate("(1 + 1,2) km to km")?.text)
        assertNull(Calculator.calculate("5 km to kg"))
        assertTrue(Calculator.isConversion("10 km to mi"))
        assertFalse(Calculator.isConversion("go to work"))
    }

    @Test
    fun aCommaSeparatesArgumentsUnlessASemicolonDoes() {
        assertEquals(2.0, eval("max(1,2)"), 0.0)
        assertEquals(1.0, eval("min(1,5,2)"), 0.0)
        assertEquals(6.0, eval("gcd(12,18)"), 0.0)
        assertEquals(-2.0, eval("root(-8,3)"), 1e-12)
        assertEquals(3.0, eval("log(8,2)"), 1e-12)
        assertEquals(3.5, eval("max(3,5; 1)"), 0.0)
        assertEquals(2.5, eval("max(1,5; 2,5)"), 0.0)
        assertEquals(2.5, eval("max(1,5; sqrt(6,25))"), 0.0)
        assertEquals(1.5, eval("sqrt(2,25)"), 0.0)
        assertEquals(3.0, eval("(1,5)*2"), 0.0)
        assertEquals(2.25, eval("max(1,2) + 0,25"), 0.0)
        assertEquals(1.0 / 3, eval("int(x^2,0,1)"), 1e-9)
        assertEquals(55.0, eval("sum(k,k,1,10)"), 0.0)
        assertEquals("max(1;2)", Calculator.commas("max(1,2)"))
        assertEquals("max(3.5; 1)", Calculator.commas("max(3,5; 1)"))
        assertEquals("1.5*max (2;3)", Calculator.commas("1,5*max (2,3)"))
    }

    @Test
    fun aCommaAndASpaceSeparateAndLeaveTheOthersDecimal() {
        assertEquals(2.0, eval("max(1,5, 2)"), 0.0)
        assertEquals(0.5, eval("min(0,5, 3)"), 0.0)
        assertEquals(2.5, eval("max(2,5 , 1)"), 0.0)
        assertEquals(2.5, eval("root(15,625, 3)"), 1e-12)
        assertEquals(2.0, eval("max(1, 2)"), 0.0)
        assertEquals(2.5, eval("max(1,5, 2,5)"), 0.0)
        // Only that level counts: the inner call has no space, so its commas separate.
        assertEquals(3.5, eval("max(1,5, max(2,3) + 0,5)"), 1e-12)
        assertEquals("max(1.5; 2)", Calculator.commas("max(1,5, 2)"))
    }
}
