package dev.open300.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.open300.engine.DEGREE_MARK
import dev.open300.engine.FRACTION_MARK
import dev.open300.engine.Reading

/** Segments lit for each character: a is the top, then clockwise to f, and g is the middle bar. */
private val segments = mapOf(
    '0' to "abcdef", '1' to "bc", '2' to "abged", '3' to "abgcd", '4' to "fgbc",
    '5' to "afgcd", '6' to "afgedc", '7' to "abc", '8' to "abcdefg", '9' to "abcdfg",
    '-' to "g", 'E' to "afged",
)

/** Digit widths each character takes up. The point sits in the gap after its digit. */
private fun width(c: Char) = when (c) {
    '.' -> 0f
    DEGREE_MARK, FRACTION_MARK -> 0.6f
    else -> 1f
}

private const val SLANT = 0.1f

/** The number, drawn as slanted seven-segment digits against the right-hand side. */
@Composable
fun SevenSegment(reading: Reading, modifier: Modifier) = Canvas(modifier) {
    val pitch = size.width / 13.2f
    val small = pitch * 0.62f
    // Room for a two-digit power and its sign is always kept, so digits do not jump about.
    // Only the longest fractions and angles, which never have a power, may use it.
    val spare = small * 3.1f
    val cells = reading.main.sumOf { width(it).toDouble() }.toFloat()
    val right = if (cells * pitch > size.width - spare) size.width else size.width - spare
    line(reading.main, right, 0f, pitch, size.height)
    reading.exponent?.let { line(it, size.width, 0f, small, size.height * 0.6f) }
}

private fun DrawScope.line(text: String, right: Float, top: Float, pitch: Float, height: Float) {
    var x = right - text.sumOf { width(it).toDouble() }.toFloat() * pitch
    for (c in text) {
        val cell = Size(pitch * 0.72f, height)
        val t = pitch * 0.17f
        when (c) {
            '.' -> drawRect(Palette.ink, Offset(x - pitch * 0.2f, top + height - t * 1.1f), Size(t * 1.2f, t * 1.2f))
            DEGREE_MARK -> {
                val s = Size(pitch * 0.34f, height * 0.2f)
                for (seg in "abcd") segment(seg, x, top, s, t * 0.7f, halves = false)
            }
            FRACTION_MARK -> for (seg in "cd") segment(seg, x - pitch * 0.08f, top, Size(pitch * 0.4f, height), t)
            else -> segments[c]?.forEach { segment(it, x, top, cell, t) }
        }
        x += width(c) * pitch
    }
}

/** One bar with pointed ends. With [halves] false, b is the whole right side and c the whole left. */
private fun DrawScope.segment(name: Char, x: Float, y: Float, s: Size, t: Float, halves: Boolean = true) {
    val gap = t * 0.18f
    val l = t / 2
    val r = s.width - t / 2
    val mid = s.height / 2
    val low = s.height - t / 2
    val (from, to) = when {
        !halves && name == 'b' -> Offset(r, l) to Offset(r, low)
        !halves && name == 'c' -> Offset(l, l) to Offset(l, low)
        name == 'a' -> Offset(l, l) to Offset(r, l)
        name == 'b' -> Offset(r, l) to Offset(r, mid)
        name == 'c' -> Offset(r, mid) to Offset(r, low)
        name == 'd' -> Offset(l, low) to Offset(r, low)
        name == 'e' -> Offset(l, mid) to Offset(l, low)
        name == 'f' -> Offset(l, l) to Offset(l, mid)
        else -> Offset(l, mid) to Offset(r, mid)
    }
    // Leaning to the right: the higher a point is, the further it moves.
    fun at(px: Float, py: Float) = Offset(x + px + (s.height - py) * SLANT * 0.8f, y + py)
    val h = t / 2
    val points = if (from.y == to.y) {
        val a = from.x + gap
        val b = to.x - gap
        listOf(at(a, from.y), at(a + h, from.y - h), at(b - h, from.y - h), at(b, from.y), at(b - h, from.y + h), at(a + h, from.y + h))
    } else {
        val a = from.y + gap
        val b = to.y - gap
        listOf(at(from.x, a), at(from.x + h, a + h), at(from.x + h, b - h), at(from.x, b), at(from.x - h, b - h), at(from.x - h, a + h))
    }
    drawPath(Path().apply {
        moveTo(points[0].x, points[0].y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }, Palette.ink)
}
