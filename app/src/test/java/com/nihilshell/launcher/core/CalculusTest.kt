package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

class CalculusTest {
    private fun text(expression: String): String? = Calculator.calculate(expression)?.takeUnless { it.failed }?.text

    private fun failed(expression: String): Boolean = Calculator.calculate(expression)?.failed == true

    private fun value(expression: String): Double = Calculator.calculate(expression)?.value ?: error("null for $expression")

    @Test
    fun derivatives() {
        assertEquals("2x", text("diff(x^2)"))
        assertEquals("cos(x)", text("diff(sin(x))"))
        assertEquals("e^x", text("diff(e^x)"))
        assertEquals("sin(x) + x*cos(x)", text("diff(x*sin(x))"))
        assertEquals("1/x", text("deriva(ln(x))"))
        assertEquals("6t", text("diff(3t^2; t)"))
        assertEquals(12.0, value("diff(x^3; 2)"), 1e-9)
        assertEquals(-1.0, value("diff(cos(x); x; pi/2)"), 1e-9)
    }

    @Test
    fun integrals() {
        assertEquals("x^3/3 + C", text("integrate(x^2)"))
        assertEquals("-cos(x) + C", text("integrate(sin(x))"))
        assertEquals("ln(abs(x)) + C", text("integral(1/x)"))
        assertEquals("e^x + C", text("integrate(e^x)"))
        assertEquals(9.0, value("integrate(x^2; 0; 3)"), 1e-9)
        assertEquals(2.0, value("integrate(sin(x); 0; pi)"), 1e-9)
        assertEquals(1.0, value("integrate(e^(-x); 0; inf)"), 1e-6)
        assertEquals(Math.sqrt(Math.PI), value("integra(e^(-x^2); -inf; inf)"), 1e-6)
    }

    @Test
    fun divergentIntegralsSaySo() {
        assertNull(text("integrate(1/x; -1; 1)"))
        assertNull(text("integrate(1/x^2; -1; 1)"))
        assertNull(text("integrate(1/x; 1; inf)"))
        assertNull(text("integrate(1/x; 0; 1)"))
        assertNull(text("integrate(tan(x); 0; 3)"))
    }

    @Test
    fun oscillatingImproperIntegralsGiveNoFalseNumber() {
        Calculator.calculate("integrate(sin(x)/x; 0; inf)")?.takeUnless { it.failed }?.let { assertEquals(PI / 2, it.value, 1e-6) }
        Calculator.calculate("integrate(sin(x^2); 0; inf)")?.takeUnless { it.failed }?.let { assertEquals(sqrt(PI / 8), it.value, 1e-6) }
        assertNull(text("integrate(cos(x); 0; inf)"))
    }

    @Test
    fun singularitiesAtTheEndsAndKinksInside() {
        assertEquals("2", text("integrate(1/sqrt(x); 0; 1)"))
        assertEquals("4", text("integrate(1/sqrt(abs(x)); -1; 1)"))
        assertEquals("-1", text("integrate(ln(x); 0; 1)"))
        assertEquals("10", text("integrate(x^(-0.9); 0; 1)"))
        assertEquals("0.29", text("integrate(abs(x-0.3); 0; 1)"))
        assertEquals("2", text("integrate(x^2*e^(-x); 0; inf)"))
    }

    @Test
    fun powersOfEPrintAsTheyRead() {
        assertEquals("(e^x - x*e^x)/e^(2x)", text("diff(x/e^x)"))
        assertEquals("(-0.5)^2", Symbolic.print(Symbolic.Node.Pow(Symbolic.Node.Num(-0.5), Symbolic.Node.Num(2.0))))
        assertEquals("(e^x)^x", Symbolic.print(Symbolic.Node.Pow(Symbolic.Node.Fn("exp", Symbolic.Node.Var("x")), Symbolic.Node.Var("x"))))
        for (input in listOf("x/e^x", "1/e^x", "sin(x)/e^x", "x^2/e^(3x)")) {
            val d = Symbolic.derivative(Symbolic.parse(input), "x")
            val again = Symbolic.parse(Symbolic.print(d))
            for (x in listOf(-1.3, 0.4, 2.2)) {
                val want = Symbolic.eval(d, mapOf("x" to x))
                assertEquals("${Symbolic.print(d)} at $x", want, Symbolic.eval(again, mapOf("x" to x)), 1e-9 * maxOf(1.0, abs(want)))
            }
        }
    }

