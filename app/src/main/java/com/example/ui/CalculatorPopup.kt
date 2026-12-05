package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.util.AppStrings
import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class CalculatorWindowMode {
    CLOSED,
    MINIMIZED,
    NORMAL,
    EXPANDED
}

data class CalculatorHistoryEntry(
    val expression: String,
    val result: String
)

object CalculatorEvaluator {

    private val banglaDigits = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )

    fun evaluate(rawExpression: String): Result<Double> {
        val cleaned = rawExpression
            .map { banglaDigits[it] ?: it }
            .joinToString("")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(",", "")
            .replace(" ", "")
            .trim()

        if (cleaned.isEmpty()) return Result.success(0.0)
        return runCatching {
            val parser = Parser(cleaned)
            val value = parser.parseExpression()
            if (parser.hasMore()) {
                throw IllegalArgumentException("Unexpected token '${parser.peekChar()}'")
            }
            if (value.isNaN() || value.isInfinite()) {
                throw ArithmeticException("Undefined")
            }
            value
        }
    }

    fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val safe = if (abs(value) < 1e-12) 0.0 else value
        val bd = BigDecimal.valueOf(safe)
            .round(MathContext(12))
            .stripTrailingZeros()
        val str = bd.toPlainString()
        return if (str == "-0") "0" else str
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun hasMore(): Boolean = pos < src.length
        fun peekChar(): Char = src[pos]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < src.length) {
                when (src[pos]) {
                    '+' -> {
                        pos++
                        val right = parseTermWithRelativePercent(left)
                        left += right
                    }
                    '-' -> {
                        pos++
                        val right = parseTermWithRelativePercent(left)
                        left -= right
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseTermWithRelativePercent(base: Double): Double {
            val startPos = pos
            val v = parseTerm()
            // Support calculator-style "200 + 10%" => 200 + 20 when right-hand term ends directly in '%'
            if (pos > startPos && src[pos - 1] == '%' &&
                !src.substring(startPos, pos).contains("*") &&
                !src.substring(startPos, pos).contains("/")
            ) {
                return base * v
            }
            return v
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (pos < src.length) {
                when (src[pos]) {
                    '*' -> {
                        pos++
                        left *= parseFactor()
                    }
                    '/' -> {
                        pos++
                        val divisor = parseFactor()
                        if (abs(divisor) < 1e-15) throw ArithmeticException("Divide by 0")
                        left /= divisor
                    }
                    '(' -> {
                        // Implicit multiplication: 2(3+4)
                        left *= parseFactor()
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseFactor(): Double {
            if (pos >= src.length) throw IllegalArgumentException("Incomplete expression")
            var value = when (src[pos]) {
                '+' -> {
                    pos++
                    parseFactor()
                }
                '-' -> {
                    pos++
                    -parseFactor()
                }
                '(' -> {
                    pos++
                    val inner = parseExpression()
                    if (pos < src.length && src[pos] == ')') {
                        pos++
                    }
                    inner
                }
                else -> parseNumber()
            }
            while (pos < src.length && src[pos] == '%') {
                pos++
                value /= 100.0
            }
            return value
        }

        private fun parseNumber(): Double {
            val start = pos
            var seenDot = false
            while (pos < src.length) {
                val ch = src[pos]
                if (ch in '0'..'9') {
                    pos++
                } else if (ch == '.' && !seenDot) {
                    seenDot = true
                    pos++
                } else {
                    break
                }
            }
            if (pos == start) throw IllegalArgumentException("Expected number")
            val token = src.substring(start, pos)
            return token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number")
        }
    }
}

@Stable
class CalculatorPopupState {
    var mode by mutableStateOf(CalculatorWindowMode.CLOSED)
        private set
    var expression by mutableStateOf("")
        private set
    var previewResult by mutableStateOf("0")
        private set
    var isError by mutableStateOf(false)
        private set
    val history = mutableStateListOf<CalculatorHistoryEntry>()

    fun open() {
        mode = if (mode == CalculatorWindowMode.EXPANDED) {
            CalculatorWindowMode.EXPANDED
        } else {
            CalculatorWindowMode.NORMAL
        }
    }

    fun minimize() {
        mode = CalculatorWindowMode.MINIMIZED
    }

    fun expand() {
        mode = CalculatorWindowMode.EXPANDED
    }

    fun restoreNormal() {
        mode = CalculatorWindowMode.NORMAL
    }

    fun close() {
        mode = CalculatorWindowMode.CLOSED
    }

    fun appendToken(token: String) {
        isError = false
        val ops = setOf("+", "-", "×", "÷")
        if (token in ops) {
            if (expression.isEmpty()) {
                if (token == "-") {
                    expression = "-"
                    recomputePreview()
                }
                return
            }
            val last = expression.last().toString()
            if (last in ops) {
                expression = expression.dropLast(1) + token
                recomputePreview()
                return
            }
        }
        if (token == ".") {
            val lastNumberSegment = expression.takeLastWhile { it in '0'..'9' || it == '.' }
            if (lastNumberSegment.contains(".")) return
            if (lastNumberSegment.isEmpty()) {
                expression += "0."
                recomputePreview()
                return
            }
        }
        expression += token
        recomputePreview()
    }

    fun appendParenthesis() {
        isError = false
        val openCount = expression.count { it == '(' }
        val closeCount = expression.count { it == ')' }
        val last = expression.lastOrNull()
        val canClose = openCount > closeCount && last != null && (last in '0'..'9' || last == ')' || last == '%')
        expression += if (canClose) ")" else "("
        recomputePreview()
    }

    fun backspace() {
        isError = false
        if (expression.isNotEmpty()) {
            expression = expression.dropLast(1)
        }
        recomputePreview()
    }

    fun clearAll() {
        expression = ""
        previewResult = "0"
        isError = false
    }

    fun toggleSign() {
        if (expression.isBlank()) {
            expression = "-"
            recomputePreview()
            return
        }
        val eval = CalculatorEvaluator.evaluate(expression)
        if (eval.isSuccess) {
            val negated = -eval.getOrThrow()
            val formatted = CalculatorEvaluator.formatResult(negated)
            expression = formatted
            previewResult = formatted
            isError = false
        }
    }

    fun applySquareRoot() {
        val eval = CalculatorEvaluator.evaluate(expression.ifBlank { "0" })
        eval.onSuccess { v ->
            if (v < 0.0) {
                previewResult = "Error"
                isError = true
            } else {
                val res = CalculatorEvaluator.formatResult(sqrt(v))
                history.add(0, CalculatorHistoryEntry("√($expression)", res))
                if (history.size > 30) history.removeAt(history.lastIndex)
                expression = res
                previewResult = res
                isError = false
            }
        }.onFailure {
            previewResult = "Error"
            isError = true
        }
    }

    fun applySquare() {
        val eval = CalculatorEvaluator.evaluate(expression.ifBlank { "0" })
        eval.onSuccess { v ->
            val res = CalculatorEvaluator.formatResult(v * v)
            history.add(0, CalculatorHistoryEntry("($expression)²", res))
            if (history.size > 30) history.removeAt(history.lastIndex)
            expression = res
            previewResult = res
            isError = false
        }.onFailure {
            previewResult = "Error"
            isError = true
        }
    }

    fun applyReciprocal() {
        val eval = CalculatorEvaluator.evaluate(expression.ifBlank { "0" })
        eval.onSuccess { v ->
            if (abs(v) < 1e-15) {
                previewResult = "Error"
                isError = true
            } else {
                val res = CalculatorEvaluator.formatResult(1.0 / v)
                history.add(0, CalculatorHistoryEntry("1/($expression)", res))
                if (history.size > 30) history.removeAt(history.lastIndex)
                expression = res
                previewResult = res
                isError = false
            }
        }.onFailure {
            previewResult = "Error"
            isError = true
        }
    }

    fun commitEquals() {
        if (expression.isBlank()) return
        val res = CalculatorEvaluator.evaluate(expression)
        res.onSuccess { value ->
            val formatted = CalculatorEvaluator.formatResult(value)
            if (expression != formatted) {
                history.add(0, CalculatorHistoryEntry(expression, formatted))
                if (history.size > 30) history.removeAt(history.lastIndex)
            }
            expression = formatted
            previewResult = formatted
            isError = false
        }.onFailure {
            previewResult = "Error"
            isError = true
        }
    }

    fun loadFromHistory(entry: CalculatorHistoryEntry) {
        expression = entry.result
        previewResult = entry.result
        isError = false
    }

    private fun recomputePreview() {
        if (expression.isBlank()) {
            previewResult = "0"
            isError = false
            return
        }
        val eval = CalculatorEvaluator.evaluate(expression)
        if (eval.isSuccess) {
            previewResult = CalculatorEvaluator.formatResult(eval.getOrThrow())
        }
    }
}

@Composable
fun rememberCalculatorPopupState(): CalculatorPopupState {
    return remember { CalculatorPopupState() }
}

@Composable
fun GlobalCalculatorOverlay(
    state: CalculatorPopupState,
    language: AppLanguage,
    onCopiedMessage: (String) -> Unit
) {
    if (state.mode == CalculatorWindowMode.CLOSED) return

    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current

    if (state.mode == CalculatorWindowMode.NORMAL || state.mode == CalculatorWindowMode.EXPANDED) {
        BackHandler {
            state.minimize()
        }
    }

    // Minimized Floating Draggable Pill (allows user to interact with any tab behind it!)
    if (state.mode == CalculatorWindowMode.MINIMIZED) {
        var offsetX by remember { mutableFloatStateOf(0f) }
        var offsetY by remember { mutableFloatStateOf(0f) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 84.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX += dragAmount.x
                            offsetY += dragAmount.y
                        }
                    }
                    .testTag("calc_minimized_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { state.restoreNormal() }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Calculate,
                            contentDescription = strings.calculatorTitle,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.widthIn(max = 150.dp)) {
                            if (state.expression.isNotBlank() && state.expression != state.previewResult) {
                                Text(
                                    text = state.expression,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = state.previewResult,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = { state.expand() },
                        modifier = Modifier.size(48.dp).testTag("calc_minimized_expand_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = "Expand Calculator",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { state.close() },
                        modifier = Modifier.size(48.dp).testTag("calc_minimized_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Calculator",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        return
    }

    // Normal Pop-up or Expanded Dialog Overlay
    val isExpanded = state.mode == CalculatorWindowMode.EXPANDED

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = if (isExpanded) 0.56f else 0.36f))
            .pointerInput(Unit) {
                detectTapGestures { state.minimize() }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(if (isExpanded) 12.dp else 18.dp),
        contentAlignment = Alignment.Center
    ) {
        val cardWidthModifier = if (isExpanded) {
            Modifier.fillMaxWidth().widthIn(max = 560.dp)
        } else {
            Modifier.fillMaxWidth().widthIn(max = 360.dp)
        }

        AnimatedVisibility(
            visible = true,
            enter = fadeIn() + scaleIn(initialScale = 0.94f),
            exit = fadeOut() + scaleOut(targetScale = 0.94f)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 12.dp,
                modifier = cardWidthModifier
                    .pointerInput(Unit) { detectTapGestures { /* absorb click inside dialog */ } }
                    .testTag(if (isExpanded) "calc_expanded_card" else "calc_popup_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Window Header Bar: Title + Minimize + Expand/Collapse + Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = strings.calculatorTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(state.previewResult))
                                    onCopiedMessage(
                                        if (language == AppLanguage.BN) "কপি করা হয়েছে: ${state.previewResult}"
                                        else "Copied: ${state.previewResult}"
                                    )
                                },
                                modifier = Modifier.size(48.dp).testTag("calc_copy_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy result",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { state.minimize() },
                                modifier = Modifier.size(48.dp).testTag("calc_minimize_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HorizontalRule,
                                    contentDescription = "Minimize",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (isExpanded) state.restoreNormal() else state.expand()
                                },
                                modifier = Modifier.size(48.dp).testTag("calc_expand_toggle_btn")
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
                                    contentDescription = if (isExpanded) "Compact view" else "Expand view",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { state.close() },
                                modifier = Modifier.size(48.dp).testTag("calc_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Expanded Mode: Scrollable Calculation History Tape
                    if (isExpanded && state.history.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (language == AppLanguage.BN) "হিসাবের তালিকা" else "History",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TextButton(onClick = { state.history.clear() }) {
                                        Text(
                                            if (language == AppLanguage.BN) "মুছুন" else "Clear",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                LazyColumn(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                    items(state.history) { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { state.loadFromHistory(item) }
                                                .padding(vertical = 4.dp, horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = item.expression,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            Text(
                                                text = "= ${item.result}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Display Screen
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    text = state.expression.ifBlank { "0" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    maxLines = 1
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = state.previewResult,
                                style = if (isExpanded) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (state.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("calc_result_display")
                            )
                        }
                    }

                    // Extended Utility Row in Expanded Mode
                    if (isExpanded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CalcKeypadButton("( )", CalcKeyRole.FUNCTION, Modifier.weight(1f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                state.appendParenthesis()
                            }
                            CalcKeypadButton("√", CalcKeyRole.FUNCTION, Modifier.weight(1f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                state.applySquareRoot()
                            }
                            CalcKeypadButton("x²", CalcKeyRole.FUNCTION, Modifier.weight(1f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                state.applySquare()
                            }
                            CalcKeypadButton("1/x", CalcKeyRole.FUNCTION, Modifier.weight(1f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                state.applyReciprocal()
                            }
                        }
                    }

                    // Main 4x5 Calculator Keypad
                    val press: (() -> Unit) -> () -> Unit = { action ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            action()
                        }
                    }

                    val rowSpacing = if (isExpanded) 8.dp else 7.dp
                    Column(verticalArrangement = Arrangement.spacedBy(rowSpacing)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(rowSpacing)) {
                            CalcKeypadButton("AC", CalcKeyRole.CLEAR, Modifier.weight(1f).testTag("calc_btn_ac"), press { state.clearAll() })
                            CalcKeypadButton("±", CalcKeyRole.FUNCTION, Modifier.weight(1f), press { state.toggleSign() })
                            CalcKeypadButton("%", CalcKeyRole.FUNCTION, Modifier.weight(1f), press { state.appendToken("%") })
                            CalcKeypadButton("÷", CalcKeyRole.OPERATOR, Modifier.weight(1f), press { state.appendToken("÷") })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(rowSpacing)) {
                            CalcKeypadButton("7", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("7") })
                            CalcKeypadButton("8", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("8") })
                            CalcKeypadButton("9", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("9") })
                            CalcKeypadButton("×", CalcKeyRole.OPERATOR, Modifier.weight(1f), press { state.appendToken("×") })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(rowSpacing)) {
                            CalcKeypadButton("4", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("4") })
                            CalcKeypadButton("5", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("5") })
                            CalcKeypadButton("6", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("6") })
                            CalcKeypadButton("-", CalcKeyRole.OPERATOR, Modifier.weight(1f), press { state.appendToken("-") })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(rowSpacing)) {
                            CalcKeypadButton("1", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("1") })
                            CalcKeypadButton("2", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("2") })
                            CalcKeypadButton("3", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("3") })
                            CalcKeypadButton("+", CalcKeyRole.OPERATOR, Modifier.weight(1f), press { state.appendToken("+") })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(rowSpacing)) {
                            CalcKeypadButton("0", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken("0") })
                            CalcKeypadButton(".", CalcKeyRole.DIGIT, Modifier.weight(1f), press { state.appendToken(".") })
                            CalcIconKeypadButton(
                                icon = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                modifier = Modifier.weight(1f),
                                onClick = press { state.backspace() }
                            )
                            CalcKeypadButton("=", CalcKeyRole.EQUALS, Modifier.weight(1f).testTag("calc_btn_eq"), press { state.commitEquals() })
                        }
                    }
                }
            }
        }
    }
}

private enum class CalcKeyRole { DIGIT, FUNCTION, OPERATOR, CLEAR, EQUALS }

@Composable
private fun CalcKeypadButton(
    label: String,
    role: CalcKeyRole,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val containerColor = when (role) {
        CalcKeyRole.DIGIT -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        CalcKeyRole.FUNCTION -> MaterialTheme.colorScheme.secondaryContainer
        CalcKeyRole.OPERATOR -> MaterialTheme.colorScheme.primaryContainer
        CalcKeyRole.CLEAR -> MaterialTheme.colorScheme.errorContainer
        CalcKeyRole.EQUALS -> MaterialTheme.colorScheme.primary
    }
    val contentColor = when (role) {
        CalcKeyRole.DIGIT -> MaterialTheme.colorScheme.onSurface
        CalcKeyRole.FUNCTION -> MaterialTheme.colorScheme.onSecondaryContainer
        CalcKeyRole.OPERATOR -> MaterialTheme.colorScheme.onPrimaryContainer
        CalcKeyRole.CLEAR -> MaterialTheme.colorScheme.onErrorContainer
        CalcKeyRole.EQUALS -> MaterialTheme.colorScheme.onPrimary
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = if (label.length <= 2) 18.sp else 14.sp,
                fontWeight = if (role == CalcKeyRole.DIGIT) FontWeight.SemiBold else FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CalcIconKeypadButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
