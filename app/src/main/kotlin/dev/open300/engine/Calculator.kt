package dev.open300.engine

import java.math.BigDecimal
import kotlin.random.Random

/** Everything the screen needs to draw the calculator. */
data class Display(
    val reading: Reading,
    val angle: AngleUnit,
    val shift: Boolean = false,
    val hyp: Boolean = false,
    val memory: Boolean = false,
    val format: NumberFormat = NumberFormat.Norm.ONE,
    val error: Boolean = false,
    /** The calculation as keyed in. It stays up after = so that it can be checked. */
    val expression: String = "",
    /** What the next key will be taken as, while STO or RCL is waiting for one. */
    val prompt: Prompt? = null,
)

enum class Prompt { STO, RCL }

/** A finished calculation. [value] is the full answer, and [answer] is how it was shown. */
class Calculation(val expression: String, val answer: Reading, internal val value: Value)

private const val HISTORY_SIZE = 100

/** Infix operations. A higher [rank] is worked out first. */
private enum class Infix(val text: String, val rank: Int) {
    ADD("+", 1), SUBTRACT("−", 1),
    MULTIPLY("×", 2), DIVIDE("÷", 2),
    PERMUTE("P", 3), COMBINE("C", 3),
    /** Multiplication with the sign left out, before a function or bracket: 2 sin 30. */
    JOIN_FUNCTION("", 4),
    /** The same before a constant or memory, tighter than a function: sin 2π is sin (2π). */
    JOIN_CONSTANT("", 6),
    POWER("^", 7), ROOT("ˣ√", 7);

    fun apply(a: Value, b: Value): Value = when (this) {
        ADD -> a + b
        SUBTRACT -> a - b
        MULTIPLY, JOIN_FUNCTION, JOIN_CONSTANT -> a * b
        DIVIDE -> a / b
        PERMUTE -> Functions.permutations(a, b)
        COMBINE -> Functions.combinations(a, b)
        POWER -> Functions.power(a, b)
        ROOT -> Functions.root(a, b)
    }
}

private const val PREFIX_RANK = 5

/** Work put aside until more has been keyed in. */
private sealed interface Frame {
    data class Waiting(val op: Infix, val left: Value) : Frame
    data class Function(val fn: Prefix) : Frame
    data object Bracket : Frame
}

/**
 * A number that functions were pressed on, the last [depth] of them. If another number follows,
 * a finished answer is dropped, but one that was keyed in [multiplies]: 2 sin 30.
 */
private data class Offer(val value: Value, val text: String, val multiplies: Boolean, val depth: Int = 1)

/**
 * The calculator itself: keys go in through [press], and [display] says what to show.
 * It has no Android code in it, so it can be tested as plain Kotlin.
 */
class Calculator(private val random: Random = Random.Default) {
    private val frames = ArrayDeque<Frame>()
    private var entry: Entry? = null
    private var current: Value? = null
    /** True when [current] is a finished answer, which the next number replaces. */
    private var finished = false
    private var shown = Value.ZERO
    /**
     * The number a function was pressed on, as in 30 sin. The function is shown already worked out
     * for it, but one keyed in next is used instead, so that 2 sin 30 can still be keyed as written.
     */
    private var offered: Offer? = null
    /** True when [current] came from the history part-way through a calculation. */
    private var recalled = false
    private var view: View = View.Normal
    private var percentBase: Value? = null

    /** The expression so far, one piece per operator, function or operand; a closed bracket is one piece. */
    private val pieces = mutableListOf<String>()
    /** How [current] was arrived at. Empty for a finished answer, whose expression is all in [pieces]. */
    private var currentText = ""

    private val past = ArrayDeque<Calculation>()
    /** Set when a key finishes a calculation. */
    private var answered = false

    private var shift = false
    private var hyp = false
    private var error = false
    private var prompt: Prompt? = null

    var angle = AngleUnit.DEG
    /** Rounds what is shown. The number itself keeps all its digits. */
    var format: NumberFormat = NumberFormat.Norm.ONE
    private var answer = Value.ZERO
    private val memory = mutableMapOf<Char, Value>()