    @Test
    fun equations() {
        assertEquals("x = -2, x = 2", text("solve(x^2 = 4)"))
        assertEquals("x = -0.5", text("resuelve(2x + 1)"))
        assertEquals("x = 0", text("solve(x^2)"))
        assertNull(text("solve(x^2 = -1)"))
    }

    @Test
    fun solveDoesNotInventRootsBesideEvenOnes() {
        assertEquals("x = 0", text("solve(x^4)"))
        assertEquals("x = 1", text("solve((x-1)^4)"))
        assertEquals("x = 0", text("solve(x^6)"))
        assertEquals("x = 0.12345", text("solve((x-0.12345)^4)"))
        assertNull(text("solve(x^2 + 1e-14)"))
    }

    @Test(timeout = 1500)
    fun solveFindsNothingWhereTheFunctionOnlyUnderflows() {
        assertNull(text("solve(e^x)"))
        assertNull(text("solve(e^x = 0)"))
        assertNull(text("solve(exp(-x^2))"))
        assertNull(text("solve(2^(-x^2))"))
    }

    @Test
    fun solveFindsDoubleRootsBetweenTheSteps() {
        val third = text("solve(9x^2-6x+1)") ?: error("no root for 9x^2-6x+1")
        assertTrue(third, third.startsWith("x = 0.33333"))
        assertEquals("x = 0.1", text("solve(x^2-0.2x+0.01)"))
        assertEquals("x = -2.5, x = 7", text("solve((x+2.5)^2*(x-7))"))
        assertEquals("x = 0.3337", text("solve(abs(x-0.3337))"))
    }

    @Test
    fun solveFindsARootBesideOneOnTheSteps() {
        assertEquals("x = 0, x = 0.0005", text("solve(x*(x-0.0005))"))
        assertEquals("x = 0, x = 0.0005", text("solve(2x^2 - 0.001x)"))
        assertEquals("x = 0, x = 0.0001", text("solve(x*(x-0.0001))"))
        assertEquals("x = 0.9999, x = 1", text("solve((x-1)*(x-0.9999))"))
        assertEquals("x = 1000, x = 1000.01", text("solve((x-1000)*(x-1000.01))"))
        assertEquals("x = 1000000, x = 1000100", text("solve((x-1e6)*(x-1e6-100))"))
        assertEquals("x = -1e-10, x = 1e-10", text("solve(x^2 - 1e-20)"))
    }

    @Test
    fun solveLooksPastAThousand() {
        assertEquals("x = 1000", text("solve(x = 1000)"))
        assertEquals("x = 2000", text("solve(x = 2000)"))
        assertEquals("x = 1000000", text("solve(x/1e6 - 1)"))
        assertEquals("x = -1000000, x = 1000000", text("solve(x^2 - 1e12)"))
        assertEquals("x = 1e-300", text("solve(x - 1e-300)"))
    }

    @Test(timeout = 1500)
    fun solveShowsTheRootsNearestZeroQuickly() {
        val sines = text("solve(sin(x))") ?: error("no roots for sin(x)")
        assertTrue(sines, sines.startsWith("x = -9.42477796077, x = -6.28318530718, x = -3.14159265359, x = 0, x = 3.14159265359"))
        val fast = text("solve(sin(1000x))") ?: error("no roots for sin(1000x)")
        assertTrue(fast, fast.contains("x = -0.00314159265359, x = 0, x = 0.00314159265359"))
        assertNull(text("solve(sin(1000x) + 2)"))
    }

