package dev.open300.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {
    private val names: Map<String, List<Key>> = buildMap {
        fun key(name: String, vararg k: Key) = put(name, k.toList())
        key("+", Key.PLUS); key("-", Key.MINUS); key("*", Key.MULTIPLY); key("/", Key.DIVIDE)
        key("=", Key.EQUALS); key("(", Key.OPEN); key(")", Key.CLOSE); key("neg", Key.SIGN)
        key("ans", Key.ANS); key("exp", Key.EXP); key("pi", Key.SHIFT, Key.EXP)
        key("sq", Key.SQUARE); key("inv", Key.RECIPROCAL); key("!", Key.SHIFT, Key.RECIPROCAL)
        key("sqrt", Key.SQRT); key("cbrt", Key.SHIFT, Key.SIGN)
        key("^", Key.POWER); key("root", Key.SHIFT, Key.POWER)
        key("log", Key.LOG); key("ln", Key.LN); key("10^", Key.SHIFT, Key.LOG); key("e^", Key.SHIFT, Key.LN)
        key("sin", Key.SIN); key("cos", Key.COS); key("tan", Key.TAN); key("asin", Key.SHIFT, Key.SIN)
        key("acos", Key.SHIFT, Key.COS); key("atan", Key.SHIFT, Key.TAN); key("hyp", Key.HYP)
        key("npr", Key.SHIFT, Key.MULTIPLY); key("ncr", Key.SHIFT, Key.DIVIDE)
        key("%", Key.SHIFT, Key.EQUALS); key("frac", Key.FRACTION); key("d/c", Key.SHIFT, Key.FRACTION)
        key("dms", Key.DMS); key("eng", Key.ENG); key("<eng", Key.ENG_BACK); key("del", Key.BACKSPACE)
        key("c", Key.C); key("ac", Key.AC); key("mcl", Key.SHIFT, Key.AC); key("sto", Key.STO); key("rcl", Key.RCL)
        key("A", Key.FRACTION); key("F", Key.TAN)
        key("min", Key.SHIFT, Key.MEMORY_RECALL); key("mr", Key.MEMORY_RECALL)
        key("m+", Key.MEMORY_PLUS); key("m-", Key.SHIFT, Key.MEMORY_PLUS)
        key("rnd", Key.SHIFT, Key.D0); key("ran", Key.SHIFT, Key.DOT)
    }

    /** Settings from the menu, written like rad, fix2 or norm1. */
    private fun Calculator.set(word: String): Boolean {
        val number = word.dropWhile { it.isLetter() }.toIntOrNull() ?: 0
        when (word.takeWhile { it.isLetter() }) {
            "rad" -> angle = AngleUnit.RAD
            "gra" -> angle = AngleUnit.GRA
            "norm" -> format = NumberFormat.Norm.entries[number - 1]
            "fix" -> format = NumberFormat.Fix(number)
            "sci" -> format = NumberFormat.Sci(number)
            else -> return false
        }
        return true
    }

    private fun Calculator.type(keys: String) = apply {
        for (word in keys.split(' ')) {
            if (set(word)) continue
            val ks = names[word] ?: word.map { if (it == '.') Key.DOT else Key.ofDigit(it.digitToInt()) }
            ks.forEach(::press)
        }
    }

    private fun Calculator.shows() = display().reading.let { it.main + (it.exponent?.let { e -> " $e" } ?: "") }

    private fun check(keys: String, expected: String) = assertEquals(keys, expected, Calculator().type(keys).shows())

    @Test fun entry() {
        check("ac", "0.")
        check("8008135", "8008135.")
        check("12345678901", "1234567890.")
        check("007", "7.")
        check(".5", "0.5")
        check("1.2.3", "1.23")
        check("123 del", "12.")
        check("1 del del 5", "5.")
        check("2 exp 3", "2. 03")
        check("2 exp 123", "2. 23")
        check("2 exp 3 neg =", "2. -03")
        check("exp 3 =", "1000.")
        check("5 neg", "-5.")
    }

    @Test fun precedence() {
        check("2 + 3 * 4 =", "14.")
        check("2 * 3 + 4 =", "10.")
        check("( 2 + 3 ) * 4 =", "20.")
        check("2 * ( 3 + 4 =", "14.")
        check("2 * 3 ^ 2 =", "18.")
        check("10 - 2 - 3 =", "5.")
        check("2 ^ 3 ^ 2 =", "64.")
        check("- 5 + 8 =", "3.")
        check("5 * neg 3 =", "-15.")
        check(") 5 =", "5.")
    }

    @Test fun operatorsShowRunningTotals() {
        check("2 + 3 +", "5.")
        check("2 + 3 *", "3.")
        check("2 + 3 * + 4 =", "9.")
        check("7 + =", "7.")
    }

    @Test fun answersCarryOn() {
        check("2 + 3 = * 4 =", "20.")
        check("2 + 3 = 7 + 1 =", "8.")
        check("2 + 3 = sq", "25.")
        check("2 + 3 = 1 + ans =", "6.")
        check("6 + 1 c 2 =", "8.")
    }

    @Test fun decimalArithmeticIsClean() {
        check(".1 + .2 - .3 =", "0.")
        check("1 / 3 =", "0.333333333")
        check("1 / 3 * 3 =", "1.")
        check("2 / 3 =", "0.666666667")
        check("sqrt 2 sq =", "2.")
        check("sqrt 2 = sq - 2 =", "0.")
        check("9999999999 + 1 =", "1. 10")
        check("1 / 200 =", "5. -03")
        check("1 / 8 =", "0.125")
        check("9 exp 99 * 9 =", "-E-")
    }

    @Test fun functionsComeBeforeTheirArgument() {
        check("sin 30 =", "0.5")
        check("sin 30 + 1 =", "1.5")
        check("1 + sin 30 * 4 =", "3.")
        check("sqrt 9 + 16 =", "19.")
        check("sqrt ( 9 + 16 ) =", "5.")
        check("log 1000 =", "3.")
        check("ln e^ 2 =", "2.")
        check("10^ 3 =", "1000.")
        check("cbrt 27 neg =", "-3.")
        check("sin + 30 =", "0.5")
    }

    @Test fun trigonometry() {
        check("sin 180 =", "0.")
        check("cos 90 =", "0.")
        check("cos 60 =", "0.5")
        check("tan 45 =", "1.")
        check("tan 90 =", "-E-")
        check("asin .5 =", "30.")
        check("atan 1 =", "45.")
        check("acos 2 =", "-E-")
        check("rad sin pi =", "0.")
        check("rad cos ( pi / 3 ) =", "0.5")
        check("gra sin 100 =", "1.")
        check("hyp sin 1 =", "1.175201194")
        check("hyp asin 1 =", "0.881373587")
        check("hyp acos .5 =", "-E-")
    }

    @Test fun signlessMultiplication() {
        check("2 pi =", "6.283185307")
        check("2 ( 3 + 4 ) =", "14.")
        check("1 / 2 pi =", "0.159154943")
        check("rad sin 2 pi =", "0.")
        check("( 2 ) ( 3 ) =", "6.")
    }

    @Test fun powersRootsAndCounting() {
        check("2 ^ 10 =", "1024.")
        check("2 ^ 3 neg =", "0.125")
        check("0 ^ 0 =", "-E-")
        check("2 neg ^ .5 =", "-E-")
        check("3 root 64 =", "4.")
        check("3 root 8 neg =", "-2.")
        check("4 inv", "0.25")
        check("0 inv", "-E-")
        check("5 !", "120.")
        check("69 !", "1.711224524 98")
        check("70 !", "-E-")
        check("1.5 !", "-E-")
        check("5 npr 2 =", "20.")
        check("5 ncr 2 =", "10.")
        check("52 ncr 5 =", "2598960.")
        check("9999999999 ncr 5000000000 =", "-E-")
        check("2 ncr 5 =", "-E-")
        check("10 ^ 99 = * 10 =", "-E-")
    }

    @Test fun fractions() {
        check("2 frac 3", "2⌟3")
        check("2 frac 3 + 1 frac 4 =", "11⌟12")
        check("1 frac 2 frac 3 + 1 frac 3 =", "2.")
        check("2 frac 4 =", "1⌟2")
        check("7 frac 4 =", "1⌟3⌟4")
        check("7 frac 4 = d/c", "7⌟4")
        check("7 frac 4 = frac", "1.75")
        check("9 frac 1 frac 999999 = d/c", "9⌟1⌟999999")
        check("7 frac 4 = frac frac", "1⌟3⌟4")
        check("1 frac 2 * .5 =", "0.25")
        check("1 frac 2 neg =", "-1⌟2")
        check("1 frac 0 =", "-E-")
        check("2 frac 3 sq", "4⌟9")
    }

    @Test fun degreesMinutesSeconds() {
        check("2 dms 30 dms", "2°30°")
        check("2 dms 30 dms =", "2.5")
        check("2.5 = dms", "2°30°0")
        check("2.5 = dms dms", "2.5")
        check("sin 30 dms 0 dms 0 dms =", "0.5")
        check("1 dms 30 dms * 3 = dms", "4°30°0")
    }

    @Test fun percentages() {
        check("1500 * 12 %", "180.")
        check("660 / 880 %", "75.")
        check("2500 * 15 % +", "2875.")
        check("3500 * 25 % -", "2625.")
        check("300 + 500 %", "160.")
        check("46 - 40 %", "15.")
        check("50 %", "0.5")
    }

    @Test fun engineeringNotation() {
        check("56088 eng", "56.088 03")
        check("56088 eng eng", "56088. 00")
        check("56088 <eng", "56.088 03")
        check("56088 <eng <eng", "0.056088 06")
        check(".08125 eng", "81.25 -03")
        check("123 eng", "123. 00")
        check("56088 eng + 1 =", "56089.")
    }

    @Test fun displayModes() {
        check("fix2 1 / 3 =", "0.33")
        check("fix2 5 =", "5.00")
        check("fix2 .001 neg =", "0.00")
        check("sci3 1 / 3 =", "3.33 -01")
        check("norm2 1 / 200 =", "0.005")
        check("fix2 1 / 3 = rnd * 3 =", "0.99")
    }

    @Test fun roundingChangesOnlyWhatIsShown() {
        check("sci4 2 / 3 =", "6.667 -01")
        check("2 / 3 = sci4", "6.667 -01")
        check("sci4 norm1 2 / 3 =", "0.666666667")
        check("sci10 2 / 3 =", "6.666666667 -01")
        check("5 + 3 sci2 =", "8.0 00")
        check("sci2 1 / 3 = * 3 =", "1.0 00")
        check("sci2 1 / 3 = rnd * 3 =", "9.9 -01")
    }

    @Test fun functionsActOnAFinishedResult() {
        line("30 = sin", "sin Ans", "0.5")
        line("30 = sin =", "sin Ans", "0.5")
        line("4 + 5 = sqrt", "√Ans", "3.")
        line("30 = sin + 1 =", "Ans+1", "1.5")
        line("30 = sin sq", "Ans²", "0.25")
        line("30 = sin neg", "-Ans", "-0.5")
        line("30 = sin eng", "sin Ans", "500. -03")
        line("30 = sin sto A", "sin Ans→A", "0.5")
        line("30 = hyp sin", "sinh Ans")
        line("0 = sin cos", "sin cos Ans", "0.017452406")
        line("9 = sq sqrt", "√Ans²", "9.")
        line("30 = sin c 5 + 1 =", "5+1", "6.")
        assertEquals(listOf("sin Ans=0.5"), Calculator().type("30 = sin =").past())
        // The angle setting still counts if it is changed before =.
        check("100 = sin gra", "1.")
    }

    @Test fun functionsActOnATypedNumber() {
        line("30 sin", "sin 30", "0.5")
        line("30 sin =", "sin 30", "0.5")
        line("30 sin + 1 =", "(sin 30)+1", "1.5")
        line("30 sin * 4 =", "(sin 30)×4", "2.")
        line("30 sin sq =", "(sin 30)²", "0.25")
        line("30 sin sto A", "sin 30→A", "0.5")
        line("30 sin m+", "sin 30M+", "0.5")
        line("5 + 30 sin =", "5+sin 30", "5.5")
        line("5 + 30 sin * 4 =", "5+(sin 30)×4", "7.")
        line("( 9 + 16 ) sqrt", "√(9+16)", "5.")
        line("5 sq sqrt", "√5²", "5.")
        line("100 sto A 0 = rcl A log", "log A", "2.")
        line("( 1 + 30 sin ) * 2 =", "(1+sin 30)×2", "3.")
        line("5 + 30 sin c 7 =", "5+7", "12.")
        line("30 sin c", "", "0.")
        line("5 neg log =", "log -5", "-E-")
        assertEquals(listOf("sin 30=0.5"), Calculator().type("30 sin =").past())
    }

    /** 30 sin is the same as sin 30, for every function and whatever comes before or after. */
    @Test fun functionAndNumberCanGoInEitherOrder() {
        val functions = listOf(
            "sin", "cos", "tan", "asin", "acos", "atan", "sqrt", "cbrt", "log", "ln", "10^", "e^",
            "hyp sin", "hyp cos", "hyp tan", "hyp asin", "hyp acos", "hyp atan",
        )
        for (f in functions) for (n in listOf("30", "1", ".5", "1 neg", "1 frac 2", "pi")) {
            for (before in listOf("", "5 + ", "3 * ", "2 ^ ", "( 4 - ")) for (after in listOf("=", "+ 1 =", "* 4 =")) {
                val written = Calculator().type("$before$f $n $after").shows()
                assertEquals("$before$n $f $after", written, Calculator().type("$before$n $f $after").shows())
            }
        }
    }

    @Test fun aNumberAfterThatReplacesTheTypedOne() {
        line("2 sin 30 =", "sin 30", "0.5")
        line("5 + 2 sin 30 =", "5+sin 30", "5.5")
        line("2 * sin 30 =", "2×sin 30", "1.")
        line("2 sqrt sqrt 16 =", "√√16", "2.")
        line("2 sqrt ( 9 + 16 ) =", "√(9+16)", "5.")
        val old = Calculator().type("20 + 10 =").history().single()
        val c = Calculator().type("2 sin").apply { reuse(old) }.type("=")
        assertEquals("sin 30", c.display().expression)
        assertEquals("0.5", c.shows())
    }

    @Test fun aNumberAfterTheFunctionReplacesTheResult() {
        line("5 = sin 30 =", "sin 30", "0.5")
        line("5 = sqrt ( 9 + 16 ) =", "√(9+16)", "5.")
        line("5 = sqrt pi =", "√π")
        line("5 = sin sqrt 900 =", "sin √900", "0.5")
        line("4 sto A 5 = sqrt rcl A =", "√A", "2.")
        // A result the function cannot take is only an error if it is actually used.
        line("5 neg = log", "log Ans", "0.")
        line("5 neg = log =", "log Ans", "-E-")
        line("5 neg = log 100 =", "log 100", "2.")
    }

    @Test fun functionsActOnAnAnswerFromHistory() {
        val old = Calculator().type("20 + 10 =").history().single()
        fun after(before: String, then: String, expression: String, result: String) {
            val c = Calculator().type(before).apply { reuse(old) }.type(then)
            assertEquals("$before [30] $then", expression, c.display().expression)
            assertEquals("$before [30] $then", result, c.shows())
        }
        after("ac", "sin", "sin 30", "0.5")
        after("ac", "sin =", "sin 30", "0.5")
        after("ac", "sin 90 =", "sin 90", "1.")
        after("7 =", "sin", "sin 30", "0.5")
        after("7", "sin", "sin 30", "0.5")
        after("ac", "+ 1 =", "30+1", "31.")
        after("ac", "7", "7", "7.")
        after("ac", "sq", "30²", "900.")
        after("5 +", "sin", "5+sin 30", "0.5")
        after("5 +", "sin =", "5+sin 30", "5.5")
        after("5 +", "sin * 4 =", "5+(sin 30)×4", "7.")
        after("5 +", "sin sq =", "5+(sin 30)²", "5.25")
        after("5 +", "sin 90 =", "5+sin 90", "6.")
        after("2 * ( 1 +", "sin ) =", "2×(1+sin 30)", "3.")
        after("sin", "=", "sin 30", "0.5")
    }

    @Test fun historyKeyLeavesTheCalculationAlone() {
        val c = Calculator().type("2 + 3")
        c.press(Key.SHIFT)
        c.press(Key.HISTORY)
        assertTrue(c.display().shift)
        assertEquals("2+3", c.display().expression)
    }

    @Test fun memories() {
        check("5 sto A 0 = rcl A * 2 =", "10.")
        check("2 + 3 sto F ac rcl F =", "5.")
        check("3 min 4 m+ 2 m- mr", "5.")
        check("3 min ac mr", "3.")
        check("3 min mcl mr", "0.")
        check("5 sto A 2 rcl A =", "10.")
        assertTrue(Calculator().type("3 min").display().memory)
        assertFalse(Calculator().type("3 min mcl").display().memory)
    }

    @Test fun errorsLockUntilCleared() {
        check("1 / 0 = 5", "-E-")
        check("1 / 0 = ac 5", "5.")
        check("1 / 0 = c 5 + 1 =", "6.")
    }

    @Test fun randomIsThreeDecimals() = repeat(200) {
        val x = Calculator().type("norm2 ran").shows().toBigDecimal()
        assertTrue("$x", x.signum() >= 0 && x < java.math.BigDecimal.ONE && x.scale() <= 3)
    }

    private fun line(keys: String, expected: String, result: String? = null) {
        val c = Calculator().type(keys)
        assertEquals(keys, expected, c.display().expression)
        if (result != null) assertEquals(keys, result, c.shows())
    }

    @Test fun topLineShowsWhatWasEntered() {
        line("ac", "")
        line("2 + 3 *", "2+3×")
        line("2 + 3 * 4.50 =", "2+3×4.50", "15.5")
        line("2 * sin ( pi / 2 ) * rcl A =", "2×sin(π÷2)×A")
        line("2 + * 3 =", "2×3", "6.")
        line("2 + =", "2", "2.")
        line("( ( 1 + 2 ) * 3 ) + 4 =", "((1+2)×3)+4", "13.")
        line("( 1 + ) =", "(1)", "1.")
        line("5 - 3 neg =", "5−-3", "8.")
        line("2 neg ^ 2 =", "(-2)^2", "4.")
        line("5 neg sq =", "(-5)²", "25.")
        line("5 sq neg =", "-5²", "-25.")
        line("5 sq neg sq =", "(-5²)²", "625.")
        line("1 frac 2 sq =", "(1⌟2)²", "1⌟4")
        line("4 inv + 3 ! =", "4⁻¹+3!", "6.25")
        line("2 exp 3 neg =", "2E-3")
        line("5 ncr 2 =", "5C2")
        line("3 root 64 =", "3ˣ√64", "4.")
        line("2 dms 30 dms + 1 =", "2°30°+1", "3.5")
        line("1234 eng + 1 =", "1234+1", "1235.")
    }

    @Test fun topLineFollowsOnFromAnswers() {
        line("2 + 3 = =", "2+3", "5.")
        line("2 + 3 = * 4 =", "Ans×4", "20.")
        line("2 + 3 = sq", "Ans²", "25.")
        line("2 + 3 = neg sq =", "(-Ans)²", "25.")
        line("2 + 3 = 7", "7", "7.")
        line("2 + 3 = c", "", "0.")
        line("6 + 1 c 2 =", "6+2", "8.")
        line("2 + 3 sto A", "2+3→A", "5.")
        line("2 + 3 min", "2+3→M", "5.")
        line("2500 * 15 % +", "2500×15%+", "2875.")
        line("200 + 10 * 5 % =", "200+10×5%", "200.5")
        line("1 / 0 =", "1÷0", "-E-")
        line("1 / 0 = ac", "", "0.")
        line("2 + 3 = rad", "2+3", "5.")
    }

    @Test fun shiftAndMenusAreShown() {
        assertTrue(Calculator().type("5").apply { press(Key.SHIFT) }.display().shift)
        assertEquals(Prompt.STO, Calculator().type("5 sto").display().prompt)
    }

    @Test fun memorySurvivesRestart() {
        val saved = Calculator().type("rad fix3 1 frac 3 sto A 2 min 9 =").save()
        val next = Calculator().apply { restore(saved) }
        assertEquals(AngleUnit.RAD, next.display().angle)
        assertEquals("1⌟3", next.type("rcl A").shows())
        assertEquals("9.000", next.type("ac ans").shows())
        assertEquals("2.000", next.type("ac mr").shows())
        Calculator().restore(mapOf("A" to "junk", "M" to "1/0", "format" to "FIX", "angle" to "?"))
    }

    private fun Calculator.past() = history().map { "${it.expression}=${it.answer.text()}" }

    @Test fun historyKeepsFinishedCalculations() {
        val c = Calculator().type("2 + 3 = = * 4 = 7 = 1 / 0 = ac 1 / 200 = 8 * 2 sto A 50 * 10 % +")
        assertEquals(listOf("2+3=5", "Ans×4=20", "1÷200=5E-3", "8×2→A=16", "50×10%=5", "50×10%+=55"), c.past())
        assertEquals(c.past(), Calculator().apply { restore(c.save()) }.past())
        assertEquals(emptyList<String>(), c.apply { clearHistory() }.past())
        assertEquals(emptyList<String>(), Calculator().apply { restore(c.save()) }.past())
        Calculator().restore(mapOf("history" to "junk\n1+1\t2.\tx\t2\n\t\t\t"))
        repeat(130) { c.type("$it + 1 =") }
        assertEquals(100, c.past().size)
        assertEquals("129+1=130", c.past().last())
    }

    @Test fun oldAnswersCanBeReused() {
        val c = Calculator().type("fix2 1 / 3 = 2 - 5 =")
        val (third, minus) = c.history()
        c.type("ac").reuse(third)
        assertEquals("0.33×3", c.type("* 3 =").display().expression)
        assertEquals("the hidden digits come back too", "1.00", c.shows())
        c.type("4 +").reuse(minus)
        assertEquals("4+(-3.00)", c.type("=").display().expression)
        assertEquals("1.00", c.shows())
        c.type("1 / 0 =").reuse(minus)
        assertEquals("-3.00", c.shows())
    }

    /** Whatever is pressed, it must never crash. */
    @Test fun randomKeysNeverCrash() {
        val random = kotlin.random.Random(300)
        repeat(20_000) {
            val c = Calculator(random)
            val keys = List(25) { Key.entries.random(random) }
            try {
                keys.forEach { k -> c.press(k); c.display() }
                c.history().lastOrNull()?.let(c::reuse)
                c.display()
                Calculator().restore(c.save())
            } catch (e: Exception) {
                throw AssertionError("$keys", e)
            }
        }
    }
}
