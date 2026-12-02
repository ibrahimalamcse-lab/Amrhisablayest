package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.key
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.VoiceActionTarget
import com.example.model.AppLanguage
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.GoldUnit
import com.example.model.SavedItemPreset
import com.example.model.TxType
import com.example.model.UiState
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import java.util.Locale

enum class QuickAddOption {
    INCOME,
    EXPENSE,
    CATEGORY,
    SAVED_ITEM,
    LOAN,
    SHOP,
    BOOK,
    SAVINGS,
    BUDGET,
    VOICE,
    SCAN_PHOTO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddHubSheet(
    language: AppLanguage,
    onSelect: (QuickAddOption) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.quickAddTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickHubActionCard(
                    title = strings.income,
                    subtitle = if (language == AppLanguage.BN) "আয় যোগ করুন" else "Money in",
                    icon = Icons.Default.ArrowDownward,
                    accent = incomeColor,
                    modifier = Modifier.weight(1f).testTag("hub_income"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.INCOME)
                    }
                )
                QuickHubActionCard(
                    title = strings.expense,
                    subtitle = if (language == AppLanguage.BN) "খরচ যোগ করুন" else "Money out",
                    icon = Icons.Default.ArrowUpward,
                    accent = expenseColor,
                    modifier = Modifier.weight(1f).testTag("hub_expense"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.EXPENSE)
                    }
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickHubActionCard(
                    title = strings.addBudget,
                    subtitle = if (language == AppLanguage.BN) "এক্সেল বাজেট" else "Excel Budget Grid",
                    icon = Icons.Default.ShoppingBag,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).testTag("hub_budget"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.BUDGET)
                    }
                )
                QuickHubActionCard(
                    title = strings.addLoan,
                    subtitle = if (language == AppLanguage.BN) "ঋণ / ধার" else "Borrow / Lend",
                    icon = Icons.Default.AccountBalanceWallet,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).testTag("hub_loan"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.LOAN)
                    }
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickHubActionCard(
                    title = strings.shopTitle,
                    subtitle = if (language == AppLanguage.BN) "দোকান খরচ / বাকি" else "Shop Expense / Due",
                    icon = Icons.Default.Storefront,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f).testTag("hub_shop"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.SHOP)
                    }
                )
                QuickHubActionCard(
                    title = strings.addSavedItem,
                    subtitle = if (language == AppLanguage.BN) "নতুন আইটেম সেভ" else "Preset Products",
                    icon = Icons.Default.BookmarkAdd,
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f).testTag("hub_saved_item"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.SAVED_ITEM)
                    }
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickHubActionCard(
                    title = strings.createBook,
                    subtitle = if (language == AppLanguage.BN) "টালিখাতা ব্যবসা বই" else "Talikhata Business Book",
                    icon = Icons.Default.MenuBook,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).testTag("hub_book"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.BOOK)
                    }
                )
                QuickHubActionCard(
                    title = strings.addSavings,
                    subtitle = if (language == AppLanguage.BN) "ব্যাংক, সোনা, ডিপিএস" else "Bank, Gold, DPS Vault",
                    icon = Icons.Default.Savings,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f).testTag("hub_savings"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.SAVINGS)
                    }
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickHubActionCard(
                    title = strings.categoriesSection,
                    subtitle = if (language == AppLanguage.BN) "যোগ / মুছুন" else "Add / Delete",
                    icon = Icons.Default.Category,
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f).testTag("hub_category"),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.CATEGORY)
                    }
                )
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(QuickAddOption.VOICE)
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f).testTag("hub_voice")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                        Text(
                            strings.voiceCommand,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (language == AppLanguage.BN) "দ্রুত ভয়েস এন্ট্রি" else "Offline Voice",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                }
            }

            QuickHubActionCard(
                title = strings.scanPhotoAction,
                subtitle = strings.scanPhotoSubtitle,
                icon = Icons.Default.DocumentScanner,
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().testTag("hub_scan_photo"),
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(QuickAddOption.SCAN_PHOTO)
                }
            )
        }
    }
}

