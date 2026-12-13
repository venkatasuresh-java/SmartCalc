package com.developers_stop.smartcalc.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.developers_stop.smartcalc.CalculatorViewModel
import com.developers_stop.smartcalc.engine.Formatter

private enum class KeyStyle { Number, Function, Operator, Scientific }

private data class Key(val label: String, val style: KeyStyle, val input: String = label)

private val sciRows = listOf(
    listOf(Key("sin", KeyStyle.Scientific, "sin("), Key("cos", KeyStyle.Scientific, "cos("), Key("tan", KeyStyle.Scientific, "tan("), Key("ln", KeyStyle.Scientific, "ln("), Key("log", KeyStyle.Scientific, "log(")),
    listOf(Key("sin⁻¹", KeyStyle.Scientific, "asin("), Key("cos⁻¹", KeyStyle.Scientific, "acos("), Key("tan⁻¹", KeyStyle.Scientific, "atan("), Key("√", KeyStyle.Scientific, "√("), Key("x²", KeyStyle.Scientific)),
    listOf(Key("π", KeyStyle.Scientific), Key("e", KeyStyle.Scientific), Key("xʸ", KeyStyle.Scientific, "^"), Key("x!", KeyStyle.Scientific, "!"), Key("1/x", KeyStyle.Scientific, "x⁻¹"))
)

