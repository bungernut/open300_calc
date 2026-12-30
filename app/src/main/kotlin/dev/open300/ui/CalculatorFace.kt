package dev.open300.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.open300.engine.Display
import dev.open300.engine.FRACTION_MARK
import dev.open300.engine.Key
import dev.open300.engine.Prompt

private const val WIDTH = 600f
private const val HEIGHT = 1114f

/** Turns face measurements into screen ones. The face may stretch a little to suit the screen. */
private class Scale(val x: Dp, val y: Dp) {
    val text = minOf(x, y)
}

/** The whole calculator, as large as fits in the space given. */
@Composable
fun CalculatorFace(display: Display, onKey: (Key) -> Unit, onMenu: () -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val fitX = maxWidth / WIDTH
        val fitY = maxHeight / HEIGHT
        val s = Scale(minOf(fitX, fitY * 1.1f), minOf(fitY, fitX * 1.06f))
        Box(Modifier.size(s.x * WIDTH, s.y * HEIGHT)) {
            Case(s)
            Brand(s, onMenu)
            Screen(s, display)
            for (spec in keyboard) {
                KeyLabels(s, spec, display.prompt)
                KeyCap(s, spec, display.shift, onKey)
            }
        }
    }
}

private fun Modifier.at(s: Scale, x: Float, y: Float, w: Float, h: Float) =
    offset(s.x * x, s.y * y).size(s.x * w, s.y * h)

@Composable
private fun Label(
    text: String, size: Float, s: Scale, color: Color, modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Medium, italic: Boolean = false, family: FontFamily? = null,
) {
    // Sized to the key rather than the system font setting, so that it always fits.
    val fontSize = with(LocalDensity.current) { (s.text * size).toSp() }
    BasicText(
        text, modifier, maxLines = 1, softWrap = false,
        style = TextStyle(
            color = color, fontFamily = family, fontSize = fontSize, fontWeight = weight,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        ),
    )
}

@Composable
private fun Case(s: Scale) {
    val corner = s.text * 26
    Box(
        Modifier.at(s, 0f, 324f, WIDTH, HEIGHT - 324f)
            .clip(RoundedCornerShape(bottomStart = corner, bottomEnd = corner))
            .background(Brush.verticalGradient(listOf(Palette.body, Palette.bodyLow))),
    )
    Box(
        Modifier.at(s, 0f, 0f, WIDTH, 320f)
            .clip(RoundedCornerShape(corner, corner, s.text * 8, s.text * 8))
            .background(Palette.top)
            .border(s.text * 1.5f, Color(0xFF23272C), RoundedCornerShape(corner, corner, s.text * 8, s.text * 8)),
    )
}

@Composable
private fun Brand(s: Scale, onMenu: () -> Unit) {
    Box(Modifier.at(s, 10f, 14f, WIDTH - 20f, 44f).background(Palette.brandBar))
    // The area that responds is larger than the three bars, for a thumb.
    Box(
        Modifier.at(s, 0f, 0f, 116f, 74f)
            .clickable(role = Role.Button, onClick = onMenu)
            .semantics { contentDescription = "Menu" },
    ) {
        repeat(3) { Box(Modifier.at(s, 36f, 24f + it * 10f, 38f, 4f).background(Palette.print)) }
    }
    Box(Modifier.at(s, 104f, 35f, 276f, 2f).background(Palette.print))
    Box(Modifier.at(s, 360f, 14f, 204f, 44f), Alignment.CenterEnd) {
        Label("SCIENTIFIC", 24f, s, Palette.blue, weight = FontWeight.Bold)
    }
}

/** What the next key can be, shown in place of the number while MODE, STO or RCL waits for one. */
private fun menu(prompt: Prompt?): List<Pair<String, String>>? = when (prompt) {
    Prompt.ANGLE -> listOf("DEG" to "1", "RAD" to "2", "GRA" to "3")
    Prompt.FORMAT -> listOf("FIX" to "1", "SCI" to "2", "NORM" to "3")
    Prompt.FIX -> listOf("FIX" to "0–9?")
    Prompt.SCI -> listOf("SCI" to "0–9?")
    Prompt.STO, Prompt.RCL -> listOf(prompt.name to "A  B  C  D  E  F  M")
    null -> null
}

