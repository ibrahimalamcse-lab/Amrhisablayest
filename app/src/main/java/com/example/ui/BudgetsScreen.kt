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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.export.ExportManager
import com.example.model.AppLanguage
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetsScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    darkTheme: Boolean,
    swipeToDeleteEnabled: Boolean = true,
    budgetsState: UiState<List<BudgetPlan>>,
    onRequestNewBudget: () -> Unit,
    onRequestEditBudget: (BudgetPlan) -> Unit,
    onSaveBudget: (BudgetPlan) -> Unit,
    onSettleBudget: (BudgetPlan, Double, PaymentChannel) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    var filterType by remember { mutableStateOf<BudgetType?>(null) }
    var settlingBudget by remember { mutableStateOf<BudgetPlan?>(null) }
    var pendingDeleteBudget by remember { mutableStateOf<BudgetPlan?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .hideKeyboardOnScroll(),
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
                                language = language,
                                currency = currency,
                                onToggleItem = { idx, checked ->
                                    val updated = budget.items.mapIndexed { i, item ->
                                        if (i == idx) item.copy(purchased = checked) else item
                                    }
                                    onSaveBudget(budget.copy(items = updated))
                                },
                                onEditOrAddMore = { onRequestEditBudget(budget) },
                                onSettle = { settlingBudget = budget },
                                onDelete = { pendingDeleteBudget = budget },
                                onSharePng = {
                                    val png = buildBudgetPng(budget, currency, darkTheme)
                                    ExportManager.shareFile(context, "budget_${budget.id.take(8)}.png", "image/png", png, "Share Budget PNG")
                                },
                                onSavePng = {
                                    val png = buildBudgetPng(budget, currency, darkTheme)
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

    if (settlingBudget != null) {
        SettleBudgetDialog(
            budget = settlingBudget!!,
            language = language,
            currency = currency,
            onConfirm = { actualBdt, ch ->
                onSettleBudget(settlingBudget!!, actualBdt, ch)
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

private fun buildBudgetPng(budget: BudgetPlan, currency: CurrencyCode, darkTheme: Boolean): ByteArray {
    val lines = budget.items.mapIndexed { i, item ->
        val mark = if (item.purchased) "[x]" else "[ ]"
        val qtySuffix = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
        "${i + 1}. $mark ${item.name}$qtySuffix - ${CurrencyFormatter.format(item.approxPriceBdt, currency)}"
    }.ifEmpty { listOf("No items") }
    return ExportManager.buildReportScreenshotPng(
        title = budget.title,
        subtitle = "${budget.budgetTypeEnum().labelEn} • ${budget.channelEnum().labelEn} • ${if (budget.settled) "Settled" else "Active"}",
        highlights = listOf(
            "Estimated Total" to CurrencyFormatter.format(budget.totalApproxBdt(), currency),
            "Items" to "${budget.items.size}"
        ),
        bodyLines = lines,
        darkTheme = darkTheme
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetPlanCard(
    budget: BudgetPlan,
    language: AppLanguage,
    currency: CurrencyCode,
    onToggleItem: (Int, Boolean) -> Unit,
    onEditOrAddMore: () -> Unit,
    onSettle: () -> Unit,
    onDelete: () -> Unit,
    onSharePng: () -> Unit,
    onSavePng: () -> Unit,
    onShareXlsx: () -> Unit,
    onSaveXlsx: () -> Unit,
    onOpenXlsx: () -> Unit
) {
    val strings = AppStrings.get(language)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEditOrAddMore),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        budget.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${if (language == AppLanguage.BN) budget.budgetTypeEnum().labelBn else budget.budgetTypeEnum().labelEn} • ${budget.channelEnum().name} • ${if (budget.settled) strings.settled else strings.active}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (budget.settled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    CurrencyFormatter.format(budget.totalApproxBdt(), currency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }

            budget.items.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onEditOrAddMore),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.purchased,
                        onCheckedChange = { onToggleItem(idx, it) }
                    )
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        val qtySuffix = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
                        Text(
                            "${item.name}$qtySuffix",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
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
                    Text(
                        CurrencyFormatter.format(item.approxPriceBdt, currency),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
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
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (language == AppLanguage.BN) "খরচে যোগ" else "Mark Done",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettleBudgetDialog(
    budget: BudgetPlan,
    language: AppLanguage,
    currency: CurrencyCode,
    onConfirm: (Double, PaymentChannel) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    var amountInput by remember {
        mutableStateOf(String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(budget.totalApproxBdt(), currency)))
    }
    var channel by remember { mutableStateOf(budget.channelEnum()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.markDoneAddExpense, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (language == AppLanguage.BN) {
                        "এই বাজেটটি সম্পন্ন হিসেবে চিহ্নিত করে মূল খরচে যোগ করা হবে (পরেও আইটেম এডিট করা যাবে)।"
                    } else {
                        "This marks the budget done and records the actual expense in your main ledger (items stay editable)."
                    }
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("${strings.amount} (${currency.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentChannel.entries.forEach { ch ->
                        FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.name) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val valAmt = amountInput.toDoubleOrNull() ?: 0.0
                    onConfirm(CurrencyFormatter.toBdt(valAmt, currency), channel)
                }
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
