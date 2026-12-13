package com.developers_stop.smartcalc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Number formatting helpers (pure Kotlin/JVM, no Android classes). */
object Formatter {
    // 15 significant digits is the reliable precision of a Double. It still hides binary noise
    // (0.1+0.2 -> 0.3) but no longer changes integers of up to 15 digits.
    private val ctx = MathContext(15, RoundingMode.HALF_UP)
    // Scientific notation is capped harder than plain decimals: the exponent already carries the
    // magnitude, so a short mantissa (9 significant digits) is plenty to read and stays re-parsable.
    private val sciCtx = MathContext(9, RoundingMode.HALF_UP)
    private val bigLimit = BigDecimal("1E15")
    private val smallLimit = BigDecimal("1E-9")

    /**
     * Re-parsable text with no thousands separators: 15 significant digits for plain decimals, but
     * the mantissa of a scientific result is capped at [sciCtx] (e.g. 3.5720520118088E84 -> 3.57205201E84).
     */
    fun raw(v: Double): String {
        if (v == 0.0 || v.isNaN() || v.isInfinite()) return "0"
        val bd = BigDecimal(v).round(ctx).stripTrailingZeros()
        val abs = bd.abs()
        return if (abs >= bigLimit || abs < smallLimit) {
            bd.round(sciCtx).stripTrailingZeros().toString().replace("E+", "E")
        } else {
            bd.toPlainString()
        }
    }

    /** Human-friendly text with thousands separators, e.g. 1,234,567.89 */
    fun display(v: Double): String = group(raw(v))

    private val groupRegex = Regex("(?<![\\d.])(?<!E)(?<!E-)(\\d{4,})")

    /** Adds thousands separators to every integer part of numbers inside an expression. */
    fun group(text: String): String =
        groupRegex.replace(text) { m ->
            val d = m.value
            val sb = StringBuilder()
            for ((i, ch) in d.withIndex()) {
                if (i > 0 && (d.length - i) % 3 == 0) sb.append(',')
                sb.append(ch)
            }
            sb.toString()
        }
}