    fun display() = Display(
        reading = if (error) Reading("-E-") else entry?.reading() ?: Format.reading(preview() ?: shown, format, view),
        angle = angle,
        shift = shift,
        hyp = hyp,
        memory = recall('M').number.signum() != 0,
        format = format,
        error = error,
        expression = expression(),
        prompt = prompt,
    )

    fun press(key: Key) {
        if (key == Key.HISTORY) return
        val shifted = shift
        if (key == Key.SHIFT) {
            shift = !shift
            prompt = null
            return
        }
        shift = false
        if (key == Key.AC) {
            clearAll()
            if (shifted) memory.clear()
            return
        }
        if (error) {
            if (key == Key.C) clearAll()
            return
        }
        try {
            val waiting = prompt
            prompt = null
            answered = false
            if (waiting != null) answerPrompt(waiting, key) else dispatch(key, shifted)
            if (answered) remember()
        } catch (e: MathError) {
            val culprit = expression()
            clearAll()
            pieces += culprit
            error = true
        }
    }

    private fun dispatch(key: Key, shifted: Boolean) {
        val wasHyp = hyp
        hyp = false
        val base = percentBase
        percentBase = null
        if (offered != null && !leavesOffer(key, shifted)) acceptOffer()
        if (!changeView(key, shifted)) {
            view = View.Normal
            act(key, shifted, wasHyp, base)
        }
    }

    /** Whether [key] can be handled with the function still waiting: a new number, or a way to finish. */
    private fun leavesOffer(key: Key, shifted: Boolean) = when (key) {
        Key.SQRT, Key.LOG, Key.LN, Key.SIN, Key.COS, Key.TAN, Key.HYP, Key.OPEN,
        Key.DOT, Key.EXP, Key.ANS, Key.RCL, Key.STO, Key.BACKSPACE, Key.C,
        Key.CLOSE, Key.MEMORY_RECALL, Key.MEMORY_PLUS -> true
        Key.SIGN -> shifted
        Key.D0, Key.EQUALS -> !shifted
        else -> key.digit != null
    }

    /** The waiting functions worked out for the [offered] answer, if they can be. */
    private fun preview(): Value? = offered?.let {
        try {
            frames.takeLastWhile { f -> f is Frame.Function }.foldRight(it.value) { f, x -> apply(f, x) }
        } catch (e: MathError) {
            null
        }
    }

    /** Settles on the [offered] number, leaving the rest of the calculation waiting. */
    private fun acceptOffer() {
        val typed = offered?.multiplies == true
        if (!typed && frames.all { it is Frame.Function }) {
            finish()
            return
        }
        var x = takeOperand()
        var text = pieces.removeAt(pieces.lastIndex)
        while (frames.lastOrNull() is Frame.Function) {
            x = apply(frames.removeLast(), x)
            text = pieces.removeAt(pieces.lastIndex) + text
        }
        setCurrent(x, "($text)")
        recalled = !typed
    }

