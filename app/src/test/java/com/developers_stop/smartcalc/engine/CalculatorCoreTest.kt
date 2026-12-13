package com.developers_stop.smartcalc.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorCoreTest {

    private fun run(vararg keys: String): CalcState {
        var s = CalcState()
        for (k in keys) s = CalculatorCore.press(s, k).state
        return s
    }

    @Test fun simpleSum() {
        val s = run("2", "+", "3", "=")
        assertEquals("5", s.expression)
        assertTrue(s.justEvaluated)
    }

    @Test fun livePreview() {
        val s = run("2", "+", "3", "×", "4")
        assertEquals("2+3×4", s.expression)
        assertEquals("14", s.preview)
    }

    @Test fun historyIsRecorded() {
        var s = CalcState()
        for (k in listOf("9", "×", "9")) s = CalculatorCore.press(s, k).state
        val r = CalculatorCore.press(s, "=")
        assertEquals(HistoryItem("9×9", "81"), r.history)
    }

    @Test fun continueAfterResultWithOperator() {
        assertEquals("10+4", run("6", "+", "4", "=", "+", "4").expression)
    }

    @Test fun newNumberAfterResultStartsFresh() {
        assertEquals("7", run("6", "+", "4", "=", "7").expression)
    }

    @Test fun operatorReplacement() {
        assertEquals("5×3", run("5", "+", "×", "3").expression)
        assertEquals("5×-3", run("5", "×", "-", "3").expression)
        assertEquals("", run("+").expression)
        assertEquals("-", run("-").expression)
    }

    @Test fun decimalHandling() {
        assertEquals("0.5", run(".", "5").expression)
        assertEquals("1.5", run("1", ".", "5", ".").expression)
        assertEquals("5", run("0", "5").expression)
        assertEquals("0.05", run("0", ".", "0", "5").expression)
    }

    @Test fun smartBrackets() {
        assertEquals("(2+3)", run("()", "2", "+", "3", "()").expression)
        assertEquals("2(", run("2", "()").expression)
    }

    @Test fun backspaceRemovesWholeFunctionToken() {
        assertEquals("2+", run("2", "+", "sin(", "⌫").expression)
        assertEquals("", run("asin(", "⌫").expression)
        assertEquals("12", run("1", "2", "3", "⌫").expression)
    }

    @Test fun errorShownThenEditable() {
        val s = run("5", "÷", "0", "=")
        assertEquals("Can't divide by 0", s.error)
        val t = CalculatorCore.press(s, "⌫").state
        assertEquals(null, t.error)
        assertEquals("5÷", t.expression)
    }

    @Test fun clearAndDegreesPersist() {
        var s = CalculatorCore.withDegrees(run("9"), false)
        s = CalculatorCore.press(s, "C").state
        assertEquals("", s.expression)
        assertEquals(false, s.degrees)
    }

    @Test fun degreeToggleUpdatesPreview() {
        val deg = run("sin(", "9", "0", "()")
        assertEquals("1", deg.preview)
        val rad = CalculatorCore.withDegrees(deg, false)
        assertEquals("0.893996663600558", rad.preview)
    }

    @Test fun squareAndPostfixNeedOperand() {
        assertEquals("", run("x²").expression)
        assertEquals("5^2", run("5", "x²").expression)
        assertEquals("25", run("5", "x²", "=").expression)
    }

    @Test fun lengthLimit() {
        var s = CalcState()
        repeat(300) { s = CalculatorCore.press(s, "1").state }
        assertEquals(CalculatorCore.MAX_LENGTH, s.expression.length)
    }

    // ---- regression tests for the audit fixes ----

    @Test fun historyKeepsTheAngleMode() {
        var s = CalculatorCore.withDegrees(CalcState(), false)
        for (k in listOf("sin(", "3", "0", "()")) s = CalculatorCore.press(s, k).state
        val item = CalculatorCore.press(s, "=").history!!
        assertEquals(false, item.degrees)
        assertTrue(item.usesAngles)
        assertEquals(true, run("9", "×", "9").let { HistoryItem("9×9", "81").degrees })
        assertEquals(false, HistoryItem("9×9", "81").usesAngles)
    }

    @Test fun loadingHistoryRestoresTheAngleMode() {
        val inDegrees = CalcState(degrees = true)
        val s = CalculatorCore.fromExpression(inDegrees, "sin(30)", degrees = false)
        assertEquals(false, s.degrees)
        assertEquals("sin(30)", s.expression)
        assertEquals("-0.988031624092862", s.preview)
        // Without an explicit mode (tapping a result) the current mode is kept.
        assertEquals(true, CalculatorCore.fromExpression(inDegrees, "81").degrees)
    }

    @Test fun negativeResultIsSquaredAsAWhole() {
        assertEquals("(-5)^2", run("3", "-", "8", "=", "x²").expression)
        assertEquals("25", run("3", "-", "8", "=", "x²", "=").expression)
        assertEquals("(-5)^(-1)", run("3", "-", "8", "=", "x⁻¹").expression)
        assertEquals("-0.2", run("3", "-", "8", "=", "x⁻¹", "=").expression)
        assertEquals("Invalid input", run("3", "-", "8", "=", "!", "=").error)
    }

    @Test fun negativeOperandIsWrappedButBinaryMinusIsNot() {
        assertEquals("(-5)^2", run("-", "5", "x²").expression)
        assertEquals("3×(-5)^2", run("3", "×", "-", "5", "x²").expression)
        assertEquals("9-5^2", run("9", "-", "5", "x²").expression)
        assertEquals("(2+3)^2", run("()", "2", "+", "3", "()", "x²").expression)
    }

    @Test fun largeIntegerResultKeepsAllDigits() {
        val digits = "1234567890122".map { it.toString() }.toTypedArray()
        val s = run(*digits, "+", "1", "=")
        assertEquals("1234567890123", s.expression)
        // Continuing from the result must start from the exact value.
        val next = CalculatorCore.press(CalculatorCore.press(s, "+").state, "1").state
        assertEquals("1,234,567,890,124", next.preview)
        assertEquals("1234567890124", next.previewRaw)
    }

    @Test fun overflowShowsFriendlyError() {
        assertEquals("Result too large", run("2", "^", "1", "0", "2", "4", "=").error)
        assertEquals("Can't divide by 0", run("0", "^", "-", "1", "=").error)
    }
}
