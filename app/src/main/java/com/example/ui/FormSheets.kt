package com.example.ui

import android.app.Activity
import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CategoryItem
import com.example.model.CurrencyCode
import com.example.model.FinanceTransaction
import com.example.model.LoanDirection
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.model.TxType
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.util.AppStrings
import com.example.util.ContactPickerHelper
import com.example.util.CurrencyFormatter
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FullPageFormScaffold(
    title: String,
    subtitle: String,
    icon: ImageVector,
    saveLabel: String,
    saveEnabled: Boolean,
    saveTestTag: String? = null,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    BackHandler { onDismiss() }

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
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.titleMedium,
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
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.7f).height(52.dp)
                        ) {
                            Text("✕")
                        }
                        Button(
                            onClick = onSave,
                            enabled = saveEnabled,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(2f)
                                .height(52.dp)
                                .then(if (saveTestTag != null) Modifier.testTag(saveTestTag) else Modifier)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(saveLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            },
            content = content
        )
    }
}

@Composable
internal fun QuickAmountStrip(
    currency: CurrencyCode,
    currentInput: String,
    onAmountChange: (String) -> Unit
) {
    val increments = listOf(50, 100, 500, 1000, 5000)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        increments.forEach { addVal ->
            AssistChip(
                onClick = {
                    val cur = currentInput.toDoubleOrNull() ?: 0.0
                    val next = cur + addVal
                    onAmountChange(String.format(Locale.US, "%.0f", next))
                },
                label = { Text("+${currency.symbol}$addVal", fontWeight = FontWeight.SemiBold) }
            )
        }
        if (currentInput.isNotBlank()) {
            AssistChip(
                onClick = { onAmountChange("") },
                label = { Text("Clear") }
            )
        }
    }
}

