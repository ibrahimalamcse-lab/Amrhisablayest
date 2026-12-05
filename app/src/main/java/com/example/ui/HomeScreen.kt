package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccountBook
import com.example.model.AppLanguage
import com.example.model.BookEntry
import com.example.model.BudgetPlan
import com.example.model.CurrencyCode
import com.example.model.FinanceTransaction
import com.example.model.LoanRecord
import com.example.model.PaymentChannel
import com.example.model.SavingsAccount
import com.example.model.ShopEntry
import com.example.model.TxType
import com.example.model.UiState
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.ui.theme.isDarkSurface
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.viewmodel.SummaryMetrics

private data class SpeedDialEntry(
    val option: QuickAddOption,
    val label: String,
    val icon: ImageVector,
    val tint: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    metrics: SummaryMetrics,
    transactionsState: UiState<List<FinanceTransaction>>,
    totalSavingsVaultBdt: Double = 0.0,
    booksCount: Int = 0,
    budgets: List<BudgetPlan> = emptyList(),
    shopEntries: List<ShopEntry> = emptyList(),
    savingsAccounts: List<SavingsAccount> = emptyList(),
    books: List<AccountBook> = emptyList(),
    bookEntries: List<BookEntry> = emptyList(),
    loans: List<LoanRecord> = emptyList(),
    swipeToDeleteEnabled: Boolean = true,
    hideAmounts: Boolean = false,
    blurLevelDp: Float = 12f,
    speedDialExpanded: Boolean = false,
    onToggleSpeedDial: () -> Unit = {},
    onToggleHideAmounts: () -> Unit = {},
    onSpeedDialAction: (QuickAddOption) -> Unit = {},
    onOpenVoice: () -> Unit,
    onOpenPhotoScan: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onAddTransaction: (TxType) -> Unit,
    onNavigateBudgets: () -> Unit,
    onNavigateLedger: () -> Unit,
    onNavigateBooks: () -> Unit = {},
    onNavigateLoans: () -> Unit = {},
    onNavigateSavings: () -> Unit = {},
    onOpenBook: (AccountBook) -> Unit = {},
    onDeleteTransaction: (String) -> Unit,
    onToggleLanguage: () -> Unit
) {
    val strings = AppStrings.get(language)
    val haptic = LocalHapticFeedback.current
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    var pendingDeleteTx by remember { mutableStateOf<FinanceTransaction?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }
    val savingsBrush = remember(onSurfaceColor, primaryColor) {
        Brush.linearGradient(colors = listOf(onSurfaceColor, primaryColor))
    }

    val speedDialEntries = listOf(
        SpeedDialEntry(QuickAddOption.SCAN_PHOTO, strings.scanPhotoAction, Icons.Default.DocumentScanner, primaryColor),
        SpeedDialEntry(QuickAddOption.VOICE, strings.voiceCommand, Icons.Default.Mic, primaryColor),
        SpeedDialEntry(QuickAddOption.INCOME, strings.income, Icons.Default.ArrowDownward, incomeColor),
        SpeedDialEntry(QuickAddOption.EXPENSE, strings.expense, Icons.Default.ArrowUpward, expenseColor),
        SpeedDialEntry(QuickAddOption.BUDGET, strings.addBudget, Icons.Default.ShoppingBag, primaryColor),
        SpeedDialEntry(QuickAddOption.SHOP, strings.addShopEntry, Icons.Default.Storefront, MaterialTheme.colorScheme.secondary),
        SpeedDialEntry(QuickAddOption.BOOK, strings.createBook, Icons.Default.MenuBook, primaryColor),
        SpeedDialEntry(QuickAddOption.SAVINGS, strings.addSavings, Icons.Default.Savings, incomeColor),
        SpeedDialEntry(QuickAddOption.LOAN, strings.addLoan, Icons.Default.AccountBalanceWallet, tertiaryColor),
        SpeedDialEntry(QuickAddOption.CATEGORY, strings.addCategory, Icons.Default.Category, MaterialTheme.colorScheme.secondary),
        SpeedDialEntry(QuickAddOption.SAVED_ITEM, strings.addSavedItem, Icons.Default.BookmarkAdd, tertiaryColor)
    )

    val animatedBlurRadius by animateDpAsState(
        targetValue = if (speedDialExpanded) blurLevelDp.coerceIn(0f, 30f).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "home_plus_blur"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (animatedBlurRadius > 0.dp) {
                        Modifier.blur(
                            radius = animatedBlurRadius,
                            edgeTreatment = BlurredEdgeTreatment.Rectangle
                        )
                    } else {
                        Modifier
                    }
                ),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Minimal Matte Top Bar with Voice IconButton & Side-Speed-Dial '+' Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 6.dp)) {
                        Text(
                            text = strings.appTitle,
                            style = if (darkSurface) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineMedium.copy(brush = titleBrush),
                            color = if (darkSurface) Color.White else Color.Unspecified,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currency.code} • ${if (language == AppLanguage.BN) currency.nameBn else currency.nameEn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenCalculator()
                            },
                            modifier = Modifier.size(48.dp).testTag("open_calculator_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = strings.calculatorTitle,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenVoice()
                            },
                            modifier = Modifier.size(48.dp).testTag("tab_voice_button_0")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = strings.voiceCommand,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AssistChip(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleLanguage()
                            },
                            label = { Text(if (language == AppLanguage.BN) "EN" else "বাংলা", maxLines = 1) },
                            modifier = Modifier.testTag("home_lang_toggle")
                        )
                        FilledIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSpeedDial()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.size(48.dp).testTag("home_plus_hub_button")
                        ) {
                            Icon(
                                imageVector = if (speedDialExpanded) Icons.Default.Close else Icons.Default.Add,
                                contentDescription = strings.quickAddTitle,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Matte High-Contrast Hero Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = strings.savings,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onToggleHideAmounts()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("home_toggle_hide_money")
                                    ) {
                                        Icon(
                                            imageVector = if (hideAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (hideAmounts) strings.showAmountsAction else strings.hideAmountsAction,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                AnimatedContent(
                                    targetState = CurrencyFormatter.formatOrMask(metrics.savingsBdt, currency, hideAmounts),
                                    transitionSpec = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith fadeOut() },
                                    label = "savings_anim"
                                ) { valText ->
                                    Text(
                                        text = valText,
                                        style = if (darkSurface) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displaySmall.copy(brush = savingsBrush),
                                        color = if (darkSurface) Color.White else Color.Unspecified,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_voice_chip"),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenVoice()
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = strings.voiceCommand,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = strings.voiceCommand,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            FilledTonalIconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenPhotoScan()
                                },
                                modifier = Modifier.size(48.dp).testTag("home_scan_photo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DocumentScanner,
                                    contentDescription = strings.scanPhotoAction,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        val currentMonthLabel = remember(language) {
                            val locale = if (language == AppLanguage.BN) java.util.Locale("bn", "BD") else java.util.Locale.US
                            java.text.SimpleDateFormat("MMM yyyy", locale).format(System.currentTimeMillis())
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().testTag("home_starting_balance_banner")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$currentMonthLabel • ${strings.startingBalance}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = CurrencyFormatter.formatOrMask(metrics.openingBalanceBdt, currency, hideAmounts),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MatteSummaryPill(
                                label = strings.income,
                                value = CurrencyFormatter.formatOrMask(metrics.incomeBdt, currency, hideAmounts),
                                icon = Icons.Default.ArrowDownward,
                                accent = incomeColor,
                                modifier = Modifier.weight(1f)
                            )
                            MatteSummaryPill(
                                label = strings.expense,
                                value = CurrencyFormatter.formatOrMask(metrics.expenseBdt, currency, hideAmounts),
                                icon = Icons.Default.ArrowUpward,
                                accent = expenseColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Matte Payment Channels: Cash, Bank, MFS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChannelBalanceCard(
                        title = strings.cash,
                        amount = CurrencyFormatter.formatOrMask(metrics.channels.cashNetBdt, currency, hideAmounts),
                        icon = Icons.Default.Payments,
                        modifier = Modifier.weight(1f)
                    )
                    ChannelBalanceCard(
                        title = strings.bank,
                        amount = CurrencyFormatter.formatOrMask(metrics.channels.bankNetBdt, currency, hideAmounts),
                        icon = Icons.Default.AccountBalance,
                        modifier = Modifier.weight(1f)
                    )
                    ChannelBalanceCard(
                        title = strings.mfs,
                        amount = CurrencyFormatter.formatOrMask(metrics.channels.mfsNetBdt, currency, hideAmounts),
                        icon = Icons.Default.PhoneAndroid,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Responsive Quick Action Strip
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    maxItemsInEachRow = 3
                ) {
                    FilledTonalButton(
                        onClick = { onAddTransaction(TxType.INCOME) },
                        modifier = Modifier.weight(1f).testTag("home_add_income_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp), tint = incomeColor)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.income, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { onAddTransaction(TxType.EXPENSE) },
                        modifier = Modifier.weight(1f).testTag("home_add_tx_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp), tint = expenseColor)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.expense, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onToggleSpeedDial,
                        modifier = Modifier.weight(1f).testTag("home_all_options_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (language == AppLanguage.BN) "সব" else "More", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Matte Shortcuts: Budgets, Talikhata Books & Khata, and Savings Vault
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = onNavigateBudgets,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    strings.navBudgets,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = onNavigateBooks,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        strings.booksTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        if (language == AppLanguage.BN) "$booksCount টি বই" else "$booksCount Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = onNavigateLedger,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    strings.shopTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = onNavigateSavings,
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Savings, contentDescription = null, tint = incomeColor)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        strings.navSavings,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        CurrencyFormatter.formatOrMask(totalSavingsVaultBdt, currency, hideAmounts),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = incomeColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Expandable & Collapsible All Folders Directory (Budgets, Accounts, Books, Loans)
            item {
                HomeFoldersDirectory(
                    language = language,
                    currency = currency,
                    hideAmounts = hideAmounts,
                    budgets = budgets,
                    shopEntries = shopEntries,
                    savingsAccounts = savingsAccounts,
                    books = books,
                    bookEntries = bookEntries,
                    loans = loans,
                    onOpenBudgets = onNavigateBudgets,
                    onOpenShop = onNavigateLedger,
                    onOpenSavings = onNavigateSavings,
                    onOpenBooks = onNavigateBooks,
                    onOpenBook = onOpenBook,
                    onOpenLoans = onNavigateLoans
                )
            }

            // Recent Transactions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.recentTransactions,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (swipeToDeleteEnabled) {
                        Text(
                            text = if (language == AppLanguage.BN) "বামে সোয়াইপ: মুছুন" else "Swipe left: delete",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            when (transactionsState) {
                is UiState.Loading -> {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(transactionsState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val list = transactionsState.data
                    if (list.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.noTransactions,
                                    modifier = Modifier.padding(20.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        items(list.take(25), key = { it.id }) { tx ->
                            SwipeableTransactionCard(
                                tx = tx,
                                language = language,
                                currency = currency,
                                hideAmounts = hideAmounts,
                                swipeToDeleteEnabled = swipeToDeleteEnabled,
                                expenseColor = expenseColor,
                                onRequestDelete = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    pendingDeleteTx = tx
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(76.dp)) }
        }

        // Right-Side IconButton Speed Dial populated by Home '+' icon
        if (speedDialExpanded) {
            BackHandler { onToggleSpeedDial() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (blurLevelDp > 0f) 0.28f else 0.36f))
                    .pointerInput(Unit) {
                        detectTapGestures { onToggleSpeedDial() }
                    }
            )
        }

        AnimatedVisibility(
            visible = speedDialExpanded,
            enter = fadeIn() + slideInVertically { -it / 6 },
            exit = fadeOut() + slideOutVertically { -it / 6 },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 68.dp, end = 16.dp, bottom = 84.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                speedDialEntries.forEach { entry ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSpeedDialAction(entry.option)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSpeedDialAction(entry.option)
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = entry.tint
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("speed_dial_${entry.option.name.lowercase()}")
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = entry.label,
                                tint = entry.tint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteTx != null) {
        val target = pendingDeleteTx!!
        ConfirmDeleteDialog(
            language = language,
            itemLabel = "${target.category} (${CurrencyFormatter.formatOrMask(target.amountBdt, currency, hideAmounts)})",
            onConfirm = {
                onDeleteTransaction(target.id)
                pendingDeleteTx = null
            },
            onDismiss = { pendingDeleteTx = null }
        )
    }
}

@Composable
private fun MatteSummaryPill(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    value,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ChannelBalanceCard(
    title: String,
    amount: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                amount,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTransactionCard(
    tx: FinanceTransaction,
    language: AppLanguage,
    currency: CurrencyCode,
    hideAmounts: Boolean,
    swipeToDeleteEnabled: Boolean,
    expenseColor: Color,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (swipeToDeleteEnabled && value == SwipeToDismissBoxValue.EndToStart) {
                onRequestDelete()
            }
            false
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.30f }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = swipeToDeleteEnabled,
        modifier = modifier,
        backgroundContent = {
            if (swipeToDeleteEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(expenseColor.copy(alpha = 0.18f))
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = expenseColor)
                }
            }
        }
    ) {
        TransactionRowCard(
            tx = tx,
            language = language,
            currency = currency,
            hideAmounts = hideAmounts,
            onDelete = onRequestDelete
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: FinanceTransaction,
    language: AppLanguage,
    currency: CurrencyCode,
    hideAmounts: Boolean = false,
    onDelete: () -> Unit
) {
    val isIncome = tx.txTypeEnum() == TxType.INCOME
    val amountColor = if (isIncome) incomeAccentColor() else expenseAccentColor()
    val channelLabel = when (tx.channelEnum()) {
        PaymentChannel.CASH -> AppStrings.get(language).cash
        PaymentChannel.BANK -> AppStrings.get(language).bank
        PaymentChannel.MFS -> tx.accountLabel ?: AppStrings.get(language).mfs
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(amountColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isIncome) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                    contentDescription = null,
                    tint = amountColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    tx.category,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.note.isNotBlank()) {
                    Text(
                        tx.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "$channelLabel • ${CurrencyFormatter.formatDateTime(tx.txTimeMillis, language)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (hideAmounts) {
                        (if (isIncome) "+" else "-") + CurrencyFormatter.maskAmount(currency)
                    } else {
                        (if (isIncome) "+" else "-") + CurrencyFormatter.format(tx.amountBdt, currency)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = amountColor,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
