package com.developers_stop.smartcalc.engine

import java.math.BigDecimal
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

sealed class CalcResult {
    data class Success(val value: Double) : CalcResult()
    data class Error(val message: String) : CalcResult()
}

class CalcException(message: String) : Exception(message)

/**
 * Pure-Kotlin expression evaluator (no Android classes), so it is unit-testable on any JVM.
 *
 * Grammar (highest precedence last):
 *   expr    := term (('+' | '-') term)*          // "200+10%" means 200 + 10% of 200
 *   term    := unary (('×' | '÷' | implicit) unary)*
 *   unary   := ('-' | '+') unary | power
 *   power   := postfix ('^' unary)?              // right-associative, -2^2 = -4
 *   postfix := primary ('!' | '%')*
 *   primary := number | '(' expr ')' | constant | function
 */
object Evaluator {

    fun evaluate(expression: String, degrees: Boolean = true): CalcResult =
        try {
            CalcResult.Success(Parser(expression, degrees).parse())
        } catch (e: CalcException) {
            CalcResult.Error(e.message ?: "Error")
        } catch (e: StackOverflowError) {
            CalcResult.Error("Expression too complex")
        }

    /** Half a unit in the last place: the largest relative rounding error of one Double operation. */
    private const val UNIT = 1.1102230246251565e-16

    /**
     * A value together with a running bound [err] on its rounding error. It is used only to decide whether
     * the result of an addition/subtraction is real or just left-over noise (0.1+0.2-0.3).
     */
    private class Term(val value: Double, val percent: Boolean = false, val err: Double = UNIT * abs(value))

    private class Parser(source: String, private val degrees: Boolean) {
        private val s = source.replace(" ", "").replace(",", "").replace('−', '-')
        private var p = 0

        private fun peek(): Char = if (p < s.length) s[p] else '\u0000'
        private fun isDigit(c: Char) = c in '0'..'9'

        fun parse(): Double {
            if (s.isEmpty()) throw CalcException("Empty expression")
            val t = expr()
            if (p < s.length) throw CalcException("Invalid expression")
            return finite(t.value)
        }

        private fun finite(v: Double): Double {
            if (v.isNaN()) throw CalcException("Math error")
            if (v.isInfinite()) throw CalcException("Result too large")
            return if (v == 0.0) 0.0 else v // also turns -0.0 into 0.0
        }

        /** Stops at the first overflow so it is reported as "Result too large" (not as NaN later on). */
        private fun checked(v: Double): Double {
            if (v.isInfinite()) throw CalcException("Result too large")
            return v
        }

        private fun expr(): Term {
            var left = term()
            while (peek() == '+' || peek() == '-') {
                val op = s[p++]
                val right = term()
                // "200 + 10%" => 10% of 200
                val rv = if (right.percent) left.value * right.value else right.value
                val rvErr = if (right.percent) abs(left.value) * right.err + abs(right.value) * left.err else right.err
                val sum = checked(if (op == '+') left.value + rv else left.value - rv)
                val err = left.err + rvErr + UNIT * abs(sum)
                // Only a result that is smaller than the accumulated rounding error is noise: 0.1+0.2-0.3 = 0,
                // but 1E20+1E6-1E20 keeps its (inexact) value, because its error bound is far smaller.
                left = Term(if (err.isFinite() && abs(sum) <= 2.0 * err) 0.0 else sum, err = err)
            }
            return left
        }

        private fun startsFactor(c: Char): Boolean =
            isDigit(c) || c == '.' || c == '(' || c == 'π' || c == '√' || c.isLetter()

        private fun term(): Term {
            var left = unary()
            while (p < s.length) {
                val c = s[p]
                when {
                    c == '×' || c == '*' -> {
                        p++
                        left = times(left, unary())
                    }
                    c == '÷' || c == '/' -> {
                        p++
                        val d = unary()
                        if (d.value == 0.0) throw CalcException("Can't divide by 0")
                        left = divide(left, d)
                    }
                    startsFactor(c) -> left = times(left, unary()) // implicit: 2π, 3(4)
                    else -> break
                }
            }
            return left
        }

        private fun times(a: Term, b: Term): Term {
            val v = checked(a.value * b.value)
            return Term(v, err = abs(a.value) * b.err + abs(b.value) * a.err + UNIT * abs(v))
        }

        private fun divide(a: Term, b: Term): Term {
            val v = checked(a.value / b.value)
            val err = a.err / abs(b.value) + abs(a.value) * b.err / (b.value * b.value) + UNIT * abs(v)
            return Term(v, err = err)
        }

        private fun unary(): Term {
            return when (peek()) {
                '-' -> { p++; val t = unary(); Term(-t.value, err = t.err) }
                '+' -> { p++; unary() }
                else -> power()
            }
        }

