package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccountBook
import com.example.model.AppLanguage
import com.example.model.BookEntry
import com.example.model.BookEntryType
import com.example.model.BudgetPlan
import com.example.model.CurrencyCode
import com.example.model.GoldUnit
import com.example.model.LoanDirection
import com.example.model.LoanRecord
import com.example.model.SavingsAccount
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter

/**
 * Reusable collapsible folder card with tactile Folder / FolderOpen badge, count pill,
 * optional trailing amount, rotating chevron, and spring-animated expand/collapse body.
 */
@Composable
fun CollapsibleFolderCard(
    title: String,
    subtitle: String,
    count: Int? = null,
    trailingAmount: String? = null,
    trailingAmountColor: Color = MaterialTheme.colorScheme.primary,
    trailingSubtext: String? = null,
    trailingSubtextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    headerTestTag: String? = null,
    collapsedBadgeIcon: ImageVector = Icons.Default.Folder,
    expandedBadgeIcon: ImageVector = Icons.Default.FolderOpen,
    content: @Composable ColumnScope.() -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "folder_chevron_rot"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(
            width = if (expanded) 1.5.dp else 1.dp,
            color = if (expanded) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val headerModifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(onClick = onToggleExpand)
                .then(if (headerTestTag != null) Modifier.testTag(headerTestTag) else Modifier)
                .padding(horizontal = 14.dp, vertical = 12.dp)

            Row(
                modifier = headerModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accentColor.copy(alpha = if (expanded) 0.18f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (expanded) expandedBadgeIcon else collapsedBadgeIcon,
                            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (count != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accentColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!trailingAmount.isNullOrBlank() || !trailingSubtext.isNullOrBlank()) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            if (!trailingAmount.isNullOrBlank()) {
                                Text(
                                    text = trailingAmount,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = trailingAmountColor,
                                    maxLines = 1
                                )
                            }
                            if (!trailingSubtext.isNullOrBlank()) {
                                Text(
                                    text = trailingSubtext,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = trailingSubtextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                    content()
                }
            }
        }
    }
}

/**
 * Home Screen "All Folders" directory showing Budgets, Accounts (Shop & Savings), Books, and Loans
 * as expandable & collapsible folders.
 */
@Composable
fun HomeFoldersDirectory(
    language: AppLanguage,
    currency: CurrencyCode,
    hideAmounts: Boolean,
    budgets: List<BudgetPlan>,
    shopEntries: List<ShopEntry>,
    savingsAccounts: List<SavingsAccount>,
    books: List<AccountBook>,
    bookEntries: List<BookEntry>,
    loans: List<LoanRecord>,
    onOpenBudgets: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenSavings: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenBook: (AccountBook) -> Unit,
    onOpenLoans: () -> Unit
) {
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    var budgetsExpanded by rememberSaveable { mutableStateOf(false) }
    var accountsExpanded by rememberSaveable { mutableStateOf(false) }
    var booksExpanded by rememberSaveable { mutableStateOf(false) }
    var loansExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedInnerBudgetIds by rememberSaveable { mutableStateOf(setOf<String>()) }

    val anyExpanded = budgetsExpanded || accountsExpanded || booksExpanded || loansExpanded

    val activeBudgetsTotal = budgets.filter { !it.settled }.sumOf { it.totalEffectiveBdt() }
    val allBudgetsTotal = if (activeBudgetsTotal > 0.0) activeBudgetsTotal else budgets.sumOf { it.totalEffectiveBdt() }
    val totalAccountsCount = shopEntries.size + savingsAccounts.size
    val totalAccountsValueBdt = savingsAccounts.sumOf { it.balanceBdt } +
        shopEntries.filter { it.entryTypeEnum() == ShopEntryType.DUE && !it.settled }.sumOf { it.remainingBdt() }
    val loansRemainingBdt = loans.filter { !it.settled }.sumOf { it.remainingBdt() }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.foldersDirectoryTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(
                onClick = {
                    val target = !anyExpanded
                    budgetsExpanded = target
                    accountsExpanded = target
                    booksExpanded = target
                    loansExpanded = target
                },
                modifier = Modifier.testTag("home_folders_expand_all")
            ) {
                Text(
                    text = if (anyExpanded) strings.collapseAll else strings.expandAll,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // 1. Budgets Folder
        CollapsibleFolderCard(
            title = strings.navBudgets,
            subtitle = if (language == AppLanguage.BN) {
                "${budgets.count { !it.settled }} চলমান • ${budgets.size} মোট"
            } else {
                "${budgets.count { !it.settled }} active • ${budgets.size} total"
            },
            count = budgets.size,
            trailingAmount = CurrencyFormatter.formatOrMask(allBudgetsTotal, currency, hideAmounts),
            accentColor = primaryColor,
            expanded = budgetsExpanded,
            onToggleExpand = { budgetsExpanded = !budgetsExpanded },
            headerTestTag = "home_folder_budgets"
        ) {
            if (budgets.isEmpty()) {
                FolderEmptyHint(
                    text = if (language == AppLanguage.BN) "কোনো বাজেট নেই" else "No budgets yet",
                    actionLabel = strings.addBudget,
                    onClick = onOpenBudgets
                )
            } else {
                budgets.forEach { budget ->
                    val innerOpen = budget.id in expandedInnerBudgetIds
                    val doneSub = if (budget.purchasedCount() > 0) {
                        " • ${strings.budgetSpentLabel}: ${CurrencyFormatter.formatOrMask(budget.purchasedSpentBdt(), currency, hideAmounts)} | ${strings.budgetLeftLabel}: ${CurrencyFormatter.formatOrMask(budget.remainingToSpendBdt(), currency, hideAmounts)}"
                    } else ""
                    FolderNestedRowCard(
                        icon = Icons.Default.ShoppingBag,
                        title = budget.title,
                        subtitle = "${if (language == AppLanguage.BN) budget.budgetTypeEnum().labelBn else budget.budgetTypeEnum().labelEn} • ${budget.purchasedCount()}/${budget.items.size} • ${if (budget.settled) strings.settled else strings.active}$doneSub",
                        amount = CurrencyFormatter.formatOrMask(budget.totalEffectiveBdt(), currency, hideAmounts),
                        accent = if (budget.settled) incomeColor else primaryColor,
                        onClick = {
                            if (budget.items.isNotEmpty()) {
                                expandedInnerBudgetIds = if (innerOpen) expandedInnerBudgetIds - budget.id else expandedInnerBudgetIds + budget.id
                            } else {
                                onOpenBudgets()
                            }
                        }
                    )
                    AnimatedVisibility(visible = innerOpen && budget.items.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, top = 2.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            budget.items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${if (item.purchased) "✓" else "•"} ${item.name}${if (item.quantity.isNotBlank()) " (${item.quantity})" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = CurrencyFormatter.formatOrMask(item.effectivePriceBdt(), currency, hideAmounts),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            TextButton(onClick = onOpenBudgets) {
                                Text(if (language == AppLanguage.BN) "বাজেটে যান" else "Open in Budgets")
                            }
                        }
                    }
                }
            }
        }

        // 2. Accounts Folder (Shop Accounts + Savings Accounts)
        CollapsibleFolderCard(
            title = strings.accountsFolderTitle,
            subtitle = if (language == AppLanguage.BN) {
                "${shopEntries.size} দোকান • ${savingsAccounts.size} সঞ্চয়"
            } else {
                "${shopEntries.size} shop • ${savingsAccounts.size} savings"
            },
            count = totalAccountsCount,
            trailingAmount = CurrencyFormatter.formatOrMask(totalAccountsValueBdt, currency, hideAmounts),
            trailingAmountColor = incomeColor,
            accentColor = incomeColor,
            expanded = accountsExpanded,
            onToggleExpand = { accountsExpanded = !accountsExpanded },
            headerTestTag = "home_folder_accounts"
        ) {
            if (shopEntries.isEmpty() && savingsAccounts.isEmpty()) {
                FolderEmptyHint(
                    text = if (language == AppLanguage.BN) "কোনো দোকান বা সঞ্চয় অ্যাকাউন্ট নেই" else "No shop or savings accounts yet",
                    actionLabel = strings.addShopEntry,
                    onClick = onOpenShop
                )
            } else {
                if (shopEntries.isNotEmpty()) {
                    Text(
                        text = strings.shopAccountsSubLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    shopEntries.forEach { entry ->
                        val isDue = entry.entryTypeEnum() == ShopEntryType.DUE && !entry.settled
                        FolderNestedRowCard(
                            icon = Icons.Default.Storefront,
                            title = entry.customerName,
                            subtitle = "${if (language == AppLanguage.BN) entry.entryTypeEnum().labelBn else entry.entryTypeEnum().labelEn} • ${if (entry.settled) strings.settled else strings.active}",
                            amount = CurrencyFormatter.formatOrMask(
                                if (isDue) entry.remainingBdt() else entry.amountBdt,
                                currency,
                                hideAmounts
                            ),
                            accent = if (isDue) expenseColor else incomeColor,
                            onClick = onOpenShop
                        )
                    }
                }
                if (savingsAccounts.isNotEmpty()) {
                    if (shopEntries.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = strings.savingsAccountsSubLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = incomeColor
                    )
                    savingsAccounts.forEach { acc ->
                        val goldUnit = acc.goldUnitEnum()
                        val goldSuffix = if (acc.goldQuantity > 0.0 && goldUnit != GoldUnit.NONE) {
                            " • ${acc.goldQuantity} ${if (language == AppLanguage.BN) goldUnit.labelBn else goldUnit.labelEn}"
                        } else ""
                        FolderNestedRowCard(
                            icon = Icons.Default.Savings,
                            title = acc.title,
                            subtitle = "${if (language == AppLanguage.BN) acc.categoryEnum().labelBn else acc.categoryEnum().labelEn}$goldSuffix",
                            amount = CurrencyFormatter.formatOrMask(acc.balanceBdt, currency, hideAmounts),
                            accent = incomeColor,
                            onClick = onOpenSavings
                        )
                    }
                }
            }
        }

        // 3. Books Folder (Talikhata Books)
        val totalBookNetBdt = books.sumOf { book ->
            val entriesFor = bookEntries.filter { it.bookId == book.id }
            val cashIn = entriesFor.filter {
                it.entryTypeEnum() == BookEntryType.CASH_IN || it.entryTypeEnum() == BookEntryType.PAYMENT_RECEIVED
            }.sumOf { it.amountBdt } + entriesFor.filter { it.entryTypeEnum() == BookEntryType.DUE_GIVEN }.sumOf { it.paidAmountBdt }
            val cashOut = entriesFor.filter { it.entryTypeEnum() == BookEntryType.CASH_OUT }.sumOf { it.amountBdt }
            cashIn - cashOut
        }
        CollapsibleFolderCard(
            title = strings.booksTitle,
            subtitle = if (language == AppLanguage.BN) "${books.size} টি বই" else "${books.size} custom books",
            count = books.size,
            trailingAmount = CurrencyFormatter.formatOrMask(totalBookNetBdt, currency, hideAmounts),
            trailingAmountColor = if (totalBookNetBdt >= 0) incomeColor else expenseColor,
            accentColor = MaterialTheme.colorScheme.secondary,
            expanded = booksExpanded,
            onToggleExpand = { booksExpanded = !booksExpanded },
            headerTestTag = "home_folder_books"
        ) {
            if (books.isEmpty()) {
                FolderEmptyHint(
                    text = if (language == AppLanguage.BN) "কোনো ব্যবসার বই তৈরি হয়নি" else "No custom books yet",
                    actionLabel = strings.createBook,
                    onClick = onOpenBooks
                )
            } else {
                books.forEach { book ->
                    val entriesFor = bookEntries.filter { it.bookId == book.id }
                    val cashIn = entriesFor.filter {
                        it.entryTypeEnum() == BookEntryType.CASH_IN || it.entryTypeEnum() == BookEntryType.PAYMENT_RECEIVED
                    }.sumOf { it.amountBdt } + entriesFor.filter { it.entryTypeEnum() == BookEntryType.DUE_GIVEN }.sumOf { it.paidAmountBdt }
                    val cashOut = entriesFor.filter { it.entryTypeEnum() == BookEntryType.CASH_OUT }.sumOf { it.amountBdt }
                    val net = cashIn - cashOut
                    FolderNestedRowCard(
                        icon = Icons.Default.MenuBook,
                        title = book.name,
                        subtitle = "${if (language == AppLanguage.BN) book.bookTypeEnum().labelBn else book.bookTypeEnum().labelEn} • ${entriesFor.size} ${if (language == AppLanguage.BN) "টি এন্ট্রি" else "entries"}",
                        amount = CurrencyFormatter.formatOrMask(net, currency, hideAmounts),
                        accent = if (net >= 0) incomeColor else expenseColor,
                        onClick = { onOpenBook(book) }
                    )
                }
            }
        }

        // 4. Loans Folder
        CollapsibleFolderCard(
            title = strings.loansTitle,
            subtitle = if (language == AppLanguage.BN) {
                "${loans.count { !it.settled }} চলমান • ${loans.size} মোট"
            } else {
                "${loans.count { !it.settled }} active • ${loans.size} total"
            },
            count = loans.size,
            trailingAmount = CurrencyFormatter.formatOrMask(loansRemainingBdt, currency, hideAmounts),
            trailingAmountColor = if (loansRemainingBdt > 0.0) tertiaryColor else incomeColor,
            accentColor = tertiaryColor,
            expanded = loansExpanded,
            onToggleExpand = { loansExpanded = !loansExpanded },
            headerTestTag = "home_folder_loans"
        ) {
            if (loans.isEmpty()) {
                FolderEmptyHint(
                    text = if (language == AppLanguage.BN) "কোনো ঋণ বা ধার নেই" else "No loans or lending records yet",
                    actionLabel = strings.addLoan,
                    onClick = onOpenLoans
                )
            } else {
                loans.forEach { loan ->
                    val isLent = loan.directionEnum() == LoanDirection.LENT
                    FolderNestedRowCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = loan.personName,
                        subtitle = "${if (language == AppLanguage.BN) loan.directionEnum().labelBn else loan.directionEnum().labelEn} • ${if (loan.settled) strings.settled else strings.active}",
                        amount = CurrencyFormatter.formatOrMask(
                            if (loan.settled) loan.amountBdt else loan.remainingBdt(),
                            currency,
                            hideAmounts
                        ),
                        accent = if (loan.settled) incomeColor else if (isLent) primaryColor else expenseColor,
                        onClick = onOpenLoans
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderNestedRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    amount: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = amount,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FolderEmptyHint(
    text: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        TextButton(onClick = onClick) {
            Text(actionLabel, maxLines = 1)
        }
    }
}