    private fun act(key: Key, shifted: Boolean, wasHyp: Boolean, base: Value?) {
        when (key) {
            Key.STO -> prompt = Prompt.STO
            Key.RCL -> prompt = Prompt.RCL
            Key.HYP -> hyp = !wasHyp

            Key.RECIPROCAL -> 
                if (shifted) postfix({ "$it!" }) { Functions.factorial(it) }
                else postfix({ "$it⁻¹" }) { Value.ONE / it }
            Key.SQUARE -> postfix({ "$it²" }) { it * it }
            Key.SQRT -> prefix(Prefix.SQRT)
            Key.LOG -> prefix(if (shifted) Prefix.TEN_POW else Prefix.LOG)
            Key.LN -> prefix(if (shifted) Prefix.E_POW else Prefix.LN)
            Key.SIN -> prefix(trig(shifted, wasHyp, Prefix.SIN, Prefix.ASIN, Prefix.SINH, Prefix.ASINH))
            Key.COS -> prefix(trig(shifted, wasHyp, Prefix.COS, Prefix.ACOS, Prefix.COSH, Prefix.ACOSH))
            Key.TAN -> prefix(trig(shifted, wasHyp, Prefix.TAN, Prefix.ATAN, Prefix.TANH, Prefix.ATANH))
            Key.POWER -> infix(if (shifted) Infix.ROOT else Infix.POWER)

            Key.SIGN -> if (shifted) prefix(Prefix.CBRT) else changeSign()
            Key.BACKSPACE -> entry?.backspace()
            Key.OPEN -> open(Frame.Bracket, "(")
            Key.CLOSE -> close()

            Key.MEMORY_RECALL -> if (shifted) store('M') else constant(recall('M'), "M")
            Key.MEMORY_PLUS -> {
                val v = finish()
                memory['M'] = if (shifted) recall('M') - v else recall('M') + v
                pieces += if (shifted) "M−" else "M+"
            }

            Key.C -> {
                offered?.let { takeFunctions(it.depth) }
                clearEntry()
            }
            Key.MULTIPLY -> infix(if (shifted) Infix.PERMUTE else Infix.MULTIPLY)
            Key.DIVIDE -> infix(if (shifted) Infix.COMBINE else Infix.DIVIDE)
            Key.PLUS -> if (base != null) addPercent("+", base + shown) else infix(Infix.ADD)
            Key.MINUS -> if (base != null) addPercent("−", base - shown) else infix(Infix.SUBTRACT)
            Key.EQUALS -> if (shifted) percent() else finish()

            Key.D0 -> if (shifted) roundToDisplay() else number().digit(0)
            Key.DOT ->
                if (shifted) constant(Value.of(BigDecimal(random.nextInt(1000)).movePointLeft(3)), "Ran#")
                else number().dot()
            Key.EXP -> if (shifted) constant(Value.PI, "π") else number().exponent()
            Key.ANS -> constant(answer, "Ans")
            Key.FRACTION -> entry?.fraction()
            Key.DMS -> if (!shifted) entry?.degrees()
            Key.SHIFT, Key.AC, Key.ENG, Key.ENG_BACK, Key.HISTORY -> {}
            else -> number().digit(key.digit!!)
        }
    }

    // --- Numbers ---

    private fun operand(): Value? = entry?.value() ?: current

    private fun expression() =
        (pieces.joinToString("") + (entry?.text() ?: offered?.text ?: currentText)).replace(" (", "(")

    /** The text for [operand]. Using a finished answer starts a new expression with Ans in it. */
    private fun operandText(): String {
        entry?.let { return it.text().ifEmpty { "0" } }
        if (finished && currentText.isEmpty()) {
            pieces.clear()
            return "Ans"
        }
        return currentText
    }

    /** Brackets for text that would read wrongly with a power after it: (-5)², not -5². */
    private fun bracketed(text: String): String {
        val loose = text.length > 1 && !text.startsWith("(") && text.any { it in "-E$FRACTION_MARK$DEGREE_MARK" }
        return if (loose) "($text)" else text
    }

    /**
     * Moves the number to use now, and its text, out of [current]. If nothing followed an
     * operator, that operator is dropped and its left-hand number is used.
     */
    private fun takeOperand(): Value {
        val x = operand()
        val top = frames.lastOrNull()
        val offer = offered
        val taken = when {
            x != null -> x.also { pieces += operandText() }
            offer != null -> offer.value.also { pieces += offer.text }
            top is Frame.Waiting -> {
                frames.removeLast()
                pieces.removeAt(pieces.lastIndex)
                top.left
            }
            else -> Value.ZERO.also { pieces += "0" }
        }
        entry = null
        current = null
        currentText = ""
        finished = false
        offered = null
        recalled = false
        return taken
    }

    private fun setCurrent(v: Value, text: String) {
        recalled = false
        entry = null
        current = v
        currentText = text
        shown = v
    }