@Composable
internal fun ChannelSelectorCards(
    channel: PaymentChannel,
    strings: com.example.util.LocalizedStrings,
    onSelect: (PaymentChannel) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PaymentChannel.entries.forEach { ch ->
            val selected = channel == ch
            val icon = when (ch) {
                PaymentChannel.CASH -> Icons.Default.Payments
                PaymentChannel.BANK -> Icons.Default.AccountBalance
                PaymentChannel.MFS -> Icons.Default.PhoneAndroid
            }
            val label = when (ch) {
                PaymentChannel.CASH -> strings.cash
                PaymentChannel.BANK -> strings.bank
                PaymentChannel.MFS -> strings.mfs
            }
            Surface(
                onClick = { onSelect(ch) },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (selected) 1.5.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorSheet(
    language: AppLanguage,
    currency: CurrencyCode,
    categories: List<CategoryItem>,
    initialType: TxType = TxType.EXPENSE,
    onManageCategories: () -> Unit,
    onSave: (FinanceTransaction) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    var txType by remember { mutableStateOf(initialType) }
    var channel by remember { mutableStateOf(PaymentChannel.CASH) }
    var amountInput by remember { mutableStateOf("") }
    val matchingCats = remember(categories, txType) {
        val list = categories.filter { it.txTypeEnum() == txType }.map { it.name }
        list.ifEmpty { AppStrings.defaultCategories(language) }
    }
    var category by remember(txType, matchingCats) { mutableStateOf(matchingCats.first()) }
    var accountLabel by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var txTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val parsedAmt = amountInput.toDoubleOrNull() ?: 0.0
    val activeAccent = if (txType == TxType.INCOME) incomeColor else expenseColor

    val submit: () -> Unit = {
        if (parsedAmt > 0.0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onSave(
                FinanceTransaction(
                    type = txType.name,
                    amountBdt = CurrencyFormatter.toBdt(parsedAmt, currency),
                    category = category.ifBlank { "General" },
                    channel = channel.name,
                    accountLabel = accountLabel.takeIf { it.isNotBlank() },
                    note = note,
                    txTimeMillis = txTimeMillis
                )
            )
            onDismiss()
        }
    }

    FullPageFormScaffold(
        title = strings.addTransaction,
        subtitle = if (language == AppLanguage.BN) "আয় বা ব্যয়ের হিসাব যোগ করুন" else "Record income or expense",
        icon = Icons.Default.Payments,
        saveLabel = strings.save,
        saveEnabled = parsedAmt > 0.0,
        saveTestTag = "save_tx_button",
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
            // Interactive Type Switch Cards
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TxType.entries.forEach { t ->
                    val selected = txType == t
                    val tColor = if (t == TxType.INCOME) incomeColor else expenseColor
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            txType = t
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) tColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) tColor else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                if (t == TxType.INCOME) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                contentDescription = null,
                                tint = tColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (language == AppLanguage.BN) t.labelBn else t.labelEn,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) tColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Live Amount Hero Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = CurrencyFormatter.formatRaw(parsedAmt, currency),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = activeAccent
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("${strings.amount} (${currency.symbol} ${currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                    )
                    QuickAmountStrip(
                        currency = currency,
                        currentInput = amountInput,
                        onAmountChange = { amountInput = it }
                    )
                }
            }

            // Channel cards
            Text(strings.channel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            ChannelSelectorCards(channel = channel, strings = strings, onSelect = { channel = it })

            if (channel != PaymentChannel.CASH) {
                OutlinedTextField(
                    value = accountLabel,
                    onValueChange = { accountLabel = it },
                    label = { Text(if (channel == PaymentChannel.MFS) "bKash / Nagad / Rocket" else "Bank Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Category section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.category, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = onManageCategories) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.manageCategories, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        matchingCats.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat, maxLines = 1) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(strings.category) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Interactive Date Picker Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = txTimeMillis }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(y, m, d)
                                txTimeMillis = cal.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(CurrencyFormatter.formatDate(txTimeMillis, language), maxLines = 1)
                }
                FilterChip(
                    selected = false,
                    onClick = { txTimeMillis = System.currentTimeMillis() },
                    label = { Text(if (language == AppLanguage.BN) "আজ" else "Today") }
                )
                FilterChip(
                    selected = false,
                    onClick = { txTimeMillis = System.currentTimeMillis() - 86_400_000L },
                    label = { Text(if (language == AppLanguage.BN) "গতকাল" else "Yesterday") }
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.note) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("tx_note_input")
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoanEditorSheet(
    language: AppLanguage,
    currency: CurrencyCode,
    existing: LoanRecord? = null,
    onSave: (LoanRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    var direction by remember { mutableStateOf(existing?.directionEnum() ?: LoanDirection.LENT) }
    var personName by remember { mutableStateOf(existing?.personName ?: "") }
    var personPhone by remember { mutableStateOf(existing?.personPhone ?: "") }
    var amountInput by remember {
        mutableStateOf(
            if (existing != null) String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(existing.amountBdt, currency)) else ""
        )
    }
    var channel by remember { mutableStateOf(existing?.channelEnum() ?: PaymentChannel.CASH) }
    var dueTimeMillis by remember {
        mutableLongStateOf(existing?.dueTimeMillis ?: (System.currentTimeMillis() + 7L * 86_400_000L))
    }
    var dueDays by remember { mutableIntStateOf(7) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var reminderMinutes by remember { mutableIntStateOf((existing?.reminderMinutesBefore ?: 60L).toInt()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    val contactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            ContactPickerHelper.extractContact(context, result.data?.data)?.let { picked ->
                personName = picked.name
                personPhone = picked.phone.orEmpty()
            }
        }
    }

    val parsedAmt = amountInput.toDoubleOrNull() ?: 0.0
    val submit: () -> Unit = {
        if (personName.isNotBlank() && parsedAmt > 0.0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val amtBdt = CurrencyFormatter.toBdt(parsedAmt, currency)
            val base = existing ?: LoanRecord()
            val updatedHistory = if (existing != null) {
                existing.history + com.example.model.AccountHistoryEntry(
                    id = java.util.UUID.randomUUID().toString(),
                    deltaType = com.example.model.AccountDeltaType.EDITED.name,
                    amountBdt = amtBdt,
                    channel = channel.name,
                    note = note.trim().ifBlank { "Updated record" },
                    timeMillis = System.currentTimeMillis()
                )
            } else {
                base.history
            }
            val nowSettled = if (existing != null) base.paidAmountBdt >= amtBdt - 0.01 else false
            onSave(
                base.copy(
                    direction = direction.name,
                    personName = personName.trim(),
                    personPhone = personPhone.trim().takeIf { it.isNotBlank() },
                    amountBdt = amtBdt,
                    paidAmountBdt = base.paidAmountBdt.coerceAtMost(amtBdt),
                    channel = channel.name,
                    settled = nowSettled,
                    dueTimeMillis = dueTimeMillis,
                    reminderMinutesBefore = reminderMinutes.toLong(),
                    reminderEnabled = if (nowSettled) false else reminderEnabled,
                    note = note,
                    history = updatedHistory
                )
            )
            onDismiss()
        }
    }

    FullPageFormScaffold(
        title = strings.addLoan,
        subtitle = if (language == AppLanguage.BN) "ব্যক্তিগত ধার বা পাওনা হিসাব" else "Personal borrowing or lending",
        icon = Icons.Default.AccountBalanceWallet,
        saveLabel = strings.save,
        saveEnabled = personName.isNotBlank() && parsedAmt > 0.0,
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
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LoanDirection.entries.forEach { dir ->
                    val selected = direction == dir
                    val dColor = if (dir == LoanDirection.LENT) incomeColor else expenseColor
                    Surface(
                        onClick = { direction = dir },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) dColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) dColor else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (language == AppLanguage.BN) dir.labelBn else dir.labelEn,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) dColor else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text(strings.personName) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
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
                value = personPhone,
                onValueChange = { personPhone = it },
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    QuickAmountStrip(currency = currency, currentInput = amountInput, onAmountChange = { amountInput = it })
                }
            }

            ChannelSelectorCards(channel = channel, strings = strings, onSelect = { channel = it })

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (language == AppLanguage.BN) "পরিশোধের তারিখ: ${CurrencyFormatter.formatDate(dueTimeMillis, language)}"
                            else "Due Date: ${CurrencyFormatter.formatDate(dueTimeMillis, language)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = dueTimeMillis }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    cal.set(y, m, d)
                                    dueTimeMillis = cal.timeInMillis
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (language == AppLanguage.BN) "তারিখ বাছুন" else "Pick Date")
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 3, 7, 15, 30).forEach { d ->
                            FilterChip(
                                selected = dueDays == d,
                                onClick = {
                                    dueDays = d
                                    dueTimeMillis = System.currentTimeMillis() + d * 86_400_000L
                                },
                                label = { Text("${d}d") }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.reminderBeforeDue)
                        Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                    }

                    if (reminderEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30 to "30m", 60 to "1h", 1440 to "1d").forEach { (mins, lbl) ->
                                FilterChip(selected = reminderMinutes == mins, onClick = { reminderMinutes = mins }, label = { Text(lbl) })
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.note) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("loan_note_input")
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShopEditorSheet(
    language: AppLanguage,
    currency: CurrencyCode,
    existing: ShopEntry? = null,
    defaultEntryType: ShopEntryType = ShopEntryType.CASH_BUY,
    onSave: (ShopEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current

    var entryType by remember { mutableStateOf(existing?.entryTypeEnum() ?: defaultEntryType) }
    var customerName by remember { mutableStateOf(existing?.customerName ?: "") }
    var customerPhone by remember { mutableStateOf(existing?.customerPhone ?: "") }
    var itemSummary by remember { mutableStateOf(existing?.itemSummary ?: "") }
    var amountInput by remember {
        mutableStateOf(
            if (existing != null) String.format(Locale.US, "%.0f", CurrencyFormatter.fromBdt(existing.amountBdt, currency)) else ""
        )
    }
    var channel by remember { mutableStateOf(existing?.channelEnum() ?: PaymentChannel.CASH) }
    var dueTimeMillis by remember {
        mutableLongStateOf(existing?.dueTimeMillis ?: (System.currentTimeMillis() + 3L * 86_400_000L))
    }
    var dueDays by remember { mutableIntStateOf(3) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var reminderMinutes by remember { mutableIntStateOf((existing?.reminderMinutesBefore ?: 60L).toInt()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    val contactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            ContactPickerHelper.extractContact(context, result.data?.data)?.let { picked ->
                customerName = picked.name
                customerPhone = picked.phone.orEmpty()
            }
        }
    }

    val parsedAmt = amountInput.toDoubleOrNull() ?: 0.0
    val submit: () -> Unit = {
        if (customerName.isNotBlank() && parsedAmt > 0.0) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val amtBdt = CurrencyFormatter.toBdt(parsedAmt, currency)
            val isDue = entryType == ShopEntryType.DUE
            val base = existing ?: ShopEntry()
            val updatedHistory = if (existing != null) {
                existing.history + com.example.model.AccountHistoryEntry(
                    id = java.util.UUID.randomUUID().toString(),
                    deltaType = com.example.model.AccountDeltaType.EDITED.name,
                    amountBdt = amtBdt,
                    channel = channel.name,
                    note = itemSummary.trim().ifBlank { note.trim().ifBlank { "Updated account" } },
                    timeMillis = System.currentTimeMillis()
                )
            } else {
                base.history
            }
            val updatedPaid = if (isDue) base.paidAmountBdt.coerceAtMost(amtBdt) else amtBdt
            val nowSettled = if (isDue) updatedPaid >= amtBdt - 0.01 else true
            onSave(
                base.copy(
                    entryType = entryType.name,
                    customerName = customerName.trim(),
                    customerPhone = customerPhone.trim().takeIf { it.isNotBlank() },
                    itemSummary = itemSummary.trim(),
                    amountBdt = amtBdt,
                    paidAmountBdt = updatedPaid,
                    channel = channel.name,
                    settled = nowSettled,
                    dueTimeMillis = dueTimeMillis,
                    reminderMinutesBefore = reminderMinutes.toLong(),
                    reminderEnabled = isDue && reminderEnabled && !nowSettled,
                    note = note,
                    history = updatedHistory
                )
            )
            onDismiss()
        }
    }

    FullPageFormScaffold(
        title = strings.addShopEntry,
        subtitle = if (language == AppLanguage.BN) "দোকানের খরচ, নগদ বিক্রি বা বাকি" else "Shop expense, cash sale or due",
        icon = Icons.Default.Storefront,
        saveLabel = strings.save,
        saveEnabled = customerName.isNotBlank() && parsedAmt > 0.0,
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShopEntryType.entries.forEach { et ->
                    FilterChip(
                        selected = entryType == et,
                        onClick = { entryType = et },
                        label = { Text(if (language == AppLanguage.BN) et.labelBn else et.labelEn) }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = {
                        Text(
                            if (entryType == ShopEntryType.CASH_BUY) {
                                if (language == AppLanguage.BN) "সরবরাহকারী / দোকানের নাম" else "Vendor / Expense Title"
                            } else strings.personName
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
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
                value = customerPhone,
                onValueChange = { customerPhone = it },
                label = { Text(strings.phoneNumber) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = itemSummary,
                onValueChange = { itemSummary = it },
                label = { Text(if (language == AppLanguage.BN) "পণ্য বা খরচের বিবরণ" else "Items / Expense Description") },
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
                        modifier = Modifier.fillMaxWidth()
                    )
                    QuickAmountStrip(currency = currency, currentInput = amountInput, onAmountChange = { amountInput = it })
                }
            }

            ChannelSelectorCards(channel = channel, strings = strings, onSelect = { channel = it })

            if (entryType == ShopEntryType.DUE) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (language == AppLanguage.BN) "বাকি পরিশোধের তারিখ: ${CurrencyFormatter.formatDate(dueTimeMillis, language)}"
                                else "Due Date: ${CurrencyFormatter.formatDate(dueTimeMillis, language)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = {
                                val cal = Calendar.getInstance().apply { timeInMillis = dueTimeMillis }
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        cal.set(y, m, d)
                                        dueTimeMillis = cal.timeInMillis
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }) {
                                Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (language == AppLanguage.BN) "তারিখ" else "Date")
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 3, 7, 15).forEach { d ->
                                FilterChip(
                                    selected = dueDays == d,
                                    onClick = {
                                        dueDays = d
                                        dueTimeMillis = System.currentTimeMillis() + d * 86_400_000L
                                    },
                                    label = { Text("${d}d") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.reminderBeforeDue)
                            Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                        }
                        if (reminderEnabled) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(30 to "30m", 60 to "1h", 1440 to "1d").forEach { (mins, lbl) ->
                                    FilterChip(selected = reminderMinutes == mins, onClick = { reminderMinutes = mins }, label = { Text(lbl) })
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.note) },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("shop_note_input")
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
