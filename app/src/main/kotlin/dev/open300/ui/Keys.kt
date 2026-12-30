package dev.open300.ui

import androidx.compose.ui.graphics.Color
import dev.open300.engine.Key

object Palette {
    val surround = Color(0xFF0B0D10)
    val top = Color(0xFF08090B)
    val body = Color(0xFF353B40)
    val bodyLow = Color(0xFF2C3136)
    val brandBar = Color(0xFF45454A)
    val bezel = Color(0xFFB5B1A6)
    val lcd = Color(0xFFA6B39A)
    val lcdShade = Color(0xFF8C9A82)
    val ink = Color(0xFF20262A)
    val smallKey = Color(0xFF14171A)
    val bigKey = Color(0xFF2B3238)
    val red = Color(0xFFB81D42)
    val print = Color(0xFFE4E7EA)
    val shift = Color(0xFFE2AE45)
    val quiet = Color(0xFFA3ABB2)
    val blue = Color(0xFF7C9BEA)
}

/** Where a key sits and what is printed on it, measured on a face 600 wide and 1114 tall. */
data class KeySpec(
    val key: Key,
    val x: Float,
    val y: Float,
    val label: String,
    val shift: String = "",
    val spoken: String,
    val spokenShift: String = "",
    val big: Boolean = false,
    val color: Color = if (big) Palette.bigKey else Palette.smallKey,
)

private val smallColumns = listOf(72f, 163f, 254f, 345f, 436f, 527f)
private val bigColumns = listOf(78f, 189f, 300f, 411f, 522f)

private fun small(column: Int, y: Float, key: Key, label: String, spoken: String, shift: String = "", spokenShift: String = "") =
    KeySpec(key, smallColumns[column], y, label, shift, spoken, spokenShift)

private fun big(
    column: Int, y: Float, key: Key, label: String, spoken: String,
    shift: String = "", spokenShift: String = "", color: Color = Palette.bigKey,
) = KeySpec(key, bigColumns[column], y, label, shift, spoken, spokenShift, true, color)

/** The keyboard, row by row as on the original. The statistics labels are left out. */
val keyboard: List<KeySpec> = listOf(
    small(0, 416f, Key.SHIFT, "", "shift", "SHIFT"),
    small(1, 416f, Key.STO, "STO", "store"),
    small(2, 416f, Key.RCL, "RCL", "recall"),
    small(3, 416f, Key.ENG, "ENG", "engineering"),
    small(4, 416f, Key.ENG_BACK, "←ENG", "engineering back"),
    small(5, 416f, Key.HISTORY, "HIST", "history"),

    small(0, 494f, Key.RECIPROCAL, "1/x", "reciprocal", "x!", "factorial"),
    small(1, 494f, Key.SQRT, "√", "square root"),
    small(2, 494f, Key.SQUARE, "x²", "squared"),
    small(3, 494f, Key.LOG, "log", "log", "10ˣ", "ten to the power"),
    small(4, 494f, Key.LN, "ln", "natural log", "eˣ", "e to the power"),
    small(5, 494f, Key.POWER, "xʸ", "to the power", "ˣ√", "root"),

    small(0, 572f, Key.FRACTION, "a b/c", "fraction", "d/c", "improper fraction"),
    small(1, 572f, Key.DMS, "° ’ ”", "degrees minutes seconds", "←", "to degrees minutes seconds"),
    small(2, 572f, Key.HYP, "hyp", "hyperbolic"),
    small(3, 572f, Key.SIN, "sin", "sine", "sin⁻¹", "inverse sine"),
    small(4, 572f, Key.COS, "cos", "cosine", "cos⁻¹", "inverse cosine"),
    small(5, 572f, Key.TAN, "tan", "tangent", "tan⁻¹", "inverse tangent"),

    small(0, 650f, Key.SIGN, "+/−", "change sign", "³√", "cube root"),
    small(1, 650f, Key.BACKSPACE, "►", "backspace"),
    small(2, 650f, Key.OPEN, "(", "open bracket"),
    small(3, 650f, Key.CLOSE, ")", "close bracket"),
    small(4, 650f, Key.MEMORY_RECALL, "MR", "memory recall", "Min", "memory in"),
    small(5, 650f, Key.MEMORY_PLUS, "M+", "memory plus", "M−", "memory minus"),

    big(0, 750f, Key.D7, "7", "7"),
    big(1, 750f, Key.D8, "8", "8"),
    big(2, 750f, Key.D9, "9", "9"),
    big(3, 750f, Key.C, "C", "clear entry", color = Palette.red),
    big(4, 750f, Key.AC, "AC", "all clear", "Mcl", "clear memories", color = Palette.red),

    big(0, 848f, Key.D4, "4", "4"),
    big(1, 848f, Key.D5, "5", "5"),
    big(2, 848f, Key.D6, "6", "6"),
    big(3, 848f, Key.MULTIPLY, "×", "times", "nPr", "permutations"),
    big(4, 848f, Key.DIVIDE, "÷", "divided by", "nCr", "combinations"),

    big(0, 946f, Key.D1, "1", "1"),
    big(1, 946f, Key.D2, "2", "2"),
    big(2, 946f, Key.D3, "3", "3"),
    big(3, 946f, Key.PLUS, "+", "plus"),
    big(4, 946f, Key.MINUS, "−", "minus"),

    big(0, 1044f, Key.D0, "0", "0", "RND", "round to display"),
    big(1, 1044f, Key.DOT, "·", "point", "RAN#", "random number"),
    big(2, 1044f, Key.EXP, "EXP", "times ten to the power", "π", "pi"),
    big(3, 1044f, Key.ANS, "Ans", "last answer"),
    big(4, 1044f, Key.EQUALS, "=", "equals", "%", "percent"),
)
