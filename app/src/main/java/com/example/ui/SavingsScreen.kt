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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RealEstateAgent
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccountDeltaType
import com.example.model.AccountHistoryEntry
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.GoldUnit
import com.example.model.PaymentChannel
import com.example.model.SavingsAccount
import com.example.model.SavingsCategory
import com.example.model.UiState
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.ui.theme.isDarkSurface
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavingsScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    savingsState: UiState<List<SavingsAccount>>,
    totalSavingsVaultBdt: Double,
    onOpenVoice: () -> Unit,
    onOpenPhotoScan: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onRequestAddSavings: () -> Unit,
    onRequestEditSavings: (SavingsAccount) -> Unit,
    onAdjustSavings: (SavingsAccount, Boolean, Double, PaymentChannel, String, Double?) -> Unit,
    onDeleteSavings: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }

    var selectedCategory by remember { mutableStateOf<SavingsCategory?>(null) }
    var expandedSavingsIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    var adjustTarget by remember { mutableStateOf<Pair<SavingsAccount, Boolean>?>(null) }
    var pendingDelete by remember { mutableStateOf<SavingsAccount?>(null) }

    val allSavings = (savingsState as? UiState.Success)?.data.orEmpty()
    val goldTotals = remember(allSavings) {
        allSavings
            .filter { it.goldQuantity > 0.0 && it.goldUnitEnum() != GoldUnit.NONE }
            .groupBy { it.goldUnitEnum() }
            .mapValues { (_, list) -> list.sumOf { it.goldQuantity } }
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
                    text = strings.savingsVaultTitle,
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
                        modifier = Modifier.size(48.dp).testTag("tab_scan_button_3")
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
                        modifier = Modifier.size(48.dp).testTag("tab_voice_button_3")
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = strings.voiceCommand,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = onRequestAddSavings,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_savings_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addSavings, maxLines = 1)
                    }
                }
            }
        }

        // Wealth & Assets Summary Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (language == AppLanguage.BN) "মোট সঞ্চয় ও সম্পদ" else "Total Savings & Assets",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(totalSavingsVaultBdt, currency),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = incomeColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(incomeColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Savings, contentDescription = null, tint = incomeColor)
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = if (language == AppLanguage.BN) "${allSavings.size} টি অ্যাকাউন্ট / সম্পদ" else "${allSavings.size} Accounts / Assets",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        goldTotals.forEach { (unit, qty) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFD97706).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "${if (language == AppLanguage.BN) "সোনা" else "Gold"}: ${formatGoldQty(qty)} ${if (language == AppLanguage.BN) unit.labelBn else unit.labelEn}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(if (language == AppLanguage.BN) "সব" else "All", maxLines = 1) }
                )
                SavingsCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(if (language == AppLanguage.BN) cat.labelBn else cat.labelEn, maxLines = 1) }
                    )
                }
                if (allSavings.isNotEmpty()) {
                    val anyOpen = allSavings.any { it.id in expandedSavingsIds }
                    TextButton(
                        onClick = {
                            expandedSavingsIds = if (anyOpen) emptySet() else allSavings.map { it.id }.toSet()
                        }
                    ) {
                        Text(if (anyOpen) strings.collapseAll else strings.expandAll, maxLines = 1)
                    }
                }
            }
        }

        when (savingsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                Text(savingsState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val filtered = savingsState.data.filter { selectedCategory == null || it.categoryEnum() == selectedCategory }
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
                                    "এখনও কোনো ব্যাংক সঞ্চয়, ডিপিএস, স্বর্ণ বা সম্পদ যোগ করা হয়নি। \"+ নতুন সঞ্চয়\" চাপুন।"
                                } else {
                                    "No Bank accounts, DPS/FDR, Gold, or investments saved yet. Tap \"+ Add Savings\"."
                                },
                                modifier = Modifier.padding(20.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { account ->
                        SavingsAccountCard(
                            account = account,
                            expanded = account.id in expandedSavingsIds,
                            onToggleExpand = {
                                expandedSavingsIds = if (account.id in expandedSavingsIds) expandedSavingsIds - account.id else expandedSavingsIds + account.id
                            },
                            language = language,
                            currency = currency,
                            incomeColor = incomeColor,
                            expenseColor = expenseColor,
                            onDeposit = { adjustTarget = account to true },
                            onWithdraw = { adjustTarget = account to false },
                            onEdit = { onRequestEditSavings(account) },
                            onDelete = { pendingDelete = account }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }

    if (adjustTarget != null) {
        val (acc, isDeposit) = adjustTarget!!
        SavingsAdjustDialog(
            account = acc,
            isDeposit = isDeposit,
            language = language,
            currency = currency,
            onConfirm = { deltaBdt, ch, note, newGoldQty ->
                onAdjustSavings(acc, isDeposit, deltaBdt, ch, note, newGoldQty)
                adjustTarget = null
            },
            onDismiss = { adjustTarget = null }
        )
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = "${target.title} (${CurrencyFormatter.format(target.balanceBdt, currency)})",
            onConfirm = {
                onDeleteSavings(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavingsAccountCard(
    account: SavingsAccount,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    language: AppLanguage,
    currency: CurrencyCode,
    incomeColor: Color,
    expenseColor: Color,
    onDeposit: () -> Unit,
    onWithdraw: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = AppStrings.get(language)
    val cat = account.categoryEnum()
    val goldUnit = account.goldUnitEnum()
    var showHistory by remember { mutableStateOf(false) }

    val (_, catTint) = savingsCategoryVisuals(cat, incomeColor)
    val goldSuffix = if (account.goldQuantity > 0.0 && goldUnit != GoldUnit.NONE) {
        " • ${formatGoldQty(account.goldQuantity)} ${if (language == AppLanguage.BN) goldUnit.labelBn else goldUnit.labelEn}"
    } else ""

    CollapsibleFolderCard(
        title = account.title,
        subtitle = "${if (language == AppLanguage.BN) cat.labelBn else cat.labelEn}$goldSuffix",
        count = account.history.size.takeIf { it > 0 },
        trailingAmount = CurrencyFormatter.format(account.balanceBdt, currency),
        trailingAmountColor = incomeColor,
        accentColor = catTint,
        expanded = expanded,
        onToggleExpand = onToggleExpand,
        headerTestTag = "savings_folder_${account.id}"
    ) {
        val metaParts = listOfNotNull(
            account.institution.takeIf { it.isNotBlank() },
            account.accountNumber.takeIf { it.isNotBlank() }?.let { "#$it" },
            account.interestRateNote.takeIf { it.isNotBlank() }
        )
        if (metaParts.isNotEmpty()) {
            Text(
                metaParts.joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (account.targetBdt > 0.0) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        if (language == AppLanguage.BN) "লক্ষ্যমাত্রা: ${CurrencyFormatter.format(account.targetBdt, currency)}"
                        else "Goal: ${CurrencyFormatter.format(account.targetBdt, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${(account.progressFraction() * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { account.progressFraction() },
                    color = incomeColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        if (account.note.isNotBlank()) {
            Text(account.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Button(
                    onClick = onDeposit,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(strings.depositLabel.removePrefix("+ "), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onWithdraw,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(15.dp), tint = expenseColor)
                    Spacer(Modifier.width(3.dp))
                    Text(strings.withdrawLabel.removePrefix("- "), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
            Row {
                IconButton(onClick = { showHistory = !showHistory }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.History, contentDescription = "History", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                }
            }
        }

        if (showHistory && account.history.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            account.history.sortedByDescending { it.timeMillis }.take(5).forEach { h ->
                AccountHistoryRow(item = h, language = language, currency = currency)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavingsEditorSheet(
    language: AppLanguage,
    currency: CurrencyCode,
    existing: SavingsAccount? = null,
    onSave: (SavingsAccount) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current

    var category by remember { mutableStateOf(existing?.categoryEnum() ?: SavingsCategory.BANK) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var institution by remember { mutableStateOf(existing?.institution ?: "") }
    var accountNumber by remember { mutableStateOf(existing?.accountNumber ?: "") }
    var balanceInput by remember {
        mutableStateOf(
            if (existing != null) String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(existing.balanceBdt, currency)) else ""
        )
    }
    var targetInput by remember {
        mutableStateOf(
            if (existing != null && existing.targetBdt > 0.0) String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(existing.targetBdt, currency)) else ""
        )
    }
    var goldQtyInput by remember {
        mutableStateOf(
            if (existing != null && existing.goldQuantity > 0.0) formatGoldQty(existing.goldQuantity) else ""
        )
    }
    var goldUnit by remember {
        mutableStateOf(
            existing?.goldUnitEnum()?.takeIf { it != GoldUnit.NONE } ?: GoldUnit.VORI
        )
    }
    var interestRateNote by remember { mutableStateOf(existing?.interestRateNote ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    val parsedBalance = balanceInput.toDoubleOrNull() ?: 0.0
    val parsedTarget = targetInput.toDoubleOrNull() ?: 0.0
    val parsedGold = goldQtyInput.toDoubleOrNull() ?: 0.0

    val submit: () -> Unit = {
        if (title.isNotBlank()) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val balBdt = CurrencyFormatter.toBdt(parsedBalance, currency)
            val tgtBdt = CurrencyFormatter.toBdt(parsedTarget, currency)
            val resolvedUnit = if (category == SavingsCategory.GOLD || parsedGold > 0.0) goldUnit else GoldUnit.NONE
            val base = existing ?: SavingsAccount()
            val updatedHistory = if (existing != null) {
                existing.history + AccountHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    deltaType = AccountDeltaType.EDITED.name,
                    amountBdt = balBdt,
                    channel = PaymentChannel.BANK.name,
                    note = note.trim().ifBlank { "Updated account details" },
                    timeMillis = System.currentTimeMillis()
                )
            } else {
                base.history
            }
            onSave(
                base.copy(
                    title = title.trim(),
                    category = category.name,
                    institution = institution.trim(),
                    accountNumber = accountNumber.trim(),
                    balanceBdt = balBdt,
                    targetBdt = tgtBdt,
                    goldQuantity = parsedGold.coerceAtLeast(0.0),
                    goldUnit = resolvedUnit.name,
                    interestRateNote = interestRateNote.trim(),
                    note = note.trim(),
                    history = updatedHistory
                )
            )
            onDismiss()
        }
    }

    FullPageFormScaffold(
        title = if (existing == null) strings.addSavings else "${strings.edit}: ${existing.title}",
        subtitle = if (language == AppLanguage.BN) "ব্যাংক, ডিপিএস, স্বর্ণ বা অন্যান্য সঞ্চয়" else "Bank, DPS/FDR, Gold, or Assets",
        icon = Icons.Default.Savings,
        saveLabel = strings.save,
        saveEnabled = title.isNotBlank(),
        saveTestTag = "save_savings_button",
        onSave = submit,
        onDismiss = onDismiss
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(strings.category, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SavingsCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(if (language == AppLanguage.BN) cat.labelBn else cat.labelEn, maxLines = 1) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = {
                    Text(
                        if (language == AppLanguage.BN) "সঞ্চয়ের নাম (যেমন: DBBL DPS / আমার সোনা)"
                        else "Title (e.g. DBBL Savings / 22K Gold)"
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("savings_title_input")
            )

            OutlinedTextField(
                value = institution,
                onValueChange = { institution = it },
                label = {
                    Text(
                        if (category == SavingsCategory.GOLD) {
                            if (language == AppLanguage.BN) "জুয়েলার্স বা ক্যারেট (যেমন: ২২ ক্যারেট)" else "Jeweler / Purity (e.g. 22K)"
                        } else {
                            if (language == AppLanguage.BN) "প্রতিষ্ঠান / ব্যাংক / মাধ্যমের নাম" else "Bank / Institution / Platform"
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = accountNumber,
                onValueChange = { accountNumber = it },
                label = {
                    Text(if (language == AppLanguage.BN) "অ্যাকাউন্ট / লকার নম্বর (ঐচ্ছিক)" else "Account / Locker No. (Optional)")
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = balanceInput,
                        onValueChange = { balanceInput = it },
                        label = {
                            Text(
                                if (language == AppLanguage.BN) "বর্তমান মূল্য / পরিমাণ (${currency.symbol} ${currency.code})"
                                else "Current Value / Balance (${currency.symbol} ${currency.code})"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("savings_balance_input")
                    )
                    QuickAmountStrip(currency = currency, currentInput = balanceInput, onAmountChange = { balanceInput = it })

                    OutlinedTextField(
                        value = targetInput,
                        onValueChange = { targetInput = it },
                        label = {
                            Text(if (language == AppLanguage.BN) "লক্ষ্যমাত্রা (ঐচ্ছিক)" else "Goal / Target Amount (Optional)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (category == SavingsCategory.GOLD || parsedGold > 0.0) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (language == AppLanguage.BN) "স্বর্ণের ওজন ও একক" else "Gold Quantity & Unit",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309)
                        )
                        OutlinedTextField(
                            value = goldQtyInput,
                            onValueChange = { goldQtyInput = it },
                            label = { Text(if (language == AppLanguage.BN) "পরিমাণ (যেমন: 2.5)" else "Quantity (e.g. 2.5)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("savings_gold_qty_input")
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(GoldUnit.VORI, GoldUnit.ANA, GoldUnit.GRAM).forEach { unit ->
                                FilterChip(
                                    selected = goldUnit == unit,
                                    onClick = { goldUnit = unit },
                                    label = { Text(if (language == AppLanguage.BN) unit.labelBn else unit.labelEn) }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = interestRateNote,
                onValueChange = { interestRateNote = it },
                label = { Text(if (language == AppLanguage.BN) "মুনাফা হার / মেয়াদ (যেমন: 8.5% / ৫ বছর)" else "Interest / Maturity Note (e.g. 8.5% p.a.)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.note) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("savings_note_input")
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavingsAdjustDialog(
    account: SavingsAccount,
    isDeposit: Boolean,
    language: AppLanguage,
    currency: CurrencyCode,
    onConfirm: (Double, PaymentChannel, String, Double?) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    var amountInput by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(PaymentChannel.BANK) }
    var note by remember { mutableStateOf("") }
    var goldQtyInput by remember {
        mutableStateOf(if (account.goldQuantity > 0.0) formatGoldQty(account.goldQuantity) else "")
    }
    val parsedAmt = amountInput.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isDeposit) "${strings.depositLabel}: ${account.title}" else "${strings.withdrawLabel}: ${account.title}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("${strings.amount} (${currency.symbol} ${currency.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                QuickAmountStrip(currency = currency, currentInput = amountInput, onAmountChange = { amountInput = it })
                if (account.categoryEnum() == SavingsCategory.GOLD || account.goldQuantity > 0.0) {
                    OutlinedTextField(
                        value = goldQtyInput,
                        onValueChange = { goldQtyInput = it },
                        label = {
                            val unitLbl = if (language == AppLanguage.BN) account.goldUnitEnum().labelBn else account.goldUnitEnum().labelEn
                            Text(if (language == AppLanguage.BN) "নতুন মোট স্বর্ণ ($unitLbl)" else "Updated Total Gold ($unitLbl)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = channel == ch,
                            onClick = { channel = ch },
                            label = { Text(if (language == AppLanguage.BN) ch.labelBn else ch.labelEn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.note) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val deltaBdt = CurrencyFormatter.toBdt(parsedAmt, currency)
                    val newGold = goldQtyInput.toDoubleOrNull()
                    if (deltaBdt > 0.0 || newGold != null) {
                        onConfirm(deltaBdt, channel, note, newGold)
                    }
                },
                enabled = parsedAmt > 0.0 || (goldQtyInput.toDoubleOrNull() != null && goldQtyInput.toDoubleOrNull() != account.goldQuantity)
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

private fun savingsCategoryVisuals(cat: SavingsCategory, incomeColor: Color): Pair<ImageVector, Color> = when (cat) {
    SavingsCategory.BANK -> Icons.Default.AccountBalance to Color(0xFF1D4ED8)
    SavingsCategory.DPS_FDR -> Icons.Default.Savings to incomeColor
    SavingsCategory.GOLD -> Icons.Default.Diamond to Color(0xFFD97706)
    SavingsCategory.MFS -> Icons.Default.PhoneAndroid to Color(0xFFBE185D)
    SavingsCategory.CASH -> Icons.Default.Payments to Color(0xFF0F766E)
    SavingsCategory.INVESTMENT -> Icons.Default.RealEstateAgent to Color(0xFF6D28D9)
    SavingsCategory.OTHER -> Icons.Default.Savings to Color(0xFF475569)
}

private fun formatGoldQty(qty: Double): String {
    val str = String.format(Locale.US, "%.2f", qty)
    return str.trimEnd('0').trimEnd('.')
}
