package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.MemoExportHelper
import com.example.data.ModelDateBreakdown
import com.example.ui.components.StatusPill
import com.example.ui.theme.DealerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DailyModelBreakdownCard(
    periodLabel: String,
    modelRows: List<ModelDateBreakdown>,
    modifier: Modifier = Modifier,
) {
    val totalUnits = remember(modelRows) { modelRows.sumOf { it.totalQty } }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "দৈনিক মডেলভিত্তিক বিক্রি",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$periodLabel — কোন মডেল কত পিস বিক্রি হয়েছে",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (totalUnits > 0L) {
                    StatusPill(
                        text = "$totalUnits টি",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (modelRows.isEmpty()) {
                Text(
                    text = "এই তারিখে কোনো মডেল বিক্রি হয়নি।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            } else {
                modelRows.forEachIndexed { idx, row ->
                    if (idx > 0) {
                        HorizontalDivider(color = DealerTheme.finance.subtleBorder)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.modelName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "বিক্রি: ${FormatUtils.formatTaka(row.totalSales)} • লাভ: ${FormatUtils.formatTaka(row.totalProfit, showSign = true)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        StatusPill(
                            text = "${row.totalQty} পিস",
                            containerColor = DealerTheme.finance.profitBg,
                            contentColor = DealerTheme.finance.profit,
                        )
                    }
                }
                HorizontalDivider(color = DealerTheme.finance.subtleBorder)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "মোট ${modelRows.size} টি মডেল",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "সর্বমোট $totalUnits পিস বিক্রি",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthlyModelDateReportCard(
    monthKey: String,
    monthLabel: String,
    modelRows: List<ModelDateBreakdown>,
    activeDates: List<String>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(0) } // 0 = Cards (dates as chips), 1 = Table matrix

    val filteredRows = remember(modelRows, search) {
        val q = search.trim()
        if (q.isEmpty()) modelRows
        else modelRows.filter { it.modelName.contains(q, ignoreCase = true) }
    }
    val totalUnits = remember(filteredRows) { filteredRows.sumOf { it.totalQty } }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    val csv = MemoExportHelper.buildMonthlyModelMatrixCsv(monthKey, modelRows, activeDates)
                    MemoExportHelper.writeTextToUri(context, uri, csv)
                }
                onNotify(
                    if (res.isSuccess) "মাসিক মডেল রিপোর্ট (CSV) ডাউনলোড হয়েছে"
                    else "ফাইল সেভ করতে সমস্যা হয়েছে"
                )
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "মডেল ও তারিখভিত্তিক মাসিক রিপোর্ট",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "$monthLabel — প্রতি মডেল কোন তারিখে কত পিস বিক্রি হয়েছে",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (totalUnits > 0L) {
                    StatusPill(
                        text = "$totalUnits টি",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            if (modelRows.isEmpty()) {
                Text(
                    text = "এই মাসে কোনো মডেল বিক্রি হয়নি।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                return@Column
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("মডেল খুঁজুন...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "মুছে ফেলুন")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("monthly_model_search_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    SegmentedButton(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("কার্ড ভিউ", maxLines = 1) }
                    SegmentedButton(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("তারিখ ছক", maxLines = 1) }
                }
                OutlinedButton(
                    onClick = { csvLauncher.launch("dealer_khata_monthly_models_$monthKey.csv") },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("export_monthly_model_csv_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CSV", style = MaterialTheme.typography.labelLarge)
                }
            }

            if (filteredRows.isEmpty()) {
                Text(
                    text = "এই নামে কোনো মডেল পাওয়া যায়নি।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else if (viewMode == 0) {
                // Card view: each model with date chips
                filteredRows.forEach { row ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.modelName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "মোট বিক্রি: ${FormatUtils.formatTaka(row.totalSales)} • লাভ: ${FormatUtils.formatTaka(row.totalProfit, showSign = true)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusPill(
                                    text = "${row.totalQty} পিস",
                                    containerColor = DealerTheme.finance.profitBg,
                                    contentColor = DealerTheme.finance.profit,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                row.qtyByDate.entries.sortedBy { it.key }.forEach { (dk, qty) ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                                    ) {
                                        Text(
                                            text = "${dk.takeLast(2)} তারিখ: $qty টি",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Spreadsheet Matrix View: Model × Active Sale Dates × Total
                MonthlyModelMatrixTable(
                    rows = filteredRows,
                    activeDates = activeDates,
                )
            }
        }
    }
}

@Composable
private fun MonthlyModelMatrixTable(
    rows: List<ModelDateBreakdown>,
    activeDates: List<String>,
) {
    val hScroll = rememberScrollState()
    val modelColWidth = 148.dp
    val dateColWidth = 52.dp
    val totalColWidth = 64.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Fixed left Model column
            Column(modifier = Modifier.width(modelColWidth)) {
                MatrixCell(
                    text = "মডেল",
                    isHeader = true,
                    align = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                rows.forEach { row ->
                    HorizontalDivider(color = DealerTheme.finance.subtleBorder)
                    MatrixCell(
                        text = row.modelName,
                        isHeader = false,
                        align = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Horizontally scrollable date columns
            Row(modifier = Modifier.weight(1f).horizontalScroll(hScroll)) {
                activeDates.forEach { dk ->
                    Column(modifier = Modifier.width(dateColWidth)) {
                        MatrixCell(
                            text = "${dk.takeLast(2)} তাং",
                            isHeader = true,
                            align = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        rows.forEach { row ->
                            val qty = row.qtyByDate[dk] ?: 0L
                            HorizontalDivider(color = DealerTheme.finance.subtleBorder)
                            MatrixCell(
                                text = if (qty > 0L) qty.toString() else "—",
                                isHeader = false,
                                highlighted = qty > 0L,
                                align = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // Fixed right Total column
            Column(modifier = Modifier.width(totalColWidth)) {
                MatrixCell(
                    text = "মোট",
                    isHeader = true,
                    align = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                rows.forEach { row ->
                    HorizontalDivider(color = DealerTheme.finance.subtleBorder)
                    MatrixCell(
                        text = row.totalQty.toString(),
                        isHeader = false,
                        isTotal = true,
                        align = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "বামে-ডানে স্ক্রোল করে সব তারিখের হিসাব দেখুন",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun MatrixCell(
    text: String,
    isHeader: Boolean,
    align: TextAlign,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    isTotal: Boolean = false,
) {
    val bgColor = when {
        isHeader -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        isTotal -> DealerTheme.finance.profitBg
        highlighted -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surface
    }
    val textColor = when {
        isHeader -> MaterialTheme.colorScheme.onPrimaryContainer
        isTotal -> DealerTheme.finance.profit
        highlighted -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .height(40.dp)
            .background(bgColor)
            .padding(horizontal = 6.dp),
        contentAlignment = if (align == TextAlign.Start) Alignment.CenterStart else Alignment.Center,
    ) {
        Text(
            text = text,
            style = if (isHeader || isTotal || highlighted) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelSmall,
            fontWeight = if (isHeader || isTotal || highlighted) FontWeight.Bold else FontWeight.Normal,
            color = textColor,
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
