package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.FinanceTransaction
import com.example.model.TxType
import com.example.ui.theme.expenseAccentColor
import com.example.ui.theme.incomeAccentColor
import com.example.util.AppStrings
import com.example.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class CalendarDaySummary(
    val dayOfMonth: Int,
    val incomeBdt: Double = 0.0,
    val expenseBdt: Double = 0.0,
    val transactions: List<FinanceTransaction> = emptyList()
)

fun aggregateCalendarMonthDays(
    transactions: List<FinanceTransaction>,
    year: Int,
    monthZeroBased: Int
): Map<Int, CalendarDaySummary> {
    val grouped = mutableMapOf<Int, MutableList<FinanceTransaction>>()
    val cal = Calendar.getInstance()
    transactions.forEach { tx ->
        cal.timeInMillis = tx.txTimeMillis
        if (cal.get(Calendar.YEAR) == year && cal.get(Calendar.MONTH) == monthZeroBased) {
            val dom = cal.get(Calendar.DAY_OF_MONTH)
            grouped.getOrPut(dom) { mutableListOf() }.add(tx)
        }
    }
    return grouped.mapValues { (day, list) ->
        var inc = 0.0
        var exp = 0.0
        list.forEach { tx ->
            if (tx.txTypeEnum() == TxType.INCOME) inc += tx.amountBdt else exp += tx.amountBdt
        }
        CalendarDaySummary(
            dayOfMonth = day,
            incomeBdt = inc,
            expenseBdt = exp,
            transactions = list.sortedByDescending { it.txTimeMillis }
        )
    }
}

fun formatCalendarCompactAmount(amountBdt: Double, currency: CurrencyCode): String {
    val value = abs(CurrencyFormatter.fromBdt(amountBdt, currency))
    if (value < 0.01) return "${currency.symbol}0"
    val numText = when {
        value >= 10_000_000.0 -> String.format(Locale.US, "%.0fM", value / 1_000_000.0)
        value >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0).replace(".0M", "M")
        value >= 10_000.0 -> String.format(Locale.US, "%.0fk", value / 1_000.0)
        value >= 1_000.0 -> {
            val k = value / 1_000.0
            if (k % 1.0 < 0.05) String.format(Locale.US, "%.0fk", k) else String.format(Locale.US, "%.1fk", k)
        }
        value >= 10.0 || value % 1.0 == 0.0 -> String.format(Locale.US, "%.0f", value)
        else -> String.format(Locale.US, "%.1f", value)
    }
    return "${currency.symbol}$numText"
}

