package dev.open300.engine

import java.math.BigDecimal
import java.math.BigInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.acosh
import kotlin.math.asin
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.atanh
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tanh

enum class AngleUnit(val label: String, val halfTurn: Double) {
    DEG("DEG", 180.0), RAD("RAD", PI), GRA("GRA", 200.0)
}

/** Functions keyed before their argument, as in sin 30. */
enum class Prefix(val text: String) {
    SQRT("√"), CBRT("³√"), LOG("log "), LN("ln "), TEN_POW("10^"), E_POW("e^"),
    SIN("sin "), COS("cos "), TAN("tan "), ASIN("sin⁻¹ "), ACOS("cos⁻¹ "), ATAN("tan⁻¹ "),
    SINH("sinh "), COSH("cosh "), TANH("tanh "), ASINH("sinh⁻¹ "), ACOSH("cosh⁻¹ "), ATANH("tanh⁻¹ ");

    fun apply(v: Value, unit: AngleUnit): Value {
        val x = v.toDouble()
        return when (this) {
            SQRT -> Value.of(sqrt(x))
            CBRT -> Value.of(Math.cbrt(x))
            LOG -> if (x > 0) Value.of(log10(x)) else throw MathError("log of $x")
            LN -> if (x > 0) Value.of(ln(x)) else throw MathError("ln of $x")
            TEN_POW -> Functions.power(Value.of(BigDecimal.TEN), v)
            E_POW -> Value.of(exp(x))
            SIN -> Value.of(Functions.sine(v, unit))
            COS -> Value.of(Functions.cosine(v, unit))
            TAN -> {
                val c = Functions.cosine(v, unit)
                if (c == 0.0) throw MathError("tan is undefined here")
                Value.of(Functions.sine(v, unit) / c)
            }
            ASIN -> Value.of(asin(x) / PI * unit.halfTurn)
            ACOS -> Value.of(acos(x) / PI * unit.halfTurn)
            ATAN -> Value.of(atan(x) / PI * unit.halfTurn)
            SINH -> Value.of(sinh(x))
            COSH -> Value.of(cosh(x))
            TANH -> Value.of(tanh(x))
            ASINH -> Value.of(asinh(x))
            ACOSH -> Value.of(acosh(x))
            ATANH -> Value.of(atanh(x))
        }
    }
}

internal object Functions {
    fun sine(v: Value, unit: AngleUnit) = trig(v, unit, ::sin)
    fun cosine(v: Value, unit: AngleUnit) = trig(v, unit, ::cos)

    private inline fun trig(v: Value, unit: AngleUnit, f: (Double) -> Double): Double {
        if (abs(v.toDouble()) >= 1e10) throw MathError("angle too large")
        // Whole turns of degrees and grads are removed exactly, before going to floating point.
        val turn = if (unit == AngleUnit.RAD) null else BigDecimal(unit.halfTurn * 2)
        val x = (turn?.let { v.number.remainder(it) } ?: v.number).toDouble() / unit.halfTurn * PI
        val y = f(x)
        // sin 180 and friends should be 0, not 1e-16. Genuinely small angles are left alone.
        return if (abs(x) > 0.001 && abs(y) < 1e-14 * max(1.0, abs(x))) 0.0 else y
    }

    fun power(base: Value, exponent: Value): Value {
        val b = base.toDouble()
        val e = exponent.toDouble()
        if (b == 0.0) return if (e > 0) Value.ZERO else throw MathError("0 to the power $e")
        if (exponent.isInteger && abs(e) <= 9999) {
            val n = e.toInt()
            // Judge the size first, so that a hopeless power is not multiplied out.
            val size = n * log10(abs(b))
            if (size > 101) throw MathError("overflow")
            if (size < -101) return Value.ZERO
            val p = base.number.pow(abs(n), java.math.MathContext(20))
            return Value.of(if (n < 0) BigDecimal.ONE.divide(p, MC) else p)
        }
        return Value.of(b.pow(e))
    }

    /** The [degree]th root of [x]; odd roots of negative numbers are allowed. */
    fun root(degree: Value, x: Value): Value {
        val n = degree.toDouble()
        if (n == 0.0) throw MathError("zeroth root")
        val odd = degree.isInteger && degree.number.toBigInteger().testBit(0)
        val r = Value.of(if (x.number.signum() < 0 && odd) -abs(x.toDouble()).pow(1 / n) else x.toDouble().pow(1 / n))
        // Prefer the exact root when there is one: the cube root of 64 is 4, not 3.99...
        val whole = Value.of(r.number.setScale(0, java.math.RoundingMode.HALF_UP))
        if (abs(whole.toDouble() - r.toDouble()) < 1e-9 && whole.number.signum() != 0 &&
            power(whole, degree).number.compareTo(x.number) == 0
        ) return whole
        return r
    }

    fun factorial(v: Value): Value {
        if (!v.isInteger || v.number.signum() < 0 || v.toDouble() > 69) throw MathError("factorial domain")
        return Value.of(BigDecimal((2..v.number.toInt()).fold(BigInteger.ONE) { p, i -> p * BigInteger.valueOf(i.toLong()) }))
    }

    fun permutations(n: Value, r: Value): Value = count(n, r) { total, k ->
        product(k) { p, i -> p * BigInteger.valueOf(total - i) }
    }

    fun combinations(n: Value, r: Value): Value = count(n, r) { total, k ->
        product(minOf(k, total - k)) { p, i -> p * BigInteger.valueOf(total - i) / BigInteger.valueOf(i + 1) }
    }

    private inline fun count(n: Value, r: Value, f: (Long, Long) -> BigInteger): Value {
        val ok = n.isInteger && r.isInteger && r.number.signum() >= 0 && r.number <= n.number && n.toDouble() < 1e10
        if (!ok) throw MathError("nPr/nCr domain")
        return Value.of(BigDecimal(f(n.number.toLong(), r.number.toLong())))
    }

    private inline fun product(steps: Long, next: (BigInteger, Long) -> BigInteger): BigInteger {
        var p = BigInteger.ONE
        for (i in 0 until steps) {
            p = next(p, i)
            if (p.bitLength() > 340) throw MathError("overflow")
        }
        return p
    }
}
