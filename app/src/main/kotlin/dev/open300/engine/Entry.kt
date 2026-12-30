package dev.open300.engine

import java.math.BigDecimal
import java.math.BigInteger

/** The number being typed, kept as typed so that it can be shown and backspaced. */
internal class Entry(private var negative: Boolean = false) {
    private val parts = mutableListOf("")
    private var mark: Char? = null
    private var exponent: String? = null
    private var exponentNegative = false

    private var last: String
        get() = parts.last()
        set(s) { parts[parts.lastIndex] = s }

    fun digit(d: Int) {
        val e = exponent
        when {
            // A third exponent digit pushes the first one out.
            e != null -> exponent = (e + d).takeLast(2)
            parts.size > 3 || parts.sumOf { p -> p.count(Char::isDigit) } >= 10 -> {}
            last == "0" -> last = "$d"
            else -> last += d
        }
    }

    fun dot() {
        if (exponent != null || mark == FRACTION_MARK || '.' in last || parts.size > 3) return
        last = last.ifEmpty { "0" } + "."
    }

    fun exponent() {
        if (exponent != null || mark != null) return
        if (last.isEmpty()) last = "1"
        exponent = ""
    }

    fun sign() {
        if (exponent != null) exponentNegative = !exponentNegative else negative = !negative
    }

    fun fraction() {
        if (mark == DEGREE_MARK || exponent != null || last.isEmpty() || '.' in last || parts.size == 3) return
        mark = FRACTION_MARK
        parts += ""
    }

    fun degrees() {
        if (mark == FRACTION_MARK || exponent != null || last.isEmpty() || parts.size > 3) return
        mark = DEGREE_MARK
        parts += ""
    }

    fun backspace() {
        val e = exponent
        when {
            e != null && e.isEmpty() -> { exponent = null; exponentNegative = false }
            e != null -> exponent = e.dropLast(1)
            last.isEmpty() && parts.size > 1 -> {
                parts.removeAt(parts.lastIndex)
                if (parts.size == 1) mark = null
            }
            last.isEmpty() -> negative = false
            else -> last = last.dropLast(1)
        }
    }

    fun value(): Value {
        val v = when (mark) {
            FRACTION_MARK -> {
                val n = parts.filter { it.isNotEmpty() }.map(::BigInteger)
                when (n.size) {
                    1 -> Value.of(BigDecimal(n[0]))
                    2 -> Value.of(Fraction.of(n[0], n[1]))
                    else -> Value.of(Fraction.of(n[0] * n[2] + n[1], n[2]))
                }
            }
            DEGREE_MARK -> parts.take(3).foldIndexed(Value.ZERO) { i, sum, p ->
                sum + Value.of(BigDecimal(p.ifEmpty { "0" })) / Value.of(BigDecimal(60).pow(i))
            }
            else -> {
                val e = exponent?.toIntOrNull() ?: 0
                Value.of(BigDecimal(last.ifEmpty { "0" }).scaleByPowerOfTen(if (exponentNegative) -e else e))
            }
        }
        return if (negative) -v else v
    }

    /** Just what was typed, for the top line. */
    fun text(): String {
        val e = exponent?.let { "E" + (if (exponentNegative) "-" else "") + it }.orEmpty()
        return (if (negative) "-" else "") + parts.joinToString(mark?.toString().orEmpty()) + e
    }

    fun reading(): Reading {
        val sign = if (negative) "-" else ""
        if (mark != null) return Reading(sign + parts.joinToString("$mark"))
        val e = exponent?.let { (if (exponentNegative) "-" else "") + it.padStart(2, '0') }
        return Reading(sign + Format.dotted(last.ifEmpty { "0" }), e)
    }
}