    private fun result(v: Value): Value {
        setCurrent(v, "")
        finished = true
        answered = true
        answer = v
        return v
    }

    /** Starts something new: replaces a finished answer, or multiplies what came just before. */
    private fun begin(join: Infix) {
        val offer = offered
        offered = null
        if (offer != null && offer.multiplies) {
            // 2 sin was sin 2 until now. Slip the multiplication in ahead of the functions.
            val (functions, texts) = takeFunctions(offer.depth)
            setCurrent(offer.value, offer.text)
            infix(Infix.JOIN_FUNCTION)
            frames.addAll(functions)
            pieces.addAll(texts)
        }
        if (finished) {
            finished = false
            current = null
            currentText = ""
            pieces.clear()
        } else if (operand() != null) {
            infix(join)
        }
    }

    /** Removes the last [count] waiting functions, with their text. */
    private fun takeFunctions(count: Int): Pair<List<Frame>, List<String>> =
        List(count) { frames.removeLast() }.asReversed() to
            List(count) { pieces.removeAt(pieces.lastIndex) }.asReversed()

    private fun number(): Entry = entry ?: run {
        begin(Infix.JOIN_FUNCTION)
        Entry().also { entry = it }
    }

    private fun constant(v: Value, name: String) {
        begin(Infix.JOIN_CONSTANT)
        setCurrent(v, name)
    }

    private fun changeSign() {
        val c = current
        when {
            entry != null -> entry?.sign()
            c != null -> {
                val text = operandText()
                setCurrent(-c, if (text.startsWith("-")) text.drop(1) else "-$text")
            }
            else -> entry = Entry(negative = true)
        }
    }

    private fun clearEntry() {
        if (finished) pieces.clear()
        currentText = ""
        offered = null
        recalled = false
        entry = null
        current = null
        finished = false
        shown = Value.ZERO
    }

    private fun clearAll() {
        frames.clear()
        pieces.clear()
        clearEntry()
        view = View.Normal
        percentBase = null
        prompt = null
        hyp = false
        error = false
    }

    // --- Operations ---

    private fun open(frame: Frame, text: String) {
        begin(Infix.JOIN_FUNCTION)
        pieces += text
        frames.addLast(frame)
        shown = Value.ZERO
    }

    private fun prefix(fn: Prefix) {
        val x = operand()
        val before = offered
        val offer = when {
            before != null -> before.copy(depth = before.depth + 1)
            x != null -> Offer(x, operandText(), multiplies = !finished && !recalled)
            else -> null
        }
        entry = null
        current = null
        currentText = ""
        finished = false
        recalled = false
        offered = null
        open(Frame.Function(fn), fn.text)
        offered = offer
    }

    private fun trig(inverse: Boolean, hyp: Boolean, f: Prefix, inv: Prefix, h: Prefix, hInv: Prefix) =
        if (hyp) (if (inverse) hInv else h) else if (inverse) inv else f

    private fun postfix(text: (String) -> String, f: (Value) -> Value) {
        operand()?.let {
            val v = f(it)
            setCurrent(v, text(bracketed(operandText())))
        }
    }

    /** Ends typing without changing the number. */
    private fun settleEntry() {
        val e = entry ?: return
        setCurrent(e.value(), e.text())
    }

    private fun infix(op: Infix) {
        // An operator straight after a function has nothing to work on yet.
        if (operand() == null && frames.lastOrNull() is Frame.Function) return
        var x = takeOperand()
        if (op == Infix.POWER || op == Infix.ROOT) pieces[pieces.lastIndex] = bracketed(pieces.last())
        pieces += op.text
        while (frames.isNotEmpty() && rank(frames.last()) >= op.rank) x = apply(frames.removeLast(), x)
        frames.addLast(Frame.Waiting(op, x))
        shown = x
    }

    private fun rank(f: Frame) = when (f) {
        is Frame.Waiting -> f.op.rank
        is Frame.Function -> PREFIX_RANK
        Frame.Bracket -> 0
    }

