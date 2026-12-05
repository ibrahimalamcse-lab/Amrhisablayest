package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.export.ExportManager
import com.example.model.AppLanguage
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.BudgetType
import com.example.model.CurrencyCode
import com.example.model.PaymentChannel
import com.example.model.UiState
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.ui.theme.isDarkSurface
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetsScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    darkTheme: Boolean,
    swipeToDeleteEnabled: Boolean = true,
    hideScreenshotAmounts: Boolean = false,
    onToggleHideScreenshotAmounts: (Boolean) -> Unit = {},
    budgetsState: UiState<List<BudgetPlan>>,
    onRequestNewBudget: () -> Unit,
    onRequestEditBudget: (BudgetPlan) -> Unit,
    onCopyBudget: (BudgetPlan) -> Unit = {},
    onSaveBudget: (BudgetPlan) -> Unit,
    onSettleBudget: (BudgetPlan, Double, PaymentChannel, Boolean) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onOpenVoice: () -> Unit = {},
    onOpenPhotoScan: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    var filterType by remember { mutableStateOf<BudgetType?>(null) }
    var expandedBudgetIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    var settlingBudget by remember { mutableStateOf<BudgetPlan?>(null) }
    var pendingDeleteBudget by remember { mutableStateOf<BudgetPlan?>(null) }
    var markingItemTarget by remember { mutableStateOf<Pair<BudgetPlan, Int>?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.budgetsTitle,
                    style = if (darkSurface) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineMedium.copy(brush = titleBrush),
                    color = if (darkSurface) Color.White else Color.Unspecified,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenCalculator()
                        },
                        modifier = Modifier.size(48.dp).testTag("open_calculator_button")
                    ) {
                        Icon(
                            Icons.Default.Calculate,
                            contentDescription = strings.calculatorTitle,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenPhotoScan()
                        },
                        modifier = Modifier.size(48.dp).testTag("tab_scan_button_1")
                    ) {
                        Icon(
                            Icons.Default.DocumentScanner,
                            contentDescription = strings.scanPhotoAction,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenVoice()
                        },
                        modifier = Modifier.size(48.dp).testTag("tab_voice_button_1")
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = strings.voiceCommand,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = onRequestNewBudget,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_budget_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addBudget, maxLines = 1)
                    }
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = filterType == null,
                    onClick = { filterType = null },
                    label = { Text(if (language == AppLanguage.BN) "সব" else "All", maxLines = 1) }
                )
                BudgetType.entries.forEach { bt ->
                    FilterChip(
                        selected = filterType == bt,
                        onClick = { filterType = bt },
                        label = { Text(if (language == AppLanguage.BN) bt.labelBn else bt.labelEn, maxLines = 1) }
                    )
                }
                FilterChip(
                    selected = hideScreenshotAmounts,
                    onClick = { onToggleHideScreenshotAmounts(!hideScreenshotAmounts) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (hideScreenshotAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = strings.hideScreenshotAmountsLabel,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            if (language == AppLanguage.BN) "স্ক্রিনশটে টাকা লুকান" else "Hide PNG Amounts",
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("budget_hide_screenshot_chip")
                )
                val allBudgetsList = (budgetsState as? UiState.Success)?.data.orEmpty()
                val anyExpanded = allBudgetsList.any { it.id in expandedBudgetIds }
                if (allBudgetsList.isNotEmpty()) {
                    AssistChip(
                        onClick = {
                            expandedBudgetIds = if (anyExpanded) emptySet() else allBudgetsList.map { it.id }.toSet()
                        },
                        label = { Text(if (anyExpanded) strings.collapseAll else strings.expandAll, maxLines = 1) },
                        modifier = Modifier.testTag("budgets_expand_all_chip")
                    )
                }
            }
        }

        when (budgetsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(budgetsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val filtered = budgetsState.data.filter { filterType == null || it.budgetTypeEnum() == filterType }
                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (language == AppLanguage.BN) {
                                    "এখনও কোনো বাজেট বা বাজারের তালিকা নেই। খরচের আগে বাজেট তৈরি করুন!"
                                } else {
                                    "No budgets or shopping lists yet. Plan items before spending!"
                                },
                                modifier = Modifier.padding(20.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { budget ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                when (value) {
                                    SwipeToDismissBoxValue.EndToStart -> {
                                        if (swipeToDeleteEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            pendingDeleteBudget = budget
                                        }
                                        false
                                    }
                                    SwipeToDismissBoxValue.StartToEnd -> {
                                        if (!budget.settled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            settlingBudget = budget
                                        }
                                        false
                                    }
                                    else -> false
                                }
                            },
                            positionalThreshold = { totalDistance -> totalDistance * 0.30f }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = !budget.settled,
                            enableDismissFromEndToStart = swipeToDeleteEnabled,
                            backgroundContent = {
                                val isRight = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                                    dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                if (isRight || swipeToDeleteEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isRight) incomeColor.copy(alpha = 0.16f) else expenseColor.copy(alpha = 0.16f))
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd
                                    ) {
                                        if (isRight) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = strings.markDoneAddExpense, tint = incomeColor)
                                        } else {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = expenseColor)
                                        }
                                    }
                                }
                            }
                        ) {
                            BudgetPlanCard(
                                budget = budget,
                                expanded = budget.id in expandedBudgetIds,
                                onToggleExpand = {
                                    expandedBudgetIds = if (budget.id in expandedBudgetIds) {
                                        expandedBudgetIds - budget.id
                                    } else {
                                        expandedBudgetIds + budget.id
                                    }
                                },
                                language = language,
                                currency = currency,
                                onToggleItem = { idx, checked ->
                                    if (checked) {
                                        markingItemTarget = budget to idx
                                    } else {
                                        val updated = budget.items.mapIndexed { i, item ->
                                            if (i == idx) item.copy(purchased = false, actualPriceBdt = null) else item
                                        }
                                        onSaveBudget(budget.copy(items = updated))
                                    }
                                },
                                onEditItemExactAmount = { idx ->
                                    markingItemTarget = budget to idx
                                },
                                onEditOrAddMore = { onRequestEditBudget(budget) },
                                onCopy = { onCopyBudget(budget) },
                                onSettle = { settlingBudget = budget },
                                onDelete = { pendingDeleteBudget = budget },
                                onSharePng = {
                                    val png = buildBudgetPng(budget, currency, darkTheme, hideScreenshotAmounts)
                                    ExportManager.shareFile(context, "budget_${budget.id.take(8)}.png", "image/png", png, "Share Budget PNG")
                                },
                                onSavePng = {
                                    val png = buildBudgetPng(budget, currency, darkTheme, hideScreenshotAmounts)
                                    ExportManager.saveToDownloads(context, "Budget_${System.currentTimeMillis()}.png", "image/png", png)
                                        .onSuccess { onMessage("Saved PNG: $it") }
                                        .onFailure { onMessage(it.localizedMessage ?: "Export failed") }
                                },
                                onShareXlsx = {
                                    val xlsx = ExportManager.buildBudgetXlsx(budget, currency)
                                    ExportManager.shareFile(
                                        context,
                                        "budget_${budget.id.take(8)}.xlsx",
                                        ExportManager.XLSX_MIME,
                                        xlsx,
                                        "Share Budget XLSX"
                                    )
                                },
                                onSaveXlsx = {
                                    val xlsx = ExportManager.buildBudgetXlsx(budget, currency)
                                    ExportManager.saveToDownloadsWithUri(
                                        context,
                                        "Budget_${System.currentTimeMillis()}.xlsx",
                                        ExportManager.XLSX_MIME,
                                        xlsx
                                    ).onSuccess { res ->
                                        onMessage("Saved XLSX: ${res.displayPath}")
                                    }.onFailure { onMessage(it.localizedMessage ?: "Export failed") }
                                },
                                onOpenXlsx = {
                                    val xlsx = ExportManager.buildBudgetXlsx(budget, currency)
                                    ExportManager.openGeneratedFile(
                                        context,
                                        "budget_${budget.id.take(8)}.xlsx",
                                        ExportManager.XLSX_MIME,
                                        xlsx,
                                        strings.openXlsx
                                    ).onFailure {
                                        onMessage(
                                            if (language == AppLanguage.BN) "XLSX খোলার অ্যাপ পাওয়া যায়নি — Save বা Share ব্যবহার করুন"
                                            else "No spreadsheet app found to open XLSX — try Save or Share"
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }

    if (markingItemTarget != null) {
        val (targetBudget, itemIdx) = markingItemTarget!!
        val targetItem = targetBudget.items.getOrNull(itemIdx)
        if (targetItem != null) {
            MarkItemExactAmountDialog(
                item = targetItem,
                language = language,
                currency = currency,
                onConfirm = { exactBdt ->
                    val updated = targetBudget.items.mapIndexed { i, item ->
                        if (i == itemIdx) item.copy(purchased = true, actualPriceBdt = exactBdt) else item
                    }
                    onSaveBudget(targetBudget.copy(items = updated))
                    markingItemTarget = null
                },
                onUnmark = if (targetItem.purchased) {
                    {
                        val updated = targetBudget.items.mapIndexed { i, item ->
                            if (i == itemIdx) item.copy(purchased = false, actualPriceBdt = null) else item
                        }
                        onSaveBudget(targetBudget.copy(items = updated))
                        markingItemTarget = null
                    }
                } else null,
                onDismiss = { markingItemTarget = null }
            )
        } else {
            markingItemTarget = null
        }
    }

    if (settlingBudget != null) {
        SettleBudgetDialog(
            budget = settlingBudget!!,
            language = language,
            currency = currency,
            onConfirm = { actualBdt, ch, addToMain ->
                onSettleBudget(settlingBudget!!, actualBdt, ch, addToMain)
                settlingBudget = null
            },
            onDismiss = { settlingBudget = null }
        )
    }

    if (pendingDeleteBudget != null) {
        val target = pendingDeleteBudget!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = target.title,
            onConfirm = {
                onDeleteBudget(target.id)
                pendingDeleteBudget = null
            },
            onDismiss = { pendingDeleteBudget = null }
        )
    }
}

private fun buildBudgetPng(
    budget: BudgetPlan,
    currency: CurrencyCode,
    darkTheme: Boolean,
    hideAmounts: Boolean
): ByteArray {
    val lines = budget.items.mapIndexed { i, item ->
        val mark = if (item.purchased) "[x]" else "[ ]"
        val qtySuffix = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
        val displayPrice = item.effectivePriceBdt()
        val exactTag = if (item.purchased && item.actualPriceBdt != null && abs(item.actualPriceBdt - item.approxPriceBdt) >= 0.5) {
            " (Est ${CurrencyFormatter.formatOrMask(item.approxPriceBdt, currency, hideAmounts)})"
        } else ""
        "${i + 1}. $mark ${item.name}$qtySuffix - ${CurrencyFormatter.formatOrMask(displayPrice, currency, hideAmounts)}$exactTag"
    }.ifEmpty { listOf("No items") }
    return ExportManager.buildReportScreenshotPng(
        title = budget.title,
        subtitle = "${budget.budgetTypeEnum().labelEn} • ${budget.channelEnum().labelEn} • ${if (budget.settled) "Settled" else "Active"}",
        highlights = listOf(
            "Total" to CurrencyFormatter.formatOrMask(budget.totalEffectiveBdt(), currency, hideAmounts),
            "Done" to "${budget.purchasedCount()}/${budget.items.size}"
        ),
        bodyLines = lines,
        darkTheme = darkTheme
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetPlanCard(
    budget: BudgetPlan,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    language: AppLanguage,
    currency: CurrencyCode,
    onToggleItem: (Int, Boolean) -> Unit,
    onEditItemExactAmount: (Int) -> Unit,
    onEditOrAddMore: () -> Unit,
    onCopy: () -> Unit,
    onSettle: () -> Unit,
    onDelete: () -> Unit,
    onSharePng: () -> Unit,
    onSavePng: () -> Unit,
    onShareXlsx: () -> Unit,
    onSaveXlsx: () -> Unit,
    onOpenXlsx: () -> Unit
) {
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val effectiveTotal = budget.totalEffectiveBdt()
    val approxTotal = budget.totalApproxBdt()
    val doneCount = budget.purchasedCount()
    val spentBdt = budget.purchasedSpentBdt()
    val leftBdt = budget.remainingToSpendBdt()
    val doneProgress = if (budget.items.isNotEmpty()) {
        if (language == AppLanguage.BN) " • $doneCount/${budget.items.size} সম্পন্ন" else " • $doneCount/${budget.items.size} done"
    } else ""
    val subtitleText = "${if (language == AppLanguage.BN) budget.budgetTypeEnum().labelBn else budget.budgetTypeEnum().labelEn} • ${budget.channelEnum().name} • ${if (budget.settled) strings.settled else strings.active}$doneProgress"
    val spentLeftSubtext = if (doneCount > 0) {
        "${strings.budgetSpentLabel}: ${CurrencyFormatter.format(spentBdt, currency)} • ${strings.budgetLeftLabel}: ${CurrencyFormatter.format(leftBdt, currency)}"
    } else null

    CollapsibleFolderCard(
        title = budget.title,
        subtitle = subtitleText,
        count = budget.items.size.takeIf { it > 0 },
        trailingAmount = CurrencyFormatter.format(effectiveTotal, currency),
        trailingAmountColor = MaterialTheme.colorScheme.primary,
        trailingSubtext = spentLeftSubtext,
        trailingSubtextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        accentColor = if (budget.settled) incomeColor else MaterialTheme.colorScheme.primary,
        expanded = expanded,
        onToggleExpand = onToggleExpand,
        headerTestTag = "budget_folder_${budget.id}"
    ) {
        if (doneCount > 0) {
            val spentRatio = if (effectiveTotal > 0.0) (spentBdt / effectiveTotal).toFloat().coerceIn(0f, 1f) else 0f
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth().testTag("budget_spent_left_summary_${budget.id}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = strings.budgetSpentLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(spentBdt, currency),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = expenseColor,
                                maxLines = 1
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.budgetLeftLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(leftBdt, currency),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = incomeColor,
                                maxLines = 1
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = if (language == AppLanguage.BN) "মোট" else "Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(effectiveTotal, currency),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { spentRatio },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
        if (doneCount > 0 && abs(effectiveTotal - approxTotal) >= 0.5) {
            Text(
                text = if (language == AppLanguage.BN) {
                    "সম্ভাব্য: ${CurrencyFormatter.format(approxTotal, currency)}"
                } else {
                    "Est: ${CurrencyFormatter.format(approxTotal, currency)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }

        budget.items.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onEditItemExactAmount(idx) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.purchased,
                        onCheckedChange = { onToggleItem(idx, it) },
                        modifier = Modifier.testTag("budget_item_checkbox_${budget.id}_$idx")
                    )
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        val qtySuffix = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
                        Text(
                            "${item.name}$qtySuffix",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None,
                            color = if (item.purchased) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (budget.budgetTypeEnum() == BudgetType.MONTHLY && item.category.isNotBlank()) {
                            Text(
                                item.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        val shownAmount = item.effectivePriceBdt()
                        Text(
                            CurrencyFormatter.format(shownAmount, currency),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.purchased) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        if (item.purchased && item.actualPriceBdt != null && abs(item.actualPriceBdt - item.approxPriceBdt) >= 0.5) {
                            Text(
                                text = "Est: ${CurrencyFormatter.format(item.approxPriceBdt, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        } else if (!item.purchased) {
                            Text(
                                text = if (language == AppLanguage.BN) "ট্যাপ করে শেষ করুন" else "Tap to enter exact",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEditOrAddMore,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addMoreItems, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!budget.settled) {
                    Button(
                        onClick = onSettle,
                        modifier = Modifier.weight(1f).testTag("mark_done_budget_${budget.id}"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (language == AppLanguage.BN) "সম্পন্ন" else "Mark Done",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier.size(48.dp).testTag("copy_budget_${budget.id}")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = strings.copyAndEdit)
                    }
                } else {
                    OutlinedButton(
                        onClick = onCopy,
                        modifier = Modifier.weight(1f).testTag("copy_budget_${budget.id}"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.copyAndEdit, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete)
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AssistChip(
                    onClick = onSavePng,
                    label = { Text("Save PNG", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onSharePng,
                    label = { Text("Share PNG", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onOpenXlsx,
                    label = { Text(strings.openXlsx, maxLines = 1) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = onSaveXlsx,
                    label = { Text("Save XLSX", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.TableChart, contentDescription = null, Modifier.size(16.dp)) }
                )
            AssistChip(
                onClick = onShareXlsx,
                label = { Text("Share XLSX", maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, Modifier.size(16.dp)) }
            )
        }
    }
}

@Composable
fun MarkItemExactAmountDialog(
    item: BudgetItem,
    language: AppLanguage,
    currency: CurrencyCode,
    onConfirm: (Double) -> Unit,
    onUnmark: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    val initialBdt = item.actualPriceBdt ?: item.approxPriceBdt
    val initialDisplay = CurrencyFormatter.fromBdt(initialBdt, currency)
    var amountInput by remember(item) {
        mutableStateOf(
            if (initialDisplay > 0.0) {
                if (initialDisplay % 1.0 == 0.0) String.format(Locale.US, "%.0f", initialDisplay)
                else String.format(Locale.US, "%.2f", initialDisplay)
            } else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.markItemDoneTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val qtySuffix = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
                Text(
                    text = "${item.name}$qtySuffix",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (language == AppLanguage.BN) {
                        "সম্ভাব্য মূল্য: ${CurrencyFormatter.format(item.approxPriceBdt, currency)}"
                    } else {
                        "Estimated: ${CurrencyFormatter.format(item.approxPriceBdt, currency)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("${strings.exactAmountLabel} (${currency.code})") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("item_exact_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entered = (amountInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    onConfirm(CurrencyFormatter.toBdt(entered, currency))
                },
                modifier = Modifier.testTag("confirm_item_exact_amount")
            ) {
                Text(if (language == AppLanguage.BN) "সম্পন্ন করুন" else "Mark Done")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onUnmark != null) {
                    TextButton(onClick = onUnmark) {
                        Text(
                            if (language == AppLanguage.BN) "অসম্পন্ন" else "Unmark",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettleBudgetDialog(
    budget: BudgetPlan,
    language: AppLanguage,
    currency: CurrencyCode,
    onConfirm: (Double, PaymentChannel, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    val defaultTotalBdt = budget.totalEffectiveBdt()
    val defaultDisplay = CurrencyFormatter.fromBdt(defaultTotalBdt, currency)
    var amountInput by remember(budget.id) {
        mutableStateOf(
            if (defaultDisplay % 1.0 == 0.0) String.format(Locale.US, "%.0f", defaultDisplay)
            else String.format(Locale.US, "%.2f", defaultDisplay)
        )
    }
    var channel by remember(budget.id) { mutableStateOf(budget.channelEnum()) }
    var addToMainAccount by remember(budget.id) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.markBudgetDoneTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (budget.items.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) {
                                "${budget.purchasedCount()}/${budget.items.size} আইটেম সম্পন্ন • মোট: ${CurrencyFormatter.format(defaultTotalBdt, currency)}"
                            } else {
                                "${budget.purchasedCount()}/${budget.items.size} items done • Total: ${CurrencyFormatter.format(defaultTotalBdt, currency)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Text(
                    text = strings.addExpenseToMainQuestion,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (addToMainAccount) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (addToMainAccount) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { addToMainAccount = true }
                        .testTag("settle_add_expense_yes")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = addToMainAccount, onClick = { addToMainAccount = true })
                        Column(Modifier.weight(1f)) {
                            Text(strings.yesAddExpense, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (language == AppLanguage.BN) {
                                    "নির্বাচিত মাধ্যম থেকে খরচ বাদ যাবে এবং মূল হিসাবে যোগ হবে"
                                } else {
                                    "Deducts from selected channel & records Expense in main ledger"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (!addToMainAccount) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (!addToMainAccount) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { addToMainAccount = false }
                        .testTag("settle_add_expense_no")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = !addToMainAccount, onClick = { addToMainAccount = false })
                        Column(Modifier.weight(1f)) {
                            Text(strings.noMarkDoneOnly, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (language == AppLanguage.BN) {
                                    "মূল ব্যালেন্স অপরিবর্তিত থাকবে, শুধু বাজেট বন্ধ হবে"
                                } else {
                                    "Closes budget without changing Main Account balance"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (addToMainAccount) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("${strings.amount} (${currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("settle_budget_amount_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentChannel.entries.forEach { ch ->
                            FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.name) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val valAmt = amountInput.toDoubleOrNull() ?: 0.0
                    onConfirm(CurrencyFormatter.toBdt(valAmt, currency), channel, addToMainAccount)
                },
                modifier = Modifier.testTag("confirm_settle_budget_button")
            ) {
                Text(
                    if (addToMainAccount) {
                        if (language == AppLanguage.BN) "খরচে যোগ ও সম্পন্ন" else "Add Expense & Done"
                    } else {
                        if (language == AppLanguage.BN) "শুধু সম্পন্ন করুন" else "Mark Done Only"
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