private val mainRows = listOf(
    listOf(Key("C", KeyStyle.Function), Key("( )", KeyStyle.Function, "()"), Key("%", KeyStyle.Function), Key("÷", KeyStyle.Operator)),
    listOf(Key("7", KeyStyle.Number), Key("8", KeyStyle.Number), Key("9", KeyStyle.Number), Key("×", KeyStyle.Operator)),
    listOf(Key("4", KeyStyle.Number), Key("5", KeyStyle.Number), Key("6", KeyStyle.Number), Key("-", KeyStyle.Operator)),
    listOf(Key("1", KeyStyle.Number), Key("2", KeyStyle.Number), Key("3", KeyStyle.Number), Key("+", KeyStyle.Operator)),
    listOf(Key("0", KeyStyle.Number), Key(".", KeyStyle.Number), Key("⌫", KeyStyle.Function), Key("=", KeyStyle.Operator))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(vm: CalculatorViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val scientific by vm.scientific.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    var showHistory by remember { mutableStateOf(false) }

    val view = LocalView.current
    val context = LocalContext.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val onKey: (String) -> Unit = { key ->
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        vm.onKey(key)
    }

    val copyText = state.previewRaw.ifEmpty { state.expression }
    val onCopy: () -> Unit = {
        if (copyText.isNotEmpty()) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Smart Calc result", copyText))
            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
        }
    }

    Surface(color = CalcColors.Background, modifier = Modifier.fillMaxSize()) {
        if (landscape) {
            Row(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(0.9f).fillMaxHeight()) {
                    TopBar(scientific, state.degrees, vm::toggleScientific, vm::toggleAngleUnit, onCopy) { showHistory = true }
                    Display(state.expression, state.preview, state.error, Modifier.weight(1f))
                }
                Keypad(scientific, onKey, Modifier.weight(1.3f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                TopBar(scientific, state.degrees, vm::toggleScientific, vm::toggleAngleUnit, onCopy) { showHistory = true }
                Display(state.expression, state.preview, state.error, Modifier.weight(1f))
                Keypad(scientific, onKey, Modifier.fillMaxWidth().weight(if (scientific) 2.3f else 1.6f))
            }
        }
    }

    if (showHistory) {
        ModalBottomSheet(
            onDismissRequest = { showHistory = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = CalcColors.Sheet
        ) {
            HistorySheet(
                history = history,
                onUseExpression = { vm.loadHistoryItem(it); showHistory = false },
                onUseResult = { vm.loadExpression(it); showHistory = false },
                onClear = vm::clearHistory
            )
        }
    }
}

/*
@Composable
private fun TopBar(
    scientific: Boolean,
    degrees: Boolean,
    onToggleScientific: () -> Unit,
    onToggleAngle: () -> Unit,
    onCopy: () -> Unit,
    onHistory: () -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(if (scientific) "Scientific" else "Basic", scientific, onToggleScientific)
        if (scientific) Pill(if (degrees) "DEG" else "RAD", false, onToggleAngle)
        Box(Modifier.weight(1f))
        TextButton(onClick = onCopy) { Text("Copy", color = CalcColors.TextSecondary) }
        TextButton(onClick = onHistory) { Text("History", color = CalcColors.Accent) }
    }
}
*/

@Composable
private fun TopBar(
    scientific: Boolean,
    degrees: Boolean,
    onToggleScientific: () -> Unit,
    onToggleAngle: () -> Unit,
    onCopy: () -> Unit,
    onHistory: () -> Unit
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(if (scientific) "Basic" else "Scientific", false, onToggleScientific)
        if (scientific) Pill(if (degrees) "DEG" else "RAD", false, onToggleAngle)
        Box(Modifier.weight(1f))
        TextButton(onClick = onCopy) { Text("Copy", color = CalcColors.TextSecondary) }
        TextButton(onClick = onHistory) { Text("History", color = CalcColors.Accent) }
    }
}




@Composable
private fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) CalcColors.Accent else CalcColors.KeyNumber)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) CalcColors.OnAccent else CalcColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Display(expression: String, preview: String, error: String?, modifier: Modifier) {
    val shown = Formatter.group(expression).ifEmpty { "0" }
    val previewLine = error ?: if (preview.isNotEmpty()) "= $preview" else " "
    val shownScroll = rememberScrollState()
    val previewScroll = rememberScrollState()
    val density = LocalDensity.current
    // Seeded with the screen width so the very first frame is close to the real size; onSizeChanged
    // then reports the exact width of the display area (narrower in landscape) and refines it.
    val containerWidth = LocalWindowInfo.current.containerSize.width.dp
    var displayWidth by remember { mutableStateOf(containerWidth) }
    val innerWidth = (displayWidth - 16.dp).coerceAtLeast(0.dp)
    Column(
        modifier.fillMaxWidth().onSizeChanged { size -> displayWidth = with(density) { size.width.toDp() } }
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.End
    ) {
        // Single line, never wrapped. The result is drawn at the biggest size that still fits the
        // width, but never below ResultMinFontSize; past that the text keeps its size and the user
        // swipes sideways. reverseScrolling = true so position 0 is the right-hand end - the tail of
        // a long number, or the digits being typed, are visible first, swipe left for the rest.
        Text(
            text = shown,
            color = if (expression.isEmpty()) CalcColors.TextSecondary else CalcColors.TextPrimary,
            fontSize = fitFontSize(shown, innerWidth, ResultMaxFontSize, ResultMinFontSize, FontWeight.Light),
            fontWeight = FontWeight.Light,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.horizontalScroll(shownScroll, reverseScrolling = true)
        )
        Text(
            text = previewLine,
            color = if (error != null) CalcColors.Danger else CalcColors.TextSecondary,
            fontSize = fitFontSize(previewLine, innerWidth, PreviewMaxFontSize, PreviewMinFontSize, FontWeight.Normal),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp).horizontalScroll(previewScroll, reverseScrolling = true)
        )
    }
}

/**
 * Largest font size that keeps [text] on one line inside [availableWidth], stepping down from [maxSize]
 * to [minSize] in 2.sp steps. Long text bottoms out at [minSize] and the display scrolls instead of
 * shrinking past that - that is what keeps results readable.
 */
@Composable
private fun fitFontSize(
    text: String,
    availableWidth: Dp,
    maxSize: TextUnit,
    minSize: TextUnit,
    weight: FontWeight,
): TextUnit {
    val measure = rememberTextMeasurer(cacheSize = 24)
    val density = LocalDensity.current
    val maxPx = with(density) { availableWidth.toPx() }
    var size = maxSize
    while (size > minSize) {
        val style = TextStyle(fontSize = size, fontWeight = weight)
        if (measure.measure(text, style).size.width <= maxPx) break
        size = (size.value - 2f).sp
    }
    return size
}