@Composable
private fun QuickHubActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryManagerSheet(
    language: AppLanguage,
    categories: List<CategoryItem>,
    onAddCategory: (String, TxType) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val strings = AppStrings.get(language)
    var selectedType by remember { mutableStateOf(TxType.EXPENSE) }
    var newName by remember { mutableStateOf("") }
    var pendingDeleteCat by remember { mutableStateOf<CategoryItem?>(null) }
    val filtered = categories.filter { it.txTypeEnum() == selectedType }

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
                    title = { Text(strings.manageCategories, fontWeight = FontWeight.Bold) },
                    actions = {
                        TextButton(onClick = onDismiss) {
                            Text(if (language == AppLanguage.BN) "সম্পন্ন" else "Done", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TxType.entries.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t },
                            label = { Text(if (language == AppLanguage.BN) t.labelBn else t.labelEn) }
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(strings.addCategory) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("category_name_input")
                    )
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onAddCategory(newName.trim(), selectedType)
                                newName = ""
                            }
                        },
                        enabled = newName.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(54.dp).testTag("add_category_confirm")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = strings.addCategory)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                if (language == AppLanguage.BN) "এই ধরনের কোনো ক্যাটাগরি নেই।" else "No categories in this group yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { cat ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    IconButton(
                                        onClick = { pendingDeleteCat = cat },
                                        modifier = Modifier.testTag("delete_category_${cat.name}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = strings.delete,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteCat != null) {
        val target = pendingDeleteCat!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = target.name,
            onConfirm = {
                onDeleteCategory(target.id)
                pendingDeleteCat = null
            },
            onDismiss = { pendingDeleteCat = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavedItemsManagerScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    categories: List<CategoryItem>,
    savedItems: List<SavedItemPreset>,
    onSavePreset: (SavedItemPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val strings = AppStrings.get(language)
    val availableCats = remember(categories, language) {
        val list = categories.map { it.name }.ifEmpty { AppStrings.defaultCategories(language) }
        list.distinctBy { it.lowercase() }
    }

    var editingId by remember { mutableStateOf("") }
    var itemName by remember { mutableStateOf("") }
    var itemCategory by remember(availableCats) { mutableStateOf(availableCats.firstOrNull() ?: "Grocery") }
    var itemPriceInput by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<SavedItemPreset?>(null) }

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
                    title = { Text(strings.manageSavedItems, fontWeight = FontWeight.Bold) },
                    actions = {
                        TextButton(onClick = onDismiss) {
                            Text(if (language == AppLanguage.BN) "সম্পন্ন" else "Done", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (editingId.isBlank()) strings.addSavedItem else "${strings.edit}: $itemName",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = itemName,
                            onValueChange = { itemName = it },
                            label = { Text(strings.itemName) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("settings_new_item_name")
                        )
                        OutlinedTextField(
                            value = itemPriceInput,
                            onValueChange = { itemPriceInput = it },
                            label = { Text("${strings.approxPrice} (${currency.symbol} ${currency.code})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("settings_new_item_price")
                        )
                        Text(strings.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            availableCats.forEach { cat ->
                                FilterChip(
                                    selected = itemCategory.equals(cat, ignoreCase = true),
                                    onClick = { itemCategory = cat },
                                    label = { Text(cat, maxLines = 1) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (editingId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        editingId = ""
                                        itemName = ""
                                        itemPriceInput = ""
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text(strings.cancel)
                                }
                            }
                            Button(
                                onClick = {
                                    if (itemName.isNotBlank()) {
                                        val priceBdt = CurrencyFormatter.toBdt(itemPriceInput.toDoubleOrNull() ?: 0.0, currency)
                                        onSavePreset(
                                            SavedItemPreset(
                                                id = editingId,
                                                name = itemName.trim(),
                                                defaultCategory = itemCategory.ifBlank { "Grocery" },
                                                lastPriceBdt = priceBdt
                                            )
                                        )
                                        editingId = ""
                                        itemName = ""
                                        itemPriceInput = ""
                                    }
                                },
                                enabled = itemName.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1.5f).height(48.dp).testTag("settings_save_item_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.save)
                            }
                        }
                    }
                }

                if (savedItems.isEmpty()) {
                    Text(
                        if (language == AppLanguage.BN) "কোনো সংরক্ষিত আইটেম নেই।" else "No saved item presets yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    savedItems.forEach { preset ->
                        key(preset.id) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(preset.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        val priceStr = if (preset.lastPriceBdt > 0.0) " • ${CurrencyFormatter.format(preset.lastPriceBdt, currency)}" else ""
                                        Text(
                                            "${preset.defaultCategory}$priceStr",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingId = preset.id
                                            itemName = preset.name
                                            itemCategory = preset.defaultCategory
                                            itemPriceInput = if (preset.lastPriceBdt > 0.0) {
                                                String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(preset.lastPriceBdt, currency))
                                            } else ""
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { pendingDelete = preset }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = target.name,
            onConfirm = {
                onDeletePreset(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceCommandSheet(
    language: AppLanguage,
    currency: CurrencyCode,
    voiceState: UiState<VoiceActionTarget>?,
    onAnalyze: (String) -> Unit,
    onConfirmAction: (VoiceActionTarget) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val strings = AppStrings.get(language)
    var voiceLocale by remember { mutableStateOf(if (language == AppLanguage.BN) "bn-BD" else "en-US") }
    var transcript by remember { mutableStateOf("") }
    var micNotice by remember { mutableStateOf<String?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                transcript = spoken
                onAnalyze(spoken)
            }
        }
    }

    val launchSpeech = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceLocale)
            putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceHint)
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            micNotice = if (language == AppLanguage.BN) {
                "ডিভাইস ভয়েস টাইপিং চালু করা যায়নি — নিচে লিখে কমান্ড দিন।"
            } else {
                "Voice input unavailable — type your command below instead."
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchSpeech() else {
            micNotice = "Microphone permission denied. Type your command below."
        }
    }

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
                            Text(strings.voiceCommand, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (language == AppLanguage.BN) "অফলাইন বাংলা ও ইংরেজি ভয়েস কমান্ড" else "Instant offline Bangla & English parser",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = voiceLocale == "bn-BD",
                        onClick = { voiceLocale = "bn-BD" },
                        label = { Text("বাংলা ভয়েস") }
                    )
                    FilterChip(
                        selected = voiceLocale == "en-US",
                        onClick = { voiceLocale = "en-US" },
                        label = { Text("English Voice") }
                    )
                }

                Button(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) launchSpeech() else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start_voice_mic_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (voiceLocale == "bn-BD") "মাইক্রোফোনে বলুন (বাংলা)" else "Tap & Speak Command")
                }

                if (micNotice != null) {
                    Text(micNotice!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                OutlinedTextField(
                    value = transcript,
                    onValueChange = { transcript = it },
                    label = { Text(if (language == AppLanguage.BN) "ভয়েস বা টেক্সট কমান্ড" else "Voice / Typed Command") },
                    placeholder = { Text(strings.voiceHint) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("voice_transcript_input")
                )

                OutlinedButton(
                    onClick = { if (transcript.isNotBlank()) onAnalyze(transcript) },
                    enabled = transcript.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("analyze_voice_button")
                ) {
                    Text(if (language == AppLanguage.BN) "কমান্ড যাচাই করুন" else "Preview Entry")
                }

                when (voiceState) {
                    is UiState.Error -> {
                        Text(voiceState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    is UiState.Success -> {
                        val action = voiceState.data
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                when (action) {
                                    is VoiceActionTarget.TransactionAction -> {
                                        Text("${action.txType.labelEn} • ${action.channel.labelEn}", fontWeight = FontWeight.Bold)
                                        Text("${action.category}: ${CurrencyFormatter.format(action.amountBdt, currency)}")
                                        Text(action.note, style = MaterialTheme.typography.bodySmall)
                                    }
                                    is VoiceActionTarget.BudgetAction -> {
                                        Text("Budget: ${action.title} (${action.budgetType.labelEn})", fontWeight = FontWeight.Bold)
                                        action.items.forEach { item ->
                                            val qtyLabel = if (item.quantity.isNotBlank()) " (${item.quantity})" else ""
                                            Text("• ${item.name}$qtyLabel ~ ${CurrencyFormatter.format(item.approxPriceBdt, currency)}")
                                        }
                                    }
                                    is VoiceActionTarget.LoanAction -> {
                                        Text("${action.direction.labelEn}: ${action.personName}", fontWeight = FontWeight.Bold)
                                        Text("Amount: ${CurrencyFormatter.format(action.amountBdt, currency)} (${action.channel.labelEn})")
                                        Text("Due in ${action.dueDaysFromNow} days", style = MaterialTheme.typography.bodySmall)
                                    }
                                    is VoiceActionTarget.ShopAction -> {
                                        Text("Shop ${action.entryType.labelEn}: ${action.customerName}", fontWeight = FontWeight.Bold)
                                        Text("${action.itemSummary} • ${CurrencyFormatter.format(action.amountBdt, currency)}")
                                    }
                                    is VoiceActionTarget.BookEntryAction -> {
                                        Text("Book ${action.entryType.labelEn}: ${action.titleOrPerson}", fontWeight = FontWeight.Bold)
                                        Text("${CurrencyFormatter.format(action.amountBdt, currency)} (${action.channel.labelEn})")
                                        if (action.note.isNotBlank()) {
                                            Text(action.note, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    is VoiceActionTarget.SavingsAction -> {
                                        Text("Savings (${action.category.labelEn}): ${action.title}", fontWeight = FontWeight.Bold)
                                        val goldStr = if (action.goldQuantity > 0.0 && action.goldUnit != GoldUnit.NONE) {
                                            " • ${action.goldQuantity} ${action.goldUnit.labelEn}"
                                        } else ""
                                        Text("${CurrencyFormatter.format(action.balanceBdt, currency)}$goldStr")
                                        if (action.note.isNotBlank()) {
                                            Text(action.note, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { onConfirmAction(action) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_voice_action_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.save)
                        }
                    }
                    else -> {}
                }
            }
        }
    }
}

@Composable
fun BiometricLockOverlay(
    language: AppLanguage,
    errorText: String?,
    onUnlockClick: () -> Unit
) {
    val strings = AppStrings.get(language)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = strings.unlockApp,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
            Button(
                onClick = onUnlockClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("biometric_unlock_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.unlockWithBiometric)
            }
        }
    }
}
