package com.developers_stop.smartcalc.engine

data class CalcState(
    val expression: String = "",
    val preview: String = "",
    val previewRaw: String = "",
    val error: String? = null,
    val justEvaluated: Boolean = false,
    val degrees: Boolean = true
)

/** One history row. [degrees] is the angle mode the calculation was made in. */
data class HistoryItem(val expression: String, val result: String, val degrees: Boolean = true) {
    /** True when the answer depends on DEG/RAD (sin, cos, tan and their inverses). */
    val usesAngles: Boolean
        get() = expression.contains("sin") || expression.contains("cos") || expression.contains("tan")
}

data class PressResult(val state: CalcState, val history: HistoryItem? = null)

/**
 * All keypad logic lives here as pure functions, so it can be unit-tested without Android.
 * Keys: digits, ".", "+", "-", "×", "÷", "^", "%", "!", "()", "π", "e",
 *       function keys such as "sin(" / "√(", "x²", "x⁻¹", "=", "C", "⌫".
 */
object CalculatorCore {
    const val MAX_LENGTH = 200

    private val functionTokens = listOf("asin(", "acos(", "atan(", "sin(", "cos(", "tan(", "log(", "ln(", "√(")
    private const val BINARY = "+-×÷^"
    private val continueKeys = setOf("+", "-", "×", "÷", "^", "%", "!", "x²", "x⁻¹")
    private val plainNumber = Regex("^-?[0-9.]+(E-?[0-9]+)?$")

    fun press(state: CalcState, key: String): PressResult {
        when (key) {
            "C" -> return PressResult(CalcState(degrees = state.degrees))
            "=" -> return evaluateExpression(state)
            "⌫" -> return PressResult(
                refresh(state.copy(expression = backspace(state.expression), error = null, justEvaluated = false))
            )
        }
        var ex = state.expression
        if (state.justEvaluated && key !in continueKeys) ex = "" // typing a new number after a result starts fresh
        // A negative result must be squared / inverted / factorialled as a whole: (-5)^2 = 25, not -(5^2).
        if (state.justEvaluated && ex.startsWith("-") && (key == "x²" || key == "x⁻¹" || key == "!")) ex = "($ex)"
        val next = insert(ex, key) ?: return PressResult(state)
        return PressResult(refresh(state.copy(expression = next, error = null, justEvaluated = false)))
    }

    fun withDegrees(state: CalcState, degrees: Boolean): CalcState =
        refresh(state.copy(degrees = degrees, error = null))

    /** Loads an expression into the display. History items pass the angle mode they were calculated in. */
    fun fromExpression(state: CalcState, expression: String, degrees: Boolean = state.degrees): CalcState =
        refresh(CalcState(expression = expression, degrees = degrees))

    private fun evaluateExpression(state: CalcState): PressResult {
        val ex = state.expression
        if (ex.isEmpty()) return PressResult(state)
        return when (val r = Evaluator.evaluate(ex, state.degrees)) {
            is CalcResult.Success -> {
                val raw = Formatter.raw(r.value)
                val next = state.copy(
                    expression = raw, preview = "", previewRaw = "", error = null, justEvaluated = true
                )
                PressResult(next, if (isPlainNumber(ex)) null else HistoryItem(ex, raw, state.degrees))
            }
            is CalcResult.Error -> PressResult(state.copy(error = r.message, preview = "", previewRaw = ""))
        }
    }

    private fun refresh(s: CalcState): CalcState {
        if (s.expression.isEmpty() || isPlainNumber(s.expression)) return s.copy(preview = "", previewRaw = "")
        return when (val r = Evaluator.evaluate(s.expression, s.degrees)) {
            is CalcResult.Success -> s.copy(preview = Formatter.display(r.value), previewRaw = Formatter.raw(r.value))
            is CalcResult.Error -> s.copy(preview = "", previewRaw = "")
        }
    }

    private fun isPlainNumber(ex: String) = plainNumber.matches(ex)

    private fun backspace(ex: String): String {
        val token = functionTokens.firstOrNull { ex.endsWith(it) }
        return if (token != null) ex.dropLast(token.length) else ex.dropLast(1)
    }

    private fun insert(ex: String, key: String): String? {
        val out: String? = when {
            key.length == 1 && key[0] in '0'..'9' -> insertDigit(ex, key)
            key == "." -> insertDot(ex)
            key == "()" -> insertParen(ex)
            key == "+" || key == "-" || key == "×" || key == "÷" || key == "^" -> insertOperator(ex, key[0])
            key == "%" || key == "!" -> if (canPostfix(ex)) ex + key else null
            key == "x²" -> if (canPostfix(ex)) "${wrapNegativeOperand(ex)}^2" else null
            key == "x⁻¹" -> if (canPostfix(ex)) "${wrapNegativeOperand(ex)}^(-1)" else null
            else -> ex + key // π, e and function keys
        }
        return out?.takeIf { it.length <= MAX_LENGTH }
    }

    /** "3×-5" -> "3×(-5)" so that x² squares the sign too. A binary minus ("9-5") is left alone. */
    private fun wrapNegativeOperand(ex: String): String {
        val num = trailingNumber(ex)
        if (num.isEmpty()) return ex
        val i = ex.length - num.length
        if (i == 0 || ex[i - 1] != '-') return ex
        if (i >= 2 && ex[i - 2] !in "×÷^(") return ex
        return ex.substring(0, i - 1) + "(-" + num + ")"
    }

    private fun trailingNumber(ex: String) = ex.takeLastWhile { it in '0'..'9' || it == '.' }

    private fun insertDigit(ex: String, d: String): String =
        if (trailingNumber(ex) == "0") ex.dropLast(1) + d else ex + d

    private fun insertDot(ex: String): String? {
        val run = trailingNumber(ex)
        return when {
            run.contains('.') -> null
            run.isEmpty() -> ex + "0."
            else -> "$ex."
        }
    }

    private fun insertParen(ex: String): String {
        val open = ex.count { it == '(' }
        val close = ex.count { it == ')' }
        val last = ex.lastOrNull()
        val canClose = open > close && last != null && (last in '0'..'9' || last in ")!%πe")
        return if (canClose) "$ex)" else "$ex("
    }

    private fun canPostfix(ex: String): Boolean {
        val last = ex.lastOrNull() ?: return false
        return last in '0'..'9' || last in ")!%πe"
    }

    private fun insertOperator(ex: String, op: Char): String? {
        if (ex.isEmpty()) return if (op == '-') "-" else null
        val last = ex.last()
        if (last == '(') return if (op == '-') "$ex-" else null
        if (last in BINARY) {
            if (op == '-' && (last == '×' || last == '÷' || last == '^')) return "$ex-" // sign, e.g. 5×-3
            var base = ex.dropLast(1)
            if (base.isNotEmpty() && base.last() in BINARY) base = base.dropLast(1)
            if (base.isEmpty() || base.last() == '(') return if (op == '-') "$base-" else null
            return base + op // replace the previous operator
        }
        return ex + op
    }
}