@Composable
private fun Screen(s: Scale, d: Display) {
    Box(
        Modifier.at(s, 27f, 72f, 546f, 230f).clip(RoundedCornerShape(s.text * 12)).background(Palette.bezel),
    )
    val menu = menu(d.prompt)
    val spoken = menu?.joinToString { "${it.first} ${it.second}" } ?: buildString {
        append(if (d.error) "Error" else d.reading.main.removeSuffix("."))
        d.reading.exponent?.let { append(" times ten to the $it") }
    }
    Box(
        Modifier.at(s, 62f, 92f, 476f, 190f)
            .clip(RoundedCornerShape(s.text * 6))
            .background(Brush.verticalGradient(listOf(Palette.lcdShade, Palette.lcd)))
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        if (menu != null) {
            menu.forEachIndexed { i, (name, choice) ->
                val w = 440f / menu.size
                Box(Modifier.at(s, 18f + i * w, 40f, w, 44f), Alignment.Center) {
                    Label(name, 32f, s, Palette.ink, weight = FontWeight.Bold)
                }
                Box(Modifier.at(s, 18f + i * w, 92f, w, 52f), Alignment.Center) {
                    Label(choice, 40f, s, Palette.ink, weight = FontWeight.Bold)
                }
            }
            return@Box
        }
        @Composable
        fun flag(text: String, x: Float, on: Boolean) {
            if (on) Box(Modifier.at(s, x, 8f, 80f, 26f), Alignment.CenterStart) {
                Label(text, 19f, s, Palette.ink, weight = FontWeight.Bold)
            }
        }
        flag("S", 44f, d.shift)
        flag("M", 70f, d.memory)
        flag("hyp", 100f, d.hyp)
        flag(d.angle.label, 190f, true)
        flag("FIX", 250f, d.fix)
        flag("SCI", 250f, d.sci)
        SevenSegment(d.reading, Modifier.at(s, 12f, 98f, 452f, 78f))
    }
    if (menu == null) Expression(s, d.expression)
}

/** The top line: what was keyed in. A long one shows its end, and can be swiped to see the start. */
@Composable
private fun Expression(s: Scale, text: String) {
    val scroll = rememberScrollState()
    LaunchedEffect(text) { scroll.scrollTo(0) }
    if (scroll.canScrollForward) {
        Box(Modifier.at(s, 74f, 100f, 40f, 26f).clearAndSetSemantics {}, Alignment.CenterStart) {
            Label("◄", 17f, s, Palette.ink)
        }
    }
    Box(
        Modifier.at(s, 74f, 126f, 452f, 60f)
            .horizontalScroll(scroll, reverseScrolling = true)
            .clearAndSetSemantics { if (text.isNotEmpty()) contentDescription = "Entered $text" },
        Alignment.CenterStart,
    ) {
        // The box-drawing corner is the fraction mark that fixed-width fonts have.
        Label(text.replace(FRACTION_MARK, '┘'), 42f, s, Palette.ink, family = FontFamily.Monospace)
    }
}

/** The printing above a key: its shifted use in amber, its memory letter in white. */
@Composable
private fun KeyLabels(s: Scale, k: KeySpec, prompt: Prompt?) {
    val half = if (k.big) 55f else 45f
    val y = k.y - if (k.big) 61f else 52f
    val letter = k.key.memory?.toString().orEmpty()
    Row(
        Modifier.at(s, k.x - half, y, half * 2, 26f).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(s.x * 9, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (k.shift.isNotEmpty()) Label(k.shift, 20f, s, Palette.shift)
        if (letter.isNotEmpty()) {
            val choosing = prompt == Prompt.STO || prompt == Prompt.RCL
            Label(letter, 18f, s, if (choosing) Palette.shift else Palette.print, weight = if (choosing) FontWeight.Black else FontWeight.Medium)
        }
    }
}

@Composable
private fun KeyCap(s: Scale, k: KeySpec, shifted: Boolean, onKey: (Key) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    // The area that responds reaches past the cap, up to the neighbouring keys.
    val (w, h) = if (k.big) 111f to 98f else 91f to 78f
    val (capW, capH) = if (k.big) 92f to 66f else 78f to 48f
    val shape = RoundedCornerShape(s.text * 9)
    val spoken = if (shifted && k.spokenShift.isNotEmpty()) k.spokenShift else k.spoken
    Box(
        Modifier.at(s, k.x - w / 2, k.y - h / 2, w, h)
            .clickable(touches, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onKey(k.key)
            }
            .semantics { contentDescription = spoken },
        Alignment.Center,
    ) {
        val light = if (pressed) 0f else 0.14f
        Box(
            Modifier.size(s.x * capW, s.y * capH)
                .offset(y = if (pressed) s.y * 2 else 0.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(lerp(k.color, Color.White, light), k.color)))
                .border(s.text * 2, Color(0xFF0A0C0E), shape)
                .clearAndSetSemantics {},
            Alignment.Center,
        ) {
            val size = when {
                k.big -> if (k.label.length > 2) 32f else if (k.label == "AC") 36f else 42f
                k.label.length > 4 -> 23f
                k.label.length > 3 -> 22f
                else -> 26f
            }
            Label(k.label, size, s, Palette.print, weight = if (k.big) FontWeight.Bold else FontWeight.Medium, italic = k.label.startsWith("x"))
        }
    }
}
