package dev.open300

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import dev.open300.engine.Calculator
import dev.open300.ui.CalculatorFace
import dev.open300.ui.HistoryScreen
import dev.open300.ui.MenuScreen
import dev.open300.ui.Options
import dev.open300.ui.Palette

enum class Page { CALCULATOR, MENU, HISTORY }

/** Holds the calculator so that turning the phone does not lose a calculation. */
class CalculatorModel : ViewModel() {
    private val calculator = Calculator()
    private var loaded = false
    var display by mutableStateOf(calculator.display())
        private set
    var history by mutableStateOf(calculator.history())
        private set
    var options by mutableStateOf(Options())
    var page by mutableStateOf(Page.CALCULATOR)

    fun change(action: Calculator.() -> Unit) {
        calculator.action()
        display = calculator.display()
        history = calculator.history()
    }

    fun load(saved: Map<String, String>) {
        if (loaded) return
        loaded = true
        change { restore(saved) }
        val usual = Options()
        options = Options(
            keepScreenOn = saved["keepScreenOn"]?.toBooleanStrictOrNull() ?: usual.keepScreenOn,
            lockRotation = saved["lockRotation"]?.toBooleanStrictOrNull() ?: usual.lockRotation,
        )
    }

    fun save(): Map<String, String> = calculator.save() + mapOf(
        "keepScreenOn" to options.keepScreenOn.toString(),
        "lockRotation" to options.lockRotation.toString(),
    )
}

class MainActivity : ComponentActivity() {
    private val model: CalculatorModel by viewModels()
    private val store by lazy { getSharedPreferences("calculator", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model.load(store.all.mapValues { it.value.toString() })
        apply(model.options)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            val full = Modifier.fillMaxSize().background(Palette.surround).safeDrawingPadding()
            BackHandler(model.page != Page.CALCULATOR) {
                model.page = if (model.page == Page.HISTORY) Page.MENU else Page.CALCULATOR
            }
            when (model.page) {
                Page.CALCULATOR -> CalculatorFace(
                    display = model.display,
                    onKey = { model.change { press(it) } },
                    onMenu = { model.page = Page.MENU },
                    modifier = full,
                )
                Page.MENU -> MenuScreen(
                    options = model.options,
                    onOptions = { model.options = it; apply(it) },
                    onHistory = { model.page = Page.HISTORY },
                    onBack = { model.page = Page.CALCULATOR },
                    modifier = full,
                )
                Page.HISTORY -> HistoryScreen(
                    history = model.history,
                    onUse = { model.change { reuse(it) }; model.page = Page.CALCULATOR },
                    onClear = { model.change { clearHistory() } },
                    onBack = { model.page = Page.MENU },
                    modifier = full,
                )
            }
        }
    }

    private fun apply(options: Options) {
        // Android only honours this while the window is in view, so it cannot drain the battery later.
        val keepOn = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (options.keepScreenOn) window.addFlags(keepOn) else window.clearFlags(keepOn)
        requestedOrientation =
            if (options.lockRotation) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    override fun onStop() {
        super.onStop()
        store.edit().clear().apply { model.save().forEach { (k, v) -> putString(k, v) } }.apply()
    }
}
