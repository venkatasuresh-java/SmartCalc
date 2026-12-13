package com.developers_stop.smartcalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluatorTest {

    private fun ok(expr: String, degrees: Boolean = true): Double {
        val r = Evaluator.evaluate(expr, degrees)
        assertTrue("Expected success for '$expr' but got $r", r is CalcResult.Success)
        return (r as CalcResult.Success).value
    }

    private fun err(expr: String, degrees: Boolean = true): String {
        val r = Evaluator.evaluate(expr, degrees)
        assertTrue("Expected error for '$expr' but got $r", r is CalcResult.Error)
        return (r as CalcResult.Error).message
    }

    @Test fun basicArithmetic() {
        assertEquals(14.0, ok("2+3×4"), 1e-9)
        assertEquals(20.0, ok("(2+3)×4"), 1e-9)
        assertEquals(2.5, ok("10÷4"), 1e-9)
        assertEquals(5.0, ok("10-3-2"), 1e-9)
        assertEquals(18.0, ok("2×3^2"), 1e-9)
        assertEquals(7.0, ok("1+2×3"), 1e-9)
    }

    @Test fun powersAndUnary() {
        assertEquals(512.0, ok("2^3^2"), 1e-9)
        assertEquals(-4.0, ok("-2^2"), 1e-9)
        assertEquals(0.5, ok("2^-1"), 1e-9)
        assertEquals(-15.0, ok("5×-3"), 1e-9)
    }

    @Test fun percent() {
        assertEquals(220.0, ok("200+10%"), 1e-9)
        assertEquals(180.0, ok("200-10%"), 1e-9)
        assertEquals(0.5, ok("50%"), 1e-9)
        assertEquals(20.0, ok("200×10%"), 1e-9)
    }

    @Test fun factorial() {
        assertEquals(120.0, ok("5!"), 1e-9)
        assertEquals(1.0, ok("0!"), 1e-9)
        assertEquals("Invalid input", err("2.5!"))
        assertEquals("Result too large", err("171!"))
    }

    @Test fun trigDegreesAndRadians() {
        assertEquals(0.5, ok("sin(30)"), 1e-9)
        assertEquals(0.0, ok("cos(90)"), 1e-12)
        assertEquals(1.0, ok("tan(45)"), 1e-9)
        assertEquals(1.0, ok("sin(π÷2)", degrees = false), 1e-9)
        assertEquals(30.0, ok("asin(0.5)"), 1e-9)
        assertEquals(0.0, ok("sin(180)"), 0.0)
        assertEquals("Undefined", err("tan(90)"))
    }

    @Test fun logsRootsConstants() {
        assertEquals(3.0, ok("log(1000)"), 1e-9)
        assertEquals(1.0, ok("ln(e)"), 1e-9)
        assertEquals(4.0, ok("√(16)"), 1e-9)
        assertEquals(3.0, ok("√9"), 1e-9)
        assertEquals(2 * Math.PI, ok("2π"), 1e-9)
        assertEquals(12.0, ok("3(4)"), 1e-9)
        assertEquals(6.0, ok("2esin(0)+6"), 1e-9)
    }

    @Test fun errors() {
        assertEquals("Can't divide by 0", err("1÷0"))
        assertEquals("Can't divide by 0", err("0÷0"))
        assertEquals("Invalid expression", err("5+"))
        assertEquals("Invalid expression", err("()"))
        assertEquals("Invalid input", err("asin(2)"))
        assertEquals("Invalid input", err("√(-4)"))
        assertEquals("Invalid input", err("log(0)"))
        assertEquals("Invalid expression", err("1.2.3"))
        assertEquals("Empty expression", err(""))
    }

    @Test fun autoCloseBrackets() {
        assertEquals(5.0, ok("(2+3"), 1e-9)
        assertEquals(1.0, ok("sin(90"), 1e-9)
    }

    @Test fun floatingPointIsCleanedUp() {
        assertEquals("0.3", Formatter.raw(ok("0.1+0.2")))
        assertEquals("33.3333333333333", Formatter.raw(ok("100÷3")))
        assertEquals("0.5", Formatter.raw(ok("sin(30)")))
    }

    @Test fun formatterAndScientificRoundTrip() {
        assertEquals("1E20", Formatter.raw(1e20))
        assertEquals("1.5E-10", Formatter.raw(1.5e-10))
        assertEquals("1234567", Formatter.raw(1234567.0))
        assertEquals("1,234,567.891", Formatter.display(1234567.891))
        assertEquals("1,234×5,000+12", Formatter.group("1234×5000+12"))
        assertEquals("1.5E20", Formatter.group("1.5E20"))
        assertEquals(1e20 + 1e20, ok("1E20+1E20"), 1.0)
        assertEquals(2.0e-7, ok("2E-7"), 1e-20)
    }

    @Test fun scientificNotationIsShortOnScreenButFullWhenStored() {
        // Stored and copied text keeps all 15 significant digits.
        assertEquals("1.26765060022823E30", Formatter.raw(ok("2^100")))
        assertEquals("1.2345678901234E20", Formatter.raw(1.2345678901234e20))
        assertEquals("9.8765432109876E-11", Formatter.raw(9.8765432109876e-11))
        // Shown text: the mantissa is capped at 9 digits.
        assertEquals("1.2676506E30", Formatter.group(Formatter.raw(ok("2^100"))))
        assertEquals("1.23456789E20", Formatter.group(Formatter.raw(1.2345678901234e20)))
        assertEquals("9.87654321E-11", Formatter.group(Formatter.raw(9.8765432109876e-11)))
        assertEquals("1E21", Formatter.group("9.9999999996E20")) // rounding carries into the exponent
        val mantissa = Regex("^-?\\d(?:\\.\\d{1,9})?E-?\\d+$")
        for (v in listOf(ok("9^99"), ok("2^1023"), ok("1÷7E18"), 1.23456789012345e-12, 9.9999999996e20)) {
            val shown = Formatter.group(Formatter.raw(v))
            assertTrue("Mantissa too long: $shown", mantissa.matches(shown))
        }
        // The stored text re-parses to the same value.
        assertEquals(1.2345678901234e20, ok(Formatter.raw(1.2345678901234e20)), 1e8)
        // Plain (non-scientific) output keeps its full 15 significant digits.
        assertEquals("123456789012345", Formatter.raw(1.23456789012345e14))
        assertEquals("33.3333333333333", Formatter.raw(ok("100÷3")))
    }

    // ---- regression tests for the audit fixes ----

    @Test fun precisionIsNotLostAfterEquals() {
        assertEquals("1234567890123", Formatter.raw(ok("1234567890122+1")))
        assertEquals("999999999999999", Formatter.raw(ok("999999999999998+1")))
        assertEquals("0.3", Formatter.raw(ok("0.1+0.2")))
        assertEquals("1.21", Formatter.raw(ok("1.1×1.1")))
        assertEquals("0.5", Formatter.raw(ok("cos(60)")))
        assertEquals("2", Formatter.raw(ok("√2×√2")))
    }

    @Test fun overflowGivesResultTooLarge() {
        assertEquals("Result too large", err("2^1024"))
        assertEquals("Result too large", err("10^308×10"))
        assertEquals("Result too large", err("9^999"))
        assertEquals("Result too large", err("10^308×10÷10"))
        assertEquals("Result too large", err("10^308+10^308+10^308×10"))
    }

    @Test fun zeroToNegativePowerIsDivisionByZero() {
        assertEquals("Can't divide by 0", err("0^-1"))
        assertEquals(0.0, ok("0^2"), 0.0)
        assertEquals(1.0, ok("0^0"), 0.0)
    }

    @Test fun smallTrigResultsAreKeptButNoiseIsRemoved() {
        assertEquals(1e-13, ok("sin(1E-13)", degrees = false), 1e-25)
        assertEquals(0.0, ok("sin(π)", degrees = false), 0.0)
        assertEquals(0.0, ok("cos(π÷2)", degrees = false), 0.0)
        assertEquals(0.0, ok("sin(180000)"), 0.0)
        assertEquals(0.0, ok("tan(180)"), 0.0)
        assertEquals("Undefined", err("tan(450)"))
        assertEquals("Undefined", err("tan(π÷2)", degrees = false))
    }

    @Test fun cancellationNoiseCountsAsZero() {
        assertEquals("Can't divide by 0", err("1÷(0.1+0.2-0.3)"))
        assertEquals("Can't divide by 0", err("1÷(5-5.1+0.1)"))
        assertEquals(0.0, ok("0.1+0.2-0.3"), 0.0)
        assertEquals(0.0, ok("0.7+0.1-0.8"), 0.0)
        assertEquals(0.2, ok("0.3-0.1"), 1e-15)
        assertEquals(1e20, ok("1E20-1"), 1.0)
        assertEquals(1e-9, ok("0.000000002-0.000000001"), 1e-24)
    }

    @Test fun realDifferencesOfLargeNumbersAreNotErased() {
        // A Double cannot hold these exactly, but the answer must stay close to the true value, never 0.
        assertEquals(1e6, ok("1E20+1E6-1E20"), 1e5)
        assertEquals(0.3, ok("1E15+0.3-1E15"), 0.1)
        assertEquals(0.1, ok("1000000.1-1000000"), 1e-9)
        assertEquals(0.123, ok("123456789.123-123456789"), 1e-6)
    }

    // ---- additional nested-operation regression tests ----

    @Test fun roundingErrorSurvivesNestedOperations() {
        assertEquals(0.0, ok("(0.1+0.2)-0.3"), 0.0)
        assertEquals(0.0, ok("((0.1+0.2)×10)-3"), 0.0)
        assertEquals(0.0, ok("(0.1+0.2)÷3-0.1"), 1e-15)
    }

    @Test fun largeDifferencesSurviveNestedOperations() {
        assertEquals(1e6, ok("(1E20+1E6)-1E20"), 1e5)
        assertTrue(ok("(1E20+1E6)-1E20") != 0.0)
    }

    // ---- the stored value must keep full precision after "=" ----

    @Test fun storedValueKeepsFullPrecisionButScreenIsShort() {
        val first = Formatter.raw(ok("20!"))
        assertEquals("2.43290200817664E18", first)
        assertEquals("2.43290201E18", Formatter.group(first))
        assertEquals("1.21645100408832E17", Formatter.raw(ok("${first}÷20")))
    }
}
