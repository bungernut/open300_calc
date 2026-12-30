package dev.open300.engine

/**
 * Every physical key. [memory] is the variable the key names after STO or RCL.
 * What a key does, shifted or not, is decided in [Calculator], except that [HISTORY] opens a page.
 */
enum class Key(val digit: Int? = null, val memory: Char? = null) {
    SHIFT, STO, RCL, ENG, ENG_BACK, HISTORY,
    RECIPROCAL, SQRT, SQUARE, LOG, LN, POWER,
    FRACTION(memory = 'A'), DMS(memory = 'B'), HYP(memory = 'C'),
    SIN(memory = 'D'), COS(memory = 'E'), TAN(memory = 'F'),
    SIGN, BACKSPACE, OPEN, CLOSE, MEMORY_RECALL(memory = 'M'), MEMORY_PLUS,
    D7(7), D8(8), D9(9), C, AC,
    D4(4), D5(5), D6(6), MULTIPLY, DIVIDE,
    D1(1), D2(2), D3(3), PLUS, MINUS,
    D0(0), DOT, EXP, ANS, EQUALS;

    companion object {
        fun ofDigit(d: Int): Key = entries.first { it.digit == d }
    }
}
