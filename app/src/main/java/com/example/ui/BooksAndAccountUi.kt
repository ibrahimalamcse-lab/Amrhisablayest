package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccountBook
import com.example.model.AccountDeltaType
import com.example.model.AccountHistoryEntry
import com.example.model.AppLanguage
import com.example.model.BookEntry
import com.example.model.BookEntryType
import com.example.model.BookType
import com.example.model.CurrencyCode
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.ShopEntry
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.util.AppStrings
import com.example.util.ContactPickerHelper
import com.example.util.CurrencyFormatter
import java.util.Locale
import java.util.UUID

sealed interface HisabDetailTarget {
    data class Shop(val shopId: String) : HisabDetailTarget
    data class Loan(val loanId: String) : HisabDetailTarget
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountHisabDetailSheet(
    target: HisabDetailTarget,
    language: AppLanguage,
    currency: CurrencyCode,
    shopEntries: List<ShopEntry>,
    loans: List<LoanRecord>,
    onEditShop: (ShopEntry) -> Unit,
    onAddMoreShopDue: (ShopEntry, Double, PaymentChannel, String) -> Unit,
    onPayShopPartial: (ShopEntry, Double, PaymentChannel, String) -> Unit,
    onSettleShopFull: (ShopEntry) -> Unit,
    onReopenShop: (ShopEntry) -> Unit,
    onTagadaShop: (ShopEntry) -> Unit,
    onEditLoan: (LoanRecord) -> Unit,
    onAddMoreLoanDue: (LoanRecord, Double, PaymentChannel, String) -> Unit,
    onPayLoanPartial: (LoanRecord, Double, PaymentChannel, String) -> Unit,
    onSettleLoanFull: (LoanRecord) -> Unit,
    onReopenLoan: (LoanRecord) -> Unit,
    onTagadaLoan: (LoanRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val liveShop = if (target is HisabDetailTarget.Shop) shopEntries.firstOrNull { it.id == target.shopId } else null
    val liveLoan = if (target is HisabDetailTarget.Loan) loans.firstOrNull { it.id == target.loanId } else null

    if (liveShop == null && liveLoan == null) {
        onDismiss()
        return
    }

    val titleName = liveShop?.customerName ?: liveLoan?.personName.orEmpty()
    val phone = liveShop?.customerPhone ?: liveLoan?.personPhone
    val subtitle = if (liveShop != null) {
        val typeLbl = if (language == AppLanguage.BN) liveShop.entryTypeEnum().labelBn else liveShop.entryTypeEnum().labelEn
        "$typeLbl • ${liveShop.channelEnum().name}"
    } else {
        val dirLbl = if (language == AppLanguage.BN) liveLoan!!.directionEnum().labelBn else liveLoan!!.directionEnum().labelEn
        "$dirLbl • ${liveLoan.channelEnum().name}"
    }
    val totalBdt = liveShop?.amountBdt ?: liveLoan?.amountBdt ?: 0.0
    val paidBdt = liveShop?.paidAmountBdt ?: liveLoan?.paidAmountBdt ?: 0.0
    val remainingBdt = liveShop?.remainingBdt() ?: liveLoan?.remainingBdt() ?: 0.0
    val settled = liveShop?.settled ?: liveLoan?.settled ?: false
    val summaryNote = liveShop?.itemSummary ?: liveLoan?.note.orEmpty()
    val history = (liveShop?.history ?: liveLoan?.history.orEmpty()).sortedByDescending { it.timeMillis }

    var showAddDueDialog by remember { mutableStateOf(false) }
    var showPayDialog by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            titleName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (settled) incomeColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = if (settled) strings.settled else strings.active,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (settled) incomeColor else MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    if (!phone.isNullOrBlank()) {
                        Text(phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(
                    onClick = {
                        onDismiss()
                        if (liveShop != null) onEditShop(liveShop) else if (liveLoan != null) onEditLoan(liveLoan)
                    },
                    modifier = Modifier.size(48.dp).testTag("hisab_edit_info_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit)
                }
            }

            if (summaryNote.isNotBlank()) {
                Text(summaryNote, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Running Hisab Summary Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (language == AppLanguage.BN) "মোট হিসাব" else "Total Account",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                CurrencyFormatter.format(totalBdt, currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (language == AppLanguage.BN) "জমা / পরিশোধ" else "Paid",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                CurrencyFormatter.format(paidBdt, currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = incomeColor
                            )
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                if (language == AppLanguage.BN) "বাকি / অবশিষ্ট" else "Remaining",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                CurrencyFormatter.format(remainingBdt, currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (remainingBdt > 0.0) expenseColor else incomeColor
                            )
                        }
                    }
                    val fraction = if (totalBdt > 0.0) (paidBdt / totalBdt).toFloat().coerceIn(0f, 1f) else 1f
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = incomeColor,
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            // Continuous Account Maintenance Actions
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { showAddDueDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("hisab_add_more_due_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addMoreDue, maxLines = 1)
                }

                if (!settled && remainingBdt > 0.0) {
                    OutlinedButton(
                        onClick = { showPayDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hisab_pay_partial_button")
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.payPartial, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            if (liveShop != null) onSettleShopFull(liveShop)
                            else if (liveLoan != null) onSettleLoanFull(liveLoan)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = incomeColor,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hisab_settle_full_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.settleFull, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            if (liveShop != null) onReopenShop(liveShop)
                            else if (liveLoan != null) onReopenLoan(liveLoan)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hisab_reopen_button")
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.reopenAccount, maxLines = 1)
                    }
                }

                if (!settled) {
                    OutlinedButton(
                        onClick = {
                            if (liveShop != null) onTagadaShop(liveShop)
                            else if (liveLoan != null) onTagadaLoan(liveLoan)
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.sendTagada, maxLines = 1)
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Account Activity History Log
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (language == AppLanguage.BN) "হিসাবের ইতিহাস (${history.size})" else "Account Ledger History (${history.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (history.isEmpty()) {
                Text(
                    if (language == AppLanguage.BN) "এখনও কোনো লেনদেন ইতিহাস নেই।" else "No ledger history entries yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                history.forEach { item ->
                    AccountHistoryRow(item = item, language = language, currency = currency)
                }
            }
        }
    }

    if (showAddDueDialog) {
        HisabAmountDialog(
            title = if (language == AppLanguage.BN) "এই হিসাবে আরো বাকি যোগ করুন" else "Add More to Account",
            confirmLabel = strings.addMoreDue,
            language = language,
            currency = currency,
            defaultAmountBdt = 0.0,
            defaultChannel = liveShop?.channelEnum() ?: liveLoan?.channelEnum() ?: PaymentChannel.CASH,
            noteLabel = if (language == AppLanguage.BN) "পণ্য বা বিবরণ (ঐচ্ছিক)" else "Item or reason (optional)",
            onConfirm = { amtBdt, ch, note ->
                if (liveShop != null) onAddMoreShopDue(liveShop, amtBdt, ch, note)
                else if (liveLoan != null) onAddMoreLoanDue(liveLoan, amtBdt, ch, note)
                showAddDueDialog = false
            },
            onDismiss = { showAddDueDialog = false }
        )
    }

    if (showPayDialog) {
        HisabAmountDialog(
            title = if (language == AppLanguage.BN) "আংশিক বা সম্পূর্ণ পরিশোধ নিন" else "Record Partial / Payment",
            confirmLabel = strings.payPartial,
            language = language,
            currency = currency,
            defaultAmountBdt = remainingBdt / 2.0,
            defaultChannel = liveShop?.channelEnum() ?: liveLoan?.channelEnum() ?: PaymentChannel.CASH,
            noteLabel = if (language == AppLanguage.BN) "মন্তব্য (ঐচ্ছিক)" else "Payment note (optional)",
            onConfirm = { amtBdt, ch, note ->
                if (liveShop != null) onPayShopPartial(liveShop, amtBdt, ch, note)
                else if (liveLoan != null) onPayLoanPartial(liveLoan, amtBdt, ch, note)
                showPayDialog = false
            },
            onDismiss = { showPayDialog = false }
        )
    }
}

@Composable
fun AccountHistoryRow(
    item: AccountHistoryEntry,
    language: AppLanguage,
    currency: CurrencyCode
) {
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val dt = item.deltaTypeEnum()
    val accent = when (dt) {
        AccountDeltaType.PAYMENT, AccountDeltaType.DEPOSIT -> incomeColor
        AccountDeltaType.DUE_ADDED, AccountDeltaType.WITHDRAWAL -> expenseColor
        AccountDeltaType.INITIAL, AccountDeltaType.REOPENED, AccountDeltaType.EDITED -> MaterialTheme.colorScheme.primary
    }
    val label = if (language == AppLanguage.BN) dt.labelBn else dt.labelEn

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = if (item.note.isNotBlank()) "$label • ${item.note}" else label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.channelEnum().name} • ${CurrencyFormatter.formatDateTime(item.timeMillis, language)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.amountBdt > 0.0) {
                val sign = when (dt) {
                    AccountDeltaType.PAYMENT, AccountDeltaType.DEPOSIT -> "+"
                    AccountDeltaType.WITHDRAWAL -> "-"
                    else -> ""
                }
                Text(
                    text = "$sign${CurrencyFormatter.format(item.amountBdt, currency)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HisabAmountDialog(
    title: String,
    confirmLabel: String,
    language: AppLanguage,
    currency: CurrencyCode,
    defaultAmountBdt: Double,
    defaultChannel: PaymentChannel,
    noteLabel: String,
    onConfirm: (Double, PaymentChannel, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    var amountInput by remember {
        mutableStateOf(
            if (defaultAmountBdt > 0.0) String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(defaultAmountBdt, currency)) else ""
        )
    }
    var channel by remember { mutableStateOf(defaultChannel) }
    var note by remember { mutableStateOf("") }
    val parsedAmt = amountInput.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("${strings.amount} (${currency.symbol} ${currency.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("hisab_dialog_amount_input")
                )
                QuickAmountStrip(currency = currency, currentInput = amountInput, onAmountChange = { amountInput = it })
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
                    label = { Text(noteLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("hisab_dialog_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedAmt > 0.0) {
                        onConfirm(CurrencyFormatter.toBdt(parsedAmt, currency), channel, note)
                    }
                },
                enabled = parsedAmt > 0.0,
                modifier = Modifier.testTag("hisab_dialog_confirm_button")
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountBookEditorDialog(
    language: AppLanguage,
    existing: AccountBook? = null,
    onSave: (AccountBook) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var bookType by remember { mutableStateOf(existing?.bookTypeEnum() ?: BookType.BUSINESS) }
    var description by remember { mutableStateOf(existing?.description ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) strings.createBook else "${strings.edit}: ${existing.name}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = {
                        Text(if (language == AppLanguage.BN) "বই বা ব্যবসার নাম (যেমন: মুদি দোকান)" else "Book / Business Name")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("book_name_input")
                )
                Text(
                    if (language == AppLanguage.BN) "বইয়ের ধরন" else "Book Type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BookType.entries.forEach { bt ->
                        FilterChip(
                            selected = bookType == bt,
                            onClick = { bookType = bt },
                            label = { Text(if (language == AppLanguage.BN) bt.labelBn else bt.labelEn, maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(if (language == AppLanguage.BN) "বিবরণ (ঐচ্ছিক)" else "Description (Optional)") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("book_desc_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        val base = existing ?: AccountBook()
                        onSave(
                            base.copy(
                                name = name.trim(),
                                bookType = bookType.name,
                                description = description.trim()
                            )
                        )
                        onDismiss()
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_book_confirm")
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookEntryEditorSheet(
    language: AppLanguage,
    currency: CurrencyCode,
    book: AccountBook,
    existing: BookEntry? = null,
    onSave: (BookEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    var entryType by remember { mutableStateOf(existing?.entryTypeEnum() ?: BookEntryType.CASH_IN) }
    var titleOrPerson by remember { mutableStateOf(existing?.titleOrPerson ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var amountInput by remember {
        mutableStateOf(
            if (existing != null) String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(existing.amountBdt, currency)) else ""
        )
    }
    var channel by remember { mutableStateOf(existing?.channelEnum() ?: PaymentChannel.CASH) }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    val contactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            ContactPickerHelper.extractContact(context, result.data?.data)?.let { picked ->
                titleOrPerson = picked.name
                phone = picked.phone.orEmpty()
            }
        }
    }

    val parsedAmt = amountInput.toDoubleOrNull() ?: 0.0
    val submit: () -> Unit = {
        if (titleOrPerson.isNotBlank() && parsedAmt > 0.0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val amtBdt = CurrencyFormatter.toBdt(parsedAmt, currency)
            val isDue = entryType == BookEntryType.DUE_GIVEN
            val base = existing ?: BookEntry(bookId = book.id)
            val updatedHistory = if (existing != null) {
                existing.history + AccountHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    deltaType = AccountDeltaType.EDITED.name,
                    amountBdt = amtBdt,
                    channel = channel.name,
                    note = note.trim().ifBlank { "Updated entry" },
                    timeMillis = System.currentTimeMillis()
                )
            } else {
                base.history
            }
            val updatedPaid = if (isDue) base.paidAmountBdt.coerceAtMost(amtBdt) else amtBdt
            val nowSettled = if (isDue) updatedPaid >= amtBdt - 0.01 else true
            onSave(
                base.copy(
                    bookId = book.id,
                    entryType = entryType.name,
                    titleOrPerson = titleOrPerson.trim(),
                    phone = phone.trim().takeIf { it.isNotBlank() },
                    amountBdt = amtBdt,
                    paidAmountBdt = updatedPaid,
                    settled = nowSettled,
                    channel = channel.name,
                    note = note.trim(),
                    history = updatedHistory
                )
            )
            onDismiss()
        }
    }

    FullPageFormScaffold(
        title = if (existing == null) (if (language == AppLanguage.BN) "বইয়ে এন্ট্রি যোগ" else "Add Book Entry") else "${strings.edit}: ${existing.titleOrPerson}",
        subtitle = book.name,
        icon = Icons.Default.MenuBook,
        saveLabel = strings.save,
        saveEnabled = titleOrPerson.isNotBlank() && parsedAmt > 0.0,
        saveTestTag = "save_book_entry_button",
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BookEntryType.entries.forEach { et ->
                    val selected = entryType == et
                    FilterChip(
                        selected = selected,
                        onClick = { entryType = et },
                        label = {
                            Text(
                                if (language == AppLanguage.BN) et.labelBn else et.labelEn,
                                color = when {
                                    !selected -> MaterialTheme.colorScheme.onSurface
                                    et == BookEntryType.CASH_IN || et == BookEntryType.PAYMENT_RECEIVED -> incomeColor
                                    else -> expenseColor
                                }
                            )
                        }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = titleOrPerson,
                    onValueChange = { titleOrPerson = it },
                    label = { Text(if (language == AppLanguage.BN) "ব্যক্তি বা কাজের নাম" else "Customer / Item / Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("book_entry_title_input")
                )
                OutlinedButton(
                    onClick = { contactLauncher.launch(ContactPickerHelper.createPhonePickIntent()) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(54.dp)
                ) {
                    Icon(Icons.Default.Contacts, contentDescription = strings.pickFromContacts, modifier = Modifier.size(20.dp))
                }
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(strings.phoneNumber) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("${strings.amount} (${currency.symbol} ${currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("book_entry_amount_input")
                    )
                    QuickAmountStrip(currency = currency, currentInput = amountInput, onAmountChange = { amountInput = it })
                }
            }

            ChannelSelectorCards(channel = channel, strings = strings, onSelect = { channel = it })

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.note) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("book_entry_note_input")
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    book: AccountBook,
    entries: List<BookEntry>,
    language: AppLanguage,
    currency: CurrencyCode,
    onEditBook: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenPhotoScan: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onSaveEntry: (BookEntry) -> Unit,
    onAddMoreDue: (BookEntry, Double, PaymentChannel, String) -> Unit,
    onPayEntryPartial: (BookEntry, Double, PaymentChannel, String) -> Unit,
    onReopenEntry: (BookEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    var filterType by remember { mutableStateOf<BookEntryType?>(null) }
    var showEntryEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<BookEntry?>(null) }
    var addDueTarget by remember { mutableStateOf<BookEntry?>(null) }
    var payTarget by remember { mutableStateOf<BookEntry?>(null) }
    var pendingDelete by remember { mutableStateOf<BookEntry?>(null) }

    val cashInTotal = remember(entries) {
        entries.filter {
            it.entryTypeEnum() == BookEntryType.CASH_IN || it.entryTypeEnum() == BookEntryType.PAYMENT_RECEIVED
        }.sumOf { it.amountBdt } + entries.filter { it.entryTypeEnum() == BookEntryType.DUE_GIVEN }.sumOf { it.paidAmountBdt }
    }
    val cashOutTotal = remember(entries) {
        entries.filter { it.entryTypeEnum() == BookEntryType.CASH_OUT }.sumOf { it.amountBdt }
    }
    val pendingDueTotal = remember(entries) {
        entries.filter { it.entryTypeEnum() == BookEntryType.DUE_GIVEN && !it.settled }.sumOf { it.remainingDueBdt() }
    }
    val netBalance = cashInTotal - cashOutTotal
    val filteredEntries = remember(entries, filterType) {
        entries.filter { filterType == null || it.entryTypeEnum() == filterType }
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
                            Text(book.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (language == AppLanguage.BN) book.bookTypeEnum().labelBn else book.bookTypeEnum().labelEn,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenCalculator, modifier = Modifier.size(48.dp).testTag("open_calculator_button")) {
                            Icon(Icons.Default.Calculate, contentDescription = strings.calculatorTitle, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onOpenPhotoScan, modifier = Modifier.size(48.dp).testTag("book_scan_button")) {
                            Icon(Icons.Default.DocumentScanner, contentDescription = strings.scanPhotoAction, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onOpenVoice, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Mic, contentDescription = strings.voiceCommand, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onEditBook, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = strings.edit)
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingEntry = null
                        showEntryEditor = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("book_detail_add_entry_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Entry")
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (book.description.isNotBlank()) {
                                Text(book.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (language == AppLanguage.BN) "মোট জমা" else "Cash In", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(CurrencyFormatter.format(cashInTotal, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = incomeColor)
                                }
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (language == AppLanguage.BN) "মোট খরচ" else "Cash Out", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(CurrencyFormatter.format(cashOutTotal, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = expenseColor)
                                }
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(if (language == AppLanguage.BN) "বাকি পাওনা" else "Pending Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(CurrencyFormatter.format(pendingDueTotal, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(if (language == AppLanguage.BN) "নিট ব্যালেন্স" else "Net Cash Balance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    CurrencyFormatter.format(netBalance, currency),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (netBalance >= 0) incomeColor else expenseColor
                                )
                            }
                        }
                    }
                }

                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = filterType == null,
                            onClick = { filterType = null },
                            label = { Text(if (language == AppLanguage.BN) "সব" else "All", maxLines = 1) }
                        )
                        BookEntryType.entries.forEach { et ->
                            FilterChip(
                                selected = filterType == et,
                                onClick = { filterType = et },
                                label = { Text(if (language == AppLanguage.BN) et.labelBn else et.labelEn, maxLines = 1) }
                            )
                        }
                    }
                }

                if (filteredEntries.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (language == AppLanguage.BN) "এই বইয়ে এখনও কোনো হিসাব নেই। নিচের + বাটন চাপুন।" else "No entries in this book yet. Tap + to add one.",
                                modifier = Modifier.padding(20.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filteredEntries, key = { it.id }) { entry ->
                        val et = entry.entryTypeEnum()
                        val isIn = et == BookEntryType.CASH_IN || et == BookEntryType.PAYMENT_RECEIVED
                        val accent = if (isIn) incomeColor else expenseColor
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                if (isIn) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(entry.titleOrPerson, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${if (language == AppLanguage.BN) et.labelBn else et.labelEn} • ${entry.channelEnum().name}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = accent
                                            )
                                        }
                                    }
                                    Text(CurrencyFormatter.format(entry.amountBdt, currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
                                }

                                if (entry.note.isNotBlank()) {
                                    Text(entry.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                if (et == BookEntryType.DUE_GIVEN) {
                                    val rem = entry.remainingDueBdt()
                                    Text(
                                        text = if (entry.settled) {
                                            "${strings.settled} • Paid ${CurrencyFormatter.format(entry.paidAmountBdt, currency)}"
                                        } else {
                                            "Paid: ${CurrencyFormatter.format(entry.paidAmountBdt, currency)} • Remaining: ${CurrencyFormatter.format(rem, currency)}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (entry.settled) incomeColor else MaterialTheme.colorScheme.tertiary
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (et == BookEntryType.DUE_GIVEN) {
                                            OutlinedButton(
                                                onClick = { addDueTarget = entry },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(strings.addMoreDue, style = MaterialTheme.typography.labelMedium)
                                            }
                                            if (!entry.settled) {
                                                OutlinedButton(
                                                    onClick = { payTarget = entry },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text(strings.payPartial, style = MaterialTheme.typography.labelMedium)
                                                }
                                                Button(
                                                    onClick = { onPayEntryPartial(entry, entry.remainingDueBdt(), entry.channelEnum(), "Full Settlement") },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text(strings.settleFull, style = MaterialTheme.typography.labelMedium)
                                                }
                                            } else {
                                                OutlinedButton(
                                                    onClick = { onReopenEntry(entry) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(strings.reopenAccount, style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingEntry = entry
                                                showEntryEditor = true
                                            },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { pendingDelete = entry },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (showEntryEditor) {
        BookEntryEditorSheet(
            language = language,
            currency = currency,
            book = book,
            existing = editingEntry,
            onSave = onSaveEntry,
            onDismiss = {
                showEntryEditor = false
                editingEntry = null
            }
        )
    }

    if (addDueTarget != null) {
        val target = addDueTarget!!
        HisabAmountDialog(
            title = if (language == AppLanguage.BN) "বইয়ে আরো বাকি যোগ (${target.titleOrPerson})" else "Add More Due (${target.titleOrPerson})",
            confirmLabel = strings.addMoreDue,
            language = language,
            currency = currency,
            defaultAmountBdt = 0.0,
            defaultChannel = target.channelEnum(),
            noteLabel = if (language == AppLanguage.BN) "পণ্য বা বিবরণ" else "Item or note",
            onConfirm = { amtBdt, ch, note ->
                onAddMoreDue(target, amtBdt, ch, note)
                addDueTarget = null
            },
            onDismiss = { addDueTarget = null }
        )
    }

    if (payTarget != null) {
        val target = payTarget!!
        HisabAmountDialog(
            title = if (language == AppLanguage.BN) "আংশিক বা সম্পূর্ণ আদায় (${target.titleOrPerson})" else "Record Payment (${target.titleOrPerson})",
            confirmLabel = strings.payPartial,
            language = language,
            currency = currency,
            defaultAmountBdt = target.remainingDueBdt() / 2.0,
            defaultChannel = target.channelEnum(),
            noteLabel = if (language == AppLanguage.BN) "মন্তব্য" else "Note",
            onConfirm = { amtBdt, ch, note ->
                onPayEntryPartial(target, amtBdt, ch, note)
                payTarget = null
            },
            onDismiss = { payTarget = null }
        )
    }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = "${target.titleOrPerson} (${CurrencyFormatter.format(target.amountBdt, currency)})",
            onConfirm = {
                onDeleteEntry(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}