    @Test
    fun seriesAndLimits() {
        assertEquals(385.0, value("sum(i^2; i; 1; 10)"), 0.0)
        assertEquals(120.0, value("product(k; k; 1; 5)"), 0.0)
        assertEquals(1.0, value("limit(sin(x)/x; x; 0)"), 1e-9)
        assertEquals(Math.E, value("limit((1 + 1/n)^n; n; inf)"), 1e-6)
    }

    @Test
    fun limitsShowNineRightDigits() {
        assertEquals("2.71828183", text("limit((1+1/n)^n; n; inf)"))
        assertEquals("2.71828183", text("limit((1+x)^(1/x); x; 0)"))
        assertEquals("0.693147181", text("limit((2^x-1)/x; x; 0)"))
        assertEquals("0.5", text("limit(sqrt(x^2+x)-x; x; inf)"))
        assertEquals("0", text("limit(x*sin(1/x); x; 0)"))
        assertNull(text("limit(abs(x)/x; x; 0)"))
        assertNull(text("limit(sin(x); x; inf)"))
    }

    @Test
    fun limitsWhereFloatingPointRunsOutNearThePoint() {
        assertEquals("0.166666667", text("limit((x-sin(x))/x^3; x; 0)"))
        assertEquals("0.333333333", text("limit((tan(x)-x)/x^3; x; 0)"))
        assertEquals("0.5", text("limit((1-cos(x))/x^2; x; 0)"))
        assertEquals(exp(-0.5), value("limit(cos(x)^(1/x^2); x; 0)"), 1e-8)
        assertEquals(exp(-0.5), value("limit(cos(1/n)^(n^2); n; inf)"), 1e-8)
        assertEquals(Math.E, value("limit((1+sin(x)^2)^(1/x^2); x; 0)"), 1e-8)
        assertNull(text("limit((1-cos(x))/x^4; x; 0)"))
        assertNull(text("limit(1/x^2; x; 0)"))
    }

    @Test
    fun exponentWithPlusInCalculus() {
        assertEquals("1000", text("integrate(1; 0; 1e+3)"))
        assertEquals(2e3, value("diff(x^2; 1e+3)"), 1e-9)
    }

    @Test
    fun derivativeOfAnOddRootAtANegative() {
        assertEquals(1.0 / 12, value("diff(x^(1/3); -8)"), 1e-9)
        assertEquals(1.0 / 12, value("diff(cbrt(x); -8)"), 1e-9)
    }

    @Test
    fun theRestStillWorks() {
        assertEquals(4.0, value("2+2"), 0.0)
        assertEquals("0xff", text("255 to hex"))
        assertNull(text("diff(x*y)"))
    }

    @Test
    fun limitsSayErrorRatherThanAWrongNumber() {
        assertEquals("0", text("limit(abs(x)^0.5; x; 0)"))
        assertEquals("0", text("limit(sqrt(abs(x)); x; 0)"))
        assertTrue(failed("limit(cos(pi/x); x; 0)"))
        assertTrue(failed("limit(sin(pi/x); x; 0)"))
        assertTrue(failed("limit(e^x; x; inf)"))
        assertTrue(failed("limit(1/x; x; 0)"))
        assertEquals("9", text("limit(x^2; x; 3)"))
        assertEquals("-1000000", text("limit(1/(x-1e-6); x; 0)"))
    }

    @Test
    fun derivativesOnlyWhereThereIsOne() {
        assertTrue(failed("diff((-1)^x)"))
        assertTrue(failed("diff(abs(x); x; 0)"))
        assertEquals("1", text("diff(abs(x); x; 2)"))
        assertEquals("0.0833333333333", text("diff(x^(1/3); x; -8)"))
    }

    @Test
    fun equationsSayWhatTheyFound() {
        assertTrue(failed("solve(x^2 = -1)"))
        assertEquals("x = 1, x = 1.0000001", text("solve((x-1)*(x-1.0000001))"))
        val sines = text("solve(sin(x))") ?: error("no roots for sin(x)")
        assertTrue(sines.endsWith(", …"))
        assertEquals("x = 2, x = 3", text("solve(x^2 - 5x + 6)"))
    }
}