    private fun apply(f: Frame, x: Value): Value = when (f) {
        is Frame.Waiting -> f.op.apply(f.left, x)
        is Frame.Function -> f.fn.apply(x, angle)
        Frame.Bracket -> x
    }

    private fun close() {
        if (Frame.Bracket !in frames) return
        var x = takeOperand()
        while (frames.last() != Frame.Bracket) x = apply(frames.removeLast(), x)
        frames.removeLast()
        // Everything since the bracket opened becomes one piece.
        val inside = pieces.subList(pieces.lastIndexOf("("), pieces.size)
        val text = inside.joinToString("") + ")"
        inside.clear()
        setCurrent(x, text)
    }

    /** What = does. Brackets left open are closed. */
    private fun finish(): Value {
        val done = current
        if (finished && currentText.isEmpty() && done != null) return done
        return finish(takeOperand())
    }

    private fun finish(operand: Value): Value {
        var x = operand
        while (frames.isNotEmpty()) x = apply(frames.removeLast(), x)
        return result(x)
    }

    /**
     * A × B % is B percent of A, and + or − straight after adds it to or takes it off A.
     * A ÷ B % is A as a percentage of B. A + B % is (A + B) as a percentage of B.
     * A − B % is the change from B to A.
     */
    private fun percent() {
        var x = takeOperand()
        pieces += "%"
        while (frames.lastOrNull() is Frame.Function) x = apply(frames.removeLast(), x)
        val top = frames.lastOrNull() as? Frame.Waiting
        var base: Value? = null
        val r = when (top?.op) {
            Infix.MULTIPLY -> (top.left * x / Value.HUNDRED).also { base = top.left }
            Infix.DIVIDE -> top.left / x * Value.HUNDRED
            Infix.ADD -> (top.left + x) / x * Value.HUNDRED
            Infix.SUBTRACT -> (top.left - x) / x * Value.HUNDRED
            else -> null
        }
        if (r != null) frames.removeLast()
        val alone = frames.isEmpty()
        finish(r ?: (x / Value.HUNDRED))
        if (alone) percentBase = base
    }

    private fun addPercent(sign: String, total: Value) {
        pieces += sign
        result(total)
    }

    private fun roundToDisplay() = postfix({ "Rnd(" + it.removeSurrounding("(", ")") + ")" }) {
        val r = Format.decimal(it.number, format)
        Value.of(BigDecimal(r.main).scaleByPowerOfTen(r.exponent?.toInt() ?: 0))
    }

    // --- Looking at the same number another way ---

    /** Handles keys that only change how the number looks. False if [key] is not doing that. */
    private fun changeView(key: Key, shifted: Boolean): Boolean {
        val typing = entry != null
        when {
            key == Key.ENG || key == Key.ENG_BACK -> {
                settleEntry()
                shiftExponent(if (key == Key.ENG) -3 else 3)
            }
            key == Key.FRACTION && (!typing || shifted) -> {
                settleEntry()
                if (shown.fraction != null) {
                    val other = if (shifted) View.Improper else View.Decimal
                    view = if (view == other) View.Normal else other
                }
            }
            key == Key.DMS && !typing -> view = if (view == View.Dms) View.Normal else View.Dms
            else -> return false
        }
        return true
    }

    private fun shiftExponent(step: Int) {
        val x = shown.number
        if (x.signum() == 0) return
        val now = view
        val natural = Math.floorDiv(x.precision() - x.scale() - 1, 3) * 3
        val plain = Format.decimal(x, NumberFormat.Norm.ONE).exponent == null
        val next = when {
            now is View.Eng -> now.exponent + step
            step < 0 -> natural
            else -> if (plain) 3 else natural + 3
        }
        // Stop once the digits would no longer fit.
        val size = x.scaleByPowerOfTen(-next).abs()
        if (size < BigDecimal("0.001") || size >= BigDecimal.TEN.pow(10) || next !in -99..99) return
        view = View.Eng(next)
    }

    // --- History ---

