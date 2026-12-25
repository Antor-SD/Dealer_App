package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DealerProfile
import com.example.data.DuePayment
import com.example.data.FormatUtils
import com.example.data.Memo
import com.example.data.MemoExportHelper
import com.example.data.ModelDateBreakdown
import com.example.ui.components.MetricCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.DealerTheme

@Composable
fun ReportsScreen(
    profile: DealerProfile,
    memos: List<Memo>,
    payments: List<DuePayment>,
    openCommissionInitially: Boolean = false,
    onConsumeCommissionTrigger: () -> Unit = {},
    onOpenMemo: (Memo) -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(if (openCommissionInitially) 2 else 0) } // 0 = Daily, 1 = Monthly, 2 = Commission
    var selectedDateKey by remember { mutableStateOf(FormatUtils.todayDateKey()) }
    var selectedMonthKey by remember { mutableStateOf(FormatUtils.currentMonthKey()) }

    androidx.compose.runtime.LaunchedEffect(openCommissionInitially) {
        if (openCommissionInitially) {
            mode = 2
            onConsumeCommissionTrigger()
        }
    }

    val filteredMemos = remember(memos, mode, selectedDateKey, selectedMonthKey) {
        if (mode == 0) memos.filter { it.dateKey == selectedDateKey }
        else memos.filter { it.monthKey == selectedMonthKey }
    }
    val filteredPayments = remember(payments, mode, selectedDateKey, selectedMonthKey) {
        if (mode == 0) payments.filter { it.dateKey == selectedDateKey }
        else payments.filter { it.monthKey == selectedMonthKey }
    }

    val reportTotals = remember(filteredMemos, filteredPayments) {
        ReportTotals(
            totalSales = filteredMemos.sumOf { it.grandTotal },
            totalProfit = filteredMemos.sumOf { it.totalProfit },
            cashSalesPaid = filteredMemos.sumOf { it.paidAmount },
            dueCollected = filteredPayments.sumOf { it.amount },
            newDueGiven = filteredMemos.sumOf { it.dueAmount },
            unitsSold = filteredMemos.sumOf { it.totalUnits },
        )
    }
    val totalSales = reportTotals.totalSales
    val totalProfit = reportTotals.totalProfit
    val cashSalesPaid = reportTotals.cashSalesPaid
    val dueCollected = reportTotals.dueCollected
    val newDueGiven = reportTotals.newDueGiven
    val unitsSold = reportTotals.unitsSold

    val periodLabel = remember(mode, selectedDateKey, selectedMonthKey) {
        if (mode == 0) FormatUtils.formatDateKeyBn(selectedDateKey)
        else FormatUtils.formatMonthKeyBn(selectedMonthKey)
    }

    // Build chart series from frozen memo snapshots
    val chartBars: List<Pair<String, Long>> = remember(memos, mode, selectedDateKey, selectedMonthKey) {
        val byDate = memos.groupBy { it.dateKey }.mapValues { e -> e.value.sumOf { it.grandTotal } }
        if (mode == 0) {
            FormatUtils.last7DateKeys(selectedDateKey).map { dk ->
                FormatUtils.shortDayLabel(dk) to (byDate[dk] ?: 0L)
            }
        } else {
            FormatUtils.daysInMonthKeys(selectedMonthKey).map { dk ->
                FormatUtils.shortDayLabel(dk) to (byDate[dk] ?: 0L)
            }
        }
    }

    // Model-wise breakdown strictly from frozen memo line-item snapshots
    val modelBreakdownRows: List<ModelDateBreakdown> = remember(filteredMemos) {
        val grouped = linkedMapOf<String, MutableList<Pair<String, com.example.data.MemoLineItem>>>()
        filteredMemos.forEach { memo ->
            memo.items.forEach { line ->
                grouped.getOrPut(line.displayName) { mutableListOf() }.add(memo.dateKey to line)
            }
        }
        grouped.map { (name, entries) ->
            val byDate = mutableMapOf<String, Long>()
            var totalQty = 0L
            var totalAmt = 0L
            var totalProf = 0L
            entries.forEach { (dk, item) ->
                byDate[dk] = (byDate[dk] ?: 0L) + item.quantity
                totalQty += item.quantity
                totalAmt += item.lineTotal
                totalProf += item.lineProfit
            }
            ModelDateBreakdown(
                modelName = name,
                totalQty = totalQty,
                totalSales = totalAmt,
                totalProfit = totalProf,
                qtyByDate = byDate,
            )
        }.sortedWith(compareByDescending<ModelDateBreakdown> { it.totalQty }.thenByDescending { it.totalSales })
    }

    val activeSaleDates: List<String> = remember(filteredMemos) {
        filteredMemos.map { it.dateKey }.distinct().sorted()
    }

    // Top-selling models strictly from frozen memo line-item snapshots
    val topModels = remember(modelBreakdownRows) {
        modelBreakdownRows
            .sortedByDescending { it.totalSales }
            .take(6)
            .map { Triple(it.modelName, it.totalQty, it.totalSales) }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 840.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        item {
            Column {
                Text(
                    text = "সেল রিপোর্ট",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                StatusPill(
                    text = "পুরোনো মেমোর সংরক্ষিত দাম থেকে হিসাবকৃত",
                    containerColor = DealerTheme.finance.infoBg,
                    contentColor = DealerTheme.finance.info,
                    icon = Icons.Rounded.Lock,
                )
            }
        }

        // Daily / Monthly / Commission Segmented Toggle
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_mode_toggle"),
            ) {
                SegmentedButton(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 3),
                ) { Text("দৈনিক", maxLines = 1) }
                SegmentedButton(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 3),
                ) { Text("মাসিক", maxLines = 1) }
                SegmentedButton(
                    selected = mode == 2,
                    onClick = { mode = 2 },
                    shape = SegmentedButtonDefaults.itemShape(2, 3),
                ) { Text("কমিশন", maxLines = 1) }
            }
        }

        // Date / Month stepper
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = {
                            if (mode == 0) selectedDateKey = FormatUtils.dateKeyFromOffset(-1, selectedDateKey)
                            else selectedMonthKey = FormatUtils.monthKeyFromOffset(-1, selectedMonthKey)
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "আগের")
                    }
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(
                        onClick = {
                            if (mode == 0) selectedDateKey = FormatUtils.dateKeyFromOffset(1, selectedDateKey)
                            else selectedMonthKey = FormatUtils.monthKeyFromOffset(1, selectedMonthKey)
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "পরের")
                    }
                }
            }
        }

        // Dedicated Commission Section (when mode == 2)
        if (mode == 2) {
            item(contentType = "commission_section") {
                CommissionReportSection(
                    monthKey = selectedMonthKey,
                    monthLabel = periodLabel,
                    monthMemos = filteredMemos,
                    onOpenMemo = onOpenMemo,
                    onNotify = onNotify,
                )
            }
        } else {
        // KPI Grid (4-column on PC, 2x2 on phones)
        item {
            if (isWide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard(
                        label = "মোট বিক্রি",
                        value = FormatUtils.formatTaka(totalSales),
                        subtitle = "${filteredMemos.size} টি মেমো",
                        icon = Icons.Rounded.ReceiptLong,
                        tint = MaterialTheme.colorScheme.primary,
                        tintBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "মোট লাভ",
                        value = FormatUtils.formatTaka(totalProfit),
                        subtitle = "লকড রেট অনুযায়ী",
                        icon = Icons.Rounded.TrendingUp,
                        tint = DealerTheme.finance.profit,
                        tintBg = DealerTheme.finance.profitBg,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "মোট নগদ আদায়",
                        value = FormatUtils.formatTaka(cashSalesPaid + dueCollected),
                        subtitle = "বাকি আদায়: ${FormatUtils.formatTaka(dueCollected)}",
                        icon = Icons.Rounded.Payments,
                        tint = DealerTheme.finance.info,
                        tintBg = DealerTheme.finance.infoBg,
                        modifier = Modifier.weight(1f),
                    )
                    MetricCard(
                        label = "নতুন বাকি",
                        value = FormatUtils.formatTaka(newDueGiven),
                        subtitle = "বিক্রিত ফোন: $unitsSold টি",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        tint = DealerTheme.finance.due,
                        tintBg = DealerTheme.finance.dueBg,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            label = "মোট বিক্রি",
                            value = FormatUtils.formatTaka(totalSales),
                            subtitle = "${filteredMemos.size} টি মেমো",
                            icon = Icons.Rounded.ReceiptLong,
                            tint = MaterialTheme.colorScheme.primary,
                            tintBg = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = "মোট লাভ",
                            value = FormatUtils.formatTaka(totalProfit),
                            subtitle = "লকড রেট অনুযায়ী",
                            icon = Icons.Rounded.TrendingUp,
                            tint = DealerTheme.finance.profit,
                            tintBg = DealerTheme.finance.profitBg,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard(
                            label = "মোট নগদ আদায়",
                            value = FormatUtils.formatTaka(cashSalesPaid + dueCollected),
                            subtitle = "বাকি আদায়: ${FormatUtils.formatTaka(dueCollected)}",
                            icon = Icons.Rounded.Payments,
                            tint = DealerTheme.finance.info,
                            tintBg = DealerTheme.finance.infoBg,
                            modifier = Modifier.weight(1f),
                        )
                        MetricCard(
                            label = "নতুন বাকি",
                            value = FormatUtils.formatTaka(newDueGiven),
                            subtitle = "বিক্রিত ফোন: $unitsSold টি",
                            icon = Icons.Rounded.AccountBalanceWallet,
                            tint = DealerTheme.finance.due,
                            tintBg = DealerTheme.finance.dueBg,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Chart & Top Selling Models (side-by-side on PC)
        item {
            val chartCard: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                    modifier = mod.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (mode == 0) "গত ৭ দিনের বিক্রি" else "মাসের প্রতিদিনের বিক্রি",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(14.dp))
                        SalesBarChart(
                            bars = chartBars,
                            highlightLast = mode == 0,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp),
                        )
                        if (mode == 0) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                chartBars.forEach { (label, _) ->
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("১", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("১৫", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${chartBars.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            val topModelsCard: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                    modifier = mod.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("সর্বাধিক বিক্রিত মডেল", style = MaterialTheme.typography.titleSmall)
                        if (topModels.isEmpty()) {
                            Text(
                                text = "এই সময়ে কোনো বিক্রি নেই।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            topModels.forEach { (name, qty, sales) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Smartphone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            FormatUtils.formatTaka(sales),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "$qty টি বিক্রি",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    chartCard(Modifier.weight(1.25f))
                    topModelsCard(Modifier.weight(0.95f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    chartCard(Modifier)
                    topModelsCard(Modifier)
                }
            }
        }

        // Detailed Model Sales Report (Daily model count / Monthly model × date breakdown)
        item(contentType = "model_report") {
            if (mode == 0) {
                DailyModelBreakdownCard(
                    periodLabel = periodLabel,
                    modelRows = modelBreakdownRows,
                )
            } else {
                MonthlyModelDateReportCard(
                    monthKey = selectedMonthKey,
                    monthLabel = periodLabel,
                    modelRows = modelBreakdownRows,
                    activeDates = activeSaleDates,
                    onNotify = onNotify,
                )
            }
        }
        }

        // Share report button
        item(contentType = "share_button") {
            Button(
                onClick = {
                    val reportText = buildString {
                        appendLine("══════════════════")
                        appendLine(
                            if (mode == 2) "${profile.shopName.ifBlank { "ডিলার খাতা" }} — কমিশন রিপোর্ট"
                            else "${profile.shopName.ifBlank { "ডিলার খাতা" }} — সেল রিপোর্ট"
                        )
                        appendLine(
                            when (mode) {
                                0 -> "ধরন: দৈনিক"
                                1 -> "ধরন: মাসিক"
                                else -> "ধরন: মাসিক কমিশন"
                            }
                        )
                        appendLine("সময়কাল: $periodLabel")
                        appendLine("──────────────────")
                        if (mode == 2) {
                            val commMemos = filteredMemos.filter { it.discount > 0L }
                            val totalComm = commMemos.sumOf { it.discount }
                            appendLine("মোট কমিশন: ${FormatUtils.formatTaka(totalComm)}")
                            if (commMemos.isNotEmpty()) {
                                appendLine("──────────────────")
                                commMemos.sortedByDescending { it.dateKey }.forEach { m ->
                                    appendLine("• ${m.dateKey.takeLast(2)} তাং | ${m.shopLabel}: ${FormatUtils.formatTaka(m.discount)} (${FormatUtils.formatPercent(m.effectiveCommissionPercent)})")
                                }
                            }
                        } else {
                            appendLine("মোট বিক্রি: ${FormatUtils.formatTaka(totalSales)}")
                            appendLine("মোট লাভ: ${FormatUtils.formatTaka(totalProfit)}")
                            appendLine("বিক্রিত হ্যান্ডসেট: $unitsSold টি")
                            appendLine("নগদ বিক্রি জমা: ${FormatUtils.formatTaka(cashSalesPaid)}")
                            appendLine("বাকি আদায়: ${FormatUtils.formatTaka(dueCollected)}")
                            appendLine("মোট নগদ আদায়: ${FormatUtils.formatTaka(cashSalesPaid + dueCollected)}")
                            appendLine("নতুন বাকি: ${FormatUtils.formatTaka(newDueGiven)}")
                            appendLine("মোট মেমো: ${filteredMemos.size} টি")
                            if (modelBreakdownRows.isNotEmpty()) {
                                appendLine("──────────────────")
                                if (mode == 0) {
                                    appendLine("মডেলভিত্তিক বিক্রি:")
                                    modelBreakdownRows.forEach { row ->
                                        appendLine("• ${row.modelName}: ${row.totalQty} পিস (${FormatUtils.formatTaka(row.totalSales)})")
                                    }
                                } else {
                                    appendLine("মডেল ও তারিখভিত্তিক বিক্রি:")
                                    modelBreakdownRows.forEach { row ->
                                        val datesTxt = row.qtyByDate.entries
                                            .sortedBy { it.key }
                                            .joinToString(", ") { (dk, q) -> "${dk.takeLast(2)} তাং: $q টি" }
                                        appendLine("• ${row.modelName} (মোট ${row.totalQty} পিস): $datesTxt")
                                    }
                                }
                            }
                        }
                        appendLine("══════════════════")
                    }
                    MemoExportHelper.shareText(
                        context,
                        if (mode == 2) "কমিশন রিপোর্ট - $periodLabel" else "সেল রিপোর্ট - $periodLabel",
                        reportText,
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("share_report_button"),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (mode == 2) "কমিশন রিপোর্ট শেয়ার করুন" else "রিপোর্ট শেয়ার করুন")
            }
        }
    }
    }
}

@Composable
private fun SalesBarChart(
    bars: List<Pair<String, Long>>,
    highlightLast: Boolean,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = MaterialTheme.colorScheme.secondary
    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
    val baselineColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(modifier = modifier) {
        val count = bars.size.coerceAtLeast(1)
        val maxVal = (bars.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.58f).coerceAtLeast(4f)
        val usableHeight = size.height - 8f

        drawLine(
            color = baselineColor,
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 2f,
        )

        bars.forEachIndexed { index, (_, value) ->
            val ratio = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
            val barHeight = if (value > 0L) (usableHeight * ratio).coerceAtLeast(8f) else 6f
            val x = index * slotWidth + (slotWidth - barWidth) / 2f
            val y = size.height - barHeight - 2f
            val color = when {
                value <= 0L -> emptyBarColor
                highlightLast && index == bars.lastIndex -> accentColor
                else -> primaryColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(6f, 6f),
            )
        }
    }
}

private data class ReportTotals(
    val totalSales: Long,
    val totalProfit: Long,
    val cashSalesPaid: Long,
    val dueCollected: Long,
    val newDueGiven: Long,
    val unitsSold: Long,
)
