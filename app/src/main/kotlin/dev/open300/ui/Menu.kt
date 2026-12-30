package dev.open300.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.open300.engine.AngleUnit
import dev.open300.engine.Calculation
import dev.open300.engine.FRACTION_MARK
import dev.open300.engine.NumberFormat

/** The user's choices from the menu. */
data class Options(val keepScreenOn: Boolean = false, val lockRotation: Boolean = true)

@Composable
fun MenuScreen(
    angle: AngleUnit, onAngle: (AngleUnit) -> Unit,
    format: NumberFormat, onFormat: (NumberFormat) -> Unit,
    options: Options, onOptions: (Options) -> Unit, onHistory: () -> Unit, onBack: () -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    Header("Open300", onBack)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Item(Modifier.clickable(role = Role.Button, onClick = onHistory), "History", "Look back at calculations and reuse answers") {
            Words("›", 28.sp, Palette.shift)
        }
        Setting("Angles", "How sin, cos and tan measure them") {
            Choices(AngleUnit.entries, angle, { it.label }, onAngle)
        }
        Rounding(format, onFormat)
        Switch("Keep screen on", "No screen timeout while Open300 is open", options.keepScreenOn) {
            onOptions(options.copy(keepScreenOn = it))
        }
        Switch("Lock rotation", "Stay upright when the phone is turned", options.lockRotation) {
            onOptions(options.copy(lockRotation = it))
        }
    }
}

@Composable
private fun Rounding(format: NumberFormat, onFormat: (NumberFormat) -> Unit) =
    Setting("Rounding", "Changes what you see. SHIFT RND rounds the number itself") {
        // Changing kind starts from a useful number of digits, which the row below then adjusts.
        Choices(listOf("NORM", "FIX", "SCI"), when (format) {
            is NumberFormat.Norm -> "NORM"
            is NumberFormat.Fix -> "FIX"
            is NumberFormat.Sci -> "SCI"
        }, { it }) {
            onFormat(when (it) {
                "FIX" -> format as? NumberFormat.Fix ?: NumberFormat.Fix(2)
                "SCI" -> format as? NumberFormat.Sci ?: NumberFormat.Sci(4)
                else -> format as? NumberFormat.Norm ?: NumberFormat.Norm.ONE
            })
        }
        when (format) {
            is NumberFormat.Norm -> {
                Words("Show 1 ÷ 200 as", 14.sp, Palette.quiet)
                Choices(NumberFormat.Norm.entries, format, { if (it == NumberFormat.Norm.ONE) "5E-3" else "0.005" }, onFormat)
            }
            is NumberFormat.Fix -> {
                Words("Decimal places", 14.sp, Palette.quiet)
                Choices((0..9).toList(), format.decimals, { "$it" }) { onFormat(NumberFormat.Fix(it)) }
            }
            is NumberFormat.Sci -> {
                Words("Significant digits", 14.sp, Palette.quiet)
                Choices((1..10).toList(), format.digits, { "$it" }) { onFormat(NumberFormat.Sci(it)) }
            }
        }
    }

/** Past calculations, newest first. Choosing one puts its answer into the calculator. */
@Composable
fun HistoryScreen(
    history: List<Calculation>, onUse: (Calculation) -> Unit, onClear: () -> Unit, onBack: () -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    Header("History", onBack) {
        if (history.isNotEmpty()) {
            Box(
                Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClear).padding(horizontal = 16.dp),
                Alignment.Center,
            ) { Words("Clear", 17.sp, Palette.shift) }
        }
    }
    if (history.isEmpty()) {
        Words("Calculations appear here after you press =", 16.sp, Palette.quiet, Modifier.padding(20.dp))
    } else {
        Words("Tap one to use its answer", 14.sp, Palette.quiet, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
    LazyColumn {
        items(history.asReversed()) { c ->
            Column(
                Modifier.fillMaxWidth()
                    .clickable(onClickLabel = "use this answer") { onUse(c) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Digits(c.expression, 17.sp, Palette.quiet, TextAlign.Start)
                Digits(c.answer.text(), 24.sp, Palette.print, TextAlign.End)
            }
            Line()
        }
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().background(Palette.brandBar), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(56.dp).clickable(role = Role.Button, onClick = onBack).semantics { contentDescription = "Back" },
            Alignment.Center,
        ) { Words("←", 24.sp, Palette.print) }
        Words(title, 22.sp, Palette.print, Modifier.weight(1f), FontWeight.Bold)
        action()
    }
}

/** A titled setting with its choices underneath. */
@Composable
private fun Setting(title: String, detail: String, choices: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), Arrangement.spacedBy(8.dp)) {
        Column {
            Words(title, 18.sp, Palette.print, weight = FontWeight.Medium)
            Words(detail, 14.sp, Palette.quiet)
        }
        choices()
    }
    Line()
}

/** A row of buttons of which one is always chosen. */
@Composable
private fun <T> Choices(all: List<T>, chosen: T, name: (T) -> String, onChoose: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Palette.bigKey).selectableGroup()) {
        for (choice in all) {
            val on = choice == chosen
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .background(if (on) Palette.shift else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onChoose(choice) },
                Alignment.Center,
            ) {
                Words(name(choice), 16.sp, if (on) Palette.surround else Palette.print, weight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun Switch(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) =
    Item(Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange), title, detail) {
        Box(
            Modifier.size(52.dp, 30.dp).clip(CircleShape).background(if (on) Palette.shift else Palette.bigKey).padding(4.dp),
            if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(if (on) Palette.surround else Palette.quiet))
        }
    }

@Composable
private fun Item(modifier: Modifier, title: String, detail: String, end: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Words(title, 18.sp, Palette.print, weight = FontWeight.Medium)
            Words(detail, 14.sp, Palette.quiet)
        }
        end()
    }
    Line()
}

@Composable
private fun Line() = Box(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(Palette.bigKey))

@Composable
private fun Words(text: String, size: TextUnit, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal) =
    BasicText(text, modifier, TextStyle(color = color, fontSize = size, fontWeight = weight))

@Composable
private fun Digits(text: String, size: TextUnit, color: Color, align: TextAlign) = BasicText(
    text.replace(FRACTION_MARK, '┘'), Modifier.fillMaxWidth(),
    TextStyle(color = color, fontSize = size, fontFamily = FontFamily.Monospace, textAlign = align),
)