private val ResultMaxFontSize = 56.sp
private val ResultMinFontSize = 28.sp
private val PreviewMaxFontSize = 26.sp
private val PreviewMinFontSize = 16.sp

@Composable
private fun Keypad(scientific: Boolean, onKey: (String) -> Unit, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (scientific) {
            sciRows.forEach { row -> KeyRow(row, onKey, Modifier.weight(0.7f)) }
        }
        mainRows.forEach { row -> KeyRow(row, onKey, Modifier.weight(1f)) }
    }
}

@Composable
private fun KeyRow(keys: List<Key>, onKey: (String) -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { key ->
            val scientificKey = key.style == KeyStyle.Scientific
            CalcButton(
                label = key.label,
                container = when (key.style) {
                    KeyStyle.Number -> CalcColors.KeyNumber
                    KeyStyle.Function -> CalcColors.KeyFunction
                    KeyStyle.Operator -> CalcColors.Accent
                    KeyStyle.Scientific -> CalcColors.KeyScientific
                },
                content = when {
                    key.style == KeyStyle.Operator -> CalcColors.OnAccent
                    key.label == "C" -> CalcColors.Danger
                    scientificKey -> CalcColors.Accent
                    else -> CalcColors.TextPrimary
                },
                fontSize = if (scientificKey) 16.sp else 26.sp,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onKey(key.input) },
                onLongClick = if (key.label == "⌫") ({ onKey("C") }) else null
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalcButton(
    label: String,
    container: Color,
    content: Color,
    fontSize: TextUnit,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(container)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = describe(label) },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = content, fontSize = fontSize, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private fun describe(label: String): String = when (label) {
    "⌫" -> "Backspace, long press to clear"
    "÷" -> "Divide"
    "×" -> "Multiply"
    "-" -> "Minus"
    "+" -> "Plus"
    "=" -> "Equals"
    "C" -> "Clear"
    "( )" -> "Brackets"
    "%" -> "Percent"
    "." -> "Decimal point"
    "√" -> "Square root"
    "x²" -> "Square"
    "xʸ" -> "Power"
    "x!" -> "Factorial"
    "1/x" -> "Reciprocal"
    "π" -> "Pi"
    "sin⁻¹" -> "Arc sine"
    "cos⁻¹" -> "Arc cosine"
    "tan⁻¹" -> "Arc tangent"
    else -> label
}

@Composable
private fun HistorySheet(
    history: List<com.developers_stop.smartcalc.engine.HistoryItem>,
    onUseExpression: (com.developers_stop.smartcalc.engine.HistoryItem) -> Unit,
    onUseResult: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("History", color = CalcColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            if (history.isNotEmpty()) {
                TextButton(onClick = onClear) { Text("Clear all", color = CalcColors.Danger) }
            }
        }
        if (history.isEmpty()) {
            Text("No calculations yet.", color = CalcColors.TextSecondary, modifier = Modifier.padding(vertical = 32.dp))
        } else {
            LazyColumn {
                items(history) { item ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.End) {
                        if (item.usesAngles) {
                            Text(if (item.degrees) "DEG" else "RAD", color = CalcColors.Accent, fontSize = 11.sp)
                        }
                        Text(
                            Formatter.group(item.expression),
                            color = CalcColors.TextSecondary,
                            fontSize = 16.sp,
                            modifier = Modifier.clickable { onUseExpression(item) }.padding(4.dp)
                        )
                        Text(
                            "= " + Formatter.group(item.result),
                            color = CalcColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { onUseResult(item.result) }.padding(4.dp)
                        )
                    }
                    HorizontalDivider(color = CalcColors.KeyNumber)
                }
            }
        }
    }
}
