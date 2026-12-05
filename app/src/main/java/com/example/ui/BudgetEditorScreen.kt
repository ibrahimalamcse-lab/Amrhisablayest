package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.BudgetItem
import com.example.model.BudgetPlan
import com.example.model.BudgetType
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.PaymentChannel
import com.example.model.SavedItemPreset
import com.example.model.TxType
import com.example.ui.theme.incomeAccentColor
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import java.util.Locale
import java.util.UUID

private data class EditableBudgetRow(
    val uid: String = UUID.randomUUID().toString(),
    val name: String = "",
    val quantity: String = "",
    val priceInput: String = "",
    val actualPriceBdt: Double? = null,
    val category: String = "Grocery",
    val purchased: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetEditorScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    categories: List<CategoryItem> = emptyList(),
    savedItems: List<SavedItemPreset> = emptyList(),
    previousBudgets: List<BudgetPlan> = emptyList(),
    existing: BudgetPlan? = null,
    sessionNonce: Int = 0,
    onAddCategory: (String, TxType) -> Unit = { _, _ -> },
    onSaveItemPreset: (String, String, Double) -> Unit = { _, _, _ -> },
    onDeleteItemPreset: (String) -> Unit = {},
    onSave: (BudgetPlan) -> Unit,
    onAutoSave: (BudgetPlan) -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current
    val incomeColor = incomeAccentColor()

    val availableCategories = remember(categories, language) {
        val expenseCats = categories.filter { it.txTypeEnum() == TxType.EXPENSE }.map { it.name }
        val otherCats = categories.filter { it.txTypeEnum() != TxType.EXPENSE }.map { it.name }
        val defaults = AppStrings.defaultCategories(language)
        (expenseCats + otherCats + defaults)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }
    val defaultCat = remember(availableCategories) {
        availableCategories.firstOrNull { it.equals("Grocery", ignoreCase = true) }
            ?: availableCategories.firstOrNull()
            ?: "Grocery"
    }

    val sessionKey = "${existing?.id ?: "new"}_$sessionNonce"
    val draftBudgetId = remember(sessionKey) {
        existing?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
    }
    var title by remember(sessionKey) { mutableStateOf(existing?.title ?: "") }
    var budgetType by remember(sessionKey) { mutableStateOf(existing?.budgetTypeEnum() ?: BudgetType.SHOPPING) }
    var channel by remember(sessionKey) { mutableStateOf(existing?.channelEnum() ?: PaymentChannel.CASH) }
    var note by remember(sessionKey) { mutableStateOf(existing?.note ?: "") }
    var autoSavedLabel by remember(sessionKey) { mutableStateOf<String?>(null) }

    val showCategoryColumn = budgetType == BudgetType.MONTHLY

    val itemRows = remember(sessionKey) {
        mutableStateListOf<EditableBudgetRow>().apply {
            if (existing != null && existing.items.isNotEmpty()) {
                existing.items.forEach { item ->
                    val priceVal = CurrencyFormatter.fromBdt(item.approxPriceBdt, currency)
                    add(
                        EditableBudgetRow(
                            name = item.name,
                            quantity = item.quantity,
                            priceInput = if (priceVal > 0.0) String.format(Locale.US, "%.0f", priceVal) else "",
                            actualPriceBdt = item.actualPriceBdt,
                            category = item.category.ifBlank { defaultCat },
                            purchased = item.purchased
                        )
                    )
                }
                add(EditableBudgetRow(category = defaultCat))
            } else {
                // Start with 2 ready rows like an Excel items sheet
                add(EditableBudgetRow(category = defaultCat))
                add(EditableBudgetRow(category = defaultCat))
            }
        }
    }

    var pendingDeleteItemIdx by remember { mutableStateOf<Int?>(null) }
    var showCopyPickerDialog by remember { mutableStateOf(false) }
    var markingRowIdx by remember { mutableStateOf<Int?>(null) }

    fun toBudgetItems(rows: List<EditableBudgetRow>): List<BudgetItem> =
        rows.filter { it.name.isNotBlank() || (it.priceInput.toDoubleOrNull() ?: 0.0) > 0.0 }
            .map { row ->
                val priceVal = row.priceInput.toDoubleOrNull() ?: 0.0
                val cleanCat = if (showCategoryColumn) {
                    row.category.trim().ifBlank { defaultCat }
                } else {
                    budgetType.labelEn
                }
                BudgetItem(
                    name = row.name.trim().ifBlank { "Item" },
                    quantity = row.quantity.trim(),
                    approxPriceBdt = CurrencyFormatter.toBdt(priceVal, currency),
                    actualPriceBdt = if (row.purchased) row.actualPriceBdt else null,
                    category = cleanCat,
                    purchased = row.purchased
                )
            }

    fun autoSaveCurrentBudget(committedRow: EditableBudgetRow? = null) {
        if (committedRow != null && committedRow.name.isNotBlank()) {
            val cleanCat = if (showCategoryColumn) {
                committedRow.category.trim().ifBlank { defaultCat }
            } else {
                budgetType.labelEn
            }
            if (showCategoryColumn && availableCategories.none { it.equals(cleanCat, ignoreCase = true) }) {
                onAddCategory(cleanCat, TxType.EXPENSE)
            }
            val pBdt = CurrencyFormatter.toBdt(committedRow.priceInput.toDoubleOrNull() ?: 0.0, currency)
            onSaveItemPreset(committedRow.name.trim(), cleanCat, pBdt)
        }
        val finalizedItems = toBudgetItems(itemRows)
        if (finalizedItems.isNotEmpty() || title.isNotBlank()) {
            val plan = (existing ?: BudgetPlan()).copy(
                id = draftBudgetId,
                title = title.trim().ifBlank {
                    if (language == AppLanguage.BN) "আমার বাজেট" else "My Budget"
                },
                budgetType = budgetType.name,
                channel = channel.name,
                items = finalizedItems,
                note = note
            )
            onAutoSave(plan)
            autoSavedLabel = if (language == AppLanguage.BN) "অটো-সেভ হয়েছে" else "Auto-saved"
        }
    }

    fun addItemRowAndAutoSavePrevious() {
        val lastFilled = itemRows.lastOrNull { it.name.isNotBlank() || (it.priceInput.toDoubleOrNull() ?: 0.0) > 0.0 }
        autoSaveCurrentBudget(lastFilled)
        itemRows.add(EditableBudgetRow(category = defaultCat))
    }

    fun saveAndClose() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val finalizedItems = toBudgetItems(itemRows)
        if (showCategoryColumn) {
            finalizedItems.forEach { item ->
                if (availableCategories.none { it.equals(item.category, ignoreCase = true) }) {
                    onAddCategory(item.category, TxType.EXPENSE)
                }
            }
        }
        val plan = (existing ?: BudgetPlan()).copy(
            id = draftBudgetId,
            title = title.trim().ifBlank {
                if (language == AppLanguage.BN) "আমার বাজেট" else "My Budget"
            },
            budgetType = budgetType.name,
            channel = channel.name,
            items = finalizedItems,
            note = note
        )
        onSave(plan)
        onDismiss()
    }

    val singleTotalBdt = itemRows.sumOf {
        if (it.purchased && it.actualPriceBdt != null) it.actualPriceBdt
        else CurrencyFormatter.toBdt(it.priceInput.toDoubleOrNull() ?: 0.0, currency)
    }
    val doneItemsCount = itemRows.count { it.purchased }
    val doneSpentBdt = itemRows.filter { it.purchased }.sumOf {
        it.actualPriceBdt ?: CurrencyFormatter.toBdt(it.priceInput.toDoubleOrNull() ?: 0.0, currency)
    }
    val doneLeftBdt = (singleTotalBdt - doneSpentBdt).coerceAtLeast(0.0)
    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .blockBackgroundTouches()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.cancel)
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = if (existing == null || existing.id.isBlank()) strings.addBudget else "${strings.edit}: ${existing.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val spentSuffix = if (doneItemsCount > 0) {
                                    " • ${strings.budgetSpentLabel}: ${CurrencyFormatter.format(doneSpentBdt, currency)} • ${strings.budgetLeftLabel}: ${CurrencyFormatter.format(doneLeftBdt, currency)}"
                                } else ""
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${toBudgetItems(itemRows).size} items • ${CurrencyFormatter.format(singleTotalBdt, currency)}$spentSuffix",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (autoSavedLabel != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.CloudDone,
                                                contentDescription = null,
                                                tint = incomeColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                autoSavedLabel!!,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = incomeColor
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        actions = {
                            Button(
                                onClick = { saveAndClose() },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.padding(end = 8.dp).testTag("save_budget_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.save)
                            }
                        }
                    )
                },
                bottomBar = {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.imePadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    addItemRowAndAutoSavePrevious()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("add_budget_item_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.addRow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { saveAndClose() },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.2f).height(48.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.save, maxLines = 1)
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (existing == null && previousBudgets.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showCopyPickerDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("copy_previous_budget_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.copyFromPrevious, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    // Single Budget Title, Type & Channel Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text(strings.title) },
                                placeholder = {
                                    Text(
                                        if (language == AppLanguage.BN) "যেমন: সাপ্তাহিক বাজার বা মাসিক বাজেট"
                                        else "e.g. Weekly Grocery or Monthly Budget"
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("budget_title_input")
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BudgetType.entries.forEach { bt ->
                                    FilterChip(
                                        selected = budgetType == bt,
                                        onClick = { budgetType = bt },
                                        label = { Text(if (language == AppLanguage.BN) bt.labelBn else bt.labelEn) }
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PaymentChannel.entries.forEach { ch ->
                                    FilterChip(
                                        selected = channel == ch,
                                        onClick = { channel = ch },
                                        label = { Text(ch.name) }
                                    )
                                }
                            }
                        }
                    }

                    // Quick Saved Item Chips
                    if (savedItems.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (language == AppLanguage.BN) "দ্রুত যোগ করুন (সংরক্ষিত আইটেম):" else "Tap to quick-fill saved items:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                savedItems.take(14).forEach { preset ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val emptyIdx = itemRows.indexOfFirst {
                                                it.name.isBlank() && it.priceInput.isBlank() && it.quantity.isBlank()
                                            }
                                            val priceStr = if (preset.lastPriceBdt > 0.0) {
                                                String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(preset.lastPriceBdt, currency))
                                            } else ""
                                            val filled = EditableBudgetRow(
                                                name = preset.name,
                                                quantity = "",
                                                priceInput = priceStr,
                                                category = preset.defaultCategory.ifBlank { defaultCat },
                                                purchased = false
                                            )
                                            if (emptyIdx >= 0) {
                                                itemRows[emptyIdx] = filled
                                            } else {
                                                itemRows.add(filled)
                                            }
                                            if (itemRows.none { it.name.isBlank() && it.priceInput.isBlank() }) {
                                                itemRows.add(EditableBudgetRow(category = defaultCat))
                                            }
                                            autoSaveCurrentBudget(filled)
                                        },
                                        label = {
                                            val pText = if (preset.lastPriceBdt > 0.0) {
                                                " • ${CurrencyFormatter.format(preset.lastPriceBdt, currency)}"
                                            } else ""
                                            Text("${preset.name}$pText", maxLines = 1)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Excel-Style Table Header + Hint
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) "এক্সেল আইটেম টেবিল (একাধিক আইটেম)" else "Excel Items Table (Multiple Items)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.autoSavedHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = incomeColor
                        )
                    }

                    // Concise Excel Table Container (fits mobile width cleanly without horizontal swipe)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Table Column Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                                    .padding(horizontal = 6.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "#",
                                    Modifier.width(18.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (language == AppLanguage.BN) "আইটেম" else "Item",
                                    modifier = Modifier.weight(if (showCategoryColumn) 1.55f else 1.85f).padding(end = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (language == AppLanguage.BN) "পরিমাণ" else "Qty",
                                    modifier = Modifier.weight(if (showCategoryColumn) 0.72f else 0.85f).padding(end = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (language == AppLanguage.BN) "দাম (${currency.symbol})" else "Price (${currency.symbol})",
                                    modifier = Modifier.weight(if (showCategoryColumn) 0.90f else 1.0f).padding(end = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (showCategoryColumn) {
                                    Text(
                                        text = if (language == AppLanguage.BN) "ধরন" else "Cat",
                                        modifier = Modifier.weight(1.05f).padding(end = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        "✓",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(Modifier.width(30.dp))
                            }

                            itemRows.forEachIndexed { idx, row ->
                                key(row.uid) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    ExcelBudgetItemRow(
                                        index = idx,
                                        row = row,
                                        showCategory = showCategoryColumn,
                                        savedItems = savedItems,
                                        availableCategories = availableCategories,
                                        currency = currency,
                                        onUpdate = { updated -> itemRows[idx] = updated },
                                        onTogglePurchasedWithExactAmount = {
                                            if (row.purchased) {
                                                markingRowIdx = idx
                                            } else {
                                                markingRowIdx = idx
                                            }
                                        },
                                        onCommitAndNextRow = {
                                            autoSaveCurrentBudget(itemRows[idx])
                                            if (idx == itemRows.lastIndex) {
                                                itemRows.add(EditableBudgetRow(category = defaultCat))
                                            }
                                        },
                                        onSavePreset = {
                                            if (row.name.isNotBlank()) {
                                                val pBdt = CurrencyFormatter.toBdt(row.priceInput.toDoubleOrNull() ?: 0.0, currency)
                                                val presetCat = if (showCategoryColumn) row.category else defaultCat
                                                onSaveItemPreset(row.name.trim(), presetCat, pBdt)
                                            }
                                        },
                                        onRequestDelete = {
                                            if (row.name.isBlank() && row.priceInput.isBlank() && row.quantity.isBlank()) {
                                                if (itemRows.size > 1) itemRows.removeAt(idx)
                                            } else {
                                                pendingDeleteItemIdx = idx
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(strings.note) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("budget_note_input")
                    )

                    Spacer(Modifier.height(24.dp))
                }
            }
        }

        if (showCopyPickerDialog) {
            AlertDialog(
                onDismissRequest = { showCopyPickerDialog = false },
                title = { Text(strings.copyFromPrevious, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        previousBudgets.forEach { prev ->
                            val copied = prev.duplicateForCopy(if (language == AppLanguage.BN) "(কপি)" else "(Copy)")
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        title = copied.title
                                        budgetType = copied.budgetTypeEnum()
                                        channel = copied.channelEnum()
                                        note = copied.note
                                        itemRows.clear()
                                        copied.items.forEach { item ->
                                            val priceVal = CurrencyFormatter.fromBdt(item.approxPriceBdt, currency)
                                            itemRows.add(
                                                EditableBudgetRow(
                                                    name = item.name,
                                                    quantity = item.quantity,
                                                    priceInput = if (priceVal > 0.0) String.format(Locale.US, "%.0f", priceVal) else "",
                                                    actualPriceBdt = null,
                                                    category = item.category.ifBlank { defaultCat },
                                                    purchased = false
                                                )
                                            )
                                        }
                                        itemRows.add(EditableBudgetRow(category = defaultCat))
                                        showCopyPickerDialog = false
                                    }
                                    .testTag("copy_source_${prev.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(prev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${prev.items.size} items • ${if (language == AppLanguage.BN) prev.budgetTypeEnum().labelBn else prev.budgetTypeEnum().labelEn}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        CurrencyFormatter.format(prev.totalEffectiveBdt(), currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showCopyPickerDialog = false }) { Text(strings.cancel) }
                }
            )
        }

        if (markingRowIdx != null) {
            val idx = markingRowIdx!!
            val row = itemRows.getOrNull(idx)
            if (row != null) {
                val approxBdt = CurrencyFormatter.toBdt(row.priceInput.toDoubleOrNull() ?: 0.0, currency)
                MarkItemExactAmountDialog(
                    item = BudgetItem(
                        name = row.name.ifBlank { "Item ${idx + 1}" },
                        quantity = row.quantity,
                        approxPriceBdt = approxBdt,
                        actualPriceBdt = row.actualPriceBdt,
                        category = row.category,
                        purchased = row.purchased
                    ),
                    language = language,
                    currency = currency,
                    onConfirm = { exactBdt ->
                        itemRows[idx] = row.copy(purchased = true, actualPriceBdt = exactBdt)
                        autoSaveCurrentBudget(itemRows[idx])
                        markingRowIdx = null
                    },
                    onUnmark = if (row.purchased) {
                        {
                            itemRows[idx] = row.copy(purchased = false, actualPriceBdt = null)
                            autoSaveCurrentBudget(itemRows[idx])
                            markingRowIdx = null
                        }
                    } else null,
                    onDismiss = { markingRowIdx = null }
                )
            } else {
                markingRowIdx = null
            }
        }

        if (pendingDeleteItemIdx != null) {
            val idx = pendingDeleteItemIdx!!
            val label = itemRows.getOrNull(idx)?.name?.takeIf { it.isNotBlank() }
            ConfirmDeleteDialog(
                language = language,
                itemLabel = label,
                onConfirm = {
                    if (idx in itemRows.indices) {
                        itemRows.removeAt(idx)
                        if (itemRows.isEmpty()) itemRows.add(EditableBudgetRow(category = defaultCat))
                        autoSaveCurrentBudget()
                    }
                    pendingDeleteItemIdx = null
                },
                onDismiss = { pendingDeleteItemIdx = null }
            )
        }
    }
}

@Composable
private fun ExcelBudgetItemRow(
    index: Int,
    row: EditableBudgetRow,
    showCategory: Boolean,
    savedItems: List<SavedItemPreset>,
    availableCategories: List<String>,
    currency: CurrencyCode,
    onUpdate: (EditableBudgetRow) -> Unit,
    onTogglePurchasedWithExactAmount: () -> Unit,
    onCommitAndNextRow: () -> Unit,
    onSavePreset: () -> Unit,
    onRequestDelete: () -> Unit
) {
    var showItemMenu by remember { mutableStateOf(false) }
    var showCatMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (index % 2 == 0) MaterialTheme.colorScheme.surface
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${index + 1}",
            modifier = Modifier.width(18.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Item Name cell + Preset dropdown
        Box(modifier = Modifier.weight(if (showCategory) 1.55f else 1.85f).padding(end = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 6.dp, vertical = 7.dp)
            ) {
                BasicTextField(
                    value = row.name,
                    onValueChange = { onUpdate(row.copy(name = it)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    decorationBox = { inner ->
                        if (row.name.isEmpty()) {
                            Text("Item", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        inner()
                    },
                    modifier = Modifier.weight(1f).testTag("excel_item_name_$index")
                )
                if (savedItems.isNotEmpty() || row.name.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Pick saved item",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { showItemMenu = true }
                    )
                }
            }
            DropdownMenu(expanded = showItemMenu, onDismissRequest = { showItemMenu = false }) {
                if (row.name.isNotBlank()) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        text = { Text("Save \"${row.name.trim()}\"") },
                        onClick = {
                            onSavePreset()
                            showItemMenu = false
                        }
                    )
                }
                savedItems.forEach { preset ->
                    DropdownMenuItem(
                        text = {
                            val pTxt = if (preset.lastPriceBdt > 0.0) " (${CurrencyFormatter.format(preset.lastPriceBdt, currency)})" else ""
                            Text("${preset.name}$pTxt", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        onClick = {
                            val pVal = if (preset.lastPriceBdt > 0.0) {
                                String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(preset.lastPriceBdt, currency))
                            } else row.priceInput
                            onUpdate(
                                row.copy(
                                    name = preset.name,
                                    category = preset.defaultCategory.ifBlank { row.category },
                                    priceInput = pVal
                                )
                            )
                            showItemMenu = false
                        }
                    )
                }
            }
        }

        // Qty cell
        ExcelCellInput(
            value = row.quantity,
            placeholder = "Qty",
            onValueChange = { onUpdate(row.copy(quantity = it)) },
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next,
            modifier = Modifier.weight(if (showCategory) 0.72f else 0.85f).padding(end = 4.dp)
        )

        // Price cell
        ExcelCellInput(
            value = row.priceInput,
            placeholder = "0",
            onValueChange = { onUpdate(row.copy(priceInput = it)) },
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done,
            onDone = onCommitAndNextRow,
            modifier = Modifier.weight(if (showCategory) 0.90f else 1.0f).padding(end = 4.dp).testTag("excel_item_price_$index")
        )

        // Category picker cell (ONLY shown for Monthly budgets)
        if (showCategory) {
            Box(modifier = Modifier.weight(1.05f).padding(end = 4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .clickable { showCatMenu = true }
                        .padding(horizontal = 5.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = row.category.ifBlank { "General" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = showCatMenu, onDismissRequest = { showCatMenu = false }) {
                    availableCategories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                onUpdate(row.copy(category = cat))
                                showCatMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Compact Purchased toggle (opens exact amount dialog)
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onTogglePurchasedWithExactAmount)
                .testTag("excel_item_done_$index"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (row.purchased) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = "Purchased",
                tint = if (row.purchased) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        // Compact Delete row button
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onRequestDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.DeleteOutline,
                contentDescription = "Delete row",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ExcelCellInput(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {}
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 6.dp, vertical = 7.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                inner()
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