@Composable
fun ReportCalendarCard(
    allTransactions: List<FinanceTransaction>,
    language: AppLanguage,
    currency: CurrencyCode,
    hideAmounts: Boolean = false
) {
    val strings = AppStrings.get(language)
    val incomeColor = incomeAccentColor()
    val expenseColor = expenseAccentColor()

    val nowCal = remember { Calendar.getInstance() }
    val todayYear = nowCal.get(Calendar.YEAR)
    val todayMonth = nowCal.get(Calendar.MONTH)
    val todayDom = nowCal.get(Calendar.DAY_OF_MONTH)

    var selectedYear by remember { mutableIntStateOf(todayYear) }
    var selectedMonth by remember { mutableIntStateOf(todayMonth) }
    var selectedDay by remember { mutableStateOf<Int?>(todayDom) }

    val dayMap = remember(allTransactions, selectedYear, selectedMonth) {
        aggregateCalendarMonthDays(allTransactions, selectedYear, selectedMonth)
    }

    val monthIncomeBdt = remember(dayMap) { dayMap.values.sumOf { it.incomeBdt } }
    val monthExpenseBdt = remember(dayMap) { dayMap.values.sumOf { it.expenseBdt } }

    val monthMeta = remember(selectedYear, selectedMonth) {
        val c = Calendar.getInstance().apply {
            set(Calendar.YEAR, selectedYear)
            set(Calendar.MONTH, selectedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDayOffset = c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        Triple(c.timeInMillis, firstDayOffset.coerceIn(0, 6), daysInMonth)
    }

    val monthLabel = remember(monthMeta.first, language) {
        val locale = if (language == AppLanguage.BN) Locale("bn", "BD") else Locale.US
        SimpleDateFormat("MMMM yyyy", locale).format(monthMeta.first)
    }

    val weekdayHeaders = remember(language) {
        if (language == AppLanguage.BN) listOf("রবি", "সোম", "মঙ্গ", "বুধ", "বৃহ", "শুক্র", "শনি")
        else listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    }

    fun stepMonth(delta: Int) {
        val c = Calendar.getInstance().apply {
            set(Calendar.YEAR, selectedYear)
            set(Calendar.MONTH, selectedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        selectedYear = c.get(Calendar.YEAR)
        selectedMonth = c.get(Calendar.MONTH)
        selectedDay = if (selectedYear == todayYear && selectedMonth == todayMonth) todayDom else null
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("report_calendar_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header & Month Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.calendarViewTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { stepMonth(-1) },
                        modifier = Modifier.size(48.dp).testTag("calendar_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous month"
                        )
                    }
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    IconButton(
                        onClick = { stepMonth(1) },
                        modifier = Modifier.size(48.dp).testTag("calendar_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next month"
                        )
                    }
                }
            }

            // Month Income / Expense Summary Strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(strings.income, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CurrencyFormatter.formatOrMask(monthIncomeBdt, currency, hideAmounts),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = incomeColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(strings.expense, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CurrencyFormatter.formatOrMask(monthExpenseBdt, currency, hideAmounts),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = expenseColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(strings.savings, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = CurrencyFormatter.formatOrMask(monthIncomeBdt - monthExpenseBdt, currency, hideAmounts),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Weekday Header Row
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdayHeaders.forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-Column Month Grid
            val leadingBlanks = monthMeta.second
            val totalDays = monthMeta.third
            val totalCells = ((leadingBlanks + totalDays + 6) / 7) * 7
            val rowCount = totalCells / 7

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 0 until rowCount) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (c in 0 until 7) {
                            val cellIndex = r * 7 + c
                            val dayNum = cellIndex - leadingBlanks + 1
                            if (dayNum < 1 || dayNum > totalDays) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .heightIn(min = 64.dp)
                                )
                            } else {
                                val summary = dayMap[dayNum]
                                val isToday = selectedYear == todayYear && selectedMonth == todayMonth && dayNum == todayDom
                                val isSelected = selectedDay == dayNum
                                val incBdt = summary?.incomeBdt ?: 0.0
                                val expBdt = summary?.expenseBdt ?: 0.0
                                val hasInc = incBdt > 0.0
                                val hasExp = expBdt > 0.0
                                val hasActivity = summary != null && (hasInc || hasExp || summary.transactions.isNotEmpty())

                                val cellBg = when {
                                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                    hasActivity -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    else -> MaterialTheme.colorScheme.surface
                                }
                                val borderColor = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isToday -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .heightIn(min = 64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(cellBg)
                                        .border(
                                            width = if (isSelected || isToday) 1.5.dp else 0.6.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedDay = if (selectedDay == dayNum) null else dayNum
                                        }
                                        .padding(horizontal = 2.dp, vertical = 4.dp)
                                        .testTag("calendar_day_$dayNum"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            style = LocalTextStyle.current.copy(
                                                fontSize = 11.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false)
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isToday) {
                                            Spacer(Modifier.width(2.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                    if (hasActivity) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            val incText = if (hideAmounts) "+••" else "+${formatCalendarCompactAmount(incBdt, currency)}"
                                            val expText = if (hideAmounts) "-••" else "-${formatCalendarCompactAmount(expBdt, currency)}"
                                            CalendarCellAmountChip(
                                                text = incText,
                                                color = if (hasInc) incomeColor else incomeColor.copy(alpha = 0.55f),
                                                emphasized = hasInc,
                                                tag = "calendar_day_${dayNum}_income"
                                            )
                                            CalendarCellAmountChip(
                                                text = expText,
                                                color = if (hasExp) expenseColor else expenseColor.copy(alpha = 0.55f),
                                                emphasized = hasExp,
                                                tag = "calendar_day_${dayNum}_expense"
                                            )
                                        }
                                    } else {
                                        Spacer(Modifier.height(2.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (dayMap.isEmpty() && allTransactions.isNotEmpty()) {
                val latestTx = remember(allTransactions) { allTransactions.maxByOrNull { it.txTimeMillis } }
                if (latestTx != null) {
                    val latestCal = remember(latestTx) {
                        Calendar.getInstance().apply { timeInMillis = latestTx.txTimeMillis }
                    }
                    val latestLabel = remember(latestTx, language) {
                        val locale = if (language == AppLanguage.BN) Locale("bn", "BD") else Locale.US
                        SimpleDateFormat("MMM yyyy", locale).format(latestTx.txTimeMillis)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                selectedYear = latestCal.get(Calendar.YEAR)
                                selectedMonth = latestCal.get(Calendar.MONTH)
                                selectedDay = latestCal.get(Calendar.DAY_OF_MONTH)
                            },
                            modifier = Modifier.testTag("calendar_jump_latest")
                        ) {
                            Text(
                                text = if (language == AppLanguage.BN) {
                                    "সর্বশেষ এন্ট্রি দেখুন ($latestLabel)"
                                } else {
                                    "Jump to latest entries ($latestLabel)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Selected Day Transaction Breakdown
            AnimatedVisibility(visible = selectedDay != null) {
                val dom = selectedDay ?: return@AnimatedVisibility
                val summary = dayMap[dom]
                val dayMillis = remember(selectedYear, selectedMonth, dom) {
                    Calendar.getInstance().apply {
                        set(Calendar.YEAR, selectedYear)
                        set(Calendar.MONTH, selectedMonth)
                        set(Calendar.DAY_OF_MONTH, dom)
                    }.timeInMillis
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("calendar_selected_day_detail")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = CurrencyFormatter.formatDate(dayMillis, language),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (summary != null) {
                                Text(
                                    text = "+${CurrencyFormatter.formatOrMask(summary.incomeBdt, currency, hideAmounts)}  /  -${CurrencyFormatter.formatOrMask(summary.expenseBdt, currency, hideAmounts)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (summary == null || summary.transactions.isEmpty()) {
                            Text(
                                text = strings.noEntriesForDay,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            summary.transactions.forEach { tx ->
                                val isInc = tx.txTypeEnum() == TxType.INCOME
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = tx.category,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val subtitle = listOfNotNull(
                                            tx.channelEnum().let { if (language == AppLanguage.BN) it.labelBn else it.labelEn },
                                            tx.note.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ")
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
                                    Text(
                                        text = "${if (isInc) "+" else "-"}${CurrencyFormatter.formatOrMask(tx.amountBdt, currency, hideAmounts)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isInc) incomeColor else expenseColor,
                                        maxLines = 1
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

@Composable
private fun CalendarCellAmountChip(
    text: String,
    color: Color,
    emphasized: Boolean,
    tag: String
) {
    val fontSp = when {
        text.length >= 8 -> 6.5.sp
        text.length == 7 -> 7.0.sp
        text.length == 6 -> 7.5.sp
        else -> 8.2.sp
    }
    val lineHeightSp = (fontSp.value + 1.5f).sp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(if (emphasized) color.copy(alpha = 0.12f) else Color.Transparent)
            .padding(horizontal = 1.dp, vertical = 1.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = LocalTextStyle.current.copy(
                fontSize = fontSp,
                lineHeight = lineHeightSp,
                letterSpacing = (-0.25).sp,
                fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = color,
            softWrap = false,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

