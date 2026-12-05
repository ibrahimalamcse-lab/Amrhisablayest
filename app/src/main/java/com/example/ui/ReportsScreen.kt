package com.example.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.export.ExportManager
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.FinanceTransaction
import com.example.model.LoanDirection
import com.example.model.LoanRecord
import com.example.model.ReportPeriod
import com.example.model.ShopEntry
import com.example.model.ShopEntryType
import com.example.model.TxType
import com.example.model.UiState
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.ui.theme.isDarkSurface
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import com.example.viewmodel.SummaryMetrics
import java.util.Calendar
import java.util.Locale

private data class CategoryBreakdownEntry(
    val category: String,
    val totalBdt: Double,
    val count: Int,
    val percent: Float
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    language: AppLanguage,
    currency: CurrencyCode,
    darkTheme: Boolean,
    hideScreenshotAmounts: Boolean = false,
    onToggleHideScreenshotAmounts: (Boolean) -> Unit = {},
    transactionsState: UiState<List<FinanceTransaction>>,
    loansState: UiState<List<LoanRecord>>,
    shopState: UiState<List<ShopEntry>>,
    totalSavingsVaultBdt: Double = 0.0,
    activeBooksCount: Int = 0,
    filterFn: (List<FinanceTransaction>, ReportPeriod, Long, Long) -> List<FinanceTransaction>,
    metricsFn: (List<FinanceTransaction>) -> SummaryMetrics,
    onOpenVoice: () -> Unit = {},
    onOpenPhotoScan: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings.get(language)
    var selectedPeriod by remember { mutableStateOf(ReportPeriod.MONTHLY) }
    var customStart by remember { mutableLongStateOf(System.currentTimeMillis() - 30L * 86_400_000L) }
    var customEnd by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val allTxs = (transactionsState as? UiState.Success)?.data.orEmpty()
    val filteredTxs = remember(allTxs, selectedPeriod, customStart, customEnd) {
        filterFn(allTxs, selectedPeriod, customStart, customEnd)
    }
    val metrics = remember(filteredTxs) { metricsFn(filteredTxs) }

    val expenseBreakdown = remember(filteredTxs) {
        val expenses = filteredTxs.filter { it.txTypeEnum() == TxType.EXPENSE }
        val total = expenses.sumOf { it.amountBdt }.coerceAtLeast(1.0)
        expenses.groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountBdt }
                CategoryBreakdownEntry(
                    category = cat,
                    totalBdt = sum,
                    count = list.size,
                    percent = ((sum / total) * 100.0).toFloat()
                )
            }
            .sortedByDescending { it.totalBdt }
    }

    val incomeBreakdown = remember(filteredTxs) {
        val incomes = filteredTxs.filter { it.txTypeEnum() == TxType.INCOME }
        val total = incomes.sumOf { it.amountBdt }.coerceAtLeast(1.0)
        incomes.groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountBdt }
                CategoryBreakdownEntry(
                    category = cat,
                    totalBdt = sum,
                    count = list.size,
                    percent = ((sum / total) * 100.0).toFloat()
                )
            }
            .sortedByDescending { it.totalBdt }
    }

    val allLoans = (loansState as? UiState.Success)?.data.orEmpty()
    val allShop = (shopState as? UiState.Success)?.data.orEmpty()

    val receivableTotalBdt = remember(allLoans) {
        allLoans.filter { !it.settled && it.directionEnum() == LoanDirection.LENT }.sumOf { it.remainingBdt() }
    }
    val payableTotalBdt = remember(allLoans) {
        allLoans.filter { !it.settled && it.directionEnum() == LoanDirection.BORROWED }.sumOf { it.remainingBdt() }
    }
    val shopSaleTotalBdt = remember(allShop) {
        allShop.filter { it.entryTypeEnum() == ShopEntryType.CASH_SALE }.sumOf { it.amountBdt }
    }
    val shopBuyTotalBdt = remember(allShop) {
        allShop.filter { it.entryTypeEnum() == ShopEntryType.CASH_BUY }.sumOf { it.amountBdt }
    }
    val shopDueTotalBdt = remember(allShop) {
        allShop.filter { it.entryTypeEnum() == ShopEntryType.DUE && !it.settled }.sumOf { it.remainingBdt() }
    }

    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val darkSurface = isDarkSurface()
    val titleBrush = remember(primaryColor, tertiaryColor) {
        Brush.linearGradient(colors = listOf(primaryColor, tertiaryColor))
    }

    val chartPalette = remember(darkTheme) {
        if (darkTheme) {
            listOf(
                Color(0xFF5CE0A8),
                Color(0xFFFFD166),
                Color(0xFF67D7DF),
                Color(0xFFFF9671),
                Color(0xFFB39DFF),
                Color(0xFFFF7EB6),
                Color(0xFF78A9FF)
            )
        } else {
            listOf(
                Color(0xFF145C46),
                Color(0xFFB77B14),
                Color(0xFF0E626B),
                Color(0xFFA64B32),
                Color(0xFF5A5EA6),
                Color(0xFFBE185D),
                Color(0xFF1D4ED8)
            )
        }
    }

    val pickDate: (Long, (Long) -> Unit) -> Unit = { initial, onPicked ->
        val cal = Calendar.getInstance().apply { timeInMillis = initial }
        DatePickerDialog(
            context,
            { _, y, m, d ->
                val out = Calendar.getInstance().apply { set(y, m, d, 0, 0, 0) }
                onPicked(out.timeInMillis)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val buildReportPng: () -> ByteArray = {
        val cashInText = CurrencyFormatter.formatOrMask(metrics.channels.cashInBdt, currency, hideScreenshotAmounts)
        val cashOutText = CurrencyFormatter.formatOrMask(metrics.channels.cashOutBdt, currency, hideScreenshotAmounts)
        val bankInText = CurrencyFormatter.formatOrMask(metrics.channels.bankInBdt, currency, hideScreenshotAmounts)
        val bankOutText = CurrencyFormatter.formatOrMask(metrics.channels.bankOutBdt, currency, hideScreenshotAmounts)
        val mfsInText = CurrencyFormatter.formatOrMask(metrics.channels.mfsInBdt, currency, hideScreenshotAmounts)
        val mfsOutText = CurrencyFormatter.formatOrMask(metrics.channels.mfsOutBdt, currency, hideScreenshotAmounts)
        val lines = mutableListOf(
            "Period: ${selectedPeriod.labelEn} (${filteredTxs.size} transactions)",
            "Cash -> In: $cashInText | Out: $cashOutText",
            "Bank -> In: $bankInText | Out: $bankOutText",
            "MFS  -> In: $mfsInText | Out: $mfsOutText",
            ""
        )
        if (expenseBreakdown.isNotEmpty()) {
            lines.add("Expense Categories:")
            expenseBreakdown.take(6).forEach { entry ->
                lines.add("• ${entry.category} (${String.format("%.1f", entry.percent)}%): ${CurrencyFormatter.formatOrMask(entry.totalBdt, currency, hideScreenshotAmounts)}")
            }
            lines.add("")
        }
        if (incomeBreakdown.isNotEmpty()) {
            lines.add("Income Categories:")
            incomeBreakdown.take(4).forEach { entry ->
                lines.add("• ${entry.category} (${String.format("%.1f", entry.percent)}%): ${CurrencyFormatter.formatOrMask(entry.totalBdt, currency, hideScreenshotAmounts)}")
            }
        }
        ExportManager.buildReportScreenshotPng(
            title = "${selectedPeriod.labelEn} Financial Report",
            subtitle = "Amar Hishab • ${CurrencyFormatter.formatDate(System.currentTimeMillis(), language)}",
            highlights = listOf(
                strings.income to CurrencyFormatter.formatOrMask(metrics.incomeBdt, currency, hideScreenshotAmounts),
                strings.expense to CurrencyFormatter.formatOrMask(metrics.expenseBdt, currency, hideScreenshotAmounts),
                strings.savings to CurrencyFormatter.formatOrMask(metrics.savingsBdt, currency, hideScreenshotAmounts),
                "Entries" to "${filteredTxs.size}"
            ),
            bodyLines = lines,
            darkTheme = darkTheme
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.reportsTitle,
                    style = if (darkSurface) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineMedium.copy(brush = titleBrush),
                    color = if (darkSurface) Color.White else Color.Unspecified,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenCalculator,
                        modifier = Modifier.size(48.dp).testTag("open_calculator_button")
                    ) {
                        Icon(
                            Icons.Default.Calculate,
                            contentDescription = strings.calculatorTitle,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onOpenPhotoScan,
                        modifier = Modifier.size(48.dp).testTag("tab_scan_button_4")
                    ) {
                        Icon(
                            Icons.Default.DocumentScanner,
                            contentDescription = strings.scanPhotoAction,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onOpenVoice,
                        modifier = Modifier.size(48.dp).testTag("tab_voice_button_4")
                    ) {
                        Icon(
                            Icons.Default.Mic,
                            contentDescription = strings.voiceCommand,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Responsive Period Chips
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ReportPeriod.entries.forEach { p ->
                    FilterChip(
                        selected = selectedPeriod == p,
                        onClick = { selectedPeriod = p },
                        label = { Text(if (language == AppLanguage.BN) p.labelBn else p.labelEn, maxLines = 1) }
                    )
                }
            }
        }

        if (selectedPeriod == ReportPeriod.CUSTOM) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pickDate(customStart) { customStart = it } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(CurrencyFormatter.formatDate(customStart, language), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { pickDate(customEnd) { customEnd = it } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(CurrencyFormatter.formatDate(customEnd, language), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Hero Income / Expense / Savings Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(strings.income, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CurrencyFormatter.format(metrics.incomeBdt, currency),
                                color = incomeColor,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.expense, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CurrencyFormatter.format(metrics.expenseBdt, currency),
                                color = expenseColor,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(strings.savings, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                CurrencyFormatter.format(metrics.savingsBdt, currency),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (expenseBreakdown.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val totalExp = expenseBreakdown.sumOf { it.totalBdt }.coerceAtLeast(1.0)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Canvas(modifier = Modifier.size(116.dp)) {
                                val stroke = Stroke(width = 24f, cap = StrokeCap.Butt)
                                var startAngle = -90f
                                expenseBreakdown.take(7).forEachIndexed { idx, entry ->
                                    val sweep = ((entry.totalBdt / totalExp) * 360f).toFloat()
                                    drawArc(
                                        color = chartPalette[idx % chartPalette.size],
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = Offset(12f, 12f),
                                        size = Size(size.width - 24f, size.height - 24f),
                                        style = stroke
                                    )
                                    startAngle += sweep
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                expenseBreakdown.take(5).forEachIndexed { idx, entry ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            "● ${entry.category}",
                                            color = chartPalette[idx % chartPalette.size],
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                                        )
                                        Text(
                                            "${String.format("%.0f", entry.percent)}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Monthly Interactive Calendar View (shows Income & Expense per day across all months)
        item {
            ReportCalendarCard(
                allTransactions = allTxs,
                language = language,
                currency = currency,
                hideAmounts = hideScreenshotAmounts
            )
        }

        // Expense Category Breakdown Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("expense_category_breakdown_card")
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Category, contentDescription = null, tint = expenseColor, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${strings.expense} — ${strings.categoryBreakdown}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (expenseBreakdown.isEmpty()) {
                        Text(
                            if (language == AppLanguage.BN) "এই সময়ে কোনো ব্যয়ের হিসাব নেই।" else "No expenses recorded in this period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        expenseBreakdown.forEachIndexed { idx, entry ->
                            BreakdownProgressRow(
                                name = entry.category,
                                countLabel = if (language == AppLanguage.BN) "${entry.count} টি এন্ট্রি" else "${entry.count} entries",
                                amountText = CurrencyFormatter.format(entry.totalBdt, currency),
                                percent = entry.percent,
                                barColor = chartPalette[idx % chartPalette.size]
                            )
                        }
                    }
                }
            }
        }

        // Income Category Breakdown Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("income_category_breakdown_card")
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Category, contentDescription = null, tint = incomeColor, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${strings.income} — ${strings.categoryBreakdown}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (incomeBreakdown.isEmpty()) {
                        Text(
                            if (language == AppLanguage.BN) "এই সময়ে কোনো আয়ের হিসাব নেই।" else "No income recorded in this period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        incomeBreakdown.forEachIndexed { idx, entry ->
                            BreakdownProgressRow(
                                name = entry.category,
                                countLabel = if (language == AppLanguage.BN) "${entry.count} টি এন্ট্রি" else "${entry.count} entries",
                                amountText = CurrencyFormatter.format(entry.totalBdt, currency),
                                percent = entry.percent,
                                barColor = if (idx == 0) incomeColor else chartPalette[(idx + 2) % chartPalette.size]
                            )
                        }
                    }
                }
            }
        }

        // Payment Channel Breakdown (Cash, Bank, MFS)
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("channel_breakdown_card")
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.channelBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    ChannelBreakdownRow(
                        label = strings.cash,
                        icon = Icons.Default.Payments,
                        inBdt = metrics.channels.cashInBdt,
                        outBdt = metrics.channels.cashOutBdt,
                        netBdt = metrics.channels.cashNetBdt,
                        currency = currency
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ChannelBreakdownRow(
                        label = strings.bank,
                        icon = Icons.Default.AccountBalance,
                        inBdt = metrics.channels.bankInBdt,
                        outBdt = metrics.channels.bankOutBdt,
                        netBdt = metrics.channels.bankNetBdt,
                        currency = currency
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ChannelBreakdownRow(
                        label = strings.mfs,
                        icon = Icons.Default.PhoneAndroid,
                        inBdt = metrics.channels.mfsInBdt,
                        outBdt = metrics.channels.mfsOutBdt,
                        netBdt = metrics.channels.mfsNetBdt,
                        currency = currency
                    )
                }
            }
        }

        // Loans & Shop Breakdown Overview
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("ledger_breakdown_card")
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.ledgerSummary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    LedgerOverviewLine(
                        title = if (language == AppLanguage.BN) "পাওনা (দেওয়া টাকা)" else "Receivable (Lent)",
                        value = CurrencyFormatter.format(receivableTotalBdt, currency),
                        valueColor = incomeColor
                    )
                    LedgerOverviewLine(
                        title = if (language == AppLanguage.BN) "দেনা (নেওয়া ঋণ)" else "Payable (Borrowed)",
                        value = CurrencyFormatter.format(payableTotalBdt, currency),
                        valueColor = expenseColor
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LedgerOverviewLine(
                        title = if (language == AppLanguage.BN) "দোকানে নগদ বিক্রি" else "Shop Cash Sales",
                        value = CurrencyFormatter.format(shopSaleTotalBdt, currency),
                        valueColor = incomeColor
                    )
                    LedgerOverviewLine(
                        title = if (language == AppLanguage.BN) "দোকানের কেনা / খরচ" else "Shop Cash Buys / Expenses",
                        value = CurrencyFormatter.format(shopBuyTotalBdt, currency),
                        valueColor = expenseColor
                    )
                    LedgerOverviewLine(
                        title = if (language == AppLanguage.BN) "ক্রেতার বকেয়া (বাকি)" else "Pending Customer Dues",
                        value = CurrencyFormatter.format(shopDueTotalBdt, currency),
                        valueColor = MaterialTheme.colorScheme.tertiary
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LedgerOverviewLine(
                        title = strings.savingsVaultTitle,
                        value = CurrencyFormatter.format(totalSavingsVaultBdt, currency),
                        valueColor = incomeColor
                    )
                    LedgerOverviewLine(
                        title = strings.booksTitle,
                        value = if (language == AppLanguage.BN) "$activeBooksCount টি বই" else "$activeBooksCount Books",
                        valueColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Export PNG Screenshot & XLSX Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = hideScreenshotAmounts,
                    onClick = { onToggleHideScreenshotAmounts(!hideScreenshotAmounts) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (hideScreenshotAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = strings.hideScreenshotAmountsLabel,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(strings.hideScreenshotAmountsLabel, maxLines = 1) },
                    modifier = Modifier.testTag("report_hide_screenshot_chip")
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            ExportManager.saveToDownloads(context, "AmarHishab_Report_${System.currentTimeMillis()}.png", "image/png", buildReportPng())
                                .onSuccess { onMessage("Saved PNG: $it") }
                                .onFailure { onMessage(it.localizedMessage ?: "Export failed") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.saveScreenshot, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            ExportManager.shareFile(context, "report.png", "image/png", buildReportPng(), strings.shareScreenshot)
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.shareScreenshot, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Button(
                    onClick = {
                        val xlsx = ExportManager.buildTransactionsXlsx(selectedPeriod.labelEn, filteredTxs, currency)
                        ExportManager.openGeneratedFile(
                            context,
                            "report_${selectedPeriod.name.lowercase()}.xlsx",
                            ExportManager.XLSX_MIME,
                            xlsx,
                            strings.openXlsx
                        ).onFailure {
                            onMessage(
                                if (language == AppLanguage.BN) "XLSX খোলার অ্যাপ পাওয়া যায়নি — Save বা Share ব্যবহার করুন"
                                else "No spreadsheet app found to open XLSX — try Save or Share"
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.openXlsx, maxLines = 1)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val xlsx = ExportManager.buildTransactionsXlsx(selectedPeriod.labelEn, filteredTxs, currency)
                            ExportManager.saveToDownloadsWithUri(
                                context,
                                "AmarHishab_${selectedPeriod.name}_${System.currentTimeMillis()}.xlsx",
                                ExportManager.XLSX_MIME,
                                xlsx
                            ).onSuccess { res -> onMessage("Saved XLSX: ${res.displayPath}") }
                                .onFailure { onMessage(it.localizedMessage ?: "Export failed") }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.saveXlsx, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            val xlsx = ExportManager.buildTransactionsXlsx(selectedPeriod.labelEn, filteredTxs, currency)
                            ExportManager.shareFile(
                                context,
                                "report_${selectedPeriod.name.lowercase()}.xlsx",
                                ExportManager.XLSX_MIME,
                                xlsx,
                                strings.shareXlsx
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.shareXlsx, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@Composable
private fun BreakdownProgressRow(
    name: String,
    countLabel: String,
    amountText: String,
    percent: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(countLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(amountText, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("${String.format("%.1f", percent)}%", style = MaterialTheme.typography.labelSmall, color = barColor)
            }
        }
        LinearProgressIndicator(
            progress = { (percent / 100f).coerceIn(0f, 1f) },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun ChannelBreakdownRow(
    label: String,
    icon: ImageVector,
    inBdt: Double,
    outBdt: Double,
    netBdt: Double,
    currency: CurrencyCode
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(
                CurrencyFormatter.format(netBdt, currency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "+${CurrencyFormatter.format(inBdt, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = incomeAccentColor()
            )
            Text(
                "-${CurrencyFormatter.format(outBdt, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = expenseAccentColor()
            )
        }
    }
}

@Composable
private fun LedgerOverviewLine(
    title: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
    }
}
