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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccountBook
import com.example.model.AppLanguage
import com.example.model.BookEntry
import com.example.model.BookEntryType
import com.example.model.CurrencyCode
import com.example.model.LoanDirection
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.model.UiState
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.ui.theme.isDarkSurface
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.util.TagadaSender
import kotlinx.coroutines.launch

private data class TagadaPayload(
    val recipientName: String,
    val phone: String?,
    val message: String
)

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
    booksState: UiState<List<AccountBook>>,
    bookEntriesState: UiState<List<BookEntry>>,
    onOpenVoice: () -> Unit,
    onOpenPhotoScan: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onRequestAddShop: () -> Unit,
    onRequestEditShop: (ShopEntry) -> Unit,
    onAddMoreShopDue: (ShopEntry, Double, PaymentChannel, String) -> Unit,
    onPayShopPartial: (ShopEntry, Double, PaymentChannel, String) -> Unit,
    onSettleShopDue: (ShopEntry) -> Unit,
    onReopenShop: (ShopEntry) -> Unit,
    onDeleteShopEntry: (String) -> Unit,
    onRequestNewBook: () -> Unit,
    onRequestEditBook: (AccountBook) -> Unit,
    onOpenBook: (AccountBook) -> Unit,
    onDeleteBook: (String) -> Unit,
    onRequestAddLoan: () -> Unit,
    onRequestEditLoan: (LoanRecord) -> Unit,
    onAddMoreLoanDue: (LoanRecord, Double, PaymentChannel, String) -> Unit,
    onPayLoanPartial: (LoanRecord, Double, PaymentChannel, String) -> Unit,
    onSettleLoan: (LoanRecord) -> Unit,
    onReopenLoan: (LoanRecord) -> Unit,
    onDeleteLoan: (String) -> Unit,
    onMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }

    var pendingDeleteLoan by remember { mutableStateOf<LoanRecord?>(null) }
    var pendingDeleteShop by remember { mutableStateOf<ShopEntry?>(null) }
    var pendingDeleteBook by remember { mutableStateOf<AccountBook?>(null) }
    var pendingTagada by remember { mutableStateOf<TagadaPayload?>(null) }
    var activeHisabTarget by remember { mutableStateOf<HisabDetailTarget?>(null) }
    var quickAddShopDueTarget by remember { mutableStateOf<ShopEntry?>(null) }

    val subPagerState = rememberPagerState(initialPage = selectedSubTab.coerceIn(0, 2), pageCount = { 3 })
    LaunchedEffect(selectedSubTab) {
        val target = selectedSubTab.coerceIn(0, 2)
        if (subPagerState.currentPage != target) {
            subPagerState.animateScrollToPage(target)
        }
    }
    LaunchedEffect(subPagerState.currentPage) {
        if (subPagerState.currentPage != selectedSubTab) {
            onSubTabChange(subPagerState.currentPage)
        }
    }

    var shopFilter by remember { mutableStateOf<ShopEntryType?>(null) }
    var loanFilter by remember { mutableStateOf<LoanDirection?>(null) }
    var expandedShopIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    var expandedBookIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    var expandedLoanIds by rememberSaveable { mutableStateOf(setOf<String>()) }

    val allShop = (shopState as? UiState.Success)?.data.orEmpty()
    val allLoans = (loansState as? UiState.Success)?.data.orEmpty()
    val allBookEntries = (bookEntriesState as? UiState.Success)?.data.orEmpty()

    val openTagadaPicker: (String, String?, String) -> Unit = { name, phone, msg ->
        pendingTagada = TagadaPayload(recipientName = name, phone = phone, message = msg)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header Row with Voice IconButton on Khata Tab
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (language == AppLanguage.BN) "খাতা ও বই" else "Khata & Books",
                style = if (darkSurface) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineSmall.copy(brush = titleBrush),
                color = if (darkSurface) Color.White else Color.Unspecified,
                fontWeight = FontWeight.Bold,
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
                    modifier = Modifier.size(48.dp).testTag("tab_scan_button_2")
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
                    modifier = Modifier.size(48.dp).testTag("tab_voice_button_2")
                ) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = strings.voiceCommand,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        SecondaryTabRow(
            selectedTabIndex = subPagerState.currentPage,
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
        ) {
            Tab(
                selected = subPagerState.currentPage == 0,
                onClick = { scope.launch { subPagerState.animateScrollToPage(0) } },
                text = { Text(strings.shopTitle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_shop")
            )
            Tab(
                selected = subPagerState.currentPage == 1,
                onClick = { scope.launch { subPagerState.animateScrollToPage(1) } },
                text = { Text(strings.booksTitle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_books")
            )
            Tab(
                selected = subPagerState.currentPage == 2,
                onClick = { scope.launch { subPagerState.animateScrollToPage(2) } },
                text = { Text(strings.loansTitle, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("tab_loans")
            )
        }

        // Swipeable 3-tab pager: 0=Shop Khata, 1=Custom Books (Talikhata), 2=Loans
        HorizontalPager(
            state = subPagerState,
            beyondViewportPageCount = 0,
            modifier = Modifier.fillMaxSize()
        ) { tabIdx ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (tabIdx) {
                    // 0 = Shop Khata (with continuous hisab maintenance + Edit + Add Due + Partial/Full Settle)
                    0 -> {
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
                                        Text(strings.addShopEntry, maxLines = 1)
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
                                    if (allShop.isNotEmpty()) {
                                        val anyShopOpen = allShop.any { it.id in expandedShopIds }
                                        TextButton(
                                            onClick = {
                                                expandedShopIds = if (anyShopOpen) emptySet() else allShop.map { it.id }.toSet()
                                            }
                                        ) {
                                            Text(if (anyShopOpen) strings.collapseAll else strings.expandAll, maxLines = 1)
                                        }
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
                                                expanded = entry.id in expandedShopIds,
                                                onToggleExpand = {
                                                    expandedShopIds = if (entry.id in expandedShopIds) expandedShopIds - entry.id else expandedShopIds + entry.id
                                                },
                                                language = language,
                                                currency = currency,
                                                onOpenHisab = { activeHisabTarget = HisabDetailTarget.Shop(entry.id) },
                                                onEdit = { onRequestEditShop(entry) },
                                                onAddMoreDue = { quickAddShopDueTarget = entry },
                                                onSettle = { onSettleShopDue(entry) },
                                                onTagada = {
                                                    val msg = AppStrings.buildTagadaMessage(
                                                        lang = language,
                                                        personName = entry.customerName,
                                                        remainingFormatted = CurrencyFormatter.format(entry.remainingBdt(), currency),
                                                        dueDateStr = CurrencyFormatter.formatDate(entry.dueTimeMillis, language),
                                                        isShopDue = true
                                                    )
                                                    openTagadaPicker(entry.customerName, entry.customerPhone, msg)
                                                },
                                                onDelete = { pendingDeleteShop = entry }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1 = Custom Business & Work Books (Talikhata Style)
                    1 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        strings.booksTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (language == AppLanguage.BN) "ব্যবসা, দোকান বা প্রজেক্টের আলাদা টালিখাতা" else "Talikhata-style books for any business or work",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = onRequestNewBook,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("ledger_add_book_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.createBook, maxLines = 1)
                                }
                            }
                        }

                        when (booksState) {
                            is UiState.Loading -> item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            }
                            is UiState.Error -> item { Text(booksState.message, color = MaterialTheme.colorScheme.error) }
                            is UiState.Success -> {
                                val books = booksState.data
                                if (books.isEmpty()) {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (language == AppLanguage.BN) {
                                                    "কোনো ব্যবসার বই তৈরি হয়নি। \"নতুন বই\" বাটনে চাপ দিয়ে আপনার প্রথম খাতা শুরু করুন।"
                                                } else {
                                                    "No business or work books yet. Tap \"New Book\" to track any business like Talikhata."
                                                },
                                                modifier = Modifier.padding(20.dp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    item {
                                        val anyBooksOpen = books.any { it.id in expandedBookIds }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = {
                                                    expandedBookIds = if (anyBooksOpen) emptySet() else books.map { it.id }.toSet()
                                                }
                                            ) {
                                                Text(if (anyBooksOpen) strings.collapseAll else strings.expandAll)
                                            }
                                        }
                                    }
                                    items(books, key = { it.id }) { book ->
                                        val entriesForBook = allBookEntries.filter { it.bookId == book.id }
                                        BookSummaryCard(
                                            book = book,
                                            entries = entriesForBook,
                                            expanded = book.id in expandedBookIds,
                                            onToggleExpand = {
                                                expandedBookIds = if (book.id in expandedBookIds) expandedBookIds - book.id else expandedBookIds + book.id
                                            },
                                            language = language,
                                            currency = currency,
                                            onOpen = { onOpenBook(book) },
                                            onEdit = { onRequestEditBook(book) },
                                            onDelete = { pendingDeleteBook = book }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2 = Personal Loans (with continuous hisab maintenance)
                    else -> {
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
                                    if (allLoans.isNotEmpty()) {
                                        val anyLoanOpen = allLoans.any { it.id in expandedLoanIds }
                                        TextButton(
                                            onClick = {
                                                expandedLoanIds = if (anyLoanOpen) emptySet() else allLoans.map { it.id }.toSet()
                                            }
                                        ) {
                                            Text(if (anyLoanOpen) strings.collapseAll else strings.expandAll, maxLines = 1)
                                        }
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
                                                expanded = loan.id in expandedLoanIds,
                                                onToggleExpand = {
                                                    expandedLoanIds = if (loan.id in expandedLoanIds) expandedLoanIds - loan.id else expandedLoanIds + loan.id
                                                },
                                                language = language,
                                                currency = currency,
                                                onOpenHisab = { activeHisabTarget = HisabDetailTarget.Loan(loan.id) },
                                                onEdit = { onRequestEditLoan(loan) },
                                                onSettle = { onSettleLoan(loan) },
                                                onTagada = {
                                                    val msg = AppStrings.buildTagadaMessage(
                                                        lang = language,
                                                        personName = loan.personName,
                                                        remainingFormatted = CurrencyFormatter.format(loan.remainingBdt(), currency),
                                                        dueDateStr = CurrencyFormatter.formatDate(loan.dueTimeMillis, language),
                                                        isShopDue = false
                                                    )
                                                    openTagadaPicker(loan.personName, loan.personPhone, msg)
                                                },
                                                onDelete = { pendingDeleteLoan = loan }
                                            )
                                        }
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

    if (activeHisabTarget != null) {
        AccountHisabDetailSheet(
            target = activeHisabTarget!!,
            language = language,
            currency = currency,
            shopEntries = allShop,
            loans = allLoans,
            onEditShop = onRequestEditShop,
            onAddMoreShopDue = onAddMoreShopDue,
            onPayShopPartial = onPayShopPartial,
            onSettleShopFull = onSettleShopDue,
            onReopenShop = onReopenShop,
            onTagadaShop = { entry ->
                val msg = AppStrings.buildTagadaMessage(
                    lang = language,
                    personName = entry.customerName,
                    remainingFormatted = CurrencyFormatter.format(entry.remainingBdt(), currency),
                    dueDateStr = CurrencyFormatter.formatDate(entry.dueTimeMillis, language),
                    isShopDue = true
                )
                openTagadaPicker(entry.customerName, entry.customerPhone, msg)
            },
            onEditLoan = onRequestEditLoan,
            onAddMoreLoanDue = onAddMoreLoanDue,
            onPayLoanPartial = onPayLoanPartial,
            onSettleLoanFull = onSettleLoan,
            onReopenLoan = onReopenLoan,
            onTagadaLoan = { loan ->
                val msg = AppStrings.buildTagadaMessage(
                    lang = language,
                    personName = loan.personName,
                    remainingFormatted = CurrencyFormatter.format(loan.remainingBdt(), currency),
                    dueDateStr = CurrencyFormatter.formatDate(loan.dueTimeMillis, language),
                    isShopDue = false
                )
                openTagadaPicker(loan.personName, loan.personPhone, msg)
            },
            onDismiss = { activeHisabTarget = null }
        )
    }

    if (quickAddShopDueTarget != null) {
        val target = quickAddShopDueTarget!!
        HisabAmountDialog(
            title = if (language == AppLanguage.BN) "${target.customerName} — আরো বাকি যোগ" else "${target.customerName} — Add More Due",
            confirmLabel = strings.addMoreDue,
            language = language,
            currency = currency,
            defaultAmountBdt = 0.0,
            defaultChannel = target.channelEnum(),
            noteLabel = if (language == AppLanguage.BN) "পণ্য বা বিবরণ (ঐচ্ছিক)" else "Item or note (optional)",
            onConfirm = { amtBdt, ch, note ->
                onAddMoreShopDue(target, amtBdt, ch, note)
                quickAddShopDueTarget = null
            },
            onDismiss = { quickAddShopDueTarget = null }
        )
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

    if (pendingDeleteBook != null) {
        val target = pendingDeleteBook!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = target.name,
            onConfirm = {
                onDeleteBook(target.id)
                pendingDeleteBook = null
            },
            onDismiss = { pendingDeleteBook = null }
        )
    }

    if (pendingTagada != null) {
        val payload = pendingTagada!!
        TagadaShareSheet(
            language = language,
            payload = payload,
            onWhatsApp = { msg ->
                TagadaSender.sendViaWhatsApp(context, payload.phone, msg, strings.sendTagada)
                pendingTagada = null
            },
            onMessenger = { msg ->
                TagadaSender.sendViaMessenger(context, msg, strings.sendTagada)
                pendingTagada = null
            },
            onSms = { msg ->
                TagadaSender.sendViaSms(context, payload.phone, msg, strings.sendTagada)
                pendingTagada = null
            },
            onOtherApps = { msg ->
                TagadaSender.shareViaSystemChooser(context, msg, strings.sendTagada)
                pendingTagada = null
            },
            onCopy = { msg ->
                TagadaSender.copyMessage(context, msg)
                onMessage(
                    if (language == AppLanguage.BN) "তাগাদা বার্তা কপি করা হয়েছে"
                    else "Tagada message copied"
                )
                pendingTagada = null
            },
            onDismiss = { pendingTagada = null }
        )
    }
}

@Composable
private fun BookSummaryCard(
    book: AccountBook,
    entries: List<BookEntry>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    language: AppLanguage,
    currency: CurrencyCode,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val strings = AppStrings.get(language)
    val cashIn = entries.filter {
        it.entryTypeEnum() == BookEntryType.CASH_IN || it.entryTypeEnum() == BookEntryType.PAYMENT_RECEIVED
    }.sumOf { it.amountBdt } + entries.filter { it.entryTypeEnum() == BookEntryType.DUE_GIVEN }.sumOf { it.paidAmountBdt }
    val cashOut = entries.filter { it.entryTypeEnum() == BookEntryType.CASH_OUT }.sumOf { it.amountBdt }
    val pendingDue = entries.filter { it.entryTypeEnum() == BookEntryType.DUE_GIVEN && !it.settled }.sumOf { it.remainingDueBdt() }
    val net = cashIn - cashOut

    CollapsibleFolderCard(
        title = book.name,
        subtitle = "${if (language == AppLanguage.BN) book.bookTypeEnum().labelBn else book.bookTypeEnum().labelEn} • ${entries.size} ${if (language == AppLanguage.BN) "টি এন্ট্রি" else "entries"}",
        count = entries.size,
        trailingAmount = CurrencyFormatter.format(net, currency),
        trailingAmountColor = if (net >= 0) incomeColor else expenseColor,
        accentColor = MaterialTheme.colorScheme.primary,
        expanded = expanded,
        onToggleExpand = onToggleExpand,
        headerTestTag = "book_folder_${book.id}"
    ) {
        if (book.description.isNotBlank()) {
            Text(book.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "+${CurrencyFormatter.format(cashIn, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = incomeColor,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                "-${CurrencyFormatter.format(cashOut, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = expenseColor,
                fontWeight = FontWeight.SemiBold
            )
            if (pendingDue > 0.0) {
                Text(
                    "${if (language == AppLanguage.BN) "বাকি" else "Due"}: ${CurrencyFormatter.format(pendingDue, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (entries.isNotEmpty()) {
            entries.sortedByDescending { it.entryTimeMillis }.take(4).forEach { entry ->
                val isPositive = entry.entryTypeEnum() == BookEntryType.CASH_IN || entry.entryTypeEnum() == BookEntryType.PAYMENT_RECEIVED
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "• ${entry.titleOrPerson} (${if (language == AppLanguage.BN) entry.entryTypeEnum().labelBn else entry.entryTypeEnum().labelEn})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = CurrencyFormatter.format(entry.amountBdt, currency),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isPositive) incomeColor else expenseColor
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onOpen, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                Text(if (language == AppLanguage.BN) "খাতা খুলুন" else "Open Book", style = MaterialTheme.typography.labelMedium)
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoanCard(
    loan: LoanRecord,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    language: AppLanguage,
    currency: CurrencyCode,
    onOpenHisab: () -> Unit,
    onEdit: () -> Unit,
    onSettle: () -> Unit,
    onTagada: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val rem = loan.remainingBdt()
    val statusSuffix = if (loan.settled) strings.settled else if (loan.paidAmountBdt > 0.0) {
        "${if (language == AppLanguage.BN) "বাকি" else "Rem"} ${CurrencyFormatter.format(rem, currency)}"
    } else strings.active

    CollapsibleFolderCard(
        title = loan.personName,
        subtitle = "${if (language == AppLanguage.BN) loan.directionEnum().labelBn else loan.directionEnum().labelEn} • ${loan.channelEnum().name} • $statusSuffix",
        count = loan.history.size.takeIf { it > 0 },
        trailingAmount = CurrencyFormatter.format(loan.amountBdt, currency),
        trailingAmountColor = if (loan.settled) incomeColor else MaterialTheme.colorScheme.onSurface,
        accentColor = if (loan.settled) incomeColor else MaterialTheme.colorScheme.tertiary,
        expanded = expanded,
        onToggleExpand = onToggleExpand,
        headerTestTag = "loan_folder_${loan.id}"
    ) {
        if (loan.paidAmountBdt > 0.0 && loan.amountBdt > 0.0 && !loan.settled) {
            LinearProgressIndicator(
                progress = { (loan.paidAmountBdt / loan.amountBdt).toFloat().coerceIn(0f, 1f) },
                color = incomeColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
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
                color = if (loan.settled) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (loan.history.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${loan.history.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                OutlinedButton(onClick = onOpenHisab, shape = RoundedCornerShape(10.dp)) {
                    Text(if (language == AppLanguage.BN) "হিসাব / জমা" else "Manage", maxLines = 1)
                }
                if (!loan.settled) {
                    if (loan.directionEnum() == LoanDirection.LENT) {
                        OutlinedButton(onClick = onTagada, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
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
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopEntryCard(
    entry: ShopEntry,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    language: AppLanguage,
    currency: CurrencyCode,
    onOpenHisab: () -> Unit,
    onEdit: () -> Unit,
    onAddMoreDue: () -> Unit,
    onSettle: () -> Unit,
    onTagada: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val isDue = entry.entryTypeEnum() == ShopEntryType.DUE
    val rem = entry.remainingBdt()
    val remSuffix = if (isDue && !entry.settled && entry.paidAmountBdt > 0.0) {
        " • ${if (language == AppLanguage.BN) "বাকি" else "Rem"} ${CurrencyFormatter.format(rem, currency)}"
    } else ""

    CollapsibleFolderCard(
        title = entry.customerName,
        subtitle = "${if (language == AppLanguage.BN) entry.entryTypeEnum().labelBn else entry.entryTypeEnum().labelEn} • ${entry.channelEnum().name}$remSuffix",
        count = entry.history.size.takeIf { it > 0 },
        trailingAmount = CurrencyFormatter.format(entry.amountBdt, currency),
        trailingAmountColor = if (isDue && !entry.settled) expenseColor else incomeColor,
        accentColor = if (isDue && !entry.settled) MaterialTheme.colorScheme.primary else incomeColor,
        expanded = expanded,
        onToggleExpand = onToggleExpand,
        headerTestTag = "shop_folder_${entry.id}"
    ) {
        if (isDue && !entry.settled && entry.paidAmountBdt > 0.0 && entry.amountBdt > 0.0) {
            LinearProgressIndicator(
                progress = { (entry.paidAmountBdt / entry.amountBdt).toFloat().coerceIn(0f, 1f) },
                color = incomeColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )
        }
        if (entry.itemSummary.isNotBlank()) {
            Text(entry.itemSummary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isDue) {
                if (entry.reminderEnabled && !entry.settled) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.tertiary)
                }
                Text(
                    if (entry.settled) strings.settled else "Due: ${CurrencyFormatter.formatDate(entry.dueTimeMillis, language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.settled) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.history.isNotEmpty()) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${entry.history.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                OutlinedButton(onClick = onAddMoreDue, shape = RoundedCornerShape(10.dp)) {
                    Text(strings.addMoreDue, maxLines = 1)
                }
                if (isDue && !entry.settled) {
                    OutlinedButton(onClick = onTagada, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.sendTagada, maxLines = 1)
                    }
                    Button(onClick = onSettle, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.markSettled, maxLines = 1)
                    }
                } else {
                    OutlinedButton(onClick = onOpenHisab, shape = RoundedCornerShape(10.dp)) {
                        Text(if (language == AppLanguage.BN) "হিসাব দেখুন" else "Hisab", maxLines = 1)
                    }
                }
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagadaShareSheet(
    language: AppLanguage,
    payload: TagadaPayload,
    onWhatsApp: (String) -> Unit,
    onMessenger: (String) -> Unit,
    onSms: (String) -> Unit,
    onOtherApps: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var message by remember(payload) { mutableStateOf(payload.message) }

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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (language == AppLanguage.BN) "তাগাদা পাঠান • ${payload.recipientName}"
                    else "Send Tagada • ${payload.recipientName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (!payload.phone.isNullOrBlank()) {
                    Text(
                        text = payload.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = {
                    Text(if (language == AppLanguage.BN) "তাগাদা বার্তা" else "Reminder Message")
                },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("tagada_message_input")
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onWhatsApp(message) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1F9D55),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("tagada_whatsapp_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Button(
                    onClick = { onMessenger(message) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0078FF),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("tagada_messenger_button")
                ) {
                    Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Messenger", fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onSms(message) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("tagada_sms_button")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SMS", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onOtherApps(message) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("tagada_other_apps_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (language == AppLanguage.BN) "অন্যান্য অ্যাপ" else "Other Apps",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = { onCopy(message) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp).testTag("tagada_copy_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (language == AppLanguage.BN) "বার্তা কপি করুন" else "Copy Message")
            }
        }
    }
}
