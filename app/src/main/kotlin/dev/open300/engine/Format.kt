package dev.open300.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** Between the parts of a fraction, as in 2⌟3⌟4 for two and three quarters. */
const val FRACTION_MARK = '⌟'
const val DEGREE_MARK = '°'

/** The big digits, and the small power of ten to their right when there is one. */
data class Reading(val main: String, val exponent: String? = null) {
    /** On one line, as it would be keyed in: 6.667E-1. */
    fun text(): String = main.removeSuffix(".") + exponent?.let { "E${it.toInt()}" }.orEmpty()
}

sealed interface NumberFormat {
    /** Plain digits, going to a power of ten below [smallest]. */
    enum class Norm(val smallest: BigDecimal) : NumberFormat {
        ONE(BigDecimal("0.01")), TWO(BigDecimal("0.000000001"))
    }
    data class Fix(val decimals: Int) : NumberFormat
    data class Sci(val digits: Int) : NumberFormat
}

/** A temporary way of looking at the number on display. It never changes the number. */
sealed interface View {
    data object Normal : View
    data object Decimal : View
    data object Improper : View
    data object Dms : View
    data class Eng(val exponent: Int) : View
}

internal object Format {
    private val TEN_DIGITS = MathContext(10, RoundingMode.HALF_UP)
    private val OVER = BigDecimal.TEN.pow(10)

    fun reading(v: Value, format: NumberFormat, view: View): Reading {
        val f = v.fraction
        return when (view) {
            is View.Eng -> Reading(plain(v.number.scaleByPowerOfTen(-view.exponent)), exponent(view.exponent))
            View.Dms -> dms(v.number) ?: decimal(v.number, format)
            View.Decimal -> decimal(v.number, format)
            View.Improper -> when {
                f == null -> decimal(v.number, format)
                // Top-heavy fractions can outgrow the display; those stay mixed.
                "${f.n.abs()}${f.d}".length > 10 -> mixed(f)
                else -> Reading("${f.n}$FRACTION_MARK${f.d}")
            }
            View.Normal -> if (f != null) mixed(f) else decimal(v.number, format)
        }
    }

    private fun mixed(f: Fraction): Reading {
        val (whole, rest) = f.n.abs().divideAndRemainder(f.d)
        val sign = if (f.n.signum() < 0) "-" else ""
        val lead = if (whole.signum() == 0) "" else "$whole$FRACTION_MARK"
        return Reading("$sign$lead$rest$FRACTION_MARK${f.d}")
    }

    fun decimal(x: BigDecimal, format: NumberFormat): Reading {
        val size = x.round(TEN_DIGITS).abs()
        return when {
            format is NumberFormat.Sci -> scientific(x, format.digits, keepZeros = true)
            size >= OVER -> scientific(x, 10, keepZeros = false)
            format is NumberFormat.Fix -> {
                val r = x.setScale(minOf(format.decimals, room(x)), RoundingMode.HALF_UP)
                Reading(dotted((if (r.signum() == 0) r.abs() else r).toPlainString()))
            }
            size.signum() != 0 && size < (format as NumberFormat.Norm).smallest -> scientific(x, 10, keepZeros = false)
            else -> Reading(plain(x))
        }
    }

    /** Decimal places left once the whole part has taken its share of the 10 digits. */
    private fun room(x: BigDecimal): Int {
        val r = x.round(TEN_DIGITS).abs()
        return (10 - r.toBigInteger().toString().length).coerceIn(0, 9)
    }

    private fun plain(x: BigDecimal): String {
        val r = x.setScale(room(x), RoundingMode.HALF_UP)
        return dotted(if (r.signum() == 0) "0" else r.stripTrailingZeros().toPlainString())
    }

    private fun scientific(x: BigDecimal, digits: Int, keepZeros: Boolean): Reading {
        val r = x.round(MathContext(digits, RoundingMode.HALF_UP))
        val e = if (r.signum() == 0) 0 else r.precision() - r.scale() - 1
        val m = r.scaleByPowerOfTen(-e)
        val shown = if (keepZeros) m.setScale(digits - 1, RoundingMode.HALF_UP) else m.stripTrailingZeros()
        return Reading(dotted(shown.toPlainString()), exponent(e))
    }

    private fun dms(x: BigDecimal): Reading? {
        if (x.abs() >= BigDecimal(100_000)) return null
        val total = x.abs().multiply(BigDecimal(3600)).setScale(2, RoundingMode.HALF_UP)
        val (minutes, seconds) = total.divideAndRemainder(BigDecimal(60))
        val (degrees, rest) = minutes.toBigInteger().divideAndRemainder(BigInteger.valueOf(60))
        val sign = if (x.signum() < 0 && total.signum() != 0) "-" else ""
        val s = if (seconds.signum() == 0) "0" else seconds.stripTrailingZeros().toPlainString()
        return Reading("$sign$degrees$DEGREE_MARK$rest$DEGREE_MARK$s")
    }

    fun exponent(e: Int): String = (if (e < 0) "-" else "") + kotlin.math.abs(e).toString().padStart(2, '0')

    /** This calculator always lights a decimal point, even after a whole number. */
    fun dotted(s: String): String = if ('.' in s) s else "$s."
}
