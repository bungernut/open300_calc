package dev.open300.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** Shown on the display as -E-. */
class MathError(message: String) : Exception(message)

/** Working precision. The display shows 10 digits, so 5 are held in reserve. */
internal val MC = MathContext(15, RoundingMode.HALF_UP)

private val LIMIT = BigDecimal.ONE.scaleByPowerOfTen(100)
private val TINY = BigDecimal.ONE.scaleByPowerOfTen(-99)
private val CANCEL = BigDecimal.ONE.scaleByPowerOfTen(-13)

/** A fraction in lowest terms with a positive denominator. */
data class Fraction(val n: BigInteger, val d: BigInteger) {
    /** Characters needed as a mixed number, counting each separator as one. */
    private val width: Int
        get() {
            val (whole, rest) = n.abs().divideAndRemainder(d)
            val parts = listOf(whole, rest, d).filterIndexed { i, v -> i > 0 || v.signum() != 0 }
            return parts.sumOf { it.toString().length } + parts.size - 1
        }

    /** Null when it is a whole number or too long for the display. */
    fun orNull(): Fraction? = takeIf { d != BigInteger.ONE && width <= 10 }

    companion object {
        fun of(n: BigInteger, d: BigInteger): Fraction {
            if (d.signum() == 0) throw MathError("division by zero")
            val g = n.gcd(d).let { if (d.signum() < 0) it.negate() else it }
            return Fraction(n / g, d / g)
        }
    }
}

/** A decimal number that also remembers its exact fraction when it has one. */
class Value private constructor(val number: BigDecimal, val fraction: Fraction?) {

    val isInteger: Boolean get() = number.signum() == 0 || number.stripTrailingZeros().scale() <= 0
    fun toDouble(): Double = number.toDouble()

    private fun asFraction(): Fraction? = fraction
        ?: if (isInteger && number.abs() < BigDecimal.TEN.pow(10)) {
            Fraction(number.toBigIntegerExact(), BigInteger.ONE)
        } else null

    /** Exact result if either side is a fraction and both can be written as one. */
    private inline fun exact(o: Value, op: (Fraction, Fraction) -> Fraction): Value? {
        if (fraction == null && o.fraction == null) return null
        return of(op(asFraction() ?: return null, o.asFraction() ?: return null))
    }

    operator fun plus(o: Value): Value =
        exact(o) { a, b -> Fraction.of(a.n * b.d + b.n * a.d, a.d * b.d) } ?: run {
            val sum = number.add(o.number, MC)
            // Rounding noise left when two nearly equal numbers cancel is really zero.
            val noise = number.abs().max(o.number.abs()).multiply(CANCEL)
            of(if (sum.abs() < noise) BigDecimal.ZERO else sum)
        }

    operator fun minus(o: Value): Value = this + -o

    operator fun times(o: Value): Value =
        exact(o) { a, b -> Fraction.of(a.n * b.n, a.d * b.d) } ?: of(number.multiply(o.number, MC))

    operator fun div(o: Value): Value {
        if (o.number.signum() == 0) throw MathError("division by zero")
        return exact(o) { a, b -> Fraction.of(a.n * b.d, a.d * b.n) } ?: of(number.divide(o.number, MC))
    }

    operator fun unaryMinus(): Value = Value(number.negate(), fraction?.let { Fraction(it.n.negate(), it.d) })

    companion object {
        val ZERO = Value(BigDecimal.ZERO, null)
        val ONE = Value(BigDecimal.ONE, null)
        val HUNDRED = Value(BigDecimal(100), null)
        val PI = Value(BigDecimal("3.14159265358979"), null)

        fun of(x: BigDecimal): Value {
            val r = x.round(MC)
            return when {
                r.abs() >= LIMIT -> throw MathError("overflow")
                r.abs() < TINY -> ZERO
                else -> Value(r, null)
            }
        }

        fun of(x: Double): Value {
            if (x.isNaN() || x.isInfinite()) throw MathError("not a real number")
            return of(BigDecimal.valueOf(x))
        }

        fun of(f: Fraction): Value =
            Value(of(BigDecimal(f.n).divide(BigDecimal(f.d), MC)).number, f.orNull())
    }
}
