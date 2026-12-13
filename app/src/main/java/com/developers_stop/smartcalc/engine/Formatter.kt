package com.developers_stop.smartcalc.engine

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

object Formatter {
    private val ctx = MathContext(15, RoundingMode.HALF_UP)
    private val sciCtx = MathContext(9, RoundingMode.HALF_UP)
    private val bigLimit = BigDecimal("1E15")
    private val smallLimit = BigDecimal("1E-9")

    // CHANGE 1: raw() keeps all 15 digits (this is the text stored after "=" and copied)
    fun raw(v: Double): String {
        if (v == 0.0 || v.isNaN() || v.isInfinite()) return "0"
        val bd = BigDecimal(v).round(ctx).stripTrailingZeros()
        val abs = bd.abs()
        return if (abs >= bigLimit || abs < smallLimit) {
            bd.toString().replace("E+", "E")
        } else {
            bd.toPlainString()
        }
    }

    fun display(v: Double): String = group(raw(v))

    private val groupRegex = Regex("(?<![\\d.])(?<!E)(?<!E-)(\\d{4,})")
    // CHANGE 2: the 9-digit shortening happens only when text is SHOWN
    private val sciMantissa = Regex("\\d\\.\\d{9,}E-?\\d+")

    fun group(text: String): String {
        val grouped = groupRegex.replace(text) { m ->
            val d = m.value
            val sb = StringBuilder()
            for ((i, ch) in d.withIndex()) {
                if (i > 0 && (d.length - i) % 3 == 0) sb.append(',')
                sb.append(ch)
            }
            sb.toString()
        }
        return sciMantissa.replace(grouped) { m ->
            BigDecimal(m.value).round(sciCtx).stripTrailingZeros().toString().replace("E+", "E")
        }
    }
}