        private fun power(): Term {
            val base = postfix()
            if (peek() == '^') {
                p++
                val exponent = unary()
                if (base.value == 0.0 && exponent.value < 0.0) throw CalcException("Can't divide by 0")
                val r = base.value.pow(exponent.value)
                if (r.isNaN()) throw CalcException("Invalid input")
                if (r.isInfinite()) throw CalcException("Result too large")
                return Term(r)
            }
            return base
        }

        private fun postfix(): Term {
            var t = primary()
            while (true) {
                when (peek()) {
                    '!' -> { p++; t = Term(factorial(t.value)) }
                    '%' -> { p++; t = Term(t.value / 100.0, percent = true, err = t.err / 100.0) }
                    else -> return t
                }
            }
        }

        private fun primary(): Term {
            val c = peek()
            return when {
                isDigit(c) || c == '.' -> number()
                c == '(' -> {
                    p++
                    val t = expr()
                    if (peek() == ')') p++ // missing ')' at the end is auto-closed
                    Term(t.value, err = t.err)
                }
                c == 'π' -> { p++; Term(PI) }
                c == '√' -> { p++; Term(apply("sqrt", argument())) }
                c.isLetter() -> named()
                else -> throw CalcException("Invalid expression")
            }
        }

        private fun named(): Term {
            val names = listOf("asin", "acos", "atan", "sin", "cos", "tan", "log", "ln", "sqrt", "pi", "e")
            val name = names.firstOrNull { s.startsWith(it, p) }
                ?: throw CalcException("Invalid expression")
            p += name.length
            return when (name) {
                "pi" -> Term(PI)
                "e" -> Term(E)
                else -> Term(apply(name, argument()))
            }
        }

        private fun argument(): Double {
            if (peek() == '(') {
                p++
                val t = expr()
                if (peek() == ')') p++
                return t.value
            }
            return postfix().value // sin30, √9
        }

        private fun number(): Term {
            val start = p
            var dot = false
            while (p < s.length && (isDigit(s[p]) || (s[p] == '.' && !dot))) {
                if (s[p] == '.') dot = true
                p++
            }
            if (peek() == '.') throw CalcException("Invalid expression")
            var text = s.substring(start, p)
            if (text == ".") throw CalcException("Invalid expression")
            // Scientific notation produced by the formatter, e.g. 1.5E20 or 2E-7
            if (peek() == 'E') {
                var q = p + 1
                if (q < s.length && (s[q] == '+' || s[q] == '-')) q++
                if (q < s.length && isDigit(s[q])) {
                    while (q < s.length && isDigit(s[q])) q++
                    text += s.substring(p, q)
                    p = q
                }
            }
            val value = text.toDouble()
            // The error of the typed number itself: 0.1 is not exactly representable, 1E15 and 5 are.
            val err = try {
                BigDecimal(value).subtract(BigDecimal(text)).abs().toDouble()
            } catch (e: NumberFormatException) {
                UNIT * abs(value)
            }
            return Term(value, err = err)
        }

        private fun rad(x: Double) = if (degrees) x * PI / 180.0 else x
        private fun deg(r: Double) = if (degrees) r * 180.0 / PI else r
        /**
         * Floating-point noise of sin/cos grows with the size of the angle in radians (about 1E-16 per
         * radian). Results below that noise level are 0 (sin(180°) = 0), but genuinely small results
         * such as sin(1E-13 rad) are kept.
         */
        private fun noise(r: Double) = 1e-15 * max(1.0, abs(r))
        private fun snap(v: Double, r: Double) = if (abs(v) < noise(r)) 0.0 else v

        private fun apply(name: String, x: Double): Double = when (name) {
            "sin" -> { val r = rad(x); snap(sin(r), r) }
            "cos" -> { val r = rad(x); snap(cos(r), r) }
            "tan" -> {
                val r = rad(x)
                val c = cos(r)
                if (abs(c) < noise(r)) throw CalcException("Undefined")
                snap(sin(r) / c, r)
            }
            "asin" -> { if (x < -1.0 || x > 1.0) throw CalcException("Invalid input"); deg(asin(x)) }
            "acos" -> { if (x < -1.0 || x > 1.0) throw CalcException("Invalid input"); deg(acos(x)) }
            "atan" -> deg(atan(x))
            "log" -> { if (x <= 0.0) throw CalcException("Invalid input"); log10(x) }
            "ln" -> { if (x <= 0.0) throw CalcException("Invalid input"); ln(x) }
            "sqrt" -> { if (x < 0.0) throw CalcException("Invalid input"); sqrt(x) }
            else -> throw CalcException("Invalid expression")
        }

        private fun factorial(x: Double): Double {
            if (x < 0.0 || x != Math.floor(x)) throw CalcException("Invalid input")
            if (x > 170.0) throw CalcException("Result too large")
            var r = 1.0
            for (i in 2..x.toInt()) r *= i
            return r
        }
    }
}
