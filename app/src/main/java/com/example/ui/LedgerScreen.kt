package com.example.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.LoanDirection
import com.example.model.LoanRecord
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.model.UiState
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LedgerScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    swipeToDeleteEnabled: Boolean = true,
    selectedSubTab: Int,
    onSubTabChange: (Int) -> Unit,
    loansState: UiState<List<LoanRecord>>,
    shopState: UiState<List<ShopEntry>>,
    onRequestAddLoan: () -> Unit,
    onRequestAddShop: () -> Unit,
    onSettleLoan: (LoanRecord) -> Unit,
    onDeleteLoan: (String) -> Unit,
    onSettleShopDue: (ShopEntry) -> Unit,
    onDeleteShopEntry: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    var pendingDeleteLoan by remember { mutableStateOf<LoanRecord?>(null) }
    var pendingDeleteShop by remember { mutableStateOf<ShopEntry?>(null) }

    val subPagerState = rememberPagerState(initialPage = selectedSubTab.coerceIn(0, 1), pageCount = { 2 })
    LaunchedEffect(selectedSubTab) {
        if (subPagerState.currentPage != selectedSubTab.coerceIn(0, 1)) {
            subPagerState.animateScrollToPage(selectedSubTab.coerceIn(0, 1))
        }
    }
    LaunchedEffect(subPagerState.currentPage) {
        if (subPagerState.currentPage != selectedSubTab) {
            onSubTabChange(subPagerState.currentPage)
        }
    }

    var loanFilter by remember { mutableStateOf<LoanDirection?>(null) }
    var shopFilter by remember { mutableStateOf<ShopEntryType?>(null) }

    val sendTagada: (String?, String) -> Unit = { phone, msg ->
        if (!phone.isNullOrBlank()) {
            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
                putExtra("sms_body", msg)
            }
            try {
                context.startActivity(smsIntent)
            } catch (_: Exception) {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, msg)
                }
                context.startActivity(Intent.createChooser(share, strings.sendTagada))
            }
        } else {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }
            context.startActivity(Intent.createChooser(share, strings.sendTagada))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = subPagerState.currentPage,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        ) {
            Tab(
                selected = subPagerState.currentPage == 0,
                onClick = { scope.launch { subPagerState.animateScrollToPage(0) } },
                text = { Text(strings.loansTitle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_loans")
            )
            Tab(
                selected = subPagerState.currentPage == 1,
                onClick = { scope.launch { subPagerState.animateScrollToPage(1) } },
                text = { Text(strings.shopTitle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_shop")
            )
        }

        // Swipeable nested pager between Loans and Shop Ledger
        HorizontalPager(
            state = subPagerState,
            beyondViewportPageCount = 0,
            modifier = Modifier.fillMaxSize()
        ) { tabIdx ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .hideKeyboardOnScroll(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (tabIdx == 0) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    strings.loansTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = onRequestAddLoan,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("ledger_add_loan_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (language == AppLanguage.BN) "ঋণ যোগ" else "Add Loan", maxLines = 1)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = loanFilter == null,
                                    onClick = { loanFilter = null },
                                    label = { Text(if (language == AppLanguage.BN) "সব" else "All", maxLines = 1) }
                                )
                                LoanDirection.entries.forEach { d ->
                                    FilterChip(
                                        selected = loanFilter == d,
                                        onClick = { loanFilter = d },
                                        label = { Text(if (language == AppLanguage.BN) d.labelBn else d.labelEn, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }

                    when (loansState) {
                        is UiState.Loading -> item {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        }
                        is UiState.Error -> item { Text(loansState.message, color = MaterialTheme.colorScheme.error) }
                        is UiState.Success -> {
                            val list = loansState.data.filter { loanFilter == null || it.directionEnum() == loanFilter }
                            if (list.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (language == AppLanguage.BN) "কোনো ব্যক্তিগত ঋণ বা ধারের হিসাব নেই।" else "No personal loans or lending records yet.",
                                            modifier = Modifier.padding(20.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                items(list, key = { it.id }) { loan ->
                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            when (value) {
                                                SwipeToDismissBoxValue.EndToStart -> {
                                                    if (swipeToDeleteEnabled) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        pendingDeleteLoan = loan
                                                    }
                                                    false
                                                }
                                                SwipeToDismissBoxValue.StartToEnd -> {
                                                    if (!loan.settled) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onSettleLoan(loan)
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
                                        enableDismissFromStartToEnd = !loan.settled,
                                        enableDismissFromEndToStart = swipeToDeleteEnabled,
                                        backgroundContent = {
                                            val isRight = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                                                dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                            if (isRight || swipeToDeleteEnabled) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (isRight) incomeColor.copy(alpha = 0.16f) else expenseColor.copy(alpha = 0.16f))
                                                        .padding(horizontal = 20.dp),
                                                    contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd
                                                ) {
                                                    if (isRight) {
                                                        Icon(Icons.Default.CheckCircle, contentDescription = strings.markSettled, tint = incomeColor)
                                                    } else {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = expenseColor)
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        LoanCard(
                                            loan = loan,
                                            language = language,
                                            currency = currency,
                                            onSettle = { onSettleLoan(loan) },
                                            onTagada = {
                                                val msg = AppStrings.buildTagadaMessage(
                                                    lang = language,
                                                    personName = loan.personName,
                                                    remainingFormatted = CurrencyFormatter.format(loan.remainingBdt(), currency),
                                                    dueDateStr = CurrencyFormatter.formatDate(loan.dueTimeMillis, language),
                                                    isShopDue = false
                                                )
                                                sendTagada(loan.personPhone, msg)
                                            },
                                            onDelete = { pendingDeleteLoan = loan }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    strings.shopTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = onRequestAddShop,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("ledger_add_shop_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (language == AppLanguage.BN) "দোকান খরচ" else "Shop Entry", maxLines = 1)
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FilterChip(
                                    selected = shopFilter == null,
                                    onClick = { shopFilter = null },
                                    label = { Text(if (language == AppLanguage.BN) "সব" else "All", maxLines = 1) }
                                )
                                ShopEntryType.entries.forEach { et ->
                                    FilterChip(
                                        selected = shopFilter == et,
                                        onClick = { shopFilter = et },
                                        label = { Text(if (language == AppLanguage.BN) et.labelBn else et.labelEn, maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }

                    when (shopState) {
                        is UiState.Loading -> item {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                        }
                        is UiState.Error -> item { Text(shopState.message, color = MaterialTheme.colorScheme.error) }
                        is UiState.Success -> {
                            val list = shopState.data.filter { shopFilter == null || it.entryTypeEnum() == shopFilter }
                            if (list.isEmpty()) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (language == AppLanguage.BN) "দোকানের নগদ বিক্রি, কেনা বা বাকি হিসাব নেই।" else "No shop cash sales, buys, or customer dues yet.",
                                            modifier = Modifier.padding(20.dp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                items(list, key = { it.id }) { entry ->
                                    val canSettle = entry.entryTypeEnum() == ShopEntryType.DUE && !entry.settled
                                    val dismissState = rememberSwipeToDismissBoxState(
                                        confirmValueChange = { value ->
                                            when (value) {
                                                SwipeToDismissBoxValue.EndToStart -> {
                                                    if (swipeToDeleteEnabled) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        pendingDeleteShop = entry
                                                    }
                                                    false
                                                }
                                                SwipeToDismissBoxValue.StartToEnd -> {
                                                    if (canSettle) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onSettleShopDue(entry)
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
                                        enableDismissFromStartToEnd = canSettle,
                                        enableDismissFromEndToStart = swipeToDeleteEnabled,
                                        backgroundContent = {
                                            val isRight = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd ||
                                                dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                                            if (isRight || swipeToDeleteEnabled) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(if (isRight) incomeColor.copy(alpha = 0.16f) else expenseColor.copy(alpha = 0.16f))
                                                        .padding(horizontal = 20.dp),
                                                    contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd
                                                ) {
                                                    if (isRight) {
                                                        Icon(Icons.Default.CheckCircle, contentDescription = strings.markSettled, tint = incomeColor)
                                                    } else {
                                                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = expenseColor)
                                                    }
                                                }
                                            }
                                        }
                                    ) {
                                        ShopEntryCard(
                                            entry = entry,
                                            language = language,
                                            currency = currency,
                                            onSettle = { onSettleShopDue(entry) },
                                            onTagada = {
                                                val msg = AppStrings.buildTagadaMessage(
                                                    lang = language,
                                                    personName = entry.customerName,
                                                    remainingFormatted = CurrencyFormatter.format(entry.remainingBdt(), currency),
                                                    dueDateStr = CurrencyFormatter.formatDate(entry.dueTimeMillis, language),
                                                    isShopDue = true
                                                )
                                                sendTagada(entry.customerPhone, msg)
                                            },
                                            onDelete = { pendingDeleteShop = entry }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(76.dp)) }
            }
        }
    }

    if (pendingDeleteLoan != null) {
        val target = pendingDeleteLoan!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = "${target.personName} (${CurrencyFormatter.format(target.amountBdt, currency)})",
            onConfirm = {
                onDeleteLoan(target.id)
                pendingDeleteLoan = null
            },
            onDismiss = { pendingDeleteLoan = null }
        )
    }

    if (pendingDeleteShop != null) {
        val target = pendingDeleteShop!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = "${target.customerName} (${CurrencyFormatter.format(target.amountBdt, currency)})",
            onConfirm = {
                onDeleteShopEntry(target.id)
                pendingDeleteShop = null
            },
            onDismiss = { pendingDeleteShop = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoanCard(
    loan: LoanRecord,
    language: AppLanguage,
    currency: CurrencyCode,
    onSettle: () -> Unit,
    onTagada: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = AppStrings.get(language)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        loan.personName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${if (language == AppLanguage.BN) loan.directionEnum().labelBn else loan.directionEnum().labelEn} • ${loan.channelEnum().name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    CurrencyFormatter.format(loan.amountBdt, currency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            if (!loan.personPhone.isNullOrBlank()) {
                Text(loan.personPhone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (loan.reminderEnabled && !loan.settled) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.tertiary)
                }
                Text(
                    if (loan.settled) strings.settled else "Due: ${CurrencyFormatter.formatDate(loan.dueTimeMillis, language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (loan.settled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    if (!loan.settled) {
                        if (loan.directionEnum() == LoanDirection.LENT) {
                            OutlinedButton(onClick = onTagada, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.sendTagada, maxLines = 1)
                            }
                        }
                        Button(onClick = onSettle, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.markSettled, maxLines = 1)
                        }
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopEntryCard(
    entry: ShopEntry,
    language: AppLanguage,
    currency: CurrencyCode,
    onSettle: () -> Unit,
    onTagada: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = AppStrings.get(language)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        entry.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${if (language == AppLanguage.BN) entry.entryTypeEnum().labelBn else entry.entryTypeEnum().labelEn} • ${entry.channelEnum().name}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    CurrencyFormatter.format(entry.amountBdt, currency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            if (entry.itemSummary.isNotBlank()) {
                Text(entry.itemSummary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (entry.entryTypeEnum() == ShopEntryType.DUE) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (entry.reminderEnabled && !entry.settled) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.tertiary)
                    }
                    Text(
                        if (entry.settled) strings.settled else "Due: ${CurrencyFormatter.formatDate(entry.dueTimeMillis, language)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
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
                    if (entry.entryTypeEnum() == ShopEntryType.DUE && !entry.settled) {
                        OutlinedButton(onClick = onTagada, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.sendTagada, maxLines = 1)
                        }
                        Button(onClick = onSettle, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.markSettled, maxLines = 1)
                        }
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete)
                }
            }
        }
    }
}