    /** Finished calculations, oldest first. */
    fun history(): List<Calculation> = past.toList()

    fun clearHistory() = past.clear()

    private fun remember() {
        val text = expression()
        // A number followed by = is not worth keeping.
        if (text.all { it.isDigit() || it == '.' }) return
        past.addLast(Calculation(text, Format.reading(shown, format, View.Normal), shown))
        if (past.size > HISTORY_SIZE) past.removeFirst()
    }

    /**
     * Brings back an old answer, at full precision, in place of the number on display. It behaves
     * like an answer just worked out, or like the next number if a calculation is waiting for one.
     */
    fun reuse(c: Calculation) {
        if (error) clearAll()
        shift = false
        hyp = false
        prompt = null
        percentBase = null
        view = View.Normal
        try {
            if (offered != null) begin(Infix.JOIN_FUNCTION)
            clearEntry()
            setCurrent(c.value, bracketed(c.answer.text()))
            if (frames.isEmpty()) finished = true else recalled = true
        } catch (e: MathError) {
            clearAll()
            error = true
        }
    }

    // --- STO and RCL ---

    private fun store(name: Char) {
        memory[name] = finish()
        pieces += "→$name"
    }

    private fun recall(name: Char) = memory[name] ?: Value.ZERO

    private fun answerPrompt(waiting: Prompt, key: Key) {
        when (waiting) {
            Prompt.STO -> key.memory?.let { view = View.Normal; store(it) }
            Prompt.RCL -> key.memory?.let { view = View.Normal; constant(recall(it), it.toString()) }
        }
    }

    // --- Keeping memory while the app is closed ---

    /** Memories, settings and history as text. A calculation in progress is not kept. */
    fun save(): Map<String, String> = buildMap {
        put("angle", angle.name)
        put("format", when (val f = format) {
            is NumberFormat.Fix -> "FIX ${f.decimals}"
            is NumberFormat.Sci -> "SCI ${f.digits}"
            is NumberFormat.Norm -> "NORM ${f.ordinal}"
        })
        put("Ans", write(answer))
        memory.forEach { (name, v) -> put(name.toString(), write(v)) }
        put("history", past.joinToString("\n") {
            listOf(it.expression, it.answer.main, it.answer.exponent.orEmpty(), write(it.value)).joinToString("\t")
        })
    }

    /** Anything missing or unreadable is left as it was. */
    fun restore(saved: Map<String, String>) {
        AngleUnit.entries.find { it.name == saved["angle"] }?.let { angle = it }
        saved["format"]?.split(' ')?.let { parts ->
            val n = parts.getOrNull(1)?.toIntOrNull() ?: return@let
            when (parts[0]) {
                "FIX" -> if (n in 0..9) format = NumberFormat.Fix(n)
                "SCI" -> if (n in 1..10) format = NumberFormat.Sci(n)
                "NORM" -> NumberFormat.Norm.entries.getOrNull(n)?.let { format = it }
            }
        }
        saved["Ans"]?.let(::read)?.let { answer = it }
        saved["history"]?.lines()?.takeLast(HISTORY_SIZE)?.forEach { line ->
            val parts = line.split('\t')
            val exponent = parts.getOrNull(2)?.ifEmpty { null }
            val value = parts.getOrNull(3)?.let(::read)
            if (value != null && (exponent == null || exponent.toIntOrNull() != null)) {
                past += Calculation(parts[0], Reading(parts[1], exponent), value)
            }
        }
        for (name in 'A'..'M') saved[name.toString()]?.let(::read)?.let { memory[name] = it }
    }

    private fun write(v: Value) = v.fraction?.let { "${it.n}/${it.d}" } ?: v.number.toString()

    private fun read(s: String): Value? = try {
        val parts = s.split('/')
        if (parts.size == 2) Value.of(Fraction.of(parts[0].toBigInteger(), parts[1].toBigInteger()))
        else Value.of(BigDecimal(s))
    } catch (e: NumberFormatException) {
        null
    } catch (e: MathError) {
        null
    }
}
